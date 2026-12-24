package mihon.dualscreen.reader

import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderPageImageView
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import okio.Buffer
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.CombinedCircularProgressIndicator
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The picture of a page with the settings and colours of the pager.
 *
 * @param second Whether this is the second half of a split page.
 * @param isMap Shows the whole page, whatever the reader's scale type is.
 * @param overlay Lies over the picture as soon as it is there, and gets its size in pixels. An animated picture has
 * none.
 */
@Composable
internal fun PageImage(
    viewer: PagerViewer,
    page: ReaderPage,
    second: Boolean = page is InsertPage,
    onClick: (() -> Unit)? = null,
    isMap: Boolean = false,
    overlay: @Composable (IntSize) -> Unit = {},
) {
    val context = rememberReaderContext()
    val status by page.statusFlow.collectAsState()
    val progress by page.progressFlow.collectAsState()
    val paint = rememberLayerPaint(viewer.readerPreferences)
    var loaded by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf<IntSize?>(null) }
    var failure by remember { mutableStateOf<Throwable?>(null) }
    val view = remember {
        ReaderPageImageView(context).apply {
            // The keys are for the reader. Android would lay a grey highlight over a focused picture.
            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            onViewClicked = onClick
            onImageLoaded = {
                loaded = true
                size = zoomableImage?.run {
                    if (isMap && size == null) staysWhole()
                    IntSize(sWidth, sHeight)
                }
            }
            onImageLoadError = { failure = it ?: IllegalStateException() }
        }
    }
    LaunchedEffect(status) {
        failure = null
        if (status != Page.State.Ready) return@LaunchedEffect
        try {
            view.showPage(viewer, page, second, isMap)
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
    size?.let { overlay(it) }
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
private suspend fun ReaderPageImageView.showPage(
    viewer: PagerViewer,
    page: ReaderPage,
    second: Boolean,
    isMap: Boolean,
) {
    val stream = page.stream ?: return
    val config = viewer.config
    val settings = viewer.pictureSettings
    val buffer = withContext(Dispatchers.IO) { stream().use { Buffer().readFrom(it) } }
    val (source, animated, background) = withContext(Dispatchers.Default) {
        val source = settings.process(buffer, second)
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
        if (isMap) {
            ReaderPageImageView.Config(
                zoomDuration = config.doubleTapAnimDuration,
                cropBorders = config.imageCropBorders,
            )
        } else {
            ReaderPageImageView.Config(
                zoomDuration = config.doubleTapAnimDuration,
                minimumScaleType = config.imageScaleType,
                cropBorders = config.imageCropBorders,
                zoomStartPosition = config.imageZoomType,
                landscapeZoom = config.landscapeZoom,
            )
        },
    )
}

/** The view keeps its scale when its size changes, so part of the page would be cut off. */
private fun SubsamplingScaleImageView.staysWhole() {
    addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
        val isResized = right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop
        if (isResized) resetScaleAndCenter()
    }
}
