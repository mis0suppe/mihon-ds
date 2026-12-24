package mihon.dualscreen.companion

import android.app.Activity
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import eu.kanade.tachiyomi.util.view.setComposeContent
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph
import mihon.dualscreen.window.windowBounds
import mihon.dualscreen.window.windowLayout
import mihon.dualscreen.window.windowLayouts
import tachiyomi.presentation.core.util.collectAsState

/**
 * Where the companion belongs right now.
 *
 * @property known False until the fold of the window is known. Until then no screen may be moved.
 */
internal data class CompanionTarget(val place: CompanionPlace?, val known: Boolean)

internal val LocalCompanionTarget = compositionLocalOf { CompanionTarget(place = null, known = true) }

/**
 * Hook for MainActivity, takes the place of [setComposeContent]: shows the companion as a second half next to the
 * content. Next to all of it, because a navigator inside upstream's would inherit its saved states, and Voyager uses
 * the same keys in both.
 */
fun ComponentActivity.setContentWithPane(content: @Composable () -> Unit) = setComposeContent {
    val displays = remember { dualScreenGraph.secondaryDisplayManager }
    val display by displays.state.collectAsState(remember { displays.current })
    val active = display as? SecondaryDisplayState.Active
    val layout = paneLayout(secondDisplayActive = active != null)
    val halves = (layout as? PaneLayout.Split)?.halves
    val target = CompanionTarget(
        place = active?.let { CompanionPlace.OnDisplay(it.displayId) } ?: halves?.let { CompanionPlace.Pane },
        known = layout != PaneLayout.Unknown,
    )

    // The main host takes the screens of a pane that is gone, so they must not come back with the next one
    val saved = rememberSaveableStateHolder()
    val paneIsGone = target.known && target.place != CompanionPlace.Pane
    LaunchedEffect(paneIsGone) {
        if (paneIsGone) saved.removeState(CompanionPlace.Pane.toString())
    }

    Box(Modifier.fillMaxSize()) {
        // Always the same structure, so that the content is not composed anew when the window is divided
        InHalf(halves?.let { WindowHalf(from = 0, to = it.leftEnd, isLeft = true) }) {
            RightHalfGoesBackFirst(enabled = halves != null) {
                CompositionLocalProvider(LocalCompanionTarget provides target, content = content)
            }
        }
        if (halves != null) {
            InHalf(WindowHalf(from = halves.rightStart, to = windowBounds.width, isLeft = false)) {
                val previousIsGone = CompanionBridge.companion.let { it == null || it.place == CompanionPlace.Pane }
                if (CompanionBridge.companionWanted == CompanionPlace.Pane && previousIsGone) {
                    saved.SaveableStateProvider(CompanionPlace.Pane.toString()) {
                        CompanionNavigatorHost(CompanionPlace.Pane)
                    }
                } else {
                    Surface(Modifier.fillMaxSize()) {}
                }
            }
        }
    }
}

@Composable
private fun Activity.paneLayout(secondDisplayActive: Boolean): PaneLayout {
    val configuration = LocalConfiguration.current
    val window = remember(configuration) { windowBounds }
    val latest by remember { windowLayouts() }.collectAsState(null)
    val known = remember(window, latest) { windowLayout ?: latest }
    val preferences = remember { dualScreenGraph.dualScreenPreferences }
    val onFold by preferences.halvesOnFold.collectAsState()
    val inWideWindows by preferences.halvesInWideWindows.collectAsState()
    return PaneRules.layout(
        width = window.width,
        height = window.height,
        density = LocalDensity.current.density,
        window = known,
        options = PaneOptions(onFold, inWideWindows),
        secondDisplayActive = secondDisplayActive,
    )
}

/**
 * Back belongs to the right half as long as a screen is open there. The order in which both halves add their handlers
 * does not say that: what is opened last in the left half would win.
 */
@Composable
private fun RightHalfGoesBackFirst(enabled: Boolean, content: @Composable () -> Unit) {
    val rightCanGoBack = CompanionBridge.companion?.takeIf { it.place == CompanionPlace.Pane }?.navigator?.canPop
    val left = rememberNavigationEventDispatcherOwner(
        enabled = rightCanGoBack != true,
        parent = LocalNavigationEventDispatcherOwner.current,
    )
    val provided = if (enabled) arrayOf(LocalNavigationEventDispatcherOwner provides left) else emptyArray()
    CompositionLocalProvider(*provided, content = content)
}

/** A half of the window, from its left to its right edge in pixels. */
internal data class WindowHalf(val from: Int, val to: Int, val isLeft: Boolean)

/** Null when the window is not divided. */
internal val LocalWindowHalf = compositionLocalOf<WindowHalf?> { null }

/** Places [content] in a half, where it sees the size of a phone. Without a half it fills the window. */
@Composable
private fun InHalf(half: WindowHalf?, content: @Composable () -> Unit) {
    val whole = LocalConfiguration.current
    val density = LocalDensity.current.density
    val configuration = remember(whole, half, density) {
        if (half == null) return@remember whole
        val size = PaneRules.halfSize(half.to - half.from, density, whole.screenHeightDp, whole.smallestScreenWidthDp)
        Configuration(whole).apply {
            screenWidthDp = size.widthDp
            screenHeightDp = size.heightDp
            smallestScreenWidthDp = size.smallestDp
            orientation =
                if (size.landscape) Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
        }
    }
    CompositionLocalProvider(LocalConfiguration provides configuration, LocalWindowHalf provides half) {
        Box(if (half == null) Modifier else Modifier.inHalf(half)) { content() }
    }
}

/** In pixels from the left edge, also in languages that are written from right to left. */
@Composable
private fun Modifier.inHalf(half: WindowHalf): Modifier {
    // What lies at the other edge of the window does not reach into this half
    val otherSide = if (half.isLeft) WindowInsetsSides.Right else WindowInsetsSides.Left
    return layout { measurable, constraints ->
        val placeable = measurable.measure(Constraints.fixed(half.to - half.from, constraints.maxHeight))
        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(half.from, 0) }
    }.consumeWindowInsets(WindowInsets.safeDrawing.only(otherSide))
}
