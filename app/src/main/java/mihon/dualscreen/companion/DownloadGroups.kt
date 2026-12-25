package mihon.dualscreen.companion

import eu.kanade.tachiyomi.data.download.model.Download
import tachiyomi.domain.manga.model.Manga

/** The queued chapters of one title. */
internal data class DownloadGroup(val manga: Manga, val downloads: List<Download>)

/** The download queue by title. */
internal object DownloadGroups {

    fun of(queue: List<Download>): List<DownloadGroup> =
        queue.groupBy { it.manga.id }.values.map { DownloadGroup(it.first().manga, it) }

    /** The whole queue in its new order. */
    fun toTop(queue: List<Download>, mangaId: Long): List<Download> =
        queue.partition { it.manga.id == mangaId }.let { (title, others) -> title + others }

    /** The first and the last chapter, null when one of them has no number. */
    fun range(downloads: List<Download>): Pair<Double, Double>? {
        val numbers = downloads.map { it.chapter.chapterNumber }
        return if (numbers.isEmpty() || numbers.any { it < 0 }) null else numbers.min() to numbers.max()
    }

    /** A pause also marks the running download as an error, but the next start goes on with it. */
    fun hasFailed(status: Download.State, paused: Boolean): Boolean = status == Download.State.ERROR && !paused
}
