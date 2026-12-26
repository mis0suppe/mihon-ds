package mihon.dualscreen.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ReaderPanelRulesTest {

    @Test
    fun `right to left, the left side leads on`() {
        ReaderPanelRules.leadsToNext(left = true, rightToLeft = true) shouldBe true
        ReaderPanelRules.leadsToNext(left = false, rightToLeft = true) shouldBe false
    }

    @Test
    fun `left to right, the right side leads on`() {
        ReaderPanelRules.leadsToNext(left = true, rightToLeft = false) shouldBe false
        ReaderPanelRules.leadsToNext(left = false, rightToLeft = false) shouldBe true
    }

    @Test
    fun `an unread chapter resumes where it was left`() {
        ReaderPanelRules.startPage(read = false, lastPageRead = 7) shouldBe 7
    }

    @Test
    fun `a read chapter starts from the beginning`() {
        ReaderPanelRules.startPage(read = true, lastPageRead = 7) shouldBe 0
    }

    @Test
    fun `the touchpad covers the whole viewer`() {
        ReaderPanelRules.touchpadPosition(position = 0f, start = 0f, padSize = 400, viewerSize = 1000) shouldBe 0f
        ReaderPanelRules.touchpadPosition(position = 100f, start = 100f, padSize = 400, viewerSize = 1000) shouldBe 250f
        ReaderPanelRules.touchpadPosition(position = 400f, start = 0f, padSize = 400, viewerSize = 1000) shouldBe 1000f
    }

    @Test
    fun `sensitivity scales the way of the finger, not where it started`() {
        ReaderPanelRules.touchpadPosition(
            100f,
            start = 100f,
            padSize = 400,
            viewerSize = 400,
            sensitivity = 200,
        ) shouldBe
            100f
        ReaderPanelRules.touchpadPosition(
            150f,
            start = 100f,
            padSize = 400,
            viewerSize = 400,
            sensitivity = 200,
        ) shouldBe
            200f
    }

    @Test
    fun `a touchpad without a size does not divide by zero`() {
        ReaderPanelRules.touchpadPosition(5f, start = 5f, padSize = 0, viewerSize = 400) shouldBe 0f
    }

    @Test
    fun `the gestures are next to each other where the middle of the touchpad is wide enough`() {
        ReaderPanelRules.gestureHint(width = 300f, height = 240f) shouldBe GestureHint.ROW
        ReaderPanelRules.gestureHint(width = 300f, height = 80f) shouldBe GestureHint.ROW
        ReaderPanelRules.gestureHint(width = 100f, height = 240f) shouldBe GestureHint.COLUMN
    }

    @Test
    fun `the gestures are left out where they would be cut`() {
        ReaderPanelRules.gestureHint(width = 100f, height = 100f) shouldBe GestureHint.NONE
        ReaderPanelRules.gestureHint(width = 40f, height = 240f) shouldBe GestureHint.NONE
        ReaderPanelRules.gestureHint(width = 300f, height = 40f) shouldBe GestureHint.NONE
    }

    @Test
    fun `a large font needs more room for the gestures`() {
        ReaderPanelRules.gestureHint(width = 200f, height = 240f, fontScale = 1f) shouldBe GestureHint.ROW
        ReaderPanelRules.gestureHint(width = 200f, height = 240f, fontScale = 1.5f) shouldBe GestureHint.COLUMN
    }

    @Test
    fun `only a narrow and high half has room for the cover`() {
        ReaderPanelRules.hasCoverHeader(width = 400f, height = 820f) shouldBe true
        // Second display, tablet and a small 4 to 3 display
        ReaderPanelRules.hasCoverHeader(width = 538f, height = 468f) shouldBe false
        ReaderPanelRules.hasCoverHeader(width = 640f, height = 800f) shouldBe false
        ReaderPanelRules.hasCoverHeader(width = 427f, height = 320f) shouldBe false
    }
}
