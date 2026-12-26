package mihon.dualscreen.companion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.components.SourceIcon
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchViewModel
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchItemResult
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SourceFilter
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Schedule
import mihon.icons.materialsymbols.rounded.Search
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun rememberSearches(): State<List<String>> = rememberSearchHistory().searches.collectAsState(emptyList())

/** @param filter Null for the one that Mihon would choose. */
internal fun searchEverywhere(query: String, filter: SourceFilter?) {
    val open = CompanionBridge.globalSearch
    if (open == null) {
        CompanionBridge.main?.navigator?.push(GlobalSearchScreen(query, sourceFilter = filter))
    } else {
        open.updateSearchQuery(query)
        open.setSourceFilter(filter ?: open.state.value.sourceFilter)
    }
}

/** Looks like the field to type in and opens it. */
@Composable
internal fun SearchButton(
    text: String,
    hint: String,
    height: Dp,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
) {
    Surface(
        onClick = { CompanionBridge.browseTyping = true },
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            modifier = Modifier.height(height).padding(start = 14.dp, end = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(MaterialSymbols.Rounded.Search, contentDescription = null)
            Text(
                text = text.ifEmpty { hint },
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.run { if (text.isEmpty()) onSurfaceVariant else onSurface },
            )
            if (onClear != null) {
                IconButton(onClick = onClear) {
                    Icon(MaterialSymbols.Rounded.Close, stringResource(MR.strings.action_reset))
                }
            }
        }
    }
}

/**
 * The field to type in, where to search and what was searched before.
 *
 * @param source The open one, which can be searched alone.
 * @param onSearchSource For a search in the [source].
 */
@Composable
internal fun SearchEntry(source: Source?, text: String, onSearchSource: (String) -> Unit = {}) {
    val hasPins = rememberEnabledSources().orEmpty().any { Pin.Actual in it.pin }
    val searches by rememberSearches()
    val history = rememberSearchHistory()
    val work = rememberCoroutineScope()
    val field = rememberTextFieldState(text)
    val focus = remember { FocusRequester() }
    var inSource by rememberSaveable { mutableStateOf(source != null) }
    var pinned by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val onlyPinned = hasPins && pinned != false
    val close = { CompanionBridge.browseTyping = false }
    val search = { query: String ->
        if (query.isNotBlank()) {
            close()
            if (inSource) {
                onSearchSource(query.trim())
            } else {
                searchEverywhere(query.trim(), if (onlyPinned) SourceFilter.PinnedOnly else SourceFilter.All)
                // An open search has no hook that runs again
                work.launch { history.record(query) }
            }
        }
    }

    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler { close() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SearchField(
            state = field,
            hint = stringResource(
                if (inSource) MR.strings.action_search_hint else MR.strings.action_global_search_hint,
            ),
            focus = focus,
            height = 52.dp,
            onSearch = { search(field.text.toString()) },
        ) {
            IconButton(onClick = { close() }) {
                Icon(MaterialSymbols.Rounded.Close, stringResource(MR.strings.action_close))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (source != null) {
                FilterChip(inSource, onClick = { inSource = true }, label = { Text(source.name) })
            }
            if (hasPins) {
                FilterChip(
                    selected = !inSource && onlyPinned,
                    onClick = {
                        inSource = false
                        pinned = true
                    },
                    label = { Text(stringResource(MR.strings.pinned_sources)) },
                )
            }
            FilterChip(
                selected = !inSource && !onlyPinned,
                onClick = {
                    inSource = false
                    pinned = false
                },
                label = { Text(stringResource(MR.strings.all)) },
            )
        }
        if (searches.isNotEmpty()) RecentSearchChips(searches, onClick = search)
    }
}

@Composable
internal fun RecentSearchChips(searches: List<String>, onClick: (String) -> Unit) {
    val history = rememberSearchHistory()
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(MR.strings.browse_panel_searches),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
            )
            IconButton(onClick = history::clear) {
                Icon(MaterialSymbols.Rounded.Delete, stringResource(MR.strings.browse_panel_delete_searches))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            searches.forEach { search ->
                FilterChip(
                    selected = false,
                    onClick = { onClick(search) },
                    label = { Text(search, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(MaterialSymbols.Rounded.Schedule, null, Modifier.size(18.dp)) },
                )
            }
        }
    }
}

/** The global search of the main display: what is searched, where, and how much each source has found. */
@Composable
internal fun SearchPanel() {
    if (LocalWindowHalf.current != null) return BrowseBeside()
    val viewModel = CompanionBridge.globalSearch ?: return DefaultPanel()
    val library by metroViewModel<BrowsePanelViewModel>().titles.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        PanelBackdrop(library?.firstOrNull())
        if (CompanionBridge.browseTyping) {
            SearchEntry(source = null, text = viewModel.state.value.searchQuery.orEmpty())
        } else {
            SearchResults(viewModel)
        }
    }
}

@Composable
private fun SearchResults(viewModel: GlobalSearchViewModel) {
    val state by viewModel.state.collectAsState()
    val hasPins = rememberEnabledSources().orEmpty().any { Pin.Actual in it.pin }
    val close = { CompanionBridge.main?.navigator?.pop() }
    BackHandler { close() }

    BoxWithConstraints(Modifier.systemBarsPadding()) {
        val layout = BrowseLayout.of(maxWidth.value.toInt(), maxHeight.value.toInt(), inPane = false)
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = layout.edge.dp).padding(top = layout.top.dp),
            verticalArrangement = Arrangement.spacedBy(layout.gap.dp / 2),
        ) {
            SearchButton(
                text = state.searchQuery.orEmpty(),
                hint = stringResource(MR.strings.action_global_search_hint),
                height = layout.field.dp,
                onClear = { close() },
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasPins) {
                    FilterChip(
                        selected = state.sourceFilter == SourceFilter.PinnedOnly,
                        onClick = { viewModel.setSourceFilter(SourceFilter.PinnedOnly) },
                        label = { Text(stringResource(MR.strings.pinned_sources)) },
                    )
                }
                FilterChip(
                    selected = state.sourceFilter == SourceFilter.All,
                    onClick = { viewModel.setSourceFilter(SourceFilter.All) },
                    label = { Text(stringResource(MR.strings.all)) },
                )
                FilterChip(
                    selected = state.onlyShowHasResults,
                    onClick = viewModel::toggleFilterResults,
                    label = { Text(stringResource(MR.strings.has_results)) },
                )
            }
            if (state.progress < state.total) {
                LinearProgressIndicator({ state.progress.toFloat() / state.total }, Modifier.fillMaxWidth())
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.filteredItems.toList(), key = { (source, _) -> source.id }) { (source, result) ->
                    ResultRow(source.forIcon(), result, onClick = { CompanionBridge.showResults(source.id) })
                }
            }
        }
    }
}

@Composable
private fun ResultRow(source: Source, result: SearchItemResult, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .panelCard(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceIcon(source, Modifier.size(32.dp))
        Column(Modifier.weight(1f)) {
            Text(source.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = languageOf(source),
                maxLines = 1,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when (result) {
            SearchItemResult.Loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            is SearchItemResult.Error -> Text(
                text = stringResource(MR.strings.unknown_error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            is SearchItemResult.Success -> Text(
                text = if (result.isEmpty) {
                    stringResource(MR.strings.no_results_found)
                } else {
                    pluralStringResource(MR.plurals.browse_panel_results, result.result.size, result.result.size)
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
