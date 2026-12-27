package mihon.dualscreen.companion

import android.content.res.Configuration
import android.view.KeyEvent
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.Lifecycle
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.Tab
import cafe.adriel.voyager.navigator.tab.TabNavigator
import eu.kanade.presentation.history.HistoryUiModel
import eu.kanade.presentation.updates.UpdatesUiModel
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionsViewModel
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceViewModel
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchViewModel
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.LibraryItem
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.updates.UpdatesViewModel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.updates.model.UpdatesWithRelations

/**
 * The navigator of one host.
 *
 * @property composed The screens that are still in the composition, including those animating out.
 * @property place Where the host is, null on the main display.
 */
class HostNavigator(
    val navigator: Navigator,
    val composed: SnapshotStateList<Screen>,
    val lifecycle: Lifecycle,
    val place: CompanionPlace?,
)

/** Where the companion is shown. */
sealed interface CompanionPlace {

    /** On a second display, in an activity of its own. */
    data class OnDisplay(val displayId: Int) : CompanionPlace

    /** As the right half of the main window. */
    data object Pane : CompanionPlace
}

/**
 * The screens over the companion's panel, and the place they were in.
 *
 * @property closed Whether that companion is gone for good, so that not even one in the same place has its screens.
 */
internal data class OpenedScreens(
    val place: CompanionPlace?,
    val screens: List<Screen>,
    val closed: Boolean = false,
) {

    /**
     * What has to be opened again once the companion is gone and [place] is the new one. Nothing while the place stays
     * the same: Android recreates the companion there, for example for dark mode, with its screens.
     */
    fun leftBehindFor(place: CompanionPlace?): List<Screen> =
        if (place == this.place && !closed) emptyList() else screens
}

/**
 * What the library on the main display shows.
 *
 * @property active The category in front.
 * @property titles Those of the [active] category, after search and filters.
 * @property query Null while nothing is searched.
 * @property found The titles of all categories that match the [query].
 */
data class LibraryOnMain(
    val categories: List<Category>,
    val active: Category?,
    val titles: List<LibraryManga>,
    val query: String?,
    val found: List<LibraryManga>,
    val isFiltered: Boolean,
)

/**
 * What the updates on the main display show.
 *
 * @property chapters The newest first, after the filters.
 */
data class UpdatesOnMain(
    val chapters: List<UpdatesWithRelations>,
    val isFiltered: Boolean,
    val lastUpdated: Long,
)

/** Browse on the main display: which page is in front, and the extensions, whose search is outside of their page. */
internal class BrowseOnMain(val pager: PagerState, val extensions: ExtensionsViewModel)

/** Where the main display and the companion meet. They live in separate activities and compositions. */
object CompanionBridge {

    var main by mutableStateOf<HostNavigator?>(null)
        internal set
    var companion by mutableStateOf<HostNavigator?>(null)
        internal set

    /**
     * Where the main host wants the companion. One that is somewhere else has to close, and the pane only opens once it
     * is named here: until then the screens of the last companion may still be on their way.
     */
    internal var companionWanted by mutableStateOf<CompanionPlace?>(null)

    /** Outlives the companion: Android destroys it before the main display learns that a display is gone. */
    internal var companionScreens: OpenedScreens? = null

    /** To be opened on the main display, from where they move on to a new companion. */
    internal fun takeLeftBehind(place: CompanionPlace?): List<Screen> {
        val screens = companionScreens?.leftBehindFor(place).orEmpty()
        if (screens.isNotEmpty()) companionScreens = null
        return screens
    }

    /**
     * The pane is gone, and so are its saved states. It can be back before the main host has taken the screens: while
     * the reader covers the app, no frame is drawn, but folding the device still divides the window again.
     */
    internal fun paneClosed() {
        companionScreens = companionScreens?.let { if (it.place == CompanionPlace.Pane) it.copy(closed = true) else it }
    }

    private var selectedTab by mutableStateOf<Tab>(LibraryTab)

    private var lastTabNavigator by mutableStateOf<TabNavigator?>(null)

    /** The tabs of the main display, null while it shows something that has no tab bar on the companion either. */
    internal val tabNavigator: TabNavigator?
        get() = lastTabNavigator.takeIf {
            shownOnMain is HomeScreen || panel == CompanionPanel.BROWSE || panel == CompanionPanel.SEARCH
        }

    /** Chosen while a screen covered the tabs of the main display. */
    private var tabWanted by mutableStateOf<Tab?>(null)

