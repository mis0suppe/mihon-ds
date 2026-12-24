package mihon.dualscreen.spread

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.view.ViewGroup
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerPageHolder
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerTransitionHolder
import eu.kanade.tachiyomi.widget.ViewPagerAdapter
import mihon.dualscreen.window.Halves
import okio.BufferedSource
import tachiyomi.core.common.util.system.ImageUtil

/** One item of the pager: two pages with the gap between them, a page on its own or a transition. */
@SuppressLint("ViewConstructor")
internal class SpreadView(
    context: Context,
    private val spreads: SpreadPager,
    override val item: Any,
) : ViewGroup(context), ViewPagerAdapter.PositionableView {

    private enum class Place { LEFT, RIGHT, MIDDLE, WHOLE }

    /** From left to right. */
    private val places: List<Pair<View, Place>>

    private var halves = Halves(0, 0)

    init {
        places = when (item) {
            is PageSpread -> pages(item)
            is ChapterTransition -> {
                val view = PagerTransitionHolder(context, spreads.viewer, item)
                listOf(view to if (hasGap) half(alone = true, first = true) else Place.WHOLE)
            }
            else -> error("No view for $item")
        }.sortedBy { it.second }
        places.forEach { addView(it.first) }
    }

    private val hasGap: Boolean
        get() = spreads.gap.size > 0

    private fun half(alone: Boolean, first: Boolean, offsetPage: Boolean = false): Place =
        when (SpreadRules.side(alone, first, spreads.rightToLeft, offsetPage)) {
            HalfSide.LEFT -> Place.LEFT
            HalfSide.RIGHT -> Place.RIGHT
        }

    private fun pages(item: PageSpread): List<Pair<View, Place>> {
        val second = item.second
        return when {
            // Nothing may disappear in the hinge
            item.wide && hasGap -> listOf(
                page(item.first, wide = true, side = ImageUtil.Side.LEFT) to Place.LEFT,
                page(item.first, wide = true, side = ImageUtil.Side.RIGHT) to Place.RIGHT,
            )
            item.wide -> listOf(page(item.first, wide = true) to Place.WHOLE)
            second != null -> listOf(
                page(item.first) to half(alone = false, first = true),
                page(second) to half(alone = false, first = false),
            )
            !hasGap && spreads.centerSinglePage -> listOf(page(item.first) to Place.MIDDLE)
            else -> listOf(page(item.first) to half(alone = true, first = true, offsetPage = item.offsetPage))
        }
    }

    private fun page(page: ReaderPage, wide: Boolean = false, side: ImageUtil.Side? = null) =
        SpreadPageHolder(context, spreads, page, wide, side)

    private val holders: List<SpreadPageHolder>
        get() = places.mapNotNull { it.first as? SpreadPageHolder }

    /** Moves the first zoomed page that can still move in this direction. */
    fun pan(step: Int): Boolean {
        val holder = if (step > 0) {
            holders.firstOrNull { it.canPanRight() }?.also { it.panRight() }
        } else {
            holders.lastOrNull { it.canPanLeft() }?.also { it.panLeft() }
        }
        return holder != null
    }

    /** The page at this position, or the nearest one. */
    fun pageAt(x: Float): ReaderPage? = holders
        .minByOrNull { maxOf(it.left - x, x - it.right, 0f) }
        ?.page

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)
        halves = currentHalves(width)
        val heightSpec = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        places.forEach { (view, place) ->
            val (from, to) = edges(place, width)
            view.measure(MeasureSpec.makeMeasureSpec(to - from, MeasureSpec.EXACTLY), heightSpec)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        // The viewer only knows where it is in the window after its first layout
        if (currentHalves(r - l) != halves) post(::requestLayout)
        places.forEach { (view, place) ->
            val (from, to) = edges(place, r - l)
            view.layout(from, 0, to, b - t)
        }
    }

    private fun currentHalves(width: Int): Halves {
        val location = IntArray(2)
        spreads.viewer.pager.getLocationInWindow(location)
        return spreads.gap.halves(width, location[0])
    }

    private fun edges(place: Place, width: Int): Pair<Int, Int> = when (place) {
        Place.LEFT -> 0 to halves.leftEnd
        Place.RIGHT -> halves.rightStart to width
        // As large as next to another page
        Place.MIDDLE -> width / 4 to width / 4 + width / 2
        Place.WHOLE -> 0 to width
    }
}

/** A page of the pager, or one half of a wide page. The settings for wide pages do not apply side by side. */
@SuppressLint("ViewConstructor")
internal class SpreadPageHolder(
    context: Context,
    private val spreads: SpreadPager,
    page: ReaderPage,
    private val wide: Boolean,
    private val side: ImageUtil.Side?,
) : PagerPageHolder(context, spreads.viewer, page) {

    /** A wide page is there to be seen as a whole. */
    override val zoomsLandscapeImage: Boolean get() = false

    /** The halves would be cropped on their own and get different sizes. */
    override val cropsBorders: Boolean get() = side == null && super.cropsBorders

    override fun process(page: ReaderPage, imageSource: BufferedSource): BufferedSource {
        if (side != null) return ImageUtil.splitInHalf(imageSource, side)
        if (!wide && ImageUtil.isWideImage(imageSource)) spreads.onWidePage(page)
        return imageSource
    }
}
