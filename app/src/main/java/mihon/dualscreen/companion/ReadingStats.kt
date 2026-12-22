package mihon.dualscreen.companion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.util.toDurationString
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.GetTotalReadDuration
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * @property today Chapters last read today.
 * @property total Read chapters of the library, as on the statistics screen.
 */
data class ReadingStats(
    val today: Int,
    val total: Long,
    val duration: Duration,
)

/** Follows the history, unlike the view model of the statistics screen. */
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class ReadingStatsViewModel(
    getHistory: GetHistory,
    getLibraryManga: GetLibraryManga,
    getTotalReadDuration: GetTotalReadDuration,
) : ViewModel() {

    val state: StateFlow<ReadingStats?> = combine(
        getHistory.subscribe(""),
        getLibraryManga.subscribe(),
    ) { history, library ->
        val zone = ZoneId.systemDefault()
        val day = LocalDate.now(zone)
        // The list has only the newest chapter of each title, which is enough to find the titles read today
        val readToday = history.filter { countReadOn(day, zone, listOf(it.readAt)) > 0 }.map { it.mangaId }.distinct()
        ReadingStats(
            today = readToday.sumOf { mangaId -> countReadOn(day, zone, getHistory.await(mangaId).map { it.readAt }) },
            total = library.distinctBy { it.id }.sumOf { it.readCount },
            duration = getTotalReadDuration.await().milliseconds,
        )
    }
        .catch { logcat(LogPriority.ERROR, it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)
}

@Composable
internal fun ReadingStatsRow() {
    val state by metroViewModel<ReadingStatsViewModel>().state.collectAsStateWithLifecycle()
    val stats = state ?: return

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Stat(stats.today.toString(), stringResource(MR.strings.relative_time_today))
        Stat(stats.total.toString(), stringResource(MR.strings.label_read_chapters))
        Stat(
            value = stats.duration.toDurationString(
                LocalContext.current,
                fallback = stringResource(MR.strings.not_applicable),
            ),
            label = stringResource(MR.strings.label_read_duration),
        )
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
