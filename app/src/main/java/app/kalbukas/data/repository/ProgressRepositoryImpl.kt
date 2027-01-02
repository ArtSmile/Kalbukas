package app.kalbukas.data.repository

import androidx.room.withTransaction
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.entity.LessonProgressEntity
import app.kalbukas.data.db.entity.WalletTxEntity
import app.kalbukas.domain.engine.gamification.DomainEventBus
import app.kalbukas.domain.engine.lesson.SessionMode
import app.kalbukas.domain.engine.lesson.SessionSummary
import app.kalbukas.domain.model.DomainEvent
import app.kalbukas.domain.model.LessonProgress
import app.kalbukas.domain.model.LessonStatus
import app.kalbukas.domain.model.XpSource
import app.kalbukas.domain.repository.ProgressRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProgressRepositoryImpl
    @Inject
    constructor(
        private val db: KalbukasDatabase,
        private val clock: Clock,
        private val eventBus: DomainEventBus,
    ) : ProgressRepository {
        private val lessonDao = db.lessonProgressDao()
        private val walletDao = db.walletDao()
        private val ledger = XpLedger(db)

        override fun observeLessonProgress(): Flow<Map<String, LessonProgress>> =
            lessonDao.observeAll().map { rows ->
                rows.associate { it.lessonId to LessonProgress(it.lessonId, it.completions, it.bestAccuracy) }
            }

        override suspend fun recordSession(
            lessonId: String?,
            summary: SessionSummary,
            at: Instant,
        ) {
            val millis = at.toEpochMilli()
            val isLesson = summary.mode == SessionMode.LESSON && lessonId != null
            val source =
                when (summary.mode) {
                    SessionMode.LESSON -> XpSource.LESSON
                    SessionMode.MISTAKES -> XpSource.MISTAKES
                    SessionMode.DRILL -> XpSource.DRILL
                }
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
                if (summary.gintarai > 0) {
                    walletDao.insertTx(
                        WalletTxEntity(delta = summary.gintarai, reason = SOURCE_LESSON, refId = lessonId, at = millis),
                    )
                }
                ledger.add(
                    source,
                    summary.xp.total,
                    summary.xp.multiplier,
                    at,
                    clock.zone,
                    lessons = if (isLesson) 1 else 0,
                )
            }
            if (summary.xp.total > 0) {
                eventBus.publish(DomainEvent.XpGained(summary.xp.total, source, at))
            }
            when (summary.mode) {
                SessionMode.LESSON -> {
                    if (lessonId != null) {
                        eventBus.publish(
                            DomainEvent.LessonCompleted(
                                lessonId = lessonId,
                                perfect = summary.perfect,
                                maxCombo = summary.maxCombo,
                                shadowingCount = summary.shadowingCount,
                                at = at,
                            ),
                        )
                    }
                }

                SessionMode.MISTAKES -> {
                    if (summary.fixedExerciseIds.isNotEmpty()) {
                        eventBus.publish(DomainEvent.MistakesFixed(summary.fixedExerciseIds.size, at))
                    }
                }

                SessionMode.DRILL -> {
                    if (summary.firstTryCorrect > 0) {
                        eventBus.publish(DomainEvent.DrillAnswered(summary.firstTryCorrect, summary.maxCombo, at))
                    }
                }
            }
        }

        override suspend fun recordXp(
            source: XpSource,
            amount: Int,
            at: Instant,
            reviews: Int,
        ) {
            db.withTransaction { ledger.add(source, amount, 1.0, at, clock.zone, reviews = reviews) }
            if (amount > 0) eventBus.publish(DomainEvent.XpGained(amount, source, at))
            if (reviews > 0) eventBus.publish(DomainEvent.CardReviewed(reviews, at))
        }

        override suspend fun fastForwardToLesson(
            targetLessonId: String,
            at: Instant,
        ): List<String> {
            val units =
                db
                    .contentDao()
                    .observeUnits()
                    .first()
                    .filter { !it.standalone }
                    .sortedBy { it.order }
            val lessonsByUnit =
                db
                    .contentDao()
                    .observeLessons()
                    .first()
                    .groupBy { it.unitId }
            val orderedLessons = units.flatMap { u -> lessonsByUnit[u.id].orEmpty().sortedBy { it.sortOrder } }
            val targetIdx = orderedLessons.indexOfFirst { it.id == targetLessonId }
            if (targetIdx <= 0) return emptyList()
            val preceding = orderedLessons.subList(0, targetIdx)
            val millis = at.toEpochMilli()
            val newlyCompleted = mutableListOf<String>()
            db.withTransaction {
                val existingById =
                    lessonDao
                        .getByIds(preceding.map { it.id })
                        .associateBy { it.lessonId }
                val toInsert =
                    preceding.mapNotNull { item ->
                        val existing = existingById[item.id]
                        if (existing == null || existing.completions == 0) {
                            newlyCompleted += item.id
                            LessonProgressEntity(
                                lessonId = item.id,
                                status = LessonStatus.COMPLETED.name,
                                bestAccuracy = JUMP_NON_PERFECT_ACCURACY,
                                completions = 1,
                                lastCompletedAt = millis,
                            )
                        } else {
                            null
                        }
                    }
                if (toInsert.isNotEmpty()) {
                    lessonDao.upsertAll(toInsert)
                }
            }
            return newlyCompleted
        }

        private companion object {
            const val SOURCE_LESSON = "LESSON"
            const val JUMP_NON_PERFECT_ACCURACY = 0.8f
        }
    }
