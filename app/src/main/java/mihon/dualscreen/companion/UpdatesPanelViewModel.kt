package mihon.dualscreen.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.data.download.DownloadManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import logcat.LogPriority
import mihon.domain.upcoming.interactor.GetUpcomingManga
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.upcoming.service.UpcomingPreferences
import tachiyomi.domain.updates.model.UpdatesWithRelations
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The days of the updates panel, and the titles of the one that is shown. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class UpdatesPanelViewModel(
    getHistory: GetHistory,
    getUpcomingManga: GetUpcomingManga,
    upcomingPreferences: UpcomingPreferences,
    downloadManager: DownloadManager,
    downloadCache: DownloadCache,
    private val getManga: GetManga,
    private val getNextChapters: GetNextChapters,
) : ViewModel() {

    private val updates = MutableStateFlow<List<UpdatesWithRelations>?>(null)
    private val chosen = MutableStateFlow<LocalDate?>(null)

    private val today: Flow<LocalDate> = flow {
        while (true) {
            emit(Clock.System.todayIn(TimeZone.currentSystemDefault()))
            delay(1.minutes)
        }
    }.distinctUntilChanged()

    // With the filters of the screen behind the month
    private val upcoming: Flow<List<Manga>> = combine(
        upcomingPreferences.filterExcludedCategories.changes(),
        upcomingPreferences.filterIncludedCategories.changes(),
        ::Pair,
    )
        .flatMapLatest { (excluded, included) -> getUpcomingManga.subscribe(excluded, included) }
        .catch {
            logcat(LogPriority.ERROR, it)
            emit(emptyList())
        }

    private val history = getHistory.subscribe("").catch {
        logcat(LogPriority.ERROR, it)
        emit(emptyList())
    }

    /** Null until it is loaded. */
    internal val week: StateFlow<Week?> =
        combine(today, updates.filterNotNull(), upcoming, chosen) { today, updates, upcoming, chosen ->
            val days = UpdatesWeek.days(today, updates, upcoming, TimeZone.currentSystemDefault())
            Week(today, days, UpdatesWeek.shownDay(days, today, chosen))
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    /** The titles of a day, which is the one before while the next is loading. */
    internal val cards: StateFlow<DayCards?> = combine(week.filterNotNull(), history, ::Pair)
        .mapLatest { (week, history) ->
            val lastRead = history.distinctBy { it.mangaId }.associate { it.mangaId to it.chapterId }
            val cards = week.titles.mapNotNull { title ->
                getManga.await(title.mangaId)?.let {
                    val chapters = getNextChapters.await(title.mangaId, onlyUnread = false)
                    UpdatesWeek.card(title, it, chapters, lastRead[title.mangaId])
                }
            }
            DayCards(week.shown, UpdatesWeek.ordered(cards))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    /** The ids of the chapters to go on with that are already there. */
    internal val downloaded: StateFlow<Set<Long>> =
        combine(cards.filterNotNull(), downloadCache.changes, downloadManager.queueState) { day, _, _ ->
            day.cards.mapNotNull { card ->
                card.next?.takeIf {
                    downloadManager.isChapterDownloaded(
                        it.name,
                        it.scanlator,
                        it.url,
                        card.manga.title,
                        card.manga.source,
                    )
                }?.id
            }.toSet()
        }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), emptySet())

    fun show(updates: List<UpdatesWithRelations>) {
        this.updates.value = updates
    }

    fun choose(date: LocalDate?) {
        chosen.value = date
    }

    internal data class Week(val today: LocalDate, val days: List<WeekDay>, val shown: LocalDate) {
        val titles get() = days.firstOrNull { it.date == shown }?.titles.orEmpty()
    }

    internal data class DayCards(val date: LocalDate, val cards: List<WeekCard>)
}
