package app.kalbukas.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.kalbukas.data.db.entity.AchievementProgressEntity
import app.kalbukas.data.db.entity.ActivityDayEntity
import app.kalbukas.data.db.entity.DailyQuestEntity
import app.kalbukas.data.db.entity.DuelResultEntity
import app.kalbukas.data.db.entity.FsrsCardEntity
import app.kalbukas.data.db.entity.FsrsReviewLogEntity
import app.kalbukas.data.db.entity.InventoryEntity
import app.kalbukas.data.db.entity.LeagueHistoryEntity
import app.kalbukas.data.db.entity.LeagueMemberEntity
import app.kalbukas.data.db.entity.LeagueStateEntity
import app.kalbukas.data.db.entity.LessonProgressEntity
import app.kalbukas.data.db.entity.MistakeEntity
import app.kalbukas.data.db.entity.StoryProgressEntity
import app.kalbukas.data.db.entity.WalletTxEntity
import app.kalbukas.data.db.entity.XpEventEntity

/** Bulk read/replace DAO for user tables only during backup export/import (SPEC.md §8). */
@Dao
interface BackupDao {
    // --- read ---
    @Query("SELECT * FROM lesson_progress")
    suspend fun lessonProgress(): List<LessonProgressEntity>

    @Query("SELECT * FROM fsrs_card")
    suspend fun fsrsCards(): List<FsrsCardEntity>

    @Query("SELECT * FROM fsrs_review_log")
    suspend fun fsrsReviewLogs(): List<FsrsReviewLogEntity>

    @Query("SELECT * FROM mistake")
    suspend fun mistakes(): List<MistakeEntity>

    @Query("SELECT * FROM xp_event")
    suspend fun xpEvents(): List<XpEventEntity>

    @Query("SELECT * FROM wallet_tx")
    suspend fun walletTxs(): List<WalletTxEntity>

    @Query("SELECT * FROM inventory")
    suspend fun inventory(): List<InventoryEntity>

    @Query("SELECT * FROM league_state")
    suspend fun leagueStates(): List<LeagueStateEntity>

    @Query("SELECT * FROM league_member")
    suspend fun leagueMembers(): List<LeagueMemberEntity>

    @Query("SELECT * FROM league_history")
    suspend fun leagueHistory(): List<LeagueHistoryEntity>

    @Query("SELECT * FROM daily_quest")
    suspend fun dailyQuests(): List<DailyQuestEntity>

    @Query("SELECT * FROM achievement_progress")
    suspend fun achievementProgress(): List<AchievementProgressEntity>

    @Query("SELECT * FROM duel_result")
    suspend fun duelResults(): List<DuelResultEntity>

    @Query("SELECT * FROM activity_day")
    suspend fun activityDays(): List<ActivityDayEntity>

    @Query("SELECT * FROM story_progress")
    suspend fun storyProgress(): List<StoryProgressEntity>

    // --- clear ---
    @Query("DELETE FROM lesson_progress")
    suspend fun clearLessonProgress()

    @Query("DELETE FROM fsrs_card")
    suspend fun clearFsrsCards()

    @Query("DELETE FROM fsrs_review_log")
    suspend fun clearFsrsReviewLogs()

    @Query("DELETE FROM mistake")
    suspend fun clearMistakes()

    @Query("DELETE FROM xp_event")
    suspend fun clearXpEvents()

    @Query("DELETE FROM wallet_tx")
    suspend fun clearWalletTxs()

    @Query("DELETE FROM inventory")
    suspend fun clearInventory()

    @Query("DELETE FROM league_state")
    suspend fun clearLeagueStates()

    @Query("DELETE FROM league_member")
    suspend fun clearLeagueMembers()

    @Query("DELETE FROM league_history")
    suspend fun clearLeagueHistory()

    @Query("DELETE FROM daily_quest")
    suspend fun clearDailyQuests()

    @Query("DELETE FROM achievement_progress")
    suspend fun clearAchievementProgress()

    @Query("DELETE FROM duel_result")
    suspend fun clearDuelResults()

    @Query("DELETE FROM activity_day")
    suspend fun clearActivityDays()

    @Query("DELETE FROM story_progress")
    suspend fun clearStoryProgress()

    // --- insert ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessonProgress(items: List<LessonProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFsrsCards(items: List<FsrsCardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFsrsReviewLogs(items: List<FsrsReviewLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMistakes(items: List<MistakeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertXpEvents(items: List<XpEventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWalletTxs(items: List<WalletTxEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInventory(items: List<InventoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeagueStates(items: List<LeagueStateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeagueMembers(items: List<LeagueMemberEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLeagueHistory(items: List<LeagueHistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyQuests(items: List<DailyQuestEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAchievementProgress(items: List<AchievementProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDuelResults(items: List<DuelResultEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityDays(items: List<ActivityDayEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStoryProgress(items: List<StoryProgressEntity>)
}
