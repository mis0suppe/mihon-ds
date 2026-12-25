package mihon.dualscreen.reader

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.BitmapImage
import coil3.asImage
import coil3.compose.AsyncImage
import coil3.decode.DataSource
import coil3.decode.DecodeResult
import coil3.decode.DecodeUtils
import coil3.decode.Decoder
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.allowHardware
import coil3.size.Size
import eu.kanade.tachiyomi.data.coil.heightPx
import eu.kanade.tachiyomi.data.coil.widthPx
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okio.buffer
import okio.source
import tachiyomi.presentation.core.components.material.padding

/**
 * A page that has not been loaded yet stays a number. Asking for it would cancel the downloads around the page that is
 * being read.
 */
@Composable
internal fun PageThumbnail(page: ReaderPage, current: Boolean, onClick: () -> Unit) {
    val status by page.statusFlow.collectAsState()
    val shape = MaterialTheme.shapes.small
    Column(
        modifier = Modifier
            .clip(shape)
            .clickable(onClick = onClick)
            .semantics { selected = current }
            .padding(MaterialTheme.padding.extraSmall),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(2.dp, if (current) MaterialTheme.colorScheme.primary else Color.Transparent, shape),
        ) {
            if (status == Page.State.Ready) {
                val context = LocalContext.current
                AsyncImage(
                    model = remember(page) {
                        ImageRequest.Builder(context)
                            .data(page)
                            .fetcherFactory(PageFetcherFactory)
                            .decoderFactory(SmoothDecoderFactory)
                            // A bitmap on the GPU cannot be scaled down
                            .allowHardware(false)
                            .memoryCacheKey("reader-thumbnail:${page.chapter.chapter.id}:${page.index}")
                            .diskCachePolicy(CachePolicy.DISABLED)
                            .build()
                    },
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(2.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
        Text(
            text = page.number.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val PageFetcherFactory = Fetcher.Factory<ReaderPage> { page, options, _ ->
    Fetcher {
        page.stream?.let {
            SourceFetchResult(
                source = ImageSource(it().source().buffer(), options.fileSystem),
                mimeType = null,
                dataSource = DataSource.DISK,
            )
        }
    }
}

/**
 * Android makes a PNG smaller by leaving out pixels, which turns screentone into a coarse pattern. So the page is
 * decoded in full and halved until it is about as large as the thumbnail, which takes the average of the pixels.
 */
private class SmoothDecoder(private val decoder: Decoder, private val options: Options) : Decoder {

    override suspend fun decode(): DecodeResult? = fullSizeDecodes.withPermit {
        val result = decoder.decode() ?: return null
        var bitmap = (result.image as? BitmapImage)?.bitmap ?: return result
        var sampleSize = DecodeUtils.calculateInSampleSize(
            srcWidth = bitmap.width,
            srcHeight = bitmap.height,
            dstWidth = options.size.widthPx(options.scale) { bitmap.width },
            dstHeight = options.size.heightPx(options.scale) { bitmap.height },
            scale = options.scale,
        )
        if (sampleSize == 1) return result
        while (sampleSize > 1 && bitmap.width > 1 && bitmap.height > 1) {
            val larger = bitmap
            // An odd row or column is left out. Without that the pixels do not line up, which makes a pattern again
            bitmap = Bitmap.createBitmap(larger, 0, 0, larger.width / 2 * 2, larger.height / 2 * 2, half, true)
            larger.recycle()
            sampleSize /= 2
        }
        DecodeResult(image = bitmap.asImage(), isSampled = true)
    }
}

private val SmoothDecoderFactory = Decoder.Factory { result, options, imageLoader ->
    imageLoader.components.newDecoder(result, options.copy(size = Size.ORIGINAL), imageLoader)
        ?.let { (decoder) -> SmoothDecoder(decoder, options) }
}

private val half = Matrix().apply { setScale(0.5f, 0.5f) }

/** The reader decodes at the same time, so only one thumbnail takes the memory of a whole page. */
private val fullSizeDecodes = Semaphore(1)
