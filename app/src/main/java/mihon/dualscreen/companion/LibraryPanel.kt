package mihon.dualscreen.companion

import android.view.inputmethod.EditorInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.library.DisplayPage
import eu.kanade.presentation.library.FilterPage
import eu.kanade.presentation.library.SortPage
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.ui.library.LibrarySettingsViewModel
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.Info
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.rounded.Shuffle
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Badge
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.random.Random

/** What the library panel shows. Side by side only [TITLES], there the rest is on the main display or always open. */
internal enum class LibraryView { TITLES, SEARCH, SETTINGS }

/** The title to go on with, others to choose from, and the way to search and filter the library on the main display. */
@Composable
internal fun LibraryPanel(view: LibraryView, onView: (LibraryView) -> Unit) {
    val viewModel = metroViewModel<LibraryPanelViewModel>()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val chosen by viewModel.chosenTitle.collectAsStateWithLifecycle()
    val library = CompanionBridge.library
    val inPane = LocalWindowHalf.current != null

    var prefersRecent by rememberSaveable { mutableStateOf(true) }
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }

    val showsRecent = recent?.isEmpty() != true && (prefersRecent || library == null)
    val titles = if (showsRecent) {
        recent.orEmpty().map { StripTitle(it.manga, unread = it.total - it.read) }
    } else {
        remember(library?.titles) {
            LibraryStage.readable(library?.titles.orEmpty()).map { StripTitle(it.manga, it.unreadCount.toInt()) }
        }
    }
    val shown = selected ?: titles.firstOrNull()?.manga?.id ?: recent?.firstOrNull()?.manga?.id
    LaunchedEffect(shown) { viewModel.choose(shown) }
    LaunchedEffect(library?.titles) { viewModel.refresh() }
    // The one before stays until the next is loaded
    val stage = recent?.find { it.manga.id == shown } ?: chosen

    BackHandler(enabled = view == LibraryView.SETTINGS) { onView(LibraryView.TITLES) }

    Box(Modifier.fillMaxSize()) {
        PanelBackdrop(stage?.manga)
        BoxWithConstraints(Modifier.systemBarsPadding()) {
            when (view) {
                LibraryView.SEARCH -> return@BoxWithConstraints LibrarySearch(onClose = { onView(LibraryView.TITLES) })
                LibraryView.SETTINGS -> return@BoxWithConstraints LibrarySettings(library?.active) {
                    onView(LibraryView.TITLES)
                }
                LibraryView.TITLES -> Unit
            }
            val layout = LibraryLayout.of(maxWidth.value.toInt(), maxHeight.value.toInt(), inPane)
            val edge = layout.edge.dp
            val stripHeight = layout.strip.dp
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Stage(
                    title = stage,
                    buttonsAt = layout.buttons,
                    modifier = Modifier
                        .padding(start = edge, top = layout.top.dp, end = edge)
                        .height(layout.stage.dp),
                ) {
                    if (!inPane) {
                        RoundToggleButton(
                            icon = MaterialSymbols.Rounded.Search,
                            label = stringResource(MR.strings.action_search),
                            checked = library?.query != null,
                            onCheckedChange = { onView(LibraryView.SEARCH) },
                        )
                    }
                    val random = remember(library?.titles, shown) {
                        LibraryStage.random(library?.titles.orEmpty(), shown, Random)
                    }
                    if (random != null) {
                        RoundButton(
                            icon = MaterialSymbols.Rounded.Shuffle,
                            label = stringResource(MR.strings.action_open_random_manga),
                            onClick = { selected = random },
                        )
                    }
                    if (!layout.showsSettings) {
                        RoundToggleButton(
                            icon = MaterialSymbols.Rounded.FilterList,
                            label = stringResource(MR.strings.action_filter),
                            checked = library?.isFiltered == true,
                            onCheckedChange = { onView(LibraryView.SETTINGS) },
                        )
                    }
                }
                Shelves(
                    library = library.takeUnless { inPane },
                    hasRecent = recent?.isEmpty() != true,
                    showsRecent = showsRecent,
                    onRecent = {
                        prefersRecent = true
                        selected = null
                    },
                    onCategory = {
                        prefersRecent = false
                        selected = null
                        CompanionBridge.showCategory(it)
                    },
                    modifier = Modifier.padding(horizontal = edge),
                )
                if (titles.isEmpty()) {
                    if (recent != null) NothingToRead(Modifier.height(stripHeight))
                } else {
                    // Every shelf starts at its first title
                    key(showsRecent, library?.active?.id.takeUnless { showsRecent }) {
                        CoverStrip(titles, shown, stripHeight, edge, onClick = { selected = it })
                    }
                }
                if (layout.showsSettings) {
                    Column(
                        Modifier
                            .padding(horizontal = edge, vertical = 14.dp)
                            .panelCard(RoundedCornerShape(20.dp)),
                    ) {
                        var tab by rememberSaveable { mutableIntStateOf(0) }
                        TextTabs(
                            titles = librarySettingsTabs(),
                            selected = tab,
                            onSelect = { tab = it },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        LibrarySettingsPage(tab, library?.active)
                    }
                }
            }
        }
    }
}

