package mihon.dualscreen.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import mihon.dualscreen.display.SecondaryDisplayManager
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph
import mihon.icons.custommaterialsymbols.CustomMaterialSymbols
import mihon.icons.custommaterialsymbols.rounded.DualScreen
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Hook for the More tab. Only there while a second display is connected. */
@Composable
fun DualScreenSwitch() {
    val context = LocalContext.current
    val state by rememberDisplayState(remember { context.dualScreenGraph.secondaryDisplayManager })
    if (state == SecondaryDisplayState.Missing) return

    val preference = remember { context.dualScreenGraph.dualScreenPreferences.enabled }
    val enabled by preference.collectAsState()
    SwitchPreferenceWidget(
        title = stringResource(MR.strings.pref_dual_screen_mode),
        subtitle = dualScreenModeSummary(state, enabled),
        icon = CustomMaterialSymbols.Rounded.DualScreen,
        checked = enabled,
        onCheckedChanged = preference::set,
    )
}

@Composable
internal fun rememberDisplayState(displays: SecondaryDisplayManager): State<SecondaryDisplayState> =
    displays.state.collectAsState(remember { displays.current })

@Composable
internal fun dualScreenModeSummary(state: SecondaryDisplayState, enabled: Boolean): String = stringResource(
    when {
        state != SecondaryDisplayState.Missing -> MR.strings.pref_dual_screen_mode_summary
        enabled -> MR.strings.pref_dual_screen_waiting
        else -> MR.strings.pref_dual_screen_not_connected
    },
)
