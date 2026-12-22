package mihon.dualscreen.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.library.DisplayPage
import eu.kanade.presentation.library.FilterPage
import eu.kanade.presentation.library.SortPage
import eu.kanade.tachiyomi.ui.library.LibrarySettingsViewModel
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.TabText
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/** From this width on, a panel puts its two halves side by side. */
private val TWO_COLUMNS_FROM = 500.dp

/** Continue reading, the categories of the library on the main display and its filter, sort and display settings. */
@Composable
internal fun LibraryPanel() {
    val continueReading by metroViewModel<ContinueReadingViewModel>().state.collectAsStateWithLifecycle()
    val library = CompanionBridge.library

    BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
        // An empty library has nothing for the first half
        if (maxWidth >= TWO_COLUMNS_FROM && (continueReading != null || library != null)) {
            Row {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    ContinueReadingSection(continueReading)
                    Categories(library)
                }
                Column(Modifier.weight(1f)) {
                    LibrarySettings(library?.active, Modifier.verticalScroll(rememberScrollState()))
                }
            }
        } else {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ContinueReadingSection(continueReading)
                Categories(library)
                LibrarySettings(library?.active)
            }
        }
    }
}

@Composable
internal fun ContinueReadingSection(continueReading: ContinueReading?) {
    val (history, chapter) = continueReading ?: return
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current

    Header(stringResource(MR.strings.action_resume))
    ResumeItem(
        history = history,
        chapterNumber = chapter.chapterNumber,
        lastPageRead = chapter.lastPageRead,
        onClickCover = { navigator.push(MangaScreen(history.mangaId)) },
        onClick = { context.startActivity(ReaderActivity.newIntent(context, history.mangaId, chapter.id)) },
    )
}

@Composable
private fun Categories(library: LibraryOnMain?) {
    if (library == null) return

    Header(stringResource(MR.strings.categories))
    library.counts.forEach { (category, count) ->
        val selected = category.id == library.active?.id
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                .selectable(
                    selected = selected,
                    role = Role.Tab,
                    onClick = { CompanionBridge.showCategory(category) },
                )
                .heightIn(min = 48.dp)
                .padding(horizontal = MaterialTheme.padding.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = category.visualName,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ColumnScope.LibrarySettings(category: Category?, modifier: Modifier = Modifier) {
    val viewModel = metroViewModel<LibrarySettingsViewModel>()
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val titles = listOf(MR.strings.action_filter, MR.strings.action_sort, MR.strings.action_display)

    PrimaryTabRow(selectedTabIndex = selected) {
        titles.forEachIndexed { index, title ->
            Tab(
                selected = selected == index,
                onClick = { selected = index },
                text = { TabText(text = stringResource(title)) },
                unselectedContentColor = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    Column(modifier.padding(vertical = MaterialTheme.padding.small)) {
        when (selected) {
            0 -> FilterPage(viewModel)
            1 -> SortPage(category, viewModel)
            else -> {
                // The number of columns is stored per orientation, and it is the main display that shows them
                val configuration = CompanionBridge.mainConfiguration ?: LocalConfiguration.current
                key(configuration.orientation) {
                    CompositionLocalProvider(LocalConfiguration provides configuration) {
                        DisplayPage(viewModel)
                    }
                }
            }
        }
    }
}
