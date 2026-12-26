package mihon.dualscreen.companion

import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.download.model.Download
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsViewModelTest {

    private val failed = Download(mockk(), Manga.create().copy(id = 1), Chapter.create().copy(id = 4))

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun manager(running: Boolean) = mockk<DownloadManager>(relaxed = true) {
        every { queueState } returns MutableStateFlow(listOf(failed))
        every { isDownloaderRunning } returns flowOf(running)
    }

    private fun viewModel(manager: DownloadManager) = DownloadsViewModel(
        downloadManager = manager,
        context = mockk(relaxed = true),
        preferences = mockk(relaxed = true),
        dualScreenPreferences = mockk(relaxed = true),
    )

    @Test
    fun `a failed download stays one when the queue cannot start again`() {
        val manager = manager(running = false)

        viewModel(manager).retry(listOf(failed))

        // Queued anew it would wait without a word about what is wrong
        coVerify(exactly = 0) { manager.cancelQueuedDownloads(any()) }
        verify { manager.startDownloads() }
    }

    @Test
    fun `a failed download is queued again while others are loading`() {
        val manager = manager(running = true)

        viewModel(manager).retry(listOf(failed))

        coVerify {
            manager.cancelQueuedDownloads(listOf(failed))
            manager.downloadChapters(failed.manga, listOf(failed.chapter), autoStart = false)
        }
    }
}
