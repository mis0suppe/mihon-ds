package mihon.dualscreen.reader

import mihon.dualscreen.input.ReaderExternalScrollSensitivity

internal enum class GestureHint { ROW, COLUMN, NONE }

/** What the reader panel derives from the reading direction and the state of a chapter. */
internal object ReaderPanelRules {

    /** Whether a side of the display leads to the next page and the next chapter, as in the reader's own menu. */
    fun leadsToNext(left: Boolean, rightToLeft: Boolean): Boolean = left == rightToLeft

    /**
     * Whether the header shows the cover, for a half of that size in dp. Only a narrow and high one, as on a foldable:
     * elsewhere the cover would take room from the touchpad.
     */
    fun hasCoverHeader(width: Float, height: Float): Boolean = width < 500 && height >= 600

    /** How the gestures are shown between the tap zones of the touchpad, for a free middle of that size in dp. */
    fun gestureHint(width: Float, height: Float, fontScale: Float = 1f): GestureHint = when {
        width >= 160 * fontScale && height >= 60 * fontScale -> GestureHint.ROW
        width >= 72 * fontScale && height >= 144 * fontScale -> GestureHint.COLUMN
        else -> GestureHint.NONE
    }

    /** Index of the page a chapter opens with, the same as when it is opened from the manga. */
    fun startPage(read: Boolean, lastPageRead: Int): Int = if (read) 0 else lastPageRead

    /**
     * Where a finger on the touchpad would be on the viewer, along one axis. The pad stands for the whole viewer, so
     * the user's tap zones keep their places.
     *
     * @param start Where the finger came down, on the pad.
     */
    fun touchpadPosition(
        position: Float,
        start: Float,
        padSize: Int,
        viewerSize: Int,
        sensitivity: Int = 100,
    ): Float {
        if (padSize <= 0) return 0f
        val scale = viewerSize.toFloat() / padSize
        return start * scale + ReaderExternalScrollSensitivity.scaleDistance((position - start) * scale, sensitivity)
    }
}
