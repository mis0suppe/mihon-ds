package mihon.dualscreen.input.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

object SettingsReaderControlsScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.reader_controls

    @Composable
    override fun getPreferences(): List<Preference> {
        return listOf(
            Preference.PreferenceItem.CustomPreference(
                title = stringResource(MR.strings.reader_controls),
                content = {
                    val viewModel = metroViewModel<ReaderInputSettingsViewModel>()
                    Column {
                        ReaderInputSettingsPage(viewModel)
                    }
                },
            ),
        )
    }
}
