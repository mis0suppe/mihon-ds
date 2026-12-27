package mihon.dualscreen.companion

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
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
        if (paneIsGone) {
            saved.removeState(CompanionPlace.Pane.toString())
            CompanionBridge.paneClosed()
        }
    }

    val width = windowBounds.width
    Box(Modifier.fillMaxSize()) {
        // Always the same structure, so that the content is not composed again when the window is divided
        InHalf(halves?.let { HalfBounds(from = 0, to = it.leftEnd, windowWidth = width) }) {
            RightHalfGoesBackFirst(enabled = halves != null) {
                CompositionLocalProvider(LocalCompanionTarget provides target, content = content)
            }
        }
        if (halves != null) {
            InHalf(HalfBounds(from = halves.rightStart, to = width, windowWidth = width)) {
                val previousIsGone = CompanionBridge.companion.let { it == null || it.place == CompanionPlace.Pane }
                if (CompanionBridge.companionWanted == CompanionPlace.Pane && previousIsGone) {
                    saved.SaveableStateProvider(CompanionPlace.Pane.toString()) {
                        CompanionNavigatorHost(CompanionPlace.Pane)
                    }
                } else {
                    Surface(Modifier.fillMaxSize()) {}
                }
                StatusBarBackground()
            }
        }
        UpperDisplayPrompt(display, onMain = true)
    }
}

/** Continues the color of a banner in the left half, because the icons of the status bar only suit that one. */
@Composable
private fun StatusBarBackground() {
    val color = CompanionBridge.statusBarColor ?: return
    if (color == MaterialTheme.colorScheme.surface) return
    Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(color))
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
