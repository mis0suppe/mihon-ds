package mihon.dualscreen.reader

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import eu.kanade.presentation.reader.settings.ColorFilterPage
import eu.kanade.presentation.reader.settings.GeneralPage
import eu.kanade.presentation.reader.settings.ReadingModePage
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsViewModel
import mihon.app.di.appGraph
import mihon.dualscreen.companion.RoundButton
import mihon.dualscreen.companion.TextTabs
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/** The settings of the reader in the panel, so that the page above stays visible while they change it. */
@Composable
internal fun ReaderPanelSettings(activity: ReaderActivity, onBack: () -> Unit) {
    val viewModel = remember(activity) { activity.panelSettingsViewModel }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(vertical = 14.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(
                icon = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                label = stringResource(MR.strings.action_bar_up_description),
                onClick = onBack,
            )
            Text(stringResource(MR.strings.action_settings), style = MaterialTheme.typography.titleMedium)
        }
        TextTabs(
            titles = listOf(
                stringResource(MR.strings.pref_category_reading_mode),
                stringResource(MR.strings.pref_category_general),
                stringResource(MR.strings.custom_filter),
            ),
            selected = tab,
            onSelect = { tab = it },
            modifier = Modifier.padding(horizontal = 20.dp, vertical = MaterialTheme.padding.small),
        )
        // In a Presentation the context does not lead to the activity, which the row for the cutout asks for
        CompositionLocalProvider(LocalActivity provides activity) {
            key(tab) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    when (tab) {
                        0 -> ReadingModePage(viewModel)
                        1 -> GeneralPage(viewModel)
                        else -> ColorFilterPage(viewModel)
                    }
                }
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
