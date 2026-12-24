package mihon.dualscreen.spread

import io.kotest.matchers.shouldBe
import mihon.dualscreen.window.Halves
import mihon.dualscreen.window.WindowFold
import org.junit.jupiter.api.Test

class SpreadGapRulesTest {

    private val options = SpreadOptions(onFold = true, inWideWindows = false, measureGap = true, manualGap = 0)

    private val foldFlat = WindowFold(left = 1038, right = 1038, vertical = true)
    private val duo = WindowFold(left = 1350, right = 1434, vertical = true)

    private fun gap(
        width: Int,
        height: Int,
        fold: WindowFold? = null,
        options: SpreadOptions = this.options,
        secondDisplay: Boolean = false,
    ) = SpreadGapRules.gap(width, height, fold, options, secondDisplay)

    @Test
    fun `a flat fold splits the window, also when it is higher than wide`() {
        gap(2076, 2152, foldFlat) shouldBe SpreadGap.Measured(1038, 1038)
    }

    @Test
    fun `a hinge splits the window around its bounds`() {
        gap(2784, 1800, duo) shouldBe SpreadGap.Measured(1350, 1434)
    }

    @Test
    fun `a horizontal fold does not split`() {
        gap(2152, 2076, WindowFold(1038, 1038, vertical = false)) shouldBe null
        gap(1800, 2784, duo.copy(vertical = false)) shouldBe null
    }

    @Test
    fun `without a fold only the switch for wide windows splits`() {
        gap(2560, 1600) shouldBe null
        val wide = options.copy(inWideWindows = true)
        gap(2560, 1600, options = wide) shouldBe SpreadGap.Centered(0)
        gap(1600, 2560, options = wide) shouldBe null
        gap(1600, 1600, options = wide) shouldBe null
    }

    @Test
    fun `the switch for folds leaves wide windows alone`() {
        val off = options.copy(onFold = false)
        gap(2784, 1800, duo, off) shouldBe null
        // The wide window still avoids the hinge
        gap(2784, 1800, duo, off.copy(inWideWindows = true)) shouldBe SpreadGap.Measured(1350, 1434)
    }

    @Test
    fun `the manual gap counts only when measuring is off`() {
        gap(2784, 1800, duo, options.copy(manualGap = 66)) shouldBe SpreadGap.Measured(1350, 1434)
        gap(2784, 1800, duo, options.copy(measureGap = false, manualGap = 66)) shouldBe SpreadGap.Centered(66)
        gap(2560, 1600, options = options.copy(inWideWindows = true, manualGap = 66)) shouldBe SpreadGap.Centered(0)
        gap(2560, 1600, options = SpreadOptions(false, true, false, 66)) shouldBe SpreadGap.Centered(66)
    }

    @Test
    fun `an active second display wins`() {
        gap(2784, 1800, duo, options.copy(inWideWindows = true), secondDisplay = true) shouldBe null
    }

    @Test
    fun `a fold near the edge of the window leaves no room for a page`() {
        gap(1200, 1800, WindowFold(200, 200, vertical = true)) shouldBe null
        gap(1200, 1800, WindowFold(1000, 1084, vertical = true)) shouldBe null
        gap(1200, 1800, WindowFold(400, 400, vertical = true)) shouldBe SpreadGap.Measured(400, 400)
    }

    @Test
    fun `the halves end at the hinge`() {
        SpreadGap.Measured(1350, 1434).halves(width = 2784, left = 0) shouldBe Halves(1350, 1434)
        // The viewer starts beside a display cutout
        SpreadGap.Measured(1350, 1434).halves(width = 2684, left = 100) shouldBe Halves(1250, 1334)
    }

    @Test
    fun `without a hinge the halves are equal`() {
        SpreadGap.Centered(0).halves(width = 2560, left = 0) shouldBe Halves(1280, 1280)
        SpreadGap.Centered(66).halves(width = 2560, left = 0) shouldBe Halves(1247, 1313)
        SpreadGap.Centered(0).halves(width = 2561, left = 0) shouldBe Halves(1280, 1280)
        SpreadGap.Centered(200).halves(width = 100, left = 0) shouldBe Halves(0, 100)
    }
}
