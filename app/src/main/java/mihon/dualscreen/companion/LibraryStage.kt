package mihon.dualscreen.companion

import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import kotlin.random.Random

/**
 * A title to go on with.
 *
 * @property chapter The one to open, null when everything is read.
 * @property read How many of the [total] chapters are read.
 */
data class StageTitle(
    val manga: Manga,
    val chapter: Chapter?,
    val read: Int,
    val total: Int,
)

/** What the library panel offers. */
internal object LibraryStage {

    /** The titles of a category that have something left to read, the last read one first. */
    fun readable(titles: List<LibraryManga>): List<LibraryManga> =
        titles.filter { it.unreadCount > 0 }.sortedByDescending { it.lastRead }

    /**
     * The last read chapter if it is not finished, otherwise the one after it.
     *
     * @param chapters From the first to the last.
     * @param lastRead Null without history.
     * @param orFirstUnread Whether a title read to its end goes on with a chapter that was left out.
     */
    fun nextChapter(chapters: List<Chapter>, lastRead: Long?, orFirstUnread: Boolean): Chapter? {
        val firstUnread = chapters.firstOrNull { !it.read }
        val index = chapters.indexOfFirst { it.id == lastRead }
        if (index < 0) return firstUnread
        val next = chapters[index].takeUnless { it.read } ?: chapters.getOrNull(index + 1)
        return next ?: firstUnread.takeIf { orFirstUnread }
    }

    /** Null when there is nothing else than the title that is [shown]. */
    fun random(titles: List<LibraryManga>, shown: Long?, random: Random): Long? =
        titles.filter { it.unreadCount > 0 && it.id != shown }.randomOrNull(random)?.id
}
