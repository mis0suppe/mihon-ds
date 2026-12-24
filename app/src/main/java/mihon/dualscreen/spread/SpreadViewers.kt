package mihon.dualscreen.spread

import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.L2RPagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.R2LPagerViewer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.yield

/** Hook for the reader: the viewer with two pages side by side, or null when the window shows one. */
fun spreadViewer(mode: ReadingMode, activity: ReaderActivity): Viewer? = when (mode) {
    ReadingMode.LEFT_TO_RIGHT -> activity.spreadGap?.let { L2RSpreadViewer(activity, it) }
    ReadingMode.RIGHT_TO_LEFT -> activity.spreadGap?.let { R2LSpreadViewer(activity, it) }
    else -> null
}

/** Emits when [spreadViewer] would choose another viewer than the current one. */
fun ReaderActivity.spreadViewerChanges(): Flow<Unit> = spreadGapChanges()
    .map {
        // The reader only takes away the loading indicator of its last viewer, so the first one gets its chapter before
        // it is replaced
        viewModel.state.first { it.viewerChapters != null }
        yield()
        spreadGap
    }
    .filter { gap ->
        when (val viewer = viewModel.state.value.viewer) {
            is SpreadViewer -> {
                if (gap != null) viewer.spreads.gap = gap
                gap == null
            }
            is L2RPagerViewer, is R2LPagerViewer -> gap != null
            else -> false
        }
    }
    .map {}

/**
 * A pager of upstream whose items are spreads instead of pages. Tap zones, keys and settings are the ones of the
 * pager. Its own adapter stays empty, [SpreadPager] takes over everything that depends on the items.
 */
internal interface SpreadViewer {
    val spreads: SpreadPager
}

private class L2RSpreadViewer(activity: ReaderActivity, gap: SpreadGap) : L2RPagerViewer(activity), SpreadViewer {
    override val spreads = SpreadPager(this, gap, rightToLeft = false)

    override fun setChapters(chapters: ViewerChapters) = spreads.setChapters(chapters)
    override fun moveToPage(page: ReaderPage) = spreads.moveToPage(page)
    override fun moveRight() = spreads.move(1)
    override fun moveLeft() = spreads.move(-1)

    override fun destroy() {
        super.destroy()
        spreads.destroy()
    }
}

private class R2LSpreadViewer(activity: ReaderActivity, gap: SpreadGap) : R2LPagerViewer(activity), SpreadViewer {
    override val spreads = SpreadPager(this, gap, rightToLeft = true)

    override fun setChapters(chapters: ViewerChapters) = spreads.setChapters(chapters)
    override fun moveToPage(page: ReaderPage) = spreads.moveToPage(page)
    override fun moveRight() = spreads.move(1)
    override fun moveLeft() = spreads.move(-1)

    override fun destroy() {
        super.destroy()
        spreads.destroy()
    }
}
