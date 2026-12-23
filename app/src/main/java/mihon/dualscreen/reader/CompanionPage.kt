package mihon.dualscreen.reader

import android.database.DataSetObserver
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.viewpager.widget.DirectionalViewPager
import androidx.viewpager.widget.ViewPager
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderPageImageView
import eu.kanade.tachiyomi.ui.reader.viewer.pager.L2RPagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewerAdapter
import eu.kanade.tachiyomi.ui.reader.viewer.pager.R2LPagerViewer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.dualscreen.display.DisplayArrangement
import okio.Buffer
import okio.BufferedSource
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.CombinedCircularProgressIndicator
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The page next to the one on the main display, with the image settings and colours of the reader. A tap turns two
 * pages. It follows the items of the pager instead of page numbers, so it also knows split pages and transitions.
 */
@Composable
internal fun CompanionPage(
    viewer: PagerViewer,
    arrangement: DisplayArrangement,
    brightness: Int,
    onControls: () -> Unit,
) {
    val pager = rememberPagerItems(viewer)
    val item = pager.companionItem(arrangement)
    LoadPages(listOf(pager.mainItem, item).filterIsInstance<ReaderPage>().distinct())

    CompanionSurface(viewer.activity, brightness, onControls) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                // An image takes the touches itself and reports its taps
                .clickable(interactionSource = null, indication = null, onClick = viewer::turnTwoPages),
            contentAlignment = Alignment.Center,
        ) {
            // The settings of the viewer have no state of their own, a new image reads them again
            key(item, pager.imageSettings) {
                when (item) {
                    is ReaderPage -> PageImage(viewer, item)
                    is ChapterTransition -> CompanionTransition(viewer.activity, item)
                    else -> CombinedCircularProgressIndicator(progress = { 0f })
                }
            }
        }
    }
}

@Composable
private fun PageImage(viewer: PagerViewer, page: ReaderPage) {
    val context = rememberReaderContext()
    val status by page.statusFlow.collectAsState()
    val progress by page.progressFlow.collectAsState()
    val paint = rememberLayerPaint(viewer.readerPreferences)
    var loaded by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<Throwable?>(null) }
    val view = remember {
        ReaderPageImageView(context).apply {
            onViewClicked = viewer::turnTwoPages
            onImageLoaded = { loaded = true }
            onImageLoadError = { failure = it ?: IllegalStateException() }
        }
    }
    LaunchedEffect(status) {
        failure = null
        if (status != Page.State.Ready) return@LaunchedEffect
        try {
            view.showPage(viewer, page)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e)
            failure = e
        }
    }

    val description = stringResource(MR.strings.chapter_progress, page.number)
    AndroidView(
        factory = { view },
        modifier = Modifier.fillMaxSize(),
        onRelease = { it.recycle() },
        update = {
            it.contentDescription = description
            it.setLayerType(if (paint == null) View.LAYER_TYPE_NONE else View.LAYER_TYPE_HARDWARE, paint)
        },
    )
    val error = (status as? Page.State.Error)?.error ?: failure
    when {
        error != null -> CompanionMessage(
            text = with(LocalContext.current) { error.formattedMessage }
                .ifBlank { stringResource(MR.strings.decode_image_error) },
            onRetry = { page.chapter.pageLoader?.retryPage(page) },
        )
        !loaded -> CombinedCircularProgressIndicator(progress = { progress / 100f })
    }
}

