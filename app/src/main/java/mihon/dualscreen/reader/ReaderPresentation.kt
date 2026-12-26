package mihon.dualscreen.reader

import android.app.Presentation
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import eu.kanade.tachiyomi.ui.base.delegate.SecureActivityDelegate
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel
import eu.kanade.tachiyomi.util.view.setSecureScreen
import logcat.LogPriority
import mihon.app.di.appGraph
import mihon.dualscreen.secureScreenChanges
import tachiyomi.core.common.util.system.logcat

/**
 * Shows [content] on [display], over the companion, as a child of the calling composition. Compose dialogs, sheets and
 * menus crash in here: they need the window of an activity.
 */
@Composable
internal fun ReaderPresentation(activity: ReaderActivity, display: Display, content: @Composable () -> Unit) {
    val parent = rememberCompositionContext()
    val currentContent by rememberUpdatedState(content)
    val presentation = remember(activity, display.displayId) {
        ReaderPresentationWindow(activity, display, parent) { currentContent() }
    }
    DisposableEffect(presentation) {
        val securityPreferences = activity.appGraph.securityPreferences
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                // Until the app is unlocked, the companion below covers itself
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    val locked = securityPreferences.useAuthenticator.get() && SecureActivityDelegate.requireUnlock
                    if (locked) presentation.hide() else presentation.tryShow()
                }
                Lifecycle.Event.ON_STOP -> presentation.hide()
                else -> Unit
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose {
            activity.lifecycle.removeObserver(observer)
            presentation.release()
        }
    }
    LaunchedEffect(presentation) {
        activity.secureScreenChanges().collect { presentation.window?.setSecureScreen(it) }
    }
}

private class ReaderPresentationWindow(
    private val activity: ReaderActivity,
    display: Display,
    parent: CompositionContext,
    content: @Composable () -> Unit,
) : Presentation(activity, display), OnBackPressedDispatcherOwner {

    override val lifecycle: Lifecycle = activity.lifecycle

    // Back that the panel does not use itself belongs to the reader
    override val onBackPressedDispatcher = OnBackPressedDispatcher { activity.onBackPressedDispatcher.onBackPressed() }

    private val composeView = ComposeView(context.withLocalesOf(activity)).apply {
        setTag(androidx.compose.ui.R.id.compose_view_saveable_id_tag, "ReaderPresentation")
        setParentCompositionContext(parent)
        setContent(content)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setCancelable(false)
        window!!.decorView.run {
            setViewTreeLifecycleOwner(activity)
            setViewTreeViewModelStoreOwner(activity)
            setViewTreeSavedStateRegistryOwner(activity)
            setViewTreeOnBackPressedDispatcherOwner(this@ReaderPresentationWindow)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            onBackPressedDispatcher.setOnBackInvokedDispatcher(onBackInvokedDispatcher)
        }
        setContentView(composeView)
    }

    /** Touching this window gives it the key focus, but keys and gamepads are for the reader. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBackPressedDispatcher.onBackPressed()
            return true
        }
        return activity.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        return if (event.isFromSource(InputDevice.SOURCE_CLASS_POINTER)) {
            super.dispatchGenericMotionEvent(event)
        } else {
            activity.dispatchGenericMotionEvent(event)
        }
    }

    fun tryShow() {
        try {
            show()
        } catch (e: WindowManager.InvalidDisplayException) {
            logcat(LogPriority.WARN, e) { "Display ${display.displayId} is gone" }
        }
    }

    fun release() {
        dismiss()
        composeView.disposeComposition()
    }
}

/**
 * Back on the second display first closes what it has opened on the main one. A dialog there is a window of its own, so
 * the reader would close instead. Returns whether there was a dialog.
 */
internal fun ReaderViewModel.closeDialogOnBack(): Boolean {
    val dialog = state.value.dialog ?: return false
    // Back does not close this one on the main display either
    if (dialog != ReaderViewModel.Dialog.Loading) closeDialog()
    return true
}

/** Before Android 13 the language chosen in the app only reaches activities, a window for another display loses it. */
private fun Context.withLocalesOf(other: Context): Context {
    val override = Configuration().apply {
        // Not set, so that the font size stays the one of the system
        fontScale = 0f
        setLocales(other.resources.configuration.locales)
    }
    return ContextThemeWrapper(this, theme).apply { applyOverrideConfiguration(override) }
}
