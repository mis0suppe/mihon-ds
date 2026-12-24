package mihon.dualscreen.guided

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/** The [panels] of a page as they were found, without an order, in a picture of [width] x [height] pixels. */
internal data class PagePanels(val width: Int, val height: Int, val panels: List<PanelBox>)

/**
 * Finds the panels of one page after the other and keeps the last results.
 *
 * @param K Has to tell apart everything that changes the picture: the page, its half and the settings for it.
 */
internal class PanelQueue<K>(private val capacity: Int = 20) {

    private val wanted = MutableStateFlow(emptyList<K>())
    private val finished = MutableStateFlow(emptyMap<K, PagePanels?>())

    /** The pages that are done. Null stands for a failure. */
    val results: StateFlow<Map<K, PagePanels?>> = finished.asStateFlow()

    /** Replaces what waits by [keys], the most important one first. A failed page has to be left out once to run again. */
    fun want(keys: List<K>) {
        finished.update { results -> results.filterNot { (key, panels) -> panels == null && key !in keys } }
        wanted.value = keys
    }

    /** Works until it is cancelled. Must run only once at a time. */
    suspend fun work(detect: suspend (K) -> PagePanels): Nothing {
        while (true) {
            val key = wanted.mapNotNull { keys -> keys.firstOrNull { it !in finished.value } }.first()
            val panels = try {
                detect(key)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                logcat(LogPriority.ERROR, e) { "Finding the panels of a page failed" }
                null
            }
            val keys = wanted.value
            if (panels == null && key !in keys) continue
            finished.update { results ->
                val all = results + (key to panels)
                val surplus = all.keys.filter { it !in keys && it != key }.take((all.size - capacity).coerceAtLeast(0))
                all - surplus.toSet()
            }
        }
    }
}
