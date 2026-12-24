package mihon.dualscreen.guided

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class GuidedStepsTest {

    private val opened = GuidedSteps(backwards = false)
    private val cameBack = GuidedSteps(backwards = true)

    private fun GuidedSteps.after(vararg forward: Boolean) = forward.fold(this) { steps, it ->
        steps.focus((steps.step(it) as GuidedStep.Focus).panel)
    }

    @Test
    fun `a page starts at its first panel`() {
        opened.found(3).panel shouldBe 0
    }

    @Test
    fun `coming back starts at the last panel`() {
        cameBack.found(3).panel shouldBe 2
    }

    @Test
    fun `next goes through the panels and then turns the page`() {
        val page = opened.found(3)
        page.step(forward = true) shouldBe GuidedStep.Focus(1)
        page.after(true).step(forward = true) shouldBe GuidedStep.Focus(2)
        page.after(true, true).step(forward = true) shouldBe GuidedStep.Turn
    }

    @Test
    fun `previous goes back through the panels and then turns the page`() {
        val page = cameBack.found(3)
        page.step(forward = false) shouldBe GuidedStep.Focus(1)
        page.after(false).step(forward = false) shouldBe GuidedStep.Focus(0)
        page.after(false, false).step(forward = false) shouldBe GuidedStep.Turn
    }

    @Test
    fun `turning around on a page follows the panels`() {
        opened.found(3).after(true, true, false).panel shouldBe 1
        cameBack.found(3).step(forward = true) shouldBe GuidedStep.Turn
        opened.found(3).step(forward = false) shouldBe GuidedStep.Turn
    }

    @Test
    fun `a page with one panel turns in both directions`() {
        opened.found(1).step(forward = true) shouldBe GuidedStep.Turn
        opened.found(1).step(forward = false) shouldBe GuidedStep.Turn
    }

    @Test
    fun `a page that has not arrived turns at once`() {
        opened.step(forward = true) shouldBe GuidedStep.Turn
        cameBack.step(forward = false) shouldBe GuidedStep.Turn
    }

    @Test
    fun `a step into the page waits for its panels`() {
        opened.searching().step(forward = true) shouldBe GuidedStep.Wait
        cameBack.searching().step(forward = false) shouldBe GuidedStep.Wait
    }

    @Test
    fun `a step out of the page does not wait for its panels`() {
        opened.searching().step(forward = false) shouldBe GuidedStep.Turn
        cameBack.searching().step(forward = true) shouldBe GuidedStep.Turn
    }

    @Test
    fun `the panels that a step waited for are focused like on any page`() {
        opened.searching().found(3).panel shouldBe 0
        cameBack.searching().found(3).panel shouldBe 2
    }

    @Test
    fun `a page without panels is a normal page`() {
        for (page in listOf(opened.searching().found(0), cameBack.searching().found(0))) {
            page.panel shouldBe null
            page.step(forward = true) shouldBe GuidedStep.Turn
            page.step(forward = false) shouldBe GuidedStep.Turn
        }
    }

    @Test
    fun `a page whose panels could not be found is a normal page`() {
        val page = opened.searching().found(null)
        page.panel shouldBe null
        page.count shouldBe 0
        page.step(forward = true) shouldBe GuidedStep.Turn
        page.step(forward = false) shouldBe GuidedStep.Turn
    }

    @Test
    fun `finding the same panels again keeps the place`() {
        val page = opened.found(3).after(true)
        page.found(3) shouldBe page
        page.searching() shouldBe page
    }

    @Test
    fun `a failed page is searched again`() {
        opened.found(null).searching().found(2).panel shouldBe 0
    }

    @Test
    fun `a tap on the map focuses the panel and steps go on from there`() {
        val page = opened.found(5).focus(3)
        page.panel shouldBe 3
        page.step(forward = true) shouldBe GuidedStep.Focus(4)
        page.step(forward = false) shouldBe GuidedStep.Focus(2)
    }

    @Test
    fun `a tap on something that is no panel of the page changes nothing`() {
        val page = opened.found(2)
        page.focus(2) shouldBe page
        page.focus(-1) shouldBe page
        opened.searching().focus(0) shouldBe opened.searching()
    }
}
