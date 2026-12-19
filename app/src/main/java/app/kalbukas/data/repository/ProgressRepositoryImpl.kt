package app.kalbukas.data.repository

import androidx.room.withTransaction
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.entity.ActivityDayEntity
import app.kalbukas.data.db.entity.LessonProgressEntity
import app.kalbukas.data.db.entity.WalletTxEntity
import app.kalbukas.data.db.entity.XpEventEntity
import app.kalbukas.domain.engine.lesson.SessionMode
import app.kalbukas.domain.engine.lesson.SessionSummary
import app.kalbukas.domain.model.LessonProgress
import app.kalbukas.domain.model.LessonStatus
import app.kalbukas.domain.model.LocalCalendar
import app.kalbukas.domain.repository.ProgressRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

class ProgressRepositoryImpl
    @Inject
    constructor(
        private val db: KalbukasDatabase,
        private val clock: Clock,
    ) : ProgressRepository {
        private val lessonDao = db.lessonProgressDao()
        private val xpDao = db.xpDao()
        private val walletDao = db.walletDao()

        override fun observeLessonProgress(): Flow<Map<String, LessonProgress>> =
            lessonDao.observeAll().map { rows ->
                rows.associate { it.lessonId to LessonProgress(it.lessonId, it.completions, it.bestAccuracy) }
            }

        override suspend fun recordSession(
            lessonId: String?,
            summary: SessionSummary,
            at: Instant,
        ) {
            val date = LocalCalendar.localDate(at, clock.zone)
            val millis = at.toEpochMilli()
            val isLesson = summary.mode == SessionMode.LESSON && lessonId != null
            db.withTransaction {
                if (isLesson) {
                    val old = lessonDao.get(lessonId)
                    lessonDao.upsert(
                        LessonProgressEntity(
                            lessonId = lessonId,
                            status = LessonStatus.COMPLETED.name,
                            bestAccuracy = maxOf(old?.bestAccuracy ?: 0f, summary.accuracy),
                            completions = (old?.completions ?: 0) + 1,
                            lastCompletedAt = millis,
                        ),
                    )
                }
                if (summary.xp.total > 0) {
                    xpDao.insertEvent(
                        XpEventEntity(
                            amount = summary.xp.total,
                            source = if (isLesson) SOURCE_LESSON else SOURCE_MISTAKES,
                            multiplier = summary.xp.multiplier,
                            at = millis,
                            localDate = date.toString(),
                            weekId = LocalCalendar.weekId(date),
                        ),
                    )
                }
                if (summary.gintarai > 0) {
                    walletDao.insertTx(
                        WalletTxEntity(delta = summary.gintarai, reason = SOURCE_LESSON, refId = lessonId, at = millis),
                    )
                }
                val day = xpDao.getDay(date.toString()) ?: ActivityDayEntity(date.toString(), 0, 0, 0, false)
                xpDao.upsertDay(
                    day.copy(xp = day.xp + summary.xp.total, lessons = day.lessons + if (isLesson) 1 else 0),
                )
            }
        }

        private companion object {
            const val SOURCE_LESSON = "LESSON"
            const val SOURCE_MISTAKES = "MISTAKES"
        }
    }
