package app.kalbukas.data.repository

import app.kalbukas.data.content.ContentJson
import app.kalbukas.data.content.decodeExercise
import app.kalbukas.data.content.dto.CheatSheetPageDto
import app.kalbukas.data.content.toDomain
import app.kalbukas.data.db.dao.ContentDao
import app.kalbukas.domain.model.CheatSheet
import app.kalbukas.domain.model.Exercise
import app.kalbukas.domain.model.LessonContent
import app.kalbukas.domain.model.LessonVocab
import app.kalbukas.domain.model.isDrillId
import app.kalbukas.domain.model.toExercise
import app.kalbukas.domain.repository.LessonRepository
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LessonRepositoryImpl
    @Inject
    constructor(private val dao: ContentDao) : LessonRepository {
        @Volatile
        private var cachedStressMarks: Pair<Long, Map<String, String>>? = null

        @Volatile
        private var cachedCheatSheetsStamp: Long = 0L

        private val cachedCheatSheets = ConcurrentHashMap<String, CheatSheet>()

        override suspend fun getLesson(lessonId: String): LessonContent? {
            val lesson = dao.getLesson(lessonId) ?: return null
            val exercises = dao.getExercises(lessonId).map { decodeExercise(it.payloadJson) }
            val vocabIds = decodeStringList(lesson.newVocabJson)
            val vocabById =
                if (vocabIds.isEmpty()) {
                    emptyMap()
                } else {
                    dao.getVocabByIds(vocabIds).associateBy { it.id }
                }
            val orderedVocab =
                vocabIds.mapNotNull { id ->
                    vocabById[id]?.let { row ->
                        LessonVocab(
                            id = row.id,
                            lt = row.lt,
                            ltStress = row.ltStress,
                            ru = row.ru,
                            pos = row.pos,
                            gender = row.gender,
                            forms = decodeStringMap(row.formsJson),
                            exampleLt = row.exampleLt,
                            exampleRu = row.exampleRu,
                            exampleHighlight = decodeStringList(row.exampleHighlightJson),
                        )
                    }
                }
            val unit = dao.getUnit(lesson.unitId)
            return LessonContent(
                id = lesson.id,
                unitId = lesson.unitId,
                title = lesson.title,
                titleRu = lesson.titleRu,
                exercises = exercises,
                stressMarks = stressMarks(),
                order = lesson.order,
                newVocab = orderedVocab,
                cheatSheet = getCheatSheet(lesson.unitId),
                standalone = unit?.standalone == true,
            )
        }

        private fun decodeStringList(raw: String): List<String> =
            if (raw.isBlank()) {
                emptyList()
            } else {
                runCatching { ContentJson.decodeFromString(STRING_LIST_SERIALIZER, raw) }.getOrDefault(emptyList())
            }

        private fun decodeStringMap(raw: String): Map<String, String> =
            if (raw.isBlank()) {
                emptyMap()
            } else {
                runCatching { ContentJson.decodeFromString(STRING_MAP_SERIALIZER, raw) }.getOrDefault(emptyMap())
            }

        override suspend fun getExercises(ids: List<String>): List<Exercise> {
            if (ids.isEmpty()) return emptyList()
            val (drillIds, exerciseIds) = ids.partition(::isDrillId)
            val byId: Map<String, Exercise> =
                dao.getExercisesByIds(exerciseIds).associate { it.id to decodeExercise(it.payloadJson) } +
                    dao.getDrillsByIds(drillIds).mapNotNull { it.toDomain()?.toExercise() }.associateBy { it.id }
            return ids.mapNotNull { byId[it] }
        }

        override suspend fun stressMarks(): Map<String, String> {
            val stamp = dao.getContentStamp()
            val cached = cachedStressMarks
            if (stamp > 0L && cached != null && cached.first == stamp) {
                return cached.second
            }
            val loaded = dao.getStressMarks().associate { it.lt to it.ltStress }
            if (stamp > 0L) {
                cachedStressMarks = stamp to loaded
            }
            return loaded
        }

        override suspend fun getCheatSheet(unitId: String): CheatSheet? {
            val stamp = dao.getContentStamp()
            if (stamp > 0L) {
                if (cachedCheatSheetsStamp != stamp) {
                    cachedCheatSheets.clear()
                    cachedCheatSheetsStamp = stamp
                }
                cachedCheatSheets[unitId]?.let { return it }
            }
            val unit = dao.getUnit(unitId) ?: return null
            val sheet = dao.getCheatSheet(unitId) ?: return null
            val pages = ContentJson.decodeFromString(ListSerializer(CheatSheetPageDto.serializer()), sheet.pagesJson)
            val result = CheatSheet(unitId, unit.titleRu, pages.map { it.toDomain() })
            if (stamp > 0L) {
                cachedCheatSheets[unitId] = result
            }
            return result
        }

        private companion object {
            val STRING_LIST_SERIALIZER = ListSerializer(String.serializer())
            val STRING_MAP_SERIALIZER = MapSerializer(String.serializer(), String.serializer())
        }
    }
