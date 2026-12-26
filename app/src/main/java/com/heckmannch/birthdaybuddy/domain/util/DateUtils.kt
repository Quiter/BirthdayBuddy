package com.heckmannch.birthdaybuddy.domain.util

import java.time.LocalDate
import java.time.Month
import java.time.Year
import java.time.temporal.ChronoUnit

/**
 * Sentinel year for contacts without a stored birth year in Android.
 * Must be a valid leap year (e.g., year 4) so February 29 can be represented as a
 * [LocalDate] without throwing an exception.
 */
const val NO_YEAR_MARKER = 4

/**
 * Projects this date onto [targetYear], adjusting February 29 to February 28
 * when [targetYear] is not a leap year.
 */
fun LocalDate.toYear(targetYear: Int): LocalDate {
    val isLeapDay = (this.month == Month.FEBRUARY) && (this.dayOfMonth == 29)
    return if (isLeapDay && !Year.isLeap(targetYear.toLong())) {
        LocalDate.of(targetYear, Month.FEBRUARY, 28)
    } else {
        this.withYear(targetYear)
    }
}

/**
 * Validates and normalizes raw birthday date components into a safe [LocalDate].
 *
 * Represents missing years with [NO_YEAR_MARKER] (a leap year so February 29 remains valid),
 * clamps [month] to `1..12`, and clamps [day] to the maximum valid day for that month and year.
 *
 * @param year Optional birth year, or `null` / [NO_YEAR_MARKER] when unknown.
 * @param month Birth month (`1..12`).
 * @param day Birth day (`1..31`).
 * @return Validated and adjusted [LocalDate] instance.
 */
fun sanitizeBirthdayDate(year: Int?, month: Int, day: Int): LocalDate {
    val targetYear = if (year != null && year > 0 && year != NO_YEAR_MARKER) year else NO_YEAR_MARKER
    val safeMonth = month.coerceIn(1, 12)
    val maxDays = Month.of(safeMonth).length(Year.isLeap(targetYear.toLong()))
    val safeDay = day.coerceIn(1, maxDays)
    return LocalDate.of(targetYear, safeMonth, safeDay)
}

/**
 * Returns `true` if this date contains a real year rather than [NO_YEAR_MARKER].
 */
val LocalDate.hasYear: Boolean get() = this.year != NO_YEAR_MARKER

/**
 * Returns `true` if the next occurrence of this date falls on [today].
 */
fun LocalDate.isBirthdayToday(today: LocalDate = LocalDate.now()): Boolean {
    return safeDaysUntilNext(today) == 0L
}

/**
 * Calculates the number of days from [today] until the next occurrence of this date.
 */
fun LocalDate.safeDaysUntilNext(today: LocalDate = LocalDate.now()): Long {
    return ChronoUnit.DAYS.between(today, toNextOccurrence(today))
}

/**
 * Calculates the age reached on the next occurrence of this date relative to [today].
 * Returns `null` when no birth year is known.
 */
fun LocalDate.safeNextAge(today: LocalDate = LocalDate.now()): Int? {
    if (!hasYear) return null
    return toNextOccurrence(today).year - this.year
}

/**
 * Returns the next occurrence of this date on or after [today], handling February 29
 * safely in non-leap years.
 */
fun LocalDate.toNextOccurrence(today: LocalDate): LocalDate {
    val next = this.toYear(today.year)
    return if (next.isBefore(today)) {
        this.toYear(today.year + 1)
    } else {
        next
    }
}
