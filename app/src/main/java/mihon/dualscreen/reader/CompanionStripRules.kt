package mihon.dualscreen.reader

import mihon.dualscreen.display.DisplayArrangement
import kotlin.math.roundToInt

/**
 * How a place in the long strip is found again on a display of another size. The displays show the same items, so a
 * place is an item and a fraction of it. Pixels are only compared within one display.
 */
internal object CompanionStripRules {

    /** An item as it lies on a display. [gap] is the empty space below it. */
    data class Item(val position: Int, val top: Int, val content: Int, val gap: Int)

    /** A place in the item at [position]: how much of its content and of the gap below lies above, 0 to 1. */
    data class Place(val position: Int, val inContent: Float, val inGap: Float)

    /** Whether the second display shows the part after the main display. Otherwise it shows the part before it. */
    fun showsWhatFollows(arrangement: DisplayArrangement): Boolean =
        arrangement.companionPageOffset(rightToLeft = false) > 0

    /** Where the [edge] of the main display lies in the list, which is zoomed around its [pivot]. */
    fun edgeInStrip(edge: Float, y: Float, pivot: Float, scale: Float): Float = (edge - y - pivot) / scale + pivot

    /** The place at [edge], or null when there are no items. At a boundary it is the start of the item below. */
    fun placeAt(edge: Float, items: List<Item>): Place? {
        val item = items.find { edge < it.top + it.content + it.gap } ?: items.lastOrNull() ?: return null
        val distance = edge - item.top
        return Place(
            position = item.position,
            inContent = fraction(distance, item.content),
            inGap = fraction(distance - item.content, item.gap),
        )
    }

    private fun fraction(distance: Float, size: Int): Float = when {
        size > 0 -> (distance / size).coerceIn(0f, 1f)
        distance < 0 -> 0f
        else -> 1f
    }

    /** How far below the top of its item [place] is on a display where the item has these sizes. */
    fun offsetOf(place: Place, content: Int, gap: Int): Int =
        (place.inContent * content + place.inGap * gap).roundToInt()

    /** How far the main display has to scroll so that the strip follows a finger on the second one. */
    fun mainDistance(distance: Float, mainWidth: Int, stripWidth: Int): Float =
        if (mainWidth > 0 && stripWidth > 0) distance * mainWidth / stripWidth else distance

    /**
     * Whether nothing whole is left for the second display beyond [place]. A transition that the main display has
     * already cut counts as used up, its rest would only be half a sentence.
     */
    fun isUsedUp(place: Place, count: Int, follows: Boolean, transition: Boolean): Boolean = when {
        place.position != (if (follows) count - 1 else 0) -> false
        follows -> if (transition) place.inContent > 0f else place.inContent >= 1f
        else -> if (transition) place.inContent < 1f else place.inContent <= 0f
    }

    /** Whether the end of an item, [bottom], is on a display. */
    fun endIsShown(bottom: Int, height: Int): Boolean = bottom in 1..height
}
