package app.kalbukas.data.content.dto

import kotlinx.serialization.Serializable

@Serializable
data class ManifestDto(
    val schemaVersion: Int,
    val contentVersion: Int,
    val modules: List<ManifestEntryDto> = emptyList(),
    val stories: List<ManifestEntryDto> = emptyList(),
    val grammar: List<ManifestEntryDto> = emptyList(),
    val gamification: List<ManifestEntryDto> = emptyList(),
)

@Serializable
data class ManifestEntryDto(
    val id: String,
    val file: String,
    val version: Int,
    val sha256: String = "",
)
