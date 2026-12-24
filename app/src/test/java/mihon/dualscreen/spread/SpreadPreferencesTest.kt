package mihon.dualscreen.spread

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.InMemoryPreferenceStore.InMemoryPreference

class SpreadPreferencesTest {

    private fun preferencesWith(key: String, value: Boolean) = SpreadPreferences(
        InMemoryPreferenceStore(sequenceOf(InMemoryPreference(key, value, false))),
    )

    @Test
    fun `what 0_1_x switched on by itself does not turn on two pages in wide windows`() {
        preferencesWith("side_by_side_mode", true).inWideWindows.get() shouldBe false
    }

    @Test
    fun `what the user chose for a fold in 0_1_x is kept`() {
        preferencesWith("auto_enable_book_mode", false).onFold.get() shouldBe false
    }
}
