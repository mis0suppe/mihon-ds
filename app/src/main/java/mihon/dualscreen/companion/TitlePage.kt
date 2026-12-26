package mihon.dualscreen.companion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.components.DownloadDropdownMenu
import eu.kanade.presentation.manga.DownloadAction
import eu.kanade.presentation.manga.components.ChapterDownloadAction
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.ui.manga.ChapterList
import eu.kanade.tachiyomi.ui.manga.MangaViewModel
import eu.kanade.tachiyomi.util.system.copyToClipboard
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.automirroredrounded.Label
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.EditNote
import mihon.icons.materialsymbols.rounded.Favorite
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.MoreVert
import mihon.icons.materialsymbols.rounded.Public
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.rounded.Share
import mihon.icons.materialsymbols.rounded.SwapCalls
import mihon.icons.materialsymbols.rounded.Sync
import mihon.icons.materialsymbols.roundedfilled.Favorite
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.service.getChapterSort
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.VerticalFastScroller
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Instant

/** The height of the bar for selected chapters, with labels of two lines. */
private val SELECTION = 164.dp

/** What Mihon's screen of a title can do. An action that is null does not exist for this title. */
class TitleActions(
    val swipeStart: LibraryPreferences.ChapterSwipeAction,
    val swipeEnd: LibraryPreferences.ChapterSwipeAction,
    val onBack: () -> Unit,
    val onChapter: (Chapter) -> Unit,
    val onDownloadChapter: ((List<ChapterList.Item>, ChapterDownloadAction) -> Unit)?,
    val downloadProgress: (chapterId: Long) -> Int,
    val onLibrary: () -> Unit,
    val onWebView: (() -> Unit)?,
    val onWebViewLongClick: (() -> Unit)?,
    val onTracking: () -> Unit,
    val onGenre: (String) -> Unit,
    val onSettings: () -> Unit,
    val onRefresh: () -> Unit,
    val onSearch: (query: String, global: Boolean) -> Unit,
    val onCover: () -> Unit,
    val onShare: (() -> Unit)?,
    val onDownload: ((DownloadAction) -> Unit)?,
    val onCategories: (() -> Unit)?,
    val onInterval: (() -> Unit)?,
    val onMigrate: (() -> Unit)?,
    val onNotes: () -> Unit,
    val onBookmark: (List<Chapter>, Boolean) -> Unit,
    val onMarkRead: (List<Chapter>, Boolean) -> Unit,
    val onMarkPreviousRead: (Chapter) -> Unit,
    val onDelete: (List<Chapter>) -> Unit,
    val onSwipe: (ChapterList.Item, LibraryPreferences.ChapterSwipeAction) -> Unit,
    val onSelect: (ChapterList.Item, selected: Boolean, fromLongPress: Boolean) -> Unit,
    val onSelectAll: (Boolean) -> Unit,
    val onInvertSelection: () -> Unit,
)

/** Hook for Mihon's screen of a title, which keeps its own layout on the main display. */
@Composable
fun showsTitlePage(): Boolean = LocalOnCompanion.current

/**
 * A title on the companion: the cover and what is needed most stay in sight, info and chapters are one page.
 *
 * Its dialogs are those of Mihon's screen.
 */
@Composable
fun TitlePage(
    state: MangaViewModel.State.Success,
    snackbarHostState: SnackbarHostState,
    nextUpdate: Instant?,
    actions: TitleActions,
) {
    val manga = state.manga
    val viewModel = assistedMetroViewModel<TitlePageViewModel, TitlePageViewModel.Factory> { create(manga.id) }
    val lastRead by viewModel.lastRead.collectAsStateWithLifecycle()

    BackHandler(enabled = state.isAnySelected) { actions.onSelectAll(false) }

    Box(Modifier.fillMaxSize()) {
        PanelBackdrop(manga)
        // Where the list starts depends on it
        val last = lastRead ?: return@Box
        val next = remember(state.chapters, manga, last.chapterId) {
            val chapters = state.chapters.map { it.chapter }.sortedWith(getChapterSort(manga, sortDescending = false))
            LibraryStage.nextChapter(chapters, last.chapterId, orFirstUnread = true)
        }
        val isStarted = state.hasReadChapters || (next?.lastPageRead ?: 0) > 0
        val listState = rememberTitleListState(state, next, isStarted, last)

        BoxWithConstraints(Modifier.systemBarsPadding()) {
            val layout = TitleLayout.of(maxWidth.value.toInt(), maxHeight.value.toInt(), LocalDensity.current.fontScale)
            val primary: @Composable (Modifier) -> Unit = { ReadOn(state, next, isStarted, actions.onChapter, it) }
            val chapters: @Composable () -> Unit = {
                TabsAndTools(state, next, listState, actions)
                TitleList(state, next, nextUpdate, listState, layout, actions)
            }
            val page = Modifier.fillMaxSize().padding(start = layout.edge.dp, top = TitleLayout.TOP.dp)
            if (layout.isHeader) {
                Column(page) {
                    Header(state, layout, actions, primary, Modifier.padding(end = layout.edge.dp))
                    chapters()
                }
            } else {
                Row(page, horizontalArrangement = Arrangement.spacedBy(layout.gap.dp)) {
                    Side(state, layout, actions, primary)
                    Column(Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.padding(end = layout.edge.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Names(state, layout, actions, Modifier.weight(1f))
                            Menu(actions, enabled = !state.isAnySelected)
                        }
                        chapters()
                    }
                }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).systemBarsPadding()) {
            SnackbarHost(snackbarHostState)
            ChapterSelection(state.selectedChapters, actions)
        }
    }
}

