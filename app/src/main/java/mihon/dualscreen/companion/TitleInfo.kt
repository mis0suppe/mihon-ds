package mihon.dualscreen.companion

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaNotesDisplay
import eu.kanade.presentation.manga.components.MarkdownRender
import eu.kanade.presentation.manga.components.descriptionAnnotator
import eu.kanade.presentation.manga.components.getMarkdownLinkStyle
import eu.kanade.presentation.manga.components.query
import eu.kanade.tachiyomi.source.getNameForMangaInfo
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.manga.MangaViewModel
import eu.kanade.tachiyomi.util.system.copyToClipboard
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.EditNote
import mihon.icons.materialsymbols.rounded.HourglassEmpty
import mihon.icons.materialsymbols.roundedfilled.Warning
import tachiyomi.domain.source.model.StubSource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Clock
import kotlin.time.Instant

/** What a title is about. All of it is in sight, nothing has to be unfolded. */
@Composable
internal fun TitleInfo(
    state: MangaViewModel.State.Success,
    nextUpdate: Instant?,
    layout: TitleLayout,
    actions: TitleActions,
    modifier: Modifier = Modifier,
) {
    val manga = state.manga
    Column(modifier.padding(top = 4.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Facts(state, layout, actions)
        Description(manga.description)
        manga.genre?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }?.let { Genres(it, actions.onGenre) }
        if (actions.onInterval != null) {
            InfoCard(
                icon = MaterialSymbols.Rounded.HourglassEmpty,
                title = stringResource(MR.strings.action_next_chapter),
                onClick = actions.onInterval,
                // As in Mihon, for an interval of the user's own
                tint = if (manga.fetchInterval < 0) MaterialTheme.colorScheme.primary else null,
            ) {
                CardText(expectedText(nextUpdate))
            }
        }
        if (manga.notes.isNotBlank()) {
            InfoCard(
                icon = MaterialSymbols.Rounded.EditNote,
                title = stringResource(MR.strings.action_notes),
                onClick = actions.onNotes,
            ) {
                MangaNotesDisplay(manga.notes, Modifier.fillMaxWidth())
            }
        }
        if (state.missingChapterCount > 0) {
            Text(
                text = pluralStringResource(
                    MR.plurals.missing_chapters,
                    state.missingChapterCount,
                    state.missingChapterCount,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** What has no place next to the title: the artist, the source, and in a header also the status. */
@Composable
private fun Facts(state: MangaViewModel.State.Success, layout: TitleLayout, actions: TitleActions) {
    val manga = state.manga
    val source = state.source
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (layout.isHeader) CardText(statusText(manga.status))
        val artist = manga.artist
        if (!artist.isNullOrBlank() && artist != manga.author) CardText(artist, Modifier.searches(artist, actions))
        Row(
            modifier = Modifier.clickable(interactionSource = null, indication = null) {
                actions.onSearch(source.query(), false)
            },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (source is StubSource) {
                Icon(
                    imageVector = MaterialSymbols.RoundedFilled.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
            CardText(source.getNameForMangaInfo())
        }
    }
}

@Composable
private fun Description(description: String?) {
    if (description.isNullOrBlank()) {
        CardText(stringResource(MR.strings.description_placeholder))
        return
    }
    val context = LocalContext.current
    val loadImages = remember { context.appGraph.uiPreferences.imagesInDescription.get() }
    SelectionContainer {
        MarkdownRender(
            content = description,
            annotator = descriptionAnnotator(loadImages, getMarkdownLinkStyle().toSpanStyle()),
            loadImages = loadImages,
        )
    }
}

/** A tap searches for the genre, a long press copies it. */
@Composable
private fun Genres(genres: List<String>, onGenre: (String) -> Unit) {
    val context = LocalContext.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        genres.forEach { genre ->
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .panelCard(MaterialTheme.shapes.medium)
                    .combinedClickable(
                        onLongClick = { context.copyToClipboard(genre, genre) },
                        onClick = { onGenre(genre) },
                    )
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(genre, maxLines = 1, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun InfoCard(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    tint: Color? = null,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .panelCard(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint ?: MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

@Composable
private fun CardText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** When Mihon expects the next chapter. */
@Composable
private fun expectedText(nextUpdate: Instant?): String {
    val days = remember(nextUpdate) {
        nextUpdate?.let { Clock.System.now().daysUntil(it, TimeZone.currentSystemDefault()).coerceAtLeast(0) }
    }
    return when (days) {
        null -> stringResource(MR.strings.not_applicable)
        0 -> stringResource(MR.strings.manga_interval_expected_update_soon)
        else -> pluralStringResource(MR.plurals.upcoming_relative_time, days, days)
    }
}

@Composable
internal fun statusText(status: Long): String = stringResource(
    when (status.toInt()) {
        SManga.ONGOING -> MR.strings.ongoing
        SManga.COMPLETED -> MR.strings.completed
        SManga.LICENSED -> MR.strings.licensed
        SManga.PUBLISHING_FINISHED -> MR.strings.publishing_finished
        SManga.CANCELLED -> MR.strings.cancelled
        SManga.ON_HIATUS -> MR.strings.on_hiatus
        else -> MR.strings.unknown
    },
)
