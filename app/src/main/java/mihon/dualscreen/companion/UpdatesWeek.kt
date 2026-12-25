package mihon.dualscreen.companion

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.updates.model.UpdatesWithRelations
import kotlin.time.Instant

/**
 * A title on one day of the week.
 *
 * @property released The ids of its new chapters, none while the title is only expected.
 * @property chapterName The newest of them, for chapters without a number.
 */
internal data class WeekTitle(
    val mangaId: Long,
    val released: List<Long>,
    val chapterName: String?,
) {
    val isExpected get() = released.isEmpty()
}

internal data class WeekDay(val date: LocalDate, val titles: List<WeekTitle>)

/**
 * A title with what it takes to go on with it.
 *
 * @property next The chapter to open, null when everything is read.
 * @property released The new chapters from the first to the last.
 * @property ahead How many unread chapters come before the new ones.
 * @property read How many of the [total] chapters are read.
 */
internal data class WeekCard(
    val title: WeekTitle,
    val manga: Manga,
    val next: Chapter?,
    val released: List<Chapter>,
    val ahead: Int,
    val read: Int,
    val total: Int,
) {
    /** Whether the title goes on with a new chapter. */
    val isNext get() = next != null && next.id in title.released
}

/** What came out in the last days and what is expected in the next ones. */
internal object UpdatesWeek {

    private const val DAYS_BEFORE = 4
    private const val DAYS_AFTER = 2

    /** @param updates What the main display shows, so that both have the same filters. */
    fun days(
        today: LocalDate,
        updates: List<UpdatesWithRelations>,
        upcoming: List<Manga>,
        timeZone: TimeZone,
    ): List<WeekDay> {
        fun Instant.day() = toLocalDateTime(timeZone).date
        val updatesByDay = updates.groupBy { it.dateFetch.day() }
        val upcomingByDay = upcoming.groupBy { it.expectedNextUpdate?.day() }
        return (-DAYS_BEFORE..DAYS_AFTER).map { offset ->
            val date = today.plus(offset, DateTimeUnit.DAY)
            val released = updatesByDay[date].orEmpty().groupBy { it.mangaId }.map { (id, chapters) ->
                WeekTitle(id, chapters.map { it.chapterId }, chapters.first().chapterName)
            }
            val expected = upcomingByDay[date].orEmpty()
                .filter { manga -> released.none { it.mangaId == manga.id } }
                .map { WeekTitle(it.id, released = emptyList(), chapterName = null) }
            WeekDay(date, released + expected)
        }
    }

    /** @param chosen Null until the user chooses a day. */
    fun shownDay(days: List<WeekDay>, today: LocalDate, chosen: LocalDate?): LocalDate =
        chosen?.takeIf { date -> days.any { it.date == date } }
            ?: days.lastOrNull { day -> day.titles.any { !it.isExpected } }?.date
            ?: days.firstOrNull { it.titles.isNotEmpty() }?.date
            ?: today

    /**
     * @param chapters All of the title, from the first to the last.
     * @param lastRead Null without history.
     */
    fun card(title: WeekTitle, manga: Manga, chapters: List<Chapter>, lastRead: Long?) = WeekCard(
        title = title,
        manga = manga,
        next = LibraryStage.nextChapter(chapters, lastRead, orFirstUnread = true),
        released = chapters.filter { it.id in title.released },
        ahead = chapters.takeWhile { it.id !in title.released }.count { !it.read },
        read = chapters.count { it.read },
        total = chapters.size,
    )

    /** What can be read on with at once comes first, what is only expected last. */
    fun ordered(cards: List<WeekCard>): List<WeekCard> =
        cards.sortedWith(compareBy({ it.title.isExpected }, { it.next == null }, { !it.isNext }, { it.ahead }))
}
