package app.kalbukas.data.repository

import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.entity.ActivityDayEntity
import app.kalbukas.data.db.entity.XpEventEntity
import app.kalbukas.domain.model.LocalCalendar
import app.kalbukas.domain.model.XpSource
import java.time.Instant
import java.time.ZoneId

/** Writes XP events and the activity day. Call inside a transaction together with the change that earned it. */
internal class XpLedger(
    db: KalbukasDatabase,
) {
    private val xpDao = db.xpDao()

    suspend fun add(
        source: XpSource,
        amount: Int,
        multiplier: Double,
        at: Instant,
        zone: ZoneId,
        lessons: Int = 0,
        reviews: Int = 0,
    ) {
        val date = LocalCalendar.localDate(at, zone)
        if (amount > 0) {
            xpDao.insertEvent(
                XpEventEntity(
                    amount = amount,
                    source = source.name,
                    multiplier = multiplier,
                    at = at.toEpochMilli(),
                    localDate = date.toString(),
                    weekId = LocalCalendar.weekId(date),
                ),
            )
        }
        if (amount == 0 && lessons == 0 && reviews == 0) return
        val day = xpDao.getDay(date.toString()) ?: ActivityDayEntity(date.toString(), 0, 0, 0, false)
        xpDao.upsertDay(
            day.copy(xp = day.xp + amount, lessons = day.lessons + lessons, reviews = day.reviews + reviews),
        )
    }
}
