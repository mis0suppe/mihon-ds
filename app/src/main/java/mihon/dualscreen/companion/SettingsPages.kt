package mihon.dualscreen.companion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.more.settings.screen.SettingsMainScreen

/**
 * The pages of the settings have a navigator of their own, which is lost when the settings move to the other display.
 * Turning dual screen mode on or off in the settings would throw the user back to the list.
 */
object SettingsPages {

    private var open: Pair<ScreenKey, List<Screen>>? = null

    /** Hook for the settings, before [pages] is shown. */
    @Composable
    fun Keep(settings: Screen, pages: Navigator) {
        // Not in an effect: the list would be shown first and the page slide in
        remember(pages) {
            val saved = open?.takeIf { it.first == settings.key }?.second
            if (saved != null) {
                val restored = restored(saved, start = pages.items.first())
                if (restored != pages.items) pages.replaceAll(restored)
            }
        }
        val items = pages.items
        SideEffect { open = settings.key to items }
    }

    /**
     * On a wide display the list stands beside the pages and is not one of them.
     *
     * @param start What the settings open with on the display they have moved to.
     */
    internal fun restored(saved: List<Screen>, start: Screen): List<Screen> = when {
        saved.first() == start -> saved
        start == SettingsMainScreen -> listOf(start) + saved
        saved.first() == SettingsMainScreen -> saved.drop(1).ifEmpty { listOf(start) }
        else -> saved
    }
}
