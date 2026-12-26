package mihon.dualscreen.companion

import cafe.adriel.voyager.core.screen.Screen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.stats.StatsScreen
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class OpenTitleTest {

    @Test
    fun `without a companion no title is open`() {
        OpenTitle.of(null) shouldBe null
    }

    @Test
    fun `the panel alone has no title`() {
        OpenTitle.of(listOf<Screen>(CompanionHomeScreen)) shouldBe null
    }

    @Test
    fun `the page of a title marks it`() {
        OpenTitle.of(listOf(CompanionHomeScreen, MangaScreen(3L))) shouldBe 3L
    }

    @Test
    fun `the newest of several titles counts`() {
        OpenTitle.of(listOf(CompanionHomeScreen, MangaScreen(3L), MangaScreen(5L))) shouldBe 5L
    }

    @Test
    fun `a screen that was opened from the title keeps the mark`() {
        OpenTitle.of(listOf(CompanionHomeScreen, MangaScreen(3L), StatsScreen())) shouldBe 3L
    }
}
