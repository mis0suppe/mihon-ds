package mihon.dualscreen.companion

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.stack.StackEvent
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.util.DefaultNavigatorScreenTransition
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import mihon.app.di.appGraph
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph
import soup.compose.material.motion.animation.materialSharedAxisX
import soup.compose.material.motion.animation.rememberSlideDistance
import tachiyomi.core.common.util.system.logcat
import kotlin.time.Duration.Companion.seconds

private val COMPANION_START_TIMEOUT = 5.seconds

/**
 * Takes the place of [DefaultNavigatorScreenTransition] on the main display. Screens keep calling `navigator.push`; one
 * that belongs on the companion is never composed here but moved to the companion's navigator. Without a place for the
 * companion every screen stays here.
 */
@Composable
fun DualScreenNavigatorHost(navigator: Navigator, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val displays = remember { context.dualScreenGraph.secondaryDisplayManager }
    val target = LocalCompanionTarget.current
    val place = target.place

    val self = rememberHostNavigator(navigator, place = null)
    DisposableEffect(self) {
        CompanionBridge.main = self
        onDispose {
            if (CompanionBridge.main === self) CompanionBridge.main = null
            if (activity?.isFinishing == true) {
                CompanionBridge.companionWanted = null
                CompanionBridge.companionScreens = null
            }
        }
    }

    val companion = CompanionBridge.companion
    // Never keep a screen waiting for a companion that does not come up
    var companionFailed by remember(place) { mutableStateOf(false) }
    LaunchedEffect(place, companion == null) {
        // Read again: after unplugging, the companion is gone before the state changes
        val current = when (place) {
            is CompanionPlace.OnDisplay ->
                (displays.current as? SecondaryDisplayState.Active)?.let { CompanionPlace.OnDisplay(it.displayId) }
            else -> place
        }
        if (place == null || companion != null) {
            companionFailed = false
            // Another place was chosen or took over. This runs again when the old companion is gone
            if (companion != null && current != null && companion.place != current) {
                CompanionBridge.companionWanted = null
            }
            return@LaunchedEffect
        }
        when (current) {
            is CompanionPlace.OnDisplay -> {
                CompanionBridge.companionWanted = current
                navigator.openLeftBehind(current)
                CompanionActivity.start(context, current.displayId)
            }
            // The pane opens as soon as it is wanted
            CompanionPlace.Pane -> {
                navigator.openLeftBehind(current)
                CompanionBridge.companionWanted = current
            }
            null -> Unit
        }
        delay(COMPANION_START_TIMEOUT)
        logcat { "Companion did not start: $place" }
        companionFailed = true
    }
    LaunchedEffect(target.known, place == null) {
        if (!target.known || place != null) return@LaunchedEffect
        CompanionBridge.companionWanted = null
        snapshotFlow { CompanionBridge.companion }.first { it == null }
        navigator.openLeftBehind(place = null)
    }

    if (place != null && companion != null && companion.place == place) {
        LaunchedEffect(self, companion) {
            moveScreens(
                from = self,
                leaving = CompanionRouting::leavingMain,
                prepare = { screens ->
                    // A stopped companion neither shows the screen nor lets go of its old ones
                    if (place is CompanionPlace.OnDisplay &&
                        !companion.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                    ) {
                        CompanionActivity.start(context, place.displayId)
                    }
                    if (CompanionRouting.mustCloseFirst(
                            companion.navigator.items.drop(1) + companion.composed,
                            screens,
                        )
                    ) {
                        companion.navigator.popUntilRoot()
                        snapshotFlow { CompanionRouting.mustCloseFirst(companion.composed, screens) }.first { !it }
                    }
                },
                open = { companion.navigator.replaceAll(listOf(CompanionHomeScreen) + it) },
            )
        }
    }

    if (CompanionBridge.hasControls()) TabKeys()

    val routes = place != null && !companionFailed
    NavigatorContent(
        host = self,
        shown = if (routes) CompanionRouting.shownOnMain(navigator.items) else navigator.lastItem,
        modifier = modifier,
    )
}

/**
 * Only once the companion is gone, because a screen cannot be shown twice. The screens are taken at the very end:
 * another place may appear while this waits, and then the next call has to find them.
 */
