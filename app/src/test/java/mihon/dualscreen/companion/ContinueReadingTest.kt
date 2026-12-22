package mihon.dualscreen.companion

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.manga.model.MangaCover

class ContinueReadingTest {

    private fun history(mangaId: Long, chapterId: Long = mangaId * 10) = HistoryWithRelations(
        id = chapterId,
        chapterId = chapterId,
        mangaId = mangaId,
        title = "Manga $mangaId",
        chapterNumber = 1.0,
        readAt = null,
        readDuration = 0,
        coverData = MangaCover(mangaId, sourceId = 1, isMangaFavorite = true, url = null, lastModified = null),
    )

    private fun chapter(id: Long, lastPageRead: Int = 0) =
        Chapter.create().copy(id = id, lastPageRead = lastPageRead)

    @Test
    fun `offers the newest title with the page it stopped at`() = runTest {
        val newest = history(1)
        val chapter = chapter(10, lastPageRead = 7)

        findContinueReading(listOf(newest, history(2))) { if (it == newest) chapter else chapter(20) } shouldBe
            ContinueReading(newest, chapter)
    }

    @Test
    fun `skips titles without a next chapter`() = runTest {
        val second = history(2)
        val chapter = chapter(21)

        findContinueReading(listOf(history(1), second)) { chapter.takeIf { _ -> it == second } } shouldBe
            ContinueReading(second, chapter)
    }

    @Test
    fun `asks once per title, for its newest entry`() = runTest {
        val asked = mutableListOf<Long>()

        findContinueReading(listOf(history(1, 12), history(1, 11), history(2, 20))) {
            asked += it.chapterId
            null
        } shouldBe null

        asked shouldContainExactly listOf(12L, 20L)
    }

    @Test
    fun `gives up after a few titles`() = runTest {
        var asked = 0

        findContinueReading((1L..100L).map { history(it) }) {
            asked++
            null
        } shouldBe null

        asked shouldBe 10
    }

    @Test
    fun `offers nothing without history`() = runTest {
        findContinueReading(emptyList()) { chapter(1) } shouldBe null
    }
}
