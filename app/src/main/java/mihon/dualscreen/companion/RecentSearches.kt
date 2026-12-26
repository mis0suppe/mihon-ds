package mihon.dualscreen.companion

/** The last searches of Browse, the newest first. */
internal object RecentSearches {

    private const val MOST = 8

    fun add(searches: List<String>, query: String): List<String> {
        val added = query.trim().replace('\n', ' ')
        if (added.isEmpty()) return searches
        return (listOf(added) + searches.filterNot { it.equals(added, ignoreCase = true) }).take(MOST)
    }

    /** One per line, because the order would get lost in a set. */
    fun write(searches: List<String>): String = searches.joinToString("\n")

    fun read(stored: String): List<String> = stored.lines().filter { it.isNotEmpty() }
}
