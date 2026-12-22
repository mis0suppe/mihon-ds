package mihon.dualscreen.input

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.asContribution
import kotlinx.serialization.json.Json
import mihon.app.di.appGraph
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/** The keys are the ones of Mihon DS 0.1.x, so existing profiles are kept. */
@Inject
@SingleIn(AppScope::class)
class ReaderInputPreferences(
    preferenceStore: PreferenceStore,
    json: Json,
) {

    val profile: Preference<ReaderInputProfile> = preferenceStore.getObjectFromString(
        key = "reader_input_profile_v1",
        defaultValue = ReaderInputProfile(),
        serializer = { json.encodeToString(it) },
        deserializer = { ReaderInputProfileJson.decodeOrDefault(json, it) },
    )

    val holdScrollSpeedsLinked: Preference<Boolean> = preferenceStore.getBoolean(
        "webtoon_hold_scroll_speeds_linked",
        true,
    )

    val holdScrollForwardSpeed: Preference<Int> = preferenceStore.getInt("webtoon_hold_scroll_forward_speed", 100)

    val holdScrollBackwardSpeed: Preference<Int> = preferenceStore.getInt("webtoon_hold_scroll_backward_speed", 100)

    val secondaryDisplayScrollSensitivity: Preference<Int> = preferenceStore.getInt(
        "secondary_display_scroll_sensitivity",
        100,
    )

    companion object {
        const val HOLD_SCROLL_SPEED_MIN = 25
        const val HOLD_SCROLL_SPEED_MAX = 300
        const val SECONDARY_DISPLAY_SCROLL_SENSITIVITY_MIN = 50
        const val SECONDARY_DISPLAY_SCROLL_SENSITIVITY_MAX = 500
    }
}

/** Merged into AppGraph by Metro, so AppGraph.kt itself needs no edit. */
@ContributesTo(AppScope::class)
interface ReaderInputGraph {
    val readerInputPreferences: ReaderInputPreferences
}

val Context.readerInputPreferences: ReaderInputPreferences
    get() = appGraph.asContribution<ReaderInputGraph>().readerInputPreferences
