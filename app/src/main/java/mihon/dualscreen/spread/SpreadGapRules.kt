package mihon.dualscreen.spread

/** A fold or hinge in the window. [left] and [right] are its edges in pixels, the same for one without a width. */
internal data class WindowFold(
    val left: Int,
    val right: Int,
    val vertical: Boolean,
)

/** What the user chose for two pages side by side. */
internal data class SpreadOptions(
    val onFold: Boolean,
    val inWideWindows: Boolean,
    val measureGap: Boolean,
    val manualGap: Int,
)

/** Where the left page ends and the right one starts, in pixels from the left edge of the viewer. */
internal data class Halves(val leftEnd: Int, val rightStart: Int)

/** What lies between the two pages. */
internal sealed interface SpreadGap {

    val size: Int

    /** @param left Where the viewer starts in the window. */
    fun halves(width: Int, left: Int): Halves

    /** The edges of a fold or hinge in the window. */
    data class Measured(val from: Int, val to: Int) : SpreadGap {
        override val size = to - from

        override fun halves(width: Int, left: Int) = Halves(
            leftEnd = (from - left).coerceIn(0, width),
            rightStart = (to - left).coerceIn(0, width),
        )
    }

    /** A gap of this size in the middle. */
    data class Centered(override val size: Int) : SpreadGap {
        override fun halves(width: Int, left: Int): Halves {
            val leftEnd = ((width - size) / 2).coerceAtLeast(0)
            return Halves(leftEnd, (leftEnd + size).coerceAtMost(width))
        }
    }
}

/** Whether the window shows two pages side by side. */
internal object SpreadGapRules {

    /**
     * The gap between two pages, or null for one page. A flat fold counts too: `FoldingFeature.isSeparating` is false
     * for it, so an unfolded book style device would show one page.
     */
    fun gap(
        width: Int,
        height: Int,
        fold: WindowFold?,
        options: SpreadOptions,
        secondDisplayActive: Boolean,
    ): SpreadGap? {
        if (secondDisplayActive) return null
        val usable = fold?.takeIf { it.vertical && minOf(it.left, width - it.right) >= width / 4 }
        val splits = (options.onFold && usable != null) || (options.inWideWindows && width > height)
        return when {
            !splits -> null
            !options.measureGap -> SpreadGap.Centered(options.manualGap)
            usable != null -> SpreadGap.Measured(usable.left, usable.right)
            else -> SpreadGap.Centered(0)
        }
    }
}
