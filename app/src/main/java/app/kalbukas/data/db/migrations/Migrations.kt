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

/** v3 → v4: composite indices for hot FSRS, review log, wallet, and unit-delete queries. */
val MIGRATION_3_4 =
    object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_exercise_unitId` ON `exercise` (`unitId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_fsrs_card_state_due` ON `fsrs_card` (`state`, `due`)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_fsrs_card_state_createdAt` ON `fsrs_card` (`state`, `createdAt`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_fsrs_review_log_state_reviewedAt` " +
                    "ON `fsrs_review_log` (`state`, `reviewedAt`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_wallet_tx_reason_refId` ON `wallet_tx` (`reason`, `refId`)",
            )
        }
    }

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
