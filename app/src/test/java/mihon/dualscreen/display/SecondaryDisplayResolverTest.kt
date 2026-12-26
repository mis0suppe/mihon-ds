package mihon.dualscreen.display

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class SecondaryDisplayResolverTest {

    private val main = DisplaySnapshot(id = 0, rotation = lazyOf(0), naturalLandscape = true, presentation = false)
    private val second = DisplaySnapshot(id = 2, rotation = lazyOf(0), naturalLandscape = true, presentation = true)
    private val enabled = DualScreenOptions(enabled = true)

    private fun resolve(displays: List<DisplaySnapshot>, options: DualScreenOptions = enabled) =
        SecondaryDisplayResolver.resolve(displays, options)

    @Test
    fun `no second display is reported as missing`() {
        resolve(listOf(main)) shouldBe SecondaryDisplayState.Missing
    }

    @Test
    fun `a switched off dual screen mode stays distinguishable from a missing display`() {
        resolve(listOf(main, second), DualScreenOptions(enabled = false)) shouldBe SecondaryDisplayState.Disabled
        resolve(listOf(main), DualScreenOptions(enabled = false)) shouldBe SecondaryDisplayState.Missing
    }

    @Test
    fun `the chosen display wins`() {
        val other = second.copy(id = 5)

        activeId(listOf(main, second, other), enabled.copy(displayId = 5)) shouldBe 5
    }

    @Test
    fun `a chosen display that is gone falls back to another one`() {
        activeId(listOf(main, second), enabled.copy(displayId = 5)) shouldBe 2
    }

    @Test
    fun `the main display is never chosen as the second one`() {
        activeId(listOf(main, second), enabled.copy(displayId = 0)) shouldBe 2
        resolve(listOf(main), enabled.copy(displayId = 0)) shouldBe SecondaryDisplayState.Missing
    }

    @Test
    fun `presentation displays are preferred, others still work`() {
        val plain = second.copy(id = 1, presentation = false)

        activeId(listOf(main, plain, second)) shouldBe 2
        activeId(listOf(main, plain)) shouldBe 1
    }

    @ParameterizedTest
    @CsvSource(
        // Main panel built in landscape: rotation 0 is the normal posture
        "true, 0, BELOW",
        "true, 90, RIGHT",
        "true, 180, ABOVE",
        "true, 270, LEFT",
        // Main panel built in portrait: rotation 90 is the normal posture
        "false, 90, BELOW",
        "false, 180, RIGHT",
        "false, 270, ABOVE",
        "false, 0, LEFT",
    )
    fun `the arrangement follows how the device is held`(
        naturalLandscape: Boolean,
        rotation: Int,
        expected: DisplayArrangement,
    ) {
        val held = main.copy(naturalLandscape = naturalLandscape, rotation = lazyOf(rotation))

        active(listOf(held, second)).arrangement shouldBe expected
    }

    @ParameterizedTest
    @CsvSource(
        "0, ABOVE",
        "90, LEFT",
        "180, BELOW",
        "270, RIGHT",
    )
    fun `a second display on the other side follows how the device is held too`(
        rotation: Int,
        expected: DisplayArrangement,
    ) {
        val options = enabled.copy(autoSide = AutoSide.OPPOSITE)
        val displays = listOf(main.copy(rotation = lazyOf(rotation)), second)

        active(displays, options).arrangement shouldBe expected
        active(displays, options).contentRotation shouldBe rotation
    }

    @Test
    fun `the other side does not change a fixed arrangement`() {
        val options = enabled.copy(arrangement = ArrangementSetting.BELOW, autoSide = AutoSide.OPPOSITE)

        active(listOf(main, second), options).arrangement shouldBe DisplayArrangement.BELOW
    }

    @Test
    fun `a fixed arrangement ignores the rotation`() {
        val options = enabled.copy(arrangement = ArrangementSetting.RIGHT)

        active(listOf(main.copy(rotation = lazyOf(180)), second), options).arrangement shouldBe DisplayArrangement.RIGHT
    }

    @ParameterizedTest
    @CsvSource(
        "0, 0, false, 0",
        "90, 90, false, 0",
        "90, 0, false, 90",
        "0, 90, false, 270",
        "0, 0, true, 180",
        "270, 0, true, 90",
    )
    fun `content turns along when Android leaves the second display as it is`(
        mainRotation: Int,
        secondRotation: Int,
        flipped: Boolean,
        expected: Int,
    ) {
        val displays =
            listOf(main.copy(rotation = lazyOf(mainRotation)), second.copy(rotation = lazyOf(secondRotation)))

        active(displays, enabled.copy(flipped = flipped)).contentRotation shouldBe expected
    }

    @Test
    fun `content of a display with a fixed place does not turn with the device`() {
        val options = enabled.copy(arrangement = ArrangementSetting.LEFT)
        val displays = listOf(main.copy(rotation = lazyOf(90)), second)

        active(displays, options).contentRotation shouldBe 0
        active(displays, options.copy(flipped = true)).contentRotation shouldBe 180
    }

    @ParameterizedTest
    @CsvSource(
        "BELOW, true, 1",
        "BELOW, false, 1",
        "RIGHT, true, -1",
        "RIGHT, false, 1",
        "LEFT, true, 1",
        "LEFT, false, -1",
        "ABOVE, true, -1",
        "ABOVE, false, -1",
    )
    fun `the companion page keeps the reading order of both displays`(
        arrangement: DisplayArrangement,
        rightToLeft: Boolean,
        expected: Int,
    ) {
        arrangement.companionPageOffset(rightToLeft) shouldBe expected
    }

    private fun active(displays: List<DisplaySnapshot>, options: DualScreenOptions = enabled) =
        resolve(displays, options) as SecondaryDisplayState.Active

    private fun activeId(displays: List<DisplaySnapshot>, options: DualScreenOptions = enabled) =
        active(displays, options).displayId
}
