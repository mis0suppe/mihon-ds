package mihon.dualscreen.companion

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.components.material.TabText

/** From this width on, a panel puts its two halves side by side. */
internal val TWO_COLUMNS_FROM = 500.dp

/** Two halves that scroll on their own side by side, or together on a narrow display. */
@Composable
internal fun PanelHalves(
    first: @Composable ColumnScope.() -> Unit,
    second: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
        if (maxWidth >= TWO_COLUMNS_FROM) {
            Row {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), content = first)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), content = second)
            }
        } else {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                first()
                second()
            }
        }
    }
}

@Composable
internal fun PanelTabs(titles: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    PrimaryTabRow(selectedTabIndex = selected) {
        titles.forEachIndexed { index, title ->
            Tab(
                selected = selected == index,
                onClick = { onSelect(index) },
                text = { TabText(text = title) },
                unselectedContentColor = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
