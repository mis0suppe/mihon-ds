package mihon.dualscreen.companion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.source.interactor.SetMigrateSorting
import eu.kanade.presentation.browse.components.ExtensionIcon
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionFilterScreen
import eu.kanade.tachiyomi.ui.browse.migration.manga.MigrateMangaScreen
import eu.kanade.tachiyomi.ui.browse.migration.sources.MigrateSourceViewModel
import eu.kanade.tachiyomi.util.system.copyToClipboard
import kotlinx.coroutines.flow.drop
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.automirroredrounded.Help
import mihon.icons.materialsymbols.automirroredrounded.Sort
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.KeyboardArrowRight
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.rounded.Storage
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
private fun PageHeader(title: String, buttons: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(
            icon = MaterialSymbols.AutoMirroredRounded.ArrowBack,
            label = stringResource(MR.strings.action_bar_up_description),
            onClick = { CompanionBridge.showBrowsePage(BrowsePages.SOURCES) },
        )
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleLarge,
        )
        buttons()
    }
}

/** The updates of the extensions at once, and what is in the title bar on a single display. */
@Composable
internal fun ExtensionsPanel() {
    BackToSources()
    val extensions = CompanionBridge.browse?.extensions ?: return DefaultPanel()
    val library by metroViewModel<BrowsePanelViewModel>().titles.collectAsStateWithLifecycle()
    val state by extensions.state.collectAsStateWithLifecycle()
    val query by extensions.searchQuery.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.currentOrThrow

    Box(Modifier.fillMaxSize()) {
        PanelBackdrop(library?.firstOrNull())
        BoxWithConstraints(Modifier.systemBarsPadding().imePadding()) {
            val layout = BrowseLayout.of(maxWidth.value.toInt(), maxHeight.value.toInt(), inPane = false)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = layout.edge.dp, vertical = layout.top.dp),
                verticalArrangement = Arrangement.spacedBy(layout.gap.dp),
            ) {
                if (query != null) {
                    ExtensionSearch(query.orEmpty(), onSearch = extensions::search)
                } else {
                    PageHeader(stringResource(MR.strings.label_extensions)) {
                        RoundButton(
                            icon = MaterialSymbols.Rounded.Search,
                            label = stringResource(MR.strings.action_search),
                            onClick = { extensions.search("") },
                        )
                        RoundButton(
                            icon = MaterialSymbols.Rounded.FilterList,
                            label = stringResource(MR.strings.action_filter),
                            onClick = { navigator.push(ExtensionFilterScreen()) },
                        )
                    }
                    // "Update all" of Mihon only reaches what the search leaves
                    val updates = remember(state.items) {
                        state.items.values.flatten()
                            .filter { (it.extension as? Extension.Installed)?.hasUpdate == true }
                            .distinctBy { it.extension.pkgName }
                    }
                    if (!state.isLoading) {
                        ExtensionUpdates(
                            updates = updates.map { it.extension },
                            running = updates.isNotEmpty() && updates.none {
                                it.installStep == InstallStep.Idle || it.installStep == InstallStep.Error
                            },
                            onUpdate = extensions::updateAllExtensions,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .panelCard(RoundedCornerShape(16.dp))
                        .clickable { navigator.push(ExtensionStoresScreen()) }
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(MaterialSymbols.Rounded.Storage, contentDescription = null)
                    Text(stringResource(MR.strings.extensionStores), Modifier.weight(1f))
                    Icon(MaterialSymbols.Rounded.KeyboardArrowRight, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun ExtensionSearch(query: String, onSearch: (String?) -> Unit) {
    val field = rememberTextFieldState(query)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.drop(1).collect { onSearch(it) } }
    BackHandler { onSearch(null) }
    SearchField(field, stringResource(MR.strings.action_search_hint), focus, height = 52.dp) {
        IconButton(onClick = { onSearch(null) }) {
            Icon(MaterialSymbols.Rounded.Close, stringResource(MR.strings.action_close))
        }
    }
}

@Composable
private fun ExtensionUpdates(updates: List<Extension>, running: Boolean, onUpdate: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().panelCard(RoundedCornerShape(20.dp)).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (updates.isEmpty()) {
            Icon(MaterialSymbols.Rounded.Check, contentDescription = null, Modifier.size(40.dp))
            Text(stringResource(MR.strings.update_check_no_new_updates), textAlign = TextAlign.Center)
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            updates.take(MOST_ICONS).forEach { ExtensionIcon(it, Modifier.size(52.dp)) }
        }
        Text(
            text = "${stringResource(MR.strings.ext_updates_pending)}: ${updates.size}",
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = updates.joinToString { it.name },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PrimaryButton(
            icon = MaterialSymbols.Rounded.Download,
            label = stringResource(MR.strings.ext_update_all),
            onClick = onUpdate,
            enabled = !running,
        )
    }
}

private const val MOST_ICONS = 4

/** Chooses the source whose titles the main display shows for a migration. */
@Composable
internal fun MigrationPanel() {
    BackToSources()
    val viewModel = metroViewModel<MigrateSourceViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val library by metroViewModel<BrowsePanelViewModel>().titles.collectAsStateWithLifecycle()
    val open = (CompanionBridge.shownOnMain as? MigrateMangaScreen)?.sourceId
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val titles = remember(library) { library.orEmpty().groupBy { it.source } }

    Box(Modifier.fillMaxSize()) {
        PanelBackdrop(titles[open]?.firstOrNull() ?: library?.firstOrNull())
        BoxWithConstraints(Modifier.systemBarsPadding()) {
            val layout = BrowseLayout.of(maxWidth.value.toInt(), maxHeight.value.toInt(), inPane = false)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = layout.top.dp),
                verticalArrangement = Arrangement.spacedBy(layout.gap.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = layout.edge.dp),
                    verticalArrangement = Arrangement.spacedBy(layout.gap.dp),
                ) {
                    PageHeader(stringResource(MR.strings.label_migration)) {
                        MigrationSorting(viewModel, state)
                        RoundButton(
                            icon = MaterialSymbols.AutoMirroredRounded.Help,
                            label = stringResource(MR.strings.migration_help_guide),
                            onClick = { uriHandler.openUri("https://mihon.app/docs/guides/source-migration") },
                        )
                    }
                    if (!state.isEmpty) {
                        Text(
                            text = stringResource(MR.strings.migration_selection_prompt),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (state.isEmpty && !state.isLoading) {
                    PanelMessage(stringResource(MR.strings.information_empty_library))
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = layout.edge.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.items, key = { (source, _) -> source.id }) { (source, count) ->
                        BrowseCard(
                            source = source,
                            subtitle = listOf(languageOf(source), count.toString())
                                .filter { it.isNotEmpty() }
                                .joinToString(" • "),
                            titles = titles[source.id].orEmpty().take(3),
                            layout = layout,
                            fills = state.items.size == 1,
                            selected = source.id == open,
                            onClick = {
                                val navigator = CompanionBridge.main?.navigator
                                val screen = MigrateMangaScreen(source.id)
                                when (open) {
                                    source.id -> Unit
                                    null -> navigator?.push(screen)
                                    else -> navigator?.replace(screen)
                                }
                            },
                            onLongClick = { context.copyToClipboard(source.id.toString(), source.id.toString()) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MigrationSorting(viewModel: MigrateSourceViewModel, state: MigrateSourceViewModel.State) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        RoundButton(
            icon = MaterialSymbols.AutoMirroredRounded.Sort,
            label = stringResource(MR.strings.action_sort),
            onClick = { open = true },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val item = @Composable { label: String, selected: Boolean, toggle: () -> Unit ->
                DropdownMenuItem(
                    text = { Text(label) },
                    trailingIcon = { if (selected) Icon(MaterialSymbols.Rounded.Check, contentDescription = null) },
                    onClick = { if (!selected) toggle() },
                )
            }
            val byName = state.sortingMode == SetMigrateSorting.Mode.ALPHABETICAL
            val ascending = state.sortingDirection == SetMigrateSorting.Direction.ASCENDING
            item(stringResource(MR.strings.action_sort_alpha), byName, viewModel::toggleSortingMode)
            item(stringResource(MR.strings.action_sort_count), !byName, viewModel::toggleSortingMode)
            item(stringResource(MR.strings.action_asc), ascending, viewModel::toggleSortingDirection)
            item(stringResource(MR.strings.action_desc), !ascending, viewModel::toggleSortingDirection)
        }
    }
}
