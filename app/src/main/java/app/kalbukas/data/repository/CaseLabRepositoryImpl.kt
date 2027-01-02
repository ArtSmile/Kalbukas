package app.kalbukas.data.repository

import app.kalbukas.data.content.ContentJson
import app.kalbukas.data.content.dto.CaseEndingDto
import app.kalbukas.data.db.dao.ContentDao
import app.kalbukas.data.db.entity.CaseDrillEntity
import app.kalbukas.domain.model.CaseDrill
import app.kalbukas.domain.model.CaseEnding
import app.kalbukas.domain.model.CaseInfo
import app.kalbukas.domain.model.CefrLevel
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.repository.CaseLabRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CaseLabRepositoryImpl
    @Inject
    constructor(private val dao: ContentDao) : CaseLabRepository {
        override suspend fun getCase(case: GrammaticalCase): CaseInfo? {
            val row = dao.getCase(case.code) ?: return null
            return CaseInfo(
                case = case,
                name = row.name,
                nameRu = row.nameRu,
                questions = ContentJson.decodeFromString(row.questionsJson),
                usageRu = ContentJson.decodeFromString(row.usageJson),
                endings =
                    ContentJson
                        .decodeFromString<List<CaseEndingDto>>(row.endingsJson)
                        .map { CaseEnding(it.paradigm, it.sg, it.pl) },
                drillCount = dao.countDrills(case.code),
            )
        }

        override suspend fun drills(case: GrammaticalCase?): List<CaseDrill> {
            val rows = if (case == null) dao.getAllDrills() else dao.getDrillsByCase(case.code)
            return rows.mapNotNull { it.toDomain() }
        }
    }

internal fun CaseDrillEntity.toDomain(): CaseDrill? {
    val case = GrammaticalCase.fromCode(caseCode) ?: return null
    return CaseDrill(
        id = id,
        case = case,
        lemma = lemma,
        lt = lt,
        ru = ru,
        accepted = ContentJson.decodeFromString(acceptedJson),
        options = ContentJson.decodeFromString(optionsJson),
        level = CefrLevel.valueOf(level),
        noteRu = noteRu,
    )
}
