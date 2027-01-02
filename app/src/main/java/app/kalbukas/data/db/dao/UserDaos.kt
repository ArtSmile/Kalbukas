package app.kalbukas.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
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
import kotlinx.coroutines.flow.Flow

@Dao
interface LessonProgressDao {
    @Query("SELECT * FROM lesson_progress")
    fun observeAll(): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress WHERE lessonId = :lessonId")
    suspend fun get(lessonId: String): LessonProgressEntity?

    @Query("SELECT * FROM lesson_progress WHERE lessonId IN (:lessonIds)")
    suspend fun getByIds(lessonIds: List<String>): List<LessonProgressEntity>

    @Query("SELECT COUNT(*) FROM lesson_progress WHERE status = 'COMPLETED'")
    suspend fun countCompleted(): Int

    @Query("SELECT COUNT(*) FROM lesson_progress WHERE status = 'COMPLETED'")
    fun observeCompletedCount(): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM lesson_progress lp " +
            "INNER JOIN lesson l ON l.id = lp.lessonId " +
            "INNER JOIN unit u ON u.id = l.unitId " +
            "WHERE lp.status = 'COMPLETED' AND u.standalone = 0",
    )
    fun observeCompletedCourseCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM lesson_progress WHERE status = 'COMPLETED' AND bestAccuracy >= 0.999")
    suspend fun countPerfect(): Int

    @Upsert
    suspend fun upsert(progress: LessonProgressEntity)

    @Upsert
    suspend fun upsertAll(items: List<LessonProgressEntity>)
}

@Dao
interface FsrsDao {
    @Upsert
    suspend fun upsertCard(card: FsrsCardEntity)

    @Query("SELECT * FROM fsrs_card WHERE id = :id")
    suspend fun getCard(id: String): FsrsCardEntity?

    @Query("SELECT * FROM fsrs_card WHERE due <= :now ORDER BY due LIMIT :limit")
    suspend fun getDueCards(now: Long, limit: Int): List<FsrsCardEntity>

    /** Cards already seen (learning, review, relearning) that are due. */
    @Query("SELECT * FROM fsrs_card WHERE state != 'NEW' AND due <= :now ORDER BY due LIMIT :limit")
    suspend fun getDueSeenCards(now: Long, limit: Int): List<FsrsCardEntity>

    @Query("SELECT COUNT(*) FROM fsrs_card WHERE state != 'NEW' AND due <= :now")
    suspend fun countDueSeen(now: Long): Int

    @Query("SELECT * FROM fsrs_card WHERE state = 'NEW' ORDER BY createdAt, id LIMIT :limit")
    suspend fun getNewCards(limit: Int): List<FsrsCardEntity>

    @Query("SELECT COUNT(*) FROM fsrs_card WHERE state = 'NEW'")
    suspend fun countNew(): Int

    @Query("SELECT COUNT(*) FROM fsrs_card")
    suspend fun countCards(): Int