private val TABS_HEIGHT = LibraryLayout.TABS.dp

private class StripTitle(val manga: Manga, val unread: Int)

/** @param buttons The round ones. */
@Composable
private fun Stage(
    title: StageTitle?,
    buttonsAt: StageButtons,
    modifier: Modifier = Modifier,
    buttons: @Composable () -> Unit,
) {
    val navigator = LocalNavigator.currentOrThrow
    val column = @Composable { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { buttons() } }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (title == null) {
            Spacer(Modifier.weight(1f))
            column()
            return@Row
        }
        val onDetails = { navigator.push(MangaScreen(title.manga.id)) }
        MangaCover.Book(
            data = title.manga,
            modifier = Modifier.fillMaxHeight(),
            contentDescription = title.manga.title,
            shape = MaterialTheme.shapes.small,
            onClick = onDetails,
        )
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StageText(title, Modifier.weight(1f).fillMaxHeight())
                if (buttonsAt == StageButtons.CORNER) column()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                ResumeButton(title, Modifier.weight(1f, fill = false))
                if (buttonsAt == StageButtons.ROW) {
                    // The cover alone leads to the details
                    buttons()
                } else {
                    RoundButton(
                        icon = MaterialSymbols.Rounded.Info,
                        label = stringResource(MR.strings.library_panel_details),
                        onClick = onDetails,
                    )
                }
            }
        }
        if (buttonsAt == StageButtons.COLUMN) column()
    }
}

@Composable
private fun ResumeButton(title: StageTitle, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    PrimaryButton(
        icon = MaterialSymbols.RoundedFilled.PlayArrow,
        label = stringResource(MR.strings.action_resume),
        onClick = {
            title.chapter?.let { context.startActivity(ReaderActivity.newIntent(context, it.mangaId, it.id)) }
        },
        modifier = modifier,
        enabled = title.chapter != null,
    )
}

