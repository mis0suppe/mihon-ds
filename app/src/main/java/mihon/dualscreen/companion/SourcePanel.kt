package mihon.dualscreen.companion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.browse.extension.details.SourcePreferencesScreen
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceViewModel
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceViewModel.Listing
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.MoreVert
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.source.interactor.GetRemoteManga
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.StubSource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.LocalSource
import tachiyomi.source.local.isLocal
import eu.kanade.tachiyomi.source.Source as OpenSource

/** What can be done with the source that is open on the main display, which only shows its titles. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SourcePanel() {
    val viewModel = CompanionBridge.source ?: return DefaultPanel()
    val state by viewModel.state.collectAsState()
    val source = state.source
    val inPane = LocalWindowHalf.current != null
    val library by metroViewModel<BrowsePanelViewModel>().titles.collectAsStateWithLifecycle()
    if (inPane && (source == null || source is StubSource)) return DefaultPanel()

    Box(Modifier.fillMaxSize()) {
        PanelBackdrop(library?.firstOrNull { it.source == source?.id } ?: library?.firstOrNull())
        if (!inPane && CompanionBridge.browseTyping && source != null && source !is StubSource) {
            SearchEntry(source.forIcon(), state.listing.typed()) { viewModel.search(it) }
            return@Box
        }
        BoxWithConstraints(Modifier.systemBarsPadding().imePadding()) {
            val layout = BrowseLayout.of(maxWidth.value.toInt(), maxHeight.value.toInt(), inPane)
            var inFilters by remember { mutableStateOf(false) }
            val isFieldAlone =
                inFilters && WindowInsets.isImeVisible && BrowseLayout.isFieldAlone(maxHeight.value.toInt())
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = layout.edge.dp).padding(top = layout.top.dp),
                verticalArrangement = Arrangement.spacedBy(layout.gap.dp / 2),
            ) {
                if (!inPane) {
                    val back = { CompanionBridge.main?.navigator?.pop() }
                    BackHandler { back() }
                    if (!isFieldAlone) SourceHeader(viewModel, state, layout, onBack = { back() })
                }
                if (source != null && source !is StubSource) {
                    SourceFilters(
                        viewModel = viewModel,
                        state = state,
                        source = source,
                        layout = layout,
                        library = library.orEmpty(),
                        showsBar = !isFieldAlone,
                        modifier = Modifier.weight(1f).onFocusChanged { inFilters = it.hasFocus },
                    )
                }
            }
        }
    }
}

/** What the user searches for, empty while the list shows something else. */
private fun Listing.typed(): String = (this as? Listing.Search)?.query.orEmpty()

@Composable
private fun SourceHeader(
    viewModel: BrowseSourceViewModel,
    state: BrowseSourceViewModel.State,
    layout: BrowseLayout,
    onBack: () -> Unit,
) {
    val source = state.source
    val working = source != null && source !is StubSource
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(
            icon = MaterialSymbols.AutoMirroredRounded.ArrowBack,
            label = stringResource(MR.strings.action_bar_up_description),
            onClick = onBack,
        )
        if (!working) {
            Text(
                text = source?.let { BrowseSources.nameOf(it.forIcon()) }.orEmpty(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleLarge,
            )
            return@Row
        }
        SearchButton(
            text = state.listing.typed(),
            hint = stringResource(MR.strings.action_search_hint),
            height = layout.field.dp,
            modifier = Modifier.weight(1f),
            onClear = {
                // The filters stay as they are
                val applied = FilterParts.chosen(state.listing.filters, startOf(source))
                if (applied.isEmpty()) viewModel.setListing(Listing.Popular) else viewModel.search(query = "")
            }.takeIf { state.listing.typed().isNotEmpty() },
        )
        SourceMenu(viewModel, source)
    }
    if (!working) return
    val sources = rememberEnabledSources().orEmpty()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextTabs(
            titles = listOfNotNull(
                stringResource(MR.strings.popular),
                stringResource(MR.strings.latest).takeIf { source.supportsLatest },
            ),
            selected = when (state.listing) {
                Listing.Popular -> 0
                Listing.Latest -> 1
                is Listing.Search -> null
            },
            onSelect = {
                // As in Mihon
                viewModel.resetFilters()
                viewModel.setListing(if (it == 0) Listing.Popular else Listing.Latest)
            },
            modifier = Modifier.widthIn(max = layout.tabsWidth.dp),
        )
        SourceMenuButton(
            source = sources.find { it.id == source.id } ?: source.forIcon(),
            sources = remember(sources) { sources.sortedBy { Pin.Actual !in it.pin } },
            onChoose = {
                CompanionBridge.main?.navigator?.replace(BrowseSourceScreen(it.id, GetRemoteManga.QUERY_POPULAR))
            },
            modifier = Modifier.weight(1f),
        )
    }
}

