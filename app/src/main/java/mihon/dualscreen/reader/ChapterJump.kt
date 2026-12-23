package mihon.dualscreen.reader

import android.view.View
import androidx.core.view.isGone
import androidx.core.view.isVisible
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Opens any chapter of the reader's list where it was left.
 *
 * The viewers are made for a neighbour: they keep their position in the list of pages, which means nothing in a chapter
 * further away. They would report whatever page is there as read, and the last one completes the chapter. A hidden
 * viewer instead starts over with the requested page, as it does when the reader opens.
 */
internal suspend fun ReaderViewModel.jumpTo(chapter: ReaderChapter) {
    if (state.value.isLoadingAdjacentChapter || chapter == state.value.currentChapter) return
    val pages = state.value.viewer?.pagesView() ?: return

    saveHistory()
    restartReadTimer()
    val previousPageIndex = chapterPageIndex
    chapterPageIndex = ReaderPanelRules.startPage(chapter.chapter.read, chapter.chapter.lastPageRead)
    pages.isVisible = false
    coroutineScope {
        launch {
            // A pager takes new chapters only once it has settled, and a hidden one no longer scrolls by itself
            while (pages.isGone) {
                pages.computeScroll()
                awaitFrame()
            }
        }
        loadAdjacent(chapter)
        if (state.value.currentChapter != chapter) {
            chapterPageIndex = previousPageIndex
            pages.isVisible = true
        }
    }
}

/** The view whose visibility tells the viewer whether it has been laid out. */
private fun Viewer.pagesView(): View? = when (this) {
    is PagerViewer -> pager
    is WebtoonViewer -> recycler
    else -> null
}
