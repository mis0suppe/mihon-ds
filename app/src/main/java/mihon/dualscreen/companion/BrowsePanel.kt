package mihon.dualscreen.companion

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.browse.SourceUiModel
import eu.kanade.presentation.browse.components.SourceIcon
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.browse.source.SourcesViewModel
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class BrowsePanelViewModel(preferences: SourcePreferences) : ViewModel() {

    val extensionUpdates = preferences.extensionUpdatesCount
}

/** Global search, the last used and pinned sources and pending extension updates. */
@Composable
internal fun BrowsePanel() {
    val sources by metroViewModel<SourcesViewModel>().state.collectAsStateWithLifecycle()
    val extensionUpdates by metroViewModel<BrowsePanelViewModel>().extensionUpdates.collectAsState()

    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState())) {
        GlobalSearch()
        Sources(sources.items, SourcesViewModel.LAST_USED_KEY, stringResource(MR.strings.last_used_source))
        Sources(sources.items, SourcesViewModel.PINNED_KEY, stringResource(MR.strings.pinned_sources))
        if (extensionUpdates > 0) {
            Header(stringResource(MR.strings.label_extensions))
            PanelRow(
                title = stringResource(MR.strings.ext_updates_pending),
                subtitle = extensionUpdates.toString(),
                onClick = BrowseTab::showExtension,
            )
        }
    }
}

@Composable
private fun GlobalSearch() {
    val navigator = LocalNavigator.currentOrThrow
    val focusManager = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        modifier = Modifier.fillMaxWidth().padding(MaterialTheme.padding.medium),
        placeholder = { Text(stringResource(MR.strings.action_global_search_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                if (query.isNotBlank()) {
                    focusManager.clearFocus()
                    navigator.push(GlobalSearchScreen(query.trim()))
                }
            },
        ),
    )
}

@Composable
private fun Sources(items: List<SourceUiModel>, group: String, title: String) {
    val sources = sourcesOfGroup(items, group)
    if (sources.isEmpty()) return
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current

    Header(title)
    sources.forEach { source ->
        PanelRow(
            title = source.name,
            subtitle = LocaleHelper.getSourceDisplayName(source.lang, context).takeIf { source.lang.isNotEmpty() },
            leading = { SourceIcon(source) },
            onClick = { navigator.push(BrowseSourceScreen(source.id, null)) },
        )
    }
}
