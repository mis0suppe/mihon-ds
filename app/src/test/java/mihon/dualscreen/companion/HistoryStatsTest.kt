package mihon.dualscreen.companion

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

class HistoryStatsTest {

    @Test
    fun `a day ends at midnight of the reader's time zone`() {
        val berlin = ZoneId.of("Europe/Berlin")

        timeUntilNextDay(LocalDateTime.of(2026, 1, 2, 23, 59, 50).atZone(berlin)) shouldBe 10.seconds
        timeUntilNextDay(LocalDateTime.of(2026, 1, 2, 0, 0).atZone(berlin)) shouldBe 24.hours
        // The clocks go forward that night
        timeUntilNextDay(LocalDateTime.of(2026, 3, 29, 0, 0).atZone(berlin)) shouldBe 23.hours
    }

    @Test
    fun `the day changes at midnight and not before`() = runTest {
        val start = LocalDateTime.of(2026, 1, 2, 23, 59, 50).atZone(ZoneId.of("Europe/Berlin"))
        val days = mutableListOf<LocalDate>()
        backgroundScope.launch { days { start.plus(testScheduler.currentTime, ChronoUnit.MILLIS) }.toList(days) }

        advanceTimeBy(10.seconds)
        days shouldContainExactly listOf(LocalDate.of(2026, 1, 2))

        advanceTimeBy(1.seconds)
        days shouldContainExactly listOf(LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3))
    }
}
