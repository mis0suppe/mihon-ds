package mihon.dualscreen.companion

import android.view.KeyEvent
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class TabBarRulesTest {

    private val second = CompanionPlace.OnDisplay(2)

    private fun leaves(target: CompanionPlace?, companion: CompanionPlace?, visible: Boolean = companion != null) =
        TabBarRules.leavesMain(target, companion, visible)

    @Test
    fun `the tab bar is below while the companion shows it on a second display`() {
        leaves(target = second, companion = second) shouldBe true
    }

    @Test
    fun `without a second display it stays`() {
        leaves(target = null, companion = null) shouldBe false
    }

    @Test
    fun `side by side it stays in the left half`() {
        leaves(target = CompanionPlace.Pane, companion = CompanionPlace.Pane) shouldBe false
    }

    @Test
    fun `it waits for the companion, which starts later or never`() {
        leaves(target = second, companion = null) shouldBe false
        leaves(target = second, companion = second, visible = false) shouldBe false
    }

    @Test
    fun `it is back when the display is gone, no matter who learns it first`() {
        leaves(target = null, companion = second) shouldBe false
        leaves(target = second, companion = null) shouldBe false
    }

    @Test
    fun `it is back while another app covers the companion`() {
        leaves(target = second, companion = second, visible = false) shouldBe false
    }

    @Test
    fun `it is back while the companion moves to another place`() {
        leaves(target = CompanionPlace.OnDisplay(3), companion = second) shouldBe false
        leaves(target = CompanionPlace.Pane, companion = second) shouldBe false
        leaves(target = second, companion = CompanionPlace.Pane) shouldBe false
    }

    private fun hasPanel(target: CompanionPlace?, companion: CompanionPlace?, visible: Boolean = companion != null) =
        TabBarRules.hasPanel(target, companion, visible)

    @Test
    fun `a panel can answer the main display on a second display and side by side`() {
        hasPanel(target = second, companion = second) shouldBe true
        hasPanel(target = CompanionPlace.Pane, companion = CompanionPlace.Pane) shouldBe true
    }

    @Test
    fun `without a panel in sight the main display opens its own screens`() {
        hasPanel(target = null, companion = null) shouldBe false
        hasPanel(target = null, companion = second) shouldBe false
        hasPanel(target = second, companion = null) shouldBe false
        hasPanel(target = second, companion = second, visible = false) shouldBe false
        hasPanel(target = CompanionPlace.Pane, companion = second) shouldBe false
    }

    @Test
    fun `it stays under the open screens only where no key can change the tab`() {
        TabBarRules.isUnderScreens(second, hasShoulderKeys = false) shouldBe true
        TabBarRules.isUnderScreens(second, hasShoulderKeys = true) shouldBe false
        TabBarRules.isUnderScreens(CompanionPlace.Pane, hasShoulderKeys = false) shouldBe false
    }

    private fun tabAfter(keyCode: Int, selected: Int) = TabBarRules.tabAfter(keyCode, selected, count = 5)

    @Test
    fun `L and R go to the tab next to the selected one`() {
        tabAfter(KeyEvent.KEYCODE_BUTTON_R1, selected = 0) shouldBe 1
        tabAfter(KeyEvent.KEYCODE_BUTTON_L1, selected = 4) shouldBe 3
    }

    @Test
    fun `L and R stop at the ends`() {
        tabAfter(KeyEvent.KEYCODE_BUTTON_L1, selected = 0) shouldBe 0
        tabAfter(KeyEvent.KEYCODE_BUTTON_R1, selected = 4) shouldBe 4
    }

    @Test
    fun `other keys are none of its business`() {
        tabAfter(KeyEvent.KEYCODE_BUTTON_A, selected = 0) shouldBe null
        tabAfter(KeyEvent.KEYCODE_DPAD_RIGHT, selected = 0) shouldBe null
    }
}
