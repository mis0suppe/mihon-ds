package mihon.dualscreen.guided

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.GestureDetector
import android.view.MotionEvent
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView
import eu.kanade.tachiyomi.util.system.animatorDurationScale

/**
 * Zooms the image view of a page to one panel after the other.
 *
 * A panel in focus cannot be moved with one finger, so a swipe turns the page as if the picture were not zoomed.
 * Zooming by hand would not work like that. So a second finger or a double tap lets the picture go, until the next
 * panel takes the focus.
 */
@SuppressLint("ClickableViewAccessibility")
internal class PanelFocus(
    private val image: SubsamplingScaleImageView,
    private val preferences: GuidedReadingPreferences,
) {
    private val backdrop = Backdrop(image)

    /** The panel in focus, or null when the user moves the picture. */
    private var panel: PanelBox? = null

    /** The middle of the view may lie anywhere on the picture. Upstream only allows it where the picture fills it. */
    private var isCentered = false
    private var isInterrupted = false

    /** The scale at the start of a double tap. */
    private var doubleTapScale: Float? = null

    private val gestures = GestureDetector(
        image.context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                letGo()
                if (isCentered) doubleTapScale = image.scale
                return true
            }
        },
    )

    private val duration: Long
        get() = (preferences.focusMillis.get() * image.context.animatorDurationScale).toLong()

    init {
        // Comes before the view itself, which decides on the same event what the gesture does
        image.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) letGo()
            gestures.onTouchEvent(event)
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                onGestureEnd()
            }
            false
        }
    }

    fun focus(target: PanelBox, animate: Boolean) {
        val isFirst = panel == null
        panel = target
        isInterrupted = false
        val millis = if (animate) duration else 0
        backdrop.show(target, preferences.backdropAlpha, millis)
        if (millis == 0L) {
            hold(target.scale, target.center)
        } else if (isFirst) {
            hold(image.scale, image.center ?: target.center)
            // Holding moves the picture until it is drawn, and an animation would start from there
            image.postOnAnimation { image.postOnAnimation { if (panel === target) animateTo(target) } }
        } else {
            animateTo(target)
        }
    }

    /** After a change in the settings. The picture stays where it is. */
    fun updateBackdrop() {
        panel?.let { backdrop.show(it, preferences.backdropAlpha, millis = 0) }
    }

    /** Leaves the view as upstream made it. */
    fun release() {
        panel = null
        isCentered = false
        image.setOnTouchListener(null)
        backdrop.hide()
        image.isPanEnabled = true
        image.setPanLimit(SubsamplingScaleImageView.PAN_LIMIT_INSIDE)
        image.resetScaleAndCenter()
    }

    private fun hold(scale: Float, center: PointF) {
        isCentered = true
        image.setPanLimit(SubsamplingScaleImageView.PAN_LIMIT_CENTER)
        image.isPanEnabled = false
        image.setScaleAndCenter(scale, center)
    }

    private fun letGo() {
        if (panel == null) return
        panel = null
        backdrop.hide()
        image.isPanEnabled = true
    }

    private fun onGestureEnd() {
        val focused = panel
        if (focused != null) {
            if (isInterrupted) image.post { if (panel === focused) animateTo(focused) }
            return
        }
        if (!isCentered) return
        // Moving the finger after a double tap zooms at once
        val isDoubleTap = doubleTapScale == image.scale
        doubleTapScale = null
        val scale = when {
            !isDoubleTap -> image.scale
            image.scale <= image.minScale * DOUBLE_TAP_SCALE * 0.9f -> image.minScale * DOUBLE_TAP_SCALE
            else -> image.minScale
        }
        // The view may have started an animation of its own on the same event
        image.post { if (panel == null) settle(scale) }
    }

    /** Moves the picture to where upstream allows it, so that its limits can apply again. */
    private fun settle(scale: Float) {
        val center = image.center ?: return
        fun inside(position: Float, size: Int, view: Int): Float {
            val visible = view / scale / 2
            return if (visible * 2 >= size) size / 2f else position.coerceIn(visible, size - visible)
        }
        center.set(
            inside(center.x, image.sWidth, image.width),
            inside(center.y, image.sHeight, image.height),
        )
        image.animateScaleAndCenter(scale, center)
            ?.withDuration(duration.coerceAtLeast(1))
            ?.withInterruptible(true)
            ?.withOnAnimationEventListener(
                object : SubsamplingScaleImageView.DefaultOnAnimationEventListener() {
                    override fun onComplete() {
                        if (panel != null) return
                        isCentered = false
                        image.setPanLimit(SubsamplingScaleImageView.PAN_LIMIT_INSIDE)
                    }
                },
            )
            ?.start()
    }

    private fun animateTo(target: PanelBox) {
        isInterrupted = false
        image.animateScaleAndCenter(target.scale, target.center)
            ?.withDuration(duration.coerceAtLeast(1))
            ?.withInterruptible(true)
            ?.withOnAnimationEventListener(
                object : SubsamplingScaleImageView.DefaultOnAnimationEventListener() {
                    override fun onInterruptedByUser() {
                        isInterrupted = true
                    }
                },
            )
            ?.start()
    }

    private val PanelBox.scale: Float
        get() = minOf(image.width / (width * PADDING), image.height / (height * PADDING))
            .coerceIn(image.minScale, image.maxScale)

    private val PanelBox.center: PointF
        get() = PointF((left + right) / 2, (top + bottom) / 2)

    private companion object {
        const val PADDING = 1.12f

        /** Compared to the whole page, as upstream sets it. */
        const val DOUBLE_TAP_SCALE = 2
    }
}

