package mihon.dualscreen.companion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import mihon.dualscreen.display.AutoSide
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.UpperDisplayQuestion
import mihon.dualscreen.display.dualScreenGraph
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * Asks on both displays at once which one is on top, and covers the app until one of them is tapped.
 *
 * @param onMain Whether this is the main display.
 */
@Composable
internal fun UpperDisplayPrompt(state: SecondaryDisplayState, onMain: Boolean) {
    val context = LocalContext.current
    val preferences = remember { context.dualScreenGraph.dualScreenPreferences }
    val setting by preferences.arrangement.collectAsState()
    val side by preferences.autoSide.collectAsState()
    // Without the companion there is nothing to tap on the other display
    if (CompanionBridge.companion?.place !is CompanionPlace.OnDisplay) return
    if (state !is SecondaryDisplayState.Active || !UpperDisplayQuestion.isOpen(state, setting, side)) return

    val skip = { preferences.autoSide.set(AutoSide.AS_ASSUMED) }
    BackHandler(onBack = skip)
    Surface(
        Modifier
            .fillMaxSize()
            .clickable(role = Role.Button) {
                preferences.autoSide.set(UpperDisplayQuestion.answer(state.arrangement, mainIsUpper = onMain))
            },
    ) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(MaterialTheme.padding.large),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(
                    if (onMain) MR.strings.upper_display_main else MR.strings.pref_category_second_display,
                ),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(MR.strings.upper_display_title),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = stringResource(MR.strings.upper_display_info),
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = skip) {
                Text(stringResource(MR.strings.upper_display_neither))
            }
        }
    }
}
