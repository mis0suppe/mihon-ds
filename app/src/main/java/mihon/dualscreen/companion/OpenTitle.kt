package mihon.dualscreen.companion

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import eu.kanade.tachiyomi.ui.manga.MangaScreen

/** The title whose page is open on the companion. */
internal object OpenTitle {

    /** @param companion The screens of the companion, null without one. */
    fun of(companion: List<Screen>?): Long? =
        companion?.lastOrNull { it is MangaScreen }?.let { (it as MangaScreen).mangaId }
}

/**
 * Hook for the covers of the main display: a frame around the title that is open on the companion. The state is only
 * read while drawing, so that opening a title does not compose the whole grid again.
 */
@Composable
fun Modifier.openTitleFrame(mangaId: Long): Modifier {
    if (LocalOnCompanion.current) return this
    val color = MaterialTheme.colorScheme.primary
    return drawWithContent {
        drawContent()
        if (OpenTitle.of(CompanionBridge.companion?.navigator?.items) != mangaId) return@drawWithContent
        val line = 3.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(line / 2, line / 2),
            size = Size(size.width - line, size.height - line),
            cornerRadius = CornerRadius(4.dp.toPx()),
            style = Stroke(line),
        )
    }
}
