package mihon.dualscreen.reader

import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PagesInOrderTest {

    private val pages = List(3) { ReaderPage(it) }
    private val asked = mutableListOf<Int>()

    private fun TestScope.start(load: (ReaderPage) -> Unit = { it.status = Page.State.DownloadImage }) {
        backgroundScope.launch {
            loadInOrder(pages) {
                asked += it.index
                load(it)
            }
        }
        advanceTimeBy(1_000)
    }

    private fun TestScope.set(index: Int, status: Page.State) {
        pages[index].status = status
        advanceTimeBy(1_000)
    }

    @Test
    fun `a page is asked for once everything nearer has arrived or failed`() = runTest {
        start()
        asked shouldBe listOf(0)

        set(0, Page.State.Ready)
        asked shouldBe listOf(0, 1)

        set(1, Page.State.Error(Exception()))
        asked shouldBe listOf(0, 1, 2)
    }

    @Test
    fun `pages that are already loading are left alone`() = runTest {
        pages.forEach { it.status = Page.State.DownloadImage }
        start()
        set(0, Page.State.Ready)
        asked shouldBe emptyList()
    }

    @Test
    fun `a cancelled page is asked for again`() = runTest {
        start()
        set(0, Page.State.Queue)
        asked shouldBe listOf(0, 0)
    }

    @Test
    fun `a page that something else asks for right away is left to it`() = runTest {
        start()
        pages[0].status = Page.State.Queue
        advanceTimeBy(300)
        set(0, Page.State.DownloadImage)
        asked shouldBe listOf(0)
    }

    @Test
    fun `a page that is cancelled before it starts is asked for again`() = runTest {
        start(load = {})
        advanceTimeBy(600)
        asked shouldBe listOf(0, 0, 0)
    }

    @Test
    fun `a nearer page that is cancelled later goes first`() = runTest {
        pages[0].status = Page.State.DownloadImage
        pages[1].status = Page.State.DownloadImage
        pages[2].status = Page.State.DownloadImage
        start()
        set(1, Page.State.Queue)
        asked shouldBe emptyList()

        set(0, Page.State.Ready)
        asked shouldBe listOf(1)
    }

    @Test
    fun `a failed page is not asked for again, but a retry that is cancelled is`() = runTest {
        pages.forEach { it.status = Page.State.Ready }
        pages[1].status = Page.State.Error(Exception())
        start()
        advanceTimeBy(5_000)
        asked shouldBe emptyList()

        set(1, Page.State.DownloadImage)
        set(1, Page.State.Queue)
        asked shouldBe listOf(1)
    }

    @Test
    fun `no pages need no loading`() = runTest {
        loadInOrder(emptyList()) { asked += it.index }
        asked shouldBe emptyList()
    }
}