/** A list that opens where the user goes on, and that goes along with the reading until the user scrolls. */
@Composable
private fun rememberTitleListState(
    state: MangaViewModel.State.Success,
    next: Chapter?,
    isStarted: Boolean,
    lastRead: LastRead,
): LazyListState {
    val rows = state.rowIds()
    val listState = rememberLazyListState(TitleList.start(rows, next?.id, isStarted))
    val readAt by rememberUpdatedState(lastRead.at)
    var seen by rememberSaveable { mutableLongStateOf(lastRead.at) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { if (it is DragInteraction.Start) seen = readAt }
    }
    LaunchedEffect(lastRead.at, next?.id) {
        if (lastRead.at != seen && next != null && !state.isAnySelected) {
            listState.scrollToItem(TitleList.chaptersFrom(rows, next.id))
        }
    }
    return listState
}

private fun MangaViewModel.State.Success.rowIds(): List<Long?> =
    chapterListItems.map { (it as? ChapterList.Item)?.id }

/** The left column. */
@Composable
private fun Side(
    state: MangaViewModel.State.Success,
    layout: TitleLayout,
    actions: TitleActions,
    primary: @Composable (Modifier) -> Unit,
) {
    Column(
        modifier = Modifier.width(layout.side.dp),
        verticalArrangement = Arrangement.spacedBy(TitleLayout.GAP.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (layout.backBesideCover) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Back(actions)
                Cover(state.manga, layout, actions)
            }
        } else {
            Back(actions, Modifier.align(Alignment.Start))
            Cover(state.manga, layout, actions)
        }
        primary(Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Circles(state, actions) }
    }
}

/** Takes the place of [Side] and the names where the page is narrow. */
@Composable
private fun Header(
    state: MangaViewModel.State.Success,
    layout: TitleLayout,
    actions: TitleActions,
    primary: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.height(layout.coverHeight.dp), horizontalArrangement = Arrangement.spacedBy(layout.gap.dp)) {
        Cover(state.manga, layout, actions)
        Column {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Back(actions)
                Names(state, layout, actions, Modifier.weight(1f))
                Menu(actions, enabled = !state.isAnySelected)
            }
            if (layout.stacksButtons) {
                primary(Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.padding(top = TitleLayout.GAP.dp),
                    horizontalArrangement = Arrangement.spacedBy(TitleLayout.GAP.dp),
                ) {
                    Circles(state, actions)
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    primary(Modifier.weight(1f))
                    Circles(state, actions)
                }
            }
        }
    }
}

@Composable
private fun Back(actions: TitleActions, modifier: Modifier = Modifier) {
    RoundButton(
        icon = MaterialSymbols.AutoMirroredRounded.ArrowBack,
        label = stringResource(MR.strings.action_bar_up_description),
        onClick = actions.onBack,
        modifier = modifier,
    )
}

@Composable
private fun Cover(manga: Manga, layout: TitleLayout, actions: TitleActions) {
    MangaCover.Book(
        data = manga,
        modifier = Modifier.height(layout.coverHeight.dp),
        contentDescription = stringResource(MR.strings.manga_cover),
        shape = MaterialTheme.shapes.medium,
        onClick = actions.onCover,
    )
}

