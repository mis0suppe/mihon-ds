package mihon.dualscreen.guided

import android.view.View
import android.view.ViewGroup
import androidx.core.view.updateLayoutParams
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.VerticalPagerViewer
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import mihon.dualscreen.companion.HalfBounds
import mihon.dualscreen.spread.SpreadGap
import mihon.dualscreen.spread.windowGap
import mihon.dualscreen.window.windowBounds

/** The window with the panel in the left half and the map in the right one, whatever the reading direction is. */
internal data class GuidedHalves(val panel: HalfBounds, val map: HalfBounds) {

    companion object {
        /** Null when the window shows only the panel. */
        fun of(gap: SpreadGap?, width: Int): GuidedHalves? {
            val halves = gap?.halves(width, left = 0) ?: return null
            val panel = HalfBounds(from = 0, to = halves.leftEnd, windowWidth = width)
            val map = HalfBounds(from = halves.rightStart, to = width, windowWidth = width)
            return GuidedHalves(panel, map).takeIf { panel.width > 0 && map.width > 0 }
        }
    }
}

/**
 * The margin that leaves the half of the panel.
 *
 * @param paddingRight What the reader keeps free for the system at the right edge of the window. That is the edge of the
 * map, so it must not make the panel smaller.
 */
internal fun GuidedHalves?.rightMargin(paddingRight: Int = 0): Int =
    if (this == null) 0 else (panel.windowWidth - panel.to - paddingRight).coerceAtLeast(0)

/** The halves for this viewer in the window as it is now. */
internal val Viewer?.guidedHalves: GuidedHalves?
    get() {
        if (this !is PagerViewer || this is VerticalPagerViewer || !isGuided) return null
        return GuidedHalves.of(activity.windowGap, activity.windowBounds.width)
    }

/** Whether wide pages are neither split nor rotated, whatever the settings say. Half a window is high, not wide. */
val PagerViewer.keepsPagesWhole: Boolean
    get() = guidedHalves != null

/** Leaves the half of the panel to the viewer and its tap zones. */
internal fun ReaderActivity.applyHalves(halves: GuidedHalves?) {
    binding.viewerContainer.setRightMargin(halves.rightMargin(binding.viewerContainer.paddingRight))
    binding.navigationOverlay.setRightMargin(halves.rightMargin())
}

private fun View.setRightMargin(margin: Int) {
    if ((layoutParams as ViewGroup.MarginLayoutParams).rightMargin == margin) return
    updateLayoutParams<ViewGroup.MarginLayoutParams> { rightMargin = margin }
}

/** Emits at once and whenever the window or its insets may have changed. */
internal fun ReaderActivity.layoutChanges(): Flow<Unit> = callbackFlow {
    val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> trySend(Unit) }
    val container = binding.viewerContainer
    container.addOnLayoutChangeListener(listener)
    trySend(Unit)
    awaitClose { container.removeOnLayoutChangeListener(listener) }
}.conflate()
