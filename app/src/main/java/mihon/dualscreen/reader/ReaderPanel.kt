package mihon.dualscreen.reader

import android.graphics.PointF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation.NavigationRegion
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.R2LPagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import mihon.dualscreen.companion.PanelBackdrop
import mihon.dualscreen.companion.PrimaryButton
import mihon.dualscreen.companion.RoundButton
import mihon.dualscreen.companion.RoundToggleButton
import mihon.dualscreen.companion.TextTabs
import mihon.dualscreen.companion.panelCard
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.rounded.Book
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.SelectAll
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.rounded.SkipNext
import mihon.icons.materialsymbols.rounded.SkipPrevious
import mihon.icons.materialsymbols.roundedfilled.ViewModule
import mihon.icons.materialsymbols.roundedfilled.VisibilityOff
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

private const val TOUCHPAD = 0
private const val PAGES = 1

/** Controls of the reader. May live in a Presentation, so it must not open dialogs, sheets or menus. */
@Composable
internal fun ReaderPanel(
    activity: ReaderActivity,
    companion: CompanionContent?,
    isGuiding: Boolean,
    handlesBack: Boolean,
    onClose: () -> Unit,
    onNextChapter: () -> Unit,
    onPreviousChapter: () -> Unit,
    onChapter: (ReaderChapter) -> Unit,
    onCompanion: () -> Unit,
    onGuided: () -> Unit,
    onDim: () -> Unit,
    showsSettings: Boolean,
    onSettings: (Boolean) -> Unit,
) {
    val viewModel = activity.viewModel
    val state by viewModel.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(TOUCHPAD) }
    var pickingMode by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = handlesBack || showsSettings) {
        when {
            viewModel.closeDialogOnBack() -> Unit
            showsSettings -> onSettings(false)
            pickingMode -> pickingMode = false
            else -> onClose()
        }
    }

    Box(Modifier.fillMaxSize()) {
        PanelBackdrop(state.manga)
        Box(Modifier.systemBarsPadding()) {
            if (showsSettings) {
                ReaderPanelSettings(activity, onBack = { onSettings(false) })
                return@Box
            }
            val rightToLeft = state.viewer is R2LPagerViewer
            val onPage = { page: ReaderPage -> state.viewer?.moveToPage(page) ?: Unit }
            val mode = remember(state.manga) {
                ReadingMode.fromPreference(viewModel.getMangaReadingMode(resolveDefault = false))
            }
            BoxWithConstraints {
                val hasCover = ReaderPanelRules.hasCoverHeader(maxWidth.value, maxHeight.value)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (hasCover) 14.dp else 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val companionButton = @Composable { modifier: Modifier ->
                        PrimaryButton(
                            icon = when (companion) {
                                CompanionContent.MAP -> MaterialSymbols.RoundedFilled.ViewModule
                                CompanionContent.STRIP -> ReadingMode.WEBTOON.icon
                                else -> MaterialSymbols.Rounded.Book
                            },
                            label = stringResource((companion ?: CompanionContent.PAGE).label),
                            onClick = onCompanion,
                            modifier = modifier,
                            enabled = companion != null,
                        )
                    }
                    Header(
                        state = state,
                        hasCover = hasCover,
                        onClose = onClose,
                        companionButton = companionButton,
                    ) {
                        RoundToggleButton(
                            icon = mode.icon,
                            label = stringResource(MR.strings.pref_category_reading_mode),
                            checked = pickingMode,
                            onCheckedChange = { pickingMode = it },
                        )
                        RoundToggleButton(
                            icon = MaterialSymbols.Rounded.SelectAll,
                            label = stringResource(MR.strings.pref_guided_reading),
                            checked = isGuiding && state.viewer is PagerViewer,
                            onCheckedChange = { onGuided() },
                            enabled = state.viewer is PagerViewer,
                        )
                        RoundButton(
                            icon = MaterialSymbols.RoundedFilled.VisibilityOff,
                            label = stringResource(MR.strings.reader_panel_dim),
                            onClick = onDim,
                        )
                        RoundButton(
                            icon = MaterialSymbols.Rounded.Settings,
                            label = stringResource(MR.strings.action_settings),
                            onClick = { onSettings(true) },
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextTabs(
                            titles = listOf(
                                stringResource(MR.strings.reader_panel_touchpad),
                                stringResource(MR.strings.reader_panel_pages),
                                stringResource(MR.strings.chapters),
                            ),
                            selected = tab.takeUnless { pickingMode },
                            onSelect = {
                                tab = it
                                pickingMode = false
                            },
                            modifier = Modifier.weight(1f),
                        )
                        if (!hasCover) companionButton(Modifier.widthIn(max = this@BoxWithConstraints.maxWidth / 2))
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            pickingMode -> ReadingModes(
                                selected = mode,
                                onSelect = {
                                    viewModel.setMangaReadingMode(it)
                                    pickingMode = false
                                },
                            )
                            tab == TOUCHPAD -> state.viewer?.let {
                                ReaderTouchpad(it, it.tapZone(0.05f, rightToLeft), it.tapZone(0.95f, rightToLeft))
                            }
                            tab == PAGES -> Pages(state, rightToLeft, onPage)
                            else -> Chapters(viewModel, state, onChapter)
                        }
                    }
                    BottomRow(state, rightToLeft, onPage, onNextChapter, onPreviousChapter)
                }
            }
        }
    }
}

