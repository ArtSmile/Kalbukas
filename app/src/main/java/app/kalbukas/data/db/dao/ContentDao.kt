package app.kalbukas.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import app.kalbukas.data.db.entity.AchievementDefEntity
import app.kalbukas.data.db.entity.BotProfileEntity
import app.kalbukas.data.db.entity.CaseDrillEntity
import app.kalbukas.data.db.entity.CaseInfoEntity
import app.kalbukas.data.db.entity.CheatSheetEntity
import app.kalbukas.data.db.entity.ContentConfigEntity
import app.kalbukas.data.db.entity.ContentMetaEntity
import app.kalbukas.data.db.entity.ExerciseEntity
import app.kalbukas.data.db.entity.LeagueDefEntity
import app.kalbukas.data.db.entity.LessonEntity
import app.kalbukas.data.db.entity.QuestTemplateEntity
import app.kalbukas.data.db.entity.ShopItemEntity
import app.kalbukas.data.db.entity.StoryEntity
import app.kalbukas.data.db.entity.StoryLineEntity
import app.kalbukas.data.db.entity.StoryQuestionEntity
import app.kalbukas.data.db.entity.UnitEntity
import app.kalbukas.data.db.entity.VocabItemEntity
import kotlinx.coroutines.flow.Flow

/** Lesson row joined with its exercise count, for the learning path. */
data class LessonWithCount(
    val id: String,
    val unitId: String,
    val sortOrder: Int,
    val title: String,
    val titleRu: String,
    val exerciseCount: Int,
)

data class StoryWithCount(
    val id: String,
    val sortOrder: Int,
    val level: String,
    val title: String,
    val titleRu: String,
    val requiresUnit: String?,
    val lineCount: Int,
)

data class CaseInfoWithCount(
    val code: String,
    val sortOrder: Int,
    val name: String,
    val nameRu: String,
    val questionsJson: String,
    val usageJson: String,
    val endingsJson: String,
    val drillCount: Int,
)

@Dao
interface ContentDao {
    // --- meta ---
    @Query("SELECT * FROM content_meta")
    suspend fun getAllMeta(): List<ContentMetaEntity>

    @Upsert
    suspend fun upsertMeta(meta: ContentMetaEntity)

    // --- units ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnit(unit: UnitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(lessons: List<LessonEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(exercises: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVocab(items: List<VocabItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCheatSheet(sheet: CheatSheetEntity)

    @Query("DELETE FROM unit WHERE id = :unitId")
    suspend fun deleteUnit(unitId: String)

    @Query("DELETE FROM lesson WHERE unitId = :unitId")
    suspend fun deleteLessonsOfUnit(unitId: String)

    @Query("DELETE FROM exercise WHERE unitId = :unitId")
    suspend fun deleteExercisesOfUnit(unitId: String)

    @Query("DELETE FROM vocab_item WHERE unitId = :unitId")
    suspend fun deleteVocabOfUnit(unitId: String)

    @Query("DELETE FROM cheat_sheet WHERE unitId = :unitId")
    suspend fun deleteCheatSheetOfUnit(unitId: String)

    @Query("SELECT * FROM unit ORDER BY sort_order")
    fun observeUnits(): Flow<List<UnitEntity>>

    @Query(
        """
        SELECT l.id, l.unitId, l.sort_order AS sortOrder, l.title, l.titleRu,
               (SELECT COUNT(*) FROM exercise e WHERE e.lessonId = l.id) AS exerciseCount
        FROM lesson l ORDER BY l.unitId, l.sort_order
        """,
    )
    fun observeLessons(): Flow<List<LessonWithCount>>

    @Query("SELECT COUNT(*) FROM lesson l INNER JOIN unit u ON u.id = l.unitId WHERE u.standalone = 0")
    fun observeTotalLessonCount(): Flow<Int>

    @Query("SELECT * FROM exercise WHERE lessonId = :lessonId ORDER BY sort_order")
    suspend fun getExercises(lessonId: String): List<ExerciseEntity>

    @Query("SELECT * FROM exercise")
    suspend fun getAllExercises(): List<ExerciseEntity>

