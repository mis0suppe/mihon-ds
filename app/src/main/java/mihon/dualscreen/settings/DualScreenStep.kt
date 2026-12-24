package mihon.dualscreen.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.more.onboarding.OnboardingStep
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * Hook for the onboarding, null without a second display. Decided once, because the onboarding remembers the number of
 * the current step: a display that comes or goes must not shift the steps.
 */
@Composable
internal fun rememberDualScreenStep(): OnboardingStep? {
    val context = LocalContext.current
    val hasSecondDisplay = rememberSaveable {
        context.dualScreenGraph.secondaryDisplayManager.current != SecondaryDisplayState.Missing
    }
    return remember { if (hasSecondDisplay) DualScreenStep() else null }
}

private class DualScreenStep : OnboardingStep {

    override val isComplete: Boolean = true

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val state by rememberDisplayState(remember { context.dualScreenGraph.secondaryDisplayManager })
        val preference = remember { context.dualScreenGraph.dualScreenPreferences.enabled }
        val enabled by preference.collectAsState()

        Column(Modifier.padding(vertical = MaterialTheme.padding.medium)) {
            Text(
                text = stringResource(MR.strings.onboarding_dual_screen_info, stringResource(MR.strings.app_name)),
                modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
            )
            SwitchPreferenceWidget(
                title = stringResource(MR.strings.pref_dual_screen_mode),
                // The text above already says what the mode does
                subtitle = dualScreenModeSummary(state, enabled).takeIf { state == SecondaryDisplayState.Missing },
                checked = enabled,
                onCheckedChanged = preference::set,
            )
            Text(
                text = stringResource(MR.strings.onboarding_dual_screen_later),
                modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
