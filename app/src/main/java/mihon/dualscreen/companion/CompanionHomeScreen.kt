package mihon.dualscreen.companion

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.launch
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.domain.manga.model.MangaCover as MangaCoverData

/** Root of the companion's stack: a panel that matches what the main display shows. */
object CompanionHomeScreen : Screen() {

    private fun readResolve(): Any = CompanionHomeScreen

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val tabs = CompanionBridge.tabNavigator.takeIf { LocalWindowHalf.current == null }
        val panel = CompanionBridge.panel
        var libraryView by rememberSaveable { mutableStateOf(LibraryView.TITLES) }
        LaunchedEffect(panel) { if (panel != CompanionPanel.LIBRARY) libraryView = LibraryView.TITLES }
        // Below the keyboard the bar would only take room from the search
        val hasTabs = tabs != null && !WindowInsets.isImeVisible
        Column {
            val bar = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
            Box(Modifier.weight(1f).then(if (hasTabs) Modifier.consumeWindowInsets(bar) else Modifier)) {
                Panel(panel, libraryView, onLibraryView = { libraryView = it })
            }
            if (hasTabs) CompanionTabs(tabs, onReselectLibrary = { libraryView = LibraryView.SETTINGS })
        }
    }

    @Composable
    private fun Panel(panel: CompanionPanel, libraryView: LibraryView, onLibraryView: (LibraryView) -> Unit) {
        when (panel) {
            CompanionPanel.LOGO -> Logo()
            CompanionPanel.LIBRARY -> LibraryPanel(libraryView, onLibraryView)
            CompanionPanel.UPDATES -> UpdatesPanel()
            CompanionPanel.HISTORY -> HistoryPanel()
            CompanionPanel.BROWSE -> BrowsePanel()
            CompanionPanel.MORE -> MorePanel()
            CompanionPanel.SOURCE -> SourcePanel()
            CompanionPanel.DEFAULT -> DefaultPanel()
        }
    }
}

@Composable
internal fun DefaultPanel() {
    val viewModel = metroViewModel<CompanionHomeViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (state.history.isEmpty() && state.downloads == 0) {
        Logo()
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = WindowInsets.systemBars.asPaddingValues(),
    ) {
        if (state.downloads > 0) {
            item(key = "downloads") {
                Downloads(
                    count = state.downloads,
                    running = state.downloading,
                    onClick = { navigator.push(DownloadQueueScreen) },
                )
            }
        }
        if (state.history.isNotEmpty()) {
            item(key = "resume") { Header(stringResource(MR.strings.action_resume)) }
            items(state.history, key = { it.mangaId }) { history ->
                ResumeItem(
                    history = history,
                    onClickCover = { navigator.push(MangaScreen(history.mangaId)) },
                    onClick = {
                        scope.launch {
                            val chapterId = viewModel.nextChapterId(history)
                            if (chapterId != null) {
                                context.startActivity(ReaderActivity.newIntent(context, history.mangaId, chapterId))
                            } else {
                                navigator.push(MangaScreen(history.mangaId))
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun Header(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
internal fun ContinueReadingSection(continueReading: ContinueReading?) {
    val (history, chapter) = continueReading ?: return
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current

    Header(stringResource(MR.strings.action_resume))
    ResumeItem(
        history = history,
        chapterNumber = chapter.chapterNumber,
        lastPageRead = chapter.lastPageRead,
        onClickCover = { navigator.push(MangaScreen(history.mangaId)) },
        onClick = { context.startActivity(ReaderActivity.newIntent(context, history.mangaId, chapter.id)) },
    )
}

@Composable
private fun Downloads(count: Int, running: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(MaterialTheme.padding.medium),
    ) {
        Text(stringResource(MR.strings.label_download_queue), style = MaterialTheme.typography.titleMedium)
        val remaining = pluralStringResource(MR.plurals.download_queue_summary, count = count, count)
        Text(
            text = if (running) remaining else "${stringResource(MR.strings.paused)} • $remaining",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun ResumeItem(
    history: HistoryWithRelations,
    onClickCover: () -> Unit,
    onClick: () -> Unit,
    chapterNumber: Double = history.chapterNumber,
    lastPageRead: Int = 0,
) {
    val progress = listOfNotNull(
        stringResource(MR.strings.display_mode_chapter, formatChapterNumber(chapterNumber))
            .takeIf { chapterNumber > -1 },
        stringResource(MR.strings.chapter_progress, lastPageRead + 1).takeIf { lastPageRead > 0 },
    )
    CoverItem(history.coverData, history.title, progress.joinToString(" • "), onClickCover, onClick)
}

@Composable
internal fun CoverItem(
    cover: MangaCoverData,
    title: String,
    subtitle: String,
    onClickCover: () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .height(96.dp)
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MangaCover.Book(data = cover, onClick = onClickCover)
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Logo() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
            painter = painterResource(R.drawable.ic_mihon),
            contentDescription = null,
            modifier = Modifier.size(96.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Hides the companion while the app is locked. A window of its own, so that it also covers open dialogs. */
@Composable
internal fun CompanionLockCover() {
    // The dialog fades in, this does not
    Surface(Modifier.fillMaxSize()) {}
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize()) { Logo() }
    }
}
