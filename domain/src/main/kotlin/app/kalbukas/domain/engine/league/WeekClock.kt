package app.kalbukas.domain.engine.league

import app.kalbukas.domain.model.LocalCalendar
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * ISO-week calendar helpers for leagues (SPEC.md §5.4):
 * weeks start on Monday 00:00:00.000 and end on Sunday 23:59:59.999 in the local [ZoneId].
 */
object WeekClock {
    const val HOURS_IN_DAY = 24
    const val DAYS_IN_WEEK = 7
    const val HOURS_IN_WEEK = HOURS_IN_DAY * DAYS_IN_WEEK

    fun weekId(
        instant: Instant,
        zone: ZoneId,
    ): String = LocalCalendar.weekId(LocalCalendar.localDate(instant, zone))

    fun weekStartDate(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun weekStart(
        instant: Instant,
        zone: ZoneId,
    ): Instant = weekStartDate(LocalCalendar.localDate(instant, zone)).atStartOfDay(zone).toInstant()

    /** Inclusive end of the ISO week (Sunday 23:59:59.999). */
    fun weekEnd(
        instant: Instant,
        zone: ZoneId,
    ): Instant =
        weekStartDate(LocalCalendar.localDate(instant, zone))
            .plusDays(6)
            .atTime(LocalTime.of(23, 59, 59, 999_000_000))
            .atZone(zone)
            .toInstant()

    /** Hour index `[0, 167]` from the start of the week containing [instant]. */
    fun hourIndexInWeek(
        instant: Instant,
        weekStart: Instant,
    ): Int {
        val hours = Duration.between(weekStart, instant).toHours()
        return hours.coerceIn(0L, (HOURS_IN_WEEK - 1).toLong()).toInt()
    }

    /** Instant marking the start of hour [hourIndex] inside the week starting at [weekStart]. */
    fun hourStart(
        weekStart: Instant,
        hourIndex: Int,
        zone: ZoneId,
    ): Instant {
        val monday = LocalCalendar.localDate(weekStart, zone)
        val day = monday.plusDays((hourIndex / HOURS_IN_DAY).toLong())
        return day.atTime(hourIndex % HOURS_IN_DAY, 0).atZone(zone).toInstant()
    }

    /** Elapsed whole days (at least 1) inside the week for pace calculation. */
    fun elapsedDaysInWeek(
        now: Instant,
        weekStart: Instant,
    ): Double {
        val seconds = Duration.between(weekStart, now).seconds.coerceAtLeast(3600L)
        return (seconds / 86_400.0).coerceAtLeast(1.0)
    }

    fun isSameWeek(
        a: Instant,
        b: Instant,
        zone: ZoneId,
    ): Boolean = weekId(a, zone) == weekId(b, zone)
}
