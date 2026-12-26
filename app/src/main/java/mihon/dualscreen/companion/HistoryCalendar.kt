package mihon.dualscreen.companion

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.plusMonth
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.model.ReadingTime
import tachiyomi.domain.manga.model.MangaCover
import kotlin.math.floor
import kotlin.time.Instant

/** The chapters of a title on one day. */
internal sealed interface ReadChapters {

    /** None is missing between [first] and [last], which can be the same. */
    data class Range(val first: Double, val last: Double) : ReadChapters

    /** For chapters without a number, and for those with others between them. */
    data class Several(val count: Int) : ReadChapters
}

/**
 * A title on one day.
 *
 * @property numbers The chapters read that day, in their order.
 * @property lastChapter The id of the one read last.
 */
internal data class ReadTitle(
    val mangaId: Long,
    val title: String,
    val cover: MangaCover,
    val numbers: List<Double>,
    val lastChapter: Long,
) {
    val chapters: ReadChapters
        get() {
            val whole = numbers.map(::floor)
            val isRange = numbers.first() >= 0 && whole.zipWithNext().all { (a, b) -> b - a <= 1 }
            if (!isRange) return ReadChapters.Several(numbers.size)
            return ReadChapters.Range(numbers.first(), numbers.last())
        }
}

internal data class ShownMonth(val month: YearMonth, val hasEarlier: Boolean, val hasLater: Boolean)

/**
 * Everything ever read of one title.
 *
 * @property duration In milliseconds.
 * @property last The day it was read last.
 */
internal data class Trail(val chapters: Int, val days: Int, val duration: Long, val last: LocalDate)

/** What was read on which day. Mihon's list only has the last day of every title. */
internal object HistoryCalendar {

    private fun Instant.day(zone: TimeZone) = toLocalDateTime(zone).date
    private val LocalDate.yearMonth get() = YearMonth(year, month.number)

    /** @param chapters The last read one first, and so are the titles of a day. */
    fun days(chapters: List<HistoryWithRelations>, zone: TimeZone): Map<LocalDate, List<ReadTitle>> =
        chapters.filter { it.readAt != null }.groupBy { it.readAt!!.day(zone) }.mapValues { (_, day) ->
            day.groupBy { it.mangaId }.map { (id, read) ->
                val numbers = read.map { it.chapterNumber }.sorted()
                ReadTitle(id, read[0].title, read[0].coverData, numbers, read[0].chapterId)
            }
        }

    /** The first moment of the month, and that of the next. */
    fun range(month: YearMonth, zone: TimeZone): Pair<Instant, Instant> =
        month.firstDay.atStartOfDayIn(zone) to month.plusMonth().firstDay.atStartOfDayIn(zone)

    fun daysBefore(month: YearMonth, firstDayOfWeek: DayOfWeek): Int =
        (month.firstDay.dayOfWeek.isoDayNumber - firstDayOfWeek.isoDayNumber).mod(7)

    fun weeks(month: YearMonth, firstDayOfWeek: DayOfWeek): Int =
        (daysBefore(month, firstDayOfWeek) + month.numberOfDays + 6) / 7

    /**
     * @param times The oldest first.
     * @param chosen Null until the user chooses a month.
     */
    fun months(times: List<ReadingTime>, today: LocalDate, chosen: YearMonth?, zone: TimeZone): ShownMonth {
        val first = times.firstOrNull()?.readAt?.day(zone)?.yearMonth
        val last = times.lastOrNull()?.readAt?.day(zone)?.yearMonth
        val shown = chosen ?: last ?: today.yearMonth
        return ShownMonth(
            month = shown,
            hasEarlier = first != null && first < shown,
            hasLater = shown < maxOf(today.yearMonth, last ?: today.yearMonth),
        )
    }

    /** Null in a month in which nothing was read. */
    fun shownDay(month: YearMonth, read: Set<LocalDate>, chosen: LocalDate?): LocalDate? =
        chosen?.takeIf { it.yearMonth == month } ?: read.maxOrNull()

    /** Null when nothing of the title is left in the history. */
    fun trail(mangaId: Long, times: List<ReadingTime>, zone: TimeZone): Trail? {
        val own = times.filter { it.mangaId == mangaId }
        if (own.isEmpty()) return null
        val days = own.map { it.readAt.day(zone) }
        return Trail(own.size, days.distinct().size, own.sumOf { it.duration }, days.max())
    }

    /** @param headers The days of the list on the main display, the newest first. */
    fun header(headers: List<LocalDate>, date: LocalDate): LocalDate? =
        headers.firstOrNull { it <= date } ?: headers.lastOrNull()
}

/** What Mihon's statistics do not have. */
internal object HistoryNumbers {

    private const val PODIUM = 3

    /** The ids of the titles read longest, with the milliseconds. */
    fun podium(times: List<ReadingTime>): List<Pair<Long, Long>> = times
        .groupingBy { it.mangaId }
        .fold(0L) { sum, time -> sum + time.duration }
        .toList()
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
        .take(PODIUM)

    /** The number of chapters for every day of the week, in the order of the calendar. */
    fun weekdays(times: List<ReadingTime>, firstDayOfWeek: DayOfWeek, zone: TimeZone): List<Pair<DayOfWeek, Int>> {
        val counts = times.groupingBy { it.readAt.toLocalDateTime(zone).dayOfWeek }.eachCount()
        return List(7) { DayOfWeek((firstDayOfWeek.isoDayNumber - 1 + it) % 7 + 1) }.map { it to (counts[it] ?: 0) }
    }
}
