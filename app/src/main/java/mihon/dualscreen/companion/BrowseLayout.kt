package mihon.dualscreen.companion

/**
 * The sizes of the Browse panel in dp, so that everything fits on displays of any shape.
 *
 * @property top The room above the search field.
 * @property gap Between the search field, the tabs and what they show.
 * @property field The height of the search field.
 * @property card The height of a source.
 * @property onlyCardWidth For a source without others next to it.
 * @property tabsWidth The most that tabs take from the source next to them. What is longer scrolls.
 * @property showsCovers Whether a source has room for the covers of its titles.
 * @property genre The height of a genre.
 */
internal data class BrowseLayout(
    val edge: Int,
    val top: Int,
    val gap: Int,
    val field: Int,
    val card: Int,
    val cardWidth: Int,
    val onlyCardWidth: Int,
    val tabsWidth: Int,
    val showsCovers: Boolean,
    val genreColumns: Int,
    val genre: Int,
) {

    companion object {
        const val TABS = 48
        const val TILE_GAP = 10

        private const val NARROW = 440
        private const val LOW = 360

        /** For two genres in a row instead of three. */
        private const val NARROW_FOR_GENRES = 420

        /** Icon, arrow and the first letters of a source. */
        private const val LEAST_SOURCE = 112

        /** The part of the next card that is always in sight. */
        private const val NEXT_CARD = 40

        /** A text field of the filters with everything that stands above and below them. */
        private const val FIELD_WITH_REST = 300

        /** Name and buttons of a source, with 62 left for the covers. */
        private const val CARD_WITH_COVERS = 190
        private val CARD = 128..300
        private val GENRE = 48..190
        private const val GENRE_IN_NARROW_PANE = 150

        /** Whether the keyboard leaves a text field of the filters so little that all else has to make way. */
        fun isFieldAlone(heightAboveKeyboard: Int): Boolean = heightAboveKeyboard < FIELD_WITH_REST

        fun of(width: Int, height: Int, inPane: Boolean): BrowseLayout {
            val low = height < LOW
            val edge = if (width < NARROW) 14 else 20
            val top = if (low) 10 else 14
            val gap = if (low) 6 else 12
            val field = if (low) 44 else 52
            val bottom = if (low) 8 else 12

            val space = height - top - field - gap - TABS - gap - bottom
            val card = space.coerceIn(CARD)
            val columns = if (width < NARROW_FOR_GENRES) 2 else 3
            val rows = BrowseSources.GENRES / columns
            return BrowseLayout(
                edge = edge,
                top = top,
                gap = gap,
                field = field,
                card = card,
                cardWidth = minOf(234, width - 2 * edge - NEXT_CARD),
                onlyCardWidth = width - 2 * edge,
                tabsWidth = width - 2 * edge - TILE_GAP - LEAST_SOURCE,
                showsCovers = card >= CARD_WITH_COVERS,
                genreColumns = columns,
                genre = when {
                    !inPane -> ((space - (rows - 1) * TILE_GAP) / rows).coerceIn(GENRE)
                    columns == 2 -> GENRE_IN_NARROW_PANE
                    else -> GENRE.last
                },
            )
        }
    }
}
