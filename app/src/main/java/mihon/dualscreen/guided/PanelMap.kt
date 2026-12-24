package mihon.dualscreen.guided

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSizeIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import mihon.dualscreen.reader.CompanionSurface
import mihon.dualscreen.reader.CompanionTransition
import mihon.dualscreen.reader.PageImage
import mihon.dualscreen.reader.rememberPagerItems
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.CombinedCircularProgressIndicator
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

/**
 * The whole visible page while the main display goes from panel to panel. The panels have their numbers in reading
 * order, and a tap puts one in focus. A page without panels is only a picture.
 */
@Composable
internal fun PanelMap(viewer: PagerViewer, brightness: Int, inWindow: Boolean, onControls: () -> Unit) {
    val guided = viewer.activity.guidedReading
    val pager = rememberPagerItems(viewer)
    val page = guided.page.collectAsState().value
    val transition = pager.mainItem as? ChapterTransition

    CompanionSurface(viewer.activity, brightness, onControls, inWindow) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                // The settings of the viewer have no state of their own, a new image reads them again
                page != null -> key(page.picture, pager.imageSettings) {
                    PageImage(viewer, page.picture.page, page.picture.second, isMap = true) { size ->
                        Panels(page, size, onPanel = viewer::focusPanel)
                    }
                }
                transition != null -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(interactionSource = null, indication = null) { guided.step(forward = true) },
                    contentAlignment = Alignment.Center,
                ) {
                    key(transition) { CompanionTransition(viewer.activity, transition) }
                }
                else -> CombinedCircularProgressIndicator(progress = { 0f })
            }
        }
    }
}

/** @param size The size of the page in pixels of its picture. */
@Composable
private fun Panels(page: GuidedPage, size: IntSize, onPanel: (Int) -> Unit) {
    // The sides are those of the page, not of the language
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        // Takes all touches, because the numbers do not follow a picture that is zoomed by hand
        BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) {}) {
            PanelMapRules.layers(page.panels).forEach { index ->
                val box = PanelMapRules
                    .place(page.panels[index], size.width, size.height, constraints.maxWidth, constraints.maxHeight)
                    ?: return@forEach
                key(index) {
                    Panel(
                        number = index + 1,
                        box = box,
                        isFocused = index == page.steps.panel,
                        isNumberRight = page.rightToLeft,
                        onClick = { onPanel(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Panel(number: Int, box: MapBox, isFocused: Boolean, isNumberRight: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(MR.strings.reader_panel_map_panel, number)
    val (width, height) = with(LocalDensity.current) { box.width.toDp() to box.height.toDp() }
    Box(
        modifier = Modifier
            .offset { IntOffset(box.left.roundToInt(), box.top.roundToInt()) }
            .size(width, height)
            .border(if (isFocused) 4.dp else 1.5.dp, if (isFocused) colors.primary else colors.outline)
            // The keys are for the reader
            .focusProperties { canFocus = false }
            .selectable(selected = isFocused, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description },
        // Where reading starts
        contentAlignment = if (isNumberRight) Alignment.TopEnd else Alignment.TopStart,
    ) {
        Surface(
            modifier = Modifier.padding(6.dp),
            shape = CircleShape,
            color = if (isFocused) colors.primary else colors.surfaceContainerHighest,
            contentColor = if (isFocused) colors.onPrimary else colors.onSurface,
        ) {
            Box(Modifier.requiredSizeIn(minWidth = 24.dp, minHeight = 24.dp), contentAlignment = Alignment.Center) {
                Text(number.toString(), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
