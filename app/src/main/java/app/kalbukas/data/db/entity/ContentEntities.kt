package app.kalbukas.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Curriculum tables (SPEC.md §4). They are rewritten by ContentImporter and never hold user data.
 * Lists and nested objects are stored as JSON strings: nothing queries inside them.
 */

@Entity(tableName = "content_meta")
data class ContentMetaEntity(
    @PrimaryKey val fileId: String,
    val version: Int,
    val sha256: String,
    val importedAt: Long,
)

@Entity(tableName = "unit")
data class UnitEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "sort_order") val order: Int,
    val level: String,
    val title: String,
    val titleRu: String,
    val icon: String,
    @ColumnInfo(defaultValue = "0") val standalone: Boolean = false,
)

@Entity(tableName = "lesson", indices = [Index("unitId")])
data class LessonEntity(
    @PrimaryKey val id: String,
    val unitId: String,
    @ColumnInfo(name = "sort_order") val order: Int,
    val title: String,
    val titleRu: String,
    val newVocabJson: String,
)

@Entity(tableName = "exercise", indices = [Index("lessonId"), Index("unitId")])
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val lessonId: String,
    val unitId: String,
    @ColumnInfo(name = "sort_order") val order: Int,
    val type: String,
    val payloadJson: String,
)

@Entity(tableName = "vocab_item", indices = [Index("unitId")])
data class VocabItemEntity(
    @PrimaryKey val id: String,
    val unitId: String,
    val lt: String,
    val ltStress: String?,
    val ru: String,
    val pos: String?,
    val gender: String?,
    val formsJson: String,
    val exampleLt: String?,
    val exampleRu: String?,
    val exampleHighlightJson: String,
)

@Entity(tableName = "cheat_sheet", indices = [Index("unitId")])
data class CheatSheetEntity(
    @PrimaryKey val id: String,
    val unitId: String,
    val pagesJson: String,
)

@Entity(tableName = "story")
data class StoryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "sort_order") val order: Int,
    val level: String,
    val title: String,
    val titleRu: String,
    val requiresUnit: String?,
)

@Entity(tableName = "story_line", indices = [Index("storyId")])
data class StoryLineEntity(
    @PrimaryKey val id: String,
    val storyId: String,
    @ColumnInfo(name = "sort_order") val order: Int,
    val speaker: String,
    val lt: String,
    val ru: String,
    val tokensJson: String,
)

@Entity(tableName = "story_question", indices = [Index("storyId")])
data class StoryQuestionEntity(
    @PrimaryKey val id: String,
    val storyId: String,
    @ColumnInfo(name = "sort_order") val order: Int,
    val ru: String,
    val optionsJson: String,
    val correctIndex: Int,
)

@Entity(tableName = "case_info")
data class CaseInfoEntity(
    @PrimaryKey val code: String,
    @ColumnInfo(name = "sort_order") val order: Int,
    val name: String,
    val nameRu: String,
    val questionsJson: String,
    val usageJson: String,
    val endingsJson: String,
)

@Entity(tableName = "case_drill", indices = [Index("caseCode")])
data class CaseDrillEntity(
    @PrimaryKey val id: String,
    val caseCode: String,
    val lemma: String,
    val lt: String,
    val ru: String,
    val acceptedJson: String,
    val optionsJson: String,
    val level: String,
    val noteRu: String?,
)

@Entity(tableName = "bot_profile")
data class BotProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val avatar: String,
)

@Entity(tableName = "league_def")
data class LeagueDefEntity(
    @PrimaryKey val tier: Int,
    val id: String,
    val name: String,
    val nameRu: String,
    val botDailyXpMin: Int,
    val botDailyXpMax: Int,
)

@Entity(tableName = "achievement_def")
data class AchievementDefEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "sort_order") val order: Int,
    val titleRu: String,
    val descriptionRu: String?,
    val metric: String,
    val tiersJson: String,
    val rewardsJson: String,
    val icon: String?,
)

@Entity(tableName = "quest_template")
data class QuestTemplateEntity(
    @PrimaryKey val id: String,
    val difficulty: String,
    val metric: String,
    val targetsJson: String,
    val textRu: String,
)

@Entity(tableName = "shop_item")
data class ShopItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "sort_order") val order: Int,
    val kind: String,
    val price: Int,
    val titleRu: String,
    val descriptionRu: String?,
    val maxOwned: Int?,
    val multiplier: Double?,
    val durationMin: Int?,
    val slot: String?,
)

/** Rule blocks that are not rows: bot archetypes, league rules, quest rewards. */
@Entity(tableName = "content_config")
data class ContentConfigEntity(
    @PrimaryKey val key: String,
    val json: String,
)
