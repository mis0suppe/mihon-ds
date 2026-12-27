package mihon.dualscreen.companion

import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabNavigator
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.LibraryTab
import kotlinx.coroutines.launch

/**
 * Puts the tab bar of Mihon under the [content] while it is on the second display.
 *
 * @param place Whether the bar belongs here, see [TabBarRules.isUnderScreens].
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun WithTabs(place: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // Below the keyboard the bar would only take room from a search
    val tabs = CompanionBridge.tabNavigator.takeIf { place && !WindowInsets.isImeVisible }
    Column(modifier) {
        val bottom = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
        Box(Modifier.weight(1f).then(if (tabs != null) Modifier.consumeWindowInsets(bottom) else Modifier)) {
            content()
        }
        if (tabs != null) CompanionTabs(tabs)
    }
}

/** @param tabNavigator The one of the main display. */
@Composable
private fun CompanionTabs(tabNavigator: TabNavigator) {
    val scope = rememberCoroutineScope()
    val enabled = CompanionBridge.tabsEnabled
    val hasKeys = rememberHasShoulderKeys()
    val companion = LocalNavigator.currentOrThrow
    Surface(color = ShortNavigationBarDefaults.containerColor) {
        Row(
            modifier = Modifier
                .windowInsetsPadding(
                    WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                )
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasKeys) KeyHint("L")
            // It fills the width by itself. With a fixed one, every tab would be as wide as the whole bar
            ShortNavigationBar(Modifier.weight(1f, fill = false), windowInsets = WindowInsets(0)) {
                CompositionLocalProvider(LocalTabNavigator provides tabNavigator) {
                    HomeScreen.TABS.forEach { tab ->
                        val selected = tabNavigator.current::class == tab::class
                        TabItem(tab, selected, enabled) {
                            val covered = companion.canPop
                            // The panel of the tab lies under the screens
                            if (covered) companion.popUntilRoot()
                            when {
                                !selected -> CompanionBridge.openTab(tab)
                                covered -> Unit
                                tab is LibraryTab -> CompanionBridge.libraryView = LibraryView.SETTINGS
                                tab is BrowseTab -> {
                                    CompanionBridge.showBrowsePage(BrowsePages.SOURCES)
                                    CompanionBridge.browseTyping = true
                                }
                                // As in Mihon
                                else -> CompanionBridge.main?.let { scope.launch { tab.onReselect(it.navigator) } }
                            }
                        }
                    }
                }
            }
            if (hasKeys) KeyHint("R")
        }
    }
}

@Composable
private fun TabItem(tab: Tab, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val options = tab.options
    val badge = HomeScreen.tabBadge(tab)
    ShortNavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            BadgedBox(badge = { badge?.invoke() }) {
                Icon(options.icon!!, contentDescription = null)
            }
        },
        label = { Text(options.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        enabled = enabled,
    )
}

/** Shows which key changes the tab. Hidden from screen readers, the tabs themselves are enough for them. */
@Composable
private fun KeyHint(key: String) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = key,
        modifier = Modifier
            .clearAndSetSemantics {}
            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = 6.dp, vertical = 1.dp),
        style = MaterialTheme.typography.labelSmall,
        color = colors.onSurfaceVariant,
    )
}

@Composable
internal fun rememberHasShoulderKeys(): Boolean = remember { hasShoulderKeys() }

private fun hasShoulderKeys(): Boolean = InputDevice.getDeviceIds().any { id ->
    InputDevice.getDevice(id)?.hasKeys(KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1)?.all { it } == true
}

/**
 * L and R change the tab, on whichever display the keys arrive. Also while screens cover the bar on the companion: they
 * close, as with a tap on the bar.
 */
@Composable
internal fun TabKeys() {
    val view = LocalView.current
    DisposableEffect(view) {
        val listener = ViewCompat.OnUnhandledKeyEventListenerCompat { _, event -> CompanionBridge.changeTab(event) }
        ViewCompat.addOnUnhandledKeyEventListener(view, listener)
        onDispose { ViewCompat.removeOnUnhandledKeyEventListener(view, listener) }
    }
}
