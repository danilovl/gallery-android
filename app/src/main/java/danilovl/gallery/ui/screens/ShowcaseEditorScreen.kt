package danilovl.gallery.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import danilovl.gallery.R
import danilovl.gallery.data.Photo
import danilovl.gallery.ui.components.PhotoSelection
import danilovl.gallery.ui.components.SectionedPhotoGrid
import danilovl.gallery.ui.components.SubGroup
import danilovl.gallery.ui.components.rememberSelectionJumper
import danilovl.gallery.ui.icons.GalleryIcons
import kotlinx.coroutines.launch

private val LongSetSaver = Saver<Set<Long>, LongArray>(
    save = { it.toLongArray() },
    restore = { it.toSet() }
)

/** Nullable variant: null means "not reviewing". */
private val ReviewSaver = Saver<Set<Long>?, LongArray>(
    save = { it?.toLongArray() },
    restore = { it.toSet() }
)

/** A section per day: a tap on its header picks the whole day. */
private val EditorSubGroup = SubGroup.DAY

/**
 * Picks the photos shown in view mode. Changes are kept only when the user taps "Done".
 *
 * @param library the whole library, newest first.
 */
@Composable
fun ShowcaseEditorScreen(
    library: List<Photo>,
    initialSelection: Set<Long>,
    onDone: (Set<Long>) -> Unit,
    onCancel: () -> Unit
) {
    var selected by rememberSaveable(stateSaver = LongSetSaver) { mutableStateOf(initialSelection) }
    // Ids of deleted (or no longer accessible) photos stay in the set but are not counted.
    val count = remember(library, selected) { library.count { it.id in selected } }

    // While reviewing, the grid shows the photos that were selected when review started:
    // deselected ones stay visible (unchecked), so a mistaken tap can be undone.
    var reviewIds by rememberSaveable(stateSaver = ReviewSaver) { mutableStateOf<Set<Long>?>(null) }
    val review = reviewIds
    val shown = remember(library, review) {
        if (review == null) library else library.filter { it.id in review }
    }

    val libraryGridState = rememberLazyGridState()
    val jumper = rememberSelectionJumper(libraryGridState, library, EditorSubGroup, selected)
    val scope = rememberCoroutineScope()

    BackHandler {
        if (reviewIds != null) reviewIds = null else onCancel()
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.showcase_cancel)) }
            Text(
                text = stringResource(R.string.showcase_select),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onDone(selected) }) { Text(stringResource(R.string.showcase_done)) }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.showcase_selected_count, count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                modifier = Modifier.weight(1f)
            )
            if (review == null) {
                TextButton(onClick = { reviewIds = selected }, enabled = count > 0) {
                    Text(stringResource(R.string.showcase_show_selected))
                }
            } else {
                TextButton(onClick = { reviewIds = null }) {
                    Text(stringResource(R.string.showcase_show_all))
                }
            }
            // Also drops ids of deleted photos that are still in the set.
            TextButton(onClick = { selected = emptySet() }, enabled = selected.isNotEmpty()) {
                Text(stringResource(R.string.showcase_clear))
            }
        }
        HorizontalDivider(thickness = 0.5.dp)

        Box(Modifier.weight(1f)) {
            val selection = PhotoSelection(selected) { selected = it }
            if (review == null) {
                SectionedPhotoGrid(
                    photos = shown,
                    emptyText = stringResource(R.string.empty_timeline),
                    subGroup = EditorSubGroup,
                    selection = selection,
                    gridState = libraryGridState
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (jumper.hasAbove) {
                        JumpButton(GalleryIcons.ArrowUp, R.string.showcase_previous_selected) {
                            scope.launch { jumper.jumpUp() }
                        }
                    }
                    if (jumper.hasBelow) {
                        JumpButton(GalleryIcons.ArrowDown, R.string.showcase_next_selected) {
                            scope.launch { jumper.jumpDown() }
                        }
                    }
                }
            } else {
                // Own scroll state, so "Show all" returns to the place the user left.
                key(review) {
                    SectionedPhotoGrid(
                        photos = shown,
                        emptyText = stringResource(R.string.showcase_none_selected),
                        subGroup = EditorSubGroup,
                        selection = selection
                    )
                }
            }
        }
    }
}

@Composable
private fun JumpButton(icon: ImageVector, @StringRes description: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(description),
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )
    }
}
