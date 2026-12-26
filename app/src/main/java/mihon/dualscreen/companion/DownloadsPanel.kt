package mihon.dualscreen.companion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.automirroredrounded.Sort
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.KeyboardArrowLeft
import mihon.icons.materialsymbols.rounded.KeyboardArrowRight
import mihon.icons.materialsymbols.roundedfilled.Pause
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** A [DownloadBar], or only a [DownloadRing] once the user has made it small. */
@Composable
internal fun Downloads(viewModel: DownloadsViewModel, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val collapsed by viewModel.collapsed.collectAsState()
    if (collapsed) {
        DownloadRing(viewModel, onClick, onExpand = { viewModel.collapsed.set(false) })
    } else {
        DownloadBar(viewModel, onClick, onCollapse = { viewModel.collapsed.set(true) }, modifier)
    }
}

private val RING = 44.dp

/** The covers behind the ring, and how much of each one shows. */
private val WAITING = 32.dp
private val PEEK = 18.dp
private const val WIDE_RING = 400

/** The running download, behind it the next titles and the number of chapters that wait. */
@Composable
private fun DownloadRing(viewModel: DownloadsViewModel, onClick: () -> Unit, onExpand: () -> Unit) {
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val download = queue.firstOrNull { it.status == Download.State.DOWNLOADING } ?: queue.firstOrNull() ?: return
    val progress by download.progressFlow.collectAsStateWithLifecycle(download.progress)
    val running by viewModel.running.collectAsStateWithLifecycle(false)
    val failed = failedDownloads(queue, viewModel.isPaused)
    Row(
        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape).padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val waiting = DownloadGroups.waiting(queue, download)
        // On a small display the line next to it needs the room more
        val covers = waiting.titles.takeIf { LocalConfiguration.current.screenWidthDp >= WIDE_RING }.orEmpty()
        Row(
            modifier = Modifier.clickable(interactionSource = null, indication = null, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(RING + PEEK * covers.size)) {
                // The first one lies on top of the others
                covers.indices.reversed().forEach { index ->
                    MangaCover.Square(
                        data = covers[index],
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = RING - WAITING + PEEK * (index + 1))
                            .size(WAITING)
                            .border(2.dp, MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                            .padding(2.dp),
                        shape = CircleShape,
                    )
                }
                Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)) {
                    RingButton(
                        icon = MaterialSymbols.Rounded.Download,
                        label = stringResource(MR.strings.label_download_queue) + ", " +
                            pluralStringResource(MR.plurals.download_queue_summary, queue.size, queue.size),
                        progress = progress.takeIf { failed.isEmpty() },
                        cover = download.manga,
                        waits = running,
                        onClick = onClick,
                    )
                }
            }
            if (waiting.chapters > 0) {
                Text(
                    text = "+${waiting.chapters}",
                    modifier = Modifier.padding(start = 6.dp).clearAndSetSemantics {},
                    maxLines = 1,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        SizeButton(
            icon = MaterialSymbols.Rounded.KeyboardArrowRight,
            label = stringResource(MR.strings.downloads_panel_expand),
            onClick = onExpand,
        )
    }
}