private val GuidedReadingPreferences.backdropAlpha: Int
    get() = PanelBackdrop.alpha(darkens.get(), backdropStrength.get())

/** Darkens everything around a panel. It asks the view where the panel is, so both move together. */
private class Backdrop(private val image: SubsamplingScaleImageView) : Drawable() {
    private val paint = Paint()
    private val from = RectF()
    private val to = RectF()
    private val shown = RectF()
    private var fromAlpha = 0
    private var toAlpha = 0
    private var start = 0L
    private var duration = 0L
    private var isShown = false

    private val progress: Float
        get() {
            val time = (SystemClock.uptimeMillis() - start) / duration.coerceAtLeast(1).toFloat()
            // The same curve as the view
            return when {
                time >= 1 -> 1f
                time < 0.5f -> 2 * time * time
                else -> 1 - 2 * (1 - time) * (1 - time)
            }
        }

    fun show(panel: PanelBox, alpha: Int, millis: Long) {
        val isNew = !isShown
        if (isNew) from.set(0f, 0f, image.sWidth.toFloat(), image.sHeight.toFloat()) else from.set(shown)
        fromAlpha = if (isNew) 0 else paint.alpha
        to.set(panel.left, panel.top, panel.right, panel.bottom)
        toAlpha = alpha
        start = SystemClock.uptimeMillis()
        duration = millis
        if (isNew) image.overlay.add(this)
        isShown = true
        image.invalidate()
    }

    fun hide() {
        isShown = false
        image.overlay.remove(this)
    }

    override fun draw(canvas: Canvas) {
        val done = progress
        fun between(a: Float, b: Float) = a + (b - a) * done
        shown.set(
            between(from.left, to.left),
            between(from.top, to.top),
            between(from.right, to.right),
            between(from.bottom, to.bottom),
        )
        paint.alpha = between(fromAlpha.toFloat(), toAlpha.toFloat()).toInt()
        val topLeft = image.sourceToViewCoord(shown.left, shown.top) ?: return
        val bottomRight = image.sourceToViewCoord(shown.right, shown.bottom) ?: return
        canvas.save()
        canvas.clipOutRect(topLeft.x, topLeft.y, bottomRight.x, bottomRight.y)
        canvas.drawRect(0f, 0f, image.width.toFloat(), image.height.toFloat(), paint)
        canvas.restore()
        if (done < 1) image.postInvalidateOnAnimation()
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
