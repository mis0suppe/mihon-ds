package mihon.dualscreen.reader

import android.database.DataSetObserver
import androidx.viewpager.widget.DirectionalViewPager
import androidx.viewpager.widget.ViewPager
import eu.kanade.tachiyomi.ui.reader.viewer.pager.L2RPagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewerAdapter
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
 * @param rotation Degrees for a wide page, or null to leave it as it is.
 * @param firstHalf The half of a wide page that comes first, or null when wide pages are not split.
 */
internal data class PictureSettings(
    val cropBorders: Boolean,
    val rotation: Float?,
    val firstHalf: ImageUtil.Side?,
) {
    /** What `PagerPageHolder` does. The pager itself adds the [second] half of a split page to its items. */
    fun process(source: BufferedSource, second: Boolean): BufferedSource = when {
        rotation != null -> if (ImageUtil.isWideImage(source)) ImageUtil.rotateImage(source, rotation) else source
        firstHalf != null && (second || ImageUtil.isWideImage(source)) -> {
            val left = (firstHalf == ImageUtil.Side.LEFT) != second
            ImageUtil.splitInHalf(source, if (left) ImageUtil.Side.LEFT else ImageUtil.Side.RIGHT)
        }
        else -> source
    }
}

internal val PagerViewer.pictureSettings: PictureSettings
    get() {
        val leftFirst = CompanionPageRules.showsLeftHalf(
            second = false,
            leftToRight = this is L2RPagerViewer,
            inverted = config.dualPageInvert,
        )
        return PictureSettings(
            cropBorders = config.imageCropBorders,
            rotation = (if (config.dualPageRotateToFitInvert) -90f else 90f).takeIf { config.dualPageRotateToFit },
            firstHalf = (if (leftFirst) ImageUtil.Side.LEFT else ImageUtil.Side.RIGHT)
                .takeIf { config.dualPageSplit && !config.dualPageRotateToFit },
        )
    }
