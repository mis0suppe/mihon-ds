package mihon.dualscreen.display

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DisplayChoicesTest {

    private val builtIn = ConnectedDisplay(id = 2, name = "Built-in")
    private val monitor = ConnectedDisplay(id = 5, name = "Monitor")
    private val auto = DualScreenOptions.AUTO_DISPLAY_ID

    @Test
    fun `there is nothing to choose with one display or none`() {
        DisplayChoices.of(emptyList(), chosenId = auto) shouldBe emptyList()
        DisplayChoices.of(listOf(builtIn), chosenId = auto) shouldBe emptyList()
    }

    @Test
    fun `automatic comes before the connected displays`() {
        DisplayChoices.of(listOf(builtIn, monitor), chosenId = auto) shouldBe listOf(
            DisplayChoice.Automatic,
            DisplayChoice.Connected(2, "Built-in"),
            DisplayChoice.Connected(5, "Monitor"),
        )
    }

    @Test
    fun `a chosen display can be changed back while it is the only one`() {
        DisplayChoices.of(listOf(builtIn), chosenId = 2) shouldBe listOf(
            DisplayChoice.Automatic,
            DisplayChoice.Connected(2, "Built-in"),
        )
    }

    @Test
    fun `a chosen display that is gone stays in the list`() {
        DisplayChoices.of(listOf(builtIn), chosenId = 7) shouldBe listOf(
            DisplayChoice.Automatic,
            DisplayChoice.Connected(2, "Built-in"),
            DisplayChoice.Disconnected(7),
        )
        DisplayChoices.of(emptyList(), chosenId = 7) shouldBe listOf(
            DisplayChoice.Automatic,
            DisplayChoice.Disconnected(7),
        )
    }

    @Test
    fun `displays with the same name can be told apart`() {
        DisplayChoices.of(listOf(monitor, monitor.copy(id = 6), builtIn), chosenId = auto) shouldBe listOf(
            DisplayChoice.Automatic,
            DisplayChoice.Connected(5, "Monitor (5)"),
            DisplayChoice.Connected(6, "Monitor (6)"),
            DisplayChoice.Connected(2, "Built-in"),
        )
    }
}
