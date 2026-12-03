package moe.kirakira.feature.settings.profile

import android.icu.text.DateFormat
import android.icu.util.Calendar
import android.icu.util.ChineseCalendar
import android.icu.util.TimeZone
import android.icu.util.ULocale
import java.text.CharacterIterator
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

internal const val MIN_BIRTHDAY_YEAR = 1870
internal val MIN_GREGORIAN_BIRTHDAY: LocalDate = LocalDate.of(MIN_BIRTHDAY_YEAR, 1, 1)

internal enum class BirthdayCalendar {
    GREGORIAN,
    CHINESE,
}

internal data class ProfileBirthday(
    val date: LocalDate,
    val calendar: BirthdayCalendar,
)

internal data class LunarDate(
    val relatedYear: Int,
    val month: Int,
    val isLeapMonth: Boolean,
    val dayOfMonth: Int,
)

internal data class LunarMonthInfo(
    val relatedYear: Int,
    val month: Int,
    val isLeapMonth: Boolean,
    val startDate: LocalDate,
    val dayCount: Int,
) {
    val endDate: LocalDate get() = startDate.plusDays((dayCount - 1).toLong())
}

internal fun LocalDate.toUtcStartOfDayMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun utcMillisToLocalDate(utcMillis: Long): LocalDate =
    Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()

internal fun clampBirthdayDate(date: LocalDate, min: LocalDate, max: LocalDate): LocalDate = when {
    date < min -> min
    date > max -> max
    else -> date
}

private val RFC_9557_DATE_PATTERN = Regex("""^(\d{4}-\d{2}-\d{2})((?:\[[^\]]*\])*)$""")
private val CALENDAR_ANNOTATION_PATTERN = Regex("""\[!?u-ca=([^\]]+)\]""", RegexOption.IGNORE_CASE)

/** Parses RFC 9557 / Temporal PlainDate strings such as `2000-02-05` or `2000-02-05[u-ca=chinese]`. */
internal fun parseProfileBirthday(raw: String): ProfileBirthday? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val match = RFC_9557_DATE_PATTERN.matchEntire(trimmed) ?: return null
    val date = runCatching { LocalDate.parse(match.groupValues[1]) }.getOrNull() ?: return null
    val annotations = match.groupValues[2]
    val calendarId = CALENDAR_ANNOTATION_PATTERN.findAll(annotations)
        .lastOrNull()
        ?.groupValues
        ?.get(1)
        ?.lowercase(Locale.ROOT)
    val calendar = if (calendarId == "chinese") BirthdayCalendar.CHINESE else BirthdayCalendar.GREGORIAN
    return ProfileBirthday(date = date, calendar = calendar)
}

/**
 * Formats a selected birthday into the Cerasus-compatible wire value.
 * Preserves an equivalent annotation (e.g. `[u-ca=gregory]` or `[!u-ca=chinese]`) if unchanged.
 */
internal fun formatProfileBirthdayWire(
    date: LocalDate,
    calendar: BirthdayCalendar,
    originalRaw: String,
): String {
    val parsedOriginal = parseProfileBirthday(originalRaw)
    if (parsedOriginal?.calendar == calendar && parsedOriginal.date == date) {
        return originalRaw
    }
    return when (calendar) {
        BirthdayCalendar.CHINESE -> "$date[u-ca=chinese]"
        BirthdayCalendar.GREGORIAN -> date.toString()
    }
}

/** Platform ICU Chinese lunisolar calendar utilities using GMT+0 noon timestamps for timezone stability. */
internal object ChineseLunarCalendar {
    // ICU 75+ aligns ChineseCalendar EXTENDED_YEAR with the related Gregorian year (offset 0),
    // while older Android ICU versions count from 2637 BCE (offset 2637).
    private val extendedYearOffset: Int by lazy {
        val cal = newCalendar().apply {
            timeInMillis = LocalDate.of(2000, 6, 15).toUtcNoonMillis()
        }
        cal.get(Calendar.EXTENDED_YEAR) - 2000
    }
    private val yearMonthsCache = ConcurrentHashMap<Int, List<LunarMonthInfo>>()

