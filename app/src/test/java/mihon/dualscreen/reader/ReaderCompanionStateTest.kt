package mihon.dualscreen.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ReaderCompanionStateTest {

    private val state = ReaderCompanionState()

    @Test
    fun `the map and the strip are there at first, the companion page is not`() {
        state.shows(CompanionContent.MAP) shouldBe true
        state.shows(CompanionContent.STRIP) shouldBe true
        state.shows(CompanionContent.PAGE) shouldBe false
    }

    @Test
    fun `without a viewer there are only controls`() {
        state.shows(null) shouldBe false
        state.toggle(null)
        state.shows(null) shouldBe false
    }

    @Test
    fun `controls replace only what was visible`() {
        state.show(CompanionContent.MAP, false)
        state.shows(CompanionContent.MAP) shouldBe false
        state.shows(CompanionContent.STRIP) shouldBe true
    }

    @Test
    fun `switching guided reading off and on keeps the choice for each`() {
        state.toggle(CompanionContent.MAP)
        state.toggle(CompanionContent.PAGE)
        state.shows(CompanionContent.PAGE) shouldBe true
        state.shows(CompanionContent.MAP) shouldBe false
    }

    @Test
    fun `the key goes forth and back and wakes the display`() {
        state.dimmed = true
        state.toggle(CompanionContent.MAP)
        state.shows(CompanionContent.MAP) shouldBe false
        state.dimmed shouldBe false
        state.toggle(CompanionContent.MAP)
        state.shows(CompanionContent.MAP) shouldBe true
    }

    @Test
    fun `the settings stay when they change the kind of reading`() {
        state.showsSettings = true
        state.shows(CompanionContent.STRIP) shouldBe false
        state.shows(CompanionContent.MAP) shouldBe false
        state.showsSettings = false
        state.shows(CompanionContent.STRIP) shouldBe true
    }

    @Test
    fun `the key leads from the settings to the content`() {
        state.showsSettings = true
        state.toggle(CompanionContent.MAP)
        state.showsSettings shouldBe false
        state.shows(CompanionContent.MAP) shouldBe true
    }

    @Test
    fun `without a content the key leaves the settings open`() {
        state.showsSettings = true
        state.toggle(null)
        state.showsSettings shouldBe true
    }
}
