package mihon.dualscreen.companion

import io.kotest.matchers.floats.shouldBeGreaterThanOrEqual
import io.kotest.matchers.floats.shouldBeLessThanOrEqual
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class UpdatesLayoutTest {

    private fun display(width: Int, height: Int, fontScale: Float = 1f) =
        UpdatesLayout.of(width, height, inPane = false, fontScale)

    @Test
    fun `everything fits on a display of any shape`() {
        for (width in 320..1300 step 20) {
            for (height in 244..1300) {
                val layout = display(width, height)
                layout.height shouldBeLessThanOrEqual height
                if (layout.showsSettings) height - layout.height shouldBeGreaterThanOrEqual 160
            }
        }
    }

    @Test
    fun `the AYN Thor has the layout of the mockup`() {
        display(537, 404).run {
            week shouldBe 72
            cards shouldBe 232
            tallCards shouldBe true
            showsSettings shouldBe false
            height shouldBe 404
        }
    }

    @Test
    fun `a low display has its cards in one row`() {
        display(426, 256).tallCards shouldBe false
        display(411, 347).tallCards shouldBe false
        display(411, 370).tallCards shouldBe true
        display(411, 370, fontScale = 1.3f).tallCards shouldBe false
    }

    @Test
    fun `cards only grow with a wide display`() {
        display(468, 474).cards shouldBe 232
        display(700, 474).cards shouldBe 280
    }

    @Test
    fun `a day is wide enough to be hit on the narrowest display`() {
        for (width in 360..1300) {
            val layout = display(width, 600)
            (width - 2 * layout.edge - 7 * layout.dayGap) / 8f shouldBeGreaterThanOrEqual 38f
        }
    }

    @Test
    fun `settings are always there side by side, and on a high display`() {
        UpdatesLayout.of(640, 720, inPane = true, 1f).showsSettings shouldBe true
        UpdatesLayout.of(457, 370, inPane = true, 1f).showsSettings shouldBe true
        display(411, 830).showsSettings shouldBe true
        display(1280, 736).showsSettings shouldBe true
    }

    @Test
    fun `the AYN Thor shows two of many titles and a part of the third`() {
        UpdatesLayout.cardWidth(497f, count = 3, tall = true).toInt() shouldBe 213
    }

    @Test
    fun `cards share the width, or the next one looks out`() {
        for (width in 300..1300) {
            for (tall in listOf(true, false)) {
                for (count in 1..12) {
                    val card = UpdatesLayout.cardWidth(width.toFloat(), count, tall)
                    val all = card * count + UpdatesLayout.CARD_GAP * (count - 1)
                    card shouldBeLessThanOrEqual width.toFloat()
                    if (all > width + 1) {
                        // Between a sixth and all but a sixth of the last visible one
                        val part = width / (card + UpdatesLayout.CARD_GAP) % 1
                        part shouldBeGreaterThanOrEqual 0.15f
                        part shouldBeLessThanOrEqual 0.85f
                    } else {
                        all shouldBeGreaterThanOrEqual width - 1f
                    }
                }
            }
        }
    }
}
