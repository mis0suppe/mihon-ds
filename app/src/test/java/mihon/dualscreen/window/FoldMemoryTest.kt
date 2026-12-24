package mihon.dualscreen.window

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class FoldMemoryTest {

    private val unfolded = WindowBounds(0, 0, 2076, 2152)
    private val folded = WindowBounds(0, 0, 1038, 2152)
    private val fold = WindowFold(left = 1038, right = 1038, vertical = true)

    private val memory = FoldMemory()

    @Test
    fun `a window that was never seen is unknown, which is not the same as having no fold`() {
        memory[unfolded] shouldBe null

        memory[unfolded] = WindowLayout(fold = null)
        memory[unfolded] shouldBe WindowLayout(fold = null)
    }

    @Test
    fun `every window keeps its own fold while the device is folded and unfolded`() {
        memory[unfolded] = WindowLayout(fold)
        memory[folded] = WindowLayout(fold = null)

        memory[unfolded] shouldBe WindowLayout(fold)
        memory[folded] shouldBe WindowLayout(fold = null)
    }

    @Test
    fun `the newest layout of a window counts`() {
        memory[unfolded] = WindowLayout(fold)
        memory[unfolded] = WindowLayout(fold = null)

        memory[unfolded] shouldBe WindowLayout(fold = null)
    }

    @Test
    fun `a window that is resized many times does not fill the memory`() {
        memory[unfolded] = WindowLayout(fold)
        repeat(100) {
            memory[WindowBounds(0, 0, it, it)] = WindowLayout(fold = null)
            memory[unfolded]
        }

        memory.size shouldBe FoldMemory.MAX_WINDOWS
        // Used all the time, so others are forgotten first
        memory[unfolded] shouldBe WindowLayout(fold)
    }
}
