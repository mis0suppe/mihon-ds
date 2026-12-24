package mihon.dualscreen.reader

import android.database.DataSetObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.children
import androidx.viewpager.widget.DirectionalViewPager
import androidx.viewpager.widget.ViewPager
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderPageImageView
import eu.kanade.tachiyomi.ui.reader.viewer.pager.L2RPagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewerAdapter
import eu.kanade.tachiyomi.ui.reader.viewer.pager.R2LPagerViewer
import mihon.dualscreen.display.DisplayArrangement
import mihon.dualscreen.guided.keepsPagesWhole
import okio.BufferedSource
import tachiyomi.core.common.util.system.ImageUtil

/** Pages, halves of split pages and transitions from left to right. */
internal val PagerViewer.items: List<Any>
    get() = (pager.adapter as? PagerViewerAdapter)?.items.orEmpty()

/**
 * Reports changes of the items and the position until the returned function is called.
 *
 * @param onRebuilt A setting made the pager build all its pages again.
 */
internal fun PagerViewer.observeItems(onChanged: () -> Unit, onRebuilt: () -> Unit): () -> Unit {
    val adapter = pager.adapter
    val onPage = object : ViewPager.SimpleOnPageChangeListener() {
        override fun onPageSelected(position: Int) = onChanged()
    }
    val onItems = object : DataSetObserver() {
        override fun onChanged() = onChanged.invoke()
    }
    val onAdapter = DirectionalViewPager.OnAdapterChangeListener { _, _, _ -> onRebuilt() }
    pager.addOnPageChangeListener(onPage)
    pager.addOnAdapterChangeListener(onAdapter)
    adapter?.registerDataSetObserver(onItems)
    return {
        pager.removeOnPageChangeListener(onPage)
        pager.removeOnAdapterChangeListener(onAdapter)
        adapter?.unregisterDataSetObserver(onItems)
    }
}

/**
 * The settings that turn a page into the picture that the pager shows.
 *
 * @param rotation Degrees to the right for a wide page, or null to leave it as it is.
 * @param firstHalf The half of a wide page that comes first, or null when wide pages are not split.
 */
internal data class PictureSettings(
    val cropBorders: Boolean,
    val rotation: Int?,
    val firstHalf: ImageUtil.Side?,
) {
    /** How far [process] turns this page to the right, in degrees. */
    fun turn(source: BufferedSource): Int = rotation?.takeIf { ImageUtil.isWideImage(source) } ?: 0

    /** What `PagerPageHolder` does. The pager itself adds the [second] half of a split page to its items. */
    fun process(source: BufferedSource, second: Boolean): BufferedSource = when {
        rotation != null -> when (val turn = turn(source)) {
            0 -> source
            else -> ImageUtil.rotateImage(source, turn.toFloat())
        }
        firstHalf != null && (second || ImageUtil.isWideImage(source)) -> {
            val left = (firstHalf == ImageUtil.Side.LEFT) != second
            ImageUtil.splitInHalf(source, if (left) ImageUtil.Side.LEFT else ImageUtil.Side.RIGHT)
        }
        else -> source
    }
}

internal val PagerViewer.pictureSettings: PictureSettings
    get() {
        val rotates = config.dualPageRotateToFit && !keepsPagesWhole
        val splits = config.dualPageSplit && !config.dualPageRotateToFit && !keepsPagesWhole
        val leftFirst = CompanionPageRules.showsLeftHalf(
            second = false,
            leftToRight = this is L2RPagerViewer,
            inverted = config.dualPageInvert,
        )
        return PictureSettings(
            cropBorders = config.imageCropBorders,
            rotation = (if (config.dualPageRotateToFitInvert) -90 else 90).takeIf { rotates },
            firstHalf = (if (leftFirst) ImageUtil.Side.LEFT else ImageUtil.Side.RIGHT)
                .takeIf { splits },
        )
    }

/** The view that zooms and moves the picture. An animated picture has none. */
internal val ReaderPageImageView.zoomableImage: SubsamplingScaleImageView?
    get() = children.filterIsInstance<SubsamplingScaleImageView>().firstOrNull()

/** Makes the items and the position of the pager readable for a composition. */
internal class PagerItems(private val viewer: PagerViewer) {
    private var changes by mutableIntStateOf(0)

    /** Changes when a setting makes the pager build all its pages again. */
    var imageSettings by mutableIntStateOf(0)
        private set

    val mainItem: Any?
        get() {
            changes
            return viewer.items.getOrNull(viewer.pager.currentItem)
        }

    fun companionItem(arrangement: DisplayArrangement): Any? {
        changes
        val items = viewer.items
        val current = viewer.pager.currentItem
        return CompanionPageRules
            .companionPosition(current, items.size, arrangement, viewer is R2LPagerViewer)
            ?.let(items::get)
            // Beyond a transition there is nothing until the other chapter is loaded, or nothing at all
            ?: items.getOrNull(current) as? ChapterTransition
    }

    fun observe(): () -> Unit {
        val stop = viewer.observeItems(onChanged = { changes++ }, onRebuilt = { imageSettings++ })
        // Whatever happened since the first composition
        changes++
        return stop
    }
}

@Composable
internal fun rememberPagerItems(viewer: PagerViewer): PagerItems {
    val items = remember(viewer) { PagerItems(viewer) }
    DisposableEffect(items) {
        val stop = items.observe()
        onDispose { stop() }
    }
    return items
}
