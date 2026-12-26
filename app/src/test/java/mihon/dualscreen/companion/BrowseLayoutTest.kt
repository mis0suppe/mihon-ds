package mihon.dualscreen.companion

import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class BrowseLayoutTest {

    private fun display(width: Int, height: Int) = BrowseLayout.of(width, height, inPane = false)

    private val BrowseLayout.above get() = top + field + BrowseLayout.TABS + 2 * gap

    @Test
    fun `cards and genres fit on a display of any shape`() {
        for (width in 320..1300 step 20) {
            for (height in 256..1300) {
                val layout = display(width, height)
                layout.above + layout.card shouldBeLessThanOrEqual height
                val rows = BrowseSources.GENRES / layout.genreColumns
                val genres = rows * layout.genre + (rows - 1) * BrowseLayout.TILE_GAP
                // The smallest displays scroll here
                if (height >= 300) layout.above + genres shouldBeLessThanOrEqual height
            }
        }
    }

    @Test
    fun `a card leaves room to see that another one follows`() {
        for (width in 320..1300 step 10) {
            val layout = display(width, 404)
            width - 2 * layout.edge - layout.cardWidth shouldBeGreaterThanOrEqual 40
        }
    }

    @Test
    fun `one card alone fills the display between its edges`() {
        for (width in 320..1300 step 10) {
            val layout = display(width, 404)
            layout.onlyCardWidth + 2 * layout.edge shouldBe width
        }
    }

    @Test
    fun `long tabs leave room for the source next to them`() {
        for (width in 320..1300 step 10) {
            val layout = display(width, 404)
            layout.onlyCardWidth - layout.tabsWidth - BrowseLayout.TILE_GAP shouldBeGreaterThanOrEqual 112
        }
    }

    @Test
    fun `the AYN Thor has the layout of the mockup`() {
        display(537, 404) shouldBe BrowseLayout(
            edge = 20,
            top = 14,
            gap = 12,
            field = 52,
            card = 254,
            cardWidth = 234,
            onlyCardWidth = 497,
            tabsWidth = 375,
            showsCovers = true,
            genreColumns = 3,
            genre = 122,
        )
    }

    @Test
    fun `a low card has no room for covers`() {
        display(426, 256).showsCovers shouldBe false
        display(480, 296).showsCovers shouldBe false
        display(537, 404).showsCovers shouldBe true
    }

    @Test
    fun `side by side the genres are large, and two in a row when it is narrow`() {
        BrowseLayout.of(640, 800, inPane = true).run { genreColumns to genre } shouldBe (3 to 190)
        BrowseLayout.of(400, 820, inPane = true).run { genreColumns to genre } shouldBe (2 to 150)
    }

    @Test
    fun `a text field stays in sight above the keyboard`() {
        // The lower display of the AYN Thor is 468 high and the keyboard leaves 100
        BrowseLayout.isFieldAlone(100) shouldBe true
        BrowseLayout.isFieldAlone(299) shouldBe true
        BrowseLayout.isFieldAlone(300) shouldBe false
    }
}
