package mihon.dualscreen.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.R2LPagerViewer
import mihon.dualscreen.display.DisplayArrangement
import tachiyomi.presentation.core.components.CombinedCircularProgressIndicator

/**
 * The page next to the one on the main display, with the image settings and colours of the reader. A tap turns two
 * pages. It follows the items of the pager instead of page numbers, so it also knows split pages and transitions.
 */
@Composable
internal fun CompanionPage(
    viewer: PagerViewer,
    arrangement: DisplayArrangement,
    brightness: Int,
    onControls: () -> Unit,
) {
    val pager = rememberPagerItems(viewer)
    val item = pager.companionItem(arrangement)
    LoadPages(listOf(pager.mainItem, item).filterIsInstance<ReaderPage>().distinct())

    CompanionSurface(viewer.activity, brightness, onControls) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                // An image takes the touches itself and reports its taps
                .clickable(interactionSource = null, indication = null, onClick = viewer::turnTwoPages),
            contentAlignment = Alignment.Center,
        ) {
            // The settings of the viewer have no state of their own, a new image reads them again
            key(item, pager.imageSettings) {
                when (item) {
                    is ReaderPage -> PageImage(viewer, item, onClick = viewer::turnTwoPages)
                    is ChapterTransition -> CompanionTransition(viewer.activity, item)
                    else -> CombinedCircularProgressIndicator(progress = { 0f })
                }
            }
        }
    }
}

private fun PagerViewer.turnTwoPages() {
    val items = items
    val target = CompanionPageRules.turnedPosition(
        position = pager.currentItem,
        chapters = items.map { (it as? ReaderPage)?.chapter?.chapter?.id },
        rightToLeft = this is R2LPagerViewer,
        completesChapter = { position ->
            val page = items[position] as? ReaderPage
            page != null && page !is InsertPage && page.index == page.chapter.pages?.lastIndex
        },
    )
    if (target != null) pager.setCurrentItem(target, config.usePageTransitions)
}
