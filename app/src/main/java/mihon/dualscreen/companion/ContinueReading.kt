package mihon.dualscreen.companion

import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.model.HistoryWithRelations

/** @property chapter The chapter to open: the last one read if it is not finished, otherwise the one after it. */
data class ContinueReading(
    val history: HistoryWithRelations,
    val chapter: Chapter,
)

/** Every title asked costs a query for all of its chapters. */
private const val MAX_TITLES = 10

/**
 * The most recently read title that still has something to read.
 *
 * @param history Newest first.
 */
suspend fun findContinueReading(
    history: List<HistoryWithRelations>,
    nextChapter: suspend (HistoryWithRelations) -> Chapter?,
): ContinueReading? = history
    .distinctBy { it.mangaId }
    .take(MAX_TITLES)
    .firstNotNullOfOrNull { entry -> nextChapter(entry)?.let { ContinueReading(entry, it) } }
