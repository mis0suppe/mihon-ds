package mihon.dualscreen.input.settings

import android.view.KeyEvent
import android.view.MotionEvent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import mihon.dualscreen.input.ReaderAction
import mihon.dualscreen.input.ReaderInputCaptureController
import mihon.dualscreen.input.ReaderInputDefaultOptions
import mihon.dualscreen.input.ReaderInputLayer
import mihon.dualscreen.input.ReaderInputMapping
import mihon.dualscreen.input.ReaderInputPreferences
import mihon.dualscreen.input.ReaderInputProfile
import mihon.dualscreen.input.ReaderInputProfileEditor

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class ReaderInputSettingsViewModel(
    val preferences: ReaderInputPreferences,
    val readerPreferences: ReaderPreferences,
) : ViewModel() {

    private val captureController = ReaderInputCaptureController()

    val captureState = captureController.state

    val profile = preferences.profile.changes()
        .stateIn(viewModelScope, SharingStarted.Lazily, preferences.profile.get())

    fun startInputCapture(layer: ReaderInputLayer?, action: ReaderAction) {
        captureController.startCapture(layer, action)
    }

    fun cancelInputCapture() {
        captureController.cancel()
    }

    fun captureInputKeyEvent(event: KeyEvent): Boolean {
        return captureController.captureKeyEvent(event)
    }

    fun captureInputMotionEvent(event: MotionEvent): Boolean {
        return captureController.captureMotionEvent(event)
    }

    fun saveCapturedInput() {
        val captured = captureController.consumeCaptured() ?: return
        editProfile {
            ReaderInputProfileEditor.replaceCaptured(
                profile = it,
                defaultOptions = ReaderInputDefaultOptions(
                    volumeKeysEnabled = readerPreferences.readWithVolumeKeys.get(),
                    volumeKeysInverted = readerPreferences.readWithVolumeKeysInverted.get(),
                ),
                layer = captured.layer,
                mapping = ReaderInputMapping(
                    id = ReaderInputProfileEditor.customMappingId(captured),
                    binding = captured.binding,
                    trigger = captured.trigger,
                    action = captured.action,
                ),
            )
        }
    }

    fun deleteCustomMapping(layer: ReaderInputLayer?, mappingId: String) {
        editProfile { ReaderInputProfileEditor.delete(it, layer, mappingId) }
    }

    fun disableDefaultMapping(mappingId: String) {
        editProfile { it.copy(disabledDefaultIds = it.disabledDefaultIds + mappingId) }
    }

    fun resetInputProfile() {
        captureController.cancel()
        preferences.profile.set(ReaderInputProfile())
    }

    private fun editProfile(edit: (ReaderInputProfile) -> ReaderInputProfile) {
        preferences.profile.set(edit(preferences.profile.get()))
    }
}
