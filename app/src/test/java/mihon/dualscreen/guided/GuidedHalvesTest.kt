package mihon.dualscreen.guided

import io.kotest.matchers.shouldBe
import mihon.dualscreen.companion.HalfBounds
import mihon.dualscreen.spread.SpreadGap
import org.junit.jupiter.api.Test

class GuidedHalvesTest {

    private val onHinge = GuidedHalves.of(SpreadGap.Measured(996, 1080), width = 2076)

    @Test
    fun `without a gap there is no second half`() {
        GuidedHalves.of(gap = null, width = 2076) shouldBe null
    }

    @Test
    fun `the halves end at the hinge`() {
        onHinge shouldBe GuidedHalves(
            panel = HalfBounds(from = 0, to = 996, windowWidth = 2076),
            map = HalfBounds(from = 1080, to = 2076, windowWidth = 2076),
        )
    }

    @Test
    fun `a wide window is divided in the middle`() {
        GuidedHalves.of(SpreadGap.Centered(0), width = 2400) shouldBe GuidedHalves(
            panel = HalfBounds(from = 0, to = 1200, windowWidth = 2400),
            map = HalfBounds(from = 1200, to = 2400, windowWidth = 2400),
        )
    }

    @Test
    fun `a fold outside of the window leaves no second half`() {
        GuidedHalves.of(SpreadGap.Measured(1200, 1200), width = 1000) shouldBe null
    }

    @Test
    fun `the margin leaves the half of the panel`() {
        onHinge.rightMargin() shouldBe 1080
    }

    @Test
    fun `without halves there is no margin`() {
        val none: GuidedHalves? = null
        none.rightMargin(paddingRight = 90) shouldBe 0
    }

    @Test
    fun `an inset at the edge of the map takes nothing from the panel`() {
        onHinge.rightMargin(paddingRight = 90) shouldBe 990
    }
}
