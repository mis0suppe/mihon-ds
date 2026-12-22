package mihon.dualscreen.companion

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.updates.interactor.GetUpdates
import tachiyomi.domain.updates.model.UpdatesWithRelations
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

private const val NEW_CHAPTERS_SHOWN = 10

/** About as far back as the updates screen goes. */
private val NEW_CHAPTERS_SINCE = 90.days

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class HistoryPanelViewModel(
    getHistory: GetHistory,
    getUpdates: GetUpdates,
) : ViewModel() {

    val newChapters: StateFlow<List<UpdatesWithRelations>> = combine(
        getUpdates.subscribe(read = false, after = Clock.System.now() - NEW_CHAPTERS_SINCE),
        getHistory.subscribe(""),
    ) { updates, history -> newChaptersOfReadTitles(updates, history).take(NEW_CHAPTERS_SHOWN) }
        .catch {
            logcat(LogPriority.ERROR, it)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), emptyList())
}

/** Continue reading, reading statistics and new chapters of the titles in the history. */
@Composable
internal fun HistoryPanel() {
    val continueReading by metroViewModel<ContinueReadingViewModel>().state.collectAsStateWithLifecycle()
    val newChapters by metroViewModel<HistoryPanelViewModel>().newChapters.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.currentOrThrow

    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState())) {
        ContinueReadingSection(continueReading)
        Header(stringResource(MR.strings.label_stats))
        ReadingStatsRow()
        if (newChapters.isNotEmpty()) {
            Header(stringResource(MR.strings.label_recent_updates))
            newChapters.forEach { update ->
                val open = { navigator.push(MangaScreen(update.mangaId)) }
                CoverItem(update.coverData, update.mangaTitle, update.chapterName, onClickCover = open, onClick = open)
            }
        }
    }
}
