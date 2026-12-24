package mihon.dualscreen.spread

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.VerticalPagerViewer
import mihon.dualscreen.guided.guidedReadingPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Two pages side by side, on the page of the dual screen settings. */
@Composable
internal fun spreadSettingsGroup(preferences: SpreadPreferences) = Preference.PreferenceGroup(
    title = stringResource(MR.strings.pref_category_side_by_side),
    preferenceItems = listOf(
        Preference.PreferenceItem.SwitchPreference(
            preference = preferences.onFold,
            title = stringResource(MR.strings.pref_side_by_side_on_fold),
            subtitle = stringResource(MR.strings.pref_side_by_side_on_fold_summary),
        ),
        Preference.PreferenceItem.SwitchPreference(
            preference = preferences.inWideWindows,
            title = stringResource(MR.strings.pref_side_by_side_wide),
            subtitle = stringResource(MR.strings.pref_side_by_side_wide_summary),
        ),
        Preference.PreferenceItem.SwitchPreference(
            preference = preferences.offsetFirstPage,
            title = stringResource(MR.strings.pref_side_by_side_offset),
            subtitle = stringResource(MR.strings.pref_side_by_side_offset_summary),
        ),
        Preference.PreferenceItem.SwitchPreference(
            preference = preferences.centerSinglePage,
            title = stringResource(MR.strings.pref_side_by_side_center),
            subtitle = stringResource(MR.strings.pref_side_by_side_center_summary),
        ),
        Preference.PreferenceItem.SwitchPreference(
            preference = preferences.measureGap,
            title = stringResource(MR.strings.pref_side_by_side_measure_gap),
            subtitle = stringResource(MR.strings.pref_side_by_side_measure_gap_summary),
        ),
        Preference.PreferenceItem.SliderPreference(
            preference = preferences.manualGap,
            // The hinges of both Surface Duo, 84 and 66 pixels, are among the steps
            valueRange = 0..SpreadPreferences.MANUAL_GAP_MAX step 2,
            title = stringResource(MR.strings.pref_side_by_side_manual_gap),
            subtitle = stringResource(MR.strings.pref_side_by_side_manual_gap_summary),
            valueText = { "$it px" },
        ),
    ),
)

/** Hook for the settings in the reader: what is likely to change from one manga to the next. */
@Composable
fun SpreadSettingsItems(viewer: Viewer?) {
    if (viewer is VerticalPagerViewer) return
    val context = LocalContext.current
    val preferences = remember { context.spreadPreferences }
    // With guided reading the same two switches divide the window for the panel and its map
    val isGuided by remember { context.guidedReadingPreferences.enabled }.collectAsState()
    HeadingItem(if (isGuided) MR.strings.pref_category_panel_and_map else MR.strings.pref_category_side_by_side)
    CheckboxItem(stringResource(MR.strings.pref_side_by_side_on_fold), preferences.onFold)
    CheckboxItem(stringResource(MR.strings.pref_side_by_side_wide), preferences.inWideWindows)
    if (!isGuided) CheckboxItem(stringResource(MR.strings.pref_side_by_side_offset), preferences.offsetFirstPage)
}
