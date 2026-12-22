package mihon.dualscreen.companion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.Lifecycle
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.Tab
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.LibraryTab

/**
 * The navigator of one host.
 *
 * @property composed The screens that are still in the composition, including those animating out.
 */
class HostNavigator(
    val navigator: Navigator,
    val composed: SnapshotStateList<Screen>,
    val lifecycle: Lifecycle,
)

/** Where the main display and the companion meet. They live in separate activities and compositions. */
object CompanionBridge {

    var main by mutableStateOf<HostNavigator?>(null)
        internal set
    var companion by mutableStateOf<HostNavigator?>(null)
        internal set

    /** False asks the companion to close. */
    internal var companionWanted by mutableStateOf(false)

    /** Outlives the companion: Android destroys it before the main display learns that a display is gone. */
    internal var companionScreens = emptyList<Screen>()

    private var selectedTab by mutableStateOf<Tab>(LibraryTab)

    val shownOnMain: Screen?
        get() = main?.let { CompanionRouting.shownOnMain(it.navigator.items) }

    val panel: CompanionPanel
        get() = CompanionRouting.panelFor(shownOnMain ?: HomeScreen, selectedTab)

    /** Hook for [HomeScreen], whose tabs have a navigator of their own. */
    @Composable
    fun ReportSelectedTab(tab: Tab) {
        SideEffect { selectedTab = tab }
    }
}

/** Hook for screens that hand something to the screen they were opened from. */
fun Navigator.screenBelow(): Screen =
    CompanionRouting.screenBelow(items, CompanionHomeScreen, CompanionBridge.shownOnMain)
