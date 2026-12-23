package mihon.dualscreen.reader

import mihon.dualscreen.input.ReaderExternalScrollSensitivity

/** What the reader panel derives from the reading direction and the state of a chapter. */
internal object ReaderPanelRules {

    /** Whether a side of the display leads to the next page and the next chapter, as in the reader's own menu. */
    fun leadsToNext(left: Boolean, rightToLeft: Boolean): Boolean = left == rightToLeft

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
