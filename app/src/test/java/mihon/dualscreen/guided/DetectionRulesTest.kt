package mihon.dualscreen.guided

import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DetectionRulesTest {

    private val high = Letterbox(0f, 0f, 800f, 1200f)
    private val wide = Letterbox(0f, 0f, 1600f, 1200f)
    private val square = Letterbox(0f, 0f, 640f, 640f)

    /** What the model puts out: rows of left, top, right, bottom, confidence and class, padded with zeros. */
    private fun output(vararg rows: List<Float>) =
        rows.toList().flatten().toFloatArray().copyOf(DetectionRules.MAX_PANELS * DetectionRules.PANEL_FIELDS)

    private fun row(left: Float, top: Float, right: Float, bottom: Float, confidence: Float = 0.9f, type: Float = 0f) =
        listOf(left, top, right, bottom, confidence, type)

    private fun PanelBox.shouldBeAt(left: Float, top: Float, right: Float, bottom: Float) {
        this.left shouldBe (left plusOrMinus 0.5f)
        this.top shouldBe (top plusOrMinus 0.5f)
        this.right shouldBe (right plusOrMinus 0.5f)
        this.bottom shouldBe (bottom plusOrMinus 0.5f)
    }

    @Test
    fun `a page is centred in the square of the model`() {
        high.scale shouldBe (0.5333f plusOrMinus 0.001f)
        high.padX shouldBe (106.67f plusOrMinus 0.01f)
        high.padY shouldBe (0f plusOrMinus 0.01f)
        wide.scale shouldBe (0.4f plusOrMinus 0.001f)
        wide.padX shouldBe (0f plusOrMinus 0.01f)
        wide.padY shouldBe (80f plusOrMinus 0.01f)
    }

    @Test
    fun `boxes come back in pixels of the page`() {
        // 0.5333 pixels of the model per pixel of the page, 106.67 to the left of it
        DetectionRules.panels(output(row(160f, 106.67f, 266.67f, 266.67f)), high)
            .single().shouldBeAt(100f, 200f, 300f, 500f)
        DetectionRules.panels(output(row(40f, 120f, 120f, 280f)), wide)
            .single().shouldBeAt(100f, 100f, 300f, 500f)
    }

    @Test
    fun `boxes from 0 to 1 are scaled to the square of the model`() {
        DetectionRules.panels(output(row(0.25f, 0.16667f, 0.41667f, 0.41667f)), high)
            .single().shouldBeAt(100f, 200f, 300f, 500f)
    }

    @Test
    fun `boxes of a part of the page come back in pixels of the whole page`() {
        val part = Letterbox(100f, 50f, 640f, 640f)
        DetectionRules.panels(output(row(10f, 20f, 110f, 220f)), part).single().shouldBeAt(110f, 70f, 210f, 270f)
        // Not beyond the part
        DetectionRules.panels(output(row(-10f, -20f, 700f, 220f)), part).single().shouldBeAt(100f, 50f, 740f, 270f)
    }

    @Test
    fun `texts, uncertain boxes and boxes beside the page are left out`() {
        val panels = DetectionRules.panels(
            output(
                row(10f, 10f, 100f, 100f, type = 1f),
                row(110f, 110f, 200f, 200f, confidence = 0.24f),
                row(210f, 210f, 300f, 300f, confidence = 0.25f),
            ),
            square,
        )
        panels.map { it.left } shouldBe listOf(210f)
        DetectionRules.panels(output(row(0f, 10f, 100f, 100f)), high) shouldBe emptyList()
        DetectionRules.panels(output(), high) shouldBe emptyList()
    }

    @Test
    fun `of boxes that overlap by more than half the most certain one stays`() {
        val panels = DetectionRules.panels(
            output(
                row(20f, 20f, 220f, 220f, confidence = 0.7f),
                row(10f, 10f, 210f, 210f, confidence = 0.95f),
                row(300f, 300f, 500f, 500f, confidence = 0.8f),
                // Overlaps by exactly half
                row(300f, 300f, 400f, 500f, confidence = 0.6f),
            ),
            square,
        )
        panels.map { it.confidence } shouldBe listOf(0.95f, 0.8f, 0.6f)
    }

    @Test
    fun `big pictures are decoded smaller, but not below what the model needs`() {
        DetectionRules.sampleSize(1200, 1800) shouldBe 1
        DetectionRules.sampleSize(4000, 6000) shouldBe 4
        // A long strip keeps its short side
        DetectionRules.sampleSize(1600, 12000) shouldBe 4
        DetectionRules.sampleSize(200, 12000) shouldBe 1
    }

    // Margins

    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()

    /** The square of the model with a page of one colour in it, black beside the page. */
    private fun picture(page: Letterbox, color: Int): IntArray = IntArray(640 * 640) { index ->
        val x = index % 640
        val y = index / 640
        val inside = x >= page.padX && x < 640 - page.padX && y >= page.padY && y < 640 - page.padY
        if (inside) color else black
    }

    private fun IntArray.fill(left: Int, top: Int, right: Int, bottom: Int, color: Int) = apply {
        for (y in top..<bottom) for (x in left..<right) this[y * 640 + x] = color
    }

    private fun Letterbox.shouldBePart(left: Float, top: Float, right: Float, bottom: Float) {
        // Up to two pixels of the model remain on each side
        this.left shouldBe (left - 2f plusOrMinus 3f)
        this.top shouldBe (top - 2f plusOrMinus 3f)
        this.left + width shouldBe (right + 2f plusOrMinus 3f)
        this.top + height shouldBe (bottom + 2f plusOrMinus 3f)
    }

    @Test
    fun `white and black margins are left out`() {
        val page = picture(high, white).fill(160, 60, 500, 600, 0xFF808080.toInt())
        DetectionRules.withoutMargins(page, high)!!.shouldBePart(100f, 112.5f, 737.5f, 1125f)
        val dark = picture(high, black).fill(160, 60, 500, 600, 0xFF808080.toInt())
        DetectionRules.withoutMargins(dark, high)!!.shouldBePart(100f, 112.5f, 737.5f, 1125f)
    }

    @Test
    fun `each edge can have its own colour`() {
        val page = picture(square, white).fill(0, 0, 40, 640, black).fill(40, 100, 600, 600, 0xFF808080.toInt())
        DetectionRules.withoutMargins(page, square)!!.left shouldBe (38f plusOrMinus 3f)
    }

    @Test
    fun `dust and noise do not end a margin`() {
        val page = picture(square, 0xFFF4F6F2.toInt())
            .fill(100, 100, 540, 540, 0xFF808080.toInt())
            .fill(300, 20, 302, 22, black)
        DetectionRules.withoutMargins(page, square)!!.shouldBePart(100f, 100f, 540f, 540f)
    }

    @Test
    fun `a page without margins, with small ones or without a picture stays as it is`() {
        DetectionRules.withoutMargins(picture(high, 0xFF808080.toInt()), high) shouldBe null
        DetectionRules.withoutMargins(picture(high, white), high) shouldBe null
        val small = picture(square, white).fill(4, 4, 636, 636, 0xFF808080.toInt())
        DetectionRules.withoutMargins(small, square) shouldBe null
    }

    @Test
    fun `more boxes than the model has are no problem`() {
        val rows = Array(DetectionRules.MAX_PANELS) { row(it * 2f, 0f, it * 2f + 2f, 100f) }
        DetectionRules.panels(output(*rows), square) shouldHaveSize 300
    }
}
