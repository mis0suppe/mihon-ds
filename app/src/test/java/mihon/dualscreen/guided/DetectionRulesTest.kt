package mihon.dualscreen.guided

import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DetectionRulesTest {

    private val high = Letterbox(800, 1200)
    private val wide = Letterbox(1600, 1200)
    private val square = Letterbox(640, 640)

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
    fun `boxes end at the edges of the page`() {
        DetectionRules.panels(output(row(90f, -20f, 700f, 700f)), high).single().shouldBeAt(0f, 0f, 800f, 1200f)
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

    @Test
    fun `all rows of the model can be panels`() {
        val rows = Array(DetectionRules.MAX_PANELS) { row(it * 2f, 0f, it * 2f + 2f, 100f) }
        DetectionRules.panels(output(*rows), square) shouldHaveSize 300
    }
}
