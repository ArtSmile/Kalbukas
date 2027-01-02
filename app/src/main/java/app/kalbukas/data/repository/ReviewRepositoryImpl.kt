package app.kalbukas.data.repository

import androidx.room.withTransaction
import app.kalbukas.data.content.ContentJson
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.entity.FsrsCardEntity
import app.kalbukas.data.db.entity.FsrsReviewLogEntity
import app.kalbukas.data.db.entity.VocabItemEntity
import app.kalbukas.domain.engine.fsrs.CardState
import app.kalbukas.domain.engine.fsrs.FsrsCard
import app.kalbukas.domain.engine.fsrs.ReviewLog
import app.kalbukas.domain.engine.fsrs.ReviewSession
import app.kalbukas.domain.model.DeckStats
import app.kalbukas.domain.model.LocalCalendar
import app.kalbukas.domain.model.NewCard
import app.kalbukas.domain.model.ReviewCard
import app.kalbukas.domain.repository.ReviewRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReviewRepositoryImpl
    @Inject
    constructor(
        private val db: KalbukasDatabase,
        private val clock: Clock,
    ) : ReviewRepository {
        private val fsrsDao = db.fsrsDao()
        private val contentDao = db.contentDao()

        override fun observeDeckIds(): Flow<Set<String>> = fsrsDao.observeCardIds().map { it.toSet() }

        override suspend fun stats(now: Instant): DeckStats {
            val millis = now.toEpochMilli()
            return DeckStats(
                due = fsrsDao.countDueSeen(millis),
                newAvailable = minOf(fsrsDao.countNew(), newLeftToday(now)),
                total = fsrsDao.countCards(),
            )
        }

        override suspend fun sessionCards(now: Instant): List<ReviewCard> {
            val limit = DeckRules.SESSION_LIMIT
            val due = fsrsDao.getDueSeenCards(now.toEpochMilli(), limit)
            val fresh = fsrsDao.getNewCards(minOf(newLeftToday(now), limit))
            val entities = (due + fresh).associateBy { it.id }
            val ordered = ReviewSession.order(due.map { it.toFsrs() }, fresh.map { it.toFsrs() }, limit)
            val vocab =
                contentDao
                    .getVocabByIds(entities.values.mapNotNull { it.vocabId })
                    .associateBy { it.id }
            return ordered.mapNotNull { card ->
                val entity = entities.getValue(card.id)
                entity.toReviewCard(card, entity.vocabId?.let(vocab::get))
            }
        }

        override suspend fun saveReview(
            card: FsrsCard,
            log: ReviewLog,
            durationMs: Long,
        ) {
            db.withTransaction {
                val old = fsrsDao.getCard(card.id) ?: return@withTransaction
                fsrsDao.upsertCard(
                    old.copy(
                        state = card.state.name,
                        due = card.due.toEpochMilli(),
                        stability = card.stability ?: 0.0,
                        difficulty = card.difficulty ?: 0.0,
                        elapsedDays = card.elapsedDays,
                        scheduledDays = card.scheduledDays,
                        reps = card.reps,
                        lapses = card.lapses,
                        step = card.step,
                        lastReview = card.lastReview?.toEpochMilli(),
                    ),
                )
                fsrsDao.insertLog(
                    FsrsReviewLogEntity(
                        cardId = log.cardId,
                        rating = log.rating.value,
                        state = log.stateBefore.name,
                        due = log.due.toEpochMilli(),
                        stability = log.stability,
                        difficulty = log.difficulty,
                        elapsedDays = log.elapsedDays,
                        reviewedAt = log.reviewedAt.toEpochMilli(),
                        durationMs = durationMs,
                    ),
                )
            }
        }

        override suspend fun addCards(
            cards: List<NewCard>,
            at: Instant,
        ): Int {
            if (cards.isEmpty()) return 0
            val millis = at.toEpochMilli()
            val rows =
                cards.map {
                    FsrsCardEntity(
                        id = it.id,
                        vocabId = it.vocabId,
                        userLemma = it.userLemma,
                        contextLt = it.contextLt,
                        contextRu = it.contextRu,
                        highlight = ContentJson.encodeToString(it.highlight),
                        state = CardState.NEW.name,
                        due = millis,
                        stability = 0.0,
                        difficulty = 0.0,
                        elapsedDays = 0,
                        scheduledDays = 0,
                        reps = 0,
                        lapses = 0,
                        step = 0,
                        lastReview = null,
                        createdAt = millis,
                        userRu = it.userRu,
                    )
                }
            return fsrsDao.insertCardsIfAbsent(rows).count { it != -1L }
        }

        override suspend fun addLessonVocab(
            lessonId: String,
            at: Instant,
        ): Int {
            val lesson = contentDao.getLesson(lessonId) ?: return 0
            if (contentDao.getUnit(lesson.unitId)?.standalone == true) return 0
            val ids: List<String> = ContentJson.decodeFromString(lesson.newVocabJson)
            val byId = contentDao.getVocabByIds(ids).associateBy { it.id }
            return addCards(ids.mapNotNull { byId[it]?.toNewCard() }, at)
        }

        override suspend fun resurface(
            vocabIds: Collection<String>,
            at: Instant,
        ) {
            if (vocabIds.isNotEmpty()) fsrsDao.resurface(vocabIds.toList(), at.toEpochMilli())
        }

        private suspend fun newLeftToday(now: Instant): Int {
            val startOfDay = LocalCalendar.localDate(now, clock.zone).atStartOfDay(clock.zone).toInstant()
            val started = fsrsDao.countNewStartedSince(startOfDay.toEpochMilli())
            return (DeckRules.NEW_CARDS_PER_DAY - started).coerceAtLeast(0)
        }
    }

/** Deck limits (SPEC.md §5.1). */
object DeckRules {
    const val SESSION_LIMIT = 20
    const val NEW_CARDS_PER_DAY = 15
}

/** A vocabulary item becomes a card with its example as context, or the item itself when it has none. */
internal fun VocabItemEntity.toNewCard(): NewCard {
    val highlight: List<String> = ContentJson.decodeFromString(exampleHighlightJson)
    val hasExample = exampleLt != null
    return NewCard(
        id = id,
        vocabId = id,
        userLemma = null,
        userRu = null,
        contextLt = exampleLt ?: lt,
        contextRu = exampleRu ?: ru,
        highlight = if (hasExample) highlight else listOf(lt),
    )
}

internal fun FsrsCardEntity.toFsrs(): FsrsCard {
    val cardState = CardState.valueOf(state)
    val seen = cardState != CardState.NEW
    return FsrsCard(
        id = id,
        state = cardState,
        step = step,
        stability = stability.takeIf { seen },
        difficulty = difficulty.takeIf { seen },
        due = Instant.ofEpochMilli(due),
        lastReview = lastReview?.let(Instant::ofEpochMilli),
        reps = reps,
        lapses = lapses,
        elapsedDays = elapsedDays,
        scheduledDays = scheduledDays,
    )
}

private fun FsrsCardEntity.toReviewCard(
    card: FsrsCard,
    vocab: VocabItemEntity?,
): ReviewCard? {
    val word = vocab?.lt ?: userLemma ?: return null
    return ReviewCard(
        fsrs = card,
        vocabId = vocabId,
        word = word,
        wordStressed = vocab?.ltStress,
        translation = vocab?.ru ?: userRu.orEmpty(),
        contextLt = contextLt,
        contextRu = contextRu,
        highlight = highlight?.let { ContentJson.decodeFromString<List<String>>(it) }.orEmpty(),
    )
}
