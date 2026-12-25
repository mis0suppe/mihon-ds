package mihon.dualscreen.companion

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import kotlin.random.Random
import kotlin.time.Instant

class LibraryStageTest {

    private fun title(id: Long, unread: Long = 1, lastRead: Long? = null) = LibraryManga(
        manga = Manga.create().copy(id = id),
        categories = listOf(0),
        totalChapters = 10,
        readCount = 10 - unread,
        bookmarkCount = 0,
        latestUpload = null,
        chapterFetchedAt = null,
        lastRead = lastRead?.let(Instant::fromEpochSeconds),
    )

    private fun chapters(vararg read: Boolean) =
        read.mapIndexed { index, isRead -> Chapter.create().copy(id = index + 1L, read = isRead) }

    @Test
    fun `a category offers what is left to read, the last read title first`() {
        val titles =
            listOf(title(1, lastRead = 5), title(2, unread = 0, lastRead = 9), title(3), title(4, lastRead = 7))

        LibraryStage.readable(titles).map { it.id } shouldContainExactly listOf(4L, 1L, 3L)
    }

    @Test
    fun `goes on with the last chapter until it is finished`() {
        LibraryStage.nextChapter(chapters(true, false, false), lastRead = 2, orFirstUnread = false)?.id shouldBe 2
        LibraryStage.nextChapter(chapters(true, true, false), lastRead = 2, orFirstUnread = false)?.id shouldBe 3
    }

    @Test
    fun `a title read to its end has no next chapter`() {
        LibraryStage.nextChapter(chapters(false, true), lastRead = 2, orFirstUnread = false) shouldBe null
        LibraryStage.nextChapter(chapters(true, true), lastRead = 2, orFirstUnread = true) shouldBe null
    }

    @Test
    fun `a title that was chosen goes on with a chapter that was left out`() {
        LibraryStage.nextChapter(chapters(false, true), lastRead = 2, orFirstUnread = true)?.id shouldBe 1
    }

    @Test
    fun `without history, or when its chapter is gone, the first unread chapter is next`() {
        LibraryStage.nextChapter(chapters(true, false, false), lastRead = null, orFirstUnread = false)?.id shouldBe 2
        LibraryStage.nextChapter(chapters(true, false, false), lastRead = 99, orFirstUnread = false)?.id shouldBe 2
    }

    @Test
    fun `random brings another title that can be read on`() {
        val titles = listOf(title(1), title(2, unread = 0), title(3))

        repeat(20) { LibraryStage.random(titles, shown = 1, Random(it)) shouldBe 3L }
        LibraryStage.random(listOf(title(1)), shown = 1, Random) shouldBe null
        LibraryStage.random(emptyList(), shown = null, Random) shouldBe null
    }
}
