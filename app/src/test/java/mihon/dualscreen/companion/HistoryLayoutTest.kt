package mihon.dualscreen.companion

import io.kotest.matchers.floats.shouldBeGreaterThanOrEqual
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class HistoryLayoutTest {

    private fun display(width: Int, height: Int, fontScale: Float = 1f) = HistoryLayout.of(width, height, fontScale)

    @Test
    fun `everything fits on a display of any shape`() {
        for (fontScale in listOf(1f, 1.3f)) {
            for (width in 320..1300 step 20) {
                for (height in 244..1300) {
                    val layout = display(width, height, fontScale)
                    layout.calendarHeight shouldBeLessThanOrEqual height
                    layout.detailsWidth shouldBeGreaterThanOrEqual 130
                    if (layout.sideBySide) {
                        layout.calendarWidth + layout.gap + layout.detailsWidth + 2 * layout.edge shouldBe width
                    } else {
                        layout.height shouldBeLessThanOrEqual maxOf(height, layout.calendarHeight + 245)
                    }
                }
            }
        }
    }

    @Test
    fun `the AYN Thor has the layout of the mockup`() {
        display(537, 404).run {
            sideBySide shouldBe true
            calendarWidth shouldBe 310
            grid shouldBe 264
            showsBar shouldBe true
            trailCover shouldBe 165
            dayCover shouldBe 88
            largeDayCover shouldBe true
            shortLabels shouldBe false
        }
    }

    @Test
    fun `a low display gives the room of the bar to the days`() {
        display(426, 256).run {
            sideBySide shouldBe true
            showsBar shouldBe false
            // Six weeks
            (grid / 6f) shouldBeGreaterThanOrEqual 28f
        }
        display(640, 296).showsBar shouldBe false
    }

    @Test
    fun `a narrow day keeps the number of the chapter readable`() {
        display(411, 347).run {
            shortLabels shouldBe false
            dayCover shouldBe 64
        }
        display(411, 347, fontScale = 1.3f).shortLabels shouldBe true
        display(537, 404, fontScale = 1.3f).largeDayCover shouldBe false
        // Header, cover, button and gaps
        display(360, 576).run { details shouldBeGreaterThanOrEqual 45 + dayCover + 78 }
    }

    @Test
    fun `a long title does not push the button of the day out of sight`() {
        for ((width, height) in listOf(426 to 256, 640 to 296, 411 to 347, 360 to 576, 537 to 404)) {
            for (fontScale in listOf(1f, 1.3f)) {
                val layout = display(width, height, fontScale)
                // The day with the number of chapters, a title with its chapters, the button and the gaps
                val header = 40 * fontScale + 8
                val text = (20 * layout.dayTitleLines + 16) * fontScale + 4
                (layout.details - header - maxOf(text, layout.dayCover.toFloat()) - 78) shouldBeGreaterThanOrEqual 0f
            }
        }
    }

    @Test
    fun `halves and upright displays have the day below the month`() {
        display(400, 820).run {
            sideBySide shouldBe false
            grid shouldBe 330
        }
        display(640, 800).run {
            sideBySide shouldBe false
            wideDetails shouldBe true
        }
        display(360, 576).sideBySide shouldBe false
        display(468, 474).sideBySide shouldBe true
    }

    @Test
    fun `the podium stands next to the reading time only with room for both`() {
        display(537, 404).podiumBeside shouldBe true
        display(537, 404, fontScale = 1.3f).podiumBeside shouldBe false
        display(400, 820).podiumBeside shouldBe false
        display(640, 800).podiumBeside shouldBe true
    }

    @Test
    fun `the download bar leaves most of the display to the statistics`() {
        for (fontScale in listOf(1f, 1.3f)) {
            for (height in 200..1300) {
                val layout = display(540, height, fontScale)
                layout.downloadBar shouldBeGreaterThanOrEqual 48
                (layout.downloadBar + 2 * layout.downloadBarGap) shouldBeLessThanOrEqual height * 3 / 10
            }
        }
        display(537, 404).downloadBar shouldBe 56
        display(426, 256).downloadBar shouldBe 48
    }

    @Test
    fun `a low display has the titles read longest next to the time, also with a large font`() {
        display(426, 256).podiumBeside shouldBe true
        display(426, 256, fontScale = 1.3f).podiumBeside shouldBe true
        display(340, 256).podiumBeside shouldBe false
        // There is room for both below each other
        display(426, 700).podiumBeside shouldBe false
    }
}
