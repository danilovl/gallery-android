package danilovl.gallery.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import danilovl.gallery.data.Photo
import danilovl.gallery.data.thumbnailCacheKey
import danilovl.gallery.data.thumbnailModel
import danilovl.gallery.ui.icons.GalleryIcons

private val CellShape = RoundedCornerShape(6.dp)

/**
 * @param thumbnailPx fixed request size, so pinch-zooming the grid doesn't
 * invalidate the memory cache on every frame.
 * @param selected null outside of selection mode; otherwise whether the photo is picked.
 */
@Composable
fun PhotoCell(photo: Photo, thumbnailPx: Int, selected: Boolean? = null, onClick: () -> Unit) {
    val context = LocalContext.current
    val request = remember(photo.id, thumbnailPx) {
        ImageRequest.Builder(context)
            .data(thumbnailModel(photo))
            .size(thumbnailPx)
            .memoryCacheKey(thumbnailCacheKey(photo))
            .build()
    }

    if (selected == null) {
        // Plain grid: a single node per cell keeps scrolling cheap.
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
        return
    }

    Box(
        modifier = Modifier
            .padding(2.dp)
            .aspectRatio(1f)
            .clip(CellShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(if (selected) 8.dp else 0.dp)
                .clip(CellShape)
        )
        SelectionMark(
            selected = selected,
            onImage = true,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
        )
    }
}

/** Round check mark; [onImage] gives the empty state a white rim so it shows on any photo. */
@Composable
fun SelectionMark(selected: Boolean, onImage: Boolean, modifier: Modifier = Modifier) {
    val rim = if (onImage) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    val fill = when {
        selected -> MaterialTheme.colorScheme.primary
        onImage -> Color.Black.copy(alpha = 0.2f)
        else -> Color.Transparent
    }
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(fill)
            .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else rim, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = GalleryIcons.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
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
