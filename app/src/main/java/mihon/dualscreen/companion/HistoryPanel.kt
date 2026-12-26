package mihon.dualscreen.companion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.history.components.HistoryDeleteDialog
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minusMonth
import kotlinx.datetime.plusMonth
import kotlinx.datetime.toJavaDayOfWeek
import kotlinx.datetime.toJavaYearMonth
import kotlinx.datetime.toKotlinDayOfWeek
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Favorite
import mihon.icons.materialsymbols.rounded.Info
import mihon.icons.materialsymbols.rounded.KeyboardArrowLeft
import mihon.icons.materialsymbols.rounded.KeyboardArrowRight
import mihon.icons.materialsymbols.rounded.QueryStats
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import kotlin.time.Duration.Companion.milliseconds
import java.time.format.TextStyle as DateTextStyle

/** What was read when: a month of covers, a day or the trail of a title next to it, and the statistics. */
@Composable
internal fun HistoryPanel() {
    val viewModel = metroViewModel<HistoryPanelViewModel>()
    val month by viewModel.month.collectAsStateWithLifecycle()
    val titles by viewModel.titles.collectAsStateWithLifecycle()
    var chosenMonth by rememberSaveable { mutableStateOf<String?>(null) }
    var chosenDay by rememberSaveable { mutableStateOf<Int?>(null) }
    var trailOf by rememberSaveable { mutableStateOf<Long?>(null) }
    var showsStatistics by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(chosenMonth) { viewModel.showMonth(chosenMonth?.let(YearMonth::parse)) }
    BackHandler(enabled = trailOf != null) { trailOf = null }

    val shown = month
    val day = shown?.let {
        HistoryCalendar.shownDay(it.shown.month, it.days.keys, chosenDay?.let(LocalDate::fromEpochDays))
    }
    val read = shown?.days?.get(day).orEmpty()
    val trailTitle = trailOf?.let(titles::get)
    val nextOf = trailTitle?.mangaId ?: read.firstOrNull()?.mangaId
    LaunchedEffect(nextOf) { viewModel.prepareNext(nextOf) }

    fun showTrail(mangaId: Long) {
        trailOf = mangaId
        CompanionBridge.showInHistory(viewModel.lastDayOf(mangaId) ?: return)
    }

    val fromStatistics = CompanionBridge.titleInHistory
    LaunchedEffect(fromStatistics) {
        if (fromStatistics == null) return@LaunchedEffect
        // Without them the last day of the title is not known
        viewModel.times.filterNotNull().first()
        showsStatistics = false
        chosenDay = null
        chosenMonth = viewModel.lastDayOf(fromStatistics)?.let { YearMonth(it.year, it.month).toString() }
        showTrail(fromStatistics)
        CompanionBridge.titleInHistory = null
    }

    if (showsStatistics) {
        BackHandler { showsStatistics = false }
        HistoryStatistics(
            viewModel = viewModel,
            onBack = { showsStatistics = false },
            onTitle = { CompanionBridge.titleInHistory = it },
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        PanelBackdrop(trailTitle?.coverData ?: read.firstOrNull()?.cover ?: titles.values.lastOrNull()?.coverData)
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
            val layout =
                HistoryLayout.of(maxWidth.value.toInt(), maxHeight.value.toInt(), LocalDensity.current.fontScale)
            if (shown == null) return@BoxWithConstraints
            val calendar = @Composable {
                MonthCalendar(
                    month = shown,
                    day = day.takeIf { trailTitle == null },
                    trailOf = trailTitle?.mangaId,
                    layout = layout,
                    onMonth = {
                        chosenMonth = it.toString()
                        chosenDay = null
                    },
                    onDay = {
                        trailOf = null
                        chosenDay = it.toEpochDays().toInt()
                        CompanionBridge.showInHistory(it)
                    },
                    onStatistics = { showsStatistics = true },
                )
            }
            val details = @Composable {
                Box(Modifier.width(layout.detailsWidth.dp).height(layout.details.dp)) {
                    when {
                        trailTitle != null -> TitleTrail(trailTitle, viewModel, layout, onBack = { trailOf = null })
                        titles.isEmpty() && read.isEmpty() ->
                            Nothing(stringResource(MR.strings.information_no_recent_manga))
                        day == null -> Nothing(stringResource(MR.strings.history_panel_nothing_month))
                        else -> key(day) { Day(day, read, viewModel, layout, onTitle = ::showTrail) }
                    }
                }
            }
            val page = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = layout.edge.dp, top = layout.top.dp, end = layout.edge.dp)
            if (layout.sideBySide) {
                Row(page, horizontalArrangement = Arrangement.spacedBy(layout.gap.dp)) {
                    calendar()
                    details()
                }
            } else {
                Column(page) {
                    calendar()
                    Spacer(Modifier.height(HistoryLayout.BOTTOM.dp))
                    details()
                }
            }
        }
    }
}

