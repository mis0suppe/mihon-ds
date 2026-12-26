package mihon.dualscreen.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlinx.datetime.toKotlinLocalDate
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.history.interactor.GetTotalReadDuration
import tachiyomi.domain.history.interactor.RemoveHistory
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.model.ReadingTime
import kotlin.time.Duration.Companion.seconds

/** The months of the history panel, the trail of a title, and what the statistics need of the history. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class HistoryPanelViewModel(
    private val getHistory: GetHistory,
    private val getNextChapters: GetNextChapters,
    private val getTotalReadDuration: GetTotalReadDuration,
    private val removeHistory: RemoveHistory,
) : ViewModel() {

    private val chosen = MutableStateFlow<YearMonth?>(null)
    private val wanted = MutableStateFlow<Long?>(null)

    /** Null until it is loaded. */
    internal val times: StateFlow<List<ReadingTime>?> = getHistory.subscribeTimes().orEmpty().state(null)

    internal val month: StateFlow<Month?> = combine(
        times.filterNotNull(),
        chosen,
        days().map { it.toKotlinLocalDate() },
    ) { times, chosen, today ->
        today to HistoryCalendar.months(times, today, chosen, TimeZone.currentSystemDefault())
    }
        .distinctUntilChanged()
        .flatMapLatest { (today, shown) ->
            val zone = TimeZone.currentSystemDefault()
            val (from, until) = HistoryCalendar.range(shown.month, zone)
            getHistory.subscribe(from, until).orEmpty().map { chapters ->
                Month(today, shown, HistoryCalendar.days(chapters, zone))
            }
        }
        .state(null)

    /** The newest chapter of every title. */
    internal val titles: StateFlow<Map<Long, HistoryWithRelations>> = getHistory.subscribe("").orEmpty()
        .map { history -> history.reversed().associateBy { it.mangaId } }
        .state(emptyMap())

    /** What to go on with, for the title of the big button. */
    internal val next: StateFlow<Next?> = combine(wanted.filterNotNull(), titles, times, ::Triple)
        .mapLatest { (mangaId, titles, _) ->
            val chapters = getNextChapters.await(mangaId, onlyUnread = false)
            val lastRead = titles[mangaId]?.chapterId
            Next(mangaId, LibraryStage.nextChapter(chapters, lastRead, orFirstUnread = true))
        }
        .state(null)

    /** With what was removed from the history, as on the statistics screen. */
    internal val totalDuration: StateFlow<Long> = times.map { getTotalReadDuration.await() }.state(0)

    internal fun trailOf(mangaId: Long, times: List<ReadingTime>? = this.times.value): Trail? =
        HistoryCalendar.trail(mangaId, times.orEmpty(), TimeZone.currentSystemDefault())

    fun lastDayOf(mangaId: Long): LocalDate? = trailOf(mangaId)?.last

    fun showMonth(month: YearMonth?) {
        chosen.value = month
    }

    fun prepareNext(mangaId: Long?) {
        wanted.value = mangaId
    }

    /** @param everything Or only the newest chapter, as in the list of the main display. */
    fun remove(title: HistoryWithRelations, everything: Boolean) {
        viewModelScope.launch {
            if (everything) removeHistory.await(title.mangaId) else removeHistory.await(title)
        }
    }

    private fun <T> Flow<List<T>>.orEmpty(): Flow<List<T>> = catch {
        logcat(LogPriority.ERROR, it)
        emit(emptyList())
    }

    private fun <T> Flow<T>.state(initial: T): StateFlow<T> =
        flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), initial)

    internal data class Month(
        val today: LocalDate,
        val shown: ShownMonth,
        val days: Map<LocalDate, List<ReadTitle>>,
    )

    /** @property chapter Null when everything is read. */
    internal data class Next(val mangaId: Long, val chapter: Chapter?)
}
