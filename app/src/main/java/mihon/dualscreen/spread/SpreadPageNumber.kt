package mihon.dualscreen.spread

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.reader.ReaderPageIndicator
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import mihon.dualscreen.guided.guidedReading

/** Hook for the reader: upstream's page number, with the panel in guided reading, or both visible pages. */
@Composable
fun ReaderPageNumber(state: ReaderViewModel.State, modifier: Modifier = Modifier) {
    val spreads = (state.viewer as? SpreadViewer)?.spreads
    val item = spreads?.visible?.collectAsState()?.value
    if (item == null) {
        val guided = (state.viewer as? PagerViewer)?.activity?.guidedReading?.page?.collectAsState()?.value
        val panel = guided?.steps?.panel
        if (panel != null && state.currentPage > 0 && state.totalPages > 0) {
            val text = "${state.currentPage} / ${state.totalPages} · ${panel + 1}/${guided.steps.count}"
            Box(modifier) { OutlinedText(text) }
            return
        }
        ReaderPageIndicator(currentPage = state.currentPage, totalPages = state.totalPages, modifier = modifier)
        return
    }

    val text = item.spread.label(count = item.chapter.pages?.size ?: return)
    // The middle of the window may be a hinge
    val hasGap = spreads.gap.size > 0
    Box(modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth(if (hasGap) 0.5f else 1f)
                .align(if (spreads.rightToLeft) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft),
        ) {
            OutlinedText(text)
        }
    }
}

/** Like upstream's `ReaderPageIndicator`. */
@Composable
private fun OutlinedText(text: String) {
    val style = TextStyle(
        color = Color(235, 235, 235),
        fontSize = MaterialTheme.typography.bodySmall.fontSize,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
    )
    Text(text, style = style.copy(color = Color(45, 45, 45), drawStyle = Stroke(width = 4f)))
    Text(text, style = style)
}
