package mihon.dualscreen.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import mihon.dualscreen.DualScreenPreferences
import mihon.dualscreen.display.ArrangementSetting
import mihon.dualscreen.display.AutoSide
import mihon.dualscreen.display.DisplayArrangement
import mihon.dualscreen.display.DisplayChoice
import mihon.dualscreen.display.DisplayChoices
import mihon.dualscreen.display.SecondaryDisplayManager
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph
import mihon.dualscreen.guided.guidedReadingPreferences
import mihon.dualscreen.guided.guidedReadingSettingsGroup
import mihon.dualscreen.input.ReaderInputPreferences
import mihon.dualscreen.input.readerInputPreferences
import mihon.dualscreen.spread.spreadPreferences
import mihon.dualscreen.spread.spreadSettingsGroup
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import java.text.NumberFormat

/**
 * Nothing is hidden while dual screen mode is off, because the settings search skips hidden rows. The connected
 * displays only decide what is shown here, they never change a preference.
 */
object SettingsDualScreenScreen : SearchableSettings {

    private fun readResolve(): Any = SettingsDualScreenScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.label_dual_screen

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val preferences = remember { context.dualScreenGraph.dualScreenPreferences }
        val displays = remember { context.dualScreenGraph.secondaryDisplayManager }
        val inputPreferences = remember { context.readerInputPreferences }

        val spreadPreferences = remember { context.spreadPreferences }
        val guidedReadingPreferences = remember { context.guidedReadingPreferences }

        return listOf(
            secondDisplayGroup(preferences, displays),
            readerGroup(inputPreferences),
            halvesGroup(preferences),
            spreadSettingsGroup(spreadPreferences),
            guidedReadingSettingsGroup(guidedReadingPreferences),
        )
    }

    @Composable
    private fun secondDisplayGroup(
        preferences: DualScreenPreferences,
        displays: SecondaryDisplayManager,
    ): Preference.PreferenceGroup {
        val state by rememberDisplayState(displays)
        val enabled by preferences.enabled.collectAsState()
        val setting by preferences.arrangement.collectAsState()
        val connected by displays.connected.collectAsState(remember { displays.connectedNow })
        val displayId by preferences.displayId.collectAsState()
        val choices = DisplayChoices.of(connected, displayId).associate { it.id to it.label() }
        val arrangement = (state as? SecondaryDisplayState.Active)?.arrangement?.label()

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_second_display),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.enabled,
                    title = stringResource(MR.strings.pref_dual_screen_mode),
                    subtitle = dualScreenModeSummary(state, enabled),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = preferences.arrangement,
                    entries = ArrangementSetting.entries.associateWith {
                        it.fixed?.label() ?: stringResource(MR.strings.label_auto)
                    },
                    title = stringResource(MR.strings.pref_second_display_position),
                    subtitleProvider = { value, entries ->
                        // What the app made of the way the device is held
                        val detected = arrangement?.takeIf { value == ArrangementSetting.AUTO }
                        listOfNotNull(entries[value], detected?.let { "($it)" }).joinToString(" ")
                    },
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.pref_upper_display_ask),
                    subtitle = stringResource(MR.strings.pref_upper_display_ask_summary),
                    visible = state is SecondaryDisplayState.Active && setting == ArrangementSetting.AUTO,
                    onClick = { preferences.autoSide.set(AutoSide.NOT_ASKED) },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = preferences.flipped,
                    title = stringResource(MR.strings.pref_second_display_flipped),
                    subtitle = stringResource(MR.strings.pref_second_display_flipped_summary),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = preferences.displayId,
                    entries = choices,
                    title = stringResource(MR.strings.pref_second_display_id),
                    visible = choices.isNotEmpty(),
                ),
                Preference.PreferenceItem.InfoPreference(
                    stringResource(MR.strings.pref_second_display_position_info),
                ),
            ),
        )
    }

    @Composable
    private fun halvesGroup(preferences: DualScreenPreferences) = Preference.PreferenceGroup(
        title = stringResource(MR.strings.pref_category_two_halves),
        preferenceItems = listOf(
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.halvesOnFold,
                title = stringResource(MR.strings.pref_two_halves_on_fold),
                subtitle = stringResource(MR.strings.pref_two_halves_on_fold_summary),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.halvesInWideWindows,
                title = stringResource(MR.strings.pref_two_halves_wide),
                subtitle = stringResource(MR.strings.pref_two_halves_wide_summary),
            ),
        ),
    )

    @Composable
    private fun readerGroup(preferences: ReaderInputPreferences): Preference.PreferenceGroup {
        val numberFormat = remember { NumberFormat.getPercentInstance() }
        val slowest = ReaderInputPreferences.SECONDARY_DISPLAY_SCROLL_SENSITIVITY_MIN
        val fastest = ReaderInputPreferences.SECONDARY_DISPLAY_SCROLL_SENSITIVITY_MAX
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_reader),
            preferenceItems = listOf(
                Preference.PreferenceItem.SliderPreference(
                    preference = preferences.secondaryDisplayScrollSensitivity,
                    valueRange = slowest..fastest step 25,
                    title = stringResource(MR.strings.pref_touchpad_scroll_speed),
                    subtitle = stringResource(MR.strings.pref_touchpad_scroll_speed_summary),
                    valueText = { numberFormat.format(it / 100f) },
                ),
            ),
        )
    }
}

@Composable
private fun DisplayChoice.label(): String = when (this) {
    DisplayChoice.Automatic -> stringResource(MR.strings.label_auto)
    is DisplayChoice.Connected -> label
    is DisplayChoice.Disconnected -> stringResource(MR.strings.second_display_disconnected, id)
}

@Composable
private fun DisplayArrangement.label(): String = stringResource(
    when (this) {
        DisplayArrangement.BELOW -> MR.strings.second_display_below
        DisplayArrangement.RIGHT -> MR.strings.nav_zone_right
        DisplayArrangement.LEFT -> MR.strings.nav_zone_left
        DisplayArrangement.ABOVE -> MR.strings.second_display_above
    },
)
