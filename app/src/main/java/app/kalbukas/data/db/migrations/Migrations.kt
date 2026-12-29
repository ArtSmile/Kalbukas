package app.kalbukas.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v1 → v2 (Phase 3): translation for story-word cards and the table of stories read. */
val MIGRATION_1_2 =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `fsrs_card` ADD COLUMN `userRu` TEXT")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `story_progress` (`storyId` TEXT NOT NULL, " +
                    "`completions` INTEGER NOT NULL, `bestCorrect` INTEGER NOT NULL, " +
                    "`lastCompletedAt` INTEGER NOT NULL, PRIMARY KEY(`storyId`))",
            )
        }
    }

/** v2 → v3: marks independent standalone modules (e.g. Constitution exam prep). */
val MIGRATION_2_3 =
    object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `unit` ADD COLUMN `standalone` INTEGER NOT NULL DEFAULT 0")
        }
    }

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