/** @param buttons The round ones, next to the title or below it. */
@Composable
private fun Header(
    state: ReaderViewModel.State,
    hasCover: Boolean,
    onClose: () -> Unit,
    companionButton: @Composable (Modifier) -> Unit,
    buttons: @Composable () -> Unit,
) {
    val title = @Composable { modifier: Modifier ->
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(
                icon = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                label = stringResource(MR.strings.action_close),
                onClick = onClose,
            )
            Column {
                Text(
                    text = state.manga?.title.orEmpty(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = state.currentChapter?.chapter?.name.orEmpty(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (hasCover) {
        Row(Modifier.height(174.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MangaCover.Book(state.manga, Modifier.fillMaxHeight(), shape = MaterialTheme.shapes.small)
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                title(Modifier)
                companionButton(Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { buttons() }
            }
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            title(Modifier.weight(1f))
            buttons()
        }
    }
}

@Composable
private fun PageSlider(currentPage: Int, totalPages: Int, rightToLeft: Boolean, onPage: (Int) -> Unit) {
    val sliderState = key(totalPages) {
        rememberSliderState(
            value = currentPage.toFloat(),
            steps = totalPages - 2,
            trackRange = 1f..totalPages.toFloat(),
        )
    }
    sliderState.value = currentPage.toFloat()
    CompositionLocalProvider(LocalLayoutDirection provides direction(rightToLeft)) {
        Slider(state = sliderState, onValueChange = { onPage(it.roundToInt()) })
    }
}

@Composable
private fun ReadingModes(selected: ReadingMode, onSelect: (ReadingMode) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(ReadingMode.entries) { mode ->
            Row(
                modifier = Modifier
                    .panelCard(RoundedCornerShape(16.dp), selected = mode == selected)
                    .selectable(selected = mode == selected, role = Role.RadioButton, onClick = { onSelect(mode) })
                    .heightIn(min = 62.dp)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (mode == selected) MaterialSymbols.Rounded.Check else mode.icon, contentDescription = null)
                Text(stringResource(mode.stringRes), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun Pages(state: ReaderViewModel.State, rightToLeft: Boolean, onPage: (ReaderPage) -> Unit) {
    val pages = state.currentChapter?.pages.orEmpty()
    val current = state.currentPage - 1
    // A new chapter starts with its own position
    val gridState = key(state.currentChapter) { rememberLazyGridState(current.coerceAtLeast(0)) }
    LaunchedEffect(gridState, current) {
        val visible = gridState.layoutInfo.visibleItemsInfo
        if (current >= 0 && visible.isNotEmpty() && visible.none { it.index == current }) {
            gridState.animateScrollToItem(current)
        }
    }
    CompositionLocalProvider(LocalLayoutDirection provides direction(rightToLeft)) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(96.dp),
            state = gridState,
        ) {
            items(pages, key = { it.index }) { page ->
                PageThumbnail(page, current = page.index == current, onClick = { onPage(page) })
            }
        }
    }
}

@Composable
private fun Chapters(viewModel: ReaderViewModel, state: ReaderViewModel.State, onChapter: (ReaderChapter) -> Unit) {
    // Loaded before the first chapter is
    val current = state.currentChapter ?: return
    val chapters = remember(state.viewerChapters, state.manga) {
        // The order of the manga screen. The reader always sorts from first to last.
        if (state.manga?.sortDescending() == true) viewModel.chapterList.asReversed() else viewModel.chapterList
    }
    val listState = rememberLazyListState((chapters.indexOf(current) - 2).coerceAtLeast(0))
    LazyColumn(state = listState) {
        items(chapters, key = { it.chapter.id }) { item ->
            val chapter = item.chapter
            val progress = stringResource(MR.strings.chapter_progress, chapter.lastPageRead + 1)
                .takeIf { !chapter.read && chapter.lastPageRead > 0 }
            val supporting = listOfNotNull(progress, chapter.scanlator?.takeIf { it.isNotBlank() })
            val isCurrent = item == current
            val colors = MaterialTheme.colorScheme
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isCurrent) colors.primaryContainer else Color.Transparent)
                    .selectable(isCurrent, enabled = !state.isLoadingAdjacentChapter, onClick = { onChapter(item) })
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = chapter.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                    color = when {
                        isCurrent -> colors.onPrimaryContainer
                        chapter.read -> colors.outline
                        else -> colors.onSurface
                    },
                )
                if (supporting.isNotEmpty()) {
                    Text(
                        text = supporting.joinToString(" • "),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isCurrent) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomRow(
    state: ReaderViewModel.State,
    rightToLeft: Boolean,
    onPage: (ReaderPage) -> Unit,
    onNextChapter: () -> Unit,
    onPreviousChapter: () -> Unit,
) {
    val idle = !state.isLoadingAdjacentChapter
    val previous = Triple(
        MR.strings.action_previous_chapter,
        idle && state.viewerChapters?.prevChapter != null,
        onPreviousChapter,
    )
    val next = Triple(
        MR.strings.action_next_chapter,
        idle && state.viewerChapters?.nextChapter != null,
        onNextChapter,
    )
    val nextOnTheLeft = ReaderPanelRules.leadsToNext(left = true, rightToLeft)
    val (left, right) = if (nextOnTheLeft) next to previous else previous to next
    // The sides are those of the pages, not of the language
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(
                icon = MaterialSymbols.Rounded.SkipPrevious,
                label = stringResource(left.first),
                onClick = left.third,
                enabled = left.second,
            )
            PagePill(state, rightToLeft, onPage, Modifier.weight(1f))
            RoundButton(
                icon = MaterialSymbols.Rounded.SkipNext,
                label = stringResource(right.first),
                onClick = right.third,
                enabled = right.second,
            )
        }
    }
}

/** Page, slider and number of pages. Empty until the chapter is loaded. */
@Composable
private fun PagePill(
    state: ReaderViewModel.State,
    rightToLeft: Boolean,
    onPage: (ReaderPage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pages = state.currentChapter?.pages.orEmpty()
    CompositionLocalProvider(LocalLayoutDirection provides direction(rightToLeft)) {
        Row(
            modifier = modifier.height(48.dp).panelCard(CircleShape).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.currentPage > 0 && pages.isNotEmpty()) {
                Text(state.currentPage.toString(), style = MaterialTheme.typography.titleSmall)
                Box(Modifier.weight(1f)) {
                    if (pages.size > 1) {
                        PageSlider(state.currentPage, pages.size, rightToLeft) { onPage(pages[it - 1]) }
                    }
                }
                Text(pages.size.toString(), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

/** Follows the pages, not the language of the app. */
private fun direction(rightToLeft: Boolean) = if (rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr

/** @param x Where the zone is, from 0 on the left to 1 on the right. */
@Composable
private fun Viewer.tapZone(x: Float, rightToLeft: Boolean): TapZone {
    val navigator = when (this) {
        is PagerViewer -> config.navigator
        is WebtoonViewer -> config.navigator
        else -> return TapZone(name = "", turnsPages = false)
    }
    val region = navigator.getAction(PointF(x, 0.5f))
    return TapZone(stringResource(region.label(rightToLeft)), turnsPages = region != NavigationRegion.MENU)
}

/** Names a tap zone after what it does. */
private fun NavigationRegion.label(rightToLeft: Boolean): StringResource {
    if (this != NavigationRegion.LEFT && this != NavigationRegion.RIGHT) return nameRes
    val next = ReaderPanelRules.leadsToNext(left = this == NavigationRegion.LEFT, rightToLeft)
    return if (next) MR.strings.nav_zone_next else MR.strings.nav_zone_prev
}
