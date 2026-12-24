package mihon.dualscreen.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.lifecycleScope
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import kotlinx.coroutines.launch
import mihon.dualscreen.companion.turned
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph
import mihon.dualscreen.guided.PanelMap
import mihon.dualscreen.guided.guideReading
import mihon.dualscreen.guided.guidedReadingPreferences
import tachiyomi.presentation.core.util.collectAsState as collectPreferenceAsState

/** Hook for the reader: its own half on the second display, or nothing without an active one. */
@Composable
fun ReaderCompanion(activity: ReaderActivity, loadNextChapter: () -> Unit, loadPreviousChapter: () -> Unit) {
    LaunchedEffect(activity) { activity.guideReading() }
    val displays = remember { activity.dualScreenGraph.secondaryDisplayManager }
    val state by displays.state.collectAsState(remember { displays.current })
    val active = state as? SecondaryDisplayState.Active ?: return
    val display = remember(active.displayId) { displays.getDisplay(active) } ?: return
    val companion = remember(activity) { activity.companionState }
    val readerState by activity.viewModel.state.collectAsState()
    val viewer = readerState.viewer
    val isGuiding by remember { activity.guidedReadingPreferences.enabled }.collectPreferenceAsState()
    val content = remember(viewer, isGuiding) { viewer.companionContent }

    ReaderPresentation(activity, display) {
        Surface(Modifier.fillMaxSize()) {
            // The system bars do not turn with the content
            val rotation = active.contentRotation
            Box(if (rotation == 0) Modifier else Modifier.safeDrawingPadding().turned(rotation)) {
                val isShown = companion.shows(content)
                val onControls = { companion.show(content, false) }
                when {
                    isShown && content == CompanionContent.MAP && viewer is PagerViewer -> PanelMap(
                        viewer = viewer,
                        brightness = readerState.brightnessOverlayValue,
                        onControls = onControls,
                    )
                    isShown && viewer is PagerViewer -> CompanionPage(
                        viewer = viewer,
                        arrangement = active.arrangement,
                        brightness = readerState.brightnessOverlayValue,
                        onControls = onControls,
                    )
                    isShown && viewer is WebtoonViewer -> CompanionStrip(
                        viewer = viewer,
                        arrangement = active.arrangement,
                        brightness = readerState.brightnessOverlayValue,
                        seen = !companion.dimmed,
                        onControls = onControls,
                    )
                    else -> ReaderPanel(
                        viewModel = activity.viewModel,
                        companion = content,
                        onClose = activity.onBackPressedDispatcher::onBackPressed,
                        onNextChapter = loadNextChapter,
                        onPreviousChapter = loadPreviousChapter,
                        onChapter = { activity.lifecycleScope.launch { activity.viewModel.jumpTo(it) } },
                        onCompanion = { companion.show(content, true) },
                        onDim = { companion.dimmed = true },
                    )
                }
            }
        }
        // Takes the whole gesture, so that the tap that wakes the display does nothing else
        if (companion.dimmed) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .pointerInput(Unit) { detectTapGestures { companion.dimmed = false } },
            )
        }
    }
}
