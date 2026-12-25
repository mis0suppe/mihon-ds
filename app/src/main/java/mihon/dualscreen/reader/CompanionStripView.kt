package mihon.dualscreen.reader

import android.content.Context
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.children
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.WebtoonLayoutManager
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.databinding.ReaderErrorBinding
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderPageImageView
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderProgressIndicator
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonAdapter
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonTransitionHolder
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import eu.kanade.tachiyomi.util.system.dpToPx
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import okio.Buffer
import okio.BufferedSource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR

/**
 * A second list over the items of [viewer]. Its padding is as high as the list itself, so all that is left of the
 * content area is a line at the edge towards the main display. The strip can therefore end anywhere on this display,
 * where a normal list would stop scrolling and repeat what the main display shows.
 *
 * @param follows Whether it shows the part after the main display or the part before it.
 */
internal class CompanionStripView(
    context: Context,
    val viewer: WebtoonViewer,
    private val follows: Boolean,
) : RecyclerView(context) {

    private val main = viewer.recycler
    private val mainAdapter = main.adapter as WebtoonAdapter
    private val strip = WebtoonLayoutManager(context, extraLayoutSpace = resources.displayMetrics.heightPixels / 2)
    private val scope = MainScope()
    private var scrollRest = 0f

    /** False while there is nothing to show, or only the rest of [lastTransition]. */
    var isFilled by mutableStateOf(false)
        private set

    /** Where the strip begins or ends, null while the chapter is loading. */
    var lastTransition by mutableStateOf<ChapterTransition?>(null)
        private set

    /** The pages laid out here, from the edge towards the main display. */
    var pages by mutableStateOf(emptyList<ReaderPage>())
        private set

    /** The pages laid out on the main display, those the user sees first. */
    var mainPages by mutableStateOf(emptyList<ReaderPage>())
        private set

    /** The last page of the current chapter while its end is visible here. */
    var finishedPage by mutableStateOf<ReaderPage?>(null)
        private set

    private val sidePadding: Int
        get() = width * viewer.config.sidePadding / 100

    private val onMainScroll = object : OnScrollListener() {
        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) = follow()
    }

    // Zoom and new layouts of the main display do not scroll it, and an image that arrives moves the strip here
    private val onDraw = ViewTreeObserver.OnPreDrawListener {
        follow()
        true
    }

    private val onItems = object : AdapterDataObserver() {
        override fun onChanged() = pagesAdapter.notifyDataSetChanged()

        // Only sent when the image settings have changed, for the pages near the main display
        override fun onItemRangeChanged(positionStart: Int, itemCount: Int) =
            pagesAdapter.notifyItemRangeChanged(0, pagesAdapter.itemCount)

        override fun onItemRangeInserted(positionStart: Int, itemCount: Int) =
            pagesAdapter.notifyItemRangeInserted(positionStart, itemCount)

        override fun onItemRangeRemoved(positionStart: Int, itemCount: Int) =
            pagesAdapter.notifyItemRangeRemoved(positionStart, itemCount)

        override fun onItemRangeMoved(fromPosition: Int, toPosition: Int, itemCount: Int) =
            pagesAdapter.notifyItemMoved(fromPosition, toPosition)
    }

    private val pagesAdapter = PagesAdapter()

    init {
        clipToPadding = false
        itemAnimator = null
        // Every image is already decoded once for the main display
        setItemViewCacheSize(0)
        layoutManager = strip
        adapter = pagesAdapter
        mainAdapter.registerAdapterDataObserver(onItems)
        main.addOnScrollListener(onMainScroll)
    }

    fun release() {
        main.removeOnScrollListener(onMainScroll)
        mainAdapter.unregisterAdapterDataObserver(onItems)
        adapter = null
        scope.cancel()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(onDraw)
        // Not the list's own observer: it loses the listener when the viewer leaves the window first
        viewer.activity.window.decorView.viewTreeObserver.addOnPreDrawListener(onDraw)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(onDraw)
        viewer.activity.window.decorView.viewTreeObserver.removeOnPreDrawListener(onDraw)
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val height = MeasureSpec.getSize(heightSpec)
        setPadding(0, if (follows) 0 else height, 0, if (follows) height else 0)
        super.onMeasure(widthSpec, heightSpec)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // The side padding of the pages depends on the width
        if (oldw != 0 && w != oldw) post { pagesAdapter.notifyItemRangeChanged(0, pagesAdapter.itemCount) }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        // Compose lays this view out while it draws, so an image that gets its height then is too late for onDraw
        post(::follow)
    }

    /** Touches are handled around this view, a list that scrolls by itself would lose the main display. */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean = false

    /** Moves the strip to where the main display ends. Does nothing when it is already there. */
    private fun follow() {
        // Until both lists are laid out again, their positions do not belong to the same items
        if (height == 0 || hasPendingAdapterUpdates() || main.hasPendingAdapterUpdates()) return

        val items = mainAdapter.items
        val place = CompanionStripRules.placeAt(mainEdge(), main.children.mapNotNull(main::stripItem).toList())
        val item = place?.let { items.getOrNull(it.position) }
        if (place == null || item == null) {
            show(filled = false, transition = null)
            return
        }

        val transition = item as? ChapterTransition
        val usedUp = CompanionStripRules.isUsedUp(place, items.size, follows, transition != null)
        show(filled = !usedUp, transition = transition.takeIf { usedUp })

        val child = strip.findViewByPosition(place.position)
        if (child == null) {
            // The next layout knows its height, the drawing after it corrects the rest
            strip.scrollToPositionWithOffset(place.position, 0)
        } else {
            val offset = CompanionStripRules.offsetOf(place, child.height, child.gapBelow)
            val distance = child.top + offset - paddingTop
            if (distance != 0) scrollBy(0, distance)
        }
        update()
    }

    private fun show(filled: Boolean, transition: ChapterTransition?) {
        isFilled = filled
        lastTransition = transition
        isInvisible = !filled
        if (!filled) finishedPage = null
    }

    private fun update() {
        val holders = children.mapNotNull { getChildViewHolder(it) as? PageHolder }.toList()
        pages = holders.mapNotNull { it.page }.let { if (follows) it else it.asReversed() }
        mainPages = findMainPages()
        val lastPage = viewer.activity.viewModel.state.value.currentChapter?.pages?.lastOrNull()
        finishedPage = holders
            .find { it.page != null && it.page == lastPage && it.isLoaded }
            ?.takeIf { follows && isFilled && CompanionStripRules.endIsShown(it.itemView.bottom, height) }
            ?.page
    }

    private fun mainEdge(): Float = CompanionStripRules.edgeInStrip(
        edge = if (follows) viewer.getView().height.toFloat() else 0f,
        y = main.y,
        pivot = main.pivotY,
        scale = main.scaleY,
    )

    private fun findMainPages(): List<ReaderPage> {
        val (visible, hidden) = main.children.partition { it.bottom > 0 && it.top < main.height }
        return (visible + hidden)
            .mapNotNull { mainAdapter.items.getOrNull(main.getChildLayoutPosition(it)) as? ReaderPage }
    }

    fun scrollMainBy(distance: Float) {
        val exact = toMain(distance) + scrollRest
        scrollRest = exact - exact.toInt()
        main.scrollBy(0, exact.toInt())
    }

    fun flingMain(velocity: Float) {
        main.fling(0, toMain(velocity).toInt())
    }

    /** Returns whether the main display was still scrolling. */
    fun stopMain(): Boolean {
        scrollRest = 0f
        if (main.scrollState == SCROLL_STATE_IDLE) return false
        main.stopScroll()
        return true
    }

    private fun toMain(distance: Float) = CompanionStripRules.mainDistance(
        distance = distance,
        mainWidth = main.width - 2 * main.sidePaddingPixels,
        stripWidth = width - 2 * sidePadding,
    )

    fun itemAt(x: Float, y: Float): Any? =
        findChildViewUnder(x, y)?.let { mainAdapter.items.getOrNull(getChildLayoutPosition(it)) }

    /** Loads a failed page or chapter again. Returns false when there is none. */
    fun retryAt(x: Float, y: Float): Boolean {
        val holder = findChildViewUnder(x, y)?.let(::getChildViewHolder)
        if (holder is PageHolder) return holder.retry()
        val chapter = (itemAt(x, y) as? ChapterTransition)?.to ?: return false
        if (chapter.state !is ReaderChapter.State.Error) return false
        viewer.activity.requestPreloadChapter(chapter)
        return true
    }

    private inner class PagesAdapter : Adapter<ViewHolder>() {

        override fun getItemCount(): Int = mainAdapter.itemCount

        override fun getItemViewType(position: Int): Int =
            if (mainAdapter.items[position] is ReaderPage) PAGE else TRANSITION

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            return if (viewType == PAGE) {
                PageHolder(ReaderPageImageView(context, isWebtoon = true))
            } else {
                WebtoonTransitionHolder(LinearLayout(context), viewer)
            }
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            when (holder) {
                is PageHolder -> holder.bind(mainAdapter.items[position] as ReaderPage)
                is WebtoonTransitionHolder -> holder.bind(mainAdapter.items[position] as ChapterTransition)
            }
        }

        override fun onViewRecycled(holder: ViewHolder) {
            when (holder) {
                is PageHolder -> holder.recycle()
                is WebtoonTransitionHolder -> holder.recycle()
            }
        }
    }

    /** What `WebtoonPageHolder` does, but sized for this display and without loading the page. */
    private inner class PageHolder(private val image: ReaderPageImageView) : ViewHolder(image) {

        var page: ReaderPage? = null
            private set

        var isLoaded = false
            private set

        private var job: Job? = null
        private var error: ReaderErrorBinding? = null
        private val progress = ReaderProgressIndicator(context)

        /** Gives the page a height until the image has one. */
        private val placeholder = FrameLayout(context).apply { addView(progress) }

        init {
            image.addView(placeholder, MATCH_PARENT, height)
            image.onImageLoaded = {
                isLoaded = true
                placeholder.isVisible = false
                removeError()
            }
            image.onImageLoadError = ::showError
        }

        fun bind(page: ReaderPage) {
            this.page = page
            isLoaded = false
            image.contentDescription = context.stringResource(MR.strings.chapter_progress, page.number)
            image.layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                marginStart = sidePadding
                marginEnd = sidePadding
                if (!viewer.isContinuous) bottomMargin = PAGE_GAP_DP.dpToPx
            }
            job?.cancel()
            job = scope.launch { page.statusFlow.collectLatest { show(page, it) } }
        }

        fun recycle() {
            job?.cancel()
            page = null
            isLoaded = false
            image.recycle()
            showProgress()
        }

        fun retry(): Boolean {
            val failed = page.takeIf { error != null } ?: return false
            failed.chapter.pageLoader?.retryPage(failed)
            return true
        }

        private suspend fun show(page: ReaderPage, status: Page.State) {
            when (status) {
                Page.State.Ready -> try {
                    showImage(page)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    logcat(LogPriority.ERROR, e)
                    showError(e)
                }
                is Page.State.Error -> showError(status.error)
                Page.State.DownloadImage -> {
                    showProgress()
                    page.progressFlow.collect(progress::setProgress)
                }
                else -> showProgress()
            }
        }

        private suspend fun showImage(page: ReaderPage) {
            val stream = page.stream ?: return
            val buffer = withContext(Dispatchers.IO) { stream().use { Buffer().readFrom(it) } }
            val (source, animated) = withContext(Dispatchers.Default) {
                val source = viewer.process(buffer)
                source to ImageUtil.isAnimatedAndSupported(source)
            }
            image.setImage(
                source,
                animated,
                ReaderPageImageView.Config(
                    zoomDuration = viewer.config.doubleTapAnimDuration,
                    minimumScaleType = SubsamplingScaleImageView.SCALE_TYPE_FIT_WIDTH,
                    cropBorders = viewer.config.imageCropBorders,
                ),
            )
        }

        private fun showProgress() {
            progress.setProgress(0)
            placeholder.isVisible = true
            removeError()
        }

        /** The buttons get no touches of their own, a tap anywhere on the page tries again. */
        private fun showError(cause: Throwable?) {
            placeholder.isVisible = false
            removeError()
            error = ReaderErrorBinding.inflate(LayoutInflater.from(context), image, true).apply {
                root.layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, this@CompanionStripView.height * 4 / 5)
                errorMessage.text = cause?.let { with(context) { it.formattedMessage } }
                    ?: context.stringResource(MR.strings.decode_image_error)
            }
        }

        private fun removeError() {
            error?.let { image.removeView(it.root) }
            error = null
        }
    }
}

private const val PAGE = 0
private const val TRANSITION = 1

/** The same as in `WebtoonPageHolder`. */
private const val PAGE_GAP_DP = 15

private val View.gapBelow: Int
    get() = (layoutParams as ViewGroup.MarginLayoutParams).bottomMargin

private fun RecyclerView.stripItem(child: View): CompanionStripRules.Item? {
    val position = getChildLayoutPosition(child)
    if (position == RecyclerView.NO_POSITION) return null
    return CompanionStripRules.Item(position, child.top, child.height, child.gapBelow)
}

/** The same as in `WebtoonPageHolder`, where it is private. */
private fun WebtoonViewer.process(source: BufferedSource): BufferedSource = when {
    config.dualPageRotateToFit -> {
        if (!ImageUtil.isWideImage(source)) return source
        ImageUtil.rotateImage(source, if (config.dualPageRotateToFitInvert) -90f else 90f)
    }
    config.dualPageSplit && ImageUtil.isWideImage(source) ->
        ImageUtil.splitAndMerge(source, if (config.dualPageInvert) ImageUtil.Side.LEFT else ImageUtil.Side.RIGHT)
    else -> source
}
