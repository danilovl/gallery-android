package danilovl.gallery.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import danilovl.gallery.data.Photo
import danilovl.gallery.data.thumbnailCacheKey
import danilovl.gallery.data.thumbnailModel

private val CellShape = RoundedCornerShape(6.dp)

/**
 * @param thumbnailPx fixed request size, so pinch-zooming the grid doesn't
 * invalidate the memory cache on every frame.
 */
@Composable
fun PhotoCell(photo: Photo, thumbnailPx: Int, onClick: () -> Unit) {
    val context = LocalContext.current
    val request = remember(photo.id, thumbnailPx) {
        ImageRequest.Builder(context)
            .data(thumbnailModel(photo))
            .size(thumbnailPx)
            .memoryCacheKey(thumbnailCacheKey(photo))
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .padding(2.dp)
            .aspectRatio(1f)
            .clip(CellShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
    )
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(32.dp)
        )
    }
}
