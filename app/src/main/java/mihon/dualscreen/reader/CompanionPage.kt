package mihon.dualscreen.reader

import android.content.Context
import android.database.DataSetObserver
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.ContextThemeWrapper
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.viewinterop.AndroidView
import androidx.viewpager.widget.DirectionalViewPager
import androidx.viewpager.widget.ViewPager
import eu.kanade.presentation.reader.ReaderContentOverlay
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderPageImageView
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderTransitionView
import eu.kanade.tachiyomi.ui.reader.viewer.pager.L2RPagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewerAdapter
import eu.kanade.tachiyomi.ui.reader.viewer.pager.R2LPagerViewer
import eu.kanade.tachiyomi.util.system.createReaderThemeContext
import eu.kanade.tachiyomi.util.system.readerBackgroundColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.dualscreen.display.DisplayArrangement
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import okio.Buffer
import okio.BufferedSource
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.CombinedCircularProgressIndicator
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPreferenceAsState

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
    val preferences = viewer.readerPreferences
    val readerTheme by preferences.readerTheme.collectPreferenceAsState()
    val background = Color(viewer.activity.baseContext.readerBackgroundColor(readerTheme))
    val pager = rememberPagerItems(viewer)
    val item = pager.companionItem(arrangement)

    BackHandler(onBack = onControls)

    Box(Modifier.fillMaxSize().background(background)) {
        CompositionLocalProvider(
            LocalContentColor provides if (background.luminance() > 0.5f) Color.Black else Color.White,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // An image takes the touches itself and reports its taps
                    .clickable(interactionSource = null, indication = null, onClick = viewer::turnTwoPages),
                contentAlignment = Alignment.Center,
            ) {
                // The settings of the viewer have no state of their own, a new image reads them again
                key(item, pager.imageSettings, readerTheme) {
                    when (item) {
                        is ReaderPage -> PageImage(viewer, item)
                        is ChapterTransition -> Transition(viewer, item)
                        else -> CombinedCircularProgressIndicator(progress = { 0f })
                    }
                }
            }
        }
        FilledTonalIconButton(
            onClick = onControls,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .systemBarsPadding()
                .padding(MaterialTheme.padding.small)
                .alpha(0.7f),
        ) {
            Icon(MaterialSymbols.Rounded.Close, stringResource(MR.strings.reader_panel_controls))
        }
        ColorOverlay(preferences, brightness)
    }
}

@Composable
private fun ColorOverlay(preferences: ReaderPreferences, brightness: Int) {
    val enabled by preferences.colorFilter.collectPreferenceAsState()
    val color by preferences.colorFilterValue.collectPreferenceAsState()
    val mode by preferences.colorFilterMode.collectPreferenceAsState()
    ReaderContentOverlay(
        brightness = brightness,
        color = color.takeIf { enabled },
        colorBlendMode = ReaderPreferences.ColorFilterMode.getOrNull(mode)?.second,
    )
}

/**
 * Never calls `loadPage`: the pager already keeps both neighbours loaded, and for online chapters another call would
 * move the window of the downloads away from the page that is being read.
 */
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
        error != null -> Message(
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

/** Before the first and after the last page of a chapter. */
@Composable
private fun Transition(viewer: PagerViewer, transition: ChapterTransition) {
    val context = rememberReaderContext()
    val target = transition.to
    val state = target?.stateFlow?.collectAsState()?.value
    Column(
        modifier = Modifier.padding(MaterialTheme.padding.extraLarge),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AndroidView(
            factory = {
                val viewModel = viewer.activity.viewModel
                val view = ReaderTransitionView(context).apply {
                    bind(transition, viewer.downloadManager, viewModel.manga, viewModel.state.value.source)
                }
                // Only text, but it would keep the tap that turns the pages
                object : FrameLayout(context) {
                    override fun dispatchTouchEvent(event: MotionEvent): Boolean = false
                }.apply { addView(view) }
            },
        )
        when (state) {
            ReaderChapter.State.Loading -> CombinedCircularProgressIndicator(progress = { 0f })
            is ReaderChapter.State.Error -> Message(
                text = stringResource(MR.strings.transition_pages_error, state.error.message.orEmpty()),
                onRetry = { viewer.activity.requestPreloadChapter(target) },
            )
            else -> Unit
        }
    }
}

@Composable
private fun Message(text: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.padding(MaterialTheme.padding.large),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, textAlign = TextAlign.Center)
        TextButton(onClick = onRetry) { Text(stringResource(MR.strings.action_retry)) }
    }
}

/** The context of this display, light or dark to suit the background of the reader. */
@Composable
private fun rememberReaderContext(): Context {
    val context = LocalContext.current
    return remember(context) {
        ContextThemeWrapper(context, R.style.Theme_Tachiyomi).createReaderThemeContext()
    }
}

/** Grayscale and inverted colours, the same as `ReaderActivity` puts on the viewer. */
@Composable
private fun rememberLayerPaint(preferences: ReaderPreferences): Paint? {
    val grayscale by preferences.grayscale.collectPreferenceAsState()
    val inverted by preferences.invertedColors.collectPreferenceAsState()
    return remember(grayscale, inverted) {
        if (!grayscale && !inverted) return@remember null
        val matrix = ColorMatrix()
        if (grayscale) matrix.setSaturation(0f)
        if (inverted) {
            matrix.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        -1f, 0f, 0f, 0f, 255f,
                        0f, -1f, 0f, 0f, 255f,
                        0f, 0f, -1f, 0f, 255f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
        Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
    }
}

/** Makes the items and the position of the pager readable for a composition. */
private class PagerItems(private val viewer: PagerViewer) {
    private var changes by mutableIntStateOf(0)

    /** Changes when a setting makes the pager build all its pages again. */
    var imageSettings by mutableIntStateOf(0)
        private set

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
