package mihon.dualscreen.companion

import eu.kanade.tachiyomi.ui.browse.extension.details.ExtensionDetailsScreen
import eu.kanade.tachiyomi.ui.browse.migration.manga.MigrateMangaScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class BrowsePagesTest {

    @Test
    fun `the pager decides while nothing covers it`() {
        BrowsePages.of(HomeScreen, BrowsePages.EXTENSIONS) shouldBe BrowsePages.EXTENSIONS
        BrowsePages.of(HomeScreen, BrowsePages.MIGRATION) shouldBe BrowsePages.MIGRATION
    }

    @Test
    fun `without a pager Browse starts with the sources`() {
        BrowsePages.of(HomeScreen, null) shouldBe BrowsePages.SOURCES
        BrowsePages.of(null, null) shouldBe BrowsePages.SOURCES
    }

    @Test
    fun `the titles of a source belong to the migration, whatever the pager says`() {
        BrowsePages.of(MigrateMangaScreen(1), BrowsePages.SOURCES) shouldBe BrowsePages.MIGRATION
        BrowsePages.of(MigrateMangaScreen(1), null) shouldBe BrowsePages.MIGRATION
    }

    @Test
    fun `the details of an extension belong to the extensions`() {
        BrowsePages.of(ExtensionDetailsScreen("a"), BrowsePages.SOURCES) shouldBe BrowsePages.EXTENSIONS
    }
}
