package mihon.dualscreen.companion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.updates.FilterSheet
import eu.kanade.tachiyomi.ui.updates.UpdatesSettingsViewModel
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** What the updates on the main display show, and the download queue. */
@Composable
internal fun UpdatesPanel() {
    val viewModel = metroViewModel<UpdatesSettingsViewModel>()
    var selected by rememberSaveable { mutableIntStateOf(0) }

    PanelHalves(
        first = {
            PanelTabs(
                titles = listOf(stringResource(MR.strings.action_filter), stringResource(MR.strings.categories)),
                selected = selected,
                onSelect = { selected = it },
            )
            if (selected == 0) FilterSheet(viewModel) else CategoryFilter(viewModel)
        },
        second = { DownloadsSection() },
    )
}

/** Unlike the one in the dialog, it stays open while categories and filters change elsewhere. */
@Composable
private fun CategoryFilter(viewModel: UpdatesSettingsViewModel) {
    val categories by remember(viewModel) { viewModel.getCategories.subscribe() }
        .collectAsStateWithLifecycle(emptyList())
    val included by viewModel.includedCategories.collectAsState()
    val excluded by viewModel.excludedCategories.collectAsState()

    categories.forEach { category ->
        TriStateItem(
            label = category.visualName,
            state = when (category.id) {
                in included -> TriState.ENABLED_IS
                in excluded -> TriState.ENABLED_NOT
                else -> TriState.DISABLED
            },
            onClick = { viewModel.cycleCategory(category) },
        )
    }
}
