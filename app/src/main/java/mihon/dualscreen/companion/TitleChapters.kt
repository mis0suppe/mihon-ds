package mihon.dualscreen.companion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.manga.components.ChapterDownloadAction
import eu.kanade.presentation.manga.components.ChapterDownloadIndicator
import eu.kanade.presentation.manga.components.getSwipeAction
import eu.kanade.presentation.manga.components.swipeActionThreshold
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.manga.ChapterList
import me.saket.swipe.SwipeableActionsBox
import mihon.icons.custommaterialsymbols.CustomMaterialSymbols
import mihon.icons.custommaterialsymbols.rounded.DonePrevious
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.BookmarkAdd
import mihon.icons.materialsymbols.rounded.BookmarkRemove
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.DoneAll
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.FlipToBack
import mihon.icons.materialsymbols.rounded.RemoveDone
import mihon.icons.materialsymbols.rounded.SelectAll
import mihon.icons.materialsymbols.roundedfilled.Bookmark
import tachiyomi.domain.library.service.LibraryPreferences.ChapterSwipeAction
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.isLocal

private val RowShape = RoundedCornerShape(14.dp)

/** @param isNext Whether it is the chapter to go on with. */
@Composable
internal fun ChapterRow(
    manga: Manga,
    item: ChapterList.Item,
    isNext: Boolean,
    isAnySelected: Boolean,
    actions: TitleActions,
) {
    val chapter = item.chapter
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val (ground, content) = when {
        item.selected -> colors.secondaryContainer to colors.onSecondaryContainer
        isNext -> colors.primaryContainer to colors.onPrimaryContainer
        else -> Color.Transparent to colors.onSurface
    }
    val unread = stringResource(MR.strings.unread)

    @Composable
    fun swipe(action: ChapterSwipeAction) = listOfNotNull(
        getSwipeAction(
            action = action,
            read = chapter.read,
            bookmark = chapter.bookmark,
            downloadState = item.downloadState,
            background = colors.primaryContainer,
            onSwipe = { actions.onSwipe(item, action) },
        ),
    )
    SwipeableActionsBox(
        modifier = Modifier.padding(end = 8.dp, top = 2.dp, bottom = 2.dp).clip(RowShape),
        startActions = swipe(actions.swipeStart),
        endActions = swipe(actions.swipeEnd),
        swipeThreshold = swipeActionThreshold,
        backgroundUntilSwipeThreshold = colors.surfaceContainerLowest,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .background(ground, RowShape)
                .then(if (item.selected) Modifier.border(2.dp, colors.primary, RowShape) else Modifier)
                .combinedClickable(
                    onLongClick = {
                        actions.onSelect(item, !item.selected, true)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onClick = {
                        if (isAnySelected) {
                            actions.onSelect(item, !item.selected, false)
                        } else {
                            actions.onChapter(chapter)
                        }
                    },
                )
                .semantics {
                    selected = item.selected
                    if (!chapter.read) stateDescription = unread
                }
                .padding(start = 12.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (chapter.bookmark) {
                Icon(
                    imageVector = MaterialSymbols.RoundedFilled.Bookmark,
                    contentDescription = stringResource(MR.strings.action_filter_bookmarked),
                    modifier = Modifier.size(18.dp),
                    tint = if (isNext || item.selected) content else colors.primary,
                )
            }
            val faded = if (chapter.read && !isNext && !item.selected) 0.5f else 1f
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(
                    text = if (manga.displayMode == Manga.CHAPTER_DISPLAY_NUMBER) {
                        stringResource(MR.strings.display_mode_chapter, formatChapterNumber(chapter.chapterNumber))
                    } else {
                        chapter.name
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                    color = content.copy(alpha = faded),
                )
                val page = chapter.lastPageRead.takeIf { !chapter.read && it > 0 }
                Text(
                    text = listOfNotNull(
                        page?.let { stringResource(MR.strings.chapter_progress, it + 1) },
                        relativeDateText(chapter.dateUpload).takeIf { it.isNotEmpty() },
                        chapter.scanlator.takeIf { !it.isNullOrBlank() },
                    ).joinToString(" • "),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = content.copy(alpha = faded * 0.8f),
                )
            }
            CompositionLocalProvider(LocalContentColor provides content) {
                ChapterDownloadIndicator(
                    enabled = !isAnySelected && !manga.isLocal(),
                    downloadStateProvider = { item.downloadState },
                    downloadProgressProvider = { actions.downloadProgress(item.id) },
                    onClick = { actions.onDownloadChapter?.invoke(listOf(item), it) },
                )
            }
        }
    }
}

/** A gap in the numbers of the chapters. */
@Composable
internal fun MissingChapters(count: Int) {
    Text(
        text = pluralStringResource(MR.plurals.missing_chapters, count, count),
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** What can be done with the selected chapters. It covers the end of the page, not the whole of it. */
@Composable
internal fun ChapterSelection(selected: List<ChapterList.Item>, actions: TitleActions) {
    // Keeps its buttons while it leaves
    var shown by remember { mutableStateOf(selected) }
    if (selected.isNotEmpty()) shown = selected
    AnimatedVisibility(visible = selected.isNotEmpty(), enter = expandVertically(), exit = shrinkVertically()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier.padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundButton(
                        icon = MaterialSymbols.Rounded.Close,
                        label = stringResource(MR.strings.downloads_panel_clear_selection),
                        onClick = { actions.onSelectAll(false) },
                    )
                    Text("${shown.size}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    RoundButton(
                        icon = MaterialSymbols.Rounded.SelectAll,
                        label = stringResource(MR.strings.action_select_all),
                        onClick = { actions.onSelectAll(true) },
                    )
                    RoundButton(
                        icon = MaterialSymbols.Rounded.FlipToBack,
                        label = stringResource(MR.strings.action_select_inverse),
                        onClick = actions.onInvertSelection,
                    )
                }
                Row { SelectionActions(shown, actions) }
            }
        }
    }
}

