package mihon.dualscreen.guided

import kotlin.math.ceil

/** A part of a page, scaled to fit into the middle of the square that the model takes. */
internal data class Letterbox(val left: Float, val top: Float, val width: Float, val height: Float) {
    val scale get() = DetectionRules.INPUT_SIZE / maxOf(width, height)
    val padX get() = (DetectionRules.INPUT_SIZE - width * scale) / 2
    val padY get() = (DetectionRules.INPUT_SIZE - height * scale) / 2

    fun toPageX(x: Float) = left + ((x - padX) / scale).coerceIn(0f, width)

    fun toPageY(y: Float) = top + ((y - padY) / scale).coerceIn(0f, height)
}

/** What happens to a page before the model sees it, and to the boxes that come out. */
internal object DetectionRules {

    /** Width and height of the picture that the model takes. */
    const val INPUT_SIZE = 640

    /** The model puts out rows of left, top, right, bottom, confidence and class. */
    const val MAX_PANELS = 300
    const val PANEL_FIELDS = 6

    private const val PANEL_CLASS = 0
    private const val MIN_CONFIDENCE = 0.25f
    private const val MAX_OVERLAP = 0.5f

    private const val WHITE = 230
    private const val BLACK = 25
    private const val MAX_DUST = 0.005f
    private const val KEPT_MARGIN = 2
    private const val MIN_MARGINS = 0.03f

    /** The page only has to be about twice as large as the model's picture. A long strip keeps its short side. */
    fun sampleSize(width: Int, height: Int): Int {
        var size = 1
        while (
            maxOf(width, height) / (size * 2) >= INPUT_SIZE * 2 &&
            minOf(width, height) / (size * 2) >= INPUT_SIZE / 2
        ) {
            size *= 2
        }
        return size
    }

    /** The panels in the [output] of the model, in pixels of the whole page, the most certain ones first. */
    fun panels(output: FloatArray, letterbox: Letterbox): List<PanelBox> {
        val rows = output.asList().chunked(PANEL_FIELDS)
            .filter { it[4] >= MIN_CONFIDENCE && it[5].toInt() == PANEL_CLASS }
        // Depending on how a model was exported, its boxes go from 0 to 1 or over the pixels of its picture
        val unit = if (rows.all { row -> row.take(4).all { it in -0.1f..1.1f } }) INPUT_SIZE.toFloat() else 1f
        val kept = mutableListOf<PanelBox>()
        rows
            .map {
                PanelBox(
                    left = letterbox.toPageX(it[0] * unit),
                    top = letterbox.toPageY(it[1] * unit),
                    right = letterbox.toPageX(it[2] * unit),
                    bottom = letterbox.toPageY(it[3] * unit),
                    confidence = it[4],
                )
            }
            .filter { it.width > 0 && it.height > 0 }
            .sortedByDescending { it.confidence }
            .forEach { box -> if (kept.none { it.overlap(box) > MAX_OVERLAP }) kept += box }
        return kept
    }

    /**
     * The part of the [page] inside its white or black margins, or null when there is little to leave out. The model
     * finds more panels without margins.
     *
     * @param pixels The picture for the model with the whole [page] in it.
     */
    fun withoutMargins(pixels: IntArray, page: Letterbox): Letterbox? {
        // The outermost pixels are mixed with what lies beside the page
        var left = ceil(page.padX).toInt() + 1
        var top = ceil(page.padY).toInt() + 1
        var right = INPUT_SIZE - left
        var bottom = INPUT_SIZE - top
        val whole = Area(left, top, right, bottom)

        fun column(x: Int) = shade(top..<bottom) { y -> pixels[y * INPUT_SIZE + x] }
        fun row(y: Int) = shade(left..<right) { x -> pixels[y * INPUT_SIZE + x] }

        left = (left..<right).endOfMargin(::column) ?: return null
        right = (left..<right).reversed().endOfMargin(::column)?.plus(1) ?: return null
        top = (top..<bottom).endOfMargin(::row) ?: return null
        bottom = (top..<bottom).reversed().endOfMargin(::row)?.plus(1) ?: return null

        val part = Area(
            left = maxOf(left - KEPT_MARGIN, whole.left),
            top = maxOf(top - KEPT_MARGIN, whole.top),
            right = minOf(right + KEPT_MARGIN, whole.right),
            bottom = minOf(bottom + KEPT_MARGIN, whole.bottom),
        )
        val narrower = part.width < whole.width * (1 - MIN_MARGINS)
        val lower = part.height < whole.height * (1 - MIN_MARGINS)
        if (!narrower && !lower) return null
        val x = page.toPageX(part.left.toFloat())
        val y = page.toPageY(part.top.toFloat())
        return Letterbox(x, y, page.toPageX(part.right.toFloat()) - x, page.toPageY(part.bottom.toFloat()) - y)
    }

    private class Area(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width get() = right - left
        val height get() = bottom - top
    }

    private enum class Shade { WHITE, BLACK }

    /** The first line that has not the shade of the outermost one. Null when all have it. */
    private fun IntProgression.endOfMargin(shadeOf: (Int) -> Shade?): Int? {
        val margin = shadeOf(first)
        return if (margin == null) first else firstOrNull { shadeOf(it) != margin }
    }

    private fun shade(line: IntRange, pixel: (Int) -> Int): Shade? {
        val length = line.last - line.first + 1
        val dust = length * MAX_DUST
        val white = line.count { brightness(pixel(it)) >= WHITE }
        if (length - white <= dust) return Shade.WHITE
        val black = line.count { brightness(pixel(it)) <= BLACK }
        return if (length - black <= dust) Shade.BLACK else null
    }

    private fun brightness(color: Int) = ((color shr 16 and 0xFF) + (color shr 8 and 0xFF) + (color and 0xFF)) / 3
}
