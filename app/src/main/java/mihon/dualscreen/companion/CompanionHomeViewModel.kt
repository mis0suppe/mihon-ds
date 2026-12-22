package mihon.dualscreen.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.data.download.DownloadManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.history.model.HistoryWithRelations
import kotlin.time.Duration.Companion.seconds

private const val RESUME_COUNT = 5

/** Continue reading and downloads, for every screen of the main display without a panel of its own. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class CompanionHomeViewModel(
    getHistory: GetHistory,
    downloadManager: DownloadManager,
    private val getNextChapters: GetNextChapters,
) : ViewModel() {

    val state: StateFlow<State> = combine(
        getHistory.subscribe("").catch {
            logcat(LogPriority.ERROR, it)
            emit(emptyList())
        },
        downloadManager.queueState,
        downloadManager.isDownloaderRunning,
    ) { history, queue, running ->
        State(
            history = history.distinctBy { it.mangaId }.take(RESUME_COUNT),
            downloads = queue.size,
            downloading = running,
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), State())

    suspend fun nextChapterId(history: HistoryWithRelations): Long? =
        getNextChapters.await(history.mangaId, history.chapterId, onlyUnread = false).firstOrNull()?.id

    data class State(
        val history: List<HistoryWithRelations> = emptyList(),
        val downloads: Int = 0,
        val downloading: Boolean = false,
    )
}
