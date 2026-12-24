package mihon.dualscreen.guided

/** A page of [width] x [height] pixels, scaled to fit into the middle of the square that the model takes. */
internal data class Letterbox(val width: Int, val height: Int) {
    val scale get() = DetectionRules.INPUT_SIZE / maxOf(width, height).toFloat()
    val padX get() = (DetectionRules.INPUT_SIZE - width * scale) / 2
    val padY get() = (DetectionRules.INPUT_SIZE - height * scale) / 2

    fun toPageX(x: Float) = ((x - padX) / scale).coerceIn(0f, width.toFloat())

    fun toPageY(y: Float) = ((y - padY) / scale).coerceIn(0f, height.toFloat())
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

    /** The panels in the [output] of the model, in pixels of the page, the most certain ones first. */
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
}
