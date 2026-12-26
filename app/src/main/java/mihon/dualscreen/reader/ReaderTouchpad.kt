package mihon.dualscreen.reader

import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.VerticalPagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import mihon.dualscreen.companion.panelCard
import mihon.dualscreen.input.readerInputPreferences
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.KeyboardArrowLeft
import mihon.icons.materialsymbols.rounded.KeyboardArrowRight
import mihon.icons.materialsymbols.rounded.Pinch
import mihon.icons.materialsymbols.rounded.Swipe
import mihon.icons.materialsymbols.rounded.SwipeVertical
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Hands touches to the viewer as if they were made on the main display. Swiping, zooming, long taps and the user's tap
 * zones are the viewer's own.
 *
 * @param left The tap zone on the left, the other one is on the right.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ReaderTouchpad(viewer: Viewer, left: TapZone, right: TapZone, modifier: Modifier = Modifier) {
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
            .panelCard(RoundedCornerShape(24.dp))
            .onGloballyPositioned { pad = it }
            .pointerInteropFilter { event -> pad?.let { gesture.forward(event, it) } ?: false }
            .padding(MaterialTheme.padding.large),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (left.turnsPages) Icon(MaterialSymbols.Rounded.KeyboardArrowLeft, contentDescription = null)
        Text(left.name, style = MaterialTheme.typography.titleMedium)
        Gestures(viewer, Modifier.weight(1f).fillMaxHeight())
        Text(right.name, style = MaterialTheme.typography.titleMedium)
        if (right.turnsPages) Icon(MaterialSymbols.Rounded.KeyboardArrowRight, contentDescription = null)
    }
}

/** Shows that the pad takes more than taps. Without it the two tap zones look like two buttons. */
@Composable
private fun Gestures(viewer: Viewer, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val move: @Composable () -> Unit = {
            val upAndDown = viewer is WebtoonViewer || viewer is VerticalPagerViewer
            Gesture(
                icon = if (upAndDown) MaterialSymbols.Rounded.SwipeVertical else MaterialSymbols.Rounded.Swipe,
                name = when (viewer) {
                    is WebtoonViewer -> MR.strings.reader_panel_touchpad_scroll
                    else -> MR.strings.reader_panel_touchpad_swipe
                },
            )
        }
        val zoom: @Composable () -> Unit = {
            Gesture(MaterialSymbols.Rounded.Pinch, MR.strings.reader_panel_touchpad_zoom)
        }
        when (ReaderPanelRules.gestureHint(maxWidth.value, maxHeight.value, LocalDensity.current.fontScale)) {
            GestureHint.ROW -> Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.large)) {
                move()
                zoom()
            }
            GestureHint.COLUMN -> Column(
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                move()
                zoom()
            }
            GestureHint.NONE -> {}
        }
    }
}

@Composable
private fun Gesture(icon: ImageVector, name: StringResource) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp), tint = color)
        Text(stringResource(name), color = color, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
    }
}

internal class TapZone(val name: String, val turnsPages: Boolean)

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
