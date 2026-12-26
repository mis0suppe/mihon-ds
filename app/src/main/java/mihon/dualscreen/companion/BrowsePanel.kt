package mihon.dualscreen.companion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.browse.SourceOptionsDialog
import eu.kanade.presentation.browse.SourceUiModel
import eu.kanade.presentation.browse.components.SourceIcon
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.browse.migration.manga.MigrateMangaScreen
import eu.kanade.tachiyomi.ui.browse.migration.sources.MigrateSourceViewModel
import eu.kanade.tachiyomi.ui.browse.source.SourcesFilterScreen
import eu.kanade.tachiyomi.ui.browse.source.SourcesViewModel
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.SwapCalls
import mihon.icons.materialsymbols.roundedfilled.Extension
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.interactor.GetRemoteManga
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class BrowsePanelViewModel(
    getLibraryManga: GetLibraryManga,
    preferences: SourcePreferences,
) : ViewModel() {

    val extensionUpdates = preferences.extensionUpdatesCount

    /** The library, the last read titles first. Null until it is loaded. */
    val titles: StateFlow<List<Manga>?> = getLibraryManga.subscribe()
        .map { library -> library.sortedByDescending { it.lastRead }.map { it.manga }.distinctBy { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)
}

/** The way into the sources, and what the title bar and the tabs of Browse offer on a single display. */
@Composable
internal fun BrowsePanel() {
    if (LocalWindowHalf.current != null) return BrowseBeside()
    when (CompanionBridge.browsePage) {
        BrowsePages.EXTENSIONS -> ExtensionsPanel()
        BrowsePages.MIGRATION -> MigrationPanel()
        else -> StartPanel()
    }
}

/** Without the sources used last, which are copies. */
@Composable
internal fun rememberEnabledSources(): List<Source>? {
    val state by metroViewModel<SourcesViewModel>().state.collectAsStateWithLifecycle()
    return remember(state.items, state.isLoading) {
        if (state.isLoading) {
            null
        } else {
            state.items.filterIsInstance<SourceUiModel.Item>().map { it.source }.filterNot { it.isUsedLast }
        }
    }
}

/** A source from the main display, where Mihon has a type of its own for it. */
internal fun eu.kanade.tachiyomi.source.Source.forIcon() =
    Source(id = id, lang = lang, name = name, supportsLatest = supportsLatest, isStub = false)

@Composable
internal fun languageOf(source: Source): String {
    // Without a language Mihon would name the one of the app
    if (source.lang.isBlank()) return ""
    return LocaleHelper.getSourceDisplayName(source.lang, LocalContext.current)
}

internal fun openSource(source: Long, listing: String? = GetRemoteManga.QUERY_POPULAR, genre: String? = null) {
    CompanionBridge.main?.navigator?.push(BrowseSourceScreen(source, listing, genre))
}

@Composable
private fun StartPanel() {
    val viewModel = metroViewModel<BrowsePanelViewModel>()
    val library by viewModel.titles.collectAsStateWithLifecycle()
    val extensionUpdates by viewModel.extensionUpdates.collectAsState()
    val migration by metroViewModel<MigrateSourceViewModel>().state.collectAsStateWithLifecycle()
    val sources = rememberEnabledSources()
    val navigator = LocalNavigator.currentOrThrow
    val cards = remember(sources, library) { BrowseSources.cards(sources.orEmpty(), library.orEmpty()) }
    val genres = remember(library) { BrowseSources.genres(library.orEmpty()) }
    val genreSource = rememberGenreSource(cards.map { it.source })
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
        PanelBackdrop(cards.firstNotNullOfOrNull { it.titles.firstOrNull() } ?: library?.firstOrNull())
        if (CompanionBridge.browseTyping) {
            SearchEntry(source = null, text = "")
            return@Box
        }
        BoxWithConstraints(Modifier.systemBarsPadding()) {
            val layout = BrowseLayout.of(maxWidth.value.toInt(), maxHeight.value.toInt(), inPane = false)
            val edge = Modifier.padding(horizontal = layout.edge.dp)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Row(
                    modifier = edge.padding(top = layout.top.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SearchButton(
                        text = "",
                        hint = stringResource(MR.strings.action_global_search_hint),
                        height = layout.field.dp,
                        modifier = Modifier.weight(1f),
                    )
                    BadgedBox(badge = { if (extensionUpdates > 0) Badge { Text(extensionUpdates.toString()) } }) {
                        RoundButton(
                            icon = MaterialSymbols.RoundedFilled.Extension,
                            label = stringResource(MR.strings.label_extensions),
                            onClick = { CompanionBridge.showBrowsePage(BrowsePages.EXTENSIONS) },
                        )
                    }
                    RoundButton(
                        icon = MaterialSymbols.Rounded.SwapCalls,
                        label = stringResource(MR.strings.label_migration),
                        onClick = {
                            CompanionBridge.showBrowsePage(BrowsePages.MIGRATION)
                            // The titles of a source say more than the list of sources, which is on this display
                            migration.items.firstOrNull()?.let { (source, _) ->
                                CompanionBridge.main?.navigator?.push(MigrateMangaScreen(source.id))
                            }
                        },
                    )
                }
                Spacer(Modifier.height(layout.gap.dp))
                val showsGenres = tab == 1 && genres.isNotEmpty() && genreSource != null
                Row(
                    modifier = edge.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val hasPins = cards.any { Pin.Actual in it.source.pin }
                    TextTabs(
                        titles = listOfNotNull(
                            stringResource(if (hasPins) MR.strings.pinned_sources else MR.strings.label_sources),
                            stringResource(MR.strings.browse_panel_genres)
                                .takeIf { genres.isNotEmpty() && genreSource != null },
                        ),
                        selected = if (showsGenres) 1 else 0,
                        onSelect = { tab = it },
                        modifier = Modifier.widthIn(max = layout.tabsWidth.dp),
                    )
                    if (showsGenres) {
                        GenreSourceButton(genreSource!!, cards.map { it.source }, Modifier.weight(1f))
                    } else {
                        Spacer(Modifier.weight(1f))
                        RoundButton(
                            icon = MaterialSymbols.Rounded.FilterList,
                            label = stringResource(MR.strings.action_filter),
                            onClick = { navigator.push(SourcesFilterScreen()) },
                        )
                    }
                }
                Spacer(Modifier.height(layout.gap.dp))
                when {
                    showsGenres -> GenreGrid(
                        genres = genres,
                        layout = layout,
                        onClick = { openSource(genreSource!!.source.id, listing = null, genre = it) },
                        modifier = edge,
                    )
                    sources == null -> Unit
                    cards.isEmpty() -> PanelMessage(
                        stringResource(MR.strings.source_empty_screen),
                        Modifier.height(layout.card.dp),
                    )
                    else -> SourceCards(cards, layout)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
internal fun PanelMessage(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SourceCards(cards: List<SourceCard>, layout: BrowseLayout) {
    val viewModel = metroViewModel<SourcesViewModel>()
    var options by remember { mutableStateOf<Source?>(null) }
    LazyRow(
        contentPadding = PaddingValues(horizontal = layout.edge.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(cards, key = { it.source.id }) { card ->
            BrowseCard(
                source = card.source,
                subtitle = languageOf(card.source),
                titles = card.titles,
                layout = layout,
                // One source alone gets the whole width
                fills = cards.size == 1,
                onClick = { openSource(card.source.id) },
                onLongClick = { options = card.source },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val button = @Composable { label: String, listing: String ->
                        FilledTonalButton(
                            onClick = { openSource(card.source.id, listing) },
                            modifier = Modifier.weight(1f).height(44.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                        ) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    button(stringResource(MR.strings.popular), GetRemoteManga.QUERY_POPULAR)
                    if (card.source.supportsLatest) {
                        button(stringResource(MR.strings.latest), GetRemoteManga.QUERY_LATEST)
                    }
                }
            }
        }
    }
    options?.let { source ->
        SourceOptionsDialog(
            source = source,
            onClickPin = {
                viewModel.togglePin(source)
                options = null
            },
            onClickDisable = {
                viewModel.toggleSource(source)
                options = null
            },
            onDismiss = { options = null },
        )
    }
}

/**
 * A source with the covers of its titles.
 *
 * @param fills Whether it is the only one and gets the whole width.
 */
@Composable
internal fun BrowseCard(
    source: Source,
    subtitle: String,
    titles: List<Manga>,
    layout: BrowseLayout,
    fills: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    selected: Boolean = false,
    footer: @Composable () -> Unit = {},
) {
    Column(
        Modifier
            .width(if (fills) layout.onlyCardWidth.dp else layout.cardWidth.dp)
            .height(layout.card.dp)
            .panelCard(RoundedCornerShape(20.dp), selected)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(12.dp),
    ) {
        if (layout.showsCovers) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (titles.isEmpty()) SourceIcon(source, Modifier.size(56.dp)) else CoverFan(titles)
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (titles.isNotEmpty() || !layout.showsCovers) SourceIcon(source, Modifier.size(36.dp))
            Column {
                Text(
                    text = BrowseSources.nameOf(source),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        footer()
    }
}

/** Up to three covers, the first one in front. */
@Composable
private fun CoverFan(titles: List<Manga>) {
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        val height = maxHeight
        titles.forEachIndexed { index, title ->
            val side = listOf(0, -1, 1)[index % 3]
            MangaCover.Book(
                data = title,
                modifier = Modifier
                    .zIndex(if (side == 0) 1f else 0f)
                    .padding(start = height * 0.42f * maxOf(side, 0) * 2, end = height * 0.42f * maxOf(-side, 0) * 2)
                    .height(if (side == 0) height else height * 0.88f)
                    .rotate(side * 6f),
            )
        }
    }
}

/** The source in which the genres are opened, and the way to choose another one. */
internal class GenreSource(val source: Source, val choose: (Long) -> Unit)

@Composable
internal fun rememberGenreSource(sources: List<Source>): GenreSource? {
    var chosen by rememberSaveable { mutableStateOf<Long?>(null) }
    val source = sources.find { it.id == chosen } ?: sources.firstOrNull() ?: return null
    return GenreSource(source) { chosen = it }
}

@Composable
internal fun GenreSourceButton(chosen: GenreSource, sources: List<Source>, modifier: Modifier = Modifier) {
    SourceMenuButton(chosen.source, sources, onChoose = { chosen.choose(it.id) }, modifier)
}

/** Names a source and leads to the others. Two sources can have the same name, so the language is always there. */
@Composable
internal fun SourceMenuButton(
    source: Source,
    sources: List<Source>,
    onChoose: (Source) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.CenterEnd) {
        Row(
            modifier = Modifier
                .panelCard(RoundedCornerShape(14.dp))
                .clickable(enabled = sources.size > 1) { open = true }
                // Large text needs more
                .heightIn(min = 44.dp)
                .widthIn(max = 200.dp)
                .padding(start = 10.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SourceIcon(source, Modifier.size(24.dp))
            Column(Modifier.weight(1f, fill = false)) {
                Text(
                    text = source.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = languageOf(source),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (sources.size > 1) Icon(MaterialSymbols.Rounded.KeyboardArrowDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            sources.forEach { other ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(other.name)
                            Text(
                                text = languageOf(other),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    leadingIcon = { SourceIcon(other, Modifier.size(24.dp)) },
                    onClick = {
                        open = false
                        if (other.id != source.id) onChoose(other)
                    },
                )
            }
        }
    }
}

@Composable
internal fun GenreGrid(
    genres: List<GenreTile>,
    layout: BrowseLayout,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gap = Arrangement.spacedBy(BrowseLayout.TILE_GAP.dp)
    Column(modifier.fillMaxWidth(), verticalArrangement = gap) {
        genres.chunked(layout.genreColumns).forEach { row ->
            Row(horizontalArrangement = gap) {
                row.forEach { genre ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(layout.genre.dp)
                            .clip(RoundedCornerShape(16.dp))
                            // For a title without a cover
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable { onClick(genre.name) },
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        AsyncImage(
                            model = genre.cover,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().drawWithContent {
                                drawContent()
                                drawRect(Brush.verticalGradient(0.2f to Color.Transparent, 1f to Color(0xD9000000)))
                            },
                            contentScale = ContentScale.Crop,
                        )
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = genre.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                            )
                            if (layout.genre >= 72) {
                                Text(
                                    text = pluralStringResource(
                                        MR.plurals.history_panel_titles,
                                        genre.count,
                                        genre.count,
                                    ),
                                    maxLines = 1,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
                repeat(layout.genreColumns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Next to Mihon's Browse, which has the search and the sources itself. */
@Composable
internal fun BrowseBeside() {
    val library by metroViewModel<BrowsePanelViewModel>().titles.collectAsStateWithLifecycle()
    val searches by rememberSearches()
    val sources = rememberEnabledSources().orEmpty()
    val genres = remember(library) { BrowseSources.genres(library.orEmpty()) }
    val cards = remember(sources, library) { BrowseSources.cards(sources, library.orEmpty()).map { it.source } }
    val genreSource = rememberGenreSource(cards)
    val showsGenres = genres.isNotEmpty() && genreSource != null
    if (searches.isEmpty() && !showsGenres) return DefaultPanel()

    Box(Modifier.fillMaxSize()) {
        PanelBackdrop(library?.firstOrNull())
        BoxWithConstraints(Modifier.systemBarsPadding()) {
            val layout = BrowseLayout.of(maxWidth.value.toInt(), maxHeight.value.toInt(), inPane = true)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = layout.edge.dp, vertical = layout.top.dp),
                verticalArrangement = Arrangement.spacedBy(layout.gap.dp),
            ) {
                if (searches.isNotEmpty()) RecentSearchChips(searches, onClick = { searchEverywhere(it, null) })
                if (showsGenres) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(MR.strings.browse_panel_genres),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        GenreSourceButton(genreSource!!, cards)
                    }
                    GenreGrid(genres, layout, { openSource(genreSource!!.source.id, listing = null, genre = it) })
                }
            }
        }
    }
}

/** Goes back from a page of Browse to the sources. */
@Composable
internal fun BackToSources() {
    BackHandler { CompanionBridge.showBrowsePage(BrowsePages.SOURCES) }
}
