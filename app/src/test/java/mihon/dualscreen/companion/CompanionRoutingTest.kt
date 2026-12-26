package mihon.dualscreen.companion

import androidx.compose.runtime.Composable
import cafe.adriel.voyager.core.screen.Screen
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionFilterScreen
import eu.kanade.tachiyomi.ui.browse.extension.details.ExtensionDetailsScreen
import eu.kanade.tachiyomi.ui.browse.extension.details.SourcePreferencesScreen
import eu.kanade.tachiyomi.ui.browse.migration.manga.MigrateMangaScreen
import eu.kanade.tachiyomi.ui.browse.migration.search.MigrateSearchScreen
import eu.kanade.tachiyomi.ui.browse.source.SourcesFilterScreen
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.category.CategoryScreen
import eu.kanade.tachiyomi.ui.deeplink.DeepLinkScreen
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.manga.notes.MangaNotesScreen
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.more.NewUpdateScreen
import eu.kanade.tachiyomi.ui.more.OnboardingScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.stats.StatsScreen
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import mihon.feature.migration.config.MigrationConfigScreen
import mihon.feature.migration.list.MigrationListScreen
import mihon.feature.support.SupportUsScreen
import mihon.feature.upcoming.UpcomingScreen
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga

class CompanionRoutingTest {

    private val manga = MangaScreen(1)
    private val source = BrowseSourceScreen(1, null)
    private val search = GlobalSearchScreen("query")

    private val opensOnCompanion = listOf(
        manga,
        MangaNotesScreen(Manga.create()),
        SettingsScreen(),
        StatsScreen(),
        CategoryScreen(),
        DownloadQueueScreen,
        UpcomingScreen(),
        RestoreBackupScreen("uri"),
        SourcesFilterScreen(),
        SourcePreferencesScreen(1),
        ExtensionFilterScreen(),
        ExtensionStoresScreen(),
    )

    private val idles = listOf(
        search,
        DeepLinkScreen("query"),
        MigrateMangaScreen(1),
        MigrateSearchScreen(1),
        MigrationConfigScreen(1),
        MigrationListScreen(listOf(1), null),
        WebViewScreen("url"),
        ExtensionDetailsScreen("package"),
        NewUpdateScreen("version", "changes", "release", "download"),
        SupportUsScreen(),
        UnknownScreen,
    )

    @Test
    fun `detail screens leave the main display and stay on the companion`() {
        opensOnCompanion.forEach { screen ->
            withClue(screen::class.simpleName) {
                CompanionRouting.leavingMain(listOf(HomeScreen, screen)) shouldBe listOf(screen)
                CompanionRouting.leavingCompanion(listOf(UnknownScreen, screen)) shouldBe emptyList()
            }
        }
    }

    @Test
    fun `everything else stays on the main display and leaves the companion`() {
        (idles + source + OnboardingScreen()).forEach { screen ->
            withClue(screen::class.simpleName) {
                CompanionRouting.leavingMain(listOf(HomeScreen, screen)) shouldBe emptyList()
                CompanionRouting.leavingCompanion(listOf(UnknownScreen, manga, screen)) shouldBe listOf(screen)
            }
        }
    }

    @Test
    fun `the newest screens leave together and in order`() {
        val notes = MangaNotesScreen(Manga.create())

        CompanionRouting.leavingMain(listOf(HomeScreen, manga, notes)) shouldBe listOf(manga, notes)
        CompanionRouting.leavingMain(listOf(HomeScreen, manga, search, notes)) shouldBe listOf(notes)
    }

    @Test
    fun `the root of a display never leaves it`() {
        CompanionRouting.leavingMain(listOf(manga)) shouldBe emptyList()
        CompanionRouting.leavingCompanion(listOf(UnknownScreen)) shouldBe emptyList()
    }

    @Test
    fun `the main display keeps its screen while newer ones wait for their move`() {
        CompanionRouting.shownOnMain(listOf(HomeScreen, source, manga)) shouldBe source
        CompanionRouting.shownOnMain(listOf(HomeScreen, manga, SettingsScreen())) shouldBe HomeScreen
        CompanionRouting.shownOnMain(listOf(HomeScreen, manga, search)) shouldBe search
        CompanionRouting.shownOnMain(listOf(manga)) shouldBe manga
    }

    @Test
    fun `the companion keeps its screen while newer ones wait for their move`() {
        CompanionRouting.shownOnCompanion(listOf(UnknownScreen, manga, search)) shouldBe manga
        CompanionRouting.shownOnCompanion(listOf(UnknownScreen, search)) shouldBe UnknownScreen
        CompanionRouting.shownOnCompanion(listOf(UnknownScreen)) shouldBe UnknownScreen
    }

    @Test
    fun `on the home screen the panel follows the tab`() {
        mapOf(
            LibraryTab to CompanionPanel.LIBRARY,
            UpdatesTab to CompanionPanel.UPDATES,
            HistoryTab to CompanionPanel.HISTORY,
            BrowseTab to CompanionPanel.BROWSE,
            MoreTab to CompanionPanel.MORE,
        ).forEach { (tab, panel) -> CompanionRouting.panelFor(HomeScreen, tab) shouldBe panel }
    }

