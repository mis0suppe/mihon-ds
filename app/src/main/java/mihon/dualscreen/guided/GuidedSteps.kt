package mihon.dualscreen.guided

/** What a step to the next or the previous panel does. */
internal sealed interface GuidedStep {
    data class Focus(val panel: Int) : GuidedStep

    /** The panels are still searched for. If they do not come soon, the page turns. */
    data object Wait : GuidedStep

    data object Turn : GuidedStep
}

/**
 * Where guided reading is on the visible page.
 *
 * @param backwards Whether the reader came back from the page after it, so it starts at its last panel.
 * @param count The number of panels, or null while it is not known. A page without any is read like a normal page.
 * @param panel The panel in focus, in reading order from 0. Null as long as there is none.
 * @param isSearching Whether the panels are searched for. That takes until the page itself has arrived.
 */
internal data class GuidedSteps(
    val backwards: Boolean,
    val count: Int? = null,
    val panel: Int? = null,
    val isSearching: Boolean = false,
) {
    /** The page has arrived, maybe once more after it failed. */
    fun searching(): GuidedSteps = if (panel != null) this else GuidedSteps(backwards, isSearching = true)

    /** @param count Null when the search failed. */
    fun found(count: Int?): GuidedSteps {
        val known = count ?: 0
        if (known == this.count) return this
        val start = if (backwards) known - 1 else 0
        return GuidedSteps(backwards, known, start.takeIf { known > 0 })
    }

    fun focus(panel: Int): GuidedSteps = if (panel in 0..<(count ?: 0)) copy(panel = panel) else this

    fun step(forward: Boolean): GuidedStep {
        if (isSearching && forward != backwards) return GuidedStep.Wait
        val next = panel?.plus(if (forward) 1 else -1)
        return if (next != null && next in 0..<(count ?: 0)) GuidedStep.Focus(next) else GuidedStep.Turn
    }
}