/** Narrower than the other buttons, to leave the bar its text. */
@Composable
private fun SizeButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(36.dp, 44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Calls [onSwipe] at the end of a swipe to the left. */
@Composable
private fun Modifier.onSwipeLeft(onSwipe: () -> Unit): Modifier {
    val least = with(LocalDensity.current) { 48.dp.toPx() }
    var moved by remember { mutableFloatStateOf(0f) }
    return draggable(
        state = rememberDraggableState { moved += it },
        orientation = Orientation.Horizontal,
        onDragStarted = { moved = 0f },
        onDragStopped = { if (moved < -least) onSwipe() },
    )
}

/** The download that runs, and the way to the whole queue. */
@Composable
private fun DownloadBar(
    viewModel: DownloadsViewModel,
    onClick: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val running by viewModel.running.collectAsStateWithLifecycle(false)
    val download = queue.firstOrNull { it.status == Download.State.DOWNLOADING } ?: queue.firstOrNull() ?: return
    val progress by download.progressFlow.collectAsStateWithLifecycle(download.progress)
    val failed = failedDownloads(queue, viewModel.isPaused).size
    val issue by viewModel.networkIssue.collectAsStateWithLifecycle(null)
    val stateColor = MaterialTheme.colorScheme.run { if (failed > 0) error else onSurfaceVariant }
    // Two lines of a large font fit into the bar of a low display
    val lineHeight = 1.2.em

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClickLabel = stringResource(MR.strings.label_download_queue), onClick = onClick)
            .onSwipeLeft(onCollapse)
            .padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SizeButton(
            icon = MaterialSymbols.Rounded.KeyboardArrowLeft,
            label = stringResource(MR.strings.downloads_panel_collapse),
            onClick = onCollapse,
        )
        MangaCover.Book(download.manga, Modifier.fillMaxHeight().padding(vertical = 6.dp))
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "${download.manga.title}, ${download.chapter.label()}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                lineHeight = lineHeight,
                style = MaterialTheme.typography.bodyMedium,
            )
            val blocked = issue?.takeIf { !running }
            if (blocked != null) {
                Text(
                    text = stringResource(blocked),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = lineHeight,
                    style = MaterialTheme.typography.bodySmall,
                    color = stateColor,
                )
                return@Column
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Progress(progress, Modifier.weight(1f))
                Text(
                    text = when {
                        failed > 0 -> failedText(failed)
                        !running -> stringResource(MR.strings.paused)
                        queue.size == 1 -> "$progress %"
                        else -> pluralStringResource(MR.plurals.download_queue_summary, queue.size, queue.size)
                    },
                    maxLines = 1,
                    lineHeight = lineHeight,
                    style = MaterialTheme.typography.bodySmall,
                    color = stateColor,
                )
            }
        }
        RunButton(viewModel, running)
    }
}

/** Starting also tries the failed ones again. */
@Composable
private fun RunButton(viewModel: DownloadsViewModel, running: Boolean) {
    RoundButton(
        icon = if (running) MaterialSymbols.RoundedFilled.Pause else MaterialSymbols.RoundedFilled.PlayArrow,
        label = stringResource(if (running) MR.strings.action_pause else MR.strings.action_resume),
        onClick = { viewModel.setRunning(!running) },
    )
}

@Composable
private fun Progress(percent: Int, modifier: Modifier = Modifier) {
    LinearProgressIndicator(progress = { percent / 100f }, modifier = modifier, drawStopIndicator = {})
}

@Composable
private fun failedText(count: Int) = pluralStringResource(MR.plurals.downloads_panel_failed, count, count)

@Composable
private fun failedDownloads(queue: List<Download>, paused: Boolean): List<Download> =
    queue.filter {
        val status by it.statusFlow.collectAsStateWithLifecycle()
        DownloadGroups.hasFailed(status, paused)
    }

@Composable
internal fun Chapter.label(): String =
    if (isRecognizedNumber) {
        stringResource(MR.strings.display_mode_chapter, formatChapterNumber(chapterNumber))
    } else {
        name
    }

