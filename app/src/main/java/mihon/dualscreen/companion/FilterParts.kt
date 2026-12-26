package mihon.dualscreen.companion

import eu.kanade.tachiyomi.source.model.Filter

/** A row or a block of the filter panel. The filters in it are those of the source and keep their state. */
internal sealed interface FilterPart {

    /** Something the source says about its filters. */
    data class Note(val text: String) : FilterPart

    /** The name of a group. */
    data class Heading(val text: String) : FilterPart

    data object Line : FilterPart

    /** One or two of [Filter.Select] and [Filter.Sort], side by side. */
    data class Choices(val filters: List<Filter<*>>) : FilterPart

    data class Field(val filter: Filter.Text) : FilterPart

    /** Any number of [Filter.CheckBox] and [Filter.TriState]. */
    data class Chips(val filters: List<Filter<*>>) : FilterPart
}

/** A filter that is not as it was at the start, and the state that takes the choice back. */
internal data class ChosenFilter(val filter: Filter<*>, val before: Any?)

/** Turns the filters of a source, which can be anything, into the parts of a panel. */
internal object FilterParts {

    private const val MOST_CHIPS = 16
    private const val FOLDED_CHIPS = 10

    fun of(filters: List<Filter<*>>): List<FilterPart> {
        val parts = mutableListOf<FilterPart>()
        var afterGroup = false
        for (filter in filters) {
            val last = parts.lastOrNull()
            if (filter is Filter.Group<*>) {
                val inner = of(filter.inner())
                if (inner.isEmpty()) continue
                if (filter.name.isNotBlank()) parts += FilterPart.Heading(filter.name)
                parts += inner
                afterGroup = true
                continue
            }
            when (filter) {
                is Filter.Header -> if (filter.name.isNotBlank()) parts += FilterPart.Note(filter.name)
                is Filter.Separator -> if (last != null && last != FilterPart.Line) parts += FilterPart.Line
                is Filter.Text -> parts += FilterPart.Field(filter)
                is Filter.Select<*>, is Filter.Sort -> when {
                    filter.hasNoValues() -> continue
                    last is FilterPart.Choices && last.filters.size == 1 && !afterGroup ->
                        parts[parts.lastIndex] = FilterPart.Choices(last.filters + filter)
                    else -> parts += FilterPart.Choices(listOf(filter))
                }
                is Filter.CheckBox, is Filter.TriState -> when {
                    last is FilterPart.Chips && !afterGroup ->
                        parts[parts.lastIndex] = FilterPart.Chips(last.filters + filter)
                    else -> {
                        // Right below a group they would look like a part of it
                        if (afterGroup && last != FilterPart.Line) parts += FilterPart.Line
                        parts += FilterPart.Chips(listOf(filter))
                    }
                }
                is Filter.Group<*> -> Unit
            }
            afterGroup = false
        }
        return if (parts.lastOrNull() == FilterPart.Line) parts.dropLast(1) else parts
    }

    /** What a long row of chips shows before it is unfolded: the first ones, and all that are chosen. */
    fun folded(chips: List<Filter<*>>): List<Filter<*>> {
        if (chips.size <= MOST_CHIPS) return chips
        return chips.filterIndexed { index, chip -> index < FOLDED_CHIPS || chip.state != chip.neutral() }
    }

    /** The names and states of all single filters, to be compared later. The filters themselves change. */
    fun states(filters: List<Filter<*>>): List<Pair<String, Any?>> = filters.flatMap {
        when (it) {
            is Filter.Header, is Filter.Separator -> emptyList()
            is Filter.Group<*> -> states(it.inner())
            else -> listOf(it.name to it.state)
        }
    }

    /**
     * The filters that are not as they were at the [start]. A source can load more of them later, then the ones that
     * choose something count.
     */
    fun chosen(filters: List<Filter<*>>, start: List<Pair<String, Any?>>): List<ChosenFilter> {
        val now = singles(filters)
        val same = now.map { it.name } == start.map { it.first }
        return now
            .mapIndexed { index, filter -> ChosenFilter(filter, if (same) start[index].second else filter.neutral()) }
            .filter { it.filter.state != it.before }
    }

    /** Whether a chip looks for something or keeps it out. Null for a filter that knows neither, or does nothing. */
    fun includes(filter: Filter<*>, state: Any? = filter.state): Boolean? = when {
        filter is Filter.CheckBox && state == true -> true
        filter is Filter.TriState && state == Filter.TriState.STATE_INCLUDE -> true
        filter is Filter.TriState && state == Filter.TriState.STATE_EXCLUDE -> false
        else -> null
    }

    /** Takes one choice back. */
    fun undo(chosen: ChosenFilter) = chosen.filter.take(chosen.before)

    /**
     * For a list on the main display, which loads more titles with its filters while the panel already changes them.
     *
     * @return False if the filters are not the same ones, then nothing is copied.
     */
    fun copyStates(from: List<Filter<*>>, to: List<Filter<*>>): Boolean {
        val pairs = singles(from).zip(singles(to))
        val same = pairs.size == singles(from).size && pairs.size == singles(to).size &&
            pairs.all { (source, target) -> source.name == target.name && target.accepts(source.state) }
        if (same) pairs.forEach { (source, target) -> target.take(source.state) }
        return same
    }

    private fun Filter<*>.accepts(state: Any?): Boolean = when (this) {
        is Filter.CheckBox -> state is Boolean
        is Filter.TriState -> state is Int
        is Filter.Text -> state is String
        is Filter.Select<*> -> state is Int && (state == 0 || state in values.indices)
        is Filter.Sort -> state == null || (state is Filter.Sort.Selection && state.index in values.indices)
        else -> false
    }

    private fun Filter<*>.take(state: Any?) {
        when (this) {
            is Filter.CheckBox -> this.state = state as Boolean
            is Filter.TriState -> this.state = state as Int
            is Filter.Text -> this.state = state as String
            is Filter.Select<*> -> this.state = state as Int
            is Filter.Sort -> this.state = state as Filter.Sort.Selection?
            else -> Unit
        }
    }

    private fun singles(filters: List<Filter<*>>): List<Filter<*>> = filters.flatMap {
        when (it) {
            is Filter.Header, is Filter.Separator -> emptyList()
            is Filter.Group<*> -> singles(it.inner())
            else -> listOf(it)
        }
    }

    private fun Filter.Group<*>.inner(): List<Filter<*>> = state.filterIsInstance<Filter<*>>()

    private fun Filter<*>.hasNoValues(): Boolean = when (this) {
        is Filter.Select<*> -> values.isEmpty()
        is Filter.Sort -> values.isEmpty()
        else -> false
    }

    private fun Filter<*>.neutral(): Any? = when (this) {
        is Filter.CheckBox -> false
        is Filter.TriState -> Filter.TriState.STATE_IGNORE
        is Filter.Select<*> -> 0
        is Filter.Text -> ""
        else -> null
    }
}
