package mihon.dualscreen.companion

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints

/** A half of the window, from its left to its right edge in pixels. */
internal data class HalfBounds(val from: Int, val to: Int, val windowWidth: Int) {
    val width: Int get() = to - from
    val isLeft: Boolean get() = from == 0
}

/** @property configuration What the screens in this half see instead of the window. */
internal class WindowHalf(val bounds: HalfBounds, val configuration: Configuration)

/** Null when the window is not divided. */
internal val LocalWindowHalf = compositionLocalOf<WindowHalf?> { null }

/** Places [content] in a half, where it sees the size of a phone. Without a half it fills the window. */
@Composable
internal fun InHalf(bounds: HalfBounds?, content: @Composable () -> Unit) {
    val whole = LocalConfiguration.current
    val density = LocalDensity.current.density
    val half = remember(whole, bounds, density) {
        bounds?.let { WindowHalf(it, whole.dividedBy(it, density)) }
    }
    CompositionLocalProvider(
        LocalConfiguration provides (half?.configuration ?: whole),
        LocalWindowHalf provides half,
    ) {
        Box(if (bounds == null) Modifier else Modifier.inHalf(bounds)) { content() }
    }
}

private fun Configuration.dividedBy(bounds: HalfBounds, density: Float): Configuration {
    val size = PaneRules.halfSize(bounds.width, density, screenHeightDp, smallestScreenWidthDp)
    return Configuration(this).apply {
        screenWidthDp = size.widthDp
        screenHeightDp = size.heightDp
        smallestScreenWidthDp = size.smallestDp
        orientation = if (size.landscape) Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
    }
}

/** In pixels from the left edge, also in languages that are written from right to left. */
@Composable
internal fun Modifier.inHalf(bounds: HalfBounds): Modifier {
    // What lies at the other edge of the window does not reach into this half
    val otherSide = if (bounds.isLeft) WindowInsetsSides.Right else WindowInsetsSides.Left
    return fillMaxSize()
        .layout { measurable, constraints ->
            val placeable = measurable.measure(Constraints.fixed(bounds.width, constraints.maxHeight))
            layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(bounds.from, 0) }
        }
        .consumeWindowInsets(WindowInsets.safeDrawing.only(otherSide))
}
