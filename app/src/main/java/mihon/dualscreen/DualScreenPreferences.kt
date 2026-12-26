package mihon.dualscreen

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import mihon.dualscreen.display.ArrangementSetting
import mihon.dualscreen.display.AutoSide
import mihon.dualscreen.display.DualScreenOptions
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum

/**
 * What the user chose, and nothing else: a display that disappears never changes these values. Except for
 * [arrangement] and [autoSide], the keys are the ones of Mihon DS 0.1.x.
 */
@Inject
@SingleIn(AppScope::class)
class DualScreenPreferences(
    preferenceStore: PreferenceStore,
) {

    val enabled: Preference<Boolean> = preferenceStore.getBoolean(
        Preference.appStateKey("enable_dual_screen_mode"),
        false,
    )

    val displayId: Preference<Int> = preferenceStore.getInt(
        Preference.appStateKey("secondary_display_id"),
        DualScreenOptions.AUTO_DISPLAY_ID,
    )

    val arrangement: Preference<ArrangementSetting> = preferenceStore.getEnum(
        Preference.appStateKey("secondary_display_arrangement"),
        ArrangementSetting.AUTO,
    )

    val autoSide: Preference<AutoSide> = preferenceStore.getEnum(
        Preference.appStateKey("secondary_display_auto_side"),
        AutoSide.NOT_ASKED,
    )

    val flipped: Preference<Boolean> = preferenceStore.getBoolean(
        Preference.appStateKey("swap_presentation_rotation"),
        false,
    )

    /** Whether the downloads in the panels are only a ring. */
    val downloadsCollapsed: Preference<Boolean> = preferenceStore.getBoolean(
        Preference.appStateKey("companion_downloads_collapsed"),
        false,
    )

    /** One per line, the newest first. */
    val recentSearches: Preference<String> = preferenceStore.getString(
        Preference.appStateKey("companion_recent_searches"),
        "",
    )

    val halvesOnFold: Preference<Boolean> = preferenceStore.getBoolean("two_halves_on_fold", true)

    /** Off, because upstream has a layout of its own for tablets. */
    val halvesInWideWindows: Preference<Boolean> = preferenceStore.getBoolean("two_halves_in_wide_windows", false)
}
