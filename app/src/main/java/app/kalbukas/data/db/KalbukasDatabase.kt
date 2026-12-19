package app.kalbukas.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import app.kalbukas.data.db.dao.BackupDao
import app.kalbukas.data.db.dao.ContentDao
import app.kalbukas.data.db.dao.FsrsDao
import app.kalbukas.data.db.dao.GamificationDao
import app.kalbukas.data.db.dao.LeagueDao
import app.kalbukas.data.db.dao.LessonProgressDao
import app.kalbukas.data.db.dao.MistakeDao
import app.kalbukas.data.db.dao.StoryProgressDao
import app.kalbukas.data.db.dao.WalletDao
import app.kalbukas.data.db.dao.XpDao
import app.kalbukas.data.db.entity.AchievementDefEntity
import app.kalbukas.data.db.entity.AchievementProgressEntity
import app.kalbukas.data.db.entity.ActivityDayEntity
import app.kalbukas.data.db.entity.BotProfileEntity
import app.kalbukas.data.db.entity.CaseDrillEntity
import app.kalbukas.data.db.entity.CaseInfoEntity
import app.kalbukas.data.db.entity.CheatSheetEntity
import app.kalbukas.data.db.entity.ContentConfigEntity
import app.kalbukas.data.db.entity.ContentMetaEntity
import app.kalbukas.data.db.entity.DailyQuestEntity
import app.kalbukas.data.db.entity.DuelResultEntity
import app.kalbukas.data.db.entity.ExerciseEntity
import app.kalbukas.data.db.entity.FsrsCardEntity
import app.kalbukas.data.db.entity.FsrsReviewLogEntity
import app.kalbukas.data.db.entity.InventoryEntity
import app.kalbukas.data.db.entity.LeagueDefEntity
import app.kalbukas.data.db.entity.LeagueHistoryEntity
import app.kalbukas.data.db.entity.LeagueMemberEntity
import app.kalbukas.data.db.entity.LeagueStateEntity
import app.kalbukas.data.db.entity.LessonEntity
import app.kalbukas.data.db.entity.LessonProgressEntity
import app.kalbukas.data.db.entity.MistakeEntity
import app.kalbukas.data.db.entity.QuestTemplateEntity
import app.kalbukas.data.db.entity.ShopItemEntity
import app.kalbukas.data.db.entity.StoryEntity
import app.kalbukas.data.db.entity.StoryLineEntity
import app.kalbukas.data.db.entity.StoryProgressEntity
import app.kalbukas.data.db.entity.StoryQuestionEntity
import app.kalbukas.data.db.entity.UnitEntity
import app.kalbukas.data.db.entity.VocabItemEntity
import app.kalbukas.data.db.entity.WalletTxEntity
import app.kalbukas.data.db.entity.XpEventEntity

@Database(
    version = 2,
    exportSchema = true,
    entities = [
        // content
        ContentMetaEntity::class, UnitEntity::class, LessonEntity::class, ExerciseEntity::class,
        VocabItemEntity::class, CheatSheetEntity::class, StoryEntity::class, StoryLineEntity::class,
        StoryQuestionEntity::class, CaseInfoEntity::class, CaseDrillEntity::class, BotProfileEntity::class,
        LeagueDefEntity::class, AchievementDefEntity::class, QuestTemplateEntity::class, ShopItemEntity::class,
        ContentConfigEntity::class,
        // user
        LessonProgressEntity::class, FsrsCardEntity::class, FsrsReviewLogEntity::class, MistakeEntity::class,
        XpEventEntity::class, WalletTxEntity::class, InventoryEntity::class, LeagueStateEntity::class,
        LeagueMemberEntity::class, LeagueHistoryEntity::class, DailyQuestEntity::class,
        AchievementProgressEntity::class, DuelResultEntity::class, ActivityDayEntity::class,
        StoryProgressEntity::class,
    ],
)
abstract class KalbukasDatabase : RoomDatabase() {
    abstract fun contentDao(): ContentDao

    abstract fun lessonProgressDao(): LessonProgressDao

    abstract fun fsrsDao(): FsrsDao

    abstract fun mistakeDao(): MistakeDao

    abstract fun xpDao(): XpDao

    abstract fun walletDao(): WalletDao

    abstract fun leagueDao(): LeagueDao

    abstract fun gamificationDao(): GamificationDao

    abstract fun storyProgressDao(): StoryProgressDao

    abstract fun backupDao(): BackupDao

    companion object {
        const val NAME = "kalbukas.db"
    }
}
