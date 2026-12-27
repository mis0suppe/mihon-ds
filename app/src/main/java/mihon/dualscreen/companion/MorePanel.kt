package mihon.dualscreen.companion

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import tachiyomi.presentation.core.util.collectAsState

enum class MoreView { STATISTICS, QUEUE }

/** The statistics of the history panel, and the downloads while there are some. */
@Composable
internal fun MorePanel(view: MoreView, onView: (MoreView) -> Unit) {
    val history = metroViewModel<HistoryPanelViewModel>()
    val downloads = metroViewModel<DownloadsViewModel>()
    val queue by downloads.queue.collectAsStateWithLifecycle()
    val collapsed by downloads.collapsed.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scrollState = rememberScrollState()

    val requests = CompanionBridge.moreRequests
    // Only for a new request. Otherwise coming back from a screen would lose the scroll position
    val answered = remember { requests }
    LaunchedEffect(requests) { if (requests != answered) scrollState.animateScrollTo(0) }

    Box(Modifier.fillMaxSize()) {
        when (view) {
            MoreView.STATISTICS -> HistoryStatistics(
                viewModel = history,
                onTitle = CompanionBridge::showTitleInHistory,
                scrollState = scrollState,
                queued = queue.size,
                downloadsFloat = collapsed,
                downloads = if (queue.isEmpty()) {
                    null
                } else {
                    { modifier -> Downloads(downloads, { onView(MoreView.QUEUE) }, modifier) }
                },
            )
            MoreView.QUEUE -> {
                StatisticsBackdrop(history)
                Box(Modifier.systemBarsPadding()) {
                    DownloadsPanel(downloads, snackbar, onBack = { onView(MoreView.STATISTICS) })
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).systemBarsPadding())
    }
}
