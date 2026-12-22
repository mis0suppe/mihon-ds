package mihon.dualscreen.input

import android.view.KeyEvent
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ReaderInputDefaultsTest {

    @Test
    fun `guided reading moves in reading order with the paging keys`() {
        listOf(KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_DPAD_DOWN).forEach {
            resolveGuided(it) shouldBe ReaderAction.NEXT_PANEL
        }
        listOf(KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_DPAD_UP).forEach {
            resolveGuided(it) shouldBe ReaderAction.PREVIOUS_PANEL
        }
    }

    @Test
    fun `guided reading keeps left and right physical`() {
        resolveGuided(KeyEvent.KEYCODE_DPAD_RIGHT) shouldBe ReaderAction.NEXT
        resolveGuided(KeyEvent.KEYCODE_DPAD_LEFT) shouldBe ReaderAction.PREVIOUS
    }

    @Test
    fun `guided reading volume keys follow the volume key settings`() {
        val normal = ReaderInputDefaultOptions(volumeKeysEnabled = true, volumeKeysInverted = false)
        resolveGuided(KeyEvent.KEYCODE_VOLUME_DOWN, normal) shouldBe ReaderAction.NEXT_PANEL
        resolveGuided(KeyEvent.KEYCODE_VOLUME_UP, normal) shouldBe ReaderAction.PREVIOUS_PANEL

        val inverted = normal.copy(volumeKeysInverted = true)
        resolveGuided(KeyEvent.KEYCODE_VOLUME_DOWN, inverted) shouldBe ReaderAction.PREVIOUS_PANEL
        resolveGuided(KeyEvent.KEYCODE_VOLUME_UP, inverted) shouldBe ReaderAction.NEXT_PANEL

        val disabled = normal.copy(volumeKeysEnabled = false)
        resolveGuided(KeyEvent.KEYCODE_VOLUME_DOWN, disabled) shouldBe null
    }

    private fun resolveGuided(
        keyCode: Int,
        options: ReaderInputDefaultOptions = ReaderInputDefaultOptions(
            volumeKeysEnabled = false,
            volumeKeysInverted = false,
        ),
    ): ReaderAction? {
        return ReaderInputProfileResolver.resolve(
            profile = ReaderInputProfile(),
            defaultOptions = options,
            layer = ReaderInputLayer.GUIDED_READING,
            binding = InputBinding.key(keyCode),
        )
    }
}
