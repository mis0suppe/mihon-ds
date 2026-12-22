package mihon.dualscreen.companion

import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.tab.Tab
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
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

/** What the companion shows while no screen is open on it. */
enum class CompanionPanel {
    LIBRARY,
    UPDATES,
    HISTORY,
    BROWSE,
    MORE,
    SOURCE,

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
        is OnboardingScreen -> CompanionPanel.LOGO
        else -> CompanionPanel.DEFAULT
    }

    /** An unknown screen, for example a new one from upstream, stays on the main display. */
    private fun opensOnCompanion(screen: Screen): Boolean = when (screen) {
        is MangaScreen,
        is MangaNotesScreen,
        is SettingsScreen,
        is StatsScreen,
        is CategoryScreen,
        is DownloadQueueScreen,
        is RestoreBackupScreen,
        -> true
        else -> false
    }
}
