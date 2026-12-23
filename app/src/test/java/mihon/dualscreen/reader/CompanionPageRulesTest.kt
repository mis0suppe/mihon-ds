package mihon.dualscreen.reader

import io.kotest.matchers.shouldBe
import mihon.dualscreen.display.DisplayArrangement
import mihon.dualscreen.display.DisplayArrangement.ABOVE
import mihon.dualscreen.display.DisplayArrangement.BELOW
import mihon.dualscreen.display.DisplayArrangement.LEFT
import mihon.dualscreen.display.DisplayArrangement.RIGHT
import org.junit.jupiter.api.Test

class CompanionPageRulesTest {

    // The pager holds its items from left to right, so right to left the first page is the last item
    private val leftToRight = listOf("p1", "p2", "p3")
    private val rightToLeft = leftToRight.reversed()

    private fun companion(page: String, arrangement: DisplayArrangement, rtl: Boolean) =
        (if (rtl) rightToLeft else leftToRight).let { items ->
            CompanionPageRules.companionPosition(items.indexOf(page), items.size, arrangement, rtl)?.let(items::get)
        }

    @Test
    fun `below shows the next page in both directions`() {
        companion("p1", BELOW, rtl = false) shouldBe "p2"
        companion("p1", BELOW, rtl = true) shouldBe "p2"
    }

    @Test
    fun `above shows the previous page in both directions`() {
        companion("p2", ABOVE, rtl = false) shouldBe "p1"
        companion("p2", ABOVE, rtl = true) shouldBe "p1"
    }

    @Test
    fun `beside, the pages lie as in a book`() {
        companion("p2", RIGHT, rtl = false) shouldBe "p3"
        companion("p2", LEFT, rtl = false) shouldBe "p1"
        companion("p2", RIGHT, rtl = true) shouldBe "p1"
        companion("p2", LEFT, rtl = true) shouldBe "p3"
    }

    @Test
    fun `there is nothing before the first and after the last page`() {
        companion("p3", BELOW, rtl = false) shouldBe null
        companion("p3", BELOW, rtl = true) shouldBe null
        companion("p1", LEFT, rtl = false) shouldBe null
        companion("p1", RIGHT, rtl = true) shouldBe null
    }

    @Test
    fun `there is no page while the chapter is loading`() {
        CompanionPageRules.companionPosition(0, 0, BELOW, rightToLeft = false) shouldBe null
        CompanionPageRules.companionPosition(0, 0, RIGHT, rightToLeft = true) shouldBe null
    }

    // Chapter 1 with four pages, a transition, chapter 2 with two pages
    private val chapters = listOf(1L, 1L, 1L, 1L, null, 2L, 2L)

    @Test
    fun `a tap turns two pages`() {
        CompanionPageRules.turnedPosition(0, chapters, rightToLeft = false) shouldBe 2
        CompanionPageRules.turnedPosition(1, chapters, rightToLeft = false) shouldBe 3
    }

    @Test
    fun `with one page left a tap turns only that page, so that it counts as read`() {
        CompanionPageRules.turnedPosition(2, chapters, rightToLeft = false) shouldBe 3
    }

    @Test
    fun `a tap stops at the page that completes the chapter, even when its second half follows`() {
        // Page 2 is the last one and split: only its first half counts
        val items = listOf(1L, 1L, 1L, null)
        CompanionPageRules.turnedPosition(0, items, rightToLeft = false, completesChapter = { it == 1 }) shouldBe 1
        CompanionPageRules.turnedPosition(1, items, rightToLeft = false, completesChapter = { it == 1 }) shouldBe 2
        CompanionPageRules.turnedPosition(0, items, rightToLeft = false, completesChapter = { false }) shouldBe 2
    }

    @Test
    fun `a tap never skips a transition or the start of a chapter`() {
        CompanionPageRules.turnedPosition(3, chapters, rightToLeft = false) shouldBe 4
        CompanionPageRules.turnedPosition(4, chapters, rightToLeft = false) shouldBe 5
        // Without a transition between them
        CompanionPageRules.turnedPosition(0, listOf(1L, 2L, 2L), rightToLeft = false) shouldBe 1
        CompanionPageRules.turnedPosition(0, listOf(1L, 1L, 2L), rightToLeft = false) shouldBe 1
    }

    @Test
    fun `right to left a tap leads the other way through the items`() {
        val items = chapters.reversed()
        CompanionPageRules.turnedPosition(6, items, rightToLeft = true) shouldBe 4
        CompanionPageRules.turnedPosition(4, items, rightToLeft = true) shouldBe 3
        CompanionPageRules.turnedPosition(3, items, rightToLeft = true) shouldBe 2
        CompanionPageRules.turnedPosition(2, items, rightToLeft = true) shouldBe 1
    }

    @Test
    fun `after the last item a tap does nothing`() {
        CompanionPageRules.turnedPosition(6, chapters, rightToLeft = false) shouldBe null
        CompanionPageRules.turnedPosition(0, chapters.reversed(), rightToLeft = true) shouldBe null
        CompanionPageRules.turnedPosition(0, emptyList(), rightToLeft = false) shouldBe null
    }

    @Test
    fun `split pages start with the half that is read first`() {
        CompanionPageRules.showsLeftHalf(second = false, leftToRight = true, inverted = false) shouldBe true
        CompanionPageRules.showsLeftHalf(second = true, leftToRight = true, inverted = false) shouldBe false
        CompanionPageRules.showsLeftHalf(second = false, leftToRight = false, inverted = false) shouldBe false
        CompanionPageRules.showsLeftHalf(second = true, leftToRight = false, inverted = false) shouldBe true
        CompanionPageRules.showsLeftHalf(second = false, leftToRight = false, inverted = true) shouldBe true
    }
}
