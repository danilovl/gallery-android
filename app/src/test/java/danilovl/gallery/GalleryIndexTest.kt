package danilovl.gallery

import danilovl.gallery.data.GalleryIndex
import danilovl.gallery.data.Photo
import danilovl.gallery.ui.components.Section
import danilovl.gallery.ui.components.SubGroup
import danilovl.gallery.ui.components.buildSections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import java.time.MonthDay
import java.time.ZoneOffset

class GalleryIndexTest {

    private var nextId = 1L

    private fun photo(year: Int, month: Int, day: Int, hour: Int = 12): Photo {
        val dateTime = LocalDateTime.of(year, month, day, hour, 0)
        return Photo(
            id = nextId++,
            dateTaken = dateTime.toInstant(ZoneOffset.UTC).toEpochMilli(),
            date = dateTime.toLocalDate()
        )
    }

    @Test
    fun `build sorts newest first`() {
        val old = photo(2020, 1, 1)
        val new = photo(2024, 5, 5)
        val mid = photo(2022, 3, 3)
        assertEquals(listOf(new, mid, old), GalleryIndex.build(listOf(old, new, mid)).all)
    }

    @Test
    fun `groups by month, weekday and month-day`() {
        val a = photo(2023, 11, 28) // Tuesday
        val b = photo(2021, 11, 28) // Sunday
        val c = photo(2023, 1, 3)   // Tuesday
        val index = GalleryIndex.build(listOf(a, b, c))

        assertEquals(listOf(a, b), index.byMonth[Month.NOVEMBER])
        assertEquals(listOf(a, c), index.byDayOfWeek[DayOfWeek.TUESDAY])
        assertEquals(listOf(a, b), index.onThisDay(MonthDay.of(11, 28)))
        assertTrue(index.onThisDay(MonthDay.of(2, 29)).isEmpty())
    }

    @Test
    fun `sections have one header per group and unique keys`() {
        val photos = GalleryIndex.build(
            listOf(photo(2024, 5, 5, 10), photo(2024, 5, 5, 9), photo(2024, 5, 1), photo(2023, 5, 5))
        ).all

        val byMonth = buildSections(photos, SubGroup.MONTH)
        assertEquals(2, byMonth.count { it is Section.Header })

        val byDay = buildSections(photos, SubGroup.DAY)
        assertEquals(3, byDay.count { it is Section.Header })
        assertEquals(byDay.size, byDay.map { it.key }.toSet().size)
        assertEquals(photos, byDay.filterIsInstance<Section.Item>().map { it.photo })
    }

    @Test
    fun `item label matches its header`() {
        val photos = GalleryIndex.build(listOf(photo(2024, 5, 5), photo(2023, 1, 1))).all
        var header = ""
        for (s in buildSections(photos, SubGroup.MONTH)) {
            if (s is Section.Header) header = s.label else assertEquals(header, s.label)
        }
        assertTrue(LocalDate.of(2024, 5, 5).year.toString() in buildSections(photos, SubGroup.MONTH)[0].label)
    }
}
