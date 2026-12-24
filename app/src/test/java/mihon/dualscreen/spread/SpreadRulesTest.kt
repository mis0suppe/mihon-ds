package mihon.dualscreen.spread

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SpreadRulesTest {

    private fun spreads(
        count: Int,
        wide: Set<Int> = emptySet(),
        offset: Boolean = false,
        anchor: Int? = null,
    ) = SpreadRules.spreads(count, offset, anchor, wide::contains).map { it.pages.toList() }

    @Test
    fun `pages are paired from the start`() {
        spreads(4) shouldContainExactly listOf(listOf(0, 1), listOf(2, 3))
        spreads(5) shouldContainExactly listOf(listOf(0, 1), listOf(2, 3), listOf(4))
        spreads(1) shouldContainExactly listOf(listOf(0))
        spreads(0) shouldContainExactly emptyList()
    }

    @Test
    fun `with an offset the first page stands alone`() {
        spreads(4, offset = true) shouldContainExactly listOf(listOf(0), listOf(1, 2), listOf(3))
        spreads(1, offset = true) shouldContainExactly listOf(listOf(0))
    }

    @Test
    fun `a wide page stands alone and the pairs start again after it`() {
        spreads(6, wide = setOf(1)) shouldContainExactly listOf(listOf(0), listOf(1), listOf(2, 3), listOf(4, 5))
        spreads(5, wide = setOf(2)) shouldContainExactly listOf(listOf(0, 1), listOf(2), listOf(3, 4))
        spreads(3, wide = setOf(0, 1, 2)) shouldContainExactly listOf(listOf(0), listOf(1), listOf(2))
    }

    @Test
    fun `a wide page found later does not move the visible pages`() {
        // 4 and 5 are visible when page 1 turns out to be wide
        spreads(8, wide = setOf(1), anchor = 4) shouldContainExactly
            listOf(listOf(0), listOf(1), listOf(2, 3), listOf(4, 5), listOf(6, 7))
        // Page 2 leaves an odd number of pages, the gap closes away from the visible ones
        spreads(8, wide = setOf(2), anchor = 4) shouldContainExactly
            listOf(listOf(0, 1), listOf(2), listOf(3), listOf(4, 5), listOf(6, 7))
    }

    @Test
    fun `a visible pair is only broken up when one of its pages is wide`() {
        spreads(8, wide = setOf(5), anchor = 4) shouldContainExactly
            listOf(listOf(0, 1), listOf(2, 3), listOf(4), listOf(5), listOf(6, 7))
        spreads(8, wide = setOf(4), anchor = 4) shouldContainExactly
            listOf(listOf(0, 1), listOf(2, 3), listOf(4), listOf(5, 6), listOf(7))
    }

    @Test
    fun `the offset page stays alone whatever is visible`() {
        spreads(6, offset = true, anchor = 2) shouldContainExactly
            listOf(listOf(0), listOf(1), listOf(2, 3), listOf(4, 5))
        spreads(4, offset = true, anchor = 0) shouldContainExactly listOf(listOf(0), listOf(1, 2), listOf(3))
    }

    @Test
    fun `an anchor that is gone is ignored`() {
        spreads(4, anchor = 9) shouldContainExactly listOf(listOf(0, 1), listOf(2, 3))
    }

    @Test
    fun `every page appears once and in order`() {
        for (count in 0..9) {
            for (wideBits in 0 until (1 shl count)) {
                val wide = (0 until count).filter { wideBits and (1 shl it) != 0 }.toSet()
                for (offset in listOf(false, true)) {
                    for (anchor in listOf(null) + (0 until count)) {
                        val result = spreads(count, wide, offset, anchor)
                        result.flatten() shouldBe (0 until count).toList()
                        result.filter { it.size > 1 }.flatten().none(wide::contains) shouldBe true
                        if (anchor != null && !(offset && anchor == 1)) result.any { it.first() == anchor } shouldBe true
                    }
                }
            }
        }
    }

    @Test
    fun `the first page is reported so that folding skips none`() {
        Spread(4, 5).reported(count = 8) shouldBe 4
        Spread(4).reported(count = 8) shouldBe 4
    }

    @Test
    fun `the last page is reported as soon as it is visible`() {
        Spread(6, 7).reported(count = 8) shouldBe 7
        Spread(7).reported(count = 8) shouldBe 7
    }

    @Test
    fun `the page number names both pages from left to right as they are read`() {
        Spread(3, 4).label(count = 20) shouldBe "4–5 / 20"
        Spread(3).label(count = 20) shouldBe "4 / 20"
    }

    @Test
    fun `pages lie in the direction of reading`() {
        SpreadRules.side(alone = false, first = true, rightToLeft = false) shouldBe HalfSide.LEFT
        SpreadRules.side(alone = false, first = true, rightToLeft = true) shouldBe HalfSide.RIGHT
        SpreadRules.side(alone = false, first = false, rightToLeft = false) shouldBe HalfSide.RIGHT
        SpreadRules.side(alone = false, first = false, rightToLeft = true) shouldBe HalfSide.LEFT
    }

    @Test
    fun `the offset page lies on the half that is read second, as in a book`() {
        SpreadRules.side(alone = true, first = true, rightToLeft = false, offsetPage = true) shouldBe HalfSide.RIGHT
        SpreadRules.side(alone = true, first = true, rightToLeft = true, offsetPage = true) shouldBe HalfSide.LEFT
        SpreadRules.side(alone = true, first = true, rightToLeft = true) shouldBe HalfSide.RIGHT
    }
}
