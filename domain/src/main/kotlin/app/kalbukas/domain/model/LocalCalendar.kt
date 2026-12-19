package app.kalbukas.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.IsoFields

/** Local dates and ISO week ids as the database stores them (SPEC.md §4). */
object LocalCalendar {
    fun localDate(
        at: Instant,
        zone: ZoneId,
    ): LocalDate = at.atZone(zone).toLocalDate()

    /** ISO week id such as `2026-W51`; weeks start on Monday. */
    fun weekId(date: LocalDate): String {
        val year = date.get(IsoFields.WEEK_BASED_YEAR)
        val week = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        return "%d-W%02d".format(year, week)
    }
}
