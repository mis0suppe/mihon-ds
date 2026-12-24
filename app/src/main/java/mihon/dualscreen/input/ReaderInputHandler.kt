package mihon.dualscreen.input

import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewTreeObserver
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import mihon.app.di.appGraph
import mihon.dualscreen.guided.guidedReadingPreferences
import mihon.dualscreen.guided.isGuided
import mihon.dualscreen.guided.stepPanel
import mihon.dualscreen.reader.toggleCompanionPage
import tachiyomi.core.common.preference.toggle

/**
 * Resolves keys and gamepad axes to reader actions before the viewer's own key handling runs. Events that no mapping
 * owns are left to the viewer.
 */
class ReaderInputHandler(
    private val activity: ReaderActivity,
    private val loadNextChapter: () -> Unit,
    private val loadPreviousChapter: () -> Unit,
) : ReaderActionTarget {

    private val state get() = activity.viewModel.state.value
    private val inputPreferences = activity.readerInputPreferences
    private val readerPreferences = activity.appGraph.readerPreferences

    private val viewerActions = ReaderViewerActions(activity.lifecycleScope, inputPreferences)
    private val motionEventLatch = ReaderInputMotionEventLatch()
    private val resolver = ReaderInputRuntimeResolver(
        profileProvider = inputPreferences.profile::get,
        defaultOptionsProvider = {
            ReaderInputDefaultOptions(
                volumeKeysEnabled = readerPreferences.readWithVolumeKeys.get(),
                volumeKeysInverted = readerPreferences.readWithVolumeKeysInverted.get(),
            )
        },
        layerProvider = { state.viewer?.inputLayer() },
    )
    private val holdKeyDispatcher = ReaderInputHoldKeyDispatcher(
        scope = activity.lifecycleScope,
        resolve = resolver::resolve,
        dispatch = { ReaderActionDispatcher.dispatch(it, this) },
        stop = { viewerActions.stopHoldScroll() },
    )

    init {
        activity.lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onPause(owner: LifecycleOwner) = holdKeyDispatcher.cancel()
            },
        )
        activity.window.decorView.viewTreeObserver.addOnWindowFocusChangeListener(
            ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
                if (!hasFocus) holdKeyDispatcher.cancel()
            },
        )
        activity.viewModel.state
            .map { it.viewer }
            .distinctUntilChanged()
            .drop(1)
            .onEach { holdKeyDispatcher.cancel() }
            .launchIn(activity.lifecycleScope)
    }

    fun handleKeyEvent(event: KeyEvent): Boolean {
        if (state.viewer == null) return false

        // A release always reaches the hold dispatcher: scrolling to the end shows the menu, which stops volume keys
        // from being resolved while one of them may still be held.
        val binding = ReaderInputEventParser.keyBinding(event.keyCode, event.metaState)
        val mayHold = event.action == KeyEvent.ACTION_UP || shouldResolve(binding)
        if (mayHold && holdKeyDispatcher.handleKeyEvent(event)) return true

        return ReaderInputEventParser.bindingFromKeyEvent(event)?.let(::dispatchPress) ?: false
    }

    fun handleGenericMotionEvent(event: MotionEvent): Boolean {
        val viewer = state.viewer ?: return false
        if (event.action == MotionEvent.ACTION_SCROLL && viewer is PagerViewer && viewer.isGuided) {
            // The pager itself would first move through a zoomed picture
            viewer.stepPanel(forward = event.getAxisValue(MotionEvent.AXIS_VSCROLL) < 0)
            return true
        }
        return motionEventLatch.bindingFromMotionEvent(event)?.let(::dispatchPress) ?: false
    }

    override fun handleActivityAction(action: ReaderAction): Boolean {
        when (action) {
            ReaderAction.NEXT_CHAPTER -> loadNextChapter()
            ReaderAction.PREVIOUS_CHAPTER -> loadPreviousChapter()
            ReaderAction.TOGGLE_MENU -> activity.toggleMenu()
            ReaderAction.OPEN_READER_SETTINGS -> activity.viewModel.openSettingsDialog()
            ReaderAction.TOGGLE_COMPANION_PAGE -> activity.toggleCompanionPage()
            ReaderAction.TOGGLE_GUIDED_READING -> {
                // Only paged viewers have it
                if (state.viewer !is PagerViewer) return false
                activity.guidedReadingPreferences.enabled.toggle()
            }
            else -> return false
        }
        return true
    }

    override fun handleViewerAction(action: ReaderAction): Boolean {
        return state.viewer?.let { viewerActions.perform(it, action) } ?: false
    }

    private fun dispatchPress(binding: InputBinding): Boolean {
        if (!shouldResolve(binding)) return false
        val resolution = resolver.resolveResult(binding, ReaderInputTrigger.PRESS)
        resolution.action?.let { ReaderActionDispatcher.dispatch(it, this) }
        return resolution.isOwnedBinding
    }

    private fun shouldResolve(binding: InputBinding): Boolean {
        return ReaderInputRuntimeDispatchPolicy.shouldResolve(binding, state.menuVisible)
    }

    private fun Viewer.inputLayer(): ReaderInputLayer? {
        return when (this) {
            is WebtoonViewer -> ReaderInputLayer.WEBTOON
            is PagerViewer -> if (isGuided) ReaderInputLayer.GUIDED_READING else ReaderInputLayer.PAGED
            else -> null
        }
    }
}
