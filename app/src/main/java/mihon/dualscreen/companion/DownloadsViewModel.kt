package mihon.dualscreen.companion

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.util.system.activeNetworkState
import eu.kanade.tachiyomi.util.system.networkStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import mihon.dualscreen.DualScreenPreferences
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.manga.model.Manga

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class DownloadsViewModel(
    private val downloadManager: DownloadManager,
    context: Context,
    preferences: DownloadPreferences,
    dualScreenPreferences: DualScreenPreferences,
) : ViewModel() {

    val queue = downloadManager.queueState
    val running = downloadManager.isDownloaderRunning

    val collapsed = dualScreenPreferences.downloadsCollapsed

    /** Read it again with every status: a pause sets it before it stops the running download. */
    val isPaused get() = downloadManager.isDownloaderPaused

    /** What keeps the downloads from starting, null when nothing does. */
    val networkIssue: Flow<StringResource?> = combine(
        // The flow emits nothing by itself when there is no network from the start
        context.networkStateFlow().onStart { emit(context.activeNetworkState()) },
        preferences.downloadOnlyOverWifi.changes(),
        DownloadGroups::networkIssue,
    ).distinctUntilChanged()

    fun setRunning(run: Boolean) {
        if (!run) {
            viewModelScope.launch { downloadManager.pauseDownloads() }
        } else {
            downloadManager.startDownloads()
        }
    }

    fun download(manga: Manga, chapter: Chapter) {
        viewModelScope.launch { downloadManager.downloadChapters(manga, listOf(chapter)) }
    }

    fun moveToTop(mangaId: Long) {
        viewModelScope.launch { downloadManager.reorderQueue(DownloadGroups.toTop(queue.value, mangaId)) }
    }

    /**
     * A queue that stands still tries the failed ones again with its next start. Without a network they stay failed
     * then, and can be tried once more.
     */
    fun retry(downloads: List<Download>) {
        viewModelScope.launch {
            if (running.first()) {
                val before = queue.value
                downloadManager.cancelQueuedDownloads(downloads)
                enqueue(downloads, before)
            }
            downloadManager.startDownloads()
        }
    }

    /** @return What [restore] needs to undo it. */
    suspend fun cancel(downloads: List<Download>): Cancelled {
        val cancelled = Cancelled(downloads, queue.value, running.first())
        if (downloads.size == cancelled.queue.size) {
            downloadManager.clearQueue()
        } else {
            downloadManager.cancelQueuedDownloads(downloads)
        }
        return cancelled
    }

    fun restore(cancelled: Cancelled) {
        viewModelScope.launch {
            enqueue(cancelled.downloads, cancelled.queue)
            if (cancelled.wasRunning) downloadManager.startDownloads()
        }
    }

    /** @param order The queue as it was before. */
    private suspend fun enqueue(downloads: List<Download>, order: List<Download>) {
        DownloadGroups.of(downloads).forEach { group ->
            downloadManager.downloadChapters(group.manga, group.downloads.map { it.chapter }, autoStart = false)
        }
        downloadManager.reorderQueue(order)
    }

    /** @property queue The whole queue as it was before. */
    class Cancelled(val downloads: List<Download>, val queue: List<Download>, val wasRunning: Boolean)
}