    @Test
    fun `an open source and onboarding have their own panel whatever the tab`() {
        CompanionRouting.panelFor(source, BrowseTab) shouldBe CompanionPanel.SOURCE
        CompanionRouting.panelFor(OnboardingScreen(), LibraryTab) shouldBe CompanionPanel.LOGO
    }

    @Test
    fun `the global search has its own panel`() {
        CompanionRouting.panelFor(GlobalSearchScreen("a"), LibraryTab) shouldBe CompanionPanel.SEARCH
    }

    @Test
    fun `Browse stays under the screens it opens on the main display`() {
        CompanionRouting.panelFor(MigrateMangaScreen(1), BrowseTab) shouldBe CompanionPanel.BROWSE
        CompanionRouting.panelFor(ExtensionDetailsScreen("a"), BrowseTab) shouldBe CompanionPanel.BROWSE
    }

    @Test
    fun `any other screen gets the default panel instead of an empty display`() {
        val ownPanel = listOf(GlobalSearchScreen::class, MigrateMangaScreen::class, ExtensionDetailsScreen::class)
        idles.filterNot { it::class in ownPanel }.forEach { screen ->
            withClue(screen::class.simpleName) {
                CompanionRouting.panelFor(screen, BrowseTab) shouldBe CompanionPanel.DEFAULT
            }
        }
    }

    @Test
    fun `a screen that nests its own pages has to be gone before the same kind opens again`() {
        CompanionRouting.mustCloseFirst(open = listOf(SettingsScreen()), next = listOf(SettingsScreen())) shouldBe true
        CompanionRouting.mustCloseFirst(
            open = listOf(manga, DownloadQueueScreen),
            next = listOf(DownloadQueueScreen),
        ) shouldBe
            true
        CompanionRouting.mustCloseFirst(open = listOf(manga), next = listOf(MangaScreen(2))) shouldBe false
        CompanionRouting.mustCloseFirst(open = listOf(manga), next = listOf(SettingsScreen())) shouldBe false
        CompanionRouting.mustCloseFirst(open = emptyList(), next = listOf(SettingsScreen())) shouldBe false
    }

    @Test
    fun `turning incognito off closes a source manga, even under other screens`() {
        val sourceManga = MangaScreen(1, fromSource = true)
        val notes = MangaNotesScreen(Manga.create())

        CompanionRouting.closesWithIncognito(listOf(UnknownScreen, sourceManga)) shouldBe true
        CompanionRouting.closesWithIncognito(listOf(UnknownScreen, sourceManga, notes)) shouldBe true
        CompanionRouting.closesWithIncognito(listOf(UnknownScreen, manga, notes)) shouldBe false
    }

    @Test
    fun `under the first companion screen lies what the main display shows`() {
        val root = UnknownScreen

        CompanionRouting.screenBelow(listOf(root, manga), root, shownOnMain = source) shouldBe source
        CompanionRouting.screenBelow(listOf(root, manga, manga), root, shownOnMain = source) shouldBe manga
        CompanionRouting.screenBelow(listOf(HomeScreen, manga), root, shownOnMain = source) shouldBe HomeScreen
        CompanionRouting.screenBelow(listOf(root, manga), root, shownOnMain = null) shouldBe root
    }

    @Test
    fun `screens stay with a companion that is only recreated`() {
        val onDisplay = OpenedScreens(CompanionPlace.OnDisplay(2), listOf(StatsScreen()))
        onDisplay.leftBehindFor(CompanionPlace.OnDisplay(2)) shouldBe emptyList()

        val inPane = OpenedScreens(CompanionPlace.Pane, listOf(StatsScreen()))
        inPane.leftBehindFor(CompanionPlace.Pane) shouldBe emptyList()
    }

    @Test
    fun `screens are left behind when the companion moves or has no place any more`() {
        val onDisplay = OpenedScreens(CompanionPlace.OnDisplay(2), listOf(StatsScreen()))
        onDisplay.leftBehindFor(CompanionPlace.OnDisplay(3)) shouldBe onDisplay.screens
        onDisplay.leftBehindFor(CompanionPlace.Pane) shouldBe onDisplay.screens
        onDisplay.leftBehindFor(null) shouldBe onDisplay.screens

        val inPane = OpenedScreens(CompanionPlace.Pane, listOf(StatsScreen()))
        inPane.leftBehindFor(CompanionPlace.OnDisplay(2)) shouldBe inPane.screens
        inPane.leftBehindFor(null) shouldBe inPane.screens
    }

    @Test
    fun `screens of a pane that was gone for a moment are left behind for the next one`() {
        val inPane = OpenedScreens(CompanionPlace.Pane, listOf(StatsScreen()))

        inPane.copy(closed = true).leftBehindFor(CompanionPlace.Pane) shouldBe inPane.screens
        inPane.copy(closed = true).leftBehindFor(null) shouldBe inPane.screens
    }

    private object UnknownScreen : Screen {
        private fun readResolve(): Any = UnknownScreen

        @Composable
        override fun Content() = Unit
    }
}