@Composable
private fun StageText(title: StageTitle, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier) {
        // As much as a font of any size leaves room for
        val room = maxHeight / LocalDensity.current.fontScale
        val roomy = room >= 142.dp
        val tight = room < 92.dp
        val typography = MaterialTheme.typography
        Column {
            Text(
                text = title.manga.title,
                maxLines = if (room >= 128.dp) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                style = when {
                    roomy -> typography.headlineSmall
                    tight -> typography.titleMedium
                    else -> typography.titleLarge
                },
            )
            title.manga.author?.takeIf { it.isNotBlank() && !tight }?.let {
                Text(
                    text = it,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            val chapter = title.chapter
            if (chapter != null) {
                val number = if (chapter.chapterNumber >= 0) {
                    stringResource(MR.strings.display_mode_chapter, formatChapterNumber(chapter.chapterNumber))
                } else {
                    chapter.name
                }
                val page = (chapter.lastPageRead + 1).toInt()
                Text(
                    text = if (page > 1) "$number • ${stringResource(MR.strings.chapter_progress, page)}" else number,
                    modifier = Modifier.padding(
                        top = when {
                            roomy -> 10.dp
                            tight -> 0.dp
                            else -> 4.dp
                        },
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = if (tight) typography.bodyMedium else typography.titleMedium,
                )
            }
            if (title.total > 0 && room >= 62.dp) {
                Row(
                    modifier = Modifier.padding(top = if (tight) 0.dp else 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LinearProgressIndicator(
                        progress = { title.read.toFloat() / title.total },
                        modifier = Modifier.weight(1f),
                        drawStopIndicator = {},
                    )
                    Text(
                        text = "${title.read} / ${title.total}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * The heading of the covers: what was read last, and the categories as in Mihon.
 *
 * @param library Null where the categories are not offered.
 */
@Composable
private fun Shelves(
    library: LibraryOnMain?,
    hasRecent: Boolean,
    showsRecent: Boolean,
    onRecent: () -> Unit,
    onCategory: (Category) -> Unit,
    modifier: Modifier = Modifier,
) {
    val recentTitle = stringResource(MR.strings.library_panel_recent)
    val categories = library?.categories.orEmpty()
    // Mihon has no tabs either while there is only the default category
    if (categories.size < 2 && categories.firstOrNull()?.isSystemCategory != false) {
        Box(modifier.height(TABS_HEIGHT), contentAlignment = Alignment.CenterStart) {
            Text(
                text = if (showsRecent) recentTitle else stringResource(MR.strings.label_library),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        return
    }
    val before = if (hasRecent) 1 else 0
    TextTabs(
        titles = listOf(recentTitle).take(before) + categories.map { it.visualName },
        selected = if (showsRecent) 0 else categories.indexOfFirst { it.id == library?.active?.id } + before,
        onSelect = { if (it < before) onRecent() else onCategory(categories[it - before]) },
        modifier = modifier,
    )
}

@Composable
private fun CoverStrip(titles: List<StripTitle>, shown: Long?, height: Dp, edge: Dp, onClick: (Long) -> Unit) {
    val state = rememberLazyListState()
    val index = titles.indexOfFirst { it.manga.id == shown }
    LaunchedEffect(index) {
        val visible = state.layoutInfo.visibleItemsInfo
        if (index >= 0 && visible.isNotEmpty() && visible.none { it.index == index }) state.animateScrollToItem(index)
    }
    LazyRow(
        modifier = Modifier.padding(vertical = 8.dp).height(height),
        state = state,
        contentPadding = PaddingValues(horizontal = edge),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(titles, key = { it.manga.id }) { title ->
            val selected = title.manga.id == shown
            val shape = MaterialTheme.shapes.extraSmall
            Box(Modifier.selectable(selected, role = Role.Tab) { onClick(title.manga.id) }) {
                MangaCover.Book(
                    data = title.manga,
                    modifier = Modifier
                        .fillMaxHeight()
                        .alpha(if (selected) 1f else 0.8f)
                        .then(
                            if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier,
                        ),
                    contentDescription = title.manga.title,
                    shape = shape,
                )
                if (title.unread > 0) {
                    Badge(title.unread.toString(), Modifier.padding(6.dp), shape = shape)
                }
            }
        }
    }
}

@Composable
private fun NothingToRead(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(MR.strings.library_panel_all_read),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Searches the library on the main display, which shows every hit. The covers lead to the details at once. */
@Composable
private fun LibrarySearch(onClose: () -> Unit) {
    val library = CompanionBridge.library
    val navigator = LocalNavigator.currentOrThrow
    val scope = rememberCoroutineScope()
    val field = rememberTextFieldState(library?.query.orEmpty())
    val focus = remember { FocusRequester() }
    val close = {
        scope.launch { LibraryTab.search(null) }
        onClose()
    }

    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.drop(1).collect { LibraryTab.search(it) }
    }
    // Closed on the main display
    var wasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(library?.query, library == null) {
        when {
            library?.query != null -> wasOpen = true
            library != null && wasOpen -> onClose()
        }
    }
    BackHandler { close() }

    Column(Modifier.fillMaxSize().padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                WithoutFullscreenKeyboard {
                    BasicTextField(
                        state = field,
                        modifier = Modifier.fillMaxWidth().height(48.dp).focusRequester(focus),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = LocalContentColor.current),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorator = { text ->
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(MaterialSymbols.Rounded.Search, contentDescription = null)
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (field.text.isEmpty()) {
                                        Text(
                                            text = stringResource(MR.strings.action_search_hint),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    text()
                                }
                            }
                        },
                    )
                }
            }
            RoundButton(MaterialSymbols.Rounded.Close, stringResource(MR.strings.action_close), onClick = { close() })
        }
        LazyRow(
            modifier = Modifier.height(132.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(library?.found.orEmpty(), key = { it.id }) {
                MangaCover.Book(
                    data = it.manga,
                    modifier = Modifier
                        .fillMaxHeight()
                        .clickable { navigator.push(MangaScreen(it.id)) },
                    contentDescription = it.manga.title,
                )
            }
        }
    }
}

/**
 * A keyboard on a wide display likes to cover all of it, with a text field of its own. The search field and the display
 * above would be of no use then.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun WithoutFullscreenKeyboard(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(
        interceptor = { request, nextHandler ->
            nextHandler.startInputMethod { attributes ->
                request.createInputConnection(attributes).also {
                    attributes.imeOptions = attributes.imeOptions or
                        EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                        EditorInfo.IME_FLAG_NO_FULLSCREEN
                }
            }
        },
        content = content,
    )
}

@Composable
private fun LibrarySettings(category: Category?, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    PanelSettings(
        // The order is stored per category
        title = category?.visualName ?: stringResource(MR.strings.label_library),
        tabs = librarySettingsTabs(),
        selected = tab,
        onSelect = { tab = it },
        onBack = onBack,
    ) {
        LibrarySettingsPage(tab, category)
    }
}

@Composable
private fun librarySettingsTabs() = listOf(
    stringResource(MR.strings.action_filter),
    stringResource(MR.strings.action_sort),
    stringResource(MR.strings.action_display),
)

@Composable
private fun LibrarySettingsPage(tab: Int, category: Category?) {
    val viewModel = metroViewModel<LibrarySettingsViewModel>()
    Column(Modifier.padding(vertical = 8.dp)) {
        when (tab) {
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
