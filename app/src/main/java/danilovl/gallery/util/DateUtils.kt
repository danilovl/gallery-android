package danilovl.gallery.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.Month
import java.time.MonthDay
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object DateUtils {

    val weekdayOrder: List<DayOfWeek> = DayOfWeek.entries

    val monthOrder: List<Month> = Month.entries

    fun weekdayShort(day: DayOfWeek): String =
        displayName(TextStyle.SHORT_STANDALONE, TextStyle.SHORT, day::getDisplayName)

    fun weekdayFull(day: DayOfWeek): String =
        displayName(TextStyle.FULL_STANDALONE, TextStyle.FULL, day::getDisplayName)

    fun monthShort(month: Month): String =
        displayName(TextStyle.SHORT_STANDALONE, TextStyle.SHORT, month::getDisplayName)

    /** Nominative month name ("Январь"), suitable for headers and chips. */
    fun monthFull(month: Month): String =
        displayName(TextStyle.FULL_STANDALONE, TextStyle.FULL, month::getDisplayName)

    /** Day with month in the grammatically correct form ("15 января"). */
    fun formatDayMonth(day: MonthDay): String = formatters().dayMonth.format(day)

    fun formatDateTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        formatters().dateTime.format(Instant.ofEpochMilli(millis).atZone(zone))

    private fun locale(): Locale = Locale.getDefault()

    /**
     * Some platform versions return a number for standalone styles in certain locales;
     * fall back to the format style in that case.
     */
    private inline fun displayName(
        standalone: TextStyle,
        fallback: TextStyle,
        name: (TextStyle, Locale) -> String
    ): String {
        val locale = locale()
        val value = name(standalone, locale)
        val result = if (value.isEmpty() || value.all { it.isDigit() }) name(fallback, locale) else value
        return result.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }

    private class Formatters(val locale: Locale) {
        val dayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", locale)
        val dateTime: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", locale)
    }

    @Volatile
    private var cachedFormatters: Formatters? = null

    private fun formatters(): Formatters {
        val locale = locale()
        return cachedFormatters?.takeIf { it.locale == locale }
            ?: Formatters(locale).also { cachedFormatters = it }
    }
}
