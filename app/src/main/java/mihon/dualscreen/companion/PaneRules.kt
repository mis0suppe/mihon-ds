package mihon.dualscreen.companion

import mihon.dualscreen.window.Halves
import mihon.dualscreen.window.WindowLayout

/** What the user chose for the app in two halves. */
internal data class PaneOptions(
    val onFold: Boolean,
    val inWideWindows: Boolean,
)

/** How the window of the app is divided. */
internal sealed interface PaneLayout {

    /** The fold is not known yet. Shows one screen, but no screen may change its place because of it. */
    data object Unknown : PaneLayout

    data object Single : PaneLayout

    data class Split(val halves: Halves) : PaneLayout
}

/** What the screens in a half see instead of the size of the window. */
internal data class HalfSize(
    val widthDp: Int,
    val heightDp: Int,
    val smallestDp: Int,
    val landscape: Boolean,
)

/** Whether the app shows the companion as a second half of its own window. */
internal object PaneRules {

    /** A wide window is only split when each half is at least this wide. */
    private const val MIN_HALF_DP = 320

    fun layout(
        width: Int,
        height: Int,
        density: Float,
        window: WindowLayout?,
        options: PaneOptions,
        secondDisplayActive: Boolean,
    ): PaneLayout {
        if (secondDisplayActive || !(options.onFold || options.inWideWindows)) return PaneLayout.Single
        if (window == null) return PaneLayout.Unknown
        val fold = window.fold?.takeIf { it.splits(width) }
        val wide = options.inWideWindows && width > height
        return when {
            fold != null && (options.onFold || wide) -> PaneLayout.Split(Halves(fold.left, fold.right))
            wide && width / 2 >= MIN_HALF_DP * density -> PaneLayout.Split(Halves(width / 2, width / 2))
            else -> PaneLayout.Single
        }
    }

    /** @param smallestDp The smallest width of the whole window, which carries the user's choice for the tablet layout. */
    fun halfSize(widthPx: Int, density: Float, heightDp: Int, smallestDp: Int): HalfSize {
        val widthDp = (widthPx / density).toInt()
        return HalfSize(
            widthDp = widthDp,
            heightDp = heightDp,
            smallestDp = minOf(widthDp, heightDp, smallestDp),
            landscape = widthDp > heightDp,
        )
    }
}
