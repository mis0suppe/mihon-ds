package mihon.dualscreen.guided

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PanelQueueTest {

    private val queue = PanelQueue<String>(capacity = 3)
    private val started = mutableListOf<String>()
    private val page = PagePanels(100, 200, emptyList())

    /** Each page takes 100 ms. */
    private fun TestScope.work(result: (String) -> PagePanels = { page }) = backgroundScope.launch {
        queue.work {
            started += it
            delay(100)
            result(it)
        }
    }

    private fun TestScope.want(vararg keys: String) {
        queue.want(keys.toList())
        runCurrent()
    }

    @Test
    fun `pages run one at a time in the order they are wanted`() = runTest {
        work()
        want("a", "b")
        started shouldBe listOf("a")
        queue.results.value shouldBe emptyMap()
        advanceTimeBy(101)
        started shouldBe listOf("a", "b")
        queue.results.value shouldBe mapOf("a" to page)
        advanceTimeBy(100)
        queue.results.value shouldBe mapOf("a" to page, "b" to page)
    }

    @Test
    fun `a page that becomes visible goes before the ones that wait`() = runTest {
        work()
        want("a", "b")
        want("c", "d")
        advanceTimeBy(1_000)
        // The running one is finished and kept
        started shouldBe listOf("a", "c", "d")
        queue.results.value.keys shouldBe setOf("a", "c", "d")
    }

    @Test
    fun `a page with a result does not run again, also without panels`() = runTest {
        work()
        want("a")
        advanceTimeBy(1_000)
        want()
        want("a")
        advanceTimeBy(1_000)
        started shouldBe listOf("a")
    }

    @Test
    fun `a failed page counts as done and gets another chance when it is wanted again`() = runTest {
        work { if (it == "a") throw IllegalStateException() else page }
        want("a", "b")
        advanceTimeBy(1_000)
        started shouldBe listOf("a", "b")
        queue.results.value shouldBe mapOf("a" to null, "b" to page)
        want("b")
        queue.results.value shouldBe mapOf("b" to page)
        want("a")
        advanceTimeBy(1_000)
        started shouldBe listOf("a", "b", "a")
    }

    @Test
    fun `an error of the native library is a failed page too`() = runTest {
        work { throw UnsatisfiedLinkError() }
        want("a")
        advanceTimeBy(1_000)
        queue.results.value shouldBe mapOf("a" to null)
    }

    @Test
    fun `the oldest results make room, but never a wanted one`() = runTest {
        work()
        listOf("a", "b", "c", "d").forEach {
            want("a", it)
            advanceTimeBy(1_000)
        }
        queue.results.value.keys shouldBe setOf("a", "c", "d")
        want("1", "2", "3", "4", "5")
        advanceTimeBy(1_000)
        queue.results.value.keys shouldBe setOf("1", "2", "3", "4", "5")
        started.distinct().size shouldBe started.size
    }

    @Test
    fun `results stay when the work stops and starts again`() = runTest {
        val job = work()
        want("a", "b")
        advanceTimeBy(150)
        job.cancel()
        advanceTimeBy(1_000)
        queue.results.value.keys shouldBe setOf("a")
        work()
        advanceTimeBy(1_000)
        started shouldBe listOf("a", "b", "b")
        queue.results.value.keys shouldBe setOf("a", "b")
    }

    @Test
    fun `stopping is no failed page`() = runTest {
        val running = CompletableDeferred<Unit>()
        val job = backgroundScope.launch {
            shouldThrow<CancellationException> {
                queue.work {
                    running.complete(Unit)
                    awaitCancellation()
                }
            }
            coroutineContext.job.isCancelled shouldBe true
        }
        want("a")
        running.await()
        job.cancel()
        runCurrent()
        queue.results.value shouldBe emptyMap()
    }
}
