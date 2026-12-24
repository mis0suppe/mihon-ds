package mihon.dualscreen.companion

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.findViewTreeNavigationEventDispatcherOwner
import androidx.compose.material3.AlertDialog as MaterialAlertDialog
import androidx.compose.ui.window.Dialog as ComposeDialog

/**
 * The dialog of Compose for content that fills the window, like a sheet, but in the half it was opened from. A dialog
 * knows nothing about the halves. Screens only have to import this one instead.
 *
 * @param dismissOnOtherHalf Whether a tap on the other half closes the dialog. The content only notices its own half.
 */
@Composable
fun Dialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    dismissOnOtherHalf: Boolean = true,
    content: @Composable () -> Unit,
) {
    val half = LocalWindowHalf.current
    ComposeDialog(onDismissRequest, properties) {
        if (half == null) {
            content()
            return@ComposeDialog
        }
        CompositionLocalProvider(
            LocalConfiguration provides half.configuration,
            // The one of the half belongs to the window below
            LocalNavigationEventDispatcherOwner provides
                checkNotNull(LocalView.current.findViewTreeNavigationEventDispatcherOwner()),
        ) {
            Box(
                Modifier.clickable(
                    interactionSource = null,
                    indication = null,
                    enabled = dismissOnOtherHalf,
                    onClick = onDismissRequest,
                ),
            ) {
                Box(Modifier.inHalf(half.bounds)) { content() }
            }
        }
    }
}

/**
 * The dialog of Material, but in the half it was opened from: in the middle of the window its text would lie in the
 * hinge. Screens only have to import this one instead.
 */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) {
    val bounds = LocalWindowHalf.current?.bounds
    val density = LocalDensity.current
    MaterialAlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            // Any slot will do, it only has to be inside the dialog
            if (bounds != null) MoveWindowTo(bounds)
            confirmButton()
        },
        modifier = if (bounds == null) {
            modifier
        } else {
            Modifier.widthIn(max = with(density) { bounds.width.toDp() } - DIALOG_MARGIN * 2).then(modifier)
        },
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        properties = properties,
    )
}

private val DIALOG_MARGIN = 24.dp

@Composable
private fun MoveWindowTo(bounds: HalfBounds) {
    val view = LocalView.current
    DisposableEffect(view, bounds) {
        val window = generateSequence(view.parent) { it.parent }
            .firstNotNullOfOrNull { it as? DialogWindowProvider }
            ?.window
        // The window of a dialog is placed relative to the middle of the screen
        window?.attributes = window.attributes.apply { x = (bounds.from + bounds.to - bounds.windowWidth) / 2 }
        onDispose {}
    }
}
