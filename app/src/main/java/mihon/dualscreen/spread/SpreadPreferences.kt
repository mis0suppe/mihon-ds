package mihon.dualscreen.spread

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.asContribution
import mihon.app.di.appGraph
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/**
 * What the user chose, and nothing else: folding the device never changes these values. Except for [inWideWindows], the
 * keys are the ones of Mihon DS 0.1.x.
 */
@Inject
@SingleIn(AppScope::class)
class SpreadPreferences(
    preferenceStore: PreferenceStore,
) {

    val onFold: Preference<Boolean> = preferenceStore.getBoolean("auto_enable_book_mode", true)

    /** Not `side_by_side_mode`: 0.1.x switched that on by itself when the device was unfolded. */
    val inWideWindows: Preference<Boolean> = preferenceStore.getBoolean("two_pages_in_wide_windows", false)

    val offsetFirstPage: Preference<Boolean> = preferenceStore.getBoolean("side_by_side_page_offset", false)

    val centerSinglePage: Preference<Boolean> = preferenceStore.getBoolean("center_single_page", true)

    val measureGap: Preference<Boolean> = preferenceStore.getBoolean("auto_adjust_hinge_gap", true)

    val manualGap: Preference<Int> = preferenceStore.getInt("manual_hinge_gap", 0)

    companion object {
        const val MANUAL_GAP_MAX = 200
    }
}

/** Merged into AppGraph by Metro, so AppGraph.kt itself needs no edit. */
@ContributesTo(AppScope::class)
interface SpreadGraph {
    val spreadPreferences: SpreadPreferences
}

val Context.spreadPreferences: SpreadPreferences
    get() = appGraph.asContribution<SpreadGraph>().spreadPreferences