    /** New cards started since [since] (their first rating was logged in state NEW). */
    @Query("SELECT COUNT(DISTINCT cardId) FROM fsrs_review_log WHERE state = 'NEW' AND reviewedAt >= :since")
    suspend fun countNewStartedSince(since: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCardsIfAbsent(cards: List<FsrsCardEntity>): List<Long>

    @Query("SELECT id FROM fsrs_card")
    fun observeCardIds(): Flow<List<String>>

    /** Puts seen cards of these words back in today's review after a mistake; S and D stay as they are. */
    @Query("UPDATE fsrs_card SET due = :now WHERE vocabId IN (:vocabIds) AND state != 'NEW' AND due > :now")
    suspend fun resurface(vocabIds: List<String>, now: Long)

    @Query("SELECT COUNT(*) FROM fsrs_card WHERE due <= :now")
    fun observeDueCount(now: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM fsrs_card")
    fun observeCardCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM fsrs_card WHERE state != 'NEW'")
    suspend fun countLearned(): Int

    @Query("SELECT COUNT(*) FROM fsrs_card WHERE state != 'NEW'")
    fun observeLearnedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM fsrs_review_log")
    suspend fun countReviewLogs(): Int

    @Query("SELECT * FROM fsrs_card WHERE state != 'NEW'")
    suspend fun getSeenCards(): List<FsrsCardEntity>

    @Insert
    suspend fun insertLog(log: FsrsReviewLogEntity)
}

@Dao
interface MistakeDao {
    @Insert
    suspend fun insert(mistake: MistakeEntity): Long

    @Query("SELECT * FROM mistake WHERE fixedAt IS NULL ORDER BY createdAt DESC")
    fun observeOpen(): Flow<List<MistakeEntity>>

    @Query("SELECT COUNT(*) FROM mistake WHERE fixedAt IS NULL")
    fun observeOpenCount(): Flow<Int>

    @Query("SELECT * FROM mistake WHERE fixedAt IS NULL ORDER BY createdAt DESC, id DESC")
    suspend fun getOpen(): List<MistakeEntity>

    @Query("SELECT COUNT(*) FROM mistake WHERE fixedAt IS NULL AND exerciseId = :exerciseId")
    suspend fun countOpenForExercise(exerciseId: String): Int

    @Query("UPDATE mistake SET fixedAt = :at, fixCount = fixCount + 1 WHERE id = :id")
    suspend fun markFixed(id: Long, at: Long)

    @Query("SELECT COUNT(*) FROM mistake WHERE fixedAt IS NOT NULL")
    suspend fun countFixed(): Int

    @Query("UPDATE mistake SET fixedAt = :at, fixCount = fixCount + 1 WHERE fixedAt IS NULL AND exerciseId IN (:ids)")
    suspend fun markFixedForExercises(ids: List<String>, at: Long)
}

@Dao
interface XpDao {
    @Insert
    suspend fun insertEvent(event: XpEventEntity)

    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_event")
    fun observeTotalXp(): Flow<Int>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_event")
    suspend fun getTotalXp(): Int

    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_event WHERE weekId = :weekId")
    fun observeWeekXp(weekId: String): Flow<Int>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_event WHERE weekId = :weekId")
    suspend fun getWeekXp(weekId: String): Int

    @Query("SELECT MAX(at) FROM xp_event WHERE weekId = :weekId")
    suspend fun getLastXpAtInWeek(weekId: String): Long?

    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_event WHERE localDate = :localDate")
    fun observeDayXp(localDate: String): Flow<Int>

    @Upsert
    suspend fun upsertDay(day: ActivityDayEntity)

    @Query("SELECT * FROM activity_day WHERE localDate = :localDate")
    suspend fun getDay(localDate: String): ActivityDayEntity?

    @Query("SELECT * FROM activity_day WHERE localDate BETWEEN :from AND :to ORDER BY localDate")
    fun observeDays(from: String, to: String): Flow<List<ActivityDayEntity>>
}

@Dao
interface WalletDao {
    @Insert
    suspend fun insertTx(tx: WalletTxEntity)

    @Query("SELECT COALESCE(SUM(delta), 0) FROM wallet_tx")
    fun observeBalance(): Flow<Int>

    @Query("SELECT COALESCE(SUM(delta), 0) FROM wallet_tx")
    suspend fun getBalance(): Int

    @Query("SELECT COUNT(*) FROM wallet_tx WHERE reason = :reason AND refId = :refId")
    suspend fun countTx(reason: String, refId: String): Int

    @Query("SELECT COUNT(*) FROM wallet_tx WHERE reason = :reason AND refId = :refId")
    fun observeTxCount(reason: String, refId: String): Flow<Int>

    @Upsert
    suspend fun upsertInventory(item: InventoryEntity)

    @Query("SELECT * FROM inventory")
    fun observeInventory(): Flow<List<InventoryEntity>>

    @Query("SELECT * FROM inventory")
    suspend fun getInventory(): List<InventoryEntity>

    @Query("SELECT * FROM inventory WHERE itemId = :itemId")
    suspend fun getInventoryItem(itemId: String): InventoryEntity?
}

@Dao
interface LeagueDao {
    @Query("SELECT * FROM league_state WHERE id = 1")
    suspend fun getState(): LeagueStateEntity?

    @Query("SELECT * FROM league_state WHERE id = 1")
    fun observeState(): Flow<LeagueStateEntity?>

    @Upsert
    suspend fun upsertState(state: LeagueStateEntity)

    @Upsert
    suspend fun upsertMembers(members: List<LeagueMemberEntity>)

    @Query("SELECT * FROM league_member WHERE weekId = :weekId ORDER BY xp DESC")
    suspend fun getMembers(weekId: String): List<LeagueMemberEntity>

    @Query("SELECT * FROM league_member WHERE weekId = :weekId ORDER BY xp DESC")
    fun observeMembers(weekId: String): Flow<List<LeagueMemberEntity>>

    @Upsert
    suspend fun upsertHistory(entry: LeagueHistoryEntity)

    @Query("SELECT * FROM league_history ORDER BY weekId DESC")
    fun observeHistory(): Flow<List<LeagueHistoryEntity>>

    @Query("SELECT * FROM league_history ORDER BY weekId DESC")
    suspend fun getHistory(): List<LeagueHistoryEntity>

    @Query("SELECT COUNT(*) FROM league_history WHERE rank = 1")
    suspend fun countFirstPlaces(): Int

    @Query("SELECT MAX(tier) FROM league_history")
    suspend fun maxHistoryTier(): Int?
}

@Dao
interface GamificationDao {
    @Upsert
    suspend fun upsertQuests(quests: List<DailyQuestEntity>)

    @Query("SELECT * FROM daily_quest WHERE localDate = :localDate ORDER BY slot")
    suspend fun getQuests(localDate: String): List<DailyQuestEntity>

    @Query("SELECT * FROM daily_quest WHERE localDate = :localDate ORDER BY slot")
    fun observeQuests(localDate: String): Flow<List<DailyQuestEntity>>

    @Upsert
    suspend fun upsertAchievement(progress: AchievementProgressEntity)

    @Query("SELECT * FROM achievement_progress WHERE achievementId = :id")
    suspend fun getAchievement(id: String): AchievementProgressEntity?

    @Query("SELECT * FROM achievement_progress")
    suspend fun getAchievements(): List<AchievementProgressEntity>

    @Query("SELECT * FROM achievement_progress")
    fun observeAchievements(): Flow<List<AchievementProgressEntity>>

    @Insert
    suspend fun insertDuel(result: DuelResultEntity)

    @Query("SELECT COUNT(*) FROM duel_result WHERE won = 1")
    fun observeDuelsWon(): Flow<Int>

    @Query("SELECT COUNT(*) FROM duel_result WHERE won = 1")
    suspend fun countDuelsWon(): Int

    @Query("DELETE FROM lesson_progress")
    suspend fun clearLessonProgress()

    @Query("DELETE FROM fsrs_card")
    suspend fun clearFsrsCards()

    @Query("DELETE FROM fsrs_review_log")
    suspend fun clearFsrsLogs()

    @Query("DELETE FROM mistake")
    suspend fun clearMistakes()

    @Query("DELETE FROM xp_event")
    suspend fun clearXpEvents()

    @Query("DELETE FROM wallet_tx")
    suspend fun clearWalletTx()

    @Query("DELETE FROM inventory")
    suspend fun clearInventory()

    @Query("DELETE FROM league_state")
    suspend fun clearLeagueState()

    @Query("DELETE FROM league_member")
    suspend fun clearLeagueMembers()

    @Query("DELETE FROM league_history")
    suspend fun clearLeagueHistory()

    @Query("DELETE FROM daily_quest")
    suspend fun clearDailyQuests()

    @Query("DELETE FROM achievement_progress")
    suspend fun clearAchievementProgress()

    @Query("DELETE FROM duel_result")
    suspend fun clearDuels()

    @Query("DELETE FROM activity_day")
    suspend fun clearActivityDays()

    @Query("DELETE FROM story_progress")
    suspend fun clearStoryProgress()
}

@Dao
interface StoryProgressDao {
    @Query("SELECT * FROM story_progress")
    fun observeAll(): Flow<List<StoryProgressEntity>>

    @Query("SELECT COUNT(*) FROM story_progress")
    suspend fun countCompleted(): Int

    @Query("SELECT COUNT(*) FROM story_progress")
    fun observeCompletedCount(): Flow<Int>

    @Query("SELECT * FROM story_progress WHERE storyId = :storyId")
    suspend fun get(storyId: String): StoryProgressEntity?

    @Upsert
    suspend fun upsert(progress: StoryProgressEntity)
}
