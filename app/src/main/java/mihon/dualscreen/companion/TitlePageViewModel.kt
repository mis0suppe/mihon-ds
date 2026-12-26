package mihon.dualscreen.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.interactor.GetHistory
import kotlin.time.Duration.Companion.seconds

/**
 * Where the user stopped in a title.
 *
 * @property chapterId Null without history.
 * @property at The time in milliseconds, 0 without history.
 */
internal data class LastRead(val chapterId: Long?, val at: Long)

/** What the page of a title needs beyond Mihon's own view model. */
@AssistedInject
class TitlePageViewModel(
    @Assisted mangaId: Long,
    getHistory: GetHistory,
) : ViewModel() {

    /** Null until it is loaded. */
    internal val lastRead: StateFlow<LastRead?> = getHistory.subscribe("")
        .catch {
            logcat(LogPriority.ERROR, it)
            emit(emptyList())
        }
        .map { history ->
            val entry = history.firstOrNull { it.mangaId == mangaId }
            LastRead(entry?.chapterId, entry?.readAt?.toEpochMilliseconds() ?: 0)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(mangaId: Long): TitlePageViewModel
    }
}
