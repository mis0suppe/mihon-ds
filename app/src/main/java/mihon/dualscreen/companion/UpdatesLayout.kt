package mihon.dualscreen.companion

import kotlin.math.floor

/**
 * The sizes of the updates panel in dp, so that everything fits on displays of any shape.
 *
 * @property week The height of the days.
 * @property cards The height of the titles of a day.
 * @property footer The height of the downloads and the round buttons.
 * @property tallCards Whether a card has room for its buttons below the cover, and not only next to it.
 * @property showsSettings Whether there is room to always show the filters.
 */
internal data class UpdatesLayout(
    val edge: Int,
    val top: Int,
    val week: Int,
    val dayGap: Int,
    val gap: Int,
    val cards: Int,
    val footer: Int,
    val tallCards: Boolean,
    val showsSettings: Boolean,
) {

    /** With the gaps between all of them and at the bottom. */
    val height get() = top + week + gap + cards + gap + footer + BOTTOM

    companion object {
        const val CARD_GAP = 12
        const val BOTTOM = 8

        private const val NARROWEST = 380
        private const val NARROW = 440
        private const val WIDE = 600
        private const val ROOM_FOR_SETTINGS = 160
        private const val CARDS = 232
        private const val HIGHEST_CARDS = 280
        private const val LOWEST_CARDS = 104

        /** Below this the gaps get smaller, so that more of the cards fits. */
        private const val ROOMY_CARDS = 160

        /** Cover, buttons and gaps of a tall card, and its text that grows with the font. */
        private const val TALL_CARD = 88
        private const val TALL_CARD_TEXT = 94

        /** How much of the last visible card looks out when there are more of them. */
        private const val PART = 0.2f

        fun of(width: Int, height: Int, inPane: Boolean, fontScale: Float): UpdatesLayout {
            val roomy = UpdatesLayout(
                edge = when {
                    width < NARROWEST -> 12
                    width < NARROW -> 14
                    else -> 20
                },
                top = 14,
                week = 72,
                dayGap = if (width < NARROW) 4 else 6,
                gap = 11,
                cards = 0,
                footer = 56,
                tallCards = false,
                showsSettings = false,
            )
            val tight = height - roomy.height < ROOMY_CARDS
            val base = if (tight) roomy.copy(top = 8, week = 56, gap = 8, footer = 48) else roomy
            val space = height - base.height
            val showsSettings = inPane || space - CARDS >= ROOM_FOR_SETTINGS
            // In a narrow card the cover could not grow with it
            val highest = if (showsSettings || width < WIDE) CARDS else HIGHEST_CARDS
            val cards = space.coerceIn(LOWEST_CARDS, highest)
            return base.copy(
                cards = cards,
                tallCards = cards >= TALL_CARD + TALL_CARD_TEXT * fontScale,
                showsSettings = showsSettings,
            )
        }

        /** All cards share the [width], or the next one looks out at the edge to show that there are more. */
        fun cardWidth(width: Float, count: Int, tall: Boolean): Float {
            val least = (if (tall) 200 else 264) + CARD_GAP
            if (count == 1 || count * least <= width + CARD_GAP) return (width + CARD_GAP) / count - CARD_GAP
            val whole = floor(width / least - PART).coerceAtLeast(1f)
            return width / (whole + PART) - CARD_GAP
        }
    }
}