    @Query("SELECT * FROM unit WHERE id = :id")
    suspend fun getUnit(id: String): UnitEntity?

    @Query("SELECT * FROM lesson WHERE id = :id")
    suspend fun getLesson(id: String): LessonEntity?

    @Query("SELECT * FROM exercise WHERE id IN (:ids)")
    suspend fun getExercisesByIds(ids: List<String>): List<ExerciseEntity>

    @Query("SELECT lt, ltStress FROM vocab_item WHERE ltStress IS NOT NULL AND ltStress != lt")
    suspend fun getStressMarks(): List<StressMarkRow>

    @Query("SELECT * FROM vocab_item WHERE id = :id")
    suspend fun getVocab(id: String): VocabItemEntity?

    @Query("SELECT * FROM vocab_item WHERE id IN (:ids)")
    suspend fun getVocabByIds(ids: List<String>): List<VocabItemEntity>

    @Query("SELECT * FROM vocab_item ORDER BY id")
    suspend fun getAllVocab(): List<VocabItemEntity>

    @Query(
        "SELECT v.* FROM vocab_item v INNER JOIN unit u ON u.id = v.unitId " +
            "WHERE u.standalone = 0 ORDER BY v.id",
    )
    suspend fun getCourseVocab(): List<VocabItemEntity>

    @Query("SELECT * FROM cheat_sheet WHERE unitId = :unitId")
    suspend fun getCheatSheet(unitId: String): CheatSheetEntity?

    // --- stories ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStory(story: StoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStoryLines(lines: List<StoryLineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStoryQuestions(questions: List<StoryQuestionEntity>)

    @Query("SELECT * FROM story WHERE id = :storyId")
    suspend fun getStory(storyId: String): StoryEntity?

    @Query("SELECT * FROM story_line WHERE storyId = :storyId ORDER BY sort_order")
    suspend fun getStoryLines(storyId: String): List<StoryLineEntity>

    @Query("SELECT * FROM story_question WHERE storyId = :storyId ORDER BY sort_order")
    suspend fun getStoryQuestions(storyId: String): List<StoryQuestionEntity>

    @Query("DELETE FROM story WHERE id = :storyId")
    suspend fun deleteStory(storyId: String)

    @Query("DELETE FROM story_line WHERE storyId = :storyId")
    suspend fun deleteStoryLines(storyId: String)

    @Query("DELETE FROM story_question WHERE storyId = :storyId")
    suspend fun deleteStoryQuestions(storyId: String)

    @Query(
        """
        SELECT s.id, s.sort_order AS sortOrder, s.level, s.title, s.titleRu, s.requiresUnit,
               (SELECT COUNT(*) FROM story_line sl WHERE sl.storyId = s.id) AS lineCount
        FROM story s ORDER BY s.sort_order
        """,
    )
    fun observeStories(): Flow<List<StoryWithCount>>

    // --- grammar ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCases(cases: List<CaseInfoEntity>)

    @Query("DELETE FROM case_info")
    suspend fun clearCases()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDrills(drills: List<CaseDrillEntity>)

    @Query("SELECT * FROM case_info WHERE code = :code")
    suspend fun getCase(code: String): CaseInfoEntity?

    @Query("SELECT COUNT(*) FROM case_drill WHERE caseCode = :code")
    suspend fun countDrills(code: String): Int

    @Query("SELECT * FROM case_drill ORDER BY id")
    suspend fun getAllDrills(): List<CaseDrillEntity>

    @Query("SELECT * FROM case_drill WHERE caseCode = :code ORDER BY id")
    suspend fun getDrillsByCase(code: String): List<CaseDrillEntity>

    @Query("SELECT * FROM case_drill WHERE id IN (:ids)")
    suspend fun getDrillsByIds(ids: List<String>): List<CaseDrillEntity>

    @Query("DELETE FROM case_drill")
    suspend fun clearDrills()

