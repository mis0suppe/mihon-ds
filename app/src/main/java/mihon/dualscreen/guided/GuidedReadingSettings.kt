package mihon.dualscreen.guided

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.more.settings.Preference
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import java.text.NumberFormat

/** Guided reading, on the page of the dual screen settings. */
@Composable
internal fun guidedReadingSettingsGroup(preferences: GuidedReadingPreferences): Preference.PreferenceGroup {
    val numberFormat = remember { NumberFormat.getPercentInstance() }
    return Preference.PreferenceGroup(
        title = stringResource(MR.strings.pref_guided_reading),
        preferenceItems = listOf(
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.enabled,
                title = stringResource(MR.strings.pref_guided_reading),
                subtitle = stringResource(MR.strings.pref_guided_reading_summary),
            ),
            Preference.PreferenceItem.SliderPreference(
                preference = preferences.focusMillis,
                valueRange = 0..GuidedReadingPreferences.FOCUS_MILLIS_MAX step 50,
                title = stringResource(MR.strings.pref_guided_reading_duration),
                subtitle = stringResource(MR.strings.pref_guided_reading_only_summary),
                valueText = { if (it == 0) stringResource(MR.strings.pref_guided_reading_instant) else "$it ms" },
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.darkens,
                title = stringResource(MR.strings.pref_guided_reading_darken),
                subtitle = stringResource(MR.strings.pref_guided_reading_only_summary),
            ),
            Preference.PreferenceItem.SliderPreference(
                preference = preferences.backdropStrength,
                valueRange = 0..100 step 5,
                title = stringResource(MR.strings.pref_guided_reading_strength),
                subtitle = stringResource(MR.strings.pref_guided_reading_strength_summary),
                valueText = { numberFormat.format(it / 100f) },
            ),
        ),
    )
}

/** Hook for the settings in the reader, for the paged modes. */
@Composable
fun GuidedReadingSettingsItems() {
    val context = LocalContext.current
    val preferences = remember { context.guidedReadingPreferences }
    val enabled by preferences.enabled.collectAsState()
    HeadingItem(MR.strings.pref_guided_reading)
    CheckboxItem(stringResource(MR.strings.pref_guided_reading), preferences.enabled)
    if (enabled) CheckboxItem(stringResource(MR.strings.pref_guided_reading_darken), preferences.darkens)
}
