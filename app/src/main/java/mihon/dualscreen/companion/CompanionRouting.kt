package mihon.dualscreen.companion

import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.tab.Tab
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionFilterScreen
import eu.kanade.tachiyomi.ui.browse.extension.details.ExtensionDetailsScreen
import eu.kanade.tachiyomi.ui.browse.extension.details.SourcePreferencesScreen
import eu.kanade.tachiyomi.ui.browse.migration.manga.MigrateMangaScreen
import eu.kanade.tachiyomi.ui.browse.source.SourcesFilterScreen
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.category.CategoryScreen
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.manga.notes.MangaNotesScreen
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.more.OnboardingScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.stats.StatsScreen
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import mihon.feature.upcoming.UpcomingScreen

/** What the companion shows while no screen is open on it. */
enum class CompanionPanel {
    LIBRARY,
    UPDATES,
    HISTORY,
    BROWSE,
    MORE,
    SOURCE,
    SEARCH,

    /** For screens without a panel of their own, so that the companion is never empty. */
    DEFAULT,
    LOGO,
}

/**
 * Decides which display a screen belongs to. Only applies while there is a companion, and only to the screens of the
 * two top-level navigators: sub-pages of the settings stay inside [SettingsScreen].
 */
object CompanionRouting {

    /** The newest screens of the main display that belong on the companion, oldest first. */
    fun leavingMain(items: List<Screen>): List<Screen> = items.drop(1).takeLastWhile(::opensOnCompanion)

    /** The newest screens of the companion that belong on the main display, oldest first. */
    fun leavingCompanion(items: List<Screen>): List<Screen> = items.drop(1).takeLastWhile { !opensOnCompanion(it) }

    /** The screen the main display keeps showing while [leavingMain] waits for its move. */
    fun shownOnMain(items: List<Screen>): Screen = items[items.lastIndex - leavingMain(items).size]

    /** The counterpart of [shownOnMain] for [leavingCompanion]. */
    fun shownOnCompanion(items: List<Screen>): Screen = items[items.lastIndex - leavingCompanion(items).size]

    /** @param tab The selected tab of [HomeScreen]. */
    fun panelFor(shownOnMain: Screen, tab: Tab): CompanionPanel = when (shownOnMain) {
        is HomeScreen -> when (tab) {
            is LibraryTab -> CompanionPanel.LIBRARY
            is UpdatesTab -> CompanionPanel.UPDATES
            is HistoryTab -> CompanionPanel.HISTORY
            is BrowseTab -> CompanionPanel.BROWSE
            is MoreTab -> CompanionPanel.MORE
            else -> CompanionPanel.DEFAULT
        }
        is BrowseSourceScreen -> CompanionPanel.SOURCE
        is GlobalSearchScreen -> CompanionPanel.SEARCH
        is ExtensionDetailsScreen, is MigrateMangaScreen -> CompanionPanel.BROWSE
        is OnboardingScreen -> CompanionPanel.LOGO
        else -> CompanionPanel.DEFAULT
    }

    /**
     * Whether [open] has to leave the companion completely before [next] may appear. Two screens of one kind cannot
     * animate past each other when they share keys: singletons, and the nested pages of the settings. A manga can.
     */
    fun mustCloseFirst(open: List<Screen>, next: List<Screen>): Boolean =
        open.any { old -> old !is MangaScreen && next.any { it::class == old::class } }

    /** Unlike the main display, the companion stacks screens, so the manga need not be the newest one. */
    fun closesWithIncognito(items: List<Screen>): Boolean = items.any { it is MangaScreen && it.fromSource }

    /**
     * The screen under the newest one. The first screen on the companion was opened from the main display, so what
     * is shown there takes the place of the companion's [root].
     */
    fun screenBelow(items: List<Screen>, root: Screen, shownOnMain: Screen?): Screen {
        val below = items[items.lastIndex - 1]
        return if (below == root) shownOnMain ?: below else below
    }

    /** An unknown screen, for example a new one from upstream, stays on the main display. */
    private fun opensOnCompanion(screen: Screen): Boolean = when (screen) {
        is MangaScreen,
        is MangaNotesScreen,
        is SettingsScreen,
        is StatsScreen,
        is CategoryScreen,
        is DownloadQueueScreen,
        is UpcomingScreen,
        is RestoreBackupScreen,
        is SourcesFilterScreen,
        is SourcePreferencesScreen,
        is ExtensionFilterScreen,
        is ExtensionStoresScreen,
        -> true
        else -> false
    }
}
