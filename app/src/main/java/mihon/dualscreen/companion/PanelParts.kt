package mihon.dualscreen.companion

import android.graphics.Bitmap
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.scale
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.transformations
import coil3.transform.Transformation
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.rounded.Search
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import coil3.size.Size as CoilSize

/**
 * The cover as the background of a panel, blurred and tinted in the colour of the theme.
 *
 * @param cover Anything the app can load a cover from.
 */
@Composable
internal fun PanelBackdrop(cover: Any?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ground = MaterialTheme.colorScheme.background
    Box(modifier.fillMaxSize().background(ground)) {
        AsyncImage(
            model = remember(cover) {
                ImageRequest.Builder(context)
                    .data(cover)
                    .size(SoftCover.WIDTH * 2, SoftCover.WIDTH * 3)
                    .allowHardware(false)
                    .transformations(SoftCover)
                    .crossfade(true)
                    .build()
            },
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.9f,
        )
        Spacer(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to ground.copy(alpha = 0.6f),
                    0.55f to ground.copy(alpha = 0.84f),
                    1f to ground,
                ),
            ),
        )
    }
}

/**
 * Makes the cover tiny and doubles it again a few times, which is as soft as a blur. It happens once when the cover is
 * loaded, and not with every frame.
 */
private object SoftCover : Transformation() {
    const val WIDTH = 12
    private const val DOUBLINGS = 4

    override val cacheKey = "panel-backdrop"

    override suspend fun transform(input: Bitmap, size: CoilSize): Bitmap {
        val height = (WIDTH * input.height / input.width).coerceIn(1, WIDTH * 3)
        return (1..DOUBLINGS).fold(input.scale(WIDTH, height)) { bitmap, _ ->
            bitmap.scale(bitmap.width * 2, bitmap.height * 2)
        }
    }
}

@Composable
internal fun RoundButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FilledTonalIconButton(onClick = onClick, modifier = modifier.size(ROUND_BUTTON), enabled = enabled) {
        Icon(icon, label)
    }
}

@Composable
internal fun RoundToggleButton(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FilledTonalIconToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.size(ROUND_BUTTON),
        enabled = enabled,
        colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            checkedContainerColor = MaterialTheme.colorScheme.primary,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Icon(icon, label)
    }
}

private val ROUND_BUTTON = 44.dp

/**
 * The one action of a panel that matters most.
 *
 * @param description For a [label] that is short for lack of room.
 */
@Composable
internal fun PrimaryButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String = label,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(48.dp).semantics { contentDescription = description },
        enabled = enabled,
        contentPadding = PaddingValues(start = 14.dp, end = 18.dp),
    ) {
        Layout(
            content = {
                Icon(icon, contentDescription = null)
                Text(label, Modifier.clearAndSetSemantics {}, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
        ) { (iconSlot, labelSlot), constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val iconPart = iconSlot.measure(loose)
            val gap = 8.dp.roundToPx()
            val wanted = labelSlot.maxIntrinsicWidth(constraints.maxHeight)
            val room = (constraints.maxWidth - iconPart.width - gap).coerceAtLeast(0)
            // Less than half of the label says nothing, then the icon is clearer
            val labelPart = labelSlot.takeIf { room * 2 >= wanted }?.measure(loose.copy(maxWidth = room))
            val width = iconPart.width + if (labelPart != null) gap + labelPart.width else 0
            val height = maxOf(iconPart.height, labelPart?.height ?: 0)
            layout(width, height) {
                iconPart.placeRelative(0, (height - iconPart.height) / 2)
                labelPart?.placeRelative(iconPart.width + gap, (height - labelPart.height) / 2)
            }
        }
    }
}

/**
 * Tabs that are only text. They scroll when there is no room for all of them.
 *
 * @param selected Null while the panel shows something that belongs to none of them.
 */
@Composable
internal fun TextTabs(titles: List<String>, selected: Int?, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        titles.forEachIndexed { index, title ->
            val isSelected = index == selected
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 44.dp)
                    .selectable(isSelected, role = Role.Tab, onClick = { onSelect(index) })
                    .drawBehind {
                        if (isSelected) {
                            val line = 3.dp.toPx()
                            drawRect(accent, Offset(0f, size.height - line), Size(size.width, line))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    maxLines = 1,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Settings over the whole panel, so that the main display stays free to show what they change. */
@Composable
internal fun PanelSettings(
    title: String,
    tabs: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onBack: () -> Unit,
    page: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(vertical = 14.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(
                icon = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                label = stringResource(MR.strings.action_bar_up_description),
                onClick = onBack,
            )
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
        }
        TextTabs(tabs, selected, onSelect, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        key(selected) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), content = page)
        }
    }
}

/** The background of a card on the backdrop. */
@Composable
internal fun Modifier.panelCard(shape: Shape, selected: Boolean = false): Modifier {
    val colors = MaterialTheme.colorScheme
    return clip(shape)
        .background(if (selected) colors.primaryContainer else colors.background.copy(alpha = 0.6f))
        .border(1.dp, colors.outline.copy(alpha = 0.25f), shape)
}

/**
 * The field of every search on the companion.
 *
 * @param onSearch For the search key of the keyboard. Null when the results follow every letter.
 * @param trailing At the end of the field, for example to clear it.
 */
@Composable
internal fun SearchField(
    state: TextFieldState,
    hint: String,
    focus: FocusRequester,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    onSearch: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        WithoutFullscreenKeyboard {
            BasicTextField(
                state = state,
                modifier = Modifier.fillMaxWidth().height(height).focusRequester(focus),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = LocalContentColor.current),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = onSearch?.let { search -> KeyboardActionHandler { search() } },
                lineLimits = TextFieldLineLimits.SingleLine,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorator = { text ->
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = if (trailing == null) 14.dp else 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(MaterialSymbols.Rounded.Search, contentDescription = null)
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (state.text.isEmpty()) {
                                Text(
                                    text = hint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            text()
                        }
                        trailing?.invoke()
                    }
                },
            )
        }
    }
}

/**
 * On a wide display the keyboard often covers all of it, with a text field of its own. The search field and the display
 * above would be of no use then.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun WithoutFullscreenKeyboard(content: @Composable () -> Unit) {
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
