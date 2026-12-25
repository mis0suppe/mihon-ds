package mihon.dualscreen.companion

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.domain.updates.model.UpdatesWithRelations
import kotlin.time.Instant

class UpdatesWeekTest {

    private val zone = TimeZone.of("Europe/Berlin")
    private val today = LocalDate(2026, 12, 25)

    private fun at(daysAgo: Int, hour: Int = 12): Instant {
        val date = today.plus(-daysAgo, DateTimeUnit.DAY)
        return LocalDateTime(date.year, date.month, date.day, hour, 30).toInstant(zone)
    }

    private fun update(manga: Long, chapter: Long, fetched: Instant) = UpdatesWithRelations(
        mangaId = manga,
        mangaTitle = "Manga $manga",
        chapterId = chapter,
        chapterName = "Chapter $chapter",
        scanlator = null,
        chapterUrl = "",
        read = false,
        bookmark = false,
        lastPageRead = 0,
        sourceId = 1,
        dateFetch = fetched,
        coverData = MangaCover(manga, 1, true, null, Instant.fromEpochSeconds(0)),
    )

    private fun manga(id: Long, next: Instant? = null) =
        Manga.create().copy(id = id, nextUpdate = next)

    private fun days(updates: List<UpdatesWithRelations>, upcoming: List<Manga> = emptyList()) =
        UpdatesWeek.days(today, updates, upcoming, zone)

    private fun chapters(vararg read: Boolean) =
        read.mapIndexed { index, isRead -> Chapter.create().copy(id = index + 1L, read = isRead) }

    private fun card(released: List<Long>, chapters: List<Chapter>, lastRead: Long? = null) =
        UpdatesWeek.card(WeekTitle(1, released, "Chapter"), manga(1), chapters, lastRead)

    @Test
    fun `the week has four days before today and two after it`() {
        days(emptyList()).map { it.date.day } shouldContainExactly listOf(21, 22, 23, 24, 25, 26, 27)
    }

    @Test
    fun `a day has every title once, with all of its new chapters`() {
        val days = days(
            listOf(update(1, 12, at(0)), update(2, 20, at(0)), update(1, 11, at(0)), update(1, 10, at(1))),
        )

        days[4].titles.map { it.mangaId to it.released } shouldContainExactly
            listOf(1L to listOf(12L, 11L), 2L to listOf(20L))
        days[3].titles.map { it.released } shouldContainExactly listOf(listOf(10L))
    }

    @Test
    fun `days are those of the clock on the wall`() {
        days(listOf(update(1, 1, at(1, hour = 23)), update(2, 2, at(0, hour = 0))))
            .map { it.titles.size } shouldContainExactly listOf(0, 0, 0, 1, 1, 0, 0)
    }

    @Test
    fun `older updates and later expectations stay out`() {
        days(listOf(update(1, 1, at(5))), listOf(manga(2, at(-3)), manga(3)))
            .all { it.titles.isEmpty() } shouldBe true
    }

    @Test
    fun `expected titles stand behind what is new`() {
        val days = days(listOf(update(1, 1, at(0))), listOf(manga(1, at(0)), manga(2, at(0)), manga(3, at(-1))))

        // The first one is already here
        days[4].titles.map { it.mangaId to it.isExpected } shouldContainExactly listOf(1L to false, 2L to true)
        days[5].titles.map { it.mangaId } shouldContainExactly listOf(3L)
    }

    @Test
    fun `opens with the newest day that has something new`() {
        val days = days(listOf(update(1, 1, at(2)), update(1, 2, at(3))), listOf(manga(2, at(0))))

        UpdatesWeek.shownDay(days, today, chosen = null).day shouldBe 23
        UpdatesWeek.shownDay(days, today, chosen = LocalDate(2026, 12, 27)).day shouldBe 27
        // Chosen some days ago
        UpdatesWeek.shownDay(days, today, chosen = LocalDate(2026, 12, 20)).day shouldBe 23
    }

    @Test
    fun `without anything new it opens with what comes next, or today`() {
        UpdatesWeek.shownDay(days(emptyList(), listOf(manga(1, at(-2)))), today, null).day shouldBe 27
        UpdatesWeek.shownDay(days(emptyList()), today, null) shouldBe today
    }

    @Test
    fun `the new chapter is the next one`() {
        card(listOf(3), chapters(true, true, false), lastRead = 2).run {
            next?.id shouldBe 3
            isNext shouldBe true
            ahead shouldBe 0
            read shouldBe 2
            total shouldBe 3
        }
    }

    @Test
    fun `chapters are left before the new one`() {
        card(listOf(5, 4), chapters(true, false, false, false, false), lastRead = 1).run {
            next?.id shouldBe 2
            isNext shouldBe false
            ahead shouldBe 2
            released.map { it.id } shouldContainExactly listOf(4L, 5L)
        }
    }

    @Test
    fun `everything left is ahead of a chapter that is only expected`() {
        card(emptyList(), chapters(true, false, false), lastRead = 1).ahead shouldBe 2
        card(emptyList(), chapters(true, true), lastRead = 2).next shouldBe null
    }

    @Test
    fun `titles that go on with the new chapter come first, those read to the end last`() {
        val done = card(listOf(2), chapters(true, true))
        val behind = card(listOf(4), chapters(true, false, false, false))
        val next = card(listOf(2), chapters(true, false))
        val expected = card(emptyList(), chapters(true, false))

        UpdatesWeek.ordered(listOf(expected, done, behind, next)) shouldContainExactly
            listOf(next, behind, done, expected)
    }
}
