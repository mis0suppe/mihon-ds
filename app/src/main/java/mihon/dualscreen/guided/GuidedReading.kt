package mihon.dualscreen.guided

import android.content.res.AssetManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import mihon.dualscreen.reader.PictureSettings
import okio.Buffer

/** What the pager shows of a page. Two pages are only the same if they come from the same loaded chapter. */
internal data class PagePicture(val page: ReaderPage, val second: Boolean, val settings: PictureSettings)

/**
 * The visible page. Its [panels] are in reading order.
 *
 * @param focusCount Tells apart two requests for the same panel. The user may have moved the picture in between.
 */
internal data class GuidedPage(
    val picture: PagePicture,
    val rightToLeft: Boolean,
    val steps: GuidedSteps,
    val panels: List<PanelBox> = emptyList(),
    val focusCount: Int = 0,
) {
    val panel: PanelBox? get() = steps.panel?.let(panels::getOrNull)
}

/** The state of guided reading. It outlives the viewer and the activity, so turning the device keeps the panel. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class GuidedReading(
    private val assets: AssetManager,
    preferences: GuidedReadingPreferences,
) : ViewModel() {

    private val queue = PanelQueue<PagePicture>()
    private val wanted = MutableStateFlow(emptyList<PagePicture>())
    private val current = MutableStateFlow<GuidedPage?>(null)
    private val turnRequests = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    private var waiting: Job? = null

    /** Null while a transition is visible, or without guided reading. */
    val page: StateFlow<GuidedPage?> = current.asStateFlow()

    /** True for the next page, false for the previous one. */
    val turns: SharedFlow<Boolean> = turnRequests.asSharedFlow()

    /** How the panel and the map divide the window, or null when it shows only the panel. */
    val halves = MutableStateFlow<GuidedHalves?>(null)

    /** Whether the reader has seen the panel. With an open menu a new page stays whole. */
    var isPanelShown = false

    init {
        viewModelScope.launch {
            preferences.enabled.changes().collectLatest { enabled ->
                if (enabled) PanelDetector(assets).use { queue.work { picture -> it.find(picture) } }
            }
        }
        // Only a page that is there has a stream. Asking for it is up to the viewer.
        val ready = wanted.flatMapLatest { pictures ->
            if (pictures.isEmpty()) return@flatMapLatest flowOf(emptyList())
            combine(pictures.map { it.page.statusFlow }) { statuses ->
                pictures.filterIndexed { index, _ -> statuses[index] == Page.State.Ready }
            }
        }.onEach(queue::want)
        combine(ready, queue.results, current) { pictures, results, _ -> pictures to results }
            .onEach { (pictures, results) -> current.update { it?.updated(pictures, results) } }
            .launchIn(viewModelScope)
    }

    private fun GuidedPage.updated(ready: List<PagePicture>, results: Map<PagePicture, PagePanels?>): GuidedPage {
        if (picture !in ready) return this
        if (picture !in results) return copy(steps = steps.searching())
        val found = results[picture] ?: return copy(steps = steps.found(null), panels = emptyList())
        val sorted = found.inOrder(rightToLeft)
        return copy(steps = steps.found(sorted.size), panels = sorted)
    }

    private suspend fun PanelDetector.find(picture: PagePicture): PagePanels {
        val stream = checkNotNull(picture.page.stream) { "The page has no picture" }
        val (source, turn) = withContext(Dispatchers.IO) {
            val buffer = stream().use { Buffer().readFrom(it) }
            val turn = picture.settings.turn(buffer)
            picture.settings.process(buffer, picture.second) to turn
        }
        return detect(source, picture.settings.cropBorders, turn)
    }

    /**
     * Tells what is visible now. The same page keeps its place.
     *
     * @param next The page after it, whose panels are searched for in advance.
     * @param backwards Whether the reader came back from the page after it.
     */
    fun show(visible: PagePicture?, next: PagePicture?, rightToLeft: Boolean, backwards: Boolean) {
        val before = current.value
        if (visible != before?.picture || rightToLeft != before?.rightToLeft) {
            waiting?.cancel()
            isPanelShown = false
            current.value = visible?.let { GuidedPage(it, rightToLeft, GuidedSteps(backwards)) }
        }
        wanted.value = listOfNotNull(visible, next)
    }

    fun step(forward: Boolean) {
        when (val step = current.value?.steps?.step(forward) ?: GuidedStep.Turn) {
            is GuidedStep.Focus -> focus(step.panel)
            GuidedStep.Turn -> turn(forward)
            GuidedStep.Wait -> if (waiting?.isActive != true) {
                waiting = viewModelScope.launch {
                    val page = withTimeoutOrNull(MAX_WAIT_MILLIS) { current.first { it?.steps?.isSearching != true } }
                    // Otherwise the first panel is in focus now, which is the step
                    if (page?.panel == null) turnRequests.tryEmit(forward)
                }
            }
        }
    }

    fun focus(panel: Int) {
        current.update { it?.copy(steps = it.steps.focus(panel), focusCount = it.focusCount + 1) }
    }

    fun turn(forward: Boolean) {
        waiting?.cancel()
        turnRequests.tryEmit(forward)
    }

    private companion object {
        const val MAX_WAIT_MILLIS = 800L
    }
}

internal val ReaderActivity.guidedReading: GuidedReading
    get() = ViewModelProvider(
        this,
        viewModelFactory { initializer { GuidedReading(applicationContext.assets, guidedReadingPreferences) } },
    )[GuidedReading::class.java]
