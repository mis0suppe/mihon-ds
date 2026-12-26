package mihon.dualscreen.display

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import androidx.core.content.getSystemService
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.asContribution
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import logcat.LogPriority
import mihon.app.di.appGraph
import mihon.dualscreen.DualScreenPreferences
import mihon.dualscreen.companion.SearchHistory
import tachiyomi.core.common.util.system.logcat

/** The one place that watches displays: selection, position, rotation and hot-plug. */
@Inject
@SingleIn(AppScope::class)
class SecondaryDisplayManager(
    private val context: Context,
    private val preferences: DualScreenPreferences,
) {

    private val displayManager = context.getSystemService<DisplayManager>()!!

    /**
     * Read directly, so that the first composition already knows the display. An activity that is recreated would
     * otherwise see it as missing for a moment and drop the companion's screens.
     */
    val current: SecondaryDisplayState
        get() = SecondaryDisplayResolver.resolve(
            displays = snapshots(),
            options = DualScreenOptions(
                enabled = preferences.enabled.get(),
                displayId = preferences.displayId.get(),
                arrangement = preferences.arrangement.get(),
                autoSide = preferences.autoSide.get(),
                flipped = preferences.flipped.get(),
            ),
        )

    val state: Flow<SecondaryDisplayState> = combine(
        displayChanges(),
        preferences.enabled.changes(),
        preferences.displayId.changes(),
        combine(preferences.arrangement.changes(), preferences.autoSide.changes()) { _, _ -> },
        preferences.flipped.changes(),
    ) { _, _, _, _, _ -> current }
        .distinctUntilChanged()

    /** Every display the user can choose from, whether dual screen mode is on or not. */
    val connectedNow: List<ConnectedDisplay>
        get() = displayManager.displays
            .filter { it.displayId != Display.DEFAULT_DISPLAY }
            .map { ConnectedDisplay(it.displayId, it.name) }

    val connected: Flow<List<ConnectedDisplay>> = displayChanges()
        .map { connectedNow }
        .distinctUntilChanged()

    /** Null when the display has disappeared since the state was read. */
    fun getDisplay(state: SecondaryDisplayState.Active): Display? = displayManager.getDisplay(state.displayId)

    private fun displayChanges(): Flow<Unit> = callbackFlow {
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = notifyChange()
            override fun onDisplayRemoved(displayId: Int) = notifyChange()
            override fun onDisplayChanged(displayId: Int) = notifyChange()

            private fun notifyChange() {
                trySend(Unit)
            }
        }
        displayManager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        send(Unit)
        awaitClose { displayManager.unregisterDisplayListener(listener) }
    }.conflate()

    /**
     * `Display.getRotation` answers with the process configuration, which belongs to the activity that was last on
     * top: with an activity on each display, one of the two gets the rotation of the other. A new window context always
     * has the values of its own display.
     */
    private fun rotationOf(display: Display): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return display.rotation
        return try {
            context.createDisplayContext(display)
                .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION, null)
                .display
                .rotation
        } catch (e: RuntimeException) {
            logcat(LogPriority.WARN, e) { "No window context for display ${display.displayId}" }
            display.rotation
        }
    }

    private fun snapshots(): List<DisplaySnapshot> = displayManager.displays.map { display ->
        DisplaySnapshot(
            id = display.displayId,
            // Slow, and of no use with one display
            rotation = lazy {
                when (rotationOf(display)) {
                    Surface.ROTATION_90 -> 90
                    Surface.ROTATION_180 -> 180
                    Surface.ROTATION_270 -> 270
                    else -> 0
                }
            },
            naturalLandscape = display.mode.run { physicalWidth > physicalHeight },
            presentation = display.flags and Display.FLAG_PRESENTATION != 0,
        )
    }
}

/** Merged into AppGraph by Metro, so AppGraph.kt itself needs no edit. */
@ContributesTo(AppScope::class)
interface DualScreenGraph {
    val dualScreenPreferences: DualScreenPreferences
    val secondaryDisplayManager: SecondaryDisplayManager
    val searchHistory: SearchHistory
}

val Context.dualScreenGraph: DualScreenGraph
    get() = appGraph.asContribution<DualScreenGraph>()
