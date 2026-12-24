package mihon.dualscreen.window

import android.app.Activity
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowMetricsCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Shared by the activities, so that the reader knows the fold the app was opened on. Only for the main thread. */
private val memory = FoldMemory()

internal val Activity.windowBounds: WindowBounds
    get() = WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(this).bounds
        .run { WindowBounds(left, top, right, bottom) }

/** Null until [windowLayouts] has seen a window like this one. */
internal val Activity.windowLayout: WindowLayout?
    get() = memory[windowBounds]

/** Emits when the device is folded or unfolded, the first time a moment after the activity has started. */
internal fun Activity.windowLayouts(): Flow<WindowLayout> = WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this)
    .map { info ->
        val feature = info.displayFeatures.firstNotNullOfOrNull { it as? FoldingFeature }
        val fold = feature?.let {
            WindowFold(it.bounds.left, it.bounds.right, it.orientation == FoldingFeature.Orientation.VERTICAL)
        }
        WindowLayout(fold).also { memory[windowBounds] = it }
    }
