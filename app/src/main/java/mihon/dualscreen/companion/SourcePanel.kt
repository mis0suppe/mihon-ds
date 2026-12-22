package mihon.dualscreen.companion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceViewModel
import eu.kanade.tachiyomi.ui.browse.source.browse.FilterItem
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/** The filters of the source that is open on the main display. The default panel if it has none. */
@Composable
internal fun SourcePanel() {
    val viewModel = CompanionBridge.source
    if (viewModel == null) {
        DefaultPanel()
    } else {
        SourceFilters(viewModel)
    }
}

@Composable
private fun SourceFilters(viewModel: BrowseSourceViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val filters = state.filters
    if (filters.isEmpty()) {
        DefaultPanel()
        return
    }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Header(state.source?.name.orEmpty())
        LazyColumn(Modifier.weight(1f)) {
            items(filters) { filter ->
                FilterItem(filter, onUpdate = { viewModel.setFilters(filters) })
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(MaterialTheme.padding.small),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        ) {
            OutlinedButton(onClick = viewModel::resetFilters, modifier = Modifier.weight(1f)) {
                Text(stringResource(MR.strings.action_reset))
            }
            Button(onClick = { viewModel.search(filters = filters) }, modifier = Modifier.weight(1f)) {
                Text(stringResource(MR.strings.action_filter))
            }
        }
    }
}
