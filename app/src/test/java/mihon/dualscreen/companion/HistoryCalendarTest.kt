package mihon.dualscreen.companion

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import org.junit.jupiter.api.Test
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.model.ReadingTime
import tachiyomi.domain.manga.model.MangaCover
import kotlin.time.Instant

class HistoryCalendarTest {

    private val berlin = TimeZone.of("Europe/Berlin")

    private fun chapter(mangaId: Long, number: Double, readAt: String) = HistoryWithRelations(
        id = mangaId * 1000 + number.toLong(),
        chapterId = mangaId * 1000 + number.toLong(),
        mangaId = mangaId,
        title = "Manga $mangaId",
        chapterNumber = number,
        readAt = Instant.parse(readAt),
        readDuration = 0,
        coverData = MangaCover(mangaId, sourceId = 1, isMangaFavorite = true, url = null, lastModified = null),
    )

    private fun time(mangaId: Long, readAt: String, duration: Long = 0) =
        ReadingTime(mangaId, Instant.parse(readAt), duration)

    @Test
    fun `a title is listed on every day it was read, the last read one first`() {
        val days = HistoryCalendar.days(
            listOf(
                chapter(1, 4.0, "2026-12-25T20:00:00Z"),
                chapter(2, 17.0, "2026-12-25T19:00:00Z"),
                chapter(1, 3.0, "2026-12-25T18:00:00Z"),
                chapter(1, 2.0, "2026-12-23T18:00:00Z"),
            ),
            berlin,
        )

        days.keys shouldBe setOf(LocalDate(2026, 12, 25), LocalDate(2026, 12, 23))
        days.getValue(LocalDate(2026, 12, 25)).map { it.mangaId to it.numbers } shouldContainExactly
            listOf(1L to listOf(3.0, 4.0), 2L to listOf(17.0))
        days.getValue(LocalDate(2026, 12, 23)).map { it.numbers } shouldContainExactly listOf(listOf(2.0))
    }

    @Test
    fun `a day ends at midnight of the reader's time zone`() {
        val days = HistoryCalendar.days(listOf(chapter(1, 1.0, "2026-11-30T23:30:00Z")), berlin)

        days.keys shouldBe setOf(LocalDate(2026, 12, 1))
        HistoryCalendar.range(YearMonth(2026, 12), berlin) shouldBe
            (Instant.parse("2026-11-30T23:00:00Z") to Instant.parse("2026-12-31T23:00:00Z"))
    }

    @Test
    fun `chapters are a range only when none is missing between them`() {
        fun chapters(vararg numbers: Double) =
            HistoryCalendar.days(numbers.map { chapter(1, it, "2026-12-25T20:00:00Z") }, berlin)
                .values.single().single().chapters

        chapters(4.0) shouldBe ReadChapters.Range(4.0, 4.0)
        chapters(12.0, 10.5, 10.0, 11.0) shouldBe ReadChapters.Range(10.0, 12.0)
        chapters(3.0, 9.0) shouldBe ReadChapters.Several(2)
        chapters(-1.0) shouldBe ReadChapters.Several(1)
        chapters(-1.0, 3.0) shouldBe ReadChapters.Several(2)
    }

    @Test
    fun `the first week starts with the days before the month left out`() {
        HistoryCalendar.daysBefore(YearMonth(2026, 12), DayOfWeek.MONDAY) shouldBe 1
        HistoryCalendar.daysBefore(YearMonth(2026, 12), DayOfWeek.SUNDAY) shouldBe 2
        HistoryCalendar.daysBefore(YearMonth(2026, 6), DayOfWeek.MONDAY) shouldBe 0

        HistoryCalendar.weeks(YearMonth(2026, 12), DayOfWeek.MONDAY) shouldBe 5
        HistoryCalendar.weeks(YearMonth(2026, 2), DayOfWeek.SUNDAY) shouldBe 4
        HistoryCalendar.weeks(YearMonth(2026, 8), DayOfWeek.MONDAY) shouldBe 6
    }

    @Test
    fun `opens at the last read month, and the arrows stop at the first one and at today`() {
        val today = LocalDate(2026, 12, 25)
        val times = listOf(time(1, "2026-10-02T12:00:00Z"), time(1, "2026-11-02T12:00:00Z"))

        fun months(chosen: YearMonth?) = HistoryCalendar.months(times, today, chosen, berlin)

        months(null) shouldBe ShownMonth(YearMonth(2026, 11), hasEarlier = true, hasLater = true)
        months(YearMonth(2026, 10)) shouldBe ShownMonth(YearMonth(2026, 10), hasEarlier = false, hasLater = true)
        months(YearMonth(2026, 12)) shouldBe ShownMonth(YearMonth(2026, 12), hasEarlier = true, hasLater = false)
        HistoryCalendar.months(emptyList(), today, null, berlin) shouldBe
            ShownMonth(YearMonth(2026, 12), hasEarlier = false, hasLater = false)
    }

