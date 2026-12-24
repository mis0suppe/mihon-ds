package mihon.dualscreen.spread

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.merge
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph
import mihon.dualscreen.guided.guidedReadingPreferences
import mihon.dualscreen.window.windowBounds
import mihon.dualscreen.window.windowLayout
import mihon.dualscreen.window.windowLayouts

/** Which pages are wide. A viewer cannot know it when it is created, and it keeps the pairs the same after folding. */
internal class SpreadWindow : ViewModel() {
    val widePages = mutableSetOf<ReaderPage>()
}

internal val ReaderActivity.spreadWindow: SpreadWindow
    get() = ViewModelProvider(
        this,
        viewModelFactory { initializer { SpreadWindow() } },
    )[SpreadWindow::class.java]

/** What lies between two pages in the window as it is now, or null for a single page. */
internal val ReaderActivity.spreadGap: SpreadGap?
    // Guided reading shows one page and its map
    get() = if (guidedReadingPreferences.enabled.get()) null else windowGap

/** What lies between the two halves of the window as it is now, or null when it is not divided. */
internal val ReaderActivity.windowGap: SpreadGap?
    get() {
        val preferences = spreadPreferences
        val window = windowBounds
        return SpreadGapRules.gap(
            width = window.width,
            height = window.height,
            fold = windowLayout?.fold,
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
internal fun ReaderActivity.spreadGapChanges(): Flow<Any> {
    val preferences = spreadPreferences
    return merge(
        windowLayouts(),
        preferences.onFold.changes(),
        preferences.inWideWindows.changes(),
        preferences.measureGap.changes(),
        preferences.manualGap.changes(),
        guidedReadingPreferences.enabled.changes(),
        dualScreenGraph.secondaryDisplayManager.state,
    )
}
