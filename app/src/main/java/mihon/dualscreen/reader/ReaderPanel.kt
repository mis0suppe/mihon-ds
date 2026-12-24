package mihon.dualscreen.reader

import android.graphics.PointF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation.NavigationRegion
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.R2LPagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import mihon.dualscreen.companion.PanelRow
import mihon.dualscreen.companion.PanelTabs
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Book
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Close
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
    viewModel: ReaderViewModel,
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
) {
    val state by viewModel.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(TOUCHPAD) }
    var pickingMode by rememberSaveable { mutableStateOf(false) }
    val rightToLeft = state.viewer is R2LPagerViewer
    val onPage = { page: ReaderPage -> state.viewer?.moveToPage(page) ?: Unit }

    BackHandler(enabled = handlesBack) {
        when {
            viewModel.closeDialogOnBack() -> Unit
            pickingMode -> pickingMode = false
            else -> onClose()
        }
    }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        TopRow(state, rightToLeft, onClose, onPage)
        PanelTabs(
            titles = listOf(
                stringResource(MR.strings.reader_panel_touchpad),
                stringResource(MR.strings.reader_panel_pages),
                stringResource(MR.strings.chapters),
            ),
            selected = tab,
            onSelect = {
                tab = it
                pickingMode = false
            },
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                pickingMode -> ReadingModes(
                    selected = remember(state.manga) {
                        ReadingMode.fromPreference(viewModel.getMangaReadingMode(resolveDefault = false))
                    },
                    onSelect = {
                        viewModel.setMangaReadingMode(it)
                        pickingMode = false
                    },
                )
                tab == TOUCHPAD -> state.viewer?.let { ReaderTouchpad(it, it.zoneLabels(rightToLeft)) }
                tab == PAGES -> Pages(state, rightToLeft, onPage)
                else -> Chapters(viewModel, state, onChapter)
            }
        }
        BottomRow(
            state = state,
            companion = companion,
            isGuiding = isGuiding,
            nextOnTheLeft = ReaderPanelRules.leadsToNext(left = true, rightToLeft),
            pickingMode = pickingMode,
            onPickMode = { pickingMode = it },
            onNextChapter = onNextChapter,
            onPreviousChapter = onPreviousChapter,
            onCompanion = onCompanion,
            onGuided = onGuided,
            onSettings = viewModel::openSettingsDialog,
            onDim = onDim,
        )
    }
}

@Composable
private fun TopRow(
    state: ReaderViewModel.State,
    rightToLeft: Boolean,
    onClose: () -> Unit,
    onPage: (ReaderPage) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(end = MaterialTheme.padding.medium),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(MaterialSymbols.Rounded.Close, stringResource(MR.strings.action_close))
        }
        val pages = state.currentChapter?.pages.orEmpty()
        if (state.currentPage > 0 && pages.isNotEmpty()) {
            Text(
                text = "${state.currentPage} / ${pages.size}",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleSmall,
            )
        }
        Box(Modifier.weight(1f)) {
            if (pages.size > 1) {
                PageSlider(state.currentPage, pages.size, rightToLeft) { onPage(pages[it - 1]) }
            }
        }
        Text(
            text = state.currentChapter?.chapter?.name.orEmpty(),
            modifier = Modifier.weight(0.6f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
    LazyColumn {
        items(ReadingMode.entries) { mode ->
            PanelRow(
                title = stringResource(mode.stringRes),
                onClick = { onSelect(mode) },
                leading = {
                    Icon(
                        imageVector = if (mode == selected) MaterialSymbols.Rounded.Check else mode.icon,
                        contentDescription = null,
                        tint = if (mode == selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                },
            )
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
            contentPadding = PaddingValues(MaterialTheme.padding.small),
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
            ListItem(
                selected = item == current,
                onClick = { onChapter(item) },
                enabled = !state.isLoadingAdjacentChapter,
                supportingContent = listOfNotNull(progress, chapter.scanlator?.takeIf { it.isNotBlank() })
                    .takeIf { it.isNotEmpty() }
                    ?.let { { Text(it.joinToString(" • ")) } },
            ) {
                Text(
                    text = chapter.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (chapter.read && item != current) {
                        MaterialTheme.colorScheme.outline
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}

@Composable
private fun BottomRow(
    state: ReaderViewModel.State,
    companion: CompanionContent?,
    isGuiding: Boolean,
    nextOnTheLeft: Boolean,
    pickingMode: Boolean,
    onPickMode: (Boolean) -> Unit,
    onNextChapter: () -> Unit,
    onPreviousChapter: () -> Unit,
    onCompanion: () -> Unit,
    onGuided: () -> Unit,
    onSettings: () -> Unit,
    onDim: () -> Unit,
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
    val (left, right) = if (nextOnTheLeft) next to previous else previous to next
    // The sides are those of the pages, not of the language
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.fillMaxWidth().padding(MaterialTheme.padding.small)) {
            // A narrow half has less room than seven buttons want, so they share what there is
            val cell = Modifier.weight(1f)
            IconButton(onClick = left.third, modifier = cell, enabled = left.second) {
                Icon(MaterialSymbols.Rounded.SkipPrevious, stringResource(left.first))
            }
            IconToggleButton(checked = pickingMode, onCheckedChange = onPickMode, modifier = cell) {
                Icon(ReadingMode.RIGHT_TO_LEFT.icon, stringResource(MR.strings.pref_category_reading_mode))
            }
            IconToggleButton(
                checked = isGuiding,
                onCheckedChange = { onGuided() },
                modifier = cell,
                enabled = state.viewer is PagerViewer,
            ) {
                Icon(MaterialSymbols.Rounded.SelectAll, stringResource(MR.strings.pref_guided_reading))
            }
            IconButton(onClick = onCompanion, modifier = cell, enabled = companion != null) {
                Icon(
                    imageVector = if (companion == CompanionContent.MAP) {
                        MaterialSymbols.RoundedFilled.ViewModule
                    } else {
                        MaterialSymbols.Rounded.Book
                    },
                    contentDescription = stringResource((companion ?: CompanionContent.PAGE).label),
                )
            }
            IconButton(onClick = onDim, modifier = cell) {
                Icon(MaterialSymbols.RoundedFilled.VisibilityOff, stringResource(MR.strings.reader_panel_dim))
            }
            IconButton(onClick = onSettings, modifier = cell) {
                Icon(MaterialSymbols.Rounded.Settings, stringResource(MR.strings.action_settings))
            }
            IconButton(onClick = right.third, modifier = cell, enabled = right.second) {
                Icon(MaterialSymbols.Rounded.SkipNext, stringResource(right.first))
            }
        }
    }
}

/** Follows the pages, not the language of the app. */
private fun direction(rightToLeft: Boolean) = if (rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr

@Composable
private fun Viewer.zoneLabels(rightToLeft: Boolean): Pair<String, String> {
    val navigator = when (this) {
        is PagerViewer -> config.navigator
        is WebtoonViewer -> config.navigator
        else -> return "" to ""
    }
    val (left, right) = listOf(0.05f, 0.95f).map {
        stringResource(navigator.getAction(PointF(it, 0.5f)).label(rightToLeft))
    }
    return left to right
}

/** Names a tap zone after what it does. */
private fun NavigationRegion.label(rightToLeft: Boolean): StringResource {
    if (this != NavigationRegion.LEFT && this != NavigationRegion.RIGHT) return nameRes
    val next = ReaderPanelRules.leadsToNext(left = this == NavigationRegion.LEFT, rightToLeft)
    return if (next) MR.strings.nav_zone_next else MR.strings.nav_zone_prev
}
