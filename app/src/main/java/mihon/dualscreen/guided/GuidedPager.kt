package mihon.dualscreen.guided

import android.graphics.PointF
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.viewpager.widget.ViewPager
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation.NavigationRegion
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerPageHolder
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.R2LPagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.VerticalPagerViewer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import mihon.dualscreen.reader.items
import mihon.dualscreen.reader.observeItems
import mihon.dualscreen.reader.pictureSettings
import mihon.dualscreen.reader.zoomableImage
import mihon.dualscreen.spread.SpreadViewer
import mihon.dualscreen.spread.spreadGapChanges
import tachiyomi.core.common.preference.toggle

/**
 * Guides through the panels in whichever viewer the reader has, as long as guided reading is on, and divides the window
 * between them and the map.
 */
internal suspend fun ReaderActivity.guideReading() = coroutineScope {
    val viewers = viewModel.state.map { it.viewer }.distinctUntilChanged()
    launch {
        merge(viewers, spreadGapChanges(), layoutChanges()).collect {
            val halves = viewModel.state.value.viewer.guidedHalves
            guidedReading.halves.value = halves
            applyHalves(halves)
        }
    }

    // A switch is only a change of the pages when the viewer stays the same
    var last: Viewer? = null
    var wasEnabled = false
    var wasWhole = false
    combine(viewers, guidedReadingPreferences.enabled.changes(), guidedReading.halves) { viewer, enabled, _ ->
        Triple(viewer, enabled, viewer is PagerViewer && viewer.keepsPagesWhole)
    }
        .distinctUntilChanged()
        .collectLatest { (viewer, enabled, isWhole) ->
            if (viewer != null && viewer === last && viewer is PagerViewer && viewer !is SpreadViewer) {
                val config = viewer.config
                val changesWidePages = isWhole != wasWhole && (config.dualPageSplit || config.dualPageRotateToFit)
                // The pages are built for one of both, see `PagerPageHolder`
                if (enabled != wasEnabled || changesWidePages) {
                    if (isWhole) viewer.removeSecondHalves()
                    config.imagePropertyChangedListener?.invoke()
                }
            }
            last = viewer
            wasEnabled = enabled
            wasWhole = isWhole
            if (viewer is PagerViewer && viewer.isGuided) {
                GuidedPager(viewer).run()
            } else if (viewer != null) {
                guidedReading.show(null, null, rightToLeft = false, backwards = false)
            }
        }
}

/** The pager itself only does that when the user switches splitting off, and may then show the next page. */
private fun PagerViewer.removeSecondHalves() {
    if (items.none { it is InsertPage }) return
    val second = items.getOrNull(pager.currentItem) as? InsertPage
    if (second != null) pager.setCurrentItem(items.indexOf(second.parent), false)
    config.dualPageSplitChangedListener?.invoke(false)
}

/** For the tap zones and the keys. */
internal fun PagerViewer.stepPanel(forward: Boolean) {
    val guided = activity.guidedReading
    if (guided.page.value?.panel != null && activity.viewModel.state.value.menuVisible) {
        activity.hideMenu()
        // This puts the panel in focus
        if (!guided.isPanelShown) return
    }
    guided.step(forward)
}

/** For a tap on the map. */
internal fun PagerViewer.focusPanel(panel: Int) {
    // An open menu keeps a new page whole
    if (activity.viewModel.state.value.menuVisible) activity.hideMenu()
    activity.guidedReading.focus(panel)
}

/** For the key and the switch in the reader panel. Returns false in the long strip, which is never read by panels. */
internal fun ReaderActivity.toggleGuidedReading(): Boolean {
    if (viewModel.state.value.viewer !is PagerViewer) return false
    guidedReadingPreferences.enabled.toggle()
    return true
}

/** Whether a step to the right goes on in the reading order. */
internal val PagerViewer.rightIsNext: Boolean
    get() = this !is R2LPagerViewer

/** Connects a pager of upstream with [GuidedReading]: tells it what is visible, and shows the panel in focus. */
private class GuidedPager(private val viewer: PagerViewer) {
    private val activity = viewer.activity
    private val pager = viewer.pager
    private val guided = activity.guidedReading

    /** The items go from left to right. */
    private val forwardOffset = if (viewer.rightIsNext) 1 else -1

    private var lastItem: Any? = null
    private var scrollState = ViewPager.SCROLL_STATE_IDLE

    /** The images that were zoomed. All but the visible one are left alone again when the pager stands still. */
    private val focuses = mutableMapOf<SubsamplingScaleImageView, PanelFocus>()
    private var shown: Shown? = null

    private data class Shown(
        val image: SubsamplingScaleImageView,
        val panel: PanelBox,
        val focusCount: Int,
        val width: Int = image.width,
        val height: Int = image.height,
    )

