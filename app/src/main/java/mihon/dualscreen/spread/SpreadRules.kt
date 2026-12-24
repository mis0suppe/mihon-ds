package mihon.dualscreen.spread

/** Pages that are visible together, as indices in their chapter. */
internal data class Spread(val first: Int, val second: Int? = null) {

    val pages: IntRange
        get() = first..(second ?: first)

    /**
     * The page the reader saves. The first one, so that folding the device goes on with a page that has not been read
     * yet. Only the last page of a chapter marks it as read.
     */
    fun reported(count: Int): Int = if (pages.last == count - 1) pages.last else first

    fun label(count: Int): String {
        val numbers = if (second == null) "${first + 1}" else "${first + 1}–${second + 1}"
        return "$numbers / $count"
    }
}

internal enum class HalfSide { LEFT, RIGHT }

/** Which pages of a chapter are visible together, and where. */
internal object SpreadRules {

    /**
     * @param offset The first page stands alone, like the cover of a book.
     * @param anchor The first visible page. Pages are only known to be wide once they are loaded, so the pairs are
     * built from here in both directions and what is being read never moves.
     */
    fun spreads(count: Int, offset: Boolean, anchor: Int?, isWide: (Int) -> Boolean): List<Spread> {
        val start = anchor?.takeIf { it in 0..<count } ?: 0

        fun pairs(first: Int): Boolean {
            return first >= 0 && first + 1 < count && !(offset && first == 0) && !isWide(first) && !isWide(first + 1)
        }

        val before = ArrayDeque<Spread>()
        var last = start - 1
        while (last >= 0) {
            val spread = if (pairs(last - 1)) Spread(last - 1, last) else Spread(last)
            before.addFirst(spread)
            last = spread.first - 1
        }

        val after = mutableListOf<Spread>()
        var first = start
        while (first < count) {
            val spread = if (pairs(first)) Spread(first, first + 1) else Spread(first)
            after += spread
            first = spread.pages.last + 1
        }
        return before + after
    }

    /**
     * The half of a page.
     *
     * @param offsetPage Whether it is alone because of the offset. It lies where the second page would be.
     */
    fun side(alone: Boolean, first: Boolean, rightToLeft: Boolean, offsetPage: Boolean = false): HalfSide {
        val readFirst = if (alone) !offsetPage else first
        return if (readFirst != rightToLeft) HalfSide.LEFT else HalfSide.RIGHT
    }
}