    /** Closes what covers the tabs of the main display. */
    internal fun openTab(tab: Tab) {
        val covered = main?.navigator?.takeIf { shownOnMain !is HomeScreen }
        if (covered == null) {
            lastTabNavigator?.current = tab
        } else {
            tabWanted = tab
            covered.popUntilRoot()
        }
    }

    /** Null while Browse is not in front. It stays while Browse is only covered by a screen of its own. */
    internal var browse by mutableStateOf<BrowseOnMain?>(null)
        private set

    private var browsePageWanted by mutableStateOf<Int?>(null)

    internal val browsePage: Int
        get() = BrowsePages.of(shownOnMain, browsePageWanted ?: browse?.pager?.targetPage)

    /** Whether the panel of Browse, of a source or of a search shows the field to type in. */
    internal var browseTyping by mutableStateOf(false)

    /** Null while no global search is open on the main display. */
    internal var globalSearch by mutableStateOf<GlobalSearchViewModel?>(null)
        private set

    private val resultRequests =
        MutableSharedFlow<Long>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** What the library panel shows. Here, because the tab bar can be outside of the panel. */
    internal var libraryView by mutableStateOf(LibraryView.TITLES)

    /** What the panel of More shows. Here, because the list of the main display can ask for it. */
    internal var moreView by mutableStateOf(MoreView.STATISTICS)

    /** Counts how often the main display asked for a view, so that one that is already open goes back to its start. */
    internal var moreRequests by mutableIntStateOf(0)
        private set

    /** The title whose days the history panel shows next. It may still have to open. */
    internal var titleInHistory by mutableStateOf<Long?>(null)

    /** False while titles are selected. Mihon has no tab bar then, and the one on the companion does not react. */
    internal var tabsEnabled by mutableStateOf(true)
        private set

    /** For settings that differ by the orientation of the main display. */
    var mainConfiguration by mutableStateOf<Configuration?>(null)
        private set

    /** Null while the library is not shown or has no titles. */
    var library by mutableStateOf<LibraryOnMain?>(null)
        private set

    /** Null while the updates are not shown or not loaded yet. */
    var updates by mutableStateOf<UpdatesOnMain?>(null)
        private set

    /** Whether the updates panel says when the library was updated. Its place can be taken by the downloads. */
    var showsLastUpdate by mutableStateOf(false)
        internal set

    /** As from the toolbar of the main display, which also shows the message about it. */
    internal var updateLibrary: (suspend () -> Boolean)? = null
        private set

    /** Null while no source is open on the main display. */
    var source by mutableStateOf<BrowseSourceViewModel?>(null)
        private set

    // Without a replay, so that a request without a library to answer it is lost
    private val categoryRequests =
        MutableSharedFlow<Long>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private val dayRequests =
        MutableSharedFlow<LocalDate>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    // Kept until there is a history to answer it: a title of the statistics opens its tab first
    private val historyRequests = Channel<LocalDate>(Channel.CONFLATED)

    /** As with the heart in the list of the main display, which also asks there about duplicates and categories. */
    internal var addToLibrary: ((mangaId: Long) -> Unit)? = null
        private set

    val shownOnMain: Screen?
        get() = main?.let { CompanionRouting.shownOnMain(it.navigator.items) }

    val panel: CompanionPanel
        get() = CompanionRouting.panelFor(shownOnMain ?: HomeScreen, selectedTab)

    /** Hook for [HomeScreen], whose tabs have a navigator of their own. */
    @Composable
    fun ReportSelectedTab(tab: Tab) {
        val configuration = LocalConfiguration.current
        SideEffect {
            selectedTab = tab
            mainConfiguration = configuration
        }
        val tabs = LocalTabNavigator.current
        DisposableEffect(tabs) {
            lastTabNavigator = tabs
            tabWanted?.let { tabs.current = it }
            tabWanted = null
            onDispose { if (lastTabNavigator === tabs && shownOnMain is HomeScreen) lastTabNavigator = null }
        }
    }

    /** Hook for the main display, which leaves out the tab bar and other controls while the companion has them. */
    @Composable
    fun hasControls(): Boolean {
        val companion = companion
        val state = companion?.lifecycle?.currentStateFlow?.collectAsState()?.value
        return TabBarRules.leavesMain(
            target = LocalCompanionTarget.current.place,
            companion = companion?.place,
            companionVisible = state?.isAtLeast(Lifecycle.State.STARTED) == true,
        )
    }

