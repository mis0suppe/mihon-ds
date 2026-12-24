package mihon.dualscreen.settings

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.more.onboarding.OnboardingStep
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import mihon.dualscreen.companion.LocalCompanionTarget
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph
import mihon.dualscreen.window.windowLayout
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * Hook for the onboarding, null when the app has only one screen. Decided once, because the onboarding remembers the
 * number of the current step: a display that comes or goes must not shift the steps.
 */
@Composable
internal fun rememberDualScreenStep(): OnboardingStep? {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var kind by rememberSaveable { mutableStateOf<SecondScreen?>(null) }
    // The fold is known a moment after the start, when nobody has left the first step yet
    if (kind == null && LocalCompanionTarget.current.known) {
        kind = when {
            context.dualScreenGraph.secondaryDisplayManager.current != SecondaryDisplayState.Missing ->
                SecondScreen.DISPLAY
            activity?.windowLayout?.fold?.vertical == true -> SecondScreen.HALF
            else -> SecondScreen.NONE
        }
    }
    return remember(kind) {
        when (kind) {
            SecondScreen.DISPLAY -> DualScreenStep()
            SecondScreen.HALF -> TwoHalvesStep()
            else -> null
        }
    }
}

private enum class SecondScreen { NONE, DISPLAY, HALF }

private class TwoHalvesStep : OnboardingStep {

    override val isComplete: Boolean = true

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val preference = remember { context.dualScreenGraph.dualScreenPreferences.halvesOnFold }
        val enabled by preference.collectAsState()
        SecondScreenStep(
            info = stringResource(MR.strings.onboarding_two_halves_info, stringResource(MR.strings.app_name)),
            title = stringResource(MR.strings.pref_two_halves_on_fold),
            enabled = enabled,
            onChange = preference::set,
        )
    }
}

private class DualScreenStep : OnboardingStep {

    override val isComplete: Boolean = true

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val state by rememberDisplayState(remember { context.dualScreenGraph.secondaryDisplayManager })
        val preference = remember { context.dualScreenGraph.dualScreenPreferences.enabled }
        val enabled by preference.collectAsState()

        SecondScreenStep(
            info = stringResource(MR.strings.onboarding_dual_screen_info, stringResource(MR.strings.app_name)),
            title = stringResource(MR.strings.pref_dual_screen_mode),
            // The text above already says what the mode does
            subtitle = dualScreenModeSummary(state, enabled).takeIf { state == SecondaryDisplayState.Missing },
            enabled = enabled,
            onChange = preference::set,
        )
    }
}

@Composable
private fun SecondScreenStep(
    info: String,
    title: String,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Column(Modifier.padding(vertical = MaterialTheme.padding.medium)) {
        Text(
            text = info,
            modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
        )
        SwitchPreferenceWidget(
            title = title,
            subtitle = subtitle,
            checked = enabled,
            onCheckedChanged = onChange,
        )
        Text(
            text = stringResource(MR.strings.onboarding_dual_screen_later),
            modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