/** What the pager does for its own pages, see `PagerPageHolder`. */
private suspend fun ReaderPageImageView.showPage(viewer: PagerViewer, page: ReaderPage) {
    val stream = page.stream ?: return
    val config = viewer.config
    val buffer = withContext(Dispatchers.IO) { stream().use { Buffer().readFrom(it) } }
    val (source, animated, background) = withContext(Dispatchers.Default) {
        val source = viewer.process(page, buffer)
        val animated = ImageUtil.isAnimatedAndSupported(source)
        val background = if (!animated && config.automaticBackground) {
            ImageUtil.chooseBackground(context, source.peek().inputStream())
        } else {
            null
        }
        Triple(source, animated, background)
    }
    pageBackground = background
    setImage(
        source,
        animated,
        ReaderPageImageView.Config(
            zoomDuration = config.doubleTapAnimDuration,
            minimumScaleType = config.imageScaleType,
            cropBorders = config.imageCropBorders,
            zoomStartPosition = config.imageZoomType,
            landscapeZoom = config.landscapeZoom,
        ),
    )
}

/** The pager itself adds the second half of a split page to its items. */
private fun PagerViewer.process(page: ReaderPage, source: BufferedSource): BufferedSource {
    val second = page is InsertPage
    return when {
        config.dualPageRotateToFit -> {
            if (!ImageUtil.isWideImage(source)) return source
            ImageUtil.rotateImage(source, if (config.dualPageRotateToFitInvert) -90f else 90f)
        }
        config.dualPageSplit && (second || ImageUtil.isWideImage(source)) -> {
            val left = CompanionPageRules.showsLeftHalf(second, this is L2RPagerViewer, config.dualPageInvert)
            ImageUtil.splitInHalf(source, if (left) ImageUtil.Side.LEFT else ImageUtil.Side.RIGHT)
        }
        else -> source
    }
}

/** Makes the items and the position of the pager readable for a composition. */
private class PagerItems(private val viewer: PagerViewer) {
    private var changes by mutableIntStateOf(0)

    /** Changes when a setting makes the pager build all its pages again. */
    var imageSettings by mutableIntStateOf(0)
        private set

    val mainItem: Any?
        get() {
            changes
            return viewer.items.getOrNull(viewer.pager.currentItem)
        }

    fun companionItem(arrangement: DisplayArrangement): Any? {
        changes
        val items = viewer.items
        val current = viewer.pager.currentItem
        return CompanionPageRules
            .companionPosition(current, items.size, arrangement, viewer is R2LPagerViewer)
            ?.let(items::get)
            // Beyond a transition there is nothing until the other chapter is loaded, or nothing at all
            ?: items.getOrNull(current) as? ChapterTransition
    }

    fun observe(): () -> Unit {
        val pager = viewer.pager
        val adapter = pager.adapter
        val onPage = object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) {
                changes++
            }
        }
        val onItems = object : DataSetObserver() {
            override fun onChanged() {
                changes++
            }
        }
        val onAdapter = DirectionalViewPager.OnAdapterChangeListener { _, _, _ -> imageSettings++ }
        pager.addOnPageChangeListener(onPage)
        pager.addOnAdapterChangeListener(onAdapter)
        adapter?.registerDataSetObserver(onItems)
        // Whatever happened since the first composition
        changes++
        return {
            pager.removeOnPageChangeListener(onPage)
            pager.removeOnAdapterChangeListener(onAdapter)
            adapter?.unregisterDataSetObserver(onItems)
        }
    }
}

@Composable
private fun rememberPagerItems(viewer: PagerViewer): PagerItems {
    val items = remember(viewer) { PagerItems(viewer) }
    DisposableEffect(items) {
        val stop = items.observe()
        onDispose { stop() }
    }
    return items
}

private val PagerViewer.items: List<Any>
    get() = (pager.adapter as? PagerViewerAdapter)?.items.orEmpty()

private fun PagerViewer.turnTwoPages() {
    val items = items
    val target = CompanionPageRules.turnedPosition(
        position = pager.currentItem,
        chapters = items.map { (it as? ReaderPage)?.chapter?.chapter?.id },
        rightToLeft = this is R2LPagerViewer,
        completesChapter = { position ->
            val page = items[position] as? ReaderPage
            page != null && page !is InsertPage && page.index == page.chapter.pages?.lastIndex
        },
    )
    if (target != null) pager.setCurrentItem(target, config.usePageTransitions)
}
