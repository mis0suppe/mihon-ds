package mihon.dualscreen.guided

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore.InMemoryPreference

class DarkenSurroundingsTest {

    private val highlight = InMemoryPreference("highlight", null, true)
    private val backdrop = InMemoryPreference("backdrop", null, PanelBackdrop.DARKEN)
    private val darkens = DarkenSurroundings(highlight, backdrop)

    @Test
    fun `on by default`() {
        darkens.get() shouldBe true
        darkens.defaultValue() shouldBe true
        darkens.isSet() shouldBe false
    }

    @Test
    fun `off when an old profile has either of the two switched off`() {
        for (isHighlighted in listOf(true, false)) {
            for (kind in PanelBackdrop.entries) {
                highlight.set(isHighlighted)
                backdrop.set(kind)
                darkens.get() shouldBe (isHighlighted && kind == PanelBackdrop.DARKEN)
            }
        }
    }

    @Test
    fun `switching on overrules both old values`() {
        highlight.set(false)
        backdrop.set(PanelBackdrop.OFF)
        darkens.set(true)
        highlight.get() shouldBe true
        backdrop.get() shouldBe PanelBackdrop.DARKEN
        darkens.get() shouldBe true
    }

    @Test
    fun `switching off lasts`() {
        darkens.set(false)
        darkens.get() shouldBe false
        darkens.isSet() shouldBe true
    }

    @Test
    fun `deleting brings the default back`() {
        highlight.set(false)
        backdrop.set(PanelBackdrop.OFF)
        darkens.delete()
        darkens.get() shouldBe true
    }

    @Test
    fun `the strength counts only while it is switched on`() {
        PanelBackdrop.alpha(isOn = true, strength = 100) shouldBe 255
        PanelBackdrop.alpha(isOn = true, strength = 0) shouldBe 0
        PanelBackdrop.alpha(isOn = true, strength = 140) shouldBe 255
        PanelBackdrop.alpha(isOn = false, strength = 80) shouldBe 0
    }
}
