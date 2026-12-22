package mihon.dualscreen.companion

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.domain.updates.model.UpdatesWithRelations
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Instant

class HistoryStatsTest {

    private fun cover(mangaId: Long) =
        MangaCover(mangaId, sourceId = 1, isMangaFavorite = true, url = null, lastModified = null)

    private fun update(mangaId: Long, chapterId: Long, read: Boolean = false) = UpdatesWithRelations(
        mangaId = mangaId,
        mangaTitle = "Manga $mangaId",
        chapterId = chapterId,
        chapterName = "Chapter $chapterId",
        scanlator = null,
        chapterUrl = "",
        read = read,
        bookmark = false,
        lastPageRead = 0,
        sourceId = 1,
        dateFetch = Instant.fromEpochMilliseconds(0),
        coverData = cover(mangaId),
    )

    private fun history(mangaId: Long) = HistoryWithRelations(
        id = mangaId,
        chapterId = mangaId,
        mangaId = mangaId,
        title = "Manga $mangaId",
        chapterNumber = 1.0,
        readAt = null,
        readDuration = 0,
        coverData = cover(mangaId),
    )

    @Test
    fun `offers new chapters only for titles in the history`() {
        newChaptersOfReadTitles(listOf(update(1, 10), update(2, 20)), listOf(history(2))) shouldContainExactly
            listOf(update(2, 20))
    }

    @Test
    fun `offers one chapter per title, the newest`() {
        newChaptersOfReadTitles(
            listOf(update(1, 12), update(2, 20), update(1, 11)),
            listOf(history(1), history(2)),
        ) shouldContainExactly listOf(update(1, 12), update(2, 20))
    }

    @Test
    fun `leaves out chapters that are read`() {
        newChaptersOfReadTitles(listOf(update(1, 12, read = true), update(1, 11)), listOf(history(1)))
            .shouldContainExactly(listOf(update(1, 11)))
    }

    @Test
    fun `counts by the day of the reader's time zone`() {
        val times = listOf(
            // Already the 2nd in Berlin
            Instant.parse("2026-01-01T23:30:00Z"),
            Instant.parse("2026-01-02T12:00:00Z"),
            // Already the 3rd in Berlin
            Instant.parse("2026-01-02T23:30:00Z"),
            null,
        )

        countReadOn(LocalDate.of(2026, 1, 2), ZoneId.of("Europe/Berlin"), times) shouldBe 2
    }
}
