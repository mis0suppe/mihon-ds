package mihon.dualscreen.reader

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.ContextThemeWrapper
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.viewinterop.AndroidView
import eu.kanade.presentation.reader.ReaderContentOverlay
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderTransitionView
import eu.kanade.tachiyomi.util.system.createReaderThemeContext
import eu.kanade.tachiyomi.util.system.readerBackgroundColor
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.CombinedCircularProgressIndicator
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPreferenceAsState

/**
 * What the companion page and the continuing strip have in common: the background and the colours of the reader, and
 * the way back to the controls. Grayscale and inverted colours belong to the images, see [rememberLayerPaint].
 *
 * @param inWindow Whether this is a half of the reader's own window. Its overlay and its back reach that half too.
 */
@Composable
internal fun CompanionSurface(
    activity: ReaderActivity,
    brightness: Int,
    onControls: () -> Unit,
    inWindow: Boolean = false,
    content: @Composable () -> Unit,
) {
    val preferences = remember(activity) { activity.appGraph.readerPreferences }
    val readerTheme by preferences.readerTheme.collectPreferenceAsState()
    val background = Color(activity.baseContext.readerBackgroundColor(readerTheme))

    BackHandler(enabled = !inWindow) { if (!activity.viewModel.closeDialogOnBack()) onControls() }

    Box(Modifier.fillMaxSize().background(background)) {
        CompositionLocalProvider(
            LocalContentColor provides if (background.luminance() > 0.5f) Color.Black else Color.White,
        ) {
            // Views read the theme when they are made
            key(readerTheme) { Box(if (inWindow) Modifier.viewerInsets(preferences) else Modifier) { content() } }
        }
        FilledTonalIconButton(
            onClick = onControls,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .systemBarsPadding()
                .padding(MaterialTheme.padding.small)
                .alpha(0.7f),
        ) {
            Icon(MaterialSymbols.Rounded.Close, stringResource(MR.strings.reader_panel_controls))
        }
        if (!inWindow) ColorOverlay(preferences, brightness)
    }
}

/** The same edges as `ReaderActivity` keeps free around the viewer. */
@Composable
private fun Modifier.viewerInsets(preferences: ReaderPreferences): Modifier {
    val fullscreen by preferences.fullscreen.collectPreferenceAsState()
    val drawUnderCutout by preferences.drawUnderCutout.collectPreferenceAsState()
    return when {
        !fullscreen -> systemBarsPadding()
        !drawUnderCutout -> displayCutoutPadding()
        else -> this
    }
}

@Composable
private fun ColorOverlay(preferences: ReaderPreferences, brightness: Int) {
    val enabled by preferences.colorFilter.collectPreferenceAsState()
    val color by preferences.colorFilterValue.collectPreferenceAsState()
    val mode by preferences.colorFilterMode.collectPreferenceAsState()
    ReaderContentOverlay(
        brightness = brightness,
        color = color.takeIf { enabled },
        colorBlendMode = ReaderPreferences.ColorFilterMode.getOrNull(mode)?.second,
    )
}

/** Before the first and after the last page of a chapter. */
@Composable
internal fun CompanionTransition(activity: ReaderActivity, transition: ChapterTransition) {
    val context = rememberReaderContext()
    val target = transition.to
    val state = target?.stateFlow?.collectAsState()?.value
    Column(
        modifier = Modifier.padding(MaterialTheme.padding.extraLarge),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AndroidView(
            factory = {
                val viewModel = activity.viewModel
                val view = ReaderTransitionView(context).apply {
                    bind(transition, activity.appGraph.downloadManager, viewModel.manga, viewModel.state.value.source)
                }
                // Only text, but it would keep the tap that turns the pages
                object : FrameLayout(context) {
                    override fun dispatchTouchEvent(event: MotionEvent): Boolean = false
                }.apply { addView(view) }
            },
        )
        when (state) {
            ReaderChapter.State.Loading -> CombinedCircularProgressIndicator(progress = { 0f })
            is ReaderChapter.State.Error -> CompanionMessage(
                text = stringResource(MR.strings.transition_pages_error, state.error.message.orEmpty()),
                onRetry = { activity.requestPreloadChapter(target) },
            )
            else -> Unit
        }
    }
}

@Composable
internal fun CompanionMessage(text: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.padding(MaterialTheme.padding.large),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, textAlign = TextAlign.Center)
        TextButton(onClick = onRetry) { Text(stringResource(MR.strings.action_retry)) }
    }
}

/** The context of this display, light or dark to suit the background of the reader. */
@Composable
internal fun rememberReaderContext(): Context {
    val context = LocalContext.current
    return remember(context) {
        ContextThemeWrapper(context, R.style.Theme_Tachiyomi).createReaderThemeContext()
    }
}

/** Grayscale and inverted colours, the same as `ReaderActivity` puts on the viewer. */
@Composable
internal fun rememberLayerPaint(preferences: ReaderPreferences): Paint? {
    val grayscale by preferences.grayscale.collectPreferenceAsState()
    val inverted by preferences.invertedColors.collectPreferenceAsState()
    return remember(grayscale, inverted) {
        if (!grayscale && !inverted) return@remember null
        val matrix = ColorMatrix()
        if (grayscale) matrix.setSaturation(0f)
        if (inverted) {
            matrix.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        -1f, 0f, 0f, 0f, 255f,
                        0f, -1f, 0f, 0f, 255f,
                        0f, 0f, -1f, 0f, 255f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
        Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
    }
}
