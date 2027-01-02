package app.kalbukas.data.db

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalbukas.data.db.migrations.ALL_MIGRATIONS
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * Builds the database exactly as schema v1 (`app/schemas/…/1.json`) describes it, fills user data, then opens it
 * with the current Room database. Room checks every table against the current schema after the migration, so a
 * migration that leaves anything different fails here (CLAUDE.md, rule 7).
 */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "migration-test.db"

    @Before
    fun setUp() {
        context.deleteDatabase(name)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(name)
    }

    @Test
    fun `v1 to v4 keeps cards and progress, adds story progress, unit standalone, and indices`() =
        runTest {
            createVersion1 { db ->
                db.execSQL(
                    "INSERT INTO fsrs_card (id, vocabId, userLemma, contextLt, contextRu, highlight, state, " +
                        "due, stability, difficulty, elapsedDays, scheduledDays, reps, lapses, step, lastReview, " +
                        "createdAt) VALUES ('v.kava', 'v.kava', NULL, 'Kava skani.', 'Кофе вкусный.', " +
                        "'[\"Kava\"]', 'REVIEW', 1000, 4.5, 5.2, 4, 4, 2, 0, 0, 900, 100)",
                )
                db.execSQL("INSERT INTO lesson_progress VALUES ('u01.l01', 'COMPLETED', 0.9, 1, 500)")
                db.execSQL("INSERT INTO unit VALUES ('u01', 1, 'A1', 'Sveiki!', 'Приветствия', 'wave')")
            }

            val db =
                Room
                    .databaseBuilder(context, KalbukasDatabase::class.java, name)
                    .addMigrations(*ALL_MIGRATIONS)
                    .allowMainThreadQueries()
                    .build()
            val card = db.fsrsDao().getCard("v.kava")!!
            assertThat(card.stability).isEqualTo(4.5)
            assertThat(card.userRu).isNull()
            assertThat(db.lessonProgressDao().get("u01.l01")!!.completions).isEqualTo(1)
            assertThat(db.storyProgressDao().get("s01")).isNull()
            assertThat(db.contentDao().getUnit("u01")!!.standalone).isFalse()
            db.close()
        }

    private fun createVersion1(fill: (androidx.sqlite.db.SupportSQLiteDatabase) -> Unit) {
        val schema = Json.parseToJsonElement(File(SCHEMA_DIR, "1.json").readText()).jsonObject
        val database = schema.getValue("database").jsonObject
        val statements =
            database.getValue("entities").jsonArray.flatMap { entity ->
                val e = entity.jsonObject
                val table = e.getValue("tableName").jsonPrimitive.content
                listOf(
                    e
                        .getValue("createSql")
                        .jsonPrimitive.content
                        .replace("\${TABLE_NAME}", table),
                ) +
                    e["indices"]?.jsonArray.orEmpty().map {
                        it.jsonObject
                            .getValue("createSql")
                            .jsonPrimitive.content
                            .replace("\${TABLE_NAME}", table)
                    }
            } + database.getValue("setupQueries").jsonArray.map { it.jsonPrimitive.content }
        val config =
            SupportSQLiteOpenHelper.Configuration
                .builder(context)
                .name(name)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(1) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            // setupQueries also write v1's identity hash into room_master_table.
                            statements.forEach(db::execSQL)
                        }

                        override fun onUpgrade(
                            db: androidx.sqlite.db.SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = Unit
                    },
                ).build()
        FrameworkSQLiteOpenHelperFactory().create(config).use { helper -> fill(helper.writableDatabase) }
    }

    private companion object {
        val SCHEMA_DIR = File("schemas/app.kalbukas.data.db.KalbukasDatabase")
    }
}