    @Query(
        """
        SELECT c.code, c.sort_order AS sortOrder, c.name, c.nameRu, c.questionsJson, c.usageJson, c.endingsJson,
               (SELECT COUNT(*) FROM case_drill d WHERE d.caseCode = c.code) AS drillCount
        FROM case_info c ORDER BY c.sort_order
        """,
    )
    fun observeCases(): Flow<List<CaseInfoWithCount>>

    // --- gamification ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBots(bots: List<BotProfileEntity>)

    @Query("DELETE FROM bot_profile")
    suspend fun clearBots()

    @Query("SELECT * FROM bot_profile ORDER BY id")
    suspend fun getAllBots(): List<BotProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeagues(leagues: List<LeagueDefEntity>)

    @Query("DELETE FROM league_def")
    suspend fun clearLeagues()

    @Query("SELECT * FROM league_def ORDER BY tier")
    fun observeLeagues(): Flow<List<LeagueDefEntity>>

    @Query("SELECT * FROM league_def ORDER BY tier")
    suspend fun getAllLeagues(): List<LeagueDefEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAchievements(items: List<AchievementDefEntity>)

    @Query("DELETE FROM achievement_def")
    suspend fun clearAchievements()

    @Query("SELECT * FROM achievement_def ORDER BY sort_order")
    fun observeAchievements(): Flow<List<AchievementDefEntity>>

    @Query("SELECT * FROM achievement_def ORDER BY sort_order")
    suspend fun getAllAchievements(): List<AchievementDefEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestTemplates(items: List<QuestTemplateEntity>)

    @Query("DELETE FROM quest_template")
    suspend fun clearQuestTemplates()

    @Query("SELECT * FROM quest_template")
    suspend fun getAllQuestTemplates(): List<QuestTemplateEntity>

    @Query("SELECT * FROM quest_template")
    fun observeQuestTemplates(): Flow<List<QuestTemplateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShopItems(items: List<ShopItemEntity>)

    @Query("DELETE FROM shop_item")
    suspend fun clearShopItems()

    @Query("SELECT * FROM shop_item ORDER BY sort_order")
    fun observeShopItems(): Flow<List<ShopItemEntity>>

    @Query("SELECT * FROM shop_item WHERE id = :id")
    suspend fun getShopItem(id: String): ShopItemEntity?

    @Upsert
    suspend fun upsertConfig(config: ContentConfigEntity)

    @Query("SELECT * FROM content_config WHERE `key` = :key")
    suspend fun getConfig(key: String): ContentConfigEntity?

    @Query("SELECT * FROM content_config WHERE `key` = :key")
    fun observeConfig(key: String): Flow<ContentConfigEntity?>

    @Query("SELECT COUNT(*) * 1000000 + COALESCE(SUM(version), 0) FROM content_meta")
    suspend fun getContentStamp(): Long

    // --- statistics (tests, debug) ---
    @Query(
        """
        SELECT (SELECT COUNT(*) FROM unit) AS units, (SELECT COUNT(*) FROM lesson) AS lessons,
               (SELECT COUNT(*) FROM exercise) AS exercises, (SELECT COUNT(*) FROM vocab_item) AS vocab,
               (SELECT COUNT(*) FROM story) AS stories, (SELECT COUNT(*) FROM story_line) AS storyLines,
               (SELECT COUNT(*) FROM case_info) AS cases, (SELECT COUNT(*) FROM case_drill) AS drills,
               (SELECT COUNT(*) FROM bot_profile) AS bots, (SELECT COUNT(*) FROM league_def) AS leagues,
               (SELECT COUNT(*) FROM achievement_def) AS achievements,
               (SELECT COUNT(*) FROM quest_template) AS questTemplates, (SELECT COUNT(*) FROM shop_item) AS shopItems
        """,
    )
    suspend fun counts(): ContentCounts
}

data class ContentCounts(
    val units: Int,
    val lessons: Int,
    val exercises: Int,
    val vocab: Int,
    val stories: Int,
    val storyLines: Int,
    val cases: Int,
    val drills: Int,
    val bots: Int,
    val leagues: Int,
    val achievements: Int,
    val questTemplates: Int,
    val shopItems: Int,
)

data class StressMarkRow(
    val lt: String,
    val ltStress: String,
)