private fun startOf(source: OpenSource) = FilterParts.states(source.getFilterList())

/** The rest of the title bar that a source has on a single display. */
@Composable
private fun SourceMenu(viewModel: BrowseSourceViewModel, source: OpenSource) {
    val navigator = LocalNavigator.currentOrThrow
    val uriHandler = LocalUriHandler.current
    var open by remember { mutableStateOf(false) }
    val close = { open = false }
    Box {
        RoundButton(
            icon = MaterialSymbols.Rounded.MoreVert,
            label = stringResource(MR.strings.action_menu_overflow_description),
            onClick = { open = true },
        )
        DropdownMenu(expanded = open, onDismissRequest = close) {
            Text(
                text = stringResource(MR.strings.action_display_mode),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            listOf(
                LibraryDisplayMode.ComfortableGrid to MR.strings.action_display_comfortable_grid,
                LibraryDisplayMode.CompactGrid to MR.strings.action_display_grid,
                LibraryDisplayMode.List to MR.strings.action_display_list,
            ).forEach { (mode, label) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    trailingIcon = {
                        val selected = viewModel.displayMode == mode
                        if (selected) Icon(MaterialSymbols.Rounded.Check, contentDescription = null)
                    },
                    onClick = {
                        viewModel.displayMode = mode
                        close()
                    },
                )
            }
            if (source.isLocal() || source is HttpSource || source is ConfigurableSource) HorizontalDivider()
            if (source.isLocal()) {
                DropdownMenuItem(
                    text = { Text(stringResource(MR.strings.label_help)) },
                    onClick = {
                        close()
                        uriHandler.openUri(LocalSource.HELP_URL)
                    },
                )
            }
            if (source is HttpSource) {
                DropdownMenuItem(
                    text = { Text(stringResource(MR.strings.action_open_in_web_view)) },
                    onClick = {
                        close()
                        CompanionBridge.main?.navigator?.push(
                            WebViewScreen(source.getHomeUrl(), initialTitle = source.name, sourceId = source.id),
                        )
                    },
                )
            }
            if (source is ConfigurableSource) {
                DropdownMenuItem(
                    text = { Text(stringResource(MR.strings.action_settings)) },
                    onClick = {
                        close()
                        navigator.push(SourcePreferencesScreen(source.id))
                    },
                )
            }
        }
    }
}

@Composable
private fun SourceFilters(
    viewModel: BrowseSourceViewModel,
    state: BrowseSourceViewModel.State,
    source: OpenSource,
    layout: BrowseLayout,
    library: List<tachiyomi.domain.manga.model.Manga>,
    showsBar: Boolean,
    modifier: Modifier = Modifier,
) {
    val filters = state.filters
    // The list loads its next page with its filters, so that a choice here must not reach them yet
    LaunchedEffect(filters, state.listing) {
        if (filters.isEmpty() || state.listing.filters !== filters) return@LaunchedEffect
        val own = source.getFilterList()
        if (FilterParts.copyStates(from = filters, to = own)) viewModel.setFilters(own)
    }

    if (filters.isEmpty()) {
        val genres = remember(library) { BrowseSources.genres(library) }
        if (genres.isEmpty()) {
            Box(modifier)
            return
        }
        Column(
            modifier = modifier.verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(MR.strings.browse_panel_genres), style = MaterialTheme.typography.titleMedium)
            GenreGrid(genres, layout, onClick = viewModel::searchGenre)
        }
        return
    }

    val start = remember(source) { startOf(source) }
    val chosen = FilterParts.chosen(filters, start)
    val applied = FilterParts.chosen(state.listing.filters, start)
    val update = { viewModel.setFilters(filters) }
    val apply = { viewModel.search(filters = filters) }
    Column(modifier) {
        FilterList(filters, update, onDone = apply, Modifier.weight(1f))
        if (showsBar && (chosen.isNotEmpty() || applied.isNotEmpty())) {
            FilterBar(
                chosen = chosen,
                // Without a change the list already shows it
                canApply = FilterParts.states(filters) != FilterParts.states(state.listing.filters).ifEmpty { start },
                isLow = layout.field < 52,
                onUndo = {
                    FilterParts.undo(it)
                    update()
                },
                onReset = {
                    viewModel.resetFilters()
                    when {
                        applied.isEmpty() -> Unit
                        state.listing.typed().isEmpty() -> viewModel.setListing(Listing.Popular)
                        else -> viewModel.search(filters = source.getFilterList())
                    }
                },
                onApply = apply,
            )
        }
    }
}
