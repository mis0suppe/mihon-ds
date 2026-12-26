package mihon.dualscreen.companion

import android.view.KeyEvent

/** Which display has the tab bar. With one display, and side by side, it is always where Mihon has it. */
internal object TabBarRules {

    /**
     * Whether the bar is on the companion instead of the main display. It asks for the companion that is really there
     * and not only for the display: one that has closed, did not start or is behind another app has no bar to offer.
     *
     * @param target Where the companion belongs.
     * @param companion Where it is, null without one.
     */
    fun leavesMain(target: CompanionPlace?, companion: CompanionPlace?, companionVisible: Boolean): Boolean =
        target is CompanionPlace.OnDisplay && companion == target && companionVisible

    /**
     * Whether the main display can ask a panel to show something instead of opening a screen of its own. Unlike the
     * bar, also side by side.
     */
    fun hasPanel(target: CompanionPlace?, companion: CompanionPlace?, companionVisible: Boolean): Boolean =
        companion != null && companion == target && companionVisible

    /**
     * Whether the bar on the companion also stays under the screens that are open there. With L and R they get the whole
     * display. Without the keys, changing the tab would take a step back first.
     */
    fun isUnderScreens(companion: CompanionPlace, hasShoulderKeys: Boolean): Boolean =
        companion is CompanionPlace.OnDisplay && !hasShoulderKeys

    /** The tab that L or R leads to, null for any other key. At the ends it stays the same. */
    fun tabAfter(keyCode: Int, selected: Int, count: Int): Int? = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_L1 -> selected - 1
        KeyEvent.KEYCODE_BUTTON_R1 -> selected + 1
        else -> null
    }?.coerceIn(0, count - 1)
}
