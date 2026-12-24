package mihon.dualscreen.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.ComposeView
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import mihon.dualscreen.companion.HalfBounds
import mihon.dualscreen.companion.InHalf

/**
 * Shows [content] in a half of the reader's own window, as a child of the calling composition. It lies next to the
 * viewer and below everything else, so the menu, the dialogs and the colour filter of the reader cover both halves.
 */
@Composable
internal fun ReaderPane(activity: ReaderActivity, bounds: HalfBounds, content: @Composable () -> Unit) {
    val parent = rememberCompositionContext()
    val currentBounds by rememberUpdatedState(bounds)
    val currentContent by rememberUpdatedState(content)
    DisposableEffect(activity) {
        val view = ComposeView(activity).apply {
            setTag(androidx.compose.ui.R.id.compose_view_saveable_id_tag, "ReaderPane")
            setParentCompositionContext(parent)
            setContent { InHalf(currentBounds) { currentContent() } }
        }
        val container = activity.binding.readerContainer
        container.addView(view)
        onDispose {
            container.removeView(view)
            view.disposeComposition()
        }
    }
}
