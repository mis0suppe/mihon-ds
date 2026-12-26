package mihon.dualscreen.companion

/** Where the round buttons of the library panel are. */
internal enum class StageButtons {
    /** Next to the one to resume, when there is no height for more. */
    ROW,

    /** In a column at the edge, over the whole height. */
    COLUMN,

    /** In the upper corner, so that the row below has the whole width. */
    CORNER,
}

/**
 * The sizes of the library panel in dp, so that everything fits on displays of any shape.
 *
 * @property stage The height of the title to go on with.
 * @property strip The height of the covers to choose from.
 * @property showsDetails Whether there is room for a button to the details. The cover always leads there.
 * @property showsSettings Whether there is room to always show filter, sort and display settings.
 */
internal data class LibraryLayout(
    val edge: Int,
    val top: Int,
    val stage: Int,
    val strip: Int,
    val buttons: StageButtons,
    val showsDetails: Boolean,
    val showsSettings: Boolean,
) {

    companion object {
        /** The tabs above the covers. */
        const val TABS = 48

        /** Above and below the covers, and at the bottom of the panel. */
        const val GAPS = 26

        private const val NARROW = 440

        /** Half of a small foldable, or the smallest phones. */
        private const val NARROWEST = 380
        private const val ROOM_FOR_SETTINGS = 160

        /** Three round buttons in a column. */
        private const val COLUMN = 156

        private val STRIP = 72..114

        /** A round button and the gap before it, in the row of the button to resume and in a column at the edge. */
        private const val DETAILS = 54
        private const val COLUMN_WIDTH = 60
        private const val COVER_GAP = 16

        /** The button to resume with its icon and a word like the German "Fortfahren". */
        private const val RESUME = 136

        fun of(width: Int, height: Int, inPane: Boolean): LibraryLayout {
            val edge = if (width < NARROW) 14 else 20
            val top = 16
            val space = height - TABS - GAPS - top
            // A higher cover is also wider and leaves less room for the text
            val highest = when {
                width < NARROWEST -> COLUMN
                width < NARROW -> 180
                else -> 250
            }

            val showsSettings = inPane || space - highest - STRIP.last >= ROOM_FOR_SETTINGS
            if (!showsSettings && space < COLUMN + STRIP.first) {
                val strip = 64
                val lowTop = 10
                val stage = (height - TABS - GAPS - lowTop - strip).coerceIn(110, COLUMN)
                return LibraryLayout(
                    edge = edge,
                    top = lowTop,
                    stage = stage,
                    strip = strip,
                    buttons = StageButtons.ROW,
                    showsDetails = false,
                    showsSettings = false,
                )
            }
            val strip = (space - COLUMN).coerceIn(STRIP)
            val stage = (space - strip).coerceIn(COLUMN, highest)
            // Without the button for the settings at most two are left
            val buttons = if (showsSettings) StageButtons.CORNER else StageButtons.COLUMN
            val besideCover = width - 2 * edge - stage * 2 / 3 - COVER_GAP
            val row = if (buttons == StageButtons.COLUMN) besideCover - COLUMN_WIDTH else besideCover
            return LibraryLayout(
                edge = edge,
                top = top,
                stage = stage,
                strip = strip,
                buttons = buttons,
                showsDetails = row - DETAILS >= RESUME,
                showsSettings = showsSettings,
            )
        }
    }
}
