package app.kalbukas.data.repository

import androidx.room.withTransaction
import app.kalbukas.data.content.ContentJson
import app.kalbukas.data.content.dto.TokenDto
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.entity.StoryProgressEntity
import app.kalbukas.domain.engine.gamification.DomainEventBus
import app.kalbukas.domain.engine.lesson.Rewards
import app.kalbukas.domain.model.CefrLevel
import app.kalbukas.domain.model.DomainEvent
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.LocalCalendar
import app.kalbukas.domain.model.Story
import app.kalbukas.domain.model.StoryLine
import app.kalbukas.domain.model.StoryProgress
import app.kalbukas.domain.model.StoryQuestion
import app.kalbukas.domain.model.StoryToken
import app.kalbukas.domain.model.XpSource
import app.kalbukas.domain.repository.StoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StoryRepositoryImpl
    @Inject
    constructor(
        private val db: KalbukasDatabase,
        private val clock: Clock,
        private val eventBus: DomainEventBus,
    ) : StoryRepository {
        private val contentDao = db.contentDao()
        private val progressDao = db.storyProgressDao()
        private val ledger = XpLedger(db)

        override suspend fun getStory(storyId: String): Story? {
            val story = contentDao.getStory(storyId) ?: return null
            return Story(
                id = story.id,
                level = CefrLevel.valueOf(story.level),
                title = story.title,
                titleRu = story.titleRu,
                lines =
                    contentDao.getStoryLines(storyId).map { line ->
                        val tokens: List<TokenDto> = ContentJson.decodeFromString(line.tokensJson)
                        StoryLine(line.id, line.speaker, line.lt, line.ru, tokens.mapIndexed { i, t -> t.toDomain(i) })
                    },
                questions =
                    contentDao.getStoryQuestions(storyId).map {
                        StoryQuestion(it.id, it.ru, ContentJson.decodeFromString(it.optionsJson), it.correctIndex)
                    },
            )
        }

        override fun observeProgress(): Flow<Map<String, StoryProgress>> =
            progressDao.observeAll().map { rows ->
                rows.associate { it.storyId to StoryProgress(it.storyId, it.completions, it.bestCorrect) }
            }

        override suspend fun recordCompletion(
            storyId: String,
            correct: Int,
            at: Instant,
        ): Int {
            val xp =
                db.withTransaction {
                    val old = progressDao.get(storyId)
                    val today = LocalCalendar.localDate(at, clock.zone)
                    val readToday =
                        old != null &&
                            LocalCalendar.localDate(Instant.ofEpochMilli(old.lastCompletedAt), clock.zone) == today
                    progressDao.upsert(
                        StoryProgressEntity(
                            storyId = storyId,
                            completions = (old?.completions ?: 0) + 1,
                            bestCorrect = maxOf(old?.bestCorrect ?: 0, correct),
                            lastCompletedAt = at.toEpochMilli(),
                        ),
                    )
                    val earned = if (readToday) 0 else Rewards.STORY_XP
                    ledger.add(XpSource.STORY, earned, 1.0, at, clock.zone)
                    earned
                }
            if (xp > 0) eventBus.publish(DomainEvent.XpGained(xp, XpSource.STORY, at))
            eventBus.publish(DomainEvent.StoryCompleted(storyId, at))
            return xp
        }
    }

/** Spacing follows SPEC.md §3.5: punctuation sticks to the previous token unless `glue` says otherwise. */
private fun TokenDto.toDomain(index: Int): StoryToken {
    val glued = glue ?: (pos == StoryToken.PUNCT)
    return StoryToken(
        text = t,
        pos = pos,
        lemma = lemma,
        ru = ru,
        case = case?.let(GrammaticalCase::fromCode),
        number = num,
        gender = gender,
        tense = tense,
        person = person,
        mood = mood,
        vocabRef = vocabRef,
        spaceBefore = index > 0 && !glued,
    )
}
