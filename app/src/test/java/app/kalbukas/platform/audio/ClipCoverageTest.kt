package app.kalbukas.platform.audio

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalbukas.data.content.AndroidAssetSource
import app.kalbukas.data.content.ContentImporter
import app.kalbukas.data.repository.CaseLabRepositoryImpl
import app.kalbukas.data.repository.LessonRepositoryImpl
import app.kalbukas.data.repository.StoryRepositoryImpl
import app.kalbukas.domain.audio.StoryVoices
import app.kalbukas.domain.engine.gamification.DomainEventBus
import app.kalbukas.domain.model.CheatSheetBlock
import app.kalbukas.domain.model.ClozeExercise
import app.kalbukas.domain.model.DialogueChoiceExercise
import app.kalbukas.domain.model.Direction
import app.kalbukas.domain.model.ListenExercise
import app.kalbukas.domain.model.MatchPairsExercise
import app.kalbukas.domain.model.ShadowingExercise
import app.kalbukas.domain.model.TranslateExercise
import app.kalbukas.domain.model.WordBankExercise
import app.kalbukas.domain.model.toExercise
import app.kalbukas.inMemoryDatabase
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock

/**
 * Every phrase the lesson screens can play has a bundled Ingutė clip, and every clip file in the index exists.
 * Guards the contract between `tools/audio/render.py` and the app (SPEC.md ADR-3).
 */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class ClipCoverageTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val assets = AndroidAssetSource(context.assets)
    private val index = ClipIndex(assets)

    @Test
    fun `every playable lesson phrase has a clip`() =
        runTest {
            val db = inMemoryDatabase()
            ContentImporter(assets, db, Clock.systemUTC(), Dispatchers.IO).sync()
            val repository = LessonRepositoryImpl(db.contentDao())
            val phrases = mutableSetOf<String>()
            db.contentDao().observeLessons().first().forEach { lesson ->
                repository.getLesson(lesson.id)!!.exercises.forEach { e ->
                    when (e) {
                        is WordBankExercise -> {
                            phrases += if (e.direction == Direction.LT_RU) e.prompt else e.answer.joinToString(" ")
                        }

                        is TranslateExercise -> {
                            phrases += if (e.direction == Direction.LT_RU) e.prompt else e.accepted.first()
                        }

                        is ClozeExercise -> {
                            phrases += e.solved
                        }

                        is ListenExercise -> {
                            phrases += e.lt
                        }

                        is MatchPairsExercise -> {
                            phrases += e.pairs.map { it.first }
                        }

                        is DialogueChoiceExercise -> {
                            phrases += e.context.map { it.lt } + e.options.map { it.lt }
                        }

                        is ShadowingExercise -> {
                            phrases += e.lt
                        }
                    }
                }
            }
            db.contentDao().observeUnits().first().forEach { unit ->
                repository
                    .getCheatSheet(unit.id)!!
                    .pages
                    .flatMap { it.blocks }
                    .filterIsInstance<CheatSheetBlock.Example>()
                    .forEach { phrases += it.lt }
            }
            val stories = StoryRepositoryImpl(db, Clock.systemUTC(), DomainEventBus())
            db.contentDao().observeStories().first().forEach { row ->
                stories.getStory(row.id)!!.lines.forEach { line ->
                    val voice = StoryVoices.voiceForSpeaker(line.speaker)
                    assertWithMessage("story ${row.id} ${line.id} voice=$voice clip for «${line.lt}»")
                        .that(index.hasExactClip(line.lt, voice))
                        .isTrue()
                    phrases += line.tokens.filter { it.isWord }.map { it.text }
                }
            }
            CaseLabRepositoryImpl(db.contentDao()).drills(null).forEach { phrases += it.toExercise().solved }
            db.close()
            phrases.forEach { assertWithMessage("clip for «$it»").that(index.assetPath(it)).isNotNull() }
            assertWithMessage("phrases checked").that(phrases.size).isGreaterThan(200)
        }

    @Test
    fun `every indexed clip file exists`() {
        assertWithMessage("index size").that(index.size).isGreaterThan(0)
        val sample = index.assetPath("Labas rytas!")!!
        assertWithMessage(sample).that(context.assets.open(sample).use { it.available() }).isGreaterThan(0)
        index.assetPaths.forEach { path ->
            val bytes = context.assets.open(path).use { it.readBytes() }
            // Ogg pages start with "OggS".
            assertWithMessage(path).that(String(bytes, 0, OGG_MAGIC.length, Charsets.US_ASCII)).isEqualTo(OGG_MAGIC)
        }
    }

    private companion object {
        const val OGG_MAGIC = "OggS"
    }
}
