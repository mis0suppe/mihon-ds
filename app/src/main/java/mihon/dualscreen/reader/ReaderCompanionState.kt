package mihon.dualscreen.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph

/** What the reader's half shows. Shared by the half itself and the keys of the reader, for as long as it is open. */
internal class ReaderCompanionState : ViewModel() {

    /** The companion page instead of the controls, for paged viewers. */
    private var showsPage by mutableStateOf(false)

    /** The continuing strip instead of the controls, for the long strip. */
    private var showsStrip by mutableStateOf(true)

    var dimmed by mutableStateOf(false)

    /** Whether the second display shows what lies next to the main display instead of the controls. */
    fun continues(viewer: Viewer?): Boolean = when (viewer) {
        is PagerViewer -> showsPage
        is WebtoonViewer -> showsStrip
        else -> false
    }

    fun setContinues(viewer: Viewer?, continues: Boolean) {
        when (viewer) {
            is PagerViewer -> showsPage = continues
            is WebtoonViewer -> showsStrip = continues
        }
    }
}

internal val ReaderActivity.companionState: ReaderCompanionState
    get() = ViewModelProvider(
        this,
        viewModelFactory { initializer { ReaderCompanionState() } },
    )[ReaderCompanionState::class.java]

/** For the keys. Does nothing without a second display. */
internal fun ReaderActivity.toggleCompanionPage() {
    if (dualScreenGraph.secondaryDisplayManager.current !is SecondaryDisplayState.Active) return
    val viewer = viewModel.state.value.viewer
    companionState.run {
        setContinues(viewer, !continues(viewer))
        dimmed = false
    }
}
