package app.kalbukas.data.repository

import app.kalbukas.data.content.ContentJson
import app.kalbukas.data.content.dto.CaseEndingDto
import app.kalbukas.data.db.dao.ContentDao
import app.kalbukas.domain.model.CaseEnding
import app.kalbukas.domain.model.CaseInfo
import app.kalbukas.domain.model.CefrLevel
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.LeagueTier
import app.kalbukas.domain.model.LearningUnit
import app.kalbukas.domain.model.LessonSummary
import app.kalbukas.domain.model.StorySummary
import app.kalbukas.domain.repository.CurriculumRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CurriculumRepositoryImpl
    @Inject
    constructor(private val dao: ContentDao) : CurriculumRepository {
        override fun observeUnits(): Flow<List<LearningUnit>> =
            dao.observeUnits().map { rows ->
                rows.map {
                    LearningUnit(it.id, it.order, it.level.toLevel(), it.title, it.titleRu, it.icon, it.standalone)
                }
            }

        override fun observeLessons(): Flow<List<LessonSummary>> =
            dao.observeLessons().map { rows ->
                rows.map { LessonSummary(it.id, it.unitId, it.sortOrder, it.title, it.titleRu, it.exerciseCount) }
            }

        override fun observeStories(): Flow<List<StorySummary>> =
            dao.observeStories().map { rows ->
                rows.map {
                    StorySummary(
                        id = it.id,
                        order = it.sortOrder,
                        level = it.level.toLevel(),
                        title = it.title,
                        titleRu = it.titleRu,
                        requiresUnit = it.requiresUnit,
                        lineCount = it.lineCount,
                    )
                }
            }

        override fun observeCases(): Flow<List<CaseInfo>> =
            dao.observeCases().map { rows ->
                rows.mapNotNull { row ->
                    val case = GrammaticalCase.fromCode(row.code) ?: return@mapNotNull null
                    CaseInfo(
                        case = case,
                        name = row.name,
                        nameRu = row.nameRu,
                        questions = ContentJson.decodeFromString(row.questionsJson),
                        usageRu = ContentJson.decodeFromString(row.usageJson),
                        endings =
                            ContentJson
                                .decodeFromString<List<CaseEndingDto>>(row.endingsJson)
                                .map { CaseEnding(it.paradigm, it.sg, it.pl) },
                        drillCount = row.drillCount,
                    )
                }
            }

        override fun observeLeagueTiers(): Flow<List<LeagueTier>> =
            dao.observeLeagues().map { rows ->
                rows.map { LeagueTier(it.tier, it.id, it.name, it.nameRu) }
            }

        private fun String.toLevel(): CefrLevel = CefrLevel.entries.firstOrNull { it.name == this } ?: CefrLevel.A1
    }
