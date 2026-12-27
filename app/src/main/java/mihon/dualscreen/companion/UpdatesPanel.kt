package mihon.dualscreen.companion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.updates.FilterSheet
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.updates.UpdatesSettingsViewModel
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaDayOfWeek
import mihon.feature.upcoming.UpcomingScreen
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.CalendarMonth
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Error
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.Info
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.source.local.isLocal
import java.time.format.TextStyle as DateTextStyle

private enum class UpdatesView { WEEK, QUEUE, SETTINGS }

/** What came out in the last days, what comes next, and the downloads. */
@Composable
internal fun UpdatesPanel() {
    val viewModel = metroViewModel<UpdatesPanelViewModel>()
    val downloads = metroViewModel<DownloadsViewModel>()
    val week by viewModel.week.collectAsStateWithLifecycle()
    val day by viewModel.cards.collectAsStateWithLifecycle()
    val main = CompanionBridge.updates
    var view by rememberSaveable { mutableStateOf(UpdatesView.WEEK) }
    var chosen by rememberSaveable { mutableStateOf<Int?>(null) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(main?.chapters) { main?.let { viewModel.show(it.chapters) } }
    LaunchedEffect(chosen) { viewModel.choose(chosen?.let(LocalDate::fromEpochDays)) }
    BackHandler(enabled = view == UpdatesView.SETTINGS) { view = UpdatesView.WEEK }
    val queue by downloads.queue.collectAsStateWithLifecycle()
    // Does not depend on what the panel shows. Otherwise the list above would move with every page
    val collapsed by downloads.collapsed.collectAsState()
    val showsLastUpdate = queue.isEmpty() || collapsed
    DisposableEffect(showsLastUpdate) {
        CompanionBridge.showsLastUpdate = showsLastUpdate
        onDispose { CompanionBridge.showsLastUpdate = false }
    }

    Box(Modifier.fillMaxSize()) {
        PanelBackdrop(day?.cards?.firstOrNull()?.manga ?: main?.chapters?.firstOrNull()?.coverData)
        Box(Modifier.systemBarsPadding()) {
            when (view) {
                UpdatesView.WEEK -> UpdatesWeekPage(
                    week = week,
                    day = day,
                    main = main,
                    viewModel = viewModel,
                    downloads = downloads,
                    onDay = {
                        chosen = it.toEpochDays().toInt()
                        CompanionBridge.showDay(it)
                    },
                    onView = { view = it },
                )
                UpdatesView.QUEUE -> DownloadsPanel(downloads, snackbar, onBack = { view = UpdatesView.WEEK })
                UpdatesView.SETTINGS -> {
                    var tab by rememberSaveable { mutableIntStateOf(0) }
                    PanelSettings(
                        title = stringResource(MR.strings.label_recent_updates),
                        tabs = updatesSettingsTabs(),
                        selected = tab,
                        onSelect = { tab = it },
                        onBack = { view = UpdatesView.WEEK },
                    ) {
                        UpdatesSettingsPage(tab)
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun UpdatesWeekPage(
    week: UpdatesPanelViewModel.Week?,
    day: UpdatesPanelViewModel.DayCards?,
    main: UpdatesOnMain?,
    viewModel: UpdatesPanelViewModel,
    downloads: DownloadsViewModel,
    onDay: (LocalDate) -> Unit,
    onView: (UpdatesView) -> Unit,
) {
    val inPane = LocalWindowHalf.current != null
    val queue by downloads.queue.collectAsStateWithLifecycle()
    val collapsed by downloads.collapsed.collectAsState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxWidth
        val layout =
            UpdatesLayout.of(width.value.toInt(), maxHeight.value.toInt(), inPane, LocalDensity.current.fontScale)
        val edge = Modifier.padding(horizontal = layout.edge.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(layout.top.dp))
            WeekRow(week, layout, onDay, edge.height(layout.week.dp))
            Spacer(Modifier.height(layout.gap.dp))
            Box(Modifier.fillMaxWidth().height(layout.cards.dp)) {
                when {
                    week == null -> Unit
                    week.titles.isEmpty() -> NothingThatDay(expected = week.shown > week.today)
                    day != null -> key(day.date) {
                        DayCards(day.cards, layout, width, viewModel, downloads) { onView(UpdatesView.QUEUE) }
                    }
                }
            }
            Spacer(Modifier.height(layout.gap.dp))
            // Side by side the main display has the rest of it
            if (!inPane || queue.isNotEmpty()) {
                Row(
                    modifier = edge.height(layout.footer.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (queue.isNotEmpty()) {
                        Downloads(downloads, { onView(UpdatesView.QUEUE) }, Modifier.weight(1f).fillMaxHeight())
                    }
                    if (queue.isEmpty() || collapsed) {
                        LastUpdate(main?.lastUpdated.takeUnless { inPane }, Modifier.weight(1f))
                    }
                    if (!inPane) {
                        val scope = rememberCoroutineScope()
                        RoundButton(
                            icon = MaterialSymbols.Rounded.Refresh,
                            label = stringResource(MR.strings.action_update_library),
                            onClick = { scope.launch { CompanionBridge.updateLibrary?.invoke() } },
                        )
                    }
                    if (!layout.showsSettings) {
                        RoundToggleButton(
                            icon = MaterialSymbols.Rounded.FilterList,
                            label = stringResource(MR.strings.action_filter),
                            checked = main?.isFiltered == true,
                            onCheckedChange = { onView(UpdatesView.SETTINGS) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(UpdatesLayout.BOTTOM.dp))
            if (layout.showsSettings) {
                Column(edge.padding(bottom = 14.dp).panelCard(RoundedCornerShape(20.dp))) {
                    var tab by rememberSaveable { mutableIntStateOf(0) }
                    TextTabs(updatesSettingsTabs(), tab, { tab = it }, Modifier.padding(horizontal = 16.dp))
                    UpdatesSettingsPage(tab)
                }
            }
        }
    }
}

@Composable
private fun LastUpdate(at: Long?, modifier: Modifier = Modifier) {
    Text(
        text = at?.let { stringResource(MR.strings.updates_last_update_info, relativeTimeSpanString(it)) }.orEmpty(),
        modifier = modifier,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Seven days and the way to the whole month. */
@Composable
private fun WeekRow(
    week: UpdatesPanelViewModel.Week?,
    layout: UpdatesLayout,
    onDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navigator = LocalNavigator.currentOrThrow
    val shape = RoundedCornerShape(if (layout.dayGap < 6) 13.dp else 18.dp)
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(layout.dayGap.dp),
    ) {
        if (week == null) return@Row
        val tile = Modifier.weight(1f).fillMaxHeight()
        week.days.forEach { DayTile(it, week.today, it.date == week.shown, tile.clip(shape)) { onDay(it.date) } }
        Column(
            modifier = tile
                .clip(shape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .clickable(role = Role.Button) { navigator.push(UpcomingScreen()) }
                .padding(horizontal = 2.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val color = MaterialTheme.colorScheme.onSecondaryContainer
            TileText(stringResource(MR.strings.updates_panel_month), MaterialTheme.typography.labelMedium, color)
            Icon(MaterialSymbols.Rounded.CalendarMonth, contentDescription = null, tint = color)
        }
    }
}

/** Every dot is a title, a hollow one is only expected. */
@Composable
private fun DayTile(day: WeekDay, today: LocalDate, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val isToday = day.date == today
    val color = when {
        selected -> colors.onPrimaryContainer
        isToday -> colors.primary
        else -> colors.onSurface
    }
    Column(
        modifier = modifier
            .background(if (selected) colors.primaryContainer else colors.surfaceContainer.copy(alpha = 0.8f))
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 4.dp)
            .alpha(if (day.titles.isEmpty() && !selected) 0.5f else 1f),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val name = day.date.dayOfWeek.toJavaDayOfWeek()
            .getDisplayName(DateTextStyle.SHORT_STANDALONE, LocalLocale.current.platformLocale)
        TileText(
            text = if (isToday) stringResource(MR.strings.relative_time_today) else name,
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
        TileText(day.date.day.toString(), MaterialTheme.typography.titleMedium, color, Modifier.weight(1f, false))
        Box(Modifier.height(12.dp), contentAlignment = Alignment.Center) {
            if (day.titles.size > MOST_DOTS) {
                TileText(day.titles.size.toString(), MaterialTheme.typography.labelSmall, colors.primary)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    day.titles.forEach { Dot(filled = !it.isExpected) }
                }
            }
        }
    }
}

private const val MOST_DOTS = 4

@Composable
private fun Dot(filled: Boolean) {
    val color = MaterialTheme.colorScheme.primary
    if (filled) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
    } else {
        CircularProgressIndicator({ 1f }, Modifier.size(6.dp), color = color, strokeWidth = 1.dp)
    }
}

/** Shrinks instead of being cut, as the tiles are narrow and the font can be large. */
@Composable
private fun TileText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
        textAlign = TextAlign.Center,
        maxLines = 1,
        // The usual one would take the room from the font on a low display
        style = style.copy(lineHeight = 1.15.em),
    )
}

@Composable
private fun NothingThatDay(expected: Boolean) {
    Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(
                if (expected) MR.strings.updates_panel_nothing_expected else MR.strings.updates_panel_nothing_new,
            ),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DayCards(
    cards: List<WeekCard>,
    layout: UpdatesLayout,
    width: Dp,
    viewModel: UpdatesPanelViewModel,
    downloads: DownloadsViewModel,
    onQueue: () -> Unit,
) {
    val state = rememberLazyListState()
    val tall = layout.tallCards && cards.size > 1
    val cardWidth = UpdatesLayout.cardWidth(width.value - 2 * layout.edge, cards.size.coerceAtLeast(1), tall).dp
    val downloaded by viewModel.downloaded.collectAsStateWithLifecycle()
    LazyRow(
        modifier = Modifier.fillMaxSize().fadingEnd { state.canScrollForward },
        state = state,
        contentPadding = PaddingValues(horizontal = layout.edge.dp),
        horizontalArrangement = Arrangement.spacedBy(UpdatesLayout.CARD_GAP.dp),
    ) {
        items(cards, key = { it.manga.id }) { card ->
            TitleCard(card, tall, Modifier.width(cardWidth).fillMaxHeight()) {
                DownloadButton(card, card.next?.id in downloaded, downloads, onQueue)
            }
        }
    }
}

/** Fades out the last card while there are more behind it. */
private fun Modifier.fadingEnd(fades: () -> Boolean): Modifier = this
    .graphicsLayer { compositingStrategy = if (fades()) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
    .drawWithContent {
        drawContent()
        if (fades()) {
            drawRect(
                Brush.horizontalGradient(0.86f to Color.Black, 1f to Color.Transparent),
                blendMode = BlendMode.DstIn,
            )
        }
    }

/** @param tall Whether the buttons are below the cover, over the whole width, and not next to it. */
@Composable
private fun TitleCard(
    card: WeekCard,
    tall: Boolean,
    modifier: Modifier = Modifier,
    downloadButton: @Composable () -> Unit,
) {
    val navigator = LocalNavigator.currentOrThrow
    val onDetails = { navigator.push(MangaScreen(card.manga.id)) }
    val buttons = @Composable {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OpenButton(card, onDetails, Modifier.weight(1f, fill = tall))
            downloadButton()
        }
    }
    val cover = @Composable { modifier: Modifier ->
        MangaCover.Book(
            data = card.manga,
            modifier = modifier,
            contentDescription = card.manga.title,
            shape = MaterialTheme.shapes.small,
            onClick = onDetails,
        )
    }
    BoxWithConstraints(modifier.panelCard(RoundedCornerShape(22.dp))) {
        val padding = if (maxHeight < 150.dp) 8.dp else 12.dp
        // In a narrow card the cover leaves room for the number of the chapter
        val widest = maxWidth * 0.42f
        if (tall) {
            Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    cover(Modifier.heightIn(max = widest * 1.5f).fillMaxHeight())
                    CardText(card, showsProgress = false, Modifier.weight(1f).fillMaxHeight())
                }
                buttons()
            }
        } else {
            Row(Modifier.padding(padding), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                cover(Modifier.heightIn(max = widest * 1.5f).fillMaxHeight())
                Column(Modifier.weight(1f)) {
                    CardText(card, showsProgress = true, Modifier.weight(1f).fillMaxWidth())
                    buttons()
                }
            }
        }
    }
}

@Composable
private fun CardText(card: WeekCard, showsProgress: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    BoxWithConstraints(modifier) {
        // As much as a font of any size leaves room for
        val room = maxHeight / LocalDensity.current.fontScale
        val tight = room < 50.dp
        val large = showsProgress && room >= 140.dp && maxWidth >= 220.dp
        // The usual height of a line would push the label against the buttons
        val fitted = { style: TextStyle -> if (tight) style.copy(lineHeight = 1.15.em) else style }
        Column {
            Text(
                text = card.manga.title,
                maxLines = when {
                    room >= 110.dp && !large -> 3
                    room >= 90.dp -> 2
                    else -> 1
                },
                overflow = TextOverflow.Ellipsis,
                style = when {
                    large -> typography.headlineSmall
                    tight -> fitted(typography.titleSmall)
                    else -> typography.titleMedium
                },
            )
            Text(
                text = card.label(),
                modifier = Modifier
                    .padding(top = if (room >= 90.dp) 6.dp else 2.dp)
                    .background(colors.primaryContainer, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = if (tight) 0.dp else 2.dp),
                color = colors.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = fitted(typography.labelMedium),
            )
            if (room >= 66.dp) {
                Text(
                    text = card.status(),
                    modifier = Modifier.padding(top = if (room >= 90.dp) 6.dp else 2.dp),
                    maxLines = if (room >= 90.dp) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    style = typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            if (showsProgress && card.total > 0 && room >= 110.dp) {
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LinearProgressIndicator(
                        progress = { card.read.toFloat() / card.total },
                        modifier = Modifier.weight(1f),
                        drawStopIndicator = {},
                    )
                    Text("${card.read} / ${card.total}", style = typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

/** What is new. */
@Composable
private fun WeekCard.label(): String {
    val count = title.released.size
    return when {
        title.isExpected -> stringResource(MR.strings.updates_panel_expected)
        count > 1 -> pluralStringResource(MR.plurals.manga_num_chapters, count, count)
        else -> released.firstOrNull()?.label() ?: title.chapterName.orEmpty()
    }
}

/** Where the user is. */
@Composable
private fun WeekCard.status(): String = when {
    next == null -> stringResource(MR.strings.updates_panel_up_to_date)
    isNext -> stringResource(MR.strings.updates_panel_next)
    title.isExpected -> pluralStringResource(MR.plurals.updates_panel_ahead, ahead, ahead)
    next.isRecognizedNumber ->
        stringResource(MR.strings.updates_panel_at, formatChapterNumber(next.chapterNumber))
    else -> next.name
}

@Composable
private fun OpenButton(card: WeekCard, onDetails: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val next = card.next
    if (next == null) {
        PrimaryButton(
            icon = MaterialSymbols.Rounded.Info,
            label = stringResource(MR.strings.library_panel_details),
            onClick = onDetails,
            modifier = modifier,
        )
    } else {
        PrimaryButton(
            icon = MaterialSymbols.RoundedFilled.PlayArrow,
            // The label of the card names the new chapter, this one opens another
            label = if (card.isNext && card.title.released.size == 1) {
                stringResource(MR.strings.updates_panel_read)
            } else {
                next.label()
            },
            onClick = { context.startActivity(ReaderActivity.newIntent(context, next.mangaId, next.id)) },
            modifier = modifier,
        )
    }
}

/** Downloads the chapter to go on with. While it is queued, it leads to the queue. */
@Composable
private fun DownloadButton(card: WeekCard, downloaded: Boolean, viewModel: DownloadsViewModel, onQueue: () -> Unit) {
    val chapter = card.next ?: return
    if (card.manga.isLocal()) return
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val download = queue.find { it.chapter.id == chapter.id }
    when {
        download != null -> QueuedButton(download, viewModel, onQueue)
        downloaded -> Box(
            modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Check,
                contentDescription = stringResource(MR.strings.label_downloaded),
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
        else -> RoundButton(
            icon = MaterialSymbols.Rounded.Download,
            label = stringResource(MR.strings.action_download),
            onClick = { viewModel.download(card.manga, chapter) },
        )
    }
}

@Composable
private fun QueuedButton(download: Download, viewModel: DownloadsViewModel, onQueue: () -> Unit) {
    val status by download.statusFlow.collectAsStateWithLifecycle()
    val progress by download.progressFlow.collectAsStateWithLifecycle(download.progress)
    if (DownloadGroups.hasFailed(status, viewModel.isPaused)) {
        RingButton(MaterialSymbols.Rounded.Error, stringResource(MR.strings.action_retry), null) {
            viewModel.retry(listOf(download))
        }
    } else {
        RingButton(
            icon = MaterialSymbols.Rounded.Download,
            label = stringResource(MR.strings.label_download_queue),
            progress = progress.takeIf { status == Download.State.DOWNLOADING } ?: 0,
            onClick = onQueue,
        )
    }
}

/**
 * @param progress Null for a failed download.
 * @param cover Fills the ring. The [icon] then only lies over it while nothing [waits].
 * @param waits Whether the ring turns until there is some progress. Standing still it would look paused.
 */
@Composable
internal fun RingButton(
    icon: ImageVector,
    label: String,
    progress: Int?,
    cover: Any? = null,
    waits: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (progress == null) colors.errorContainer else colors.secondaryContainer)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val showsCover = cover != null && progress != null
        if (showsCover) {
            MangaCover.Square(
                data = cover,
                modifier = Modifier.fillMaxSize().padding(5.dp).alpha(if (waits) 1f else 0.4f),
                contentDescription = label,
                shape = CircleShape,
            )
        }
        if (progress == 0 && waits) {
            CircularProgressIndicator(Modifier.fillMaxSize(), trackColor = colors.surfaceContainerHighest)
        } else if (progress != null) {
            CircularProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxSize(),
                trackColor = colors.surfaceContainerHighest,
            )
        }
        if (!showsCover || !waits) {
            Icon(icon, label, tint = if (progress == null) colors.onErrorContainer else colors.onSecondaryContainer)
        }
    }
}

@Composable
private fun updatesSettingsTabs() =
    listOf(stringResource(MR.strings.action_filter), stringResource(MR.strings.categories))

@Composable
private fun UpdatesSettingsPage(tab: Int) {
    val viewModel = metroViewModel<UpdatesSettingsViewModel>()
    Column(Modifier.padding(vertical = 8.dp)) {
        if (tab == 0) FilterSheet(viewModel) else CategoryFilter(viewModel)
    }
}

/** Unlike the one in the dialog, it stays open while categories and filters change elsewhere. */
@Composable
private fun CategoryFilter(viewModel: UpdatesSettingsViewModel) {
    val categories by remember(viewModel) { viewModel.getCategories.subscribe() }
        .collectAsStateWithLifecycle(emptyList())
    val included by viewModel.includedCategories.collectAsState()
    val excluded by viewModel.excludedCategories.collectAsState()

    categories.forEach { category ->
        TriStateItem(
            label = category.visualName,
            state = when (category.id) {
                in included -> TriState.ENABLED_IS
                in excluded -> TriState.ENABLED_NOT
                else -> TriState.DISABLED
            },
            onClick = { viewModel.cycleCategory(category) },
        )
    }
}
