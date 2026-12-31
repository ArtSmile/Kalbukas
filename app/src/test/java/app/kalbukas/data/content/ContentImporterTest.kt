package app.kalbukas.data.content

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalbukas.data.content.dto.ExerciseDto
import app.kalbukas.data.content.dto.ManifestDto
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.entity.LessonProgressEntity
import app.kalbukas.inMemoryDatabase
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class ContentImporterTest {
    private lateinit var db: KalbukasDatabase
    private val realAssets = AndroidAssetSource(ApplicationProvider.getApplicationContext<Context>().assets)
    private val clock = Clock.fixed(Instant.parse("2026-12-21T08:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        db = inMemoryDatabase()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun importer(assets: AssetSource = realAssets) = ContentImporter(assets, db, clock, Dispatchers.IO)

    @Test
    fun `first sync imports every bundled file with the expected volume`() =
        runTest {
            val report = importer().sync()

            assertThat(report.skippedFiles).isEmpty()
            assertThat(report.upToDateFiles).isEmpty()
            assertThat(
                report.importedFiles,
            ).containsAtLeast(
                "u01",
                "u02",
                "u03",
                "u04",
                "u05",
                "u06",
                "u07",
                "u08",
                "u09",
                "u10",
                "u11",
                "u12",
                "u14",
                "u15",
                "u13",
                "s01",
                "s02",
                "s03",
                "s04",
                "s05",
                "s06",
                "s07",
                "s08",
                "cases",
                "case_drills",
            )
            val counts = db.contentDao().counts()
            assertThat(counts.units).isEqualTo(15)
            assertThat(counts.lessons).isEqualTo(60)
            assertThat(counts.exercises).isAtLeast(60 * 8)
            assertThat(counts.vocab).isAtLeast(580)
            assertThat(counts.stories).isEqualTo(8)
            assertThat(counts.cases).isEqualTo(7)
            assertThat(counts.drills).isAtLeast(140)
            assertThat(counts.leagues).isEqualTo(6)
            assertThat(counts.bots).isAtLeast(15)
            assertThat(counts.achievements).isAtLeast(12)
            assertThat(counts.questTemplates).isAtLeast(3)
            assertThat(counts.shopItems).isGreaterThan(0)
            assertThat(db.contentDao().getConfig(ContentImporter.CONFIG_BOT_BEHAVIOUR)).isNotNull()
            assertThat(db.contentDao().getConfig(ContentImporter.CONFIG_LEAGUE_RULES)).isNotNull()
        }

    @Test
    fun `every lesson has 8 to 12 exercises and every stored payload decodes back`() =
        runTest {
            importer().sync()

            val exercises = db.contentDao().getAllExercises()
            exercises.groupBy { it.lessonId }.forEach { (lessonId, list) ->
                assertWithMessage(lessonId).that(list.size).isIn(
                    com.google.common.collect.Range
                        .closed(8, 12),
                )
            }
            exercises.forEach { row ->
                val dto = ContentJson.decodeFromString(ExerciseDto.serializer(), row.payloadJson)
                assertThat(dto.id).isEqualTo(row.id)
                assertThat(typeOf(dto)).isEqualTo(row.type)
            }
        }

    @Test
    fun `second sync with unchanged manifest imports nothing`() =
        runTest {
            importer().sync()
            val unitsBefore = db.contentDao().observeUnits().first()

            val report = importer().sync()

            assertThat(report.importedFiles).isEmpty()
            assertThat(report.changed).isFalse()
            assertThat(report.upToDateFiles).hasSize(30)
            assertThat(db.contentDao().observeUnits().first()).isEqualTo(unitsBefore)
        }

    @Test
    fun `new module version is re-imported without touching user progress`() =
        runTest {
            importer().sync()
            db.lessonProgressDao().upsert(LessonProgressEntity("u01.l01", "COMPLETED", 0.9f, 1, clock.millis()))
            val exercisesBefore = db.contentDao().getExercises("u01.l01")
            val versionBefore =
                db
                    .contentDao()
                    .getAllMeta()
                    .first { it.fileId == "u01" }
                    .version

            val report = importer(bumpedVersion(fileId = "u01", newVersion = versionBefore + 1)).sync()

            assertThat(report.importedFiles).containsExactly("u01")
            assertThat(
                db
                    .contentDao()
                    .getAllMeta()
                    .first { it.fileId == "u01" }
                    .version,
            ).isEqualTo(versionBefore + 1)
            assertThat(db.contentDao().getExercises("u01.l01")).isEqualTo(exercisesBefore)
            assertThat(db.lessonProgressDao().get("u01.l01")?.completions).isEqualTo(1)
            assertThat(db.contentDao().counts().units).isEqualTo(15)
        }

    @Test
    fun `manifest from a newer schema is skipped instead of crashing`() =
        runTest {
            val futureAssets =
                AssetSource { path ->
                    val text = realAssets.readText(path)
                    if (path.endsWith(ContentImporter.MANIFEST)) withField(text, "schemaVersion", 99) else text
                }

            val report = importer(futureAssets).sync()

            assertThat(report.importedFiles).isEmpty()
            assertThat(report.skippedFiles).isNotEmpty()
            assertThat(db.contentDao().counts().units).isEqualTo(0)
        }

    @Test
    fun `manifest lists exactly the bundled curriculum files`() {
        val manifest = Json.decodeFromString<ManifestDto>(realAssets.readText("curriculum/manifest.json"))
        val files = (manifest.modules + manifest.stories + manifest.grammar + manifest.gamification).map { it.file }
        files.forEach { file -> assertThat(realAssets.readText("curriculum/$file")).isNotEmpty() }
        assertThat(files.toSet()).hasSize(files.size)
    }

    /** Serves the real assets, but with [fileId]'s version raised to [newVersion] in the manifest and file. */
    private fun bumpedVersion(
        fileId: String,
        newVersion: Int,
    ): AssetSource {
        val manifest = Json.decodeFromString<ManifestDto>(realAssets.readText("curriculum/manifest.json"))
        val file =
            (manifest.modules + manifest.stories + manifest.grammar + manifest.gamification)
                .first { it.id == fileId }
                .file
        val bumpedManifest =
            manifest.copy(
                modules = manifest.modules.map { if (it.id == fileId) it.copy(version = newVersion) else it },
            )
        return AssetSource { path ->
            when {
                path.endsWith(ContentImporter.MANIFEST) -> Json.encodeToString(ManifestDto.serializer(), bumpedManifest)
                path.endsWith(file) -> withField(realAssets.readText(path), "version", newVersion)
                else -> realAssets.readText(path)
            }
        }
    }

    private fun withField(json: String, key: String, value: Int): String {
        val obj = Json.parseToJsonElement(json).jsonObject
        return JsonObject(obj + (key to JsonPrimitive(value))).toString()
    }

    private fun typeOf(dto: ExerciseDto): String = dto.typeName()
}
