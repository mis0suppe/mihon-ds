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
import mihon.dualscreen.display.DisplayArrangement
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph
import mihon.dualscreen.guided.PanelMap
import mihon.dualscreen.guided.guideReading
import mihon.dualscreen.guided.guidedReading
import mihon.dualscreen.guided.guidedReadingPreferences
import mihon.dualscreen.guided.toggleGuidedReading
import tachiyomi.presentation.core.util.collectAsState as collectPreferenceAsState

/**
 * Hook for the reader: its own half on the second display, or in guided reading in a divided window. Nothing without
 * either of them.
 */
@Composable
fun ReaderCompanion(activity: ReaderActivity, loadNextChapter: () -> Unit, loadPreviousChapter: () -> Unit) {
    LaunchedEffect(activity) { activity.guideReading() }
    val displays = remember { activity.dualScreenGraph.secondaryDisplayManager }
    val state by displays.state.collectAsState(remember { displays.current })
    val halves by remember { activity.guidedReading.halves }.collectAsState()
    val active = state as? SecondaryDisplayState.Active
    val map = halves?.map

    if (active != null) {
        val display = remember(active.displayId) { displays.getDisplay(active) } ?: return
        ReaderPresentation(activity, display) {
            Surface(Modifier.fillMaxSize()) {
                // The system bars do not turn with the content
                val rotation = active.contentRotation
                Box(if (rotation == 0) Modifier else Modifier.safeDrawingPadding().turned(rotation)) {
                    ReaderHalf(activity, active.arrangement, loadNextChapter, loadPreviousChapter)
                }
            }
            DimmedHalf(activity)
        }
    } else if (map != null) {
        ReaderPane(activity, map) {
            Surface(Modifier.fillMaxSize()) { ReaderHalf(activity, null, loadNextChapter, loadPreviousChapter) }
            DimmedHalf(activity)
        }
    }
}

/** @param arrangement Where the second display is, or null in the window of the reader. */
@Composable
private fun ReaderHalf(
    activity: ReaderActivity,
    arrangement: DisplayArrangement?,
    loadNextChapter: () -> Unit,
    loadPreviousChapter: () -> Unit,
) {
    val companion = remember(activity) { activity.companionState }
    val readerState by activity.viewModel.state.collectAsState()
    val viewer = readerState.viewer
    val isGuiding by remember { activity.guidedReadingPreferences.enabled }.collectPreferenceAsState()
    val content = remember(viewer, isGuiding) { viewer.companionContent }
    val isShown = companion.shows(content)
    val onControls = { companion.show(content, false) }
    when {
        isShown && content == CompanionContent.MAP && viewer is PagerViewer -> PanelMap(
            viewer = viewer,
            brightness = readerState.brightnessOverlayValue,
            inWindow = arrangement == null,
            onControls = onControls,
        )
        isShown && viewer is PagerViewer && arrangement != null -> CompanionPage(
            viewer = viewer,
            arrangement = arrangement,
            brightness = readerState.brightnessOverlayValue,
            onControls = onControls,
        )
        isShown && viewer is WebtoonViewer && arrangement != null -> CompanionStrip(
            viewer = viewer,
            arrangement = arrangement,
            brightness = readerState.brightnessOverlayValue,
            seen = !companion.dimmed,
            onControls = onControls,
        )
        else -> ReaderPanel(
            activity = activity,
            companion = content,
            isGuiding = isGuiding,
            // In the window of the reader back is for the reader itself
            handlesBack = arrangement != null,
            onClose = activity.onBackPressedDispatcher::onBackPressed,
            onNextChapter = loadNextChapter,
            onPreviousChapter = loadPreviousChapter,
            onChapter = { activity.lifecycleScope.launch { activity.viewModel.jumpTo(it) } },
            onCompanion = { companion.show(content, true) },
            onGuided = { activity.toggleGuidedReading() },
            onDim = { companion.dimmed = true },
            showsSettings = companion.showsSettings,
            onSettings = { companion.showsSettings = it },
        )
    }
}

/** Takes the whole gesture, so that the tap that wakes the half does nothing else. */
@Composable
private fun DimmedHalf(activity: ReaderActivity) {
    val companion = remember(activity) { activity.companionState }
    if (!companion.dimmed) return
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { companion.dimmed = false } },
    )
}
