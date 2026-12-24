package mihon.dualscreen.guided

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class PanelMapRulesTest {

    private fun panel(left: Int, top: Int, right: Int, bottom: Int) =
        PanelBox(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), confidence = 1f)

    @Test
    fun `a tall page is as high as the view and in the middle of it`() {
        PanelMapRules.place(panel(0, 0, 500, 1000), 500, 1000, viewWidth = 1000, viewHeight = 1000) shouldBe
            MapBox(left = 250f, top = 0f, width = 500f, height = 1000f)
    }

    @Test
    fun `a wide page is as wide as the view and in the middle of it`() {
        PanelMapRules.place(panel(0, 0, 2000, 1000), 2000, 1000, viewWidth = 1000, viewHeight = 1000) shouldBe
            MapBox(left = 0f, top = 250f, width = 1000f, height = 500f)
    }

    @Test
    fun `a panel keeps its place on the page`() {
        PanelMapRules.place(panel(100, 200, 300, 600), 500, 1000, viewWidth = 1000, viewHeight = 500) shouldBe
            MapBox(left = 425f, top = 100f, width = 100f, height = 200f)
    }

    @Test
    fun `a small page is enlarged`() {
        PanelMapRules.place(panel(10, 10, 20, 30), 100, 100, viewWidth = 1000, viewHeight = 1000) shouldBe
            MapBox(left = 100f, top = 100f, width = 100f, height = 200f)
    }

    @Test
    fun `without a page or a view there is no place`() {
        PanelMapRules.place(panel(0, 0, 1, 1), 0, 0, viewWidth = 1000, viewHeight = 1000) shouldBe null
        PanelMapRules.place(panel(0, 0, 1, 1), 100, 100, viewWidth = 0, viewHeight = 1000) shouldBe null
    }

    @Test
    fun `a panel inside another one lies on top and gets the tap`() {
        val inset = panel(400, 100, 500, 200)
        val large = panel(0, 0, 600, 600)
        val medium = panel(0, 600, 600, 900)
        PanelMapRules.layers(listOf(inset, large, medium)) shouldBe listOf(1, 2, 0)
    }
}