    val minLunarDate: LocalDate by lazy {
        monthsInYear(MIN_BIRTHDAY_YEAR).first().startDate
    }

    fun fromGregorian(date: LocalDate): LunarDate {
        val cal = newCalendar().apply { timeInMillis = date.toUtcNoonMillis() }
        return LunarDate(
            relatedYear = cal.get(Calendar.EXTENDED_YEAR) - extendedYearOffset,
            month = cal.get(Calendar.MONTH) + 1,
            isLeapMonth = cal.get(ChineseCalendar.IS_LEAP_MONTH) == 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun monthsInYear(relatedYear: Int): List<LunarMonthInfo> =
        yearMonthsCache.getOrPut(relatedYear) { computeMonthsInYear(relatedYear) }

    fun monthContaining(date: LocalDate): LunarMonthInfo {
        val lunar = fromGregorian(date)
        return monthsInYear(lunar.relatedYear).first {
            it.month == lunar.month && it.isLeapMonth == lunar.isLeapMonth
        }
    }

    fun previousMonth(current: LunarMonthInfo): LunarMonthInfo {
        val yearMonths = monthsInYear(current.relatedYear)
        val index = yearMonths.indexOf(current)
        return if (index > 0) {
            yearMonths[index - 1]
        } else {
            monthsInYear(current.relatedYear - 1).last()
        }
    }

    fun nextMonth(current: LunarMonthInfo): LunarMonthInfo {
        val yearMonths = monthsInYear(current.relatedYear)
        val index = yearMonths.indexOf(current)
        return if (index >= 0 && index < yearMonths.lastIndex) {
            yearMonths[index + 1]
        } else {
            monthsInYear(current.relatedYear + 1).first()
        }
    }

    fun firstDayOfWeek(locale: Locale): DayOfWeek {
        val cal = Calendar.getInstance(ULocale.forLocale(locale))
        return when (cal.firstDayOfWeek) {
            Calendar.MONDAY -> DayOfWeek.MONDAY
            Calendar.TUESDAY -> DayOfWeek.TUESDAY
            Calendar.WEDNESDAY -> DayOfWeek.WEDNESDAY
            Calendar.THURSDAY -> DayOfWeek.THURSDAY
            Calendar.FRIDAY -> DayOfWeek.FRIDAY
            Calendar.SATURDAY -> DayOfWeek.SATURDAY
            else -> DayOfWeek.SUNDAY
        }
    }

    fun formatDate(date: LocalDate, locale: Locale): String {
        val cal = newCalendar()
        val format = DateFormat.getDateInstance(cal, DateFormat.MEDIUM, chineseULocale(locale)).configureGmt()
        return format.format(Date(date.toUtcNoonMillis()))
    }

    fun formatYearMonth(month: LunarMonthInfo, locale: Locale): String {
        val cal = newCalendar()
        val format = DateFormat.getInstanceForSkeleton(cal, "yMMMM", chineseULocale(locale)).configureGmt()
        return format.format(Date(month.startDate.toUtcNoonMillis()))
    }

    fun formatMonthDayCells(month: LunarMonthInfo, locale: Locale): List<String> {
        val cal = newCalendar()
        val uLocale = chineseULocale(locale)
        val mediumFormat = DateFormat.getDateInstance(cal, DateFormat.MEDIUM, uLocale).configureGmt()
        val fallbackFormat = DateFormat.getInstanceForSkeleton(cal, "d", uLocale).configureGmt()
        return List(month.dayCount) { offset ->
            val date = Date(month.startDate.plusDays(offset.toLong()).toUtcNoonMillis())
            extractDayOfMonthField(mediumFormat, date) ?: fallbackFormat.format(date)
        }
    }

    fun formatMonthDayDescriptions(month: LunarMonthInfo, locale: Locale): List<String> {
        val cal = newCalendar()
        val format = DateFormat.getDateInstance(cal, DateFormat.FULL, chineseULocale(locale)).configureGmt()
        return List(month.dayCount) { offset ->
            format.format(Date(month.startDate.plusDays(offset.toLong()).toUtcNoonMillis()))
        }
    }

    fun formatYearMonthLabels(months: List<LunarMonthInfo>, locale: Locale): List<String> {
        val cal = newCalendar()
        val format = DateFormat.getInstanceForSkeleton(cal, "MMMM", chineseULocale(locale)).configureGmt()
        return months.map { month ->
            format.format(Date(month.startDate.toUtcNoonMillis()))
        }
    }

    private fun computeMonthsInYear(relatedYear: Int): List<LunarMonthInfo> {
        val cal = newCalendar()
        var cursor = findChineseNewYear(relatedYear, cal)
        val months = ArrayList<LunarMonthInfo>(13)
        repeat(14) {
            cal.timeInMillis = cursor.toUtcNoonMillis()
            if (cal.get(Calendar.EXTENDED_YEAR) - extendedYearOffset != relatedYear) return months
            val month = cal.get(Calendar.MONTH) + 1
            val isLeap = cal.get(ChineseCalendar.IS_LEAP_MONTH) == 1
            val day29 = cursor.plusDays(29)
            cal.timeInMillis = day29.toUtcNoonMillis()
            val dayCount = if (cal.get(Calendar.DAY_OF_MONTH) == 1) 29 else 30
            val nextStart = if (dayCount == 29) day29 else cursor.plusDays(30)
            months.add(
                LunarMonthInfo(
                    relatedYear = relatedYear,
                    month = month,
                    isLeapMonth = isLeap,
                    startDate = cursor,
                    dayCount = dayCount,
                ),
            )
            cursor = nextStart
        }
        return months
    }

    private fun findChineseNewYear(relatedYear: Int, cal: ChineseCalendar): LocalDate {
        var cursor = LocalDate.of(relatedYear, 2, 1)
        repeat(60) {
            cal.timeInMillis = cursor.toUtcNoonMillis()
            val currentRelatedYear = cal.get(Calendar.EXTENDED_YEAR) - extendedYearOffset
            val month = cal.get(Calendar.MONTH)
            val isLeap = cal.get(ChineseCalendar.IS_LEAP_MONTH) == 1
            val day = cal.get(Calendar.DAY_OF_MONTH)
            if (currentRelatedYear == relatedYear && month == 0 && !isLeap && day == 1) {
                return cursor
            }
            cursor = when {
                currentRelatedYear < relatedYear -> {
                    val yearsBehind = relatedYear - currentRelatedYear
                    cursor.plusDays(if (yearsBehind > 1) yearsBehind * 354L else 1L)
                }
                currentRelatedYear > relatedYear -> {
                    val yearsAhead = currentRelatedYear - relatedYear
                    cursor.minusDays(if (yearsAhead > 1) yearsAhead * 354L else 1L)
                }
                month > 0 || isLeap -> cursor.minusDays(day.toLong())
                else -> cursor.minusDays((day - 1).toLong())
            }
        }
        error("Could not locate Chinese New Year for relatedYear=$relatedYear")
    }

    private fun extractDayOfMonthField(format: DateFormat, date: Date): String? {
        val iterator = format.formatToCharacterIterator(date)
        val result = StringBuilder()
        var ch = iterator.first()
        while (ch != CharacterIterator.DONE) {
            if (iterator.getAttribute(DateFormat.Field.DAY_OF_MONTH) != null) {
                result.append(ch)
            }
            ch = iterator.next()
        }
        return result.toString().trim().takeIf { it.isNotEmpty() }
    }

    private fun newCalendar(): ChineseCalendar = ChineseCalendar().apply {
        timeZone = TimeZone.GMT_ZONE
    }

    private fun chineseULocale(locale: Locale): ULocale = ULocale.Builder()
        .setLocale(ULocale.forLocale(locale))
        .setUnicodeLocaleKeyword("ca", "chinese")
        .build()

    private fun DateFormat.configureGmt(): DateFormat = apply {
        timeZone = TimeZone.GMT_ZONE
    }

    private fun LocalDate.toUtcNoonMillis(): Long =
        atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
}
