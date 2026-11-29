package danilovl.gallery.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import danilovl.gallery.R
import danilovl.gallery.data.Photo
import danilovl.gallery.ui.components.SectionedPhotoGrid
import danilovl.gallery.ui.components.SubGroup
import danilovl.gallery.util.DateUtils
import java.time.LocalDate
import java.time.Month

@Composable
fun MonthScreen(photosByMonth: Map<Month, List<Photo>>) {
    ChipFilterScreen(
        items = DateUtils.monthOrder,
        initialSelection = LocalDate.now().month,
        label = { DateUtils.monthShort(it) }
    ) { month ->
        SectionedPhotoGrid(
            photos = photosByMonth[month].orEmpty(),
            emptyText = stringResource(R.string.empty_month, DateUtils.monthFull(month)),
            subGroup = SubGroup.DAY
        )
    }
}
