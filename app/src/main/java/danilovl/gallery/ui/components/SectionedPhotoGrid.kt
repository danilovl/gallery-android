package danilovl.gallery.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import danilovl.gallery.data.Photo
import kotlin.math.max
import kotlin.math.min

/** Discrete cell sizes (dp) the pinch gesture steps through. */
private val CELL_LEVELS = intArrayOf(72, 90, 110, 150, 220)
private const val DEFAULT_LEVEL = 2
private const val ZOOM_STEP = 1.3f
private const val THUMB_BUCKET_PX = 64

private val HeaderHeight = 40.dp
private val GridStartPadding = 4.dp
private val GridEndPadding = 24.dp

/**
 * Turns the grid into a picker: taps toggle photos instead of opening the viewer,
 * a tap on a header toggles its whole group, long press + slide selects a range.
 */
@Immutable
class PhotoSelection(
    val selected: Set<Long>,
    val onChange: (Set<Long>) -> Unit
) {
    /** Selects all of [photos], or deselects them if they are all selected already. */
    fun toggle(photos: List<Photo>) {
        val ids = photos.mapTo(HashSet()) { it.id }
        onChange(if (selected.containsAll(ids)) selected - ids else selected + ids)
    }
}

/** @param photos must be sorted newest first (as provided by GalleryIndex). */
@Composable
fun SectionedPhotoGrid(
    photos: List<Photo>,
    emptyText: String,
    modifier: Modifier = Modifier,
    subGroup: SubGroup = SubGroup.MONTH,
    selection: PhotoSelection? = null,
    gridState: LazyGridState = rememberLazyGridState()
) {
    if (photos.isEmpty()) {
        EmptyState(emptyText, modifier)
        return
    }

    val sections = remember(photos, subGroup) { buildSections(photos, subGroup) }
    val groups = remember(sections, selection != null) {
        if (selection != null) groupPhotos(sections) else emptyMap()
    }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var level by rememberSaveable { mutableIntStateOf(DEFAULT_LEVEL) }

    val dragSelect = rememberDragSelectState(gridState, sections, selection)
    val haptics = LocalHapticFeedback.current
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
            modifier = Modifier
                .fillMaxSize()
                .dragSelect(dragSelect, enabled = selection != null, haptics = haptics),
            contentPadding = PaddingValues(start = GridStartPadding, end = GridEndPadding, bottom = 8.dp)
        ) {
            items(
                count = sections.size,
                key = { sections[it].key },
                contentType = { if (sections[it] is Section.Header) 0 else 1 },
                span = { if (sections[it] is Section.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) }
            ) { index ->
                when (val section = sections[index]) {
                    is Section.Header -> SubHeader(
                        label = section.label,
                        checked = selection?.let { groups[section.label].allIn(it.selected) },
                        onClick = selection?.let { s -> { s.toggle(groups[section.label].orEmpty()) } }
                    )

                    is Section.Item -> PhotoCell(
                        photo = section.photo,
                        thumbnailPx = thumbnailPx,
                        selected = selection?.let { section.photo.id in it.selected }
                    ) {
                        if (selection != null) {
                            selection.toggle(listOf(section.photo))
                        } else {
                            android.util.Log.d("GalleryDbg", "cell click ${section.photo.id}")
                            selectedId = section.photo.id
                        }
                    }
                }
            }
        }

        stickyLabel?.let { label ->
            StickyHeaderOverlay(
                label = label,
                checked = selection?.let { groups[label].allIn(it.selected) },
                onClick = selection?.let { s -> { s.toggle(groups[label].orEmpty()) } }
            ) {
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

/**
 * Knows whether selected photos lie above or below what the grid currently shows, and scrolls to
 * the nearest one. Create with [rememberSelectionJumper].
 */
@Stable
class SelectionJumper internal constructor(
    private val gridState: LazyGridState,
    private val headerHeightPx: Float
) {
    /** Grid item indices of the selected photos, ascending. */
    internal var selectedIndices by mutableStateOf(IntArray(0))

    /** Items whose center is on screen and not hidden by the pinned header. */
    private val visibleRange by derivedStateOf {
        val info = gridState.layoutInfo
        var first = Int.MAX_VALUE
        var last = -1
        for (item in info.visibleItemsInfo) {
            val center = item.offset.y + item.size.height / 2
            if (center >= headerHeightPx && center <= info.viewportSize.height) {
                first = min(first, item.index)
                last = max(last, item.index)
            }
        }
        if (last < 0) null else first..last
    }

    val hasAbove: Boolean by derivedStateOf {
        val range = visibleRange
        range != null && selectedIndices.isNotEmpty() && selectedIndices.first() < range.first
    }

    val hasBelow: Boolean by derivedStateOf {
        val range = visibleRange
        range != null && selectedIndices.isNotEmpty() && selectedIndices.last() > range.last
    }

    suspend fun jumpUp() {
        val range = visibleRange ?: return
        selectedIndices.lastOrNull { it < range.first }?.let { scrollTo(it) }
    }

    suspend fun jumpDown() {
        val range = visibleRange ?: return
        selectedIndices.firstOrNull { it > range.last }?.let { scrollTo(it) }
    }

    private suspend fun scrollTo(index: Int) {
        gridState.scrollToItem(index)
        // Keep the photo below the pinned header instead of under it.
        gridState.scrollBy(-headerHeightPx)
    }
}

/** [photos] and [subGroup] must be the ones the grid driven by [gridState] shows. */
@Composable
fun rememberSelectionJumper(
    gridState: LazyGridState,
    photos: List<Photo>,
    subGroup: SubGroup,
    selected: Set<Long>
): SelectionJumper {
    val density = LocalDensity.current
    val jumper = remember(gridState, density) {
        SelectionJumper(gridState, with(density) { HeaderHeight.toPx() })
    }
    // Built once per library; then each selection change costs O(selected), which matters while drag-selecting.
    val indexOfPhoto = remember(photos, subGroup) {
        val sections = buildSections(photos, subGroup)
        HashMap<Long, Int>(photos.size * 2).apply {
            sections.forEachIndexed { index, section -> if (section is Section.Item) put(section.photo.id, index) }
        }
    }
    val indices = remember(indexOfPhoto, selected) {
        selected.mapNotNull { indexOfPhoto[it] }.toIntArray().apply { sort() }
    }
    SideEffect { jumper.selectedIndices = indices }
    return jumper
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

/** Photos of every group, keyed by the group label (labels are unique per group). */
private fun groupPhotos(sections: List<Section>): Map<String, List<Photo>> {
    val result = LinkedHashMap<String, MutableList<Photo>>()
    for (section in sections) {
        if (section is Section.Item) result.getOrPut(section.label) { ArrayList() }.add(section.photo)
    }
    return result
}

private fun List<Photo>?.allIn(ids: Set<Long>): Boolean =
    !isNullOrEmpty() && all { it.id in ids }

/**
 * @param checked null outside of selection mode; otherwise whether the whole group is picked.
 */
@Composable
private fun SubHeader(label: String, checked: Boolean? = null, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        if (checked != null) SelectionMark(selected = checked, onImage = false)
    }
}

/** [offsetY] is read in the layer block, so scrolling only re-draws the header, never recomposes it. */
@Composable
private fun StickyHeaderOverlay(
    label: String,
    checked: Boolean?,
    onClick: (() -> Unit)?,
    offsetY: () -> Float
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .height(HeaderHeight)
            .graphicsLayer { translationY = offsetY() }
    ) {
        Box(contentAlignment = Alignment.CenterStart) {
            // Align with the in-grid headers, which are inset by the grid's start padding.
            Box(Modifier.padding(start = GridStartPadding, end = GridEndPadding)) {
                SubHeader(label, checked, onClick)
            }
        }
    }
}
