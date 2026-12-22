package mihon.dualscreen.input.settings

import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import mihon.dualscreen.input.ReaderInputCaptureState
import mihon.dualscreen.input.ReaderInputMapping
import mihon.dualscreen.input.ReaderInputTrigger
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun ReaderInputCaptureDialog(
    captureState: ReaderInputCaptureState,
    conflict: ReaderInputMapping?,
    viewModel: ReaderInputSettingsViewModel,
) {
    val capturedBinding = captureState.capturedBinding
    val capturedAction = captureState.capturedAction
    val isConflict = conflict != null && capturedBinding != null && capturedAction != null

    AlertDialog(
        onDismissRequest = viewModel::cancelInputCapture,
        title = {
            Text(
                stringResource(
                    if (isConflict) {
                        MR.strings.reader_input_conflict_title
                    } else {
                        MR.strings.reader_input_capture_title
                    },
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ReaderInputCaptureEventTarget(viewModel)
                Text(
                    text = if (isConflict) {
                        stringResource(
                            MR.strings.reader_input_conflict_body,
                            capturedBinding.readerInputLabel(),
                            conflict.action.readerInputLabel(),
                            capturedAction.readerInputLabel(),
                        )
                    } else {
                        stringResource(
                            if (captureState.request?.trigger == ReaderInputTrigger.HOLD) {
                                MR.strings.reader_input_capture_body_buttons_only
                            } else {
                                MR.strings.reader_input_capture_body
                            },
                        )
                    },
                )
                if (capturedBinding != null) {
                    Text(
                        text = capturedBinding.readerInputLabel(),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    capturedAction?.let { action ->
                        Text(
                            text = action.readerInputLabel(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = capturedBinding != null,
                onClick = viewModel::saveCapturedInput,
            ) {
                Text(
                    stringResource(
                        if (isConflict) {
                            MR.strings.reader_input_replace
                        } else {
                            MR.strings.reader_input_capture_save
                        },
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::cancelInputCapture) {
                Text(stringResource(MR.strings.reader_input_capture_cancel))
            }
        },
    )
}

@Composable
private fun ReaderInputCaptureEventTarget(viewModel: ReaderInputSettingsViewModel) {
    AndroidView(
        modifier = Modifier.size(1.dp),
        factory = { context ->
            object : View(context) {
                init {
                    isFocusable = true
                    isFocusableInTouchMode = true
                }

                override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                    return viewModel.captureInputKeyEvent(event) || super.dispatchKeyEvent(event)
                }

                override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
                    return viewModel.captureInputMotionEvent(event) || super.dispatchGenericMotionEvent(event)
                }
            }
        },
        update = { it.requestFocus() },
    )
}
