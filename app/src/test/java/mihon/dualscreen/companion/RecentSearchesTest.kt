package mihon.dualscreen.companion

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class RecentSearchesTest {

    @Test
    fun `the newest search comes first and is there once`() {
        val searches = listOf("moon", "kite")
        RecentSearches.add(searches, "fox") shouldBe listOf("fox", "moon", "kite")
        RecentSearches.add(searches, " Kite ") shouldBe listOf("Kite", "moon")
        RecentSearches.add(searches, "  ") shouldBe searches
    }

    @Test
    fun `only the last eight are kept`() {
        val searches = (1..12).fold(emptyList<String>()) { list, number -> RecentSearches.add(list, "$number") }
        searches shouldBe (12 downTo 5).map { "$it" }
    }

    @Test
    fun `the order survives being stored`() {
        val searches = listOf("two words", "a, b", "ä")
        RecentSearches.read(RecentSearches.write(searches)) shouldBe searches
        RecentSearches.read(RecentSearches.write(emptyList())) shouldBe emptyList()
        RecentSearches.read(RecentSearches.write(RecentSearches.add(emptyList(), "a\nb"))) shouldBe listOf("a b")
    }
}