    /**
     * Hook for [MoreTab], whose downloads and statistics have a place in the panel.
     *
     * @return False without a panel in sight. The main display then opens its own screen.
     */
    fun showInMore(view: MoreView): Boolean {
        val companion = companion ?: return false
        val visible = companion.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        if (!TabBarRules.hasPanel(companionWanted, companion.place, visible)) return false
        // The panel lies under the screens
        if (companion.navigator.canPop) companion.navigator.popUntilRoot()
        moreView = view
        moreRequests++
        return true
    }

    /** Opens the history on the main display, and the days of a title in its panel. */
    internal fun showTitleInHistory(mangaId: Long) {
        val tabs = tabNavigator ?: return
        titleInHistory = mangaId
        tabs.current = HistoryTab
    }

    /** Hook for [HomeScreen], whose tabs hide the bar while something is selected. */
    fun reportTabBarWanted(wanted: Boolean) {
        tabsEnabled = wanted
    }

    /** @return Whether the key belongs to the tab bar on the companion. */
    internal fun changeTab(event: KeyEvent): Boolean {
        // Behind the reader the keys belong to the reader
        if (main?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) != true) return false
        val tabs = tabNavigator ?: return false
        val selected = HomeScreen.TABS.indexOfFirst { it::class == tabs.current::class }
        val next = TabBarRules.tabAfter(event.keyCode, selected, HomeScreen.TABS.size) ?: return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && tabsEnabled && next != selected) {
            // The panel of the tab lies under the screens, as with a tap on the bar
            companion?.navigator?.takeIf { it.canPop }?.popUntilRoot()
            openTab(HomeScreen.TABS[next])
        }
        return true
    }

    /** Behind the status bar of the main window, null while there is nothing to match. */
    internal var statusBarColor by mutableStateOf<Color?>(null)
        private set

    /** Hook for MainActivity, whose banners reach behind the status bar and decide the color of its icons. */
    @Composable
    fun ReportStatusBarColor(color: Color) {
        SideEffect { statusBarColor = color }
    }

    /** Brings a page of Browse to the front, and closes what covers it. */
    internal fun showBrowsePage(page: Int) {
        val covered = main?.navigator?.takeIf { shownOnMain !is HomeScreen }
        if (covered == null) {
            browse?.pager?.requestScrollToPage(page)
        } else {
            browsePageWanted = page
            covered.popUntilRoot()
        }
    }

    /** Hook for Browse. */
    @Composable
    fun BrowseHook(pager: PagerState, extensions: ExtensionsViewModel) {
        DisposableEffect(pager, extensions) {
            val shown = BrowseOnMain(pager, extensions)
            browse = shown
            browsePageWanted?.let(pager::requestScrollToPage)
            browsePageWanted = null
            onDispose { if (browse === shown && (main == null || panel != CompanionPanel.BROWSE)) browse = null }
        }
    }

    /** Asks the global search on the main display to scroll to the results of a source. */
    internal fun showResults(sourceId: Long) {
        resultRequests.tryEmit(sourceId)
    }

    /**
     * Hook for the global search.
     *
     * @return To be called with every search, so that the companion can offer it again.
     */
    @Composable
    fun GlobalSearchHook(viewModel: GlobalSearchViewModel, listState: LazyListState): (String?) -> Unit {
        DisposableEffect(viewModel) {
            globalSearch = viewModel
            onDispose { if (globalSearch === viewModel) globalSearch = null }
        }
        LaunchedEffect(listState) {
            resultRequests.collectLatest { id ->
                val index = viewModel.state.value.filteredItems.keys.indexOfFirst { it.id == id }
                if (index >= 0) listState.animateScrollToItem(index)
            }
        }
        val searches = rememberSearchHistory()
        LaunchedEffect(viewModel) { searches.record(viewModel.state.value.searchQuery) }
        val scope = rememberCoroutineScope()
        return remember(searches) { { query -> scope.launch { searches.record(query) } } }
    }

    /** Hook for an open source, whose filters belong to its screen. */
    @Composable
    fun SourceHook(viewModel: BrowseSourceViewModel) {
        DisposableEffect(viewModel) {
            source = viewModel
            onDispose { if (source === viewModel) source = null }
        }
        val searches = rememberSearchHistory()
        LaunchedEffect(viewModel) {
            viewModel.state.map { (it.listing as? BrowseSourceViewModel.Listing.Search)?.query to it.source?.id }
                .distinctUntilChanged()
                .collect { (query, sourceId) -> searches.record(query, sourceId) }
        }
    }

    /** Asks the library on the main display to bring a category to the front. */
    fun showCategory(category: Category) {
        categoryRequests.tryEmit(category.id)
    }

    /**
     * Hook for the library, whose pager decides which category is in front. The page has to be scrolled from here:
     * the companion has a composition and a frame clock of its own.
     */
    @Composable
    fun LibraryHook(
        categories: List<Category>,
        pagerState: PagerState,
        searchQuery: String?,
        hasActiveFilters: Boolean,
        getItemsForCategory: (Category) -> List<LibraryItem>,
    ) {
        if (companion == null) return

        // The lambda reads state of the library and stays the same object when filters change the titles
        val shown by remember(categories, pagerState, searchQuery, hasActiveFilters, getItemsForCategory) {
            derivedStateOf {
                // Where the pager is going, or a jump would show every category on the way
                val active = categories.getOrNull(pagerState.targetPage)
                LibraryOnMain(
                    categories = categories,
                    active = active,
                    titles = active?.let(getItemsForCategory).orEmpty().map { it.libraryManga },
                    query = searchQuery,
                    found = categories.takeUnless { searchQuery.isNullOrEmpty() }.orEmpty()
                        .flatMap(getItemsForCategory)
                        .map { it.libraryManga }
                        .distinctBy { it.id },
                    isFiltered = hasActiveFilters,
                )
            }
        }
        DisposableEffect(shown) {
            val reported = shown
            library = reported
            onDispose { if (library === reported) library = null }
        }

        val currentCategories by rememberUpdatedState(categories)
        LaunchedEffect(pagerState) {
            categoryRequests.collectLatest { id ->
                val page = currentCategories.indexOfFirst { it.id == id }
                if (page >= 0) pagerState.animateScrollToPage(page)
            }
        }
    }

    /** Asks the updates on the main display to scroll to a day. */
    internal fun showDay(date: LocalDate) {
        dayRequests.tryEmit(date)
    }

    /**
     * Hook for the updates.
     *
     * @param itemsBefore How many items of the list stand above the updates.
     */
    @Composable
    fun UpdatesHook(
        state: UpdatesViewModel.State,
        listState: LazyListState,
        itemsBefore: Int,
        lastUpdated: Long,
        onUpdateLibrary: suspend () -> Boolean,
    ) {
        if (companion == null) return

        val chapters = remember(state.items) { state.items.map { it.update } }
        val shown = UpdatesOnMain(chapters, state.hasActiveFilters, lastUpdated).takeUnless { state.isLoading }
        DisposableEffect(shown) {
            updates = shown
            onDispose { if (updates === shown) updates = null }
        }
        DisposableEffect(onUpdateLibrary) {
            updateLibrary = onUpdateLibrary
            onDispose { if (updateLibrary === onUpdateLibrary) updateLibrary = null }
        }

        val currentState by rememberUpdatedState(state)
        val currentItemsBefore by rememberUpdatedState(itemsBefore)
        LaunchedEffect(listState) {
            dayRequests.collectLatest { date ->
                val header = currentState.getUiModel().indexOf(UpdatesUiModel.Header(date))
                if (header >= 0) listState.animateScrollToItem(header + currentItemsBefore)
            }
        }
    }

    /** Asks the history on the main display to scroll to a day, or to the next older one in its list. */
    internal fun showInHistory(date: LocalDate) {
        historyRequests.trySend(date)
    }

    /** Hook for the history. */
    @Composable
    fun HistoryHook(
        list: List<HistoryUiModel>?,
        listState: LazyListState,
        onAddToLibrary: (mangaId: Long) -> Unit,
    ) {
        if (companion == null) return

        DisposableEffect(onAddToLibrary) {
            addToLibrary = onAddToLibrary
            onDispose { if (addToLibrary === onAddToLibrary) addToLibrary = null }
        }

        val currentList by rememberUpdatedState(list)
        LaunchedEffect(listState) {
            historyRequests.receiveAsFlow().collectLatest { date ->
                // The view model starts with an empty list
                val items = snapshotFlow { currentList.orEmpty() }.first { it.isNotEmpty() }
                val headers = items.filterIsInstance<HistoryUiModel.Header>()
                val header = HistoryCalendar.header(headers.map { it.date }, date) ?: return@collectLatest
                listState.animateScrollToItem(items.indexOf(HistoryUiModel.Header(header)))
            }
        }
    }
}

/** Hook for screens that hand something to the screen they were opened from. */
fun Navigator.screenBelow(): Screen =
    CompanionRouting.screenBelow(items, CompanionHomeScreen, CompanionBridge.shownOnMain)
