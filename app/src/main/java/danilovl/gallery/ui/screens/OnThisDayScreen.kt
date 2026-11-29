package danilovl.gallery.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import danilovl.gallery.R
import danilovl.gallery.data.GalleryIndex
import danilovl.gallery.ui.components.SectionedPhotoGrid
import danilovl.gallery.ui.components.SubGroup
import danilovl.gallery.util.DateUtils
import java.time.MonthDay

@Composable
fun OnThisDayScreen(index: GalleryIndex) {
    // Refreshed on resume so the screen follows the date after midnight.
    var today by remember { mutableStateOf(MonthDay.now()) }
    LifecycleResumeEffect(Unit) {
        today = MonthDay.now()
        onPauseOrDispose { }
    }

    SectionedPhotoGrid(
        photos = index.onThisDay(today),
        emptyText = stringResource(R.string.empty_on_this_day, DateUtils.formatDayMonth(today)),
        subGroup = SubGroup.DAY
    )
}
