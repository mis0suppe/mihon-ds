package mihon.dualscreen.companion

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.more.stats.StatsScreenState
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.ui.stats.StatsViewModel
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Folder
import mihon.icons.materialsymbols.rounded.QueryStats
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.rounded.Sync
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.model.ReadingTime
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Every number of Mihon's statistics, with the titles read longest and the days of the week.
 *
 * @param onTitle Shows the days of a title.
 * @param onBack Null where the statistics are the panel itself.
 * @param scrollState Of everything above the [downloads].
 * @param downloads Stay in sight below the numbers, null while nothing is in the queue.
 * @param downloadsFloat Whether they are small enough to lie over the numbers in a corner.
 * @param queued How many downloads are left. The number of downloaded chapters changes with it.
 */
@Composable
internal fun HistoryStatistics(
    viewModel: HistoryPanelViewModel,
    onTitle: (Long) -> Unit,
    onBack: (() -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    queued: Int = 0,
    downloadsFloat: Boolean = false,
    downloads: (@Composable (Modifier) -> Unit)? = null,
) {
    val stats = metroViewModel<StatsViewModel>()
    val state by stats.state.collectAsStateWithLifecycle()
    val times by viewModel.times.collectAsStateWithLifecycle()
    val titles by viewModel.titles.collectAsStateWithLifecycle()
    val duration by viewModel.totalDuration.collectAsStateWithLifecycle()
    val podium = rememberPodium(times, titles)
    LaunchedEffect(times, queued) {
        // Not for every chapter of a fast source
        if (stats.state.value is StatsScreenState.Success) delay(REFRESH_DELAY)
        stats.refresh()
    }

    Box(Modifier.fillMaxSize()) {
        StatisticsBackdrop(viewModel)
        val aboveBottom = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(aboveBottom)) {
            val layout =
                HistoryLayout.of(maxWidth.value.toInt(), maxHeight.value.toInt(), LocalDensity.current.fontScale)
            val podiumHeight = maxHeight * 0.4f
            val hasStrip = downloads != null && !downloadsFloat
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (hasStrip) layout.downloadStrip.dp else 0.dp)
                    .navigationBarsPadding()
                    .verticalScroll(scrollState)
                    .padding(horizontal = layout.edge.dp, vertical = layout.top.dp)
                    // The last numbers can be scrolled out from under them
                    .padding(bottom = if (downloads != null && downloadsFloat) layout.downloadStrip.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.heightIn(min = 44.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) {
                        RoundButton(
                            icon = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                            label = stringResource(MR.strings.action_bar_up_description),
                            onClick = onBack,
                        )
                    }
                    Text(stringResource(MR.strings.label_stats), style = MaterialTheme.typography.titleMedium)
                }
                val time = @Composable { modifier: Modifier ->
                    ReadingTimeText(duration, times?.size ?: 0, titles.size, centered = !layout.podiumBeside, modifier)
                }
                val covers = @Composable { Podium(podium, podiumHeight.value.coerceIn(96f, 164f), onTitle) }
                if (layout.podiumBeside) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        time(Modifier.weight(1f))
                        covers()
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        time(Modifier.fillMaxWidth())
                        covers()
                    }
                }
                (state as? StatsScreenState.Success)?.let { Rings(it) }
                if (!times.isNullOrEmpty()) Weekdays(times.orEmpty())
                (state as? StatsScreenState.Success)?.let { Numbers(it) }
            }
            if (downloads != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .then(
                            if (downloadsFloat) {
                                Modifier
                            } else {
                                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                            },
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = layout.edge.dp, vertical = layout.downloadBarGap.dp),
                ) {
                    downloads(Modifier.fillMaxWidth().height(layout.downloadBar.dp))
                }
            }
        }
    }
}

private val REFRESH_DELAY = 1.seconds

@Composable
private fun rememberPodium(times: List<ReadingTime>?, titles: Map<Long, HistoryWithRelations>) =
    remember(times, titles) {
        HistoryNumbers.podium(times.orEmpty()).mapNotNull { (id, time) -> titles[id]?.let { it to time } }
    }

