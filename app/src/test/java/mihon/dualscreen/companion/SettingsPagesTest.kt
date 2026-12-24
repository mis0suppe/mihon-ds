package mihon.dualscreen.companion

import eu.kanade.presentation.more.settings.screen.SettingsAppearanceScreen
import eu.kanade.presentation.more.settings.screen.SettingsLibraryScreen
import eu.kanade.presentation.more.settings.screen.SettingsMainScreen
import eu.kanade.presentation.more.settings.screen.about.AboutScreen
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SettingsPagesTest {

    private val list = SettingsMainScreen
    private val page = SettingsLibraryScreen

    @Test
    fun `an open page comes along with the list under it`() {
        SettingsPages.restored(saved = listOf(list, page), start = list) shouldBe listOf(list, page)
    }

    @Test
    fun `beside the list the page stands alone`() {
        SettingsPages.restored(saved = listOf(list, page), start = SettingsAppearanceScreen) shouldBe listOf(page)
    }

    @Test
    fun `only the list open means the first page beside it`() {
        SettingsPages.restored(saved = listOf(list), start = SettingsAppearanceScreen) shouldBe
            listOf(SettingsAppearanceScreen)
    }

    @Test
    fun `a page that stood beside the list gets it underneath`() {
        SettingsPages.restored(saved = listOf(page), start = list) shouldBe listOf(list, page)
    }

    @Test
    fun `settings opened at a page keep it as their start`() {
        SettingsPages.restored(saved = listOf(AboutScreen), start = AboutScreen) shouldBe listOf(AboutScreen)
        SettingsPages.restored(saved = listOf(AboutScreen, page), start = AboutScreen) shouldBe
            listOf(AboutScreen, page)
    }
}
