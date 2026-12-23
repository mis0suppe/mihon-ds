package mihon.dualscreen.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** How long a page has to wait untouched. While the user scrolls, every request would be cancelled again. */
private const val WAIT_MILLIS = 500L

/** Loads what the main display does not reach itself, and what got cancelled. Only online pages are ever queued. */
@Composable
internal fun LoadPages(pages: List<ReaderPage>) {
    LaunchedEffect(pages) {
        loadInOrder(pages) { it.chapter.pageLoader?.loadPage(it) }
    }
}

/**
 * Asks for [pages], nearest first. A page only gets its turn when everything nearer has arrived or failed, because
 * asking for a page of an online chapter cancels downloads further away. The main display does the same whenever it
 * reaches a page. What it cancels goes back into the queue, where nothing else may pick it up. So this never ends.
 */
internal suspend fun loadInOrder(pages: List<ReaderPage>, load: suspend (ReaderPage) -> Unit) {
    if (pages.isEmpty()) return
    val statuses = combine(pages.map { it.statusFlow }) { it.toList() }
    while (true) {
        val seen = statuses.first()
        val next = pages.zip(seen).find { (_, status) -> status != Page.State.Ready && status !is Page.State.Error }
        if (next != null && next.second == Page.State.Queue) {
            withTimeoutOrNull(WAIT_MILLIS) { next.first.statusFlow.first { it != Page.State.Queue } }
                ?: load(next.first)
        } else {
            statuses.first { it != seen }
        }
    }
}
