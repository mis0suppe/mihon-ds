package mihon.dualscreen.reader

import android.graphics.PointF
import android.view.KeyEvent
import android.view.View
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.viewinterop.AndroidView
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation.NavigationRegion
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import mihon.dualscreen.display.DisplayArrangement
import tachiyomi.presentation.core.components.CombinedCircularProgressIndicator

/** Long enough to have seen the end of a chapter, so that rushing past it does not count. */
private const val END_SEEN_MILLIS = 1_000L

/**
 * The long strip, continued from the edge of the main display. It has no position of its own: touches scroll the list
 * on the main display, and the strip follows that.
 *
 * @param seen Whether the user can see it. The end of a chapter only counts as read when they can.
 */
@Composable
internal fun CompanionStrip(
    viewer: WebtoonViewer,
    arrangement: DisplayArrangement,
    brightness: Int,
    seen: Boolean,
    onControls: () -> Unit,
) {
    val follows = CompanionStripRules.showsWhatFollows(arrangement)
    val paint = rememberLayerPaint(viewer.readerPreferences)

    CompanionSurface(viewer.activity, brightness, onControls) {
        val context = rememberReaderContext()
        key(viewer, follows) {
            val strip = remember { CompanionStripView(context, viewer, follows) }
            Box(
                modifier = Modifier.fillMaxSize().systemBarsPadding().scrollsMainDisplay(strip),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { strip },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { it.release() },
                    update = {
                        it.setLayerType(if (paint == null) View.LAYER_TYPE_NONE else View.LAYER_TYPE_HARDWARE, paint)
                    },
                )
                if (!strip.isFilled) {
                    val transition = strip.lastTransition
                    if (transition == null) {
                        CombinedCircularProgressIndicator(progress = { 0f })
                    } else {
                        key(transition) { CompanionTransition(viewer.activity, transition) }
                    }
                }
            }
            LoadPages(viewer, strip)
            if (seen) ReportEnd(viewer, strip.finishedPage)
        }
    }
}

/**
 * Loads pages that the main display does not reach itself. For online chapters `loadPage` moves the window of the
 * downloads and cancels what is outside, so a page only gets its turn when everything nearer has arrived.
 */
@Composable
private fun LoadPages(viewer: WebtoonViewer, strip: CompanionStripView) {
    val pages = strip.pages
    LaunchedEffect(pages) {
        for (page in (strip.mainPages() + pages).distinct()) {
            if (page.status == Page.State.Queue) page.chapter.pageLoader?.loadPage(page)
            page.statusFlow.first { it == Page.State.Ready || it is Page.State.Error }
        }
    }
}

/**
 * Pages count when they are on the main display. Only the last one is reported from here, because the reader may stop
 * when its end is on the second display, without ever scrolling it to the main one.
 */
@Composable
private fun ReportEnd(viewer: WebtoonViewer, page: ReaderPage?) {
    LaunchedEffect(page) {
        if (page == null) return@LaunchedEffect
        delay(END_SEEN_MILLIS)
        val state = viewer.activity.viewModel.state.value
        // The chapter may have changed, and a long last page may already count on the main display
        if (state.currentChapter == page.chapter && state.currentPage != page.number) {
            viewer.activity.onPageSelected(page)
        }
    }
}

/** The strip stays under the finger. Taps use the user's tap zones, everything they open is on the main display. */
@Composable
private fun Modifier.scrollsMainDisplay(strip: CompanionStripView): Modifier {
    val haptics = LocalHapticFeedback.current
    val scrollState = rememberScrollableState { distance ->
        strip.scrollMainBy(-distance)
        distance
    }
    val fling = remember(strip) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                strip.flingMain(-initialVelocity)
                return 0f
            }
        }
    }
    return this
        .pointerInput(strip) {
            var stoppedFling = false
            detectTapGestures(
                onPress = { stoppedFling = strip.stopMain() },
                // As on the main display, so that a double tap does not scroll twice
                onDoubleTap = {},
                onLongPress = {
                    if (strip.openPageActions(it.x, it.y)) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onTap = { if (!stoppedFling) strip.tap(it.x, it.y) },
            )
        }
        .scrollable(scrollState, Orientation.Vertical, flingBehavior = fling)
}

private fun CompanionStripView.tap(x: Float, y: Float) {
    if (retryAt(x, y)) return
    when (viewer.config.navigator.getAction(PointF(x / width, y / height))) {
        NavigationRegion.MENU -> viewer.activity.toggleMenu()
        NavigationRegion.NEXT, NavigationRegion.RIGHT -> viewer.press(KeyEvent.KEYCODE_PAGE_DOWN)
        NavigationRegion.PREV, NavigationRegion.LEFT -> viewer.press(KeyEvent.KEYCODE_PAGE_UP)
    }
}

/** The viewer scrolls by a tap in the same way as by these keys, and only the keys are public. */
private fun WebtoonViewer.press(keyCode: Int) {
    handleKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
}

private fun CompanionStripView.openPageActions(x: Float, y: Float): Boolean {
    if (!viewer.config.longTapEnabled) return false
    val page = itemAt(x, y) as? ReaderPage ?: return false
    viewer.activity.onPageLongTap(page)
    return true
}
