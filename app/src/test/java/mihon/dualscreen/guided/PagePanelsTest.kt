package mihon.dualscreen.guided

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class PagePanelsTest {

    private fun panel(left: Int, top: Int, right: Int, bottom: Int) =
        PanelBox(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), confidence = 1f)

    /** Two pages in one picture, each with one panel above the other. */
    private val topLeft = panel(50, 60, 900, 600)
    private val bottomLeft = panel(50, 700, 900, 1300)
    private val topRight = panel(1100, 60, 1950, 600)
    private val bottomRight = panel(1100, 700, 1950, 1300)

    private fun wide(turn: Int) = PagePanels(2000, 1400, listOf(topLeft, bottomLeft, topRight, bottomRight), turn)

    @Test
    fun `a page that is not turned keeps its panels`() {
        wide(turn = 0).inOrder(rightToLeft = true) shouldBe listOf(topRight, bottomRight, topLeft, bottomLeft)
    }

    @Test
    fun `a page turned to the right is read like the page before turning`() {
        wide(turn = 90).inOrder(rightToLeft = true) shouldBe listOf(
            panel(800, 1100, 1340, 1950),
            panel(100, 1100, 700, 1950),
            panel(800, 50, 1340, 900),
            panel(100, 50, 700, 900),
        )
        wide(turn = 90).inOrder(rightToLeft = false).first() shouldBe panel(800, 50, 1340, 900)
    }

    @Test
    fun `a page turned to the left is read like the page before turning`() {
        wide(turn = -90).inOrder(rightToLeft = true) shouldBe listOf(
            panel(60, 50, 600, 900),
            panel(700, 50, 1300, 900),
            panel(60, 1100, 600, 1950),
            panel(700, 1100, 1300, 1950),
        )
    }
}
