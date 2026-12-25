package mihon.dualscreen.companion

import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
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
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabNavigator
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.LibraryTab
import kotlinx.coroutines.launch

/**
 * The tab bar of Mihon while it is on the second display.
 *
 * @param tabNavigator The one of the main display.
 * @param onReselectLibrary The other tabs do what they do in Mihon when they are tapped a second time.
 */
@Composable
internal fun CompanionTabs(tabNavigator: TabNavigator, onReselectLibrary: () -> Unit) {
    val scope = rememberCoroutineScope()
    val enabled = CompanionBridge.tabsEnabled
    val hasKeys = remember { hasShoulderKeys() }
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
                            when {
                                !selected -> tabNavigator.current = tab
                                tab is LibraryTab -> onReselectLibrary()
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

/** Says which key changes the tab. For the eyes only, the tabs themselves can be reached without it. */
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

private fun hasShoulderKeys(): Boolean = InputDevice.getDeviceIds().any { id ->
    InputDevice.getDevice(id)?.hasKeys(KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1)?.all { it } == true
}

/**
 * L and R change the tab, on whichever display the keys arrive. Also while a screen covers the bar on the companion,
 * where changing the tab would otherwise take a step back first.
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
