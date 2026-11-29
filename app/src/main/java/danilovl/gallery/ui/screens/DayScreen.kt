package danilovl.gallery.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import danilovl.gallery.R
import danilovl.gallery.data.Photo
import danilovl.gallery.ui.components.SectionedPhotoGrid
import danilovl.gallery.util.DateUtils
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun DayScreen(photosByDay: Map<DayOfWeek, List<Photo>>) {
    ChipFilterScreen(
        items = DateUtils.weekdayOrder,
        initialSelection = LocalDate.now().dayOfWeek,
        label = { DateUtils.weekdayShort(it) }
    ) { day ->
        SectionedPhotoGrid(
            photos = photosByDay[day].orEmpty(),
            emptyText = stringResource(R.string.empty_day, DateUtils.weekdayFull(day))
        )
    }
}
