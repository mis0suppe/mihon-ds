package mihon.dualscreen.display

/** Where the second display lies, seen from the main display as the user holds the device. */
enum class DisplayArrangement {
    BELOW,
    RIGHT,
    LEFT,
    ABOVE,
    ;

    val opposite: DisplayArrangement
        get() = when (this) {
            BELOW -> ABOVE
            RIGHT -> LEFT
            LEFT -> RIGHT
            ABOVE -> BELOW
        }

    /** Offset of the page next to the main display's page, so that both displays read in the usual order. */
    fun companionPageOffset(rightToLeft: Boolean): Int = when (this) {
        BELOW -> 1
        ABOVE -> -1
        RIGHT -> if (rightToLeft) -1 else 1
        LEFT -> if (rightToLeft) 1 else -1
    }
}

/** The user's choice. Anything but [AUTO] is for displays that do not turn with the device, like a monitor. */
enum class ArrangementSetting(val fixed: DisplayArrangement?) {
    AUTO(null),
    BELOW(DisplayArrangement.BELOW),
    RIGHT(DisplayArrangement.RIGHT),
    LEFT(DisplayArrangement.LEFT),
    ABOVE(DisplayArrangement.ABOVE),
}

/** On which side [ArrangementSetting.AUTO] looks for the second display. Android does not tell where a panel is built in. */
enum class AutoSide {
    /** Treated like [AS_ASSUMED] until the user has answered [UpperDisplayQuestion]. */
    NOT_ASKED,

    /** Below the main display in the normal posture, like on the AYN Thor. */
    AS_ASSUMED,

    /** Above the main display in the normal posture, like on the RG DS. */
    OPPOSITE,
}

data class DualScreenOptions(
    val enabled: Boolean,
    val displayId: Int = AUTO_DISPLAY_ID,
    val arrangement: ArrangementSetting = ArrangementSetting.AUTO,
    val autoSide: AutoSide = AutoSide.NOT_ASKED,
    val flipped: Boolean = false,
) {
    companion object {
        const val AUTO_DISPLAY_ID = -1
    }
}

/**
 * @property rotation Degrees, as in `Display.getRotation`. Only read when it is needed.
 * @property naturalLandscape Whether the panel is wider than high at rotation 0.
 */
data class DisplaySnapshot(
    val id: Int,
    val rotation: Lazy<Int>,
    val naturalLandscape: Boolean,
    val presentation: Boolean,
)

/** Derived from the connected displays and the user's options. Never written back to the preferences. */
sealed interface SecondaryDisplayState {
    data object Missing : SecondaryDisplayState

    /** A second display exists, but the user has dual screen mode switched off. */
    data object Disabled : SecondaryDisplayState

    /** @property contentRotation Degrees by which the content has to be turned to stand upright. */
    data class Active(
        val displayId: Int,
        val arrangement: DisplayArrangement,
        val contentRotation: Int,
    ) : SecondaryDisplayState
}

object SecondaryDisplayResolver {

    private const val MAIN_DISPLAY_ID = 0

    fun resolve(displays: List<DisplaySnapshot>, options: DualScreenOptions): SecondaryDisplayState {
        val candidates = displays.filter { it.id != MAIN_DISPLAY_ID }
        val second = candidates.find { it.id == options.displayId }
            ?: candidates.find { it.presentation }
            ?: candidates.firstOrNull()
            ?: return SecondaryDisplayState.Missing
        if (!options.enabled) return SecondaryDisplayState.Disabled

        val main = displays.find { it.id == MAIN_DISPLAY_ID }
        val fixed = options.arrangement.fixed
        // Only a display that is part of the device turns together with the main display
        val turned = if (fixed == null && main != null) main.rotation.value - second.rotation.value else 0
        val flip = if (options.flipped) 180 else 0
        return SecondaryDisplayState.Active(
            displayId = second.id,
            arrangement = fixed ?: (main?.arrangementOfSecond() ?: DisplayArrangement.BELOW).on(options.autoSide),
            contentRotation = (turned + flip).mod(360),
        )
    }

    private fun DisplayArrangement.on(side: AutoSide): DisplayArrangement =
        if (side == AutoSide.OPPOSITE) opposite else this

    /** Assumes a clamshell: the second display is below while the main display is held in landscape. */
    private fun DisplaySnapshot.arrangementOfSecond(): DisplayArrangement {
        val normalPosture = if (naturalLandscape) 0 else 90
        return when ((rotation.value - normalPosture).mod(360)) {
            90 -> DisplayArrangement.RIGHT
            180 -> DisplayArrangement.ABOVE
            270 -> DisplayArrangement.LEFT
            else -> DisplayArrangement.BELOW
        }
    }
}
