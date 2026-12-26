package mihon.dualscreen.companion

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.util.system.NetworkState
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR

/** The queued chapters of one title. */
internal data class DownloadGroup(val manga: Manga, val downloads: List<Download>)

/**
 * What comes after the running download.
 *
 * @property chapters How many chapters are left, also those of the running title.
 * @property titles The next other titles.
 */
internal data class WaitingDownloads(val chapters: Int, val titles: List<Manga>)

/** The download queue by title. */
internal object DownloadGroups {
    private const val WAITING_TITLES = 2

    fun waiting(queue: List<Download>, running: Download) = WaitingDownloads(
        chapters = queue.size - 1,
        titles = queue.map { it.manga }
            .distinctBy { it.id }
            .filter { it.id != running.manga.id }
            .take(WAITING_TITLES),
    )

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

    /** Why the downloads cannot start, as in the notification of Mihon. */
    fun networkIssue(network: NetworkState, onlyOverWifi: Boolean): StringResource? = when {
        !network.isOnline -> MR.strings.download_notifier_no_network
        onlyOverWifi && !network.isWifi -> MR.strings.download_notifier_text_only_wifi
        else -> null
    }
}
