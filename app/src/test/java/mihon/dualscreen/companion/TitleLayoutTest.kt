package mihon.dualscreen.companion

import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class TitleLayoutTest {

    private val TitleLayout.sideHeight: Int
        get() {
            val back = if (backBesideCover) 0 else TitleLayout.BACK + TitleLayout.GAP
            return 2 * TitleLayout.TOP + back + coverHeight + 2 * TitleLayout.GAP + TitleLayout.PRIMARY +
                TitleLayout.BUTTON
        }

    @Test
    fun `the left column fits into every height`() {
        for (width in 320..1300 step 20) {
            for (height in 250..1300) {
                val layout = TitleLayout.of(width, height, fontScale = 1f)
                if (!layout.isHeader) layout.sideHeight shouldBeLessThanOrEqual height
            }
        }
    }

    @Test
    fun `the chapters always have room for a line of text`() {
        for (width in 320..1300 step 20) {
            for (height in 250..1300 step 10) {
                val layout = TitleLayout.of(width, height, fontScale = 1f)
                val list = if (layout.isHeader) {
                    width - 2 * layout.edge
                } else {
                    width - 2 * layout.edge - layout.gap - layout.side
                }
                list shouldBeGreaterThanOrEqual 220
            }
        }
    }

    @Test
    fun `the header leaves most of the height to the chapters`() {
        for (width in 320..480 step 10) {
            for (height in 250..1000 step 10) {
                val layout = TitleLayout.of(width, height, fontScale = 1f)
                if (layout.isHeader) {
                    val left = height - TitleLayout.TOP - layout.coverHeight - TitleLayout.TABS
                    left shouldBeGreaterThanOrEqual height / 3
                }
            }
        }
    }

    @Test
    fun `a cover keeps its shape and the column has room for three buttons`() {
        for (height in 250..1300) {
            val layout = TitleLayout.of(538, height, fontScale = 1f)
            layout.coverWidth shouldBe layout.coverHeight * 2 / 3
            layout.side shouldBeGreaterThanOrEqual layout.coverWidth
            layout.side shouldBeGreaterThanOrEqual 3 * TitleLayout.BUTTON
            if (layout.backBesideCover) {
                layout.side shouldBeGreaterThanOrEqual layout.coverWidth + TitleLayout.BACK
            }
        }
    }

    @Test
    fun `the second display of the Thor looks as in the mockup`() {
        val layout = TitleLayout.of(538, 468, fontScale = 1f)
        layout.isHeader shouldBe false
        layout.backBesideCover shouldBe false
        layout.side shouldBe 172
        layout.titleLines shouldBe 2
    }

    @Test
    fun `half of a foldable gets a header, half of a tablet does not`() {
        val foldable = TitleLayout.of(400, 820, fontScale = 1f)
        foldable.isHeader shouldBe true
        foldable.coverHeight shouldBe 180
        foldable.stacksButtons shouldBe true
        val tablet = TitleLayout.of(640, 800, fontScale = 1f)
        tablet.isHeader shouldBe false
        tablet.side shouldBe 200
    }

    @Test
    fun `a small phone has room for the label of the button`() {
        TitleLayout.of(360, 560, fontScale = 1f).stacksButtons shouldBe true
        TitleLayout.of(411, 335, fontScale = 1f).stacksButtons shouldBe false
    }

    @Test
    fun `large text takes a line from the title where there is no room`() {
        TitleLayout.of(400, 820, fontScale = 1f).titleLines shouldBe 2
        TitleLayout.of(400, 820, fontScale = 1.3f).titleLines shouldBe 1
        TitleLayout.of(427, 256, fontScale = 1f).titleLines shouldBe 1
    }
}
