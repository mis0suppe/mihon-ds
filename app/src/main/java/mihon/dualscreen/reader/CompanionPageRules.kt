package mihon.dualscreen.reader

import mihon.dualscreen.display.DisplayArrangement

/**
 * Where the companion page is in the items of the pager. These are the pages, the halves of split pages and the
 * transitions between chapters, from left to right: right to left, the first page is the last item.
 */
internal object CompanionPageRules {

    /** Position of the item next to the one on the main display, or null when there is none. */
    fun companionPosition(
        position: Int,
        count: Int,
        arrangement: DisplayArrangement,
        rightToLeft: Boolean,
    ): Int? {
        val offset = arrangement.companionPageOffset(rightToLeft)
        return (position + if (rightToLeft) -offset else offset).takeIf { it in 0..<count }
    }

    /**
     * Position after a tap on the companion page, or null at the end. Both pages have been read, so it turns two. It
     * stops at the last page of a chapter, because only a page on the main display counts as read, and at whatever
     * follows it.
     *
     * @param chapters The chapter of each item, null for a transition.
     * @param completesChapter Whether the item at a position completes its chapter. The second half of a split page
     * does not count for the reader, so the last page may be followed by one more item.
     */
    fun turnedPosition(
        position: Int,
        chapters: List<Long?>,
        rightToLeft: Boolean,
        completesChapter: (Int) -> Boolean = { false },
    ): Int? {
        val step = if (rightToLeft) -1 else 1
        val next = (position + step).takeIf { it in chapters.indices } ?: return null
        val afterNext = next + step
        val chapter = chapters[position]
        val twoPages = chapter != null && !completesChapter(next) &&
            chapters[next] == chapter && chapters.getOrNull(afterNext) == chapter
        return if (twoPages) afterNext else next
    }

    /** Which half of a wide page is shown when the reader splits them, the same as in the pager. */
    fun showsLeftHalf(second: Boolean, leftToRight: Boolean, inverted: Boolean): Boolean {
        return (leftToRight != second) != inverted
    }
}
