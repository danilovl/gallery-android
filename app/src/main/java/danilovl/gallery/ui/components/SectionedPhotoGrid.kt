package danilovl.gallery.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import danilovl.gallery.data.Photo

/** Discrete cell sizes (dp) the pinch gesture steps through. */
private val CELL_LEVELS = intArrayOf(72, 90, 110, 150, 220)
private const val DEFAULT_LEVEL = 2
private const val ZOOM_STEP = 1.3f
private const val THUMB_BUCKET_PX = 64

private val HeaderHeight = 40.dp
private val GridStartPadding = 4.dp
private val GridEndPadding = 24.dp

/** @param photos must be sorted newest first (as provided by GalleryIndex). */
@Composable
fun SectionedPhotoGrid(
    photos: List<Photo>,
    emptyText: String,
    subGroup: SubGroup = SubGroup.MONTH,
    modifier: Modifier = Modifier
) {
    if (photos.isEmpty()) {
        EmptyState(emptyText, modifier)
        return
    }

    val sections = remember(photos, subGroup) { buildSections(photos, subGroup) }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var level by rememberSaveable { mutableIntStateOf(DEFAULT_LEVEL) }

    val gridState = rememberLazyGridState()
    val density = LocalDensity.current
    val headerHeightPx = with(density) { HeaderHeight.toPx() }

    val stickyLabel by remember(sections) {
        derivedStateOf { sections.getOrNull(gridState.firstVisibleItemIndex)?.label }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    android.util.Log.d("GalleryDbg", "grid down consumed=${down.isConsumed}")
                    var accumulated = 1f
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } >= 2) {
                            accumulated *= event.calculateZoom()
                            if (accumulated > ZOOM_STEP) {
                                level = (level + 1).coerceAtMost(CELL_LEVELS.lastIndex)
                                accumulated = 1f
                            } else if (accumulated < 1f / ZOOM_STEP) {
                                level = (level - 1).coerceAtLeast(0)
                                accumulated = 1f
                            }
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        val contentWidth = maxWidth - GridStartPadding - GridEndPadding
        val columns = (contentWidth / CELL_LEVELS[level].dp).toInt().coerceAtLeast(1)
        val thumbnailPx = remember(contentWidth, columns, density) {
            val cellPx = with(density) { (contentWidth / columns).roundToPx() }
            ((cellPx + THUMB_BUCKET_PX - 1) / THUMB_BUCKET_PX) * THUMB_BUCKET_PX
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = GridStartPadding, end = GridEndPadding, bottom = 8.dp)
        ) {
            items(
                count = sections.size,
                key = { sections[it].key },
                contentType = { if (sections[it] is Section.Header) 0 else 1 },
                span = { if (sections[it] is Section.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) }
            ) { index ->
                when (val section = sections[index]) {
                    is Section.Header -> SubHeader(section.label)
                    is Section.Item -> PhotoCell(section.photo, thumbnailPx) {
                        android.util.Log.d("GalleryDbg", "cell click ${section.photo.id}")
                        selectedId = section.photo.id
                    }
                }
            }
        }

        stickyLabel?.let { label ->
            StickyHeaderOverlay(label) {
                stickyHeaderOffset(gridState.layoutInfo, sections, headerHeightPx)
            }
        }
    }

    selectedId?.let { id ->
        val index = remember(photos, id) { photos.indexOfFirst { it.id == id } }
        if (index < 0) {
            // Photo was deleted while the viewer was open (or before state restore).
            LaunchedEffect(id) { selectedId = null }
        } else {
            PhotoViewer(
                photos = photos,
                initialIndex = index,
                onPhotoChanged = { selectedId = it.id },
                onDismiss = { selectedId = null }
            )
        }
    }
}

/** Offset of the pinned header: follows the real header at the top and is pushed up by the next one. */
private fun stickyHeaderOffset(
    layoutInfo: LazyGridLayoutInfo,
    sections: List<Section>,
    headerHeightPx: Float
): Float {
    val visible = layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) return 0f
    val first = visible[0]
    val base = if (sections.getOrNull(first.index) is Section.Header) {
        first.offset.y.toFloat().coerceAtLeast(0f)
    } else {
        0f
    }
    for (i in 1 until visible.size) {
        val item = visible[i]
        if (sections.getOrNull(item.index) is Section.Header) {
            val y = item.offset.y.toFloat()
            return if (y < headerHeightPx) y - headerHeightPx else base
        }
    }
    return base
}

@Composable
private fun SubHeader(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

/** [offsetY] is read in the layer block, so scrolling only re-draws the header, never recomposes it. */
@Composable
private fun StickyHeaderOverlay(label: String, offsetY: () -> Float) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .height(HeaderHeight)
            .graphicsLayer { translationY = offsetY() }
    ) {
        Box(contentAlignment = Alignment.CenterStart) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                // Align with the in-grid headers, which are inset by the grid's start padding.
                modifier = Modifier.padding(start = 16.dp + GridStartPadding, end = 16.dp)
            )
        }
    }
}
