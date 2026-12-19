package app.kalbukas.data.repository

import app.kalbukas.data.content.ContentJson
import app.kalbukas.data.content.decodeExercise
import app.kalbukas.data.content.dto.CheatSheetPageDto
import app.kalbukas.data.content.toDomain
import app.kalbukas.data.db.dao.ContentDao
import app.kalbukas.domain.model.CheatSheet
import app.kalbukas.domain.model.Exercise
import app.kalbukas.domain.model.LessonContent
import app.kalbukas.domain.model.isDrillId
import app.kalbukas.domain.model.toExercise
import app.kalbukas.domain.repository.LessonRepository
import kotlinx.serialization.builtins.ListSerializer
import javax.inject.Inject

class LessonRepositoryImpl
    @Inject
    constructor(private val dao: ContentDao) : LessonRepository {
        override suspend fun getLesson(lessonId: String): LessonContent? {
            val lesson = dao.getLesson(lessonId) ?: return null
            return LessonContent(
                id = lesson.id,
                unitId = lesson.unitId,
                title = lesson.title,
                titleRu = lesson.titleRu,
                exercises = dao.getExercises(lessonId).map { decodeExercise(it.payloadJson) },
                stressMarks = stressMarks(),
            )
        }

        override suspend fun getExercises(ids: List<String>): List<Exercise> {
            if (ids.isEmpty()) return emptyList()
            val (drillIds, exerciseIds) = ids.partition(::isDrillId)
            val byId: Map<String, Exercise> =
                dao.getExercisesByIds(exerciseIds).associate { it.id to decodeExercise(it.payloadJson) } +
                    dao.getDrillsByIds(drillIds).mapNotNull { it.toDomain()?.toExercise() }.associateBy { it.id }
            return ids.mapNotNull { byId[it] }
        }

        override suspend fun stressMarks(): Map<String, String> =
            dao.getStressMarks().associate {
                it.lt to it.ltStress
            }

        override suspend fun getCheatSheet(unitId: String): CheatSheet? {
            val unit = dao.getUnit(unitId) ?: return null
            val sheet = dao.getCheatSheet(unitId) ?: return null
            val pages = ContentJson.decodeFromString(ListSerializer(CheatSheetPageDto.serializer()), sheet.pagesJson)
            return CheatSheet(unitId, unit.titleRu, pages.map { it.toDomain() })
        }
    }