private suspend fun Navigator.openLeftBehind(place: CompanionPlace?) {
    withFrameNanos {}
    val screens = CompanionBridge.takeLeftBehind(place)
    if (screens.isNotEmpty()) push(screens)
}

/** Whether a screen is shown by the companion. The same screen can move to the main display while it is open. */
internal val LocalOnCompanion = staticCompositionLocalOf { false }

/** The companion's own stack over its panel. */
@Composable
internal fun CompanionNavigatorHost(place: CompanionPlace, modifier: Modifier = Modifier) {
    Navigator(CompanionHomeScreen) { navigator ->
        // Back on the panel must not close a companion with an activity of its own. In a pane it belongs to the app
        BackHandler(enabled = !navigator.canPop && place is CompanionPlace.OnDisplay) {}

        val self = rememberHostNavigator(navigator, place)
        DisposableEffect(self) {
            CompanionBridge.companion = self
            onDispose { if (CompanionBridge.companion === self) CompanionBridge.companion = null }
        }
        val opened = navigator.items.drop(1)
        SideEffect { CompanionBridge.companionScreens = OpenedScreens(place, opened) }

        // MainActivity does the same for its own stack
        val incognitoMode = LocalContext.current.appGraph.basePreferences.incognitoMode
        LaunchedEffect(navigator) {
            incognitoMode.changes()
                .drop(1)
                .filter { !it }
                .collect {
                    if (CompanionRouting.closesWithIncognito(navigator.items)) {
                        navigator.popUntilRoot()
                        CompanionBridge.companionScreens = null
                    }
                }
        }

        CompanionBridge.main?.let { main ->
            LaunchedEffect(self, main) {
                moveScreens(self, CompanionRouting::leavingCompanion, open = { main.navigator.push(it) })
            }
        }

        if (place is CompanionPlace.OnDisplay) TabKeys()
        Surface(modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalOnCompanion provides true) {
                WithTabs(TabBarRules.isUnderScreens(place, rememberHasShoulderKeys())) {
                    NavigatorContent(host = self, shown = CompanionRouting.shownOnCompanion(navigator.items))
                }
            }
        }
    }
}

@Composable
private fun rememberHostNavigator(navigator: Navigator, place: CompanionPlace?): HostNavigator {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return remember(navigator, lifecycle, place) {
        HostNavigator(
            navigator = navigator,
            composed = mutableStateListOf(),
            lifecycle = lifecycle,
            place = place,
        )
    }
}

/**
 * One long-lived collector, because an effect keyed on the screen would be cancelled by its own pop. Voyager keeps
 * lifecycles and view models in one global store per screen key: a screen has to be gone here before it may appear on
 * the other host.
 */
private suspend fun moveScreens(
    from: HostNavigator,
    leaving: (List<Screen>) -> List<Screen>,
    prepare: suspend (List<Screen>) -> Unit = {},
    open: (List<Screen>) -> Unit,
) {
    snapshotFlow { leaving(from.navigator.items) }.collect { waiting ->
        if (waiting.isEmpty()) return@collect
        prepare(waiting)
        // The user may have gone back or opened more in the meantime
        val screens = leaving(from.navigator.items)
        if (screens.isEmpty()) return@collect
        repeat(screens.size) { from.navigator.pop() }
        snapshotFlow { from.composed.none(screens::contains) }.first { it }
        repeat(2) { withFrameNanos {} }
        open(screens)
    }
}

/** [DefaultNavigatorScreenTransition] for a screen that is not always the newest one. */
@Composable
private fun NavigatorContent(host: HostNavigator, shown: Screen, modifier: Modifier = Modifier) {
    val navigator = host.navigator
    // Before the content: the last handler wins, and a recreated activity adds all of them at once. After the content,
    // this one would close a screen that wants to go back one step itself, like the settings or the onboarding.
    BackHandler(enabled = navigator.canPop, onBack = navigator::pop)

    val slideDistance = rememberSlideDistance()
    AnimatedContent(
        targetState = shown,
        transitionSpec = {
            materialSharedAxisX(
                forward = navigator.lastEvent != StackEvent.Pop,
                slideDistance = slideDistance,
            )
        },
        modifier = modifier,
        label = "transition",
    ) { screen ->
        DisposableEffect(screen) {
            host.composed += screen
            onDispose { host.composed -= screen }
        }
        navigator.saveableState("transition", screen) {
            screen.Content()
        }
    }
}
