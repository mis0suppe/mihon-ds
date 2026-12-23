package mihon.dualscreen.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph

/** What the reader's half shows. Shared by the half itself and the keys of the reader, for as long as it is open. */
internal class ReaderCompanionState : ViewModel() {

    /** The companion page instead of the controls. Only paged viewers have one. */
    var showsPage by mutableStateOf(false)

    var dimmed by mutableStateOf(false)
}

internal val ReaderActivity.companionState: ReaderCompanionState
    get() = ViewModelProvider(
        this,
        viewModelFactory { initializer { ReaderCompanionState() } },
    )[ReaderCompanionState::class.java]

/** For the keys. Does nothing in the long strip or without a second display. */
internal fun ReaderActivity.toggleCompanionPage() {
    if (viewModel.state.value.viewer !is PagerViewer) return
    if (dualScreenGraph.secondaryDisplayManager.current !is SecondaryDisplayState.Active) return
    companionState.run {
        showsPage = !showsPage
        dimmed = false
    }
}
