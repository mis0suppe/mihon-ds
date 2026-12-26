package mihon.dualscreen.companion

import eu.kanade.tachiyomi.source.model.Filter
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class FilterPartsTest {

    private class Choice(name: String, vararg values: String) : Filter.Select<String>(name, arrayOf(*values))
    private class Order(name: String, vararg values: String) : Filter.Sort(name, arrayOf(*values))
    private class Field(name: String) : Filter.Text(name)
    private class Check(name: String, state: Boolean = false) : Filter.CheckBox(name, state)
    private class Tri(name: String, state: Int = STATE_IGNORE) : Filter.TriState(name, state)
    private class Group(name: String, vararg filters: Any) : Filter.Group<Any>(name, filters.toList())

    private fun parts(vararg filters: Filter<*>) = FilterParts.of(filters.toList())

    @Test
    fun `every form of a filter has its part`() {
        val order = Order("Sort", "Name", "Date")
        val status = Choice("Status", "All", "Ongoing")
        val author = Field("Author")
        val color = Check("In color")
        parts(Filter.Header("Note"), order, status, author, Filter.Separator(), color) shouldBe listOf(
            FilterPart.Note("Note"),
            FilterPart.Choices(listOf(order, status)),
            FilterPart.Field(author),
            FilterPart.Line,
            FilterPart.Chips(listOf(color)),
        )
        parts() shouldBe emptyList()
    }

    @Test
    fun `choices stand in pairs, one without values is left out`() {
        val (a, b, c) = listOf("A", "B", "C").map { Choice(it, "1") }
        parts(a, Choice("Empty"), b, c) shouldBe
            listOf(FilterPart.Choices(listOf(a, b)), FilterPart.Choices(listOf(c)))
    }

    @Test
    fun `a group can hold anything, an empty one is left out`() {
        val drama = Tri("Drama")
        val mode = Choice("Mode", "And", "Or")
        val inner = Check("Inner")
        parts(Group("Genre", drama, "not a filter", mode, Group("More", inner)), Group("Nothing")) shouldBe listOf(
            FilterPart.Heading("Genre"),
            FilterPart.Chips(listOf(drama)),
            FilterPart.Choices(listOf(mode)),
            FilterPart.Heading("More"),
            FilterPart.Chips(listOf(inner)),
        )
    }

    @Test
    fun `what follows a group does not look like a part of it`() {
        val drama = Tri("Drama")
        val color = Check("In color")
        parts(Group("Genre", drama), color) shouldBe listOf(
            FilterPart.Heading("Genre"),
            FilterPart.Chips(listOf(drama)),
            FilterPart.Line,
            FilterPart.Chips(listOf(color)),
        )
    }

    @Test
    fun `lines only stand between parts`() {
        val author = Field("Author")
        val color = Check("In color")
        parts(Filter.Separator(), author, Filter.Separator(), Filter.Separator(), color, Filter.Separator()) shouldBe
            listOf(FilterPart.Field(author), FilterPart.Line, FilterPart.Chips(listOf(color)))
    }

    @Test
    fun `a long row of chips folds, but keeps what is chosen`() {
        val few = List(16) { Tri("Genre $it") }
        FilterParts.folded(few) shouldBe few
        val many = List(40) { Tri("Genre $it", if (it == 30) Filter.TriState.STATE_EXCLUDE else 0) }
        FilterParts.folded(many) shouldBe many.take(10) + many[30]
    }

    @Test
    fun `only what differs from the start counts as chosen`() {
        fun filters() = listOf(
            Check("Safe", state = true),
            Group("Genre", Tri("Drama"), Tri("Horror")),
            Field("Author"),
        )
        val start = FilterParts.states(filters())
        val now = filters()
        FilterParts.chosen(now, start).size shouldBe 0
        (now[0] as Check).state = false
        ((now[1] as Group).state[1] as Tri).state = Filter.TriState.STATE_EXCLUDE
        FilterParts.chosen(now, start).size shouldBe 2
    }

    @Test
    fun `a source can add filters later`() {
        val start = FilterParts.states(listOf(Tri("Drama")))
        val order = Order("Sort", "Name")
        val later = listOf(order, Tri("Comedy"), Tri("Drama", Filter.TriState.STATE_INCLUDE))
        FilterParts.chosen(later, start).size shouldBe 1
        order.state = Filter.Sort.Selection(0, ascending = true)
        FilterParts.chosen(listOf(order, Tri("Drama")), start).size shouldBe 1
    }

    @Test
    fun `a copy keeps its choices when the original changes`() {
        fun filters() = listOf(
            Choice("Status", "All", "Ongoing"),
            Group("Genre", Tri("Drama"), Check("Color")),
            Order("Sort", "Name", "Date"),
            Field("Author"),
        )
        val shown = filters()
        (shown[0] as Choice).state = 1
        ((shown[1] as Group).state[0] as Tri).state = Filter.TriState.STATE_EXCLUDE
        (shown[2] as Order).state = Filter.Sort.Selection(1, ascending = false)
        (shown[3] as Field).state = "Ada"
        val applied = filters()
        FilterParts.copyStates(from = shown, to = applied) shouldBe true
        val chosen = FilterParts.states(shown)
        FilterParts.states(applied) shouldBe chosen

        (shown[0] as Choice).state = 0
        ((shown[1] as Group).state[1] as Check).state = true
        FilterParts.states(applied) shouldBe chosen
    }

    @Test
    fun `nothing is copied to other filters`() {
        val other = listOf(Tri("Comedy"), Tri("Drama"))
        FilterParts.copyStates(listOf(Tri("Drama", Filter.TriState.STATE_INCLUDE)), other) shouldBe false
        FilterParts.states(other).map { it.second } shouldBe listOf(0, 0)
        val fewer = Choice("Genre", "All")
        val more = Choice("Genre", "All", "Drama").apply { state = 1 }
        FilterParts.copyStates(listOf(more), listOf(fewer)) shouldBe false
        fewer.state shouldBe 0
    }

    @Test
    fun `a choice can be taken back on its own`() {
        val on = Check("On from the start", true)
        val drama = Tri("Drama")
        val filters = listOf(on, drama, Check("Finished"))
        val start = FilterParts.states(filters)
        on.state = false
        drama.state = Filter.TriState.STATE_EXCLUDE

        val chosen = FilterParts.chosen(filters, start)
        chosen.map { it.filter.name } shouldBe listOf("On from the start", "Drama")

        FilterParts.undo(chosen.first())
        FilterParts.chosen(filters, start).map { it.filter.name } shouldBe listOf("Drama")
        on.state shouldBe true
    }

    @Test
    fun `a choice among filters that came later goes back to neutral`() {
        val filters = listOf(Tri("Drama"), Tri("Horror"))
        filters[1].state = Filter.TriState.STATE_INCLUDE

        FilterParts.undo(FilterParts.chosen(filters, start = emptyList()).single())
        filters[1].state shouldBe Filter.TriState.STATE_IGNORE
    }

    @Test
    fun `only chips look for something or keep it out`() {
        FilterParts.includes(Check("In color", true)) shouldBe true
        FilterParts.includes(Tri("Drama", Filter.TriState.STATE_INCLUDE)) shouldBe true
        FilterParts.includes(Tri("Horror", Filter.TriState.STATE_EXCLUDE)) shouldBe false
        FilterParts.includes(Check("Finished")) shouldBe null
        FilterParts.includes(Tri("Mystery")) shouldBe null

        // The place in the list is no choice for or against
        val status = Choice("Status", "All", "Ongoing", "Completed", "On hiatus")
        for (place in 0..3) {
            status.state = place
            FilterParts.includes(status) shouldBe null
        }
    }
}
