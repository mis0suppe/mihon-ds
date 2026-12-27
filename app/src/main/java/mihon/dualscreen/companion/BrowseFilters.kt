package mihon.dualscreen.companion

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.source.model.Filter
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.ArrowDownward
import mihon.icons.materialsymbols.rounded.ArrowUpward
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * All filters of a source. They are changed in place, so their states are handed on as values: the filters themselves
 * stay the same objects, and Compose would not draw them again.
 *
 * @param onUpdate After every change.
 * @param onDone From the keyboard.
 */
@Composable
internal fun FilterList(
    filters: List<Filter<*>>,
    onUpdate: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterParts.of(filters).forEachIndexed { index, part ->
            when (part) {
                is FilterPart.Note -> Text(
                    text = part.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                is FilterPart.Heading -> Text(
                    text = part.text,
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
                FilterPart.Line -> HorizontalDivider()
                is FilterPart.Choices -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    part.filters.forEach { filter ->
                        when (filter) {
                            is Filter.Select<*> -> SelectField(filter, filter.state, onUpdate, Modifier.weight(1f))
                            is Filter.Sort -> SortField(filter, filter.state, onUpdate, Modifier.weight(1f))
                            else -> Unit
                        }
                    }
                }
                is FilterPart.Field -> TextFilter(part.filter, part.filter.state, onUpdate, onDone)
                is FilterPart.Chips -> Chips(index, part.filters, part.filters.map { it.state }, onUpdate)
            }
        }
    }
}

@Composable
private fun TextFilter(filter: Filter.Text, value: String, onUpdate: () -> Unit, onDone: () -> Unit) {
    val focus = LocalFocusManager.current
    val position = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, keyboard) {
        if (!focused) return@LaunchedEffect
        // Once the room that the keyboard leaves is known
        withFrameNanos {}
        position.bringIntoView()
    }
    WithoutFullscreenKeyboard {
        OutlinedTextField(
            value = value,
            onValueChange = {
                filter.state = it
                onUpdate()
            },
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(position)
                .onFocusChanged { focused = it.isFocused },
            label = { Text(filter.name) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focus.clearFocus()
                    onDone()
                },
            ),
        )
    }
}

@Composable
private fun Chips(index: Int, filters: List<Filter<*>>, states: List<Any?>, onUpdate: () -> Unit) {
    var unfolded by rememberSaveable(index) { mutableStateOf(false) }
    val shown = if (unfolded) filters else FilterParts.folded(filters)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach { filter ->
            val state = states[filters.indexOfFirst { it === filter }]
            FilterChip(
                selected = state == true || (state is Int && state != Filter.TriState.STATE_IGNORE),
                onClick = {
                    when (filter) {
                        is Filter.CheckBox -> filter.state = !filter.state
                        // Include, exclude, neither: as in Mihon
                        is Filter.TriState -> filter.state = (filter.state + 1) % 3
                        else -> Unit
                    }
                    onUpdate()
                },
                label = { Text(filter.name) },
                leadingIcon = choiceIcon(FilterParts.includes(filter, state)),
            )
        }
        if (shown.size < filters.size) {
            TextButton(onClick = { unfolded = true }) {
                Text(stringResource(MR.strings.browse_panel_all, filters.size))
            }
        }
    }
}

private fun choiceIcon(includes: Boolean?): @Composable (() -> Unit)? = when (includes) {
    true -> MaterialSymbols.Rounded.Check
    false -> MaterialSymbols.Rounded.Close
    null -> null
}?.let { icon -> { Icon(icon, contentDescription = null, Modifier.size(18.dp)) } }

