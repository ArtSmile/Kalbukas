package app.kalbukas.data.repository

import app.kalbukas.data.content.ContentJson
import app.kalbukas.data.db.dao.MistakeDao
import app.kalbukas.data.db.entity.MistakeEntity
import app.kalbukas.domain.model.Mistake
import app.kalbukas.domain.model.NewMistake
import app.kalbukas.domain.repository.MistakeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MistakeRepositoryImpl
    @Inject
    constructor(private val dao: MistakeDao) : MistakeRepository {
        private val refsSerializer = ListSerializer(String.serializer())

        override fun observeOpenCount(): Flow<Int> = dao.observeOpenCount()

        override suspend fun openMistakes(): List<Mistake> =
            dao.getOpen().map {
                Mistake(
                    id = it.id,
                    exerciseId = it.exerciseId,
                    grammarTag = it.grammarTag,
                    vocabRefs = ContentJson.decodeFromString(refsSerializer, it.vocabRefsJson),
                    userAnswer = it.userAnswer,
                    expected = it.expected,
                    createdAt = Instant.ofEpochMilli(it.createdAt),
                )
            }

        override suspend fun log(
            mistake: NewMistake,
            at: Instant,
        ) {
            if (dao.countOpenForExercise(mistake.exerciseId) > 0) return
            dao.insert(
                MistakeEntity(
                    exerciseId = mistake.exerciseId,
                    drillId = null,
                    grammarTag = mistake.grammarTag,
                    vocabRefsJson = ContentJson.encodeToString(refsSerializer, mistake.vocabRefs),
                    userAnswer = mistake.userAnswer,
                    expected = mistake.expected,
                    createdAt = at.toEpochMilli(),
                    fixedAt = null,
                    fixCount = 0,
                ),
            )
        }

        override suspend fun markFixed(
            exerciseIds: Set<String>,
            at: Instant,
        ) {
            if (exerciseIds.isNotEmpty()) dao.markFixedForExercises(exerciseIds.toList(), at.toEpochMilli())
        }
    }
