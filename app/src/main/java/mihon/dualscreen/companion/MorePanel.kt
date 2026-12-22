package mihon.dualscreen.companion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.stats.StatsScreen
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class MorePanelViewModel(preferences: BasePreferences) : ViewModel() {

    val incognitoMode = preferences.incognitoMode
}

/** Reading statistics and downloads, with the ways to more of both. */
@Composable
internal fun MorePanel() {
    val viewModel = metroViewModel<MorePanelViewModel>()
    val incognito by viewModel.incognitoMode.collectAsState()
    val navigator = LocalNavigator.currentOrThrow

    PanelHalves(
        first = {
            if (incognito) {
                PanelRow(
                    title = stringResource(MR.strings.pref_incognito_mode),
                    subtitle = stringResource(MR.strings.pref_incognito_mode_summary),
                    onClick = { viewModel.incognitoMode.set(false) },
                )
            }
            Header(stringResource(MR.strings.label_recent_manga))
            ReadingStatsRow()
            PanelRow(stringResource(MR.strings.label_stats), onClick = { navigator.push(StatsScreen()) })
            PanelRow(
                title = stringResource(MR.strings.label_data_storage),
                onClick = { navigator.push(SettingsScreen(SettingsScreen.Destination.DataAndStorage)) },
            )
        },
        second = { DownloadsSection() },
    )
}
