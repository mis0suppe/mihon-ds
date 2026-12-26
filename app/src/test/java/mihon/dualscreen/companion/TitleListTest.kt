package mihon.dualscreen.companion

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class TitleListTest {

    /** Ids of the rows from the top, null for a gap in the numbers. */
    private val rows = listOf(5L, 4L, null, 2L, 1L)

    @Test
    fun `the row before the next chapter stays in sight`() {
        TitleList.chaptersFrom(rows, next = 4) shouldBe 1
        TitleList.chaptersFrom(rows, next = 1) shouldBe 4
    }

    @Test
    fun `nothing of the info shows when the next chapter is the first row`() {
        TitleList.chaptersFrom(rows, next = 5) shouldBe TitleList.CHAPTERS
    }

    @Test
    fun `without a next chapter in the list its first row is in front`() {
        TitleList.chaptersFrom(rows, next = null) shouldBe TitleList.CHAPTERS
        TitleList.chaptersFrom(rows, next = 9) shouldBe TitleList.CHAPTERS
        TitleList.chaptersFrom(emptyList(), next = 9) shouldBe TitleList.CHAPTERS
    }

    @Test
    fun `only a title that was started opens at its next chapter`() {
        TitleList.start(rows, next = 1, isStarted = true) shouldBe 4
        TitleList.start(rows, next = 1, isStarted = false) shouldBe TitleList.INFO
        // Read to its end
        TitleList.start(rows, next = null, isStarted = true) shouldBe TitleList.INFO
    }

    @Test
    fun `a filter that hides the next chapter opens the info`() {
        TitleList.start(rows, next = 9, isStarted = true) shouldBe TitleList.INFO
    }

    @Test
    fun `the tab follows the list`() {
        TitleList.isAtChapters(firstVisible = 0, canGoBack = false, canGoOn = true) shouldBe false
        TitleList.isAtChapters(firstVisible = 0, canGoBack = true, canGoOn = true) shouldBe false
        TitleList.isAtChapters(firstVisible = 3, canGoBack = true, canGoOn = true) shouldBe true
        // Too few chapters to get them to the top
        TitleList.isAtChapters(firstVisible = 0, canGoBack = true, canGoOn = false) shouldBe true
        TitleList.isAtChapters(firstVisible = 0, canGoBack = false, canGoOn = false) shouldBe false
    }
}
