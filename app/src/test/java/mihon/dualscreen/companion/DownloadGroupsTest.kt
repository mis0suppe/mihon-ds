package mihon.dualscreen.companion

import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.util.system.NetworkState
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR

class DownloadGroupsTest {

    private val source = mockk<HttpSource>()

    private fun download(manga: Long, chapter: Long, number: Double = chapter.toDouble()) = Download(
        source,
        Manga.create().copy(id = manga),
        Chapter.create().copy(id = chapter, chapterNumber = number),
    )

    @Test
    fun `titles stand in the order of the queue, each one once`() {
        val queue = listOf(download(1, 4), download(2, 12), download(1, 5))

        DownloadGroups.of(queue).map { group -> group.manga.id to group.downloads.map { it.chapter.id } }
            .shouldContainExactly(1L to listOf(4L, 5L), 2L to listOf(12L))
    }

    @Test
    fun `a title moves to the top with all of its chapters`() {
        val queue = listOf(download(1, 4), download(2, 12), download(1, 5), download(2, 13))

        DownloadGroups.toTop(queue, mangaId = 2).map { it.chapter.id } shouldContainExactly listOf(12L, 13L, 4L, 5L)
    }

    @Test
    fun `behind the running download wait all other chapters and the next two titles`() {
        val running = download(2, 12)
        val queue = listOf(download(1, 4), running, download(1, 5), download(2, 13), download(3, 1), download(4, 1))

        val waiting = DownloadGroups.waiting(queue, running)
        waiting.chapters shouldBe 5
        waiting.titles.map { it.id } shouldContainExactly listOf(1L, 3L)
    }

    @Test
    fun `more chapters of the same title have no cover of their own`() {
        val running = download(1, 4)

        DownloadGroups.waiting(listOf(running, download(1, 5)), running) shouldBe WaitingDownloads(1, emptyList())
        DownloadGroups.waiting(listOf(running), running) shouldBe WaitingDownloads(0, emptyList())
    }

    @Test
    fun `the range of chapters needs a number for all of them`() {
        DownloadGroups.range(listOf(download(1, 6), download(1, 4), download(1, 5))) shouldBe (4.0 to 6.0)
        DownloadGroups.range(listOf(download(1, 4), download(1, 5, number = -1.0))) shouldBe null
    }

    @Test
    fun `the download that a pause has stopped has not failed`() {
        // Pausing marks it as an error
        DownloadGroups.hasFailed(Download.State.ERROR, paused = true) shouldBe false
        DownloadGroups.hasFailed(Download.State.ERROR, paused = false) shouldBe true
        DownloadGroups.hasFailed(Download.State.QUEUE, paused = false) shouldBe false
    }

    @Test
    fun `the network is named when it keeps the downloads from starting`() {
        val offline = NetworkState(isConnected = false, isValidated = false, isWifi = false)
        val mobile = NetworkState(isConnected = true, isValidated = true, isWifi = false)
        val wifi = mobile.copy(isWifi = true)

        DownloadGroups.networkIssue(offline, onlyOverWifi = true) shouldBe MR.strings.download_notifier_no_network
        DownloadGroups.networkIssue(mobile, onlyOverWifi = true) shouldBe MR.strings.download_notifier_text_only_wifi
        DownloadGroups.networkIssue(mobile, onlyOverWifi = false) shouldBe null
        DownloadGroups.networkIssue(wifi, onlyOverWifi = true) shouldBe null
    }
}
