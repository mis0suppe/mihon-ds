package mihon.dualscreen.input

import android.view.KeyEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ReaderInputHoldKeyDispatcher(
    private val scope: CoroutineScope,
    private val holdDelayMillis: Long = DEFAULT_HOLD_DELAY_MILLIS,
    private val resolve: (InputBinding, ReaderInputTrigger) -> ReaderAction?,
    private val dispatch: (ReaderAction) -> Boolean,
    private val stop: (ReaderAction) -> Unit,
) {
    private var pending: PendingHold? = null
    private var active: ActiveHold? = null

    fun handleKeyEvent(event: KeyEvent): Boolean {
        return when (event.action) {
            KeyEvent.ACTION_DOWN -> handleKeyDown(event)
            KeyEvent.ACTION_UP -> handleKeyUp(event.keyCode)
            else -> false
        }
    }

    fun cancel() {
        pending?.job?.cancel()
        pending = null
        active?.let { stop(it.action) }
        active = null
    }

    private fun handleKeyDown(event: KeyEvent): Boolean {
        if (active?.binding?.keyCode == event.keyCode || pending?.binding?.keyCode == event.keyCode) return true

        val binding = ReaderInputEventParser.keyBinding(event.keyCode, event.metaState)
        val holdAction = resolve(binding, ReaderInputTrigger.HOLD) ?: return false
        if (event.repeatCount > 0) return true

        pending?.job?.cancel()
        pending = PendingHold(
            binding = binding,
            holdAction = holdAction,
            job = scope.launch {
                delay(holdDelayMillis)
                val current = pending?.takeIf { it.binding == binding } ?: return@launch
                pending = null
                dispatch(current.holdAction)
                active = ActiveHold(binding = binding, action = current.holdAction)
            },
        )
        return true
    }

    /**
     * Matches by key code only: the modifier may already be released, so the binding of the key-up can differ from the
     * one that started the hold.
     */
    private fun handleKeyUp(keyCode: Int): Boolean {
        val currentActive = active?.takeIf { it.binding.keyCode == keyCode }
        if (currentActive != null) {
            stop(currentActive.action)
            active = null
            return true
        }

        val currentPending = pending?.takeIf { it.binding.keyCode == keyCode } ?: return false
        currentPending.job.cancel()
        pending = null

        val pressAction = resolve(currentPending.binding, ReaderInputTrigger.PRESS) ?: return true
        dispatch(pressAction)
        return true
    }

    private data class PendingHold(
        val binding: InputBinding,
        val holdAction: ReaderAction,
        val job: Job,
    )

    private data class ActiveHold(
        val binding: InputBinding,
        val action: ReaderAction,
    )

    companion object {
        const val DEFAULT_HOLD_DELAY_MILLIS = 250L
    }
}