/** The download queue by title, and the chapters of a title to choose from. */
@Composable
internal fun DownloadsPanel(viewModel: DownloadsViewModel, snackbar: SnackbarHostState, onBack: () -> Unit) {
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val running by viewModel.running.collectAsStateWithLifecycle(false)
    val failed = failedDownloads(queue, viewModel.isPaused)
    val issue by viewModel.networkIssue.collectAsStateWithLifecycle(null)
    var opened by rememberSaveable { mutableStateOf<Long?>(null) }
    val groups = remember(queue) { DownloadGroups.of(queue) }
    val group = groups.find { it.manga.id == opened }
    // The last chapter is done
    LaunchedEffect(group == null) { if (group == null) opened = null }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val cancel = { downloads: List<Download> ->
        scope.launch {
            val cancelled = viewModel.cancel(downloads)
            val result = snackbar.showSnackbar(
                message = context.pluralStringResource(
                    MR.plurals.downloads_panel_cancelled,
                    downloads.size,
                    downloads.size,
                ),
                actionLabel = context.stringResource(MR.strings.action_undo),
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.restore(cancelled)
        }
        Unit
    }
    BackHandler { if (group != null) opened = null else onBack() }

    val blocked = issue?.takeIf { !running }
    val state = when {
        queue.isEmpty() -> stringResource(MR.strings.information_no_downloads)
        blocked != null -> stringResource(blocked)
        else -> listOfNotNull(
            stringResource(MR.strings.paused).takeIf { !running && failed.isEmpty() },
            (group?.downloads ?: queue).size.let { pluralStringResource(MR.plurals.download_queue_summary, it, it) },
            failed.count { group == null || it in group.downloads }.takeIf { it > 0 }?.let { failedText(it) },
        ).joinToString()
    }
    if (group != null) {
        QueuedTitle(
            group = group,
            state = state,
            failed = failed.filter { it in group.downloads },
            isFirst = group == groups.first(),
            onBack = { opened = null },
            onMoveToTop = {
                viewModel.moveToTop(group.manga.id)
                opened = null
            },
            onRetry = viewModel::retry,
            onCancel = cancel,
        )
    } else {
        QueuedTitles(viewModel, groups, state, running, failed, onBack, onOpen = { opened = it }) { cancel(queue) }
    }
}

@Composable
private fun QueueHeader(title: String, state: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier.padding(horizontal = 20.dp).heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(
            icon = MaterialSymbols.AutoMirroredRounded.ArrowBack,
            label = stringResource(MR.strings.action_bar_up_description),
            onClick = onBack,
        )
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            Text(
                text = state,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        actions()
    }
}

@Composable
private fun QueuedTitles(
    viewModel: DownloadsViewModel,
    groups: List<DownloadGroup>,
    state: String,
    running: Boolean,
    failed: List<Download>,
    onBack: () -> Unit,
    onOpen: (Long) -> Unit,
    onCancelAll: () -> Unit,
) {
    val navigator = LocalNavigator.currentOrThrow
    BoxWithConstraints {
        // Narrow displays are high ones
        val buttonInHeader = maxWidth >= 420.dp
        Column(Modifier.fillMaxSize().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QueueHeader(stringResource(MR.strings.pref_category_downloads), state, onBack) {
                if (groups.isEmpty()) return@QueueHeader
                RunButton(viewModel, running)
                // The screen of Mihon sorts by date and number and moves single chapters
                RoundButton(
                    icon = MaterialSymbols.AutoMirroredRounded.Sort,
                    label = stringResource(MR.strings.action_sort),
                    onClick = { navigator.push(DownloadQueueScreen) },
                )
                if (buttonInHeader) CancelAllButton(onCancelAll)
            }
            if (groups.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(MR.strings.information_no_downloads),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                return@Column
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(300.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(
                    items = groups,
                    key = { _, group -> group.manga.id },
                    span = { index, _ -> GridItemSpan(if (index == 0) maxLineSpan else 1) },
                ) { index, group ->
                    QueuedTitleCard(
                        group = group,
                        failed = failed.count { it in group.downloads },
                        isFirst = index == 0,
                        onClick = { onOpen(group.manga.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            if (!buttonInHeader) {
                CancelAllButton(onCancelAll, Modifier.padding(horizontal = 20.dp).padding(bottom = 14.dp))
            }
        }
    }
}

@Composable
private fun CancelAllButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalButton(onClick, modifier) { Text(stringResource(MR.strings.action_cancel_all), maxLines = 1) }
}

/** @param isFirst The one that is loading, or will be next. It is larger than the others. */
@Composable
private fun QueuedTitleCard(
    group: DownloadGroup,
    failed: Int,
    isFirst: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val first = group.downloads.first()
    val status by first.statusFlow.collectAsStateWithLifecycle()
    val progress by first.progressFlow.collectAsStateWithLifecycle(first.progress)
    val isLoading = status == Download.State.DOWNLOADING
    Row(
        modifier = modifier
            .fillMaxWidth()
            .panelCard(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .height(if (isFirst) 104.dp else 72.dp)
            .padding(start = 8.dp, top = 8.dp, end = 10.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MangaCover.Book(group.manga, Modifier.fillMaxHeight())
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = group.manga.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
            )
            val range = DownloadGroups.range(group.downloads)
            Text(
                text = when {
                    failed > 0 -> failedText(failed)
                    isLoading && first.chapter.isRecognizedNumber ->
                        stringResource(
                            MR.strings.downloads_panel_loading,
                            formatChapterNumber(first.chapter.chapterNumber),
                        )
                    group.downloads.size == 1 -> first.chapter.label()
                    range == null ->
                        pluralStringResource(MR.plurals.manga_num_chapters, group.downloads.size, group.downloads.size)
                    else -> stringResource(
                        MR.strings.downloads_panel_range,
                        formatChapterNumber(range.first),
                        formatChapterNumber(range.second),
                    )
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = if (failed > 0) colors.error else colors.onSurfaceVariant,
            )
            if (isFirst || isLoading) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Progress(progress, Modifier.weight(1f))
                    Text("$progress %", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
        if (group.downloads.size > 1) {
            Badge(containerColor = colors.secondaryContainer, contentColor = colors.onSecondaryContainer) {
                Text(
                    text = group.downloads.size.toString(),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        Icon(MaterialSymbols.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.onSurfaceVariant)
    }
}

/** The chapters of a title as tiles, so that many of them fit. */
@Composable
private fun QueuedTitle(
    group: DownloadGroup,
    state: String,
    failed: List<Download>,
    isFirst: Boolean,
    onBack: () -> Unit,
    onMoveToTop: () -> Unit,
    onRetry: (List<Download>) -> Unit,
    onCancel: (List<Download>) -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    val selected = group.downloads.filter { it.chapter.id in chosen }
    Column(Modifier.fillMaxSize().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        QueueHeader(group.manga.title, state, onBack)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(54.dp),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = group.downloads,
                key = { it.chapter.id },
                // A name needs a line of its own
                span = { GridItemSpan(if (it.chapter.isRecognizedNumber) 1 else maxLineSpan) },
            ) { download ->
                val id = download.chapter.id
                ChapterTile(download, id in chosen, download in failed) {
                    chosen = if (id in chosen) chosen - id else chosen + id
                }
            }
        }
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val label = Modifier.weight(1f, fill = false)
            if (selected.isNotEmpty()) {
                FilledTonalButton({ chosen = emptyList() }, label) {
                    ButtonText(stringResource(MR.strings.downloads_panel_clear_selection))
                }
                Button(
                    onClick = {
                        onCancel(selected)
                        chosen = emptyList()
                    },
                    modifier = label,
                ) {
                    ButtonText(stringResource(MR.strings.downloads_panel_cancel_selected, selected.size))
                }
            } else {
                if (failed.isNotEmpty()) {
                    Button({ onRetry(failed) }, label) { ButtonText(stringResource(MR.strings.action_retry)) }
                }
                if (!isFirst) {
                    FilledTonalButton(onMoveToTop, label) { ButtonText(stringResource(MR.strings.action_move_to_top)) }
                }
                FilledTonalButton({ onCancel(group.downloads) }, label) {
                    ButtonText(
                        if (group.downloads.size == 1) {
                            stringResource(MR.strings.action_cancel)
                        } else {
                            stringResource(MR.strings.downloads_panel_cancel_all, group.downloads.size)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ButtonText(text: String) {
    Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun ChapterTile(download: Download, selected: Boolean, failed: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val status by download.statusFlow.collectAsStateWithLifecycle()
    val progress by download.progressFlow.collectAsStateWithLifecycle(download.progress)
    val (ground, content) = when {
        selected -> colors.primary to colors.onPrimary
        failed -> colors.errorContainer to colors.onErrorContainer
        else -> colors.surfaceContainerHigh to colors.onSurface
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ground)
            .drawBehind {
                if (!selected && status == Download.State.DOWNLOADING) {
                    drawRect(colors.primaryContainer, size = Size(size.width * progress / 100, size.height))
                }
            }
            .toggleable(selected, onValueChange = { onToggle() })
            .heightIn(min = 46.dp)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        val chapter = download.chapter
        Text(
            text = if (chapter.isRecognizedNumber) formatChapterNumber(chapter.chapterNumber) else chapter.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleSmall,
            color = content,
        )
    }
}
