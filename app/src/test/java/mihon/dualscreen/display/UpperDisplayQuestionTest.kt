package mihon.dualscreen.display

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.EnumSource

class UpperDisplayQuestionTest {

    private fun active(arrangement: DisplayArrangement) =
        SecondaryDisplayState.Active(displayId = 2, arrangement = arrangement, contentRotation = 0)

    private fun isOpen(
        state: SecondaryDisplayState = active(DisplayArrangement.BELOW),
        setting: ArrangementSetting = ArrangementSetting.AUTO,
        side: AutoSide = AutoSide.NOT_ASKED,
    ) = UpperDisplayQuestion.isOpen(state, setting, side)

    @Test
    fun `is asked while a second display is used and nobody has answered`() {
        isOpen() shouldBe true
        isOpen(state = active(DisplayArrangement.ABOVE)) shouldBe true
    }

    @Test
    fun `is not asked again after an answer`() {
        isOpen(side = AutoSide.AS_ASSUMED) shouldBe false
        isOpen(side = AutoSide.OPPOSITE) shouldBe false
    }

    @Test
    fun `is not asked without a second display in use`() {
        isOpen(state = SecondaryDisplayState.Missing) shouldBe false
        isOpen(state = SecondaryDisplayState.Disabled) shouldBe false
    }

    @Test
    fun `is not asked when the user has chosen a fixed position`() {
        isOpen(setting = ArrangementSetting.BELOW) shouldBe false
    }

    @ParameterizedTest
    @EnumSource(names = ["LEFT", "RIGHT"])
    fun `waits while no display is above the other`(arrangement: DisplayArrangement) {
        isOpen(state = active(arrangement)) shouldBe false
    }

    @ParameterizedTest
    @CsvSource(
        // Held in the normal posture, Auto assumes the second display below
        "BELOW, true, AS_ASSUMED",
        "BELOW, false, OPPOSITE",
        // Held upside down, or a main display whose normal posture is the other landscape
        "ABOVE, true, OPPOSITE",
        "ABOVE, false, AS_ASSUMED",
    )
    fun `the answer makes Auto right for the way the device is held`(
        assumed: DisplayArrangement,
        mainIsUpper: Boolean,
        expected: AutoSide,
    ) {
        UpperDisplayQuestion.answer(assumed, mainIsUpper) shouldBe expected
    }
}
