package mihon.dualscreen.guided

/** A panel that was found on a page, in pixels of its picture. */
internal data class PanelBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val confidence: Float,
) {
    val width get() = right - left
    val height get() = bottom - top
    val area get() = width * height

    fun sharedArea(other: PanelBox): Float {
        val width = minOf(right, other.right) - maxOf(left, other.left)
        val height = minOf(bottom, other.bottom) - maxOf(top, other.top)
        return if (width > 0 && height > 0) width * height else 0f
    }

    /** The shared part of the area that both cover together, from 0 to 1. */
    fun overlap(other: PanelBox): Float {
        val shared = sharedArea(other)
        return if (shared > 0) shared / (area + other.area - shared) else 0f
    }
}

/**
 * The order in which the panels of a page are read. It cuts the page into rows, or into columns where no row goes
 * through, and does the same inside each part. So panels stacked next to a tall panel stay together.
 */
internal object PanelOrder {

    private const val MIN_SIZE = 8f

    private const val DUPLICATE_OVERLAP = 0.72f
    private const val DUPLICATE_COVERAGE = 0.9f
    private const val DUPLICATE_SIZE_RATIO = 0.65f

    /**
     * How much two parts may overlap, compared to the smaller panel. Clean cuts come first. The second pass takes a
     * staggered gutter for one, and does not let a figure that breaks its frame destroy a row.
     */
    private const val CLEAN_CUT = 0.05f
    private const val ROUGH_CUT = 0.2f

    /** How far a panel may reach over the middle of a wide page, compared to the page and to the panel itself. */
    private const val MIDDLE_OF_PAGE = 0.05f
    private const val MIDDLE_OF_PANEL = 0.2f

    /** How much lower than the highest panel one may be found and still begin next to it, compared to its height. */
    private const val TOP_EDGE_JITTER = 0.02f

    private const val MIN_STRIP_PANELS = 4
    private const val STRIP_SIZE_RATIO = 1.25f

    /** @param pageWidth The size of the picture is needed to tell two pages in one picture from a high page. */
    fun sort(panels: List<PanelBox>, pageWidth: Int, pageHeight: Int, rightToLeft: Boolean): List<PanelBox> {
        val valid = panels.filter { it.width >= MIN_SIZE && it.height >= MIN_SIZE }.withoutDuplicates()
        val halves = if (pageWidth > pageHeight) halves(valid, pageWidth) else null
        return halves?.inDirection(rightToLeft)?.flatMap { order(it, rightToLeft) } ?: order(valid, rightToLeft)
    }

    private fun List<PanelBox>.withoutDuplicates(): List<PanelBox> {
        val kept = mutableListOf<PanelBox>()
        sortedWith(compareByDescending<PanelBox> { it.confidence }.thenByDescending { it.area }).forEach { panel ->
            if (kept.none { isDuplicate(panel, it) }) kept += panel
        }
        return kept
    }

    private fun isDuplicate(a: PanelBox, b: PanelBox): Boolean {
        val smaller = minOf(a.area, b.area)
        val larger = maxOf(a.area, b.area)
        return a.overlap(b) >= DUPLICATE_OVERLAP ||
            (a.sharedArea(b) / smaller >= DUPLICATE_COVERAGE && smaller / larger >= DUPLICATE_SIZE_RATIO)
    }

    /** The left and the right page of two pages in one picture, or null when a panel lies across the middle. */
    private fun halves(panels: List<PanelBox>, pageWidth: Int): List<List<PanelBox>>? {
        val middle = pageWidth / 2f
        val across = panels.any {
            val beyond = minOf(middle - it.left, it.right - middle)
            beyond > minOf(pageWidth * MIDDLE_OF_PAGE, it.width * MIDDLE_OF_PANEL)
        }
        if (across) return null
        return panels.partition { it.left + it.right < pageWidth }.toList()
    }

    private fun order(panels: List<PanelBox>, rightToLeft: Boolean): List<PanelBox> {
        if (panels.size < 2) return panels
        for (tolerance in listOf(CLEAN_CUT, ROUGH_CUT)) {
            val rows = cut(panels, Axis.VERTICAL, tolerance)
            if (rows.size > 1) return orderRows(rows, rightToLeft)
            val columns = cut(panels, Axis.HORIZONTAL, tolerance)
            if (columns.size > 1) return columns.inDirection(rightToLeft).flatMap { order(it, rightToLeft) }
        }
        // Insets and interlocked panels. The larger one of two panels in the same corner holds the other one.
        // The edges are only found to within a few pixels, so the highest one alone does not decide.
        val top = panels.minOf { it.top }
        val first = panels.filter { it.top - top <= TOP_EDGE_JITTER * it.height }.minWith(
            compareBy({ if (rightToLeft) -it.right else it.left }, { -it.area }, { it.top }),
        )
        return listOf(first) + order(panels - first, rightToLeft)
    }

    private fun orderRows(rows: List<List<PanelBox>>, rightToLeft: Boolean): List<PanelBox> {
        val ordered = mutableListOf<PanelBox>()
        var next = 0
        while (next < rows.size) {
            val length = if (rightToLeft) stripLength(rows.drop(next)) else 0
            if (length >= MIN_STRIP_PANELS) {
                val strips = cut(rows.subList(next, next + length).flatten(), Axis.HORIZONTAL, CLEAN_CUT)
                strips.inDirection(rightToLeft).forEach { strip -> ordered += strip.sortedBy { it.top } }
                next += length
            } else {
                ordered += order(rows[next], rightToLeft)
                next++
            }
        }
        return ordered
    }

    /** How many of the [rows], from the first one on, look like the two strips of a 4-koma page. */
    private fun stripLength(rows: List<List<PanelBox>>): Int {
        var length = 0
        while (
            length < rows.size &&
            isEqualPair(rows[length]) &&
            cut(rows.take(length + 1).flatten(), Axis.HORIZONTAL, CLEAN_CUT).size == 2
        ) {
            length++
        }
        return length
    }

    private fun isEqualPair(row: List<PanelBox>): Boolean {
        if (row.size != 2) return false
        val (a, b) = row
        return maxOf(a.width, b.width) <= STRIP_SIZE_RATIO * minOf(a.width, b.width) &&
            maxOf(a.height, b.height) <= STRIP_SIZE_RATIO * minOf(a.height, b.height)
    }

    /** Cuts wherever each panel before the cut overlaps each one after it by at most [tolerance] of the smaller one. */
    private fun cut(panels: List<PanelBox>, axis: Axis, tolerance: Float): List<List<PanelBox>> {
        val sorted = panels.sortedBy { axis.start(it) + axis.end(it) }
        val cuts = (1..<sorted.size).filter { index ->
            val after = sorted.drop(index)
            sorted.take(index).all { a ->
                after.all { b -> axis.end(a) - axis.start(b) <= tolerance * minOf(axis.length(a), axis.length(b)) }
            }
        }
        return (listOf(0) + cuts + sorted.size).zipWithNext { from, to -> sorted.subList(from, to) }
    }

    private fun <T> List<T>.inDirection(rightToLeft: Boolean) = if (rightToLeft) reversed() else this

    private enum class Axis(val start: (PanelBox) -> Float, val end: (PanelBox) -> Float) {
        HORIZONTAL({ it.left }, { it.right }),
        VERTICAL({ it.top }, { it.bottom }),
        ;

        fun length(panel: PanelBox) = end(panel) - start(panel)
    }
}