/** The button for the next chapter. */
@Composable
private fun ReadOn(
    state: MangaViewModel.State.Success,
    next: Chapter?,
    isStarted: Boolean,
    onChapter: (Chapter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAllRead = next == null && state.hasReadChapters
    PrimaryButton(
        icon = if (isAllRead) MaterialSymbols.Rounded.Check else MaterialSymbols.RoundedFilled.PlayArrow,
        label = when {
            isAllRead -> stringResource(MR.strings.updates_panel_up_to_date)
            !isStarted -> stringResource(MR.strings.action_start)
            next == null || !next.isRecognizedNumber -> stringResource(MR.strings.action_resume)
            else -> stringResource(MR.strings.display_mode_chapter, formatChapterNumber(next.chapterNumber))
        },
        onClick = { if (next != null) onChapter(next) },
        modifier = modifier,
        enabled = next != null,
    )
}

/** Library, tracking and WebView. */
@Composable
private fun Circles(state: MangaViewModel.State.Success, actions: TitleActions) {
    val inLibrary = state.manga.favorite
    CircleButton(
        icon = if (inLibrary) MaterialSymbols.RoundedFilled.Favorite else MaterialSymbols.Rounded.Favorite,
        label = stringResource(if (inLibrary) MR.strings.in_library else MR.strings.add_to_library),
        onClick = actions.onLibrary,
        onLongClick = actions.onCategories,
        isOn = inLibrary,
    )
    CircleButton(
        icon = MaterialSymbols.Rounded.Sync,
        label = if (state.trackingCount == 0) {
            stringResource(MR.strings.manga_tracking_tab)
        } else {
            pluralStringResource(MR.plurals.num_trackers, state.trackingCount, state.trackingCount)
        },
        onClick = actions.onTracking,
        count = state.trackingCount,
    )
    if (actions.onWebView != null) {
        CircleButton(
            icon = MaterialSymbols.Rounded.Public,
            label = stringResource(MR.strings.action_web_view),
            onClick = actions.onWebView,
            onLongClick = actions.onWebViewLongClick,
        )
    }
}

/** A [RoundButton] that also knows a long press. */
@Composable
private fun CircleButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    isOn: Boolean = false,
    count: Int = 0,
) {
    val colors = MaterialTheme.colorScheme
    Box {
        Box(
            modifier = Modifier
                .size(TitleLayout.BUTTON.dp)
                .clip(CircleShape)
                .background(if (isOn) colors.primary else colors.secondaryContainer)
                .combinedClickable(role = Role.Button, onLongClick = onLongClick, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, label, tint = if (isOn) colors.onPrimary else colors.onSecondaryContainer)
        }
        if (count > 0) {
            Badge(
                modifier = Modifier.align(Alignment.TopEnd),
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ) {
                Text("$count")
            }
        }
    }
}

