package mihon.dualscreen.companion

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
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
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

private const val DOWNLOADS_SHOWN = 5

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class DownloadsViewModel(
    private val downloadManager: DownloadManager,
) : ViewModel() {

    val queue = downloadManager.queueState
    val running = downloadManager.isDownloaderRunning

    fun setRunning(run: Boolean) {
        if (!run) {
            viewModelScope.launch { downloadManager.pauseDownloads() }
        } else {
            downloadManager.startDownloads()
        }
    }
}

/** The front of the download queue. Says so when there are no downloads, so that it is never blank. */
@Composable
internal fun DownloadsSection() {
    val viewModel = metroViewModel<DownloadsViewModel>()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val running by viewModel.running.collectAsStateWithLifecycle(false)
    val navigator = LocalNavigator.currentOrThrow

    Column(Modifier.fillMaxWidth().clickable { navigator.push(DownloadQueueScreen) }) {
        Header(stringResource(MR.strings.label_download_queue))
        val remaining = pluralStringResource(MR.plurals.download_queue_summary, count = queue.size, queue.size)
        Text(
            text = when {
                queue.isEmpty() -> stringResource(MR.strings.information_no_downloads)
                running -> remaining
                else -> "${stringResource(MR.strings.paused)} • $remaining"
            },
            modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        queue.take(DOWNLOADS_SHOWN).forEach { DownloadItem(it) }
    }
    if (queue.isNotEmpty()) {
        FilterChip(
            selected = false,
            onClick = { viewModel.setRunning(!running) },
            label = { Text(stringResource(if (running) MR.strings.action_pause else MR.strings.action_resume)) },
            modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
        )
    }
}

@Composable
private fun DownloadItem(download: Download) {
    val status by download.statusFlow.collectAsStateWithLifecycle()
    val progress by download.progressFlow.collectAsStateWithLifecycle(download.progress)

    Column(
        modifier = Modifier.padding(
            horizontal = MaterialTheme.padding.medium,
            vertical = MaterialTheme.padding.small,
        ),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
    ) {
        Text(
            text = download.manga.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = download.chapter.name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (status == Download.State.DOWNLOADING) {
            LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
        }
    }
}
