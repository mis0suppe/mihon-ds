package mihon.dualscreen.track

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.asContribution
import mihon.app.di.appGraph
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

@Inject
@SingleIn(AppScope::class)
class TrackSyncPreferences(
    preferenceStore: PreferenceStore,
) {

    val syncProgressFromTrackers: Preference<Boolean> = preferenceStore.getBoolean(
        "pref_auto_sync_progress_from_trackers_key",
        false,
    )
}

/** Merged into AppGraph by Metro, so AppGraph.kt itself needs no edit. */
@ContributesTo(AppScope::class)
interface TrackSyncGraph {
    val trackSyncPreferences: TrackSyncPreferences
}

val Context.trackSyncPreferences: TrackSyncPreferences
    get() = appGraph.asContribution<TrackSyncGraph>().trackSyncPreferences
