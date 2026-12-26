package mihon.dualscreen.companion

/**
 * The sizes of the history panel in dp, so that everything fits on displays of any shape.
 *
 * @property sideBySide Whether the day stands next to the month and not below it.
 * @property calendarWidth The width of the month.
 * @property detailsWidth The width of the chosen day or title.
 * @property grid The height of the days, for months of any length.
 * @property showsBar Whether the line with the numbers of the month has room. Its button moves to the name of the month.
 * @property details The height of the chosen day or title.
 * @property dayCover The height of the first cover of a day.
 * @property dayTitleLines How many lines the first title of a day may have.
 * @property largeDayCover Whether a title that is alone on its day has room for a large one.
 * @property shortLabels Whether a button only has room for the number of a chapter.
 * @property trailCover The height of the cover of a chosen title.
 * @property wideDetails Whether the titles of a day stand in two columns.
 * @property podiumBeside Whether the titles read longest stand next to the reading time.
 * @property downloadBar The height of the downloads under the statistics.
 * @property downloadBarGap The room above and below them.
 */
internal data class HistoryLayout(
    val edge: Int,
    val top: Int,
    val gap: Int,
    val sideBySide: Boolean,
    val calendarWidth: Int,
    val detailsWidth: Int,
    val header: Int,
    val weekdays: Int,
    val grid: Int,
    val showsBar: Boolean,
    val details: Int,
    val dayCover: Int,
    val dayTitleLines: Int,
    val largeDayCover: Boolean,
    val shortLabels: Boolean,
    val trailCover: Int,
    val wideDetails: Boolean,
    val podiumBeside: Boolean,
    val downloadBar: Int,
    val downloadBarGap: Int,
) {

    /** With the gaps above and below. */
    val calendarHeight get() = top + header + weekdays + grid + (if (showsBar) BAR_GAP + BAR else 0) + BOTTOM

    val downloadStrip get() = downloadBar + 2 * downloadBarGap

    val height get() = if (sideBySide) calendarHeight else calendarHeight + details + BOTTOM

    companion object {
        const val CELL_GAP = 5
        const val BAR_GAP = 10
        const val BAR = 40
        const val BOTTOM = 12

        private const val NARROW = 440
        private const val WIDE = 600
        private const val PODIUM_AND_TIME = 500

        /** The smallest podium with the edges, and the time that grows with the font. */
        private const val LOW_PODIUM = 180
        private const val LOW_TIME = 175

        /** Below this the panel gives up on the line with the numbers. */
        private const val LOW = 330

        private const val LEAST_GRID = 150

        /** Half of it is text that grows with the font. */
        private const val LEAST_DETAILS = 200

        fun of(width: Int, height: Int, fontScale: Float): HistoryLayout {
            val low = height < LOW
            val edge = if (width < NARROW) 14 else 20
            val gap = if (width < NARROW) 12 else 16
            val content = width - 2 * edge
            val sideBySide = width >= 400 && height < width * 1.1f
            val share = if (width < NARROW) 0.59f else 0.645f
            val calendarWidth = if (sideBySide) ((content - gap) * share).toInt() else content
            val base = HistoryLayout(
                edge = edge,
                top = if (low) 8 else 14,
                gap = gap,
                sideBySide = sideBySide,
                calendarWidth = calendarWidth,
                detailsWidth = if (sideBySide) content - gap - calendarWidth else content,
                header = 40,
                weekdays = if (low) 18 else 24,
                grid = 0,
                showsBar = !low,
                details = 0,
                dayCover = 0,
                dayTitleLines = 0,
                largeDayCover = false,
                shortLabels = false,
                trailCover = 0,
                wideDetails = !sideBySide && width >= WIDE,
                podiumBeside = width >= if (low) LOW_PODIUM + LOW_TIME * fontScale else PODIUM_AND_TIME * fontScale,
                downloadBar = if (low) 48 else 56,
                downloadBarGap = if (low) 6 else 10,
            )
            val room = height - base.calendarHeight
            val leastDetails = (LEAST_DETAILS * (1 + fontScale) / 2).toInt()
            val grid = if (sideBySide) {
                room
            } else {
                // Days as high as covers, as long as the titles below have room
                val wanted = if (width >= WIDE) 400 else 330
                (room - leastDetails - BOTTOM).coerceIn(LEAST_GRID, wanted)
            }
            val details = if (sideBySide) {
                height - base.top - BOTTOM
            } else {
                (room - grid - BOTTOM).coerceAtLeast(leastDetails)
            }
            // Next to the header, the button, the gaps, and the text that grows with the font
            val text = if (sideBySide) (75 * fontScale).toInt() else 0
            return base.copy(
                grid = grid,
                details = details,
                dayCover = if (base.detailsWidth < 170 * fontScale || details < 230) 64 else 88,
                dayTitleLines = if (details < 90 + 125 * fontScale) 2 else 3,
                largeDayCover = sideBySide && details >= 295 + 75 * fontScale,
                shortLabels = base.detailsWidth < 155 * fontScale - 10,
                trailCover = (details - 40 - 48 - 30 - text).coerceIn(56, 165),
            )
        }
    }
}
