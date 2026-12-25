package mihon.dualscreen.companion

import android.app.Activity
import android.app.ActivityOptions
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.Display
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.base.delegate.SecureActivityDelegate
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil
import eu.kanade.tachiyomi.util.view.setComposeContent
import eu.kanade.tachiyomi.util.view.setSecureScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.app.di.appGraph
import mihon.dualscreen.display.SecondaryDisplayState
import mihon.dualscreen.display.dualScreenGraph
import mihon.dualscreen.secureScreenChanges
import tachiyomi.core.common.util.system.logcat
import tachiyomi.presentation.core.util.collectAsState
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

/**
 * Hosts the companion on a second display. A real activity, because dialogs crash inside a Presentation.
 *
 * It does not register as a secure activity: that would ask for the unlock a second time. The main display asks, the
 * companion only covers itself until then.
 */
class CompanionActivity : BaseActivity() {

    private val securityPreferences by lazy { appGraph.securityPreferences }

    private var unlockRequired by mutableStateOf(SecureActivityDelegate.requireUnlock)

    private val mainDisplayCallbacks = MainDisplayCallbacks()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Android moves the task to the main display when its own display goes away
        val displayId = ContextCompat.getDisplayOrDefault(this).displayId
        if (displayId == Display.DEFAULT_DISPLAY) {
            finishAndRemoveTask()
            return
        }

        application.registerActivityLifecycleCallbacks(mainDisplayCallbacks)
        mirrorSecureScreen()
        stayOpenWhenLockIsTurnedOn()

        setComposeContent {
            LaunchedEffect(Unit) {
                snapshotFlow { CompanionBridge.companionWanted }.first { it !is CompanionPlace.OnDisplay }
                finishAndRemoveTask()
            }

            val displays = remember { dualScreenGraph.secondaryDisplayManager }
            val state by displays.state.collectAsState(remember { displays.current })
            val rotation = (state as? SecondaryDisplayState.Active)?.contentRotation ?: 0
            // The system bars do not turn with the content
            Box(if (rotation == 0) Modifier else Modifier.safeDrawingPadding().turned(rotation)) {
                CompanionNavigatorHost(CompanionPlace.OnDisplay(displayId))
                UpperDisplayPrompt(state, onMain = false)
            }

            val lockEnabled by securityPreferences.useAuthenticator.collectAsState()
            if (lockEnabled && unlockRequired) CompanionLockCover()
        }
    }

    override fun onDestroy() {
        application.unregisterActivityLifecycleCallbacks(mainDisplayCallbacks)
        super.onDestroy()
    }

    /** What a companion screen opens (reader, browser) belongs on the main display, unless it wants a result. */
    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        val target = if (requestCode >= 0) options else launchOptions(Display.DEFAULT_DISPLAY)
        super.startActivityForResult(intent, requestCode, target)
    }

    private fun mirrorSecureScreen() {
        secureScreenChanges()
            .onEach(window::setSecureScreen)
            .launchIn(lifecycleScope)
    }

    /**
     * Without the lock nobody clears the request to unlock that every process starts with. Turning the lock on asks the
     * user already, so nothing has to be covered until they leave the app.
     */
    private fun stayOpenWhenLockIsTurnedOn() {
        securityPreferences.useAuthenticator.changes()
            .distinctUntilChanged()
            .drop(1)
            .filter { it }
            .onEach {
                SecureActivityDelegate.unlock()
                unlockRequired = false
            }
            .launchIn(lifecycleScope)
    }

    /**
     * Follows the app's activities on the main display. While the companion is visible, the app never counts as
     * stopped, so upstream would not lock it when the user leaves the main display. This does.
     */
    private inner class MainDisplayCallbacks : Application.ActivityLifecycleCallbacks {

        private var latest: Activity? = null
        private var leftAt: Long? = null
        private var lock: Job? = null

        override fun onActivityStarted(activity: Activity) {
            if (activity is CompanionActivity) return
            latest = activity
            lock?.cancel()
            // The timer may have been late, it does not run while the device sleeps
            val delay = lockDelay()
            val left = leftAt
            if (delay != null && left != null && SystemClock.elapsedRealtime() - left >= delay.inWholeMilliseconds) {
                SecureActivityDelegate.requireUnlock = true
            }
            leftAt = null
        }

        override fun onActivityResumed(activity: Activity) {
            unlockRequired = SecureActivityDelegate.requireUnlock
        }

        override fun onActivityStopped(activity: Activity) {
            if (activity is CompanionActivity || (latest != null && latest !== activity)) return
            latest = null
            if (AuthenticatorUtil.isAuthenticating) return
            leftAt = SystemClock.elapsedRealtime()
            val delay = lockDelay() ?: return
            lock?.cancel()
            lock = lifecycleScope.launch {
                delay(delay)
                SecureActivityDelegate.requireUnlock = true
                unlockRequired = true
            }
        }

        /** Null when the app does not lock itself. */
        private fun lockDelay(): Duration? {
            val minutes = securityPreferences.lockAppAfter.get()
            if (!securityPreferences.useAuthenticator.get() || minutes < 0) return null
            return minutes.minutes.coerceAtLeast(RECREATE_TIMEOUT)
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    companion object {
        /** The same as ProcessLifecycleOwner uses to tell a recreated activity from a stopped app. */
        private val RECREATE_TIMEOUT = 700.milliseconds

        fun start(context: Context, displayId: Int) {
            val intent = Intent(context, CompanionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent, launchOptions(displayId))
            } catch (e: SecurityException) {
                // Android does not let every app onto every display
                logcat(LogPriority.ERROR, e) { "Cannot open the companion on display $displayId" }
            }
        }

        private fun launchOptions(displayId: Int): Bundle? =
            ActivityOptions.makeBasic().setLaunchDisplayId(displayId).toBundle()
    }
}

/** Turns content and touch input. Dialogs are windows of their own and stay as they are. */
internal fun Modifier.turned(degrees: Int): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val placeable = measurable.measure(
        if (degrees % 180 == 0) Constraints.fixed(width, height) else Constraints.fixed(height, width),
    )
    layout(width, height) {
        placeable.placeWithLayer((width - placeable.width) / 2, (height - placeable.height) / 2) {
            rotationZ = degrees.toFloat()
        }
    }
}
