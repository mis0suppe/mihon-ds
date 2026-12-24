package mihon.dualscreen.input

import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mihon.dualscreen.guided.guidedReading
import mihon.dualscreen.guided.isGuided
import mihon.dualscreen.guided.rightIsNext
import mihon.dualscreen.guided.stepPanel

internal enum class PagerReaderActionRoute {
    MOVE_RIGHT,
    MOVE_LEFT,
    MOVE_TO_NEXT,
    MOVE_TO_PREVIOUS,
}

internal fun pagerReaderActionRoute(action: ReaderAction): PagerReaderActionRoute? {
    return when (action) {
        ReaderAction.NEXT -> PagerReaderActionRoute.MOVE_RIGHT
        ReaderAction.PREVIOUS -> PagerReaderActionRoute.MOVE_LEFT
        ReaderAction.NEXT_PANEL,
        ReaderAction.NEXT_PAGE,
        -> PagerReaderActionRoute.MOVE_TO_NEXT
        ReaderAction.PREVIOUS_PANEL,
        ReaderAction.PREVIOUS_PAGE,
        -> PagerReaderActionRoute.MOVE_TO_PREVIOUS
        else -> null
    }
}

internal fun PagerReaderActionRoute.isForward(rightIsNext: Boolean): Boolean = when (this) {
    PagerReaderActionRoute.MOVE_RIGHT -> rightIsNext
    PagerReaderActionRoute.MOVE_LEFT -> !rightIsNext
    PagerReaderActionRoute.MOVE_TO_NEXT -> true
    PagerReaderActionRoute.MOVE_TO_PREVIOUS -> false
}

/** In guided reading all other actions of a pager go to the next or previous panel. */
internal val ReaderAction.isWholePage: Boolean
    get() = this == ReaderAction.NEXT_PAGE || this == ReaderAction.PREVIOUS_PAGE

internal enum class WebtoonReaderActionRoute {
    SCROLL_DOWN,
    SCROLL_UP,
    FAST_SCROLL_DOWN,
    FAST_SCROLL_UP,
    HOLD_SCROLL_DOWN,
    HOLD_SCROLL_UP,
}

internal fun webtoonReaderActionRoute(action: ReaderAction): WebtoonReaderActionRoute? {
    return when (action) {
        ReaderAction.NEXT,
        ReaderAction.SCROLL_DOWN,
        -> WebtoonReaderActionRoute.SCROLL_DOWN
        ReaderAction.PREVIOUS,
        ReaderAction.SCROLL_UP,
        -> WebtoonReaderActionRoute.SCROLL_UP
        ReaderAction.FAST_SCROLL_DOWN -> WebtoonReaderActionRoute.FAST_SCROLL_DOWN
        ReaderAction.FAST_SCROLL_UP -> WebtoonReaderActionRoute.FAST_SCROLL_UP
        ReaderAction.HOLD_SCROLL_DOWN -> WebtoonReaderActionRoute.HOLD_SCROLL_DOWN
        ReaderAction.HOLD_SCROLL_UP -> WebtoonReaderActionRoute.HOLD_SCROLL_UP
        else -> null
    }
}

/** Runs reader actions on upstream's viewers through their public API. */
internal class ReaderViewerActions(
    private val scope: CoroutineScope,
    private val preferences: ReaderInputPreferences,
) {
    private var holdScrollJob: Job? = null

    fun perform(viewer: Viewer, action: ReaderAction): Boolean {
        return when (viewer) {
            is PagerViewer -> viewer.perform(action)
            is WebtoonViewer -> viewer.perform(action)
            else -> false
        }
    }

    fun stopHoldScroll() {
        holdScrollJob?.cancel()
        holdScrollJob = null
    }

    private fun PagerViewer.perform(action: ReaderAction): Boolean {
        val route = pagerReaderActionRoute(action) ?: return false
        if (isGuided) {
            val forward = route.isForward(rightIsNext)
            // The pager itself would first move through a zoomed picture
            if (action.isWholePage) activity.guidedReading.turn(forward) else stepPanel(forward)
            return true
        }
        when (route) {
            PagerReaderActionRoute.MOVE_RIGHT -> if (rightIsNext) moveToNext() else moveToPrevious()
            PagerReaderActionRoute.MOVE_LEFT -> if (rightIsNext) moveToPrevious() else moveToNext()
            PagerReaderActionRoute.MOVE_TO_NEXT -> moveToNext()
            PagerReaderActionRoute.MOVE_TO_PREVIOUS -> moveToPrevious()
        }
        return true
    }

    private fun WebtoonViewer.perform(action: ReaderAction): Boolean {
        when (webtoonReaderActionRoute(action)) {
            WebtoonReaderActionRoute.SCROLL_DOWN -> scrollSteps(1)
            WebtoonReaderActionRoute.SCROLL_UP -> scrollSteps(-1)
            WebtoonReaderActionRoute.FAST_SCROLL_DOWN -> scrollSteps(FAST_SCROLL_STEPS)
            WebtoonReaderActionRoute.FAST_SCROLL_UP -> scrollSteps(-FAST_SCROLL_STEPS)
            WebtoonReaderActionRoute.HOLD_SCROLL_DOWN -> startHoldScroll(direction = 1)
            WebtoonReaderActionRoute.HOLD_SCROLL_UP -> startHoldScroll(direction = -1)
            null -> return false
        }
        return true
    }

    /** Same step as the viewer's own private scroll distance. */
    private val WebtoonViewer.scrollDistance: Int
        get() = activity.resources.displayMetrics.heightPixels * 3 / 4

    private fun WebtoonViewer.scrollSteps(steps: Int) {
        val distance = scrollDistance * steps
        if (config.usePageTransitions) {
            recycler.smoothScrollBy(0, distance)
        } else {
            recycler.scrollBy(0, distance)
        }
    }

    private fun WebtoonViewer.startHoldScroll(direction: Int) {
        stopHoldScroll()
        val speedPreference = if (direction > 0) {
            preferences.holdScrollForwardSpeed
        } else {
            preferences.holdScrollBackwardSpeed
        }
        val pixelsPerFrame = direction * scrollDistance * (speedPreference.get() / 100f) *
            (HOLD_SCROLL_FRAME_MILLIS / 1_000f)
        holdScrollJob = scope.launch {
            var remainder = 0f
            while (isActive) {
                val distance = pixelsPerFrame + remainder
                val roundedDistance = distance.toInt()
                remainder = distance - roundedDistance
                if (roundedDistance != 0) {
                    recycler.scrollBy(0, roundedDistance)
                }
                delay(HOLD_SCROLL_FRAME_MILLIS)
            }
        }
    }

    private companion object {
        const val FAST_SCROLL_STEPS = 3
        const val HOLD_SCROLL_FRAME_MILLIS = 16L
    }
}