/** Title and author. A tap searches for them everywhere, a long press copies them. */
@Composable
private fun Names(
    state: MangaViewModel.State.Success,
    layout: TitleLayout,
    actions: TitleActions,
    modifier: Modifier = Modifier,
) {
    val title = state.manga.title
    val author = state.manga.author
    val style = MaterialTheme.typography.titleLarge
    Column(modifier) {
        Text(
            text = title.ifBlank { stringResource(MR.strings.unknown_title) },
            modifier = Modifier.searches(title, actions),
            maxLines = layout.titleLines,
            overflow = TextOverflow.Ellipsis,
            style = if (layout.isHeader) style.copy(fontSize = 19.sp, lineHeight = 23.sp) else style,
        )
        val shownAuthor = author?.takeIf { it.isNotBlank() } ?: stringResource(MR.strings.unknown_author)
        Text(
            // In the header there is no room for both
            text = if (layout.isHeader) shownAuthor else "$shownAuthor • ${statusText(state.manga.status)}",
            modifier = Modifier.searches(author, actions).padding(top = 2.dp, bottom = 6.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun Modifier.searches(query: String?, actions: TitleActions): Modifier {
    if (query.isNullOrBlank()) return this
    val context = LocalContext.current
    return combinedClickable(
        interactionSource = null,
        indication = null,
        onLongClick = { context.copyToClipboard(query, query) },
        onClick = { actions.onSearch(query, true) },
    )
}

@Composable
private fun Menu(actions: TitleActions, enabled: Boolean) {
    var isOpen by remember { mutableStateOf(false) }
    val entries = listOfNotNull(
        actions.onCategories?.let {
            Triple(MR.strings.action_edit_categories, MaterialSymbols.AutoMirroredRounded.Label, it)
        },
        Triple(MR.strings.action_notes, MaterialSymbols.Rounded.EditNote, actions.onNotes),
        actions.onMigrate?.let { Triple(MR.strings.action_migrate, MaterialSymbols.Rounded.SwapCalls, it) },
        actions.onShare?.let { Triple(MR.strings.action_share, MaterialSymbols.Rounded.Share, it) },
        Triple(MR.strings.action_webview_refresh, MaterialSymbols.Rounded.Refresh, actions.onRefresh),
    )
    Box {
        RoundButton(
            icon = MaterialSymbols.Rounded.MoreVert,
            label = stringResource(MR.strings.action_menu_overflow_description),
            onClick = { isOpen = true },
            enabled = enabled,
        )
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            entries.forEach { (label, icon, onClick) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    leadingIcon = { Icon(icon, contentDescription = null) },
                    onClick = {
                        isOpen = false
                        onClick()
                    },
                )
            }
        }
    }
}

/** The two places of the page to jump to, and what changes all chapters. */
@Composable
private fun TabsAndTools(
    state: MangaViewModel.State.Success,
    next: Chapter?,
    listState: LazyListState,
    actions: TitleActions,
) {
    val scope = rememberCoroutineScope()
    val isAtChapters by remember(listState) {
        derivedStateOf {
            TitleList.isAtChapters(
                firstVisible = listState.firstVisibleItemIndex,
                canGoBack = listState.canScrollBackward,
                canGoOn = listState.canScrollForward,
            )
        }
    }
    val count = state.processedChapters.size
    Row(
        modifier = Modifier.height(TitleLayout.TABS.dp).padding(end = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextTabs(
            titles = listOf(
                stringResource(MR.strings.title_panel_info),
                pluralStringResource(MR.plurals.manga_num_chapters, count, count),
            ),
            selected = if (isAtChapters) 1 else 0,
            onSelect = { tab ->
                val item = if (tab == 0) TitleList.INFO else TitleList.chaptersFrom(state.rowIds(), next?.id)
                scope.launch { listState.scrollToItem(item) }
            },
            modifier = Modifier.weight(1f),
        )
        if (actions.onDownload != null) {
            Box {
                var isOpen by remember { mutableStateOf(false) }
                RoundButton(
                    icon = MaterialSymbols.Rounded.Download,
                    label = stringResource(MR.strings.manga_download),
                    onClick = { isOpen = true },
                    enabled = !state.isAnySelected,
                )
                DownloadDropdownMenu(
                    expanded = isOpen,
                    onDismissRequest = { isOpen = false },
                    onDownloadClicked = actions.onDownload,
                )
            }
        }
        RoundToggleButton(
            icon = MaterialSymbols.Rounded.FilterList,
            label = stringResource(MR.strings.action_filter),
            checked = state.filterActive,
            onCheckedChange = { actions.onSettings() },
            enabled = !state.isAnySelected,
        )
    }
}

@Composable
private fun TitleList(
    state: MangaViewModel.State.Success,
    next: Chapter?,
    nextUpdate: Instant?,
    listState: LazyListState,
    layout: TitleLayout,
    actions: TitleActions,
) {
    val isAnySelected = state.isAnySelected
    // The bar of the selection lies over the list
    val bottom = if (isAnySelected) SELECTION else 14.dp
    val density = LocalDensity.current
    LaunchedEffect(isAnySelected) {
        val first = state.selectedChapters.firstOrNull() ?: return@LaunchedEffect
        val info = listState.layoutInfo
        val row = info.visibleItemsInfo.find { it.key == "chapter-${first.id}" } ?: return@LaunchedEffect
        val hidden = row.offset + row.size - (info.viewportEndOffset - with(density) { SELECTION.roundToPx() })
        if (hidden > 0) listState.animateScrollBy(hidden.toFloat())
    }
    PullRefresh(refreshing = state.isRefreshingData, enabled = !isAnySelected, onRefresh = actions.onRefresh) {
        VerticalFastScroller(listState, bottomContentPadding = bottom) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(bottom = bottom),
            ) {
                item(key = "info", contentType = "info") {
                    TitleInfo(state, nextUpdate, layout, actions, Modifier.padding(end = layout.edge.dp))
                }
                if (state.chapterListItems.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = stringResource(MR.strings.no_chapters_error),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(
                    items = state.chapterListItems,
                    key = {
                        when (it) {
                            is ChapterList.MissingCount -> "missing-count-${it.id}"
                            is ChapterList.Item -> "chapter-${it.id}"
                        }
                    },
                    contentType = { it::class },
                ) { row ->
                    when (row) {
                        is ChapterList.MissingCount -> MissingChapters(row.count)
                        is ChapterList.Item -> ChapterRow(
                            manga = state.manga,
                            item = row,
                            isNext = row.id == next?.id,
                            isAnySelected = isAnySelected,
                            actions = actions,
                        )
                    }
                }
            }
        }
    }
}
