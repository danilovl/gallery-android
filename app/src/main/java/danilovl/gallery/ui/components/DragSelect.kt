package danilovl.gallery.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.max
import kotlin.math.min

private val AutoScrollEdge = 64.dp
private val AutoScrollMaxSpeed = 24.dp // per frame

/**
 * Long-press a photo and slide the finger to select (or, if the first photo was already selected,
 * deselect) every photo between the first one and the one under the finger.
 * Near the top or bottom edge the grid scrolls by itself.
 */
internal class DragSelectState(private val gridState: LazyGridState) {

    var sections: List<Section> = emptyList()
    var selection: PhotoSelection? = null

    /** Finger position while a drag selection is running, null otherwise. */
    var pointer by mutableStateOf<Offset?>(null)
        private set

    private var anchor = -1
    private var last = -1
    private var base: Set<Long> = emptySet()
    private var selecting = true

    fun start(position: Offset): Boolean {
        val selection = selection ?: return false
        val index = itemAt(position) ?: return false
        val photo = (sections[index] as Section.Item).photo
        anchor = index
        last = -1
        base = selection.selected
        selecting = photo.id !in base
        pointer = position
        update(position)
        return true
    }

    fun move(position: Offset) {
        pointer = position
        update(position)
    }

    /** Re-applies the range after auto-scroll moved other items under the finger. */
    fun refresh() {
        pointer?.let(::update)
    }

    fun end() {
        pointer = null
        anchor = -1
    }

    private fun update(position: Offset) {
        val selection = selection ?: return
        if (anchor < 0) return
        val index = itemAt(position) ?: return
        if (index == last) return
        last = index
        val range = HashSet<Long>()
        for (i in min(anchor, index)..max(anchor, index)) {
            (sections.getOrNull(i) as? Section.Item)?.let { range.add(it.photo.id) }
        }
        selection.onChange(if (selecting) base + range else base - range)
    }

    /** Index of the photo cell under [position] (grid coordinates), ignoring headers and gaps. */
    private fun itemAt(position: Offset): Int? =
        gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
            sections.getOrNull(item.index) is Section.Item &&
                position.x >= item.offset.x && position.x < item.offset.x + item.size.width &&
                position.y >= item.offset.y && position.y < item.offset.y + item.size.height
        }?.index
}

@Composable
internal fun rememberDragSelectState(
    gridState: LazyGridState,
    sections: List<Section>,
    selection: PhotoSelection?
): DragSelectState {
    val state = remember(gridState) { DragSelectState(gridState) }
    SideEffect {
        state.sections = sections
        state.selection = selection
    }

    val density = LocalDensity.current
    LaunchedEffect(state) {
        val edge = with(density) { AutoScrollEdge.toPx() }
        val maxSpeed = with(density) { AutoScrollMaxSpeed.toPx() }
        snapshotFlow { state.pointer != null }.collectLatest { active ->
            while (active) {
                withFrameNanos { }
                val p = state.pointer ?: break
                val height = gridState.layoutInfo.viewportSize.height
                val delta = when {
                    p.y < edge -> -maxSpeed * ((edge - p.y) / edge).coerceAtMost(1f)
                    p.y > height - edge -> maxSpeed * ((p.y - (height - edge)) / edge).coerceAtMost(1f)
                    else -> 0f
                }
                if (delta != 0f && gridState.scrollBy(delta) != 0f) state.refresh()
            }
        }
    }
    return state
}

/**
 * Runs in the Initial pass: until the long press nothing is consumed, so taps and scrolling work as
 * usual; after it every event is consumed, so the grid doesn't scroll and the cell doesn't get a click.
 */
internal fun Modifier.dragSelect(state: DragSelectState, enabled: Boolean, haptics: HapticFeedback): Modifier =
    if (!enabled) this else pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // Released, moved (scrolling), or a second finger (pinch) before the timeout: not a long press.
            var cancelled = false
            withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (!cancelled) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    cancelled = change == null || !change.pressed || change.isConsumed ||
                        event.changes.size > 1 ||
                        (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                }
            }
            if (cancelled) return@awaitEachGesture
            if (!state.start(down.position)) return@awaitEachGesture

            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    event.changes.forEach { it.consume() }
                    if (!change.pressed) break
                    state.move(change.position)
                }
            } finally {
                state.end()
            }
        }
    }
