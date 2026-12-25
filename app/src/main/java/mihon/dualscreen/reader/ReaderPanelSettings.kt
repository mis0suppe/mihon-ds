package mihon.dualscreen.reader

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import eu.kanade.presentation.reader.settings.ColorFilterPage
import eu.kanade.presentation.reader.settings.GeneralPage
import eu.kanade.presentation.reader.settings.ReadingModePage
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsViewModel
import mihon.app.di.appGraph
import mihon.dualscreen.companion.PanelSettings
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** The settings of the reader in the panel, so that the page above stays visible while they change it. */
@Composable
internal fun ReaderPanelSettings(activity: ReaderActivity, onBack: () -> Unit) {
    val viewModel = remember(activity) { activity.panelSettingsViewModel }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    PanelSettings(
        title = stringResource(MR.strings.action_settings),
        tabs = listOf(
            stringResource(MR.strings.pref_category_reading_mode),
            stringResource(MR.strings.pref_category_general),
            stringResource(MR.strings.custom_filter),
        ),
        selected = tab,
        onSelect = { tab = it },
        onBack = onBack,
    ) {
        // In a Presentation the context does not lead to the activity, which the row for the cutout asks for
        CompositionLocalProvider(LocalActivity provides activity) {
            when (tab) {
                0 -> ReadingModePage(viewModel)
                1 -> GeneralPage(viewModel)
                else -> ColorFilterPage(viewModel)
            }
        }
    }
}

/** The one of the dialog on the main display is local to the reader. */
private val ReaderActivity.panelSettingsViewModel: ReaderSettingsViewModel
    get() = ViewModelProvider(
        this,
        viewModelFactory {
            initializer {
                ReaderSettingsViewModel(
                    readerState = viewModel.state,
                    onChangeReadingMode = viewModel::setMangaReadingMode,
                    onChangeOrientation = viewModel::setMangaOrientationType,
                    preferences = appGraph.readerPreferences,
                )
            }
        },
    )[ReaderSettingsViewModel::class.java]
