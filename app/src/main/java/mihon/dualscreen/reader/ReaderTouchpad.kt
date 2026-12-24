package mihon.dualscreen.reader

import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import mihon.dualscreen.input.readerInputPreferences
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Hands touches to the viewer as if they were made on the main display. Swiping, zooming, long taps and the user's tap
 * zones are the viewer's own.
 *
 * @param labels Names of the left and right tap zone.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ReaderTouchpad(viewer: Viewer, labels: Pair<String, String>, modifier: Modifier = Modifier) {
    val preferences = LocalContext.current.readerInputPreferences
    var pad by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val gesture = remember(viewer) {
        // Pages follow the finger, only the long strip has a speed of its own
        TouchpadGesture(viewer.getView()) {
            if (viewer is WebtoonViewer) preferences.secondaryDisplayScrollSensitivity.get() else 100
        }
    }
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(MaterialTheme.padding.medium)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .onGloballyPositioned { pad = it }
            .pointerInteropFilter { event -> pad?.let { gesture.forward(event, it) } ?: false }
            .padding(MaterialTheme.padding.large),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(labels.first, style = MaterialTheme.typography.titleMedium)
        Text(labels.second, style = MaterialTheme.typography.titleMedium)
    }
}

private class TouchpadGesture(private val target: View, private val sensitivity: () -> Int) {

    /** Where each finger came down, by pointer id. */
    private val starts = mutableMapOf<Int, Offset>()
    private var currentSensitivity = 100

    fun forward(event: MotionEvent, pad: LayoutCoordinates): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            starts.clear()
            currentSensitivity = sensitivity()
        }
        // The event only knows the offset of the pad. This also covers content that is turned.
        val root = pad.findRootCoordinates()
        val padOrigin = root.localPositionOf(pad, Offset.Zero)
        // Tap zones are looked up by the position on the screen
        val screen = IntArray(2).also(target::getLocationOnScreen)
        val properties = Array(event.pointerCount) { index ->
            MotionEvent.PointerProperties().also { event.getPointerProperties(index, it) }
        }

        /** The fingers in one of the samples of the event, the newest is at `event.historySize`. */
        fun coordsAt(sample: Int) = Array(event.pointerCount) { index ->
            MotionEvent.PointerCoords().also {
                if (sample < event.historySize) {
                    event.getHistoricalPointerCoords(index, sample, it)
                } else {
                    event.getPointerCoords(index, it)
                }
                // The coordinates in there do not know the offset of the event
                val x = if (sample < event.historySize) event.getHistoricalX(index, sample) else event.getX(index)
                val y = if (sample < event.historySize) event.getHistoricalY(index, sample) else event.getY(index)
                val position = pad.localPositionOf(root, padOrigin + Offset(x, y))
                val start = starts.getOrPut(event.getPointerId(index)) { position }
                it.x = screen[0] + ReaderPanelRules.touchpadPosition(
                    position.x,
                    start.x,
                    pad.size.width,
                    target.width,
                    currentSensitivity,
                )
                it.y = screen[1] + ReaderPanelRules.touchpadPosition(
                    position.y,
                    start.y,
                    pad.size.height,
                    target.height,
                    currentSensitivity,
                )
            }
        }

        // The newest sample of a move is often a guess, and Android leaves guesses out when it measures the speed of a
        // finger. Without the history a short swipe would not turn the page.
        val copy = MotionEvent.obtain(
            event.downTime,
            if (event.historySize > 0) event.getHistoricalEventTime(0) else event.eventTime,
            event.action,
            event.pointerCount,
            properties,
            coordsAt(0),
            event.metaState,
            event.buttonState,
            event.xPrecision,
            event.yPrecision,
            event.deviceId,
            event.edgeFlags,
            InputDevice.SOURCE_TOUCHSCREEN,
            event.flags,
        )
        for (sample in 1..event.historySize) {
            val time = if (sample < event.historySize) event.getHistoricalEventTime(sample) else event.eventTime
            copy.addBatch(time, coordsAt(sample), event.metaState)
        }
        copy.offsetLocation(-screen[0].toFloat(), -screen[1].toFloat())
        if (event.actionMasked == MotionEvent.ACTION_POINTER_UP) {
            starts.remove(event.getPointerId(event.actionIndex))
        }
        target.dispatchTouchEvent(copy)
        copy.recycle()
        return true
    }
}
