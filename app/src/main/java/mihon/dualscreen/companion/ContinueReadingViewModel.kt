package mihon.dualscreen.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import kotlin.time.Duration.Companion.seconds

/** The one title a panel offers for reading on. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class ContinueReadingViewModel(
    getHistory: GetHistory,
    getNextChapters: GetNextChapters,
) : ViewModel() {

    val state: StateFlow<ContinueReading?> = getHistory.subscribe("")
        .mapLatest { history ->
            findContinueReading(history) {
                getNextChapters.await(it.mangaId, it.chapterId, onlyUnread = false).firstOrNull()
            }
        }
        .catch {
            logcat(LogPriority.ERROR, it)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)
}
