package mihon.dualscreen.guided

import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** Most pages list their panels in the order in which they are read. */
class PanelOrderTest {

    private data class Page(
        val width: Int,
        val height: Int,
        val rightToLeft: Boolean,
        val panels: List<PanelBox>,
    ) {
        fun mirrored() = copy(
            rightToLeft = !rightToLeft,
            panels = panels.map { it.copy(left = width - it.right, right = width - it.left) },
        )

        /** The positions in [panels], in reading order. The order of the input must not matter. */
        fun order(): List<Int> {
            val orders = listOf(panels, panels.reversed(), panels.drop(1) + panels.take(1), panels.sortedBy { it.left })
                .map { input ->
                    PanelOrder.sort(input, width, height, rightToLeft).map { panel -> panels.indexOf(panel) + 1 }
                }
            withClue("order of the input") { orders.distinct().size shouldBe 1 }
            return orders.first()
        }
    }

    private fun rtl(width: Int, height: Int, vararg panels: PanelBox) = Page(width, height, true, panels.toList())

    private fun ltr(width: Int, height: Int, vararg panels: PanelBox) = Page(width, height, false, panels.toList())

    private fun box(left: Int, top: Int, right: Int, bottom: Int, confidence: Float = 0.99f) =
        PanelBox(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), confidence)

    private fun Page.isReadAsListed() {
        order() shouldBe panels.indices.map { it + 1 }
    }

    private fun Page.isReadAsListedAndMirrored() {
        isReadAsListed()
        withClue("mirrored") { mirrored().isReadAsListed() }
    }

    /** A grid of equal panels, row by row. */
    private fun grid(rows: Int, columns: Int, rightToLeft: Boolean, left: Int = 0, top: Int = 0): Array<PanelBox> =
        (0..<rows).flatMap { row ->
            (0..<columns).map { index ->
                val column = if (rightToLeft) columns - 1 - index else index
                val x = left + column * 420
                val y = top + row * 320
                box(x, y, x + 400, y + 300)
            }
        }.toTypedArray()

    // Pages reported in issue 13. 0.1.6 read them as 2 1 3 4 5 6 7, as 1 2 3 4 6 5 and as 1 3 4 2 5 6 7 8.

    @Test
    fun `a panel that breaks out at the top of its row does not come first`() {
        rtl(
            2670,
            4090,
            box(1430, 330, 2670, 1110),
            box(0, 0, 1430, 1110),
            box(0, 1210, 2670, 2750),
            box(2060, 2860, 2670, 4090),
            box(1500, 2860, 2050, 4090),
            box(170, 2860, 1490, 3690),
            box(170, 3800, 1490, 4090),
        ).isReadAsListedAndMirrored()
    }

    @Test
    fun `stacked panels come before the tall panel next to them`() {
        rtl(
            2470,
            3720,
            box(2010, 0, 2470, 2080),
            box(1640, 0, 1980, 2080),
            box(0, 0, 1600, 2080),
            box(1990, 2200, 2470, 3040),
            box(1990, 3120, 2470, 3720),
            box(0, 2200, 1940, 3720),
        ).isReadAsListedAndMirrored()
    }

    /** The same boxes were once expected in the order that the issue reports as wrong. */
    @Test
    fun `a lower right panel comes before the tall panels to its left`() {
        rtl(
            1265,
            2200,
            box(780, 155, 1265, 440),
            box(780, 492, 1265, 832),
            box(625, 155, 775, 815),
            box(90, 155, 615, 815),
            box(90, 850, 1265, 1130),
            box(690, 1130, 1265, 1990),
            box(0, 1130, 680, 1790),
            box(0, 1720, 680, 2200),
        ).isReadAsListedAndMirrored()
    }

    @Test
    fun `grids are read row by row`() {
        rtl(820, 1200, *grid(rows = 2, columns = 2, rightToLeft = true)).isReadAsListedAndMirrored()
        rtl(820, 1200, *grid(rows = 3, columns = 2, rightToLeft = true)).isReadAsListedAndMirrored()
        rtl(1240, 1300, *grid(rows = 2, columns = 3, rightToLeft = true)).isReadAsListedAndMirrored()
    }

    @Test
    fun `slightly staggered top edges stay one row`() {
        ltr(
            400,
            600,
            box(20, 12, 140, 132),
            box(220, 24, 340, 144),
            box(20, 220, 140, 340),
        ).isReadAsListedAndMirrored()
    }

    @Test
    fun `columns with three and two panels are read one after the other`() {
        rtl(
            820,
            1000,
            box(420, 0, 820, 300),
            box(420, 320, 820, 620),
            box(420, 640, 820, 940),
            box(0, 0, 400, 460),
            box(0, 480, 400, 940),
        ).isReadAsListedAndMirrored()
    }

    @Test
    fun `a staggered gutter still separates columns`() {
        rtl(
            820,
            1000,
            box(420, 0, 820, 400),
            box(420, 420, 820, 1000),
            box(0, 0, 400, 480),
            box(0, 500, 400, 1000),
        ).isReadAsListedAndMirrored()
    }

    @Test
    fun `slanted columns may overlap`() {
        rtl(
            820,
            1000,
            box(380, 0, 820, 400),
            box(420, 420, 820, 900),
            box(0, 0, 440, 600),
            box(0, 620, 400, 900),
        ).isReadAsListedAndMirrored()
    }

    @Test
    fun `a figure that breaks into the row below does not destroy the rows`() {
        rtl(
            820,
            1000,
            box(420, 0, 820, 400),
            box(0, 0, 400, 450),
            box(0, 420, 820, 800),
        ).isReadAsListedAndMirrored()
    }

    @Test
    fun `a panel comes before its insets`() {
        rtl(
            800,
            1000,
            box(0, 0, 800, 500),
            box(40, 300, 240, 480),
            box(0, 520, 800, 820),
        ).isReadAsListedAndMirrored()
        rtl(
            800,
            1200,
            box(0, 0, 800, 1200),
            box(500, 60, 760, 300),
            box(40, 800, 300, 1100),
        ).isReadAsListedAndMirrored()
    }

    @Test
    fun `an inset in the corner comes after its panel`() {
        rtl(
            800,
            1200,
            box(0, 0, 800, 1200),
            box(500, 0, 800, 300),
        ).isReadAsListedAndMirrored()
    }

    // 4-koma

    /** The strips of a 4-koma page, right strip first. */
    private fun strips(gutterX: Int, gutterY: Int, top: Int = 0) = listOf(400 + gutterX, 0)
        .flatMap { x -> (0..3).map { row -> top + row * (300 + gutterY) }.map { y -> box(x, y, x + 400, y + 300) } }
        .toTypedArray()

    @Test
    fun `4-koma strips are read one after the other, right strip first`() {
        rtl(840, 1260, *strips(gutterX = 40, gutterY = 20)).isReadAsListed()
        rtl(810, 1260, *strips(gutterX = 10, gutterY = 20)).isReadAsListed()
    }

    @Test
    fun `a title above and a strip below stay outside of 4-koma strips`() {
        rtl(
            840,
            1600,
            box(0, 0, 840, 130),
            *strips(gutterX = 40, gutterY = 20, top = 150),
            box(0, 1430, 840, 1600),
        ).isReadAsListed()
    }

    @Test
    fun `left to right pages have no 4-koma strips`() {
        ltr(820, 1260, *grid(rows = 4, columns = 2, rightToLeft = false)).isReadAsListed()
        rtl(840, 1260, *strips(gutterX = 40, gutterY = 20)).mirrored().order() shouldBe listOf(1, 5, 2, 6, 3, 7, 4, 8)
    }

    @Test
    fun `rows of unequal pairs are no 4-koma strips`() {
        val rows = (0..3).flatMap { row ->
            listOf(box(520, row * 320, 820, row * 320 + 300), box(0, row * 320, 500, row * 320 + 300))
        }
        rtl(820, 1260, *rows.toTypedArray()).isReadAsListedAndMirrored()
    }

    // Two pages in one picture

    @Test
    fun `a wide page is read half by half`() {
        rtl(
            1700,
            1200,
            *grid(rows = 2, columns = 2, rightToLeft = true, left = 870),
            *grid(rows = 2, columns = 2, rightToLeft = true, left = 10),
        ).isReadAsListedAndMirrored()
    }

    @Test
    fun `panels that end a little beyond the middle do not join the halves`() {
        rtl(
            1700,
            1200,
            box(830, 0, 1690, 500),
            box(840, 520, 1690, 1200),
            box(10, 0, 860, 600),
            box(10, 620, 820, 1200),
        ).isReadAsListedAndMirrored()
    }

    @Test
    fun `a wide page with a panel across the middle is read as one page`() {
        val lower = listOf(0, 1).flatMap { row ->
            listOf(1280, 860, 440, 20).map { x -> box(x, 420 + row * 320, x + 400, 720 + row * 320) }
        }
        rtl(1700, 1200, box(20, 0, 1680, 400), *lower.toTypedArray()).isReadAsListedAndMirrored()
        // A small panel on the middle joins the halves too
        rtl(
            1700,
            1200,
            box(960, 0, 1690, 500),
            box(780, 0, 940, 500),
            box(10, 0, 760, 500),
            box(860, 520, 1690, 1200),
            box(10, 520, 840, 1200),
        ).isReadAsListedAndMirrored()
    }

    @Test
    fun `a high page with panels only at the top is not cut in halves`() {
        val panels = grid(rows = 2, columns = 2, rightToLeft = true)
        rtl(820, 1200, *panels).isReadAsListedAndMirrored()
        // The same panels on a wide page are two halves
        rtl(820, 700, *panels).order() shouldBe listOf(1, 3, 2, 4)
    }

    @Test
    fun `each half of a wide page can have 4-koma strips`() {
        val right = strips(gutterX = 20, gutterY = 20).map { it.copy(left = it.left + 1000, right = it.right + 1000) }
        rtl(1820, 1260, *right.toTypedArray(), *strips(gutterX = 20, gutterY = 20)).isReadAsListed()
    }

    // Odd input

    @Test
    fun `interlocked panels are all read, topmost first`() {
        val page = rtl(
            820,
            1000,
            box(210, 0, 810, 200),
            box(610, 210, 810, 810),
            box(0, 0, 200, 600),
            box(0, 610, 600, 810),
        )
        listOf(page, page.mirrored()).forEach {
            it.order() shouldContainExactlyInAnyOrder listOf(1, 2, 3, 4)
            it.order().first() shouldBe 1
        }
    }

    @Test
    fun `a page without panels stays empty, a single panel stays`() {
        rtl(800, 1200).order() shouldBe emptyList()
        rtl(1200, 800).order() shouldBe emptyList()
        rtl(800, 1200, box(20, 20, 140, 140)).isReadAsListedAndMirrored()
        rtl(1200, 800, box(20, 20, 140, 140)).isReadAsListedAndMirrored()
    }

    @Test
    fun `tiny boxes are no panels`() {
        rtl(800, 1200, box(20, 20, 140, 140), box(40, 40, 42, 42), box(200, 20, 400, 27)).order() shouldBe listOf(1)
        rtl(800, 1200, box(140, 140, 20, 20)).order() shouldBe emptyList()
    }

    @Test
    fun `of two boxes for one panel the more certain one stays`() {
        ltr(
            400,
            600,
            box(20, 20, 140, 140),
            box(220, 20, 340, 140),
            box(224, 24, 342, 142, confidence = 0.91f),
        ).order() shouldBe listOf(1, 2)
        ltr(
            400,
            600,
            box(224, 24, 342, 142, confidence = 0.91f),
            box(220, 20, 340, 140, confidence = 0.5f),
        ).order() shouldBe listOf(1)
        // With the same confidence the larger one stays
        ltr(400, 600, box(24, 24, 140, 140), box(20, 20, 140, 140)).order() shouldBe listOf(2)
    }

    @Test
    fun `a box that fills most of another one is a duplicate, an inset is not`() {
        ltr(
            400,
            600,
            box(20, 20, 240, 180, confidence = 0.96f),
            box(260, 20, 400, 180),
            box(28, 28, 232, 172, confidence = 0.92f),
        ).order() shouldBe listOf(1, 2)
        ltr(
            400,
            600,
            box(20, 20, 320, 240, confidence = 0.96f),
            box(200, 120, 290, 200, confidence = 0.94f),
        ).isReadAsListed()
    }

    /** Boxes of the detector, on the pages of a test chapter where 0.1.6 read a tall panel too early. */
    @Test
    fun `boxes of the detector are read in the right order`() {
        listOf(
            listOf(
                box(911, 159, 1299, 906),
                box(2, 0, 898, 913),
                box(0, 938, 1303, 1465),
                box(616, 1495, 1296, 2099),
                box(2, 1493, 603, 2098),
            ),
            listOf(
                box(712, 160, 1295, 568),
                box(0, 0, 698, 569),
                box(132, 597, 1295, 925),
                box(642, 951, 1294, 2092),
                box(1, 954, 627, 1349),
                box(0, 1380, 629, 2098),
            ),
            listOf(
                box(81, 0, 1438, 606),
                box(790, 636, 1435, 1063),
                box(793, 1098, 1435, 1529),
                box(81, 634, 775, 1531),
                box(583, 1561, 1433, 2099),
                box(81, 1561, 566, 2099),
            ),
            listOf(
                box(9, 0, 1291, 782),
                box(625, 810, 1294, 1387),
                box(624, 1416, 1291, 2100),
                box(6, 815, 607, 2085),
            ),
            listOf(
                box(759, 161, 1292, 476),
                box(759, 507, 1293, 804),
                box(3, 4, 741, 804),
                box(135, 833, 1297, 1436),
                box(671, 1464, 1294, 1898),
                box(135, 1465, 659, 1898),
            ),
            listOf(
                box(1, 1, 1301, 647),
                box(570, 676, 1297, 1301),
                box(569, 1328, 1299, 1897),
                box(4, 671, 554, 2081),
            ),
        ).forEach { Page(1438, 2100, rightToLeft = true, it).isReadAsListedAndMirrored() }
    }

    @Test
    fun `an upper edge that is found a few pixels too low does not change the order`() {
        ltr(
            1300,
            2300,
            box(0, 4, 400, 404),
            box(200, 0, 600, 210),
            box(200, 193, 600, 403),
        ).isReadAsListedAndMirrored()
    }
}