/** The title read longest, or else the one read last. */
@Composable
internal fun StatisticsBackdrop(viewModel: HistoryPanelViewModel) {
    val times by viewModel.times.collectAsStateWithLifecycle()
    val titles by viewModel.titles.collectAsStateWithLifecycle()
    val longest = rememberPodium(times, titles).firstOrNull()?.first
    PanelBackdrop(longest?.coverData ?: titles.values.lastOrNull()?.coverData)
}

@Composable
private fun ReadingTimeText(duration: Long, chapters: Int, titles: Int, centered: Boolean, modifier: Modifier) {
    val align = if (centered) TextAlign.Center else TextAlign.Start
    val none = stringResource(MR.strings.not_applicable)
    Column(modifier) {
        Text(
            text = stringResource(MR.strings.label_read_duration),
            modifier = Modifier.fillMaxWidth(),
            textAlign = align,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = duration.milliseconds.toDurationString(LocalContext.current, fallback = none),
            modifier = Modifier.fillMaxWidth(),
            textAlign = align,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.headlineLarge,
        )
        Text(
            text = if (chapters == 0) {
                stringResource(MR.strings.information_no_recent_manga)
            } else {
                pluralStringResource(MR.plurals.manga_num_chapters, chapters, chapters) + ", " +
                    pluralStringResource(MR.plurals.history_panel_titles, titles, titles)
            },
            modifier = Modifier.fillMaxWidth(),
            textAlign = align,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** The title read longest in the middle, a tap shows its days. */
@Composable
private fun Podium(podium: List<Pair<HistoryWithRelations, Long>>, height: Float, onTitle: (Long) -> Unit) {
    val none = stringResource(MR.strings.not_applicable)
    Row(horizontalArrangement = Arrangement.spacedBy((-10).dp), verticalAlignment = Alignment.Bottom) {
        listOf(1, 0, 2).filter { it < podium.size }.forEach { place ->
            val (title, duration) = podium[place]
            val coverHeight = if (place == 0) height else height * 0.72f
            Column(
                modifier = Modifier
                    .zIndex(if (place == 0) 1f else 0f)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button) { onTitle(title.mangaId) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MangaCover.Book(
                    data = title.coverData,
                    modifier = Modifier.height(coverHeight.dp),
                    contentDescription = title.title,
                    shape = MaterialTheme.shapes.small,
                )
                FittingText(
                    text = duration.milliseconds.toDurationString(LocalContext.current, fallback = none),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.width((coverHeight * 2 / 3 - 12).dp).padding(top = 6.dp),
                    color = MaterialTheme.colorScheme.run { if (place == 0) onSurface else onSurfaceVariant },
                )
            }
        }
    }
}

@Composable
private fun Rings(stats: StatsScreenState.Success) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Ring(
            label = stringResource(MR.strings.label_read_chapters),
            part = stats.chapters.readChapterCount,
            whole = stats.chapters.totalChapterCount,
            modifier = Modifier.weight(1f),
        )
        Ring(
            label = stringResource(MR.strings.completed),
            part = stats.overview.completedMangaCount,
            whole = stats.overview.libraryMangaCount,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun Ring(label: String, part: Int, whole: Int, modifier: Modifier) {
    val share = if (whole > 0) part.toFloat() / whole else 0f
    BoxWithConstraints(modifier.panelCard(RoundedCornerShape(22.dp)).padding(12.dp)) {
        val size = if (maxWidth < 190.dp) 54.dp else 70.dp
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (maxWidth < 190.dp) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { share },
                    modifier = Modifier.size(size),
                    strokeWidth = 7.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                FittingText(
                    text = "${(share * 100).roundToInt()} %",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.width(size - 18.dp),
                )
            }
            Column {
                FittingText(label, MaterialTheme.typography.titleSmall)
                FittingText(
                    text = stringResource(MR.strings.history_panel_part, part, whole),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val HIGHEST_BAR = 66.dp

/** A tap on a day shows its number. */
@Composable
private fun Weekdays(times: List<ReadingTime>) {
    val firstDayOfWeek = rememberFirstDayOfWeek()
    val counts = remember(times, firstDayOfWeek) {
        HistoryNumbers.weekdays(times, firstDayOfWeek, TimeZone.currentSystemDefault())
    }
    val most = counts.maxOf { it.second }
    var chosen by rememberSaveable { mutableStateOf<Int?>(null) }
    val selected = chosen ?: counts.indexOfFirst { it.second == most }
    Column(Modifier.fillMaxWidth().panelCard(RoundedCornerShape(22.dp)).padding(12.dp)) {
        Text(stringResource(MR.strings.history_panel_weekdays), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            counts.forEachIndexed { index, (day, count) ->
                val isSelected = index == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .selectable(isSelected, role = Role.Button) { chosen = index }
                        .heightIn(min = 118.dp)
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (isSelected) count.toString() else "",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Box(
                        Modifier
                            .padding(top = 3.dp)
                            .size(24.dp, (HIGHEST_BAR * count / most.coerceAtLeast(1)).coerceAtLeast(2.dp))
                            .alpha(if (isSelected) 1f else 0.55f)
                            .background(
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                            ),
                    )
                    HorizontalDivider()
                    FittingText(
                        text = day.shortName(),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(top = 4.dp),
                        color = MaterialTheme.colorScheme.run { if (isSelected) onSurface else onSurfaceVariant },
                    )
                }
            }
        }
    }
}

private data class Number(val icon: ImageVector, val value: String, val label: String)

/** The small numbers, those of the trackers only when one is connected. */
@Composable
private fun Numbers(stats: StatsScreenState.Success) {
    val started = stringResource(
        MR.strings.history_panel_part,
        stats.titles.startedMangaCount,
        stats.overview.libraryMangaCount,
    )
    val numbers = buildList {
        add(Number(MaterialSymbols.Rounded.CollectionsBookmark, started, stringResource(MR.strings.label_started)))
        add(
            Number(
                MaterialSymbols.Rounded.Download,
                stats.chapters.downloadCount.toString(),
                stringResource(MR.strings.label_downloaded),
            ),
        )
        add(
            Number(
                MaterialSymbols.Rounded.Refresh,
                stats.titles.globalUpdateItemCount.toString(),
                stringResource(MR.strings.label_titles_in_global_update),
            ),
        )
        add(
            Number(
                MaterialSymbols.Rounded.Folder,
                stats.titles.localMangaCount.toString(),
                stringResource(MR.strings.label_local),
            ),
        )
        if (stats.trackers.trackerCount > 0) {
            val score = stats.trackers.meanScore.takeIf { stats.trackers.trackedTitleCount > 0 && !it.isNaN() }
            add(
                Number(
                    MaterialSymbols.Rounded.QueryStats,
                    score?.let { "%.2f ★".format(LocalLocale.current.platformLocale, it) }
                        ?: stringResource(MR.strings.not_applicable),
                    stringResource(MR.strings.label_mean_score),
                ),
            )
            add(
                Number(
                    MaterialSymbols.Rounded.Sync,
                    stats.trackers.trackedTitleCount.toString(),
                    stringResource(MR.strings.label_tracked_titles),
                ),
            )
        }
    }
    BoxWithConstraints {
        val columns = if (maxWidth / LocalDensity.current.fontScale < 330.dp || numbers.size == 4) 2 else 3
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            numbers.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { NumberTile(it, Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun NumberTile(number: Number, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.panelCard(RoundedCornerShape(18.dp)).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(colors.secondaryContainer, CircleShape), Alignment.Center) {
            Icon(number.icon, contentDescription = null, Modifier.size(20.dp), tint = colors.onSecondaryContainer)
        }
        Column {
            Text(number.value, maxLines = 1, style = MaterialTheme.typography.titleMedium)
            Text(
                text = number.label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(hyphens = Hyphens.Auto),
                color = colors.onSurfaceVariant,
            )
        }
    }
}