/** The same choice as in Mihon's menu for selected chapters. */
@Composable
private fun RowScope.SelectionActions(selected: List<ChapterList.Item>, actions: TitleActions) {
    val chapters = selected.map { it.chapter }
    if (chapters.all { it.bookmark }) {
        SelectionAction(MaterialSymbols.Rounded.BookmarkRemove, stringResource(MR.strings.action_remove_bookmark)) {
            actions.onBookmark(chapters, false)
        }
    } else {
        SelectionAction(MaterialSymbols.Rounded.BookmarkAdd, stringResource(MR.strings.action_bookmark)) {
            actions.onBookmark(chapters, true)
        }
    }
    if (chapters.any { !it.read }) {
        SelectionAction(MaterialSymbols.Rounded.DoneAll, stringResource(MR.strings.action_mark_as_read)) {
            actions.onMarkRead(chapters, true)
        }
    }
    if (chapters.any { it.read || it.lastPageRead > 0 }) {
        SelectionAction(MaterialSymbols.Rounded.RemoveDone, stringResource(MR.strings.action_mark_as_unread)) {
            actions.onMarkRead(chapters, false)
        }
    }
    if (chapters.size == 1) {
        SelectionAction(
            icon = CustomMaterialSymbols.Rounded.DonePrevious,
            label = stringResource(MR.strings.action_mark_previous_as_read),
        ) {
            actions.onMarkPreviousRead(chapters.first())
        }
    }
    if (actions.onDownloadChapter != null && selected.any { it.downloadState != Download.State.DOWNLOADED }) {
        SelectionAction(MaterialSymbols.Rounded.Download, stringResource(MR.strings.action_download)) {
            actions.onDownloadChapter.invoke(selected, ChapterDownloadAction.START)
        }
    }
    if (selected.any { it.downloadState == Download.State.DOWNLOADED }) {
        SelectionAction(MaterialSymbols.Rounded.Delete, stringResource(MR.strings.action_delete)) {
            actions.onDelete(chapters)
        }
    }
}

@Composable
private fun RowScope.SelectionAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RowShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier.size(TitleLayout.BUTTON.dp).background(colors.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = colors.onSecondaryContainer)
        }
        Text(
            text = label,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
        )
    }
}
