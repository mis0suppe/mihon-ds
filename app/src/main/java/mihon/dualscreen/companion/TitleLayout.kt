package mihon.dualscreen.companion

/**
 * The sizes of the page of a title in dp, so that everything fits on displays of any shape.
 *
 * @property isHeader Whether cover and buttons stand above the chapters and not next to them.
 * @property side The width of the column with the cover, unless it is a header.
 * @property backBesideCover Whether the column is too low for a back button above the cover.
 * @property titleLines How many lines the title may have.
 * @property stacksButtons Whether the header has room for the round buttons in a row of their own.
 */
internal data class TitleLayout(
    val isHeader: Boolean,
    val edge: Int,
    val gap: Int,
    val side: Int,
    val coverHeight: Int,
    val backBesideCover: Boolean,
    val titleLines: Int,
    val stacksButtons: Boolean,
) {

    val coverWidth get() = coverHeight * 2 / 3

    companion object {
        const val TOP = 14
        const val GAP = 10
        const val BACK = 44
        const val BUTTON = 44
        const val PRIMARY = 48
        const val TABS = 50

        private const val NARROW = 440

        /** The least width of the chapters next to a column. */
        private const val LIST = 220

        /** Three round buttons with room between them, or the back button next to a small cover. */
        private const val SIDE = 152
        private const val LOW_COVER = 140

        /** From here on a header has room for two rows of buttons. */
        private const val HIGH = 520

        /** One line of the title in the header, and one of the author. */
        private const val TITLE_LINE = 23
        private const val AUTHOR_LINE = 17

        fun of(width: Int, height: Int, fontScale: Float): TitleLayout {
            val edge = if (width < NARROW) 14 else 20
            val gap = if (width < NARROW) 12 else 18
            val isHigh = width < 480 && height > width * 1.2f
            val base = TitleLayout(
                isHeader = isHigh || width - 2 * edge - gap - SIDE < LIST,
                edge = edge,
                gap = gap,
                side = 0,
                coverHeight = 0,
                backBesideCover = false,
                titleLines = 1,
                stacksButtons = false,
            )
            return if (base.isHeader) base.header(height, fontScale) else base.column(width, height)
        }

        private fun TitleLayout.header(height: Int, fontScale: Float): TitleLayout {
            // On a phone too, all buttons in one row would leave no room for the label of the first
            val stacked = BACK + PRIMARY + BUTTON + 2 * GAP
            val least = if (height >= HIGH) stacked else BACK + GAP + PRIMARY
            val cover = (height * 0.24f).toInt().coerceIn(least, 180)
            val stacks = cover >= stacked
            val text = cover - PRIMARY - GAP - if (stacks) BUTTON + GAP else 0
            val twoLines = (2 * TITLE_LINE + AUTHOR_LINE) * fontScale
            return copy(
                coverHeight = cover,
                titleLines = if (text >= twoLines) 2 else 1,
                stacksButtons = stacks,
            )
        }

        private fun TitleLayout.column(width: Int, height: Int): TitleLayout {
            val list = width - 2 * edge - gap - LIST
            val widest = minOf(list, if (width >= 600 && height >= 600) 200 else 172)
            val below = GAP + PRIMARY + GAP + BUTTON
            val room = height - 2 * TOP - below
            val high = minOf(room - BACK - GAP, widest * 3 / 2)
            val isLow = high < LOW_COVER
            val cover = if (isLow) minOf(room, (SIDE - BACK - GAP) * 3 / 2) else high
            return copy(
                side = maxOf(cover * 2 / 3, SIDE),
                coverHeight = cover,
                backBesideCover = isLow,
                titleLines = if (height < 340) 1 else 2,
            )
        }
    }
}
