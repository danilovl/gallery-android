package danilovl.gallery.data

import androidx.compose.runtime.Immutable
import java.time.DayOfWeek
import java.time.Month
import java.time.MonthDay

/**
 * The photo library, sorted newest first and pre-grouped for every screen.
 * Built once per library change on a background thread; screens only do map lookups.
 */
@Immutable
class GalleryIndex private constructor(val all: List<Photo>) {

    val byMonth: Map<Month, List<Photo>> = all.groupBy { it.date.month }

    val byDayOfWeek: Map<DayOfWeek, List<Photo>> = all.groupBy { it.date.dayOfWeek }

    private val byMonthDay: Map<MonthDay, List<Photo>> = all.groupBy { MonthDay.from(it.date) }

    fun onThisDay(day: MonthDay): List<Photo> = byMonthDay[day].orEmpty()

    companion object {
        fun build(photos: List<Photo>): GalleryIndex =
            GalleryIndex(photos.sortedByDescending { it.dateTaken })
    }
}