    suspend fun run() = coroutineScope {
        // Handled one message later, because the pager gets its items before it moves to the right one
        val changes = Channel<Unit>(Channel.CONFLATED)
        val changed: () -> Unit = { changes.trySend(Unit) }

        val stopObserving = viewer.observeItems(onChanged = changed, onRebuilt = changed)
        val onScroll = object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageScrollStateChanged(state: Int) {
                scrollState = state
                changed()
            }
        }
        val onLayout = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> changed() }
        val onHolders = object : ViewGroup.OnHierarchyChangeListener {
            override fun onChildViewAdded(parent: View, child: View) = observe(child, changed)
            override fun onChildViewRemoved(parent: View, child: View) = Unit
        }
        val tapListener = pager.tapListener
        pager.addOnPageChangeListener(onScroll)
        pager.addOnLayoutChangeListener(onLayout)
        pager.setOnHierarchyChangeListener(onHolders)
        pager.children.forEach { observe(it, changed) }
        pager.tapListener = ::onTap
        try {
            launch { guided.turns.collect(::turn) }
            launch { guided.page.collect { changed() } }
            launch {
                val preferences = activity.guidedReadingPreferences
                merge(preferences.darkens.changes(), preferences.backdropStrength.changes())
                    .collect { focuses.values.forEach(PanelFocus::updateBackdrop) }
            }
            launch { activity.viewModel.state.map { it.menuVisible }.distinctUntilChanged().collect { changed() } }
            for (change in changes) {
                // The pager keeps them for the next chapter, too
                if (viewer.keepsPagesWhole) viewer.removeSecondHalves()
                showPage()
                showPanel()
                if (scrollState == ViewPager.SCROLL_STATE_IDLE) releaseOthers()
            }
        } finally {
            stopObserving()
            pager.removeOnPageChangeListener(onScroll)
            pager.removeOnLayoutChangeListener(onLayout)
            pager.setOnHierarchyChangeListener(null)
            pager.children.filterIsInstance<PagerPageHolder>().forEach { it.onImageLoaded = null }
            pager.tapListener = tapListener
            focuses.values.forEach { it.release() }
        }
    }

    private fun observe(holder: View, changed: () -> Unit) {
        if (holder !is PagerPageHolder) return
        holder.onImageLoaded = {
            // A picture that is loaded again starts as a whole
            holder.zoomableImage?.let { image ->
                focuses.remove(image)?.release()
                if (shown?.image === image) shown = null
            }
            changed()
        }
    }

    private fun visibleImage(): SubsamplingScaleImageView? {
        val item = viewer.items.getOrNull(pager.currentItem)
        return pager.children.filterIsInstance<PagerPageHolder>().firstOrNull { it.item === item }?.zoomableImage
    }

    private fun showPage() {
        val items = viewer.items
        val position = pager.currentItem
        val item = items.getOrNull(position)
        if (item == null || !pager.isVisible) return
        val next = items.getOrNull(position + forwardOffset)
        guided.show(
            visible = item.picture(),
            next = next?.picture(),
            rightToLeft = when (viewer) {
                is VerticalPagerViewer ->
                    viewer.readerPreferences.defaultReadingMode.get() == ReadingMode.RIGHT_TO_LEFT.flagValue
                else -> viewer is R2LPagerViewer
            },
            backwards = lastItem != null && lastItem == next,
        )
        lastItem = item
    }

    private fun Any.picture(): PagePicture? = when (this) {
        is InsertPage -> PagePicture(parent, second = true, viewer.pictureSettings)
        is ReaderPage -> PagePicture(this, second = false, viewer.pictureSettings)
        else -> null
    }

    private fun showPanel() {
        val page = guided.page.value ?: return
        val panel = page.panel ?: return
        val image = visibleImage()
        if (image == null || !image.isReady || image.width == 0) return
        val now = Shown(image, panel, page.focusCount)
        if (now == shown) return
        // The menu closes when the picture zooms, but the slider in there goes from page to page
        if (activity.viewModel.state.value.menuVisible && !guided.isPanelShown) return
        val isResized = now.copy(width = 0, height = 0) == shown?.copy(width = 0, height = 0)
        focuses.getOrPut(image) { PanelFocus(image, activity.guidedReadingPreferences) }
            .focus(panel, animate = !isResized)
        shown = now
        guided.isPanelShown = true
    }

    private fun releaseOthers() {
        val visible = visibleImage()
        focuses.keys.filter { it !== visible }.forEach { image ->
            focuses.remove(image)?.release()
            if (shown?.image === image) shown = null
        }
    }

    private fun turn(forward: Boolean) {
        val target = pager.currentItem + if (forward) forwardOffset else -forwardOffset
        if (target in viewer.items.indices) pager.setCurrentItem(target, viewer.config.usePageTransitions)
    }

    private fun onTap(event: MotionEvent) {
        when (viewer.config.navigator.getAction(PointF(event.x / pager.width, event.y / pager.height))) {
            NavigationRegion.MENU -> activity.toggleMenu()
            NavigationRegion.NEXT -> viewer.stepPanel(forward = true)
            NavigationRegion.PREV -> viewer.stepPanel(forward = false)
            NavigationRegion.RIGHT -> viewer.stepPanel(forward = viewer.rightIsNext)
            NavigationRegion.LEFT -> viewer.stepPanel(forward = !viewer.rightIsNext)
        }
    }
}
