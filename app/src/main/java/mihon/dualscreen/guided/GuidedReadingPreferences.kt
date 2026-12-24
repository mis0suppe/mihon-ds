package mihon.dualscreen.guided

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.asContribution
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import mihon.app.di.appGraph
import mihon.dualscreen.spread.SpreadViewer
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum

/** The names are stored. */
enum class PanelBackdrop { OFF, DARKEN }

/** The keys are the ones of Mihon DS 0.1.x. */
@Inject
@SingleIn(AppScope::class)
class GuidedReadingPreferences(
    preferenceStore: PreferenceStore,
) {

    val enabled: Preference<Boolean> = preferenceStore.getBoolean("pref_panel_reading_paged", false)

    val focusMillis: Preference<Int> = preferenceStore.getInt("pref_panel_reading_transition_millis", 250)

    val backdrop: Preference<PanelBackdrop> = preferenceStore.getEnum(
        "pref_panel_reading_focus_effect",
        PanelBackdrop.DARKEN,
    )

    /** In percent. */
    val backdropStrength: Preference<Int> = preferenceStore.getInt("pref_panel_reading_focus_strength", 80)

    /** Whether the main display highlights the panel at all. */
    val highlight: Preference<Boolean> = preferenceStore.getBoolean("pref_panel_reading_primary_overlay", true)
}

/** Merged into AppGraph by Metro, so AppGraph.kt itself needs no edit. */
@ContributesTo(AppScope::class)
interface GuidedReadingGraph {
    val guidedReadingPreferences: GuidedReadingPreferences
}

val Context.guidedReadingPreferences: GuidedReadingPreferences
    get() = appGraph.asContribution<GuidedReadingGraph>().guidedReadingPreferences

/** Whether this viewer goes from panel to panel. */
val Viewer?.isGuided: Boolean
    get() = this is PagerViewer && this !is SpreadViewer && activity.guidedReadingPreferences.enabled.get()