@Composable
private fun Nothing(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun rememberFirstDayOfWeek(): DayOfWeek =
    WeekFields.of(LocalLocale.current.platformLocale).firstDayOfWeek.toKotlinDayOfWeek()

@Composable
internal fun DayOfWeek.shortName(): String =
    toJavaDayOfWeek().getDisplayName(DateTextStyle.SHORT_STANDALONE, LocalLocale.current.platformLocale)

@Composable
private fun MonthCalendar(
    month: HistoryPanelViewModel.Month,
    day: LocalDate?,
    trailOf: Long?,
    layout: HistoryLayout,
    onMonth: (YearMonth) -> Unit,
    onDay: (LocalDate) -> Unit,
    onStatistics: () -> Unit,
) {
    val shown = month.shown.month
    val firstDayOfWeek = rememberFirstDayOfWeek()
    val before = HistoryCalendar.daysBefore(shown, firstDayOfWeek)
    val gap = Arrangement.spacedBy(HistoryLayout.CELL_GAP.dp)
    Column(Modifier.width(layout.calendarWidth.dp)) {
        Row(
            modifier = Modifier.height(layout.header.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val small = Modifier.size(layout.header.dp)
            RoundButton(
                icon = MaterialSymbols.Rounded.KeyboardArrowLeft,
                label = stringResource(MR.strings.history_panel_previous_month),
                onClick = { onMonth(shown.minusMonth()) },
                modifier = small,
                enabled = month.shown.hasEarlier,
            )
            val format = DateTimeFormatter.ofPattern("LLLL yyyy", LocalLocale.current.platformLocale)
            FittingText(
                text = shown.toJavaYearMonth().format(format),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            RoundButton(
                icon = MaterialSymbols.Rounded.KeyboardArrowRight,
                label = stringResource(MR.strings.history_panel_next_month),
                onClick = { onMonth(shown.plusMonth()) },
                modifier = small,
                enabled = month.shown.hasLater,
            )
            if (!layout.showsBar) {
                RoundButton(
                    icon = MaterialSymbols.Rounded.QueryStats,
                    label = stringResource(MR.strings.label_stats),
                    onClick = onStatistics,
                    modifier = small,
                )
            }
        }
        Row(Modifier.height(layout.weekdays.dp), gap, Alignment.CenterVertically) {
            repeat(7) {
                FittingText(
                    text = DayOfWeek.entries[(firstDayOfWeek.ordinal + it) % 7].shortName(),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val weeks = HistoryCalendar.weeks(shown, firstDayOfWeek)
        // On low days the number and the label would cover each other with a large font
        val density = LocalDensity.current
        val fontScale = minOf(density.fontScale, (layout.grid / weeks / 38f).coerceAtLeast(1f))
        val cells = @Composable { week: Int ->
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                Row(horizontalArrangement = gap) {
                    repeat(7) { column ->
                        val number = week * 7 + column - before + 1
                        val cell = Modifier.weight(1f).fillMaxHeight()
                        if (number in 1..shown.numberOfDays) {
                            val date = LocalDate(shown.year, shown.month, number)
                            DayCell(date, month, date == day, trailOf, cell) { onDay(date) }
                        } else {
                            Spacer(cell)
                        }
                    }
                }
            }
        }
        Column(Modifier.height(layout.grid.dp), gap) {
            repeat(weeks) { week -> Box(Modifier.weight(1f)) { cells(week) } }
        }
        if (layout.showsBar) {
            Spacer(Modifier.height(HistoryLayout.BAR_GAP.dp))
            MonthBar(month, trailOf, onStatistics)
        }
    }
}

/** The number of the month, and the way to the statistics. */
@Composable
private fun MonthBar(month: HistoryPanelViewModel.Month, trailOf: Long?, onClick: () -> Unit) {
    val read = month.days.values.flatten().filter { trailOf == null || it.mangaId == trailOf }
    val chapters = read.sumOf { it.numbers.size }
    val titles = read.distinctBy { it.mangaId }.size
    val chaptersText = pluralStringResource(MR.plurals.manga_num_chapters, chapters, chapters)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(HistoryLayout.BAR.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = when {
                trailOf != null -> chaptersText
                chapters == 0 -> stringResource(MR.strings.label_stats)
                else -> "$chaptersText, ${pluralStringResource(MR.plurals.history_panel_titles, titles, titles)}"
            },
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
        Icon(
            imageVector = MaterialSymbols.Rounded.QueryStats,
            contentDescription = stringResource(MR.strings.label_stats),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val MOST_DOTS = 4

/** The cover of what was read last that day, with a dot for every title when there are more. */
@Composable
private fun DayCell(
    date: LocalDate,
    month: HistoryPanelViewModel.Month,
    isSelected: Boolean,
    trailOf: Long?,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(9.dp)
    val all = month.days[date].orEmpty()
    val title = if (trailOf == null) all.firstOrNull() else all.find { it.mangaId == trailOf }
    val isToday = date == month.today
    val isFuture = date > month.today && all.isEmpty()
    val chapters = all.sumOf { it.numbers.size }
    val description = "${relativeDateText(date)}, " +
        pluralStringResource(MR.plurals.manga_num_chapters, chapters, chapters)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (isFuture) Color.Transparent else colors.outline.copy(alpha = 0.14f))
            .clickable(enabled = !isFuture, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                selected = isSelected
            }
            .alpha(if (isFuture) 0.45f else 1f),
    ) {
        if (title == null) {
            FittingText(
                text = date.day.toString(),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.Center),
                color = if (isToday) colors.primary else colors.onSurfaceVariant,
            )
        } else {
            AsyncImage(
                model = title.cover,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(0f, -0.5f),
            )
            Text(
                text = date.day.toString(),
                modifier = Modifier
                    .background(
                        if (isToday) colors.primary else colors.background,
                        RoundedCornerShape(bottomEnd = 7.dp),
                    )
                    .padding(horizontal = 5.dp),
                color = if (isToday) colors.onPrimary else colors.onBackground,
                style = MaterialTheme.typography.labelSmall,
            )
            if (trailOf != null) {
                FittingText(
                    text = title.chapters.short(),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(3.dp)
                        .fillMaxWidth()
                        .background(colors.primary, RoundedCornerShape(6.dp))
                        .padding(horizontal = 2.dp),
                    color = colors.onPrimary,
                )
            } else if (all.size > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                        .padding(top = 10.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                ) {
                    repeat(all.size.coerceAtMost(MOST_DOTS)) {
                        Box(Modifier.size(5.dp).background(Color.White, CircleShape))
                    }
                }
            }
        }
        if (isSelected) Box(Modifier.fillMaxSize().border(3.dp, colors.primary, shape))
    }
}

/** Shrinks instead of being cut, as the days are narrow and the font can be large. */
@Composable
internal fun FittingText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
        textAlign = TextAlign.Center,
        maxLines = 1,
        style = style.copy(lineHeight = 1.3.em),
    )
}

/** For the little room on a day. */
private fun ReadChapters.short(): String = when (this) {
    is ReadChapters.Range ->
        if (first == last) formatChapterNumber(first) else "${formatChapterNumber(first)}-${formatChapterNumber(last)}"
    is ReadChapters.Several -> "$count×"
}

@Composable
private fun ReadChapters.label(): String = when (this) {
    is ReadChapters.Range -> if (first == last) {
        stringResource(MR.strings.display_mode_chapter, formatChapterNumber(first))
    } else {
        stringResource(MR.strings.downloads_panel_range, formatChapterNumber(first), formatChapterNumber(last))
    }
    is ReadChapters.Several -> pluralStringResource(MR.plurals.manga_num_chapters, count, count)
}

@Composable
private fun Day(
    date: LocalDate,
    read: List<ReadTitle>,
    viewModel: HistoryPanelViewModel,
    layout: HistoryLayout,
    onTitle: (Long) -> Unit,
) {
    val chapters = read.sumOf { it.numbers.size }
    Column(Modifier.fillMaxSize()) {
        Text(
            text = relativeDateText(date),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium,
        )
        if (read.isEmpty()) {
            Nothing(stringResource(MR.strings.history_panel_nothing_day))
            return@Column
        }
        Text(
            text = pluralStringResource(MR.plurals.manga_num_chapters, chapters, chapters),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        val rest = @Composable { modifier: Modifier ->
            Column(modifier, Arrangement.spacedBy(8.dp)) {
                read.drop(1).forEach { ReadRow(it) { onTitle(it.mangaId) } }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (layout.wideDetails && read.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    FirstTitle(read[0], viewModel, layout, large = false, Modifier.weight(1f)) {
                        onTitle(read[0].mangaId)
                    }
                    rest(Modifier.weight(1f))
                }
            } else {
                // Alone there is room for a large cover, if the day stands next to the month
                val large = read.size == 1 && layout.largeDayCover
                FirstTitle(read[0], viewModel, layout, large, Modifier.fillMaxWidth()) { onTitle(read[0].mangaId) }
                Spacer(Modifier.height(8.dp))
                rest(Modifier)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** The title read last that day, with its next chapter. */
@Composable
private fun FirstTitle(
    title: ReadTitle,
    viewModel: HistoryPanelViewModel,
    layout: HistoryLayout,
    large: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier.panelCard(shape).clickable(onClick = onClick).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val cover = @Composable { height: Int, modifier: Modifier ->
            MangaCover.Book(title.cover, modifier.height(height.dp), shape = MaterialTheme.shapes.small)
        }
        val text = @Composable { modifier: Modifier ->
            Column(modifier) {
                Text(
                    text = title.title,
                    maxLines = layout.dayTitleLines,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = title.chapters.label(),
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (large) {
            cover(170, Modifier.align(Alignment.CenterHorizontally))
            text(Modifier.fillMaxWidth())
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                cover(layout.dayCover, Modifier)
                text(Modifier.weight(1f))
            }
        }
        NextButton(title.mangaId, viewModel, layout, resumes = false)
    }
}

@Composable
private fun ReadRow(title: ReadTitle, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MangaCover.Book(title.cover, Modifier.height(54.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = title.chapters.label(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** @param resumes Whether the label says so, or names the chapter. */
@Composable
private fun NextButton(mangaId: Long, viewModel: HistoryPanelViewModel, layout: HistoryLayout, resumes: Boolean) {
    val next by viewModel.next.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navigator = LocalNavigator.currentOrThrow
    // The one of the title before must not be opened by mistake
    val loaded = next?.takeIf { it.mangaId == mangaId }
    val chapter = loaded?.chapter
    if (loaded != null && chapter == null) {
        PrimaryButton(
            icon = MaterialSymbols.Rounded.Info,
            label = stringResource(MR.strings.library_panel_details),
            onClick = { navigator.push(MangaScreen(mangaId)) },
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        val label = chapter?.takeUnless { resumes }?.label() ?: stringResource(MR.strings.action_resume)
        val number = chapter?.takeIf { layout.shortLabels && it.isRecognizedNumber }?.chapterNumber
        PrimaryButton(
            icon = MaterialSymbols.RoundedFilled.PlayArrow,
            label = number?.let { formatChapterNumber(it) } ?: label,
            description = label,
            onClick = { chapter?.let { context.startActivity(ReaderActivity.newIntent(context, mangaId, it.id)) } },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Everything about one title in the history, while the month shows its days. */
@Composable
private fun TitleTrail(
    title: HistoryWithRelations,
    viewModel: HistoryPanelViewModel,
    layout: HistoryLayout,
    onBack: () -> Unit,
) {
    val times by viewModel.times.collectAsStateWithLifecycle()
    val trail = viewModel.trailOf(title.mangaId, times) ?: return
    val navigator = LocalNavigator.currentOrThrow
    val onDetails = { navigator.push(MangaScreen(title.mangaId)) }
    var removes by rememberSaveable { mutableStateOf(false) }
    if (removes) {
        HistoryDeleteDialog(onDismissRequest = { removes = false }, onDelete = { viewModel.remove(title, it) })
    }

    val buttons = @Composable {
        if (title.coverData.isMangaFavorite) {
            RoundButton(MaterialSymbols.Rounded.Info, stringResource(MR.strings.library_panel_details), onDetails)
        } else {
            RoundButton(
                icon = MaterialSymbols.Rounded.Favorite,
                label = stringResource(MR.strings.add_to_library),
                onClick = { CompanionBridge.addToLibrary?.invoke(title.mangaId) },
            )
        }
        RoundButton(MaterialSymbols.Rounded.Delete, stringResource(MR.strings.action_remove), { removes = true })
    }
    val text = @Composable { modifier: Modifier ->
        Column(modifier) {
            Text(
                text = title.title,
                maxLines = if (layout.trailCover < 100) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
            )
            val duration = trail.duration.milliseconds
                .toDurationString(LocalContext.current, stringResource(MR.strings.not_applicable))
            Text(
                text = "${stringResource(MR.strings.label_read_duration)}: $duration",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!title.coverData.isMangaFavorite) {
                Text(
                    text = stringResource(MR.strings.history_panel_not_in_library),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.height(40.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(
                icon = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                label = stringResource(MR.strings.action_bar_up_description),
                onClick = onBack,
                modifier = Modifier.size(40.dp),
            )
            Text(
                text = pluralStringResource(MR.plurals.manga_num_chapters, trail.chapters, trail.chapters) + " " +
                    pluralStringResource(MR.plurals.history_panel_days, trail.days, trail.days),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 1.2.em),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MangaCover.Book(
                data = title.coverData,
                modifier = Modifier.height(layout.trailCover.dp),
                contentDescription = title.title,
                shape = MaterialTheme.shapes.small,
                onClick = onDetails,
            )
            if (!layout.sideBySide) text(Modifier.weight(1f))
            if (layout.trailCover < 100) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { buttons() }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { buttons() }
            }
        }
        if (layout.sideBySide) text(Modifier.padding(top = 8.dp))
        Spacer(Modifier.weight(1f))
        NextButton(title.mangaId, viewModel, layout, resumes = true)
    }
}
