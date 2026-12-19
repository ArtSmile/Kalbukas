package app.kalbukas.data.content.dto

import kotlinx.serialization.Serializable

@Serializable
data class BotsFileDto(
    val version: Int,
    val namePool: List<BotProfileDto>,
    val archetypes: Map<String, ArchetypeDto>,
    val groupComposition: Map<String, Int>,
)

@Serializable
data class BotProfileDto(
    val id: String,
    val name: String,
    val avatar: String,
)

@Serializable
data class ArchetypeDto(
    val hourWeights: List<Double>,
    val weekdayFactor: List<Double>,
    val sessionXp: List<Int>,
    val dailyXpClamp: List<Int>? = null,
    val followPlayer: Boolean = false,
)

@Serializable
data class LeaguesFileDto(
    val version: Int,
    val leagues: List<LeagueDefDto>,
    val promoteTop: Int,
    val demoteBottom: Int,
    val groupSize: Int,
    val rewards: Map<String, Int> = emptyMap(),
)

@Serializable
data class LeagueDefDto(
    val tier: Int,
    val id: String,
    val name: String,
    val nameRu: String,
    val botDailyXp: List<Int>,
)

@Serializable
data class LeagueRulesDto(
    val promoteTop: Int,
    val demoteBottom: Int,
    val groupSize: Int,
    val rewards: Map<String, Int>,
)

@Serializable
data class BotBehaviourDto(
    val archetypes: Map<String, ArchetypeDto>,
    val groupComposition: Map<String, Int>,
)

@Serializable
data class AchievementsFileDto(
    val version: Int,
    val achievements: List<AchievementDefDto>,
)

@Serializable
data class AchievementDefDto(
    val id: String,
    val titleRu: String,
    val descriptionRu: String? = null,
    val metric: String,
    val tiers: List<Int>,
    val rewardGintarai: List<Int>,
    val icon: String? = null,
)

@Serializable
data class QuestsFileDto(
    val version: Int,
    val templates: List<QuestTemplateDto>,
    val rewardGintarai: Map<String, Int> = emptyMap(),
)

@Serializable
data class QuestTemplateDto(
    val id: String,
    val difficulty: String,
    val metric: String,
    val targets: List<Int>,
    val textRu: String,
)

@Serializable
data class ShopFileDto(
    val version: Int,
    val items: List<ShopItemDto>,
)

@Serializable
data class ShopItemDto(
    val id: String,
    val kind: String,
    val price: Int,
    val titleRu: String,
    val descriptionRu: String? = null,
    val maxOwned: Int? = null,
    val multiplier: Double? = null,
    val durationMin: Int? = null,
    val slot: String? = null,
)
