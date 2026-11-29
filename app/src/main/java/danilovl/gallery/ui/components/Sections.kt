package danilovl.gallery.ui.components

import danilovl.gallery.data.Photo
import danilovl.gallery.util.DateUtils
import java.time.LocalDate
import java.time.MonthDay

enum class SubGroup { MONTH, DAY }

internal sealed interface Section {
    val label: String
    val key: Any

    data class Header(override val label: String, override val key: String) : Section

    data class Item(override val label: String, val photo: Photo) : Section {
        override val key: Any get() = photo.id
    }
}

/** [photos] must be sorted by date (newest first) so that every group is contiguous. */
internal fun buildSections(photos: List<Photo>, subGroup: SubGroup): List<Section> {
    val result = ArrayList<Section>(photos.size + photos.size / 8)
    var lastKey = Int.MIN_VALUE
    var label = ""
    for (photo in photos) {
        val date = photo.date
        val key = groupKey(date, subGroup)
        if (key != lastKey) {
            label = "${date.year} ${groupLabel(date, subGroup)}"
            result.add(Section.Header(label, "h$key"))
            lastKey = key
        }
        result.add(Section.Item(label, photo))
    }
    return result
}

private fun groupKey(date: LocalDate, subGroup: SubGroup): Int = when (subGroup) {
    SubGroup.MONTH -> date.year * 100 + date.monthValue
    SubGroup.DAY -> (date.year * 100 + date.monthValue) * 100 + date.dayOfMonth
}

private fun groupLabel(date: LocalDate, subGroup: SubGroup): String = when (subGroup) {
    SubGroup.MONTH -> DateUtils.monthFull(date.month)
    SubGroup.DAY -> DateUtils.formatDayMonth(MonthDay.from(date))
}
