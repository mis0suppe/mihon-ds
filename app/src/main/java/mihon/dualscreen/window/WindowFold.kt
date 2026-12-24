package mihon.dualscreen.window

/** A fold or hinge in the window. [left] and [right] are its edges in pixels, the same for one without a width. */
internal data class WindowFold(
    val left: Int,
    val right: Int,
    val vertical: Boolean,
) {
    /**
     * Whether something fits on both sides. A flat fold counts too: `FoldingFeature.isSeparating` is false for it, so
     * an unfolded book style device would count as one screen.
     */
    fun splits(width: Int): Boolean = vertical && minOf(left, width - right) >= width / 4
}

/** Where the left half ends and the right one starts, in pixels from the left edge. */
internal data class Halves(val leftEnd: Int, val rightStart: Int)

/** What is known about a window. */
internal data class WindowLayout(val fold: WindowFold?)

internal data class WindowBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * The layouts seen last. The fold arrives a moment after an activity has started, so a recreated activity would show
 * the layout for one screen first.
 */
internal class FoldMemory {

    // By last use, and limited, because a window can be resized freely
    private val layouts = object : LinkedHashMap<WindowBounds, WindowLayout>(MAX_WINDOWS, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<WindowBounds, WindowLayout>) = size > MAX_WINDOWS
    }

    val size: Int get() = layouts.size

    /** Null while nothing is known about the window. */
    operator fun get(window: WindowBounds): WindowLayout? = layouts[window]

    operator fun set(window: WindowBounds, layout: WindowLayout) {
        layouts[window] = layout
    }

    companion object {
        const val MAX_WINDOWS = 8
    }
}