@Composable
private fun SelectField(filter: Filter.Select<*>, state: Int, onUpdate: () -> Unit, modifier: Modifier = Modifier) {
    ChoiceField(filter.name, filter.values.getOrNull(state)?.toString().orEmpty(), modifier) { close ->
        filter.values.forEachIndexed { index, value ->
            DropdownMenuItem(
                text = { Text(value.toString()) },
                trailingIcon = { if (index == state) Icon(MaterialSymbols.Rounded.Check, contentDescription = null) },
                onClick = {
                    filter.state = index
                    onUpdate()
                    close()
                },
            )
        }
    }
}

@Composable
private fun SortField(
    filter: Filter.Sort,
    state: Filter.Sort.Selection?,
    onUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ChoiceField(filter.name, sortText(filter, state), modifier) { close ->
        filter.values.forEachIndexed { index, value ->
            val selected = state?.index == index
            DropdownMenuItem(
                text = { Text(value) },
                trailingIcon = {
                    if (selected) {
                        val icon = MaterialSymbols.Rounded.run { if (state.ascending) ArrowUpward else ArrowDownward }
                        val label = if (state.ascending) MR.strings.action_asc else MR.strings.action_desc
                        Icon(icon, stringResource(label))
                    }
                },
                onClick = {
                    // The same value again turns the order around, as in Mihon
                    filter.state = Filter.Sort.Selection(index, if (selected) !state.ascending else false)
                    onUpdate()
                    if (!selected) close()
                },
            )
        }
    }
}

private fun sortText(filter: Filter.Sort, state: Filter.Sort.Selection?): String {
    val value = state?.let { filter.values.getOrNull(it.index) } ?: return ""
    return "$value ${if (state.ascending) "↑" else "↓"}"
}

@Composable
private fun ChoiceField(
    name: String,
    value: String,
    modifier: Modifier = Modifier,
    menu: @Composable (close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .panelCard(RoundedCornerShape(16.dp))
                .clickable { open = true }
                .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(value, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(MaterialSymbols.Rounded.KeyboardArrowDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { menu { open = false } }
    }
}

/** The chosen filters, each removed with a tap, and the buttons to apply or reset all of them. Always visible. */
@Composable
internal fun FilterBar(
    chosen: List<ChosenFilter>,
    canApply: Boolean,
    isLow: Boolean,
    onUndo: (ChosenFilter) -> Unit,
    onReset: () -> Unit,
    onApply: () -> Unit,
) {
    val chips = @Composable { modifier: Modifier ->
        LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(chosen) { choice ->
                InputChip(
                    selected = true,
                    onClick = { onUndo(choice) },
                    label = { Text(choice.text(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = choiceIcon(FilterParts.includes(choice.filter)),
                    trailingIcon = {
                        Icon(
                            MaterialSymbols.Rounded.Close,
                            stringResource(MR.strings.action_remove),
                            Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
    }
    val buttons = @Composable { modifier: Modifier ->
        FilledTonalButton(onReset, modifier.height(48.dp)) {
            Text(stringResource(MR.strings.action_reset), maxLines = 1)
        }
        PrimaryButton(
            icon = MaterialSymbols.Rounded.FilterList,
            label = if (chosen.isEmpty()) {
                stringResource(MR.strings.action_filter)
            } else {
                stringResource(MR.strings.browse_panel_filter, chosen.size)
            },
            onClick = onApply,
            modifier = modifier,
            enabled = canApply,
        )
    }
    if (isLow) {
        Row(
            modifier = Modifier.padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            chips(Modifier.weight(1f))
            buttons(Modifier)
        }
    } else {
        Column(Modifier.padding(bottom = 10.dp)) {
            if (chosen.isNotEmpty()) chips(Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { buttons(Modifier.weight(1f)) }
        }
    }
}

/** The name alone says enough for a chip, the other filters also have a value. */
private fun ChosenFilter.text(): String = when (filter) {
    is Filter.Select<*> -> "${filter.name}: ${filter.values.getOrNull(filter.state)}"
    is Filter.Sort -> "${filter.name}: ${sortText(filter, filter.state)}"
    is Filter.Text -> "${filter.name}: ${filter.state}"
    else -> filter.name
}
