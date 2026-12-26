package mihon.dualscreen.companion

import eu.kanade.presentation.browse.SourceUiModel
import eu.kanade.tachiyomi.ui.browse.source.SourcesViewModel
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Source

/** @property titles Those of the library that come from the source, only as many as the card shows. */
internal data class SourceCard(val source: Source, val titles: List<Manga>)

/**
 * A genre of the library.
 *
 * @property count How many titles have it.
 * @property cover One of them.
 */
internal data class GenreTile(val name: String, val count: Int, val cover: Manga)

/** What Browse offers without an open source. */
object BrowseSources {

    const val GENRES = 6
    private const val COVERS = 3

    /**
     * The pinned sources, or all of them while none is pinned.
     *
     * @param enabled As from the preferences, where the last used source can be there twice.
     * @param library In the order in which the covers are chosen.
     */
    internal fun cards(enabled: List<Source>, library: List<Manga>): List<SourceCard> {
        val sources = enabled.filterNot { it.isUsedLast }
        val titles = library.groupBy { it.source }
        return sources.filter { Pin.Actual in it.pin }.ifEmpty { sources }
            .map { SourceCard(it, titles[it.id].orEmpty().take(COVERS)) }
    }

    /**
     * The list of the main display without the groups that are cards on the companion. The pinned sources stay when
     * nothing else is left, so that the display is not empty.
     */
    fun above(items: List<SourceUiModel>): List<SourceUiModel> {
        val withoutLastUsed = items.withoutGroup(SourcesViewModel.LAST_USED_KEY)
        return withoutLastUsed.withoutGroup(SourcesViewModel.PINNED_KEY).ifEmpty { withoutLastUsed }
    }

    /** A source that is not installed any more may have left nothing but its number. */
    fun nameOf(source: Source): String = source.name.ifBlank { source.id.toString() }

    private fun List<SourceUiModel>.withoutGroup(key: String): List<SourceUiModel> {
        val start = indexOf(SourceUiModel.Header(key))
        if (start < 0) return this
        return take(start) + drop(start + 1).dropWhile { it is SourceUiModel.Item }
    }

    /** The most frequent genres. Sources write them differently, so their case does not matter. */
    internal fun genres(library: List<Manga>): List<GenreTile> {
        val byGenre = library
            .flatMap { title -> title.genre.orEmpty().map { it.trim() to title } }
            .filter { (name, _) -> name.isNotEmpty() }
            .groupBy { (name, _) -> name.lowercase() }
            .values
            .map { found -> found.first().first to found.map { it.second }.distinctBy { it.id } }
            .sortedWith(compareByDescending<Pair<String, List<Manga>>> { it.second.size }.thenBy { it.first })
            .take(GENRES)
        // Those with the fewest titles choose first, so that each genre gets a cover of its own if possible
        val covers = mutableMapOf<String, Manga>()
        byGenre.asReversed().forEach { (name, titles) ->
            val used = covers.values.map { it.id }
            covers[name] = titles.find { it.id !in used } ?: titles.first()
        }
        return byGenre.map { (name, titles) -> GenreTile(name, titles.size, covers.getValue(name)) }
    }
}
