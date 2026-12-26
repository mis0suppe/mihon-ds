package mihon.dualscreen.companion

import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LibraryLayoutTest {

    private fun display(width: Int, height: Int) = LibraryLayout.of(width, height, inPane = false)

    private val LibraryLayout.height get() = top + stage + LibraryLayout.TABS + strip + LibraryLayout.GAPS

    @Test
    fun `title and covers fit on a display of any shape`() {
        for (width in 320..1300 step 20) {
            for (height in 258..1300) {
                val layout = display(width, height)
                layout.height shouldBeLessThanOrEqual height
                if (layout.showsSettings) height - layout.height shouldBeGreaterThanOrEqual 160
            }
        }
    }

    @Test
    fun `a column of buttons is never higher than the stage`() {
        for (height in 200..1300) {
            val layout = display(540, height)
            if (layout.buttons == StageButtons.COLUMN) layout.stage shouldBeGreaterThanOrEqual 156
        }
    }

    @Test
    fun `the AYN Thor has the layout of the mockup`() {
        display(537, 404) shouldBe
            LibraryLayout(20, 16, 200, 114, StageButtons.COLUMN, showsDetails = true, showsSettings = false)
    }

    @Test
    fun `a low display has its buttons in one row`() {
        display(426, 256).buttons shouldBe StageButtons.ROW
        display(480, 296).buttons shouldBe StageButtons.ROW
    }

    @Test
    fun `a narrow display leaves the details to the cover, so that the text of the button fits`() {
        display(360, 476).run {
            buttons shouldBe StageButtons.COLUMN
            showsDetails shouldBe false
        }
        display(411, 480).showsDetails shouldBe false
        display(480, 480).showsDetails shouldBe true
        // The buttons in the corner leave the whole row
        display(360, 576).showsDetails shouldBe true
        display(426, 256).showsDetails shouldBe false
    }

    @Test
    fun `a high display shows the settings and needs no button for them`() {
        display(411, 830) shouldBe
            LibraryLayout(14, 16, 180, 114, StageButtons.CORNER, showsDetails = true, showsSettings = true)
        display(1280, 736).showsSettings shouldBe true
        // The smallest phone
        display(360, 576).showsSettings shouldBe true
    }

    @Test
    fun `side by side the settings are always there, on a low window below the edge`() {
        LibraryLayout.of(640, 720, inPane = true).showsSettings shouldBe true
        LibraryLayout.of(457, 370, inPane = true).run {
            showsSettings shouldBe true
            height shouldBeLessThanOrEqual 370
        }
    }
}
