package mihon.dualscreen.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.lifecycleScope
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.launch
import mihon.dualscreen.companion.turned
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph

/** Hook for the reader: its own half on the second display, or nothing without an active one. */
@Composable
fun ReaderCompanion(activity: ReaderActivity, loadNextChapter: () -> Unit, loadPreviousChapter: () -> Unit) {
    val displays = remember { activity.dualScreenGraph.secondaryDisplayManager }
    val state by displays.state.collectAsState(remember { displays.current })
    val active = state as? SecondaryDisplayState.Active ?: return
    val display = remember(active.displayId) { displays.getDisplay(active) } ?: return
    var dimmed by rememberSaveable { mutableStateOf(false) }

    ReaderPresentation(activity, display) {
        Surface(Modifier.fillMaxSize()) {
            // The system bars do not turn with the content
            val rotation = active.contentRotation
            Box(if (rotation == 0) Modifier else Modifier.safeDrawingPadding().turned(rotation)) {
                ReaderPanel(
                    viewModel = activity.viewModel,
                    onClose = activity.onBackPressedDispatcher::onBackPressed,
                    onNextChapter = loadNextChapter,
                    onPreviousChapter = loadPreviousChapter,
                    onChapter = { activity.lifecycleScope.launch { activity.viewModel.jumpTo(it) } },
                    onDim = { dimmed = true },
                )
            }
        }
        // Takes the whole gesture, so that the tap that wakes the display does nothing else
        if (dimmed) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .pointerInput(Unit) { detectTapGestures { dimmed = false } },
            )
        }
    }
}
