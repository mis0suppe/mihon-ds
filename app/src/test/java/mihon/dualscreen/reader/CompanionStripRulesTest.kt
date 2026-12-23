package mihon.dualscreen.reader

import io.kotest.matchers.shouldBe
import mihon.dualscreen.display.DisplayArrangement.ABOVE
import mihon.dualscreen.display.DisplayArrangement.BELOW
import mihon.dualscreen.display.DisplayArrangement.LEFT
import mihon.dualscreen.display.DisplayArrangement.RIGHT
import mihon.dualscreen.reader.CompanionStripRules.Item
import mihon.dualscreen.reader.CompanionStripRules.Place
import org.junit.jupiter.api.Test

class CompanionStripRulesTest {

    // The main display is 1080 wide and 2000 high. Two pages with a gap and the start of a third.
    private val items = listOf(
        Item(position = 4, top = -500, content = 1000, gap = 0),
        Item(position = 5, top = 500, content = 1080, gap = 20),
        Item(position = 6, top = 1600, content = 4000, gap = 20),
    )

    @Test
    fun `below and right show what follows, above and left what comes before`() {
        listOf(BELOW, RIGHT, LEFT, ABOVE).map(CompanionStripRules::showsWhatFollows) shouldBe
            listOf(true, true, false, false)
    }

    @Test
    fun `the strip continues in the page the edge of the main display cuts`() {
        CompanionStripRules.placeAt(2000f, items) shouldBe Place(6, inContent = 0.1f, inGap = 0f)
        CompanionStripRules.placeAt(0f, items) shouldBe Place(4, inContent = 0.5f, inGap = 0f)
    }

    @Test
    fun `at a page boundary it starts with the next page`() {
        CompanionStripRules.placeAt(500f, items) shouldBe Place(5, inContent = 0f, inGap = 0f)
        CompanionStripRules.placeAt(499f, items) shouldBe Place(4, inContent = 0.999f, inGap = 0f)
    }

    @Test
    fun `the gap between two pages is continued too`() {
        CompanionStripRules.placeAt(1590f, items) shouldBe Place(5, inContent = 1f, inGap = 0.5f)
    }

    @Test
    fun `beyond the last item there is only its end`() {
        CompanionStripRules.placeAt(9000f, items) shouldBe Place(6, inContent = 1f, inGap = 1f)
        CompanionStripRules.placeAt(0f, emptyList()) shouldBe null
    }

    @Test
    fun `an item without a height does not hide the one behind it`() {
        val loading = listOf(Item(0, top = 0, content = 0, gap = 0), Item(1, top = 0, content = 100, gap = 0))
        CompanionStripRules.placeAt(50f, loading) shouldBe Place(1, inContent = 0.5f, inGap = 0f)
        CompanionStripRules.placeAt(0f, loading.take(1)) shouldBe Place(0, inContent = 1f, inGap = 1f)
    }

    @Test
    fun `on a display of another width the place is the same`() {
        // Half as wide, so the page is half as high. The gap keeps its own size.
        CompanionStripRules.offsetOf(Place(6, 0.1f, 0f), content = 2000, gap = 30) shouldBe 200
        CompanionStripRules.offsetOf(Place(5, 1f, 0.5f), content = 540, gap = 30) shouldBe 555
        CompanionStripRules.offsetOf(Place(5, 1f, 1f), content = 540, gap = 30) shouldBe 570
        CompanionStripRules.offsetOf(Place(5, 0f, 0f), content = 540, gap = 30) shouldBe 0
    }

    @Test
    fun `with the same width not a pixel is lost, even in a very long page`() {
        val page = Item(position = 0, top = -31_337, content = 60_000, gap = 0)
        val place = CompanionStripRules.placeAt(2000f, listOf(page))!!
        CompanionStripRules.offsetOf(place, content = 60_000, gap = 0) shouldBe 33_337
    }

    @Test
    fun `zooming in on the main display moves the edge into the strip`() {
        // Twice the size around the middle: a quarter of the height is cut off on each side
        CompanionStripRules.edgeInStrip(2000f, y = 0f, pivot = 1000f, scale = 2f) shouldBe 1500f
        CompanionStripRules.edgeInStrip(0f, y = 0f, pivot = 1000f, scale = 2f) shouldBe 500f
        CompanionStripRules.edgeInStrip(2000f, y = 0f, pivot = 1000f, scale = 1f) shouldBe 2000f
        // Half the size: the list is made twice as high and moved up, so it fills the display
        CompanionStripRules.edgeInStrip(2000f, y = -1000f, pivot = 2000f, scale = 0.5f) shouldBe 4000f
    }

    @Test
    fun `the finger moves the strip on its own display`() {
        CompanionStripRules.mainDistance(100f, mainWidth = 1920, stripWidth = 960) shouldBe 200f
        CompanionStripRules.mainDistance(100f, mainWidth = 1080, stripWidth = 1080) shouldBe 100f
        CompanionStripRules.mainDistance(100f, mainWidth = 1080, stripWidth = 0) shouldBe 100f
    }

    @Test
    fun `the last transition is shown whole until the main display reaches it`() {
        fun atEnd(place: Place) = CompanionStripRules.isUsedUp(place, count = 7, follows = true, transition = true)
        atEnd(Place(5, 0.9f, 0f)) shouldBe false
        atEnd(Place(6, 0f, 0f)) shouldBe false
        atEnd(Place(6, 0.1f, 0f)) shouldBe true
        atEnd(Place(6, 1f, 1f)) shouldBe true
    }

    @Test
    fun `the first transition is shown whole until the main display reaches it`() {
        fun atStart(place: Place) = CompanionStripRules.isUsedUp(place, count = 7, follows = false, transition = true)
        atStart(Place(1, 0f, 0f)) shouldBe false
        atStart(Place(0, 1f, 1f)) shouldBe false
        atStart(Place(0, 0.9f, 0f)) shouldBe true
        atStart(Place(0, 0f, 0f)) shouldBe true
    }

    @Test
    fun `a page at the end is shown as long as anything of it is left`() {
        CompanionStripRules.isUsedUp(Place(6, 0.9f, 0f), 7, follows = true, transition = false) shouldBe false
        CompanionStripRules.isUsedUp(Place(6, 1f, 1f), 7, follows = true, transition = false) shouldBe true
        CompanionStripRules.isUsedUp(Place(0, 0.1f, 0f), 7, follows = false, transition = false) shouldBe false
        CompanionStripRules.isUsedUp(Place(0, 0f, 0f), 7, follows = false, transition = false) shouldBe true
    }

    @Test
    fun `chapter change keeps the place when items are added in front`() {
        // The previous chapter with three pages is loaded: only the position moves
        val before = CompanionStripRules.placeAt(2000f, items)!!
        val after = CompanionStripRules.placeAt(2000f, items.map { it.copy(position = it.position + 3) })!!
        after shouldBe before.copy(position = before.position + 3)
        CompanionStripRules.isUsedUp(after, count = 10, follows = true, transition = false) shouldBe false
    }

    @Test
    fun `the last page counts when its end is on the second display`() {
        CompanionStripRules.endIsShown(bottom = 1240, height = 1240) shouldBe true
        CompanionStripRules.endIsShown(bottom = 1, height = 1240) shouldBe true
        CompanionStripRules.endIsShown(bottom = 1241, height = 1240) shouldBe false
        // Above the second display: the main display shows it and reports it itself
        CompanionStripRules.endIsShown(bottom = 0, height = 1240) shouldBe false
    }
}
