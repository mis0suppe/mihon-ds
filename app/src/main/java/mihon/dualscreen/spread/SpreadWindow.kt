package mihon.dualscreen.spread

import android.graphics.Rect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import androidx.window.layout.WindowMetricsCalculator
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph

/**
 * What a viewer cannot know when it is created: the fold of the window and which pages are wide. The fold arrives a moment after the activity has started, so the last one is kept for an
 * activity that is recreated with the same window. The wide pages keep the pairs the same after folding and unfolding.
 */
internal class SpreadWindow : ViewModel() {

    private var window: Rect? = null
    private var fold: WindowFold? = null

    val widePages = mutableSetOf<ReaderPage>()

    fun foldIn(window: Rect): WindowFold? = fold.takeIf { this.window == window }

    fun update(window: Rect, info: WindowLayoutInfo) {
        this.window = window
        fold = info.displayFeatures.firstNotNullOfOrNull { it as? FoldingFeature }?.let {
            WindowFold(it.bounds.left, it.bounds.right, it.orientation == FoldingFeature.Orientation.VERTICAL)
        }
    }
}

internal val ReaderActivity.spreadWindow: SpreadWindow
    get() = ViewModelProvider(
        this,
        viewModelFactory { initializer { SpreadWindow() } },
    )[SpreadWindow::class.java]

private val ReaderActivity.windowBounds: Rect
    get() = WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(this).bounds

/** What lies between two pages in the window as it is now, or null for a single page. */
internal val ReaderActivity.spreadGap: SpreadGap?
    get() {
        val preferences = spreadPreferences
        val window = windowBounds
        return SpreadGapRules.gap(
            width = window.width(),
            height = window.height(),
            fold = spreadWindow.foldIn(window),
            options = SpreadOptions(
                onFold = preferences.onFold.get(),
                inWideWindows = preferences.inWideWindows.get(),
                measureGap = preferences.measureGap.get(),
                manualGap = preferences.manualGap.get(),
            ),
            secondDisplayActive = dualScreenGraph.secondaryDisplayManager.current is SecondaryDisplayState.Active,
        )
    }

/** Whenever the window may need more or fewer pages. */
internal fun ReaderActivity.spreadGapChanges(): Flow<SpreadGap?> {
    val preferences = spreadPreferences
    return merge(
        WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this)
            .onEach { spreadWindow.update(windowBounds, it) },
        preferences.onFold.changes(),
        preferences.inWideWindows.changes(),
        preferences.measureGap.changes(),
        preferences.manualGap.changes(),
        dualScreenGraph.secondaryDisplayManager.state,
    ).map { spreadGap }
}
