package app.kalbukas.data.content.dto

import kotlinx.serialization.Serializable

@Serializable
data class CasesFileDto(
    val version: Int,
    val cases: List<CaseInfoDto>,
)

@Serializable
data class CaseInfoDto(
    val code: String,
    val name: String,
    val nameRu: String,
    val questions: List<String> = emptyList(),
    val usageRu: List<String> = emptyList(),
    val endings: List<CaseEndingDto> = emptyList(),
)

@Serializable
data class CaseEndingDto(
    val paradigm: String,
    val sg: String,
    val pl: String,
)

@Serializable
data class CaseDrillsFileDto(
    val version: Int,
    val drills: List<CaseDrillDto>,
)

@Serializable
data class CaseDrillDto(
    val id: String,
    val case: String,
    val lemma: String,
    val lt: String,
    val ru: String,
    val accepted: List<String>,
    val options: List<String> = emptyList(),
    val level: String,
    val noteRu: String? = null,
)
