package mihon.dualscreen.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.manga.interactor.GetManga
import kotlin.time.Duration.Companion.seconds

/** Every title costs a query for all of its chapters. */
private const val RECENT_TITLES = 10

/** The titles that the library panel can go on with. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class LibraryPanelViewModel(
    getHistory: GetHistory,
    private val getManga: GetManga,
    private val getNextChapters: GetNextChapters,
) : ViewModel() {

    private val history = getHistory.subscribe("").catch {
        logcat(LogPriority.ERROR, it)
        emit(emptyList())
    }

    private val chosen = MutableStateFlow<Long?>(null)
    private val refreshes = MutableStateFlow(0)

    /** The last read titles with something left to read, newest first. Null until they are loaded. */
    val recent: StateFlow<List<StageTitle>?> = combine(history, refreshes) { history, _ -> history }
        .mapLatest { history ->
            history.distinctBy { it.mangaId }
                .take(RECENT_TITLES)
                .mapNotNull { load(it.mangaId, it.chapterId, orFirstUnread = false) }
                .filter { it.chapter != null }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    /** The title from [choose]. */
    val chosenTitle: StateFlow<StageTitle?> = combine(chosen, history, refreshes) { id, history, _ ->
        id?.let { it to history.firstOrNull { entry -> entry.mangaId == it }?.chapterId }
    }
        .mapLatest { title -> title?.let { (id, lastRead) -> load(id, lastRead, orFirstUnread = true) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    fun choose(mangaId: Long?) {
        chosen.value = mangaId
    }

    /** Chapters can also be marked as read or arrive, which the history does not tell. */
    fun refresh() = refreshes.update { it + 1 }

    private suspend fun load(mangaId: Long, lastRead: Long?, orFirstUnread: Boolean): StageTitle? {
        val manga = getManga.await(mangaId) ?: return null
        val chapters = getNextChapters.await(mangaId, onlyUnread = false)
        return StageTitle(
            manga = manga,
            chapter = LibraryStage.nextChapter(chapters, lastRead, orFirstUnread),
            read = chapters.count { it.read },
            total = chapters.size,
        )
    }
}
