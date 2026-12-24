package mihon.dualscreen.input

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ReaderViewerActionRoutingTest {

    @Test
    fun `pager next and previous actions stay on physical routing`() {
        pagerReaderActionRoute(ReaderAction.NEXT) shouldBe PagerReaderActionRoute.MOVE_RIGHT
        pagerReaderActionRoute(ReaderAction.PREVIOUS) shouldBe PagerReaderActionRoute.MOVE_LEFT
    }

    @Test
    fun `pager panel actions use semantic next and previous routing`() {
        pagerReaderActionRoute(ReaderAction.NEXT_PANEL) shouldBe PagerReaderActionRoute.MOVE_TO_NEXT
        pagerReaderActionRoute(ReaderAction.PREVIOUS_PANEL) shouldBe PagerReaderActionRoute.MOVE_TO_PREVIOUS
    }

    @Test
    fun `pager page actions use semantic next and previous routing`() {
        pagerReaderActionRoute(ReaderAction.NEXT_PAGE) shouldBe PagerReaderActionRoute.MOVE_TO_NEXT
        pagerReaderActionRoute(ReaderAction.PREVIOUS_PAGE) shouldBe PagerReaderActionRoute.MOVE_TO_PREVIOUS
    }

    @Test
    fun `left and right stay physical in guided reading`() {
        fun isForward(
            action: ReaderAction,
            rightIsNext: Boolean,
        ) = pagerReaderActionRoute(action)?.isForward(rightIsNext)

        isForward(ReaderAction.NEXT, rightIsNext = true) shouldBe true
        isForward(ReaderAction.NEXT, rightIsNext = false) shouldBe false
        isForward(ReaderAction.PREVIOUS, rightIsNext = false) shouldBe true
        for (rightIsNext in listOf(true, false)) {
            isForward(ReaderAction.NEXT_PANEL, rightIsNext) shouldBe true
            isForward(ReaderAction.PREVIOUS_PANEL, rightIsNext) shouldBe false
            isForward(ReaderAction.NEXT_PAGE, rightIsNext) shouldBe true
        }
        ReaderAction.entries.filter { it.isWholePage } shouldBe
            listOf(ReaderAction.NEXT_PAGE, ReaderAction.PREVIOUS_PAGE)
    }

    @Test
    fun `webtoon maps paging actions to scroll actions and ignores panel actions`() {
        webtoonReaderActionRoute(ReaderAction.NEXT) shouldBe WebtoonReaderActionRoute.SCROLL_DOWN
        webtoonReaderActionRoute(ReaderAction.PREVIOUS) shouldBe WebtoonReaderActionRoute.SCROLL_UP
        webtoonReaderActionRoute(ReaderAction.HOLD_SCROLL_DOWN) shouldBe WebtoonReaderActionRoute.HOLD_SCROLL_DOWN
        webtoonReaderActionRoute(ReaderAction.HOLD_SCROLL_UP) shouldBe WebtoonReaderActionRoute.HOLD_SCROLL_UP
        webtoonReaderActionRoute(ReaderAction.NEXT_PANEL) shouldBe null
        pagerReaderActionRoute(ReaderAction.HOLD_SCROLL_DOWN) shouldBe null
    }
}
