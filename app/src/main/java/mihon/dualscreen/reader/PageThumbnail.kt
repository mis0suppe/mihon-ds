package mihon.dualscreen.reader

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
import coil3.compose.AsyncImage
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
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