    @Test
    fun `a clock that was ahead does not lock the months`() {
        HistoryCalendar.months(
            listOf(time(1, "2027-03-02T12:00:00Z")),
            LocalDate(2026, 12, 25),
            chosen = null,
            berlin,
        ) shouldBe ShownMonth(YearMonth(2027, 3), hasEarlier = false, hasLater = false)
    }

    @Test
    fun `shows the chosen day, else the last read one of the month`() {
        val month = YearMonth(2026, 12)
        val read = setOf(LocalDate(2026, 12, 20), LocalDate(2026, 12, 23))

        HistoryCalendar.shownDay(month, read, chosen = null) shouldBe LocalDate(2026, 12, 23)
        HistoryCalendar.shownDay(month, read, LocalDate(2026, 12, 9)) shouldBe LocalDate(2026, 12, 9)
        HistoryCalendar.shownDay(month, read, LocalDate(2026, 11, 9)) shouldBe LocalDate(2026, 12, 23)
        HistoryCalendar.shownDay(month, emptySet(), chosen = null) shouldBe null
    }

    @Test
    fun `the trail of a title counts chapters, days and time`() {
        val times = listOf(
            time(1, "2026-12-01T12:00:00Z", 1000),
            time(2, "2026-12-02T12:00:00Z", 9000),
            time(1, "2026-12-24T12:00:00Z", 2000),
            time(1, "2026-12-24T18:00:00Z", 3000),
        )

        HistoryCalendar.trail(1, times, berlin) shouldBe
            Trail(chapters = 3, days = 2, duration = 6000, last = LocalDate(2026, 12, 24))
        HistoryCalendar.trail(3, times, berlin) shouldBe null
    }

    @Test
    fun `the list scrolls to the day, else to the next older one`() {
        val headers = listOf(LocalDate(2026, 12, 25), LocalDate(2026, 12, 22), LocalDate(2026, 12, 4))

        HistoryCalendar.header(headers, LocalDate(2026, 12, 22)) shouldBe LocalDate(2026, 12, 22)
        HistoryCalendar.header(headers, LocalDate(2026, 12, 21)) shouldBe LocalDate(2026, 12, 4)
        HistoryCalendar.header(headers, LocalDate(2026, 12, 1)) shouldBe LocalDate(2026, 12, 4)
        HistoryCalendar.header(emptyList(), LocalDate(2026, 12, 1)) shouldBe null
    }

    @Test
    fun `the podium has the titles read longest, without those without a time`() {
        val times = listOf(
            time(1, "2026-12-01T12:00:00Z", 100),
            time(2, "2026-12-01T12:00:00Z", 300),
            time(1, "2026-12-02T12:00:00Z", 250),
            time(3, "2026-12-02T12:00:00Z", 0),
            time(4, "2026-12-02T12:00:00Z", 10),
            time(5, "2026-12-02T12:00:00Z", 20),
        )

        HistoryNumbers.podium(times) shouldContainExactly listOf(1L to 350L, 2L to 300L, 5L to 20L)
        HistoryNumbers.podium(emptyList()).shouldBeEmpty()
    }

    @Test
    fun `counts chapters by the weekday of the reader's time zone`() {
        val times = listOf(
            // Already Monday in Berlin
            time(1, "2026-12-20T23:30:00Z"),
            time(1, "2026-12-21T12:00:00Z"),
            time(1, "2026-12-27T12:00:00Z"),
        )

        HistoryNumbers.weekdays(times, DayOfWeek.MONDAY, berlin) shouldContainExactly
            listOf(
                DayOfWeek.MONDAY to 2,
                DayOfWeek.TUESDAY to 0,
                DayOfWeek.WEDNESDAY to 0,
                DayOfWeek.THURSDAY to 0,
                DayOfWeek.FRIDAY to 0,
                DayOfWeek.SATURDAY to 0,
                DayOfWeek.SUNDAY to 1,
            )
        HistoryNumbers.weekdays(times, DayOfWeek.SUNDAY, berlin).first() shouldBe (DayOfWeek.SUNDAY to 1)
    }
}
