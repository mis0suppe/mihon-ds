package mihon.dualscreen.companion

import io.kotest.matchers.shouldBe
import mihon.dualscreen.window.Halves
import mihon.dualscreen.window.WindowFold
import mihon.dualscreen.window.WindowLayout
import org.junit.jupiter.api.Test

class PaneRulesTest {

    private val options = PaneOptions(onFold = true, inWideWindows = false)
    private val wide = options.copy(inWideWindows = true)

    private val none = WindowLayout(fold = null)
    private val foldFlat = WindowLayout(WindowFold(left = 1038, right = 1038, vertical = true))
    private val duo = WindowLayout(WindowFold(left = 1350, right = 1434, vertical = true))

    private fun layout(
        width: Int,
        height: Int,
        window: WindowLayout? = none,
        options: PaneOptions = this.options,
        secondDisplay: Boolean = false,
        density: Float = 2f,
    ) = PaneRules.layout(width, height, density, window, options, secondDisplay)

    @Test
    fun `a flat fold and a hinge split the app around their bounds`() {
        layout(2076, 2152, foldFlat) shouldBe PaneLayout.Split(Halves(1038, 1038))
        layout(2784, 1800, duo) shouldBe PaneLayout.Split(Halves(1350, 1434))
    }

    @Test
    fun `a horizontal fold does not split`() {
        layout(1800, 2784, WindowLayout(WindowFold(0, 1800, vertical = false))) shouldBe PaneLayout.Single
    }

    @Test
    fun `a fold near the edge of the window leaves no room for a half`() {
        layout(1200, 1800, WindowLayout(WindowFold(200, 200, vertical = true))) shouldBe PaneLayout.Single
        layout(1200, 1800, WindowLayout(WindowFold(1000, 1084, vertical = true))) shouldBe PaneLayout.Single
    }

    @Test
    fun `without a fold only the setting for wide windows splits`() {
        layout(2560, 1600) shouldBe PaneLayout.Single
        layout(2560, 1600, options = wide) shouldBe PaneLayout.Split(Halves(1280, 1280))
        layout(1600, 2560, options = wide) shouldBe PaneLayout.Single
    }

    @Test
    fun `a wide window splits only when each half is as wide as a small phone`() {
        layout(1280, 800, options = wide) shouldBe PaneLayout.Split(Halves(640, 640))
        layout(1278, 800, options = wide) shouldBe PaneLayout.Single
    }

    @Test
    fun `the setting for folds leaves wide windows alone`() {
        layout(2784, 1800, duo, options.copy(onFold = false)) shouldBe PaneLayout.Single
        // The wide window still avoids the hinge
        layout(2784, 1800, duo, wide.copy(onFold = false)) shouldBe PaneLayout.Split(Halves(1350, 1434))
    }

    @Test
    fun `a second display in use wins`() {
        layout(2784, 1800, duo, wide, secondDisplay = true) shouldBe PaneLayout.Single
        layout(2784, 1800, window = null, options = wide, secondDisplay = true) shouldBe PaneLayout.Single
    }

    @Test
    fun `nothing is decided until the fold is known`() {
        layout(2784, 1800, window = null) shouldBe PaneLayout.Unknown
        layout(2784, 1800, window = null, options = wide) shouldBe PaneLayout.Unknown
    }

    @Test
    fun `without a setting that could split the fold does not matter`() {
        layout(2784, 1800, window = null, options = PaneOptions(false, false)) shouldBe PaneLayout.Single
    }

    @Test
    fun `a half looks like the window of a phone`() {
        PaneRules.halfSize(widthPx = 996, density = 2.625f, heightDp = 819, smallestDp = 790) shouldBe
            HalfSize(widthDp = 379, heightDp = 819, smallestDp = 379, landscape = false)
        PaneRules.halfSize(widthPx = 1350, density = 2.5f, heightDp = 400, smallestDp = 400) shouldBe
            HalfSize(widthDp = 540, heightDp = 400, smallestDp = 400, landscape = true)
    }

    @Test
    fun `a half never counts as a tablet when the whole window does not`() {
        // The user can turn off the tablet layout, which lowers the smallest width of the window
        PaneRules.halfSize(widthPx = 1600, density = 2f, heightDp = 1000, smallestDp = 719).smallestDp shouldBe 719
    }
}
