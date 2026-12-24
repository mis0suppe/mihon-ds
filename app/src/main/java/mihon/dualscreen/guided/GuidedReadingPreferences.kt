package mihon.dualscreen.guided

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.asContribution
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import mihon.app.di.appGraph
import mihon.dualscreen.spread.SpreadViewer
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum

/** The names are stored. */
enum class PanelBackdrop {
    OFF,
    DARKEN,
    ;

    companion object {
        /** @param strength In percent. */
        internal fun alpha(isOn: Boolean, strength: Int): Int = if (isOn) 255 * strength.coerceIn(0, 100) / 100 else 0
    }
}

/** The keys are the ones of Mihon DS 0.1.x. */
@Inject
@SingleIn(AppScope::class)
class GuidedReadingPreferences(
    preferenceStore: PreferenceStore,
) {

    val enabled: Preference<Boolean> = preferenceStore.getBoolean("pref_panel_reading_paged", false)

    val focusMillis: Preference<Int> = preferenceStore.getInt("pref_panel_reading_transition_millis", 250)

    /** Whether everything around the panel is darker. */
    val darkens: Preference<Boolean> = DarkenSurroundings(
        highlight = preferenceStore.getBoolean("pref_panel_reading_primary_overlay", true),
        backdrop = preferenceStore.getEnum("pref_panel_reading_focus_effect", PanelBackdrop.DARKEN),
    )

    /** In percent. */
    val backdropStrength: Preference<Int> = preferenceStore.getInt("pref_panel_reading_focus_strength", 80)

    companion object {
        const val FOCUS_MILLIS_MAX = 1000
    }
}

/**
 * One switch for two values of 0.1.x. The old highlight also had an outline and a number. Without them either value
 * alone leaves the page as it is.
 */
internal class DarkenSurroundings(
    private val highlight: Preference<Boolean>,
    private val backdrop: Preference<PanelBackdrop>,
) : Preference<Boolean> {

    override fun key(): String = highlight.key()

    override fun get(): Boolean = darkens(highlight.get(), backdrop.get())

    override fun set(value: Boolean) {
        if (value) backdrop.set(PanelBackdrop.DARKEN)
        highlight.set(value)
    }

    override fun isSet(): Boolean = highlight.isSet() || backdrop.isSet()

    override fun delete() {
        highlight.delete()
        backdrop.delete()
    }

    override fun defaultValue(): Boolean = darkens(highlight.defaultValue(), backdrop.defaultValue())

    override fun changes(): Flow<Boolean> =
        combine(highlight.changes(), backdrop.changes(), ::darkens).distinctUntilChanged()

    override fun stateIn(scope: CoroutineScope): StateFlow<Boolean> =
        changes().stateIn(scope, SharingStarted.Eagerly, get())

    private fun darkens(isHighlighted: Boolean, kind: PanelBackdrop) = isHighlighted && kind != PanelBackdrop.OFF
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
