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
        val padOrigin = pad.findRootCoordinates().localPositionOf(pad, Offset.Zero)
        val properties = Array(event.pointerCount) { index ->
            MotionEvent.PointerProperties().also { event.getPointerProperties(index, it) }
        }
        val coords = Array(event.pointerCount) { index ->
            val position = pad.localPositionOf(
                pad.findRootCoordinates(),
                padOrigin + Offset(event.getX(index), event.getY(index)),
            )
            val start = starts.getOrPut(event.getPointerId(index)) { position }
            MotionEvent.PointerCoords().also {
                event.getPointerCoords(index, it)
                it.x = ReaderPanelRules.touchpadPosition(
                    position.x,
                    start.x,
                    pad.size.width,
                    target.width,
                    currentSensitivity,
                )
                it.y = ReaderPanelRules.touchpadPosition(
                    position.y,
                    start.y,
                    pad.size.height,
                    target.height,
                    currentSensitivity,
                )
            }
        }
        if (event.actionMasked == MotionEvent.ACTION_POINTER_UP) {
            starts.remove(event.getPointerId(event.actionIndex))
        }

        // Tap zones are looked up by the position on the screen
        val screen = IntArray(2).also(target::getLocationOnScreen)
        coords.forEach {
            it.x += screen[0]
            it.y += screen[1]
        }
        val copy = MotionEvent.obtain(
            event.downTime,
            event.eventTime,
            event.action,
            event.pointerCount,
            properties,
            coords,
            event.metaState,
            event.buttonState,
            event.xPrecision,
            event.yPrecision,
            event.deviceId,
            event.edgeFlags,
            InputDevice.SOURCE_TOUCHSCREEN,
            event.flags,
        )
        copy.offsetLocation(-screen[0].toFloat(), -screen[1].toFloat())
        target.dispatchTouchEvent(copy)
        copy.recycle()
        return true
    }
}
