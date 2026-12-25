package mihon.dualscreen.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph
import mihon.dualscreen.guided.guidedReading
import mihon.dualscreen.guided.isGuided
import tachiyomi.i18n.MR

/** What the reader's half can show instead of the controls. Each kind of reading has one of them. */
internal enum class CompanionContent(val label: StringResource, val isStartView: Boolean) {
    PAGE(MR.strings.reader_panel_companion_page, isStartView = false),

    /** The visible page with its panels, for guided reading. */
    MAP(MR.strings.reader_panel_map, isStartView = true),

    /** What follows on the long strip. */
    STRIP(MR.strings.reader_panel_companion_strip, isStartView = true),
}

/** Null for a viewer that only has controls. */
internal val Viewer?.companionContent: CompanionContent?
    get() = when {
        isGuided -> CompanionContent.MAP
        this is PagerViewer -> CompanionContent.PAGE
        this is WebtoonViewer -> CompanionContent.STRIP
        else -> null
    }

/** What the reader's half shows. Shared by the half itself and the keys of the reader, for as long as it is open. */
internal class ReaderCompanionState : ViewModel() {

    /** The contents that the user has switched on or off. */
    private val choices = mutableStateMapOf<CompanionContent, Boolean>()

    var dimmed by mutableStateOf(false)

    /**
     * Whether the settings are open in the half. They come before every content, because choosing the long strip or
     * guided reading in there would replace them with it.
     */
    var showsSettings by mutableStateOf(false)

    fun shows(content: CompanionContent?): Boolean =
        content != null && !showsSettings && choices[content] ?: content.isStartView

    fun show(content: CompanionContent?, shown: Boolean) {
        if (content != null) choices[content] = shown
    }

    /** For the keys. */
    fun toggle(content: CompanionContent?) {
        show(content, !shows(content))
        if (content != null) showsSettings = false
        dimmed = false
    }
}

internal val ReaderActivity.companionState: ReaderCompanionState
    get() = ViewModelProvider(
        this,
        viewModelFactory { initializer { ReaderCompanionState() } },
    )[ReaderCompanionState::class.java]

/** For the keys. Does nothing without a second display or a second half of the window. */
internal fun ReaderActivity.toggleCompanionPage() {
    val hasDisplay = dualScreenGraph.secondaryDisplayManager.current is SecondaryDisplayState.Active
    if (!hasDisplay && guidedReading.halves.value == null) return
    companionState.toggle(viewModel.state.value.viewer.companionContent)
}
