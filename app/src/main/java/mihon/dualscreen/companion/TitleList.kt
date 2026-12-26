package mihon.dualscreen.companion

/** The one list of the page of a title: the info is its first item, the chapters follow. */
internal object TitleList {
    const val INFO = 0
    const val CHAPTERS = 1

    /**
     * The item to scroll to for the chapters. The row before the next chapter stays in sight.
     *
     * @param rows The ids of the chapters as they are listed, null for a gap in the numbers.
     */
    fun chaptersFrom(rows: List<Long?>, next: Long?): Int {
        val index = if (next == null) -1 else rows.indexOf(next)
        return CHAPTERS + (index - 1).coerceAtLeast(0)
    }

    /** The item a title opens at. A new one starts with what it is about, and so does one that is read to its end. */
    fun start(rows: List<Long?>, next: Long?, isStarted: Boolean): Int =
        if (isStarted && next != null && next in rows) chaptersFrom(rows, next) else INFO

    /** Whether the list shows the chapters rather than the info. */
    fun isAtChapters(firstVisible: Int, canGoBack: Boolean, canGoOn: Boolean): Boolean =
        firstVisible >= CHAPTERS || (canGoBack && !canGoOn)
}
