package mihon.dualscreen.spread

import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.viewpager.widget.ViewPager
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.viewer.calculateChapterGap
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.util.system.createReaderThemeContext
import eu.kanade.tachiyomi.widget.ViewPagerAdapter
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mihon.dualscreen.reader.loadInOrder

/** Pages that are visible together. Two spreads with the same pages in the same places are equal. */
internal data class PageSpread(
    val first: ReaderPage,
    val second: ReaderPage?,
    val wide: Boolean,
    val offsetPage: Boolean,
) {
    val chapter: ReaderChapter get() = first.chapter

    val spread = Spread(first.index, second?.index)

    operator fun contains(page: ReaderPage): Boolean = page == first || page == second
}

/** The items of a pager with two pages side by side, and what follows from the visible one. */
internal class SpreadPager(
    val viewer: PagerViewer,
    gap: SpreadGap,
    val rightToLeft: Boolean,
) {

    private val activity = viewer.activity
    private val pager = viewer.pager
    private val preferences = activity.spreadPreferences
    private val scope = MainScope()
    private val adapter = SpreadAdapter()

    var gap: SpreadGap = gap
        set(value) {
            if (field == value) return
            field = value
            refresh()
        }

    val centerSinglePage: Boolean
        get() = preferences.centerSinglePage.get()

    private val _visible = MutableStateFlow<PageSpread?>(null)

    /** Null on a transition between chapters. */
    val visible: StateFlow<PageSpread?> = _visible.asStateFlow()

    private val widePages = activity.spreadWindow.widePages
    private var chapters: ViewerChapters? = null
    private var nextTransition: ChapterTransition.Next? = null
    private var showTransitions = false

    /** The visible [PageSpread] or [ChapterTransition]. */
    private var current: Any? = null

    /** What has to wait until the pager stands still, because it would jump otherwise. */
    private var waitingChapters: ViewerChapters? = null
    private var waitingRebuild = false

    private var isIdle = true
        set(value) {
            field = value
            if (value) applyWaiting()
        }

    private val listener = object : ViewPager.SimpleOnPageChangeListener() {
        override fun onPageSelected(position: Int) {
            if (!activity.isScrollingThroughPages) activity.hideMenu()
            onItemSelected(position)
        }

        override fun onPageScrollStateChanged(state: Int) {
            isIdle = state == ViewPager.SCROLL_STATE_IDLE
        }
    }

    init {
        // Android restores the position of a pager by its id. Folding changes what a position means, so upstream's pager
        // and this one must not take over each other's
        pager.id = View.NO_ID
        pager.clearOnPageChangeListeners()
        pager.adapter = adapter
        pager.addOnPageChangeListener(listener)
        pager.longTapListener = { event ->
            val enabled = activity.viewModel.state.value.menuVisible || viewer.config.longTapEnabled
            val page = if (enabled) currentView?.pageAt(event.x) else null
            page?.let(activity::onPageLongTap)
            page != null
        }
        viewer.config.imagePropertyChangedListener = ::refresh

        preferences.centerSinglePage.changes().drop(1).onEach { refresh() }.launchIn(scope)
        preferences.offsetFirstPage.changes().drop(1).onEach { rebuild(keepPairs = false) }.launchIn(scope)

        // The next pair is built together with the visible one and asks for its pages as well. For an online chapter the
        // request for its second page cancels the downloads of the visible pages, and they may stay in the queue
        scope.launch {
            visible.collectLatest { spread ->
                loadInOrder(listOfNotNull(spread?.first, spread?.second)) { it.chapter.pageLoader?.loadPage(it) }
            }
        }
    }

    fun destroy() {
        scope.cancel()
    }

    private val currentView: SpreadView?
        get() = current?.let { item ->
            pager.children.filterIsInstance<SpreadView>().firstOrNull { it.item == item }
        }

    fun setChapters(chapters: ViewerChapters) {
        if (!isIdle) {
            waitingChapters = chapters
            return
        }
        this.chapters = chapters
        val known = listOfNotNull(chapters.prevChapter, chapters.currChapter, chapters.nextChapter)
        widePages.retainAll { it.chapter in known }
        showTransitions = viewer.config.alwaysShowChapterTransition || current is ChapterTransition

        if (!pager.isGone) {
            rebuild()
            return
        }
        // The pager is laid out once it knows the page to start with
        val pages = chapters.currChapter.pages?.takeIf { it.isNotEmpty() } ?: return
        rebuild(select = false)
        // The start is not a turned page, which would hide the menu
        pager.removeOnPageChangeListener(listener)
        moveToPage(pages[chapters.currChapter.requestedPage.coerceIn(pages.indices)])
        pager.addOnPageChangeListener(listener)
        pager.isVisible = true
        onItemSelected(pager.currentItem)
    }

    private fun applyWaiting() {
        val chapters = waitingChapters
        val rebuild = waitingRebuild
        waitingChapters = null
        waitingRebuild = false
        when {
            chapters != null -> {
                setChapters(chapters)
                // There may be no other page whose selection would do it
                if ((chapters.currChapter.pages?.size ?: 0) <= 2) preloadNextChapter()
            }
            rebuild -> rebuild()
        }
    }

    /** Called from any thread when a page has turned out to be wide. It then stands alone. */
    fun onWidePage(page: ReaderPage) {
        activity.runOnUiThread {
            widePages += page
            // A page may be known already from the viewer before this one
            val shownAsNarrow = adapter.items.any { it is PageSpread && page in it && !it.wide }
            when {
                !scope.isActive || !shownAsNarrow -> {}
                isIdle -> rebuild()
                else -> waitingRebuild = true
            }
        }
    }

    /**
     * Pairs the pages again and stays at the visible ones.
     *
     * @param keepPairs Whether the visible pages must stay together.
     */
    private fun rebuild(keepPairs: Boolean = true, select: Boolean = true) {
        val chapters = chapters ?: return
        val shown = adapter.items.getOrNull(pager.currentItem)
        val page = (shown as? PageSpread)?.first
        val items = items(chapters, page.takeIf { keepPairs })

        // The change of the items is not a selection
        pager.removeOnPageChangeListener(listener)
        adapter.items = items
        adapter.notifyDataSetChanged()
        val position = if (page != null) positionOf(page) else items.indexOf(shown)
        if (position != -1 && position != pager.currentItem) pager.setCurrentItem(position, false)
        pager.addOnPageChangeListener(listener)

        if (select) onItemSelected(pager.currentItem)
    }

    /** From left to right, like in every pager of the reader. */
    private fun items(chapters: ViewerChapters, anchor: ReaderPage?): List<Any> {
        val (current, previous, next) = Triple(chapters.currChapter, chapters.prevChapter, chapters.nextChapter)
        val toPrevious = ChapterTransition.Prev(current, previous)
        val toNext = ChapterTransition.Next(current, next).also { nextTransition = it }
        val items = buildList {
            addAll(spreadsOf(previous, anchor))
            if (showsTransition(previous, calculateChapterGap(current, previous))) add(toPrevious)
            addAll(spreadsOf(current, anchor))
            if (showsTransition(next, calculateChapterGap(next, current))) add(toNext)
            addAll(spreadsOf(next, anchor))
        }
        return if (rightToLeft) items.reversed() else items
    }

    private fun showsTransition(to: ReaderChapter?, missingChapters: Int): Boolean =
        missingChapters > 0 || showTransitions || to?.state !is ReaderChapter.State.Loaded

    private fun spreadsOf(chapter: ReaderChapter?, anchor: ReaderPage?): List<PageSpread> {
        val pages = chapter?.pages ?: return emptyList()
        val offset = preferences.offsetFirstPage.get()
        return SpreadRules
            .spreads(pages.size, offset, anchor?.index.takeIf { anchor?.chapter == chapter }) { pages[it] in widePages }
            .map { (first, second) ->
                PageSpread(
                    first = pages[first],
                    second = second?.let(pages::get),
                    wide = pages[first] in widePages,
                    offsetPage = offset && first == 0,
                )
            }
    }

    private fun positionOf(page: ReaderPage): Int = adapter.items.indexOfFirst { it is PageSpread && page in it }

    fun moveToPage(page: ReaderPage) {
        val position = positionOf(page)
        if (position != -1) pager.setCurrentItem(position, true)
    }

    /** Turns to the item on the left or right, or first moves zoomed pages in that direction. */
    fun move(step: Int) {
        val target = pager.currentItem + step
        if (target !in adapter.items.indices) return
        if (viewer.config.navigateToPan && currentView?.pan(step) == true) return
        pager.setCurrentItem(target, viewer.config.usePageTransitions)
    }

    /** Builds all views again, for a changed setting. */
    private fun refresh() {
        val position = pager.currentItem
        adapter.context = activity.createReaderThemeContext()
        pager.adapter = adapter
        pager.setCurrentItem(position, false)
    }

    private fun onItemSelected(position: Int) {
        val item = adapter.items.getOrNull(position) ?: return
        if (item == current) return
        val previous = current
        current = item
        _visible.value = item as? PageSpread
        when (item) {
            is PageSpread -> onSpreadSelected(item, previous)
            is ChapterTransition -> onTransitionSelected(item)
        }
    }

    private fun onSpreadSelected(item: PageSpread, previous: Any?) {
        val pages = item.chapter.pages ?: return
        activity.onPageSelected(pages[item.spread.reported(pages.size)])

        val nearEnd = pages.size - (item.second ?: item.first).number < 5
        if (nearEnd && allowsPreload(item, previous) && item.chapter == chapters?.currChapter) preloadNextChapter()
    }

    /** Not when the reader comes back from the next chapter, as in the pager. */
    private fun allowsPreload(item: PageSpread, previous: Any?): Boolean = when (previous) {
        null -> true
        is ChapterTransition.Next -> previous.to == item.chapter || nextTransition?.to == item.chapter
        is PageSpread -> previous.chapter == item.chapter || nextTransition?.to == item.chapter
        else -> nextTransition?.to == item.chapter
    }

    private fun preloadNextChapter() {
        nextTransition?.to?.let(activity::requestPreloadChapter)
    }

    private fun onTransitionSelected(transition: ChapterTransition) {
        val chapter = transition.to
        when {
            chapter != null -> activity.requestPreloadChapter(chapter)
            // Nothing follows, the user is probably going to close the reader
            transition is ChapterTransition.Next -> activity.showMenu()
        }
    }

    private inner class SpreadAdapter : ViewPagerAdapter() {

        var items: List<Any> = emptyList()

        var context = activity.createReaderThemeContext()

        override fun getCount(): Int = items.size

        override fun createView(container: ViewGroup, position: Int): View =
            SpreadView(context, this@SpreadPager, items[position])

        override fun getItemPosition(view: Any): Int {
            val position = items.indexOf((view as PositionableView).item)
            return if (position != -1) position else POSITION_NONE
        }
    }
}
