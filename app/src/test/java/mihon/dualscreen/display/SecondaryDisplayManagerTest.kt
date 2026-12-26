package mihon.dualscreen.display

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import mihon.dualscreen.DualScreenPreferences
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore

/** Asking for a rotation is slow, and a phone with one display has no use for it. */
class SecondaryDisplayManagerTest {

    private val main = display(id = 0)
    private val second = display(id = 2)
    private val preferences = DualScreenPreferences(InMemoryPreferenceStore())

    @Test
    fun `the rotation is not read with one display`() {
        preferences.enabled.set(true)

        manager(main).current shouldBe SecondaryDisplayState.Missing

        verify(exactly = 0) { main.rotation }
    }

    @Test
    fun `the rotation is not read while dual screen mode is off`() {
        preferences.enabled.set(false)

        manager(main, second).current shouldBe SecondaryDisplayState.Disabled

        verify(exactly = 0) { main.rotation }
        verify(exactly = 0) { second.rotation }
    }

    @Test
    fun `an active second display is placed with the rotation, which is read once`() {
        preferences.enabled.set(true)

        val state = manager(main, second).current as SecondaryDisplayState.Active

        state.arrangement shouldBe DisplayArrangement.BELOW
        verify(exactly = 1) { main.rotation }
        verify(exactly = 1) { second.rotation }
    }

    private fun display(id: Int) = mockk<Display> {
        every { displayId } returns id
        every { rotation } returns 0
        every { flags } returns 0
        every { mode } returns mockk {
            every { physicalWidth } returns 1920
            every { physicalHeight } returns 1080
        }
    }

    private fun manager(vararg connected: Display): SecondaryDisplayManager {
        val displayManager = mockk<DisplayManager> { every { displays } returns arrayOf(*connected) }
        val context = mockk<Context> {
            every { getSystemService(any<String>()) } returns displayManager
            every { getSystemService(any<Class<DisplayManager>>()) } returns displayManager
        }
        return SecondaryDisplayManager(context, preferences)
    }
}
