package app.kalbukas.data.backup

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalbukas.data.db.entity.ActivityDayEntity
import app.kalbukas.data.db.entity.LessonProgressEntity
import app.kalbukas.data.db.entity.StoryProgressEntity
import app.kalbukas.data.db.entity.WalletTxEntity
import app.kalbukas.data.db.entity.XpEventEntity
import app.kalbukas.domain.engine.lesson.HeartsState
import app.kalbukas.domain.model.AnswerStrictness
import app.kalbukas.domain.model.StreakState
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.repository.HeartsRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.repository.StreakRepository
import app.kalbukas.inMemoryDatabase
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class BackupManagerTest {
    private val now = Instant.parse("2026-12-19T12:00:00Z")

    @Test
    fun `export and import round trip restores user tables, settings, streak and hearts`() =
        runBlocking {
            val db1 = inMemoryDatabase()
            val settings1 =
                FakeSettings(
                    UserSettings(
                        answerStrictness = AnswerStrictness.STRICT,
                        themeMode = ThemeMode.DARK,
                        autoCheckUpdates = false,
                    ),
                )
            val streak1 = FakeStreak(StreakState(7, 14, "2026-12-19"))
            val hearts1 = FakeHearts(HeartsState(3, now))
            db1.lessonProgressDao().upsert(LessonProgressEntity("u01.l01", "COMPLETED", 1.0f, 2, 100L))
            db1.walletDao().insertTx(WalletTxEntity(delta = 120, reason = "LESSON", refId = "u01.l01", at = 100L))
            db1.xpDao().insertEvent(
                XpEventEntity(
                    amount = 25,
                    source = "LESSON",
                    multiplier = 1.0,
                    at = 100L,
                    localDate = "2026-12-19",
                    weekId = "2026-W51",
                ),
            )
            db1.xpDao().upsertDay(ActivityDayEntity("2026-12-19", 25, 1, 0, false))
            db1.storyProgressDao().upsert(StoryProgressEntity("s01", 1, 3, 200L))

            val manager1 = BackupManager(db1, settings1, streak1, hearts1)
            val json = manager1.exportJson(now)
            assertThat(BackupManager.suggestedFileName(now, ZoneOffset.UTC)).isEqualTo("kalbukas-backup-20261219.json")
            db1.close()

            val db2 = inMemoryDatabase()
            val settings2 = FakeSettings(UserSettings())
            val streak2 = FakeStreak(StreakState())
            val hearts2 = FakeHearts(null)
            val manager2 = BackupManager(db2, settings2, streak2, hearts2)

            assertThat(manager2.importJson(json)).isEqualTo(BackupImportResult.Success)
            assertThat(db2.lessonProgressDao().get("u01.l01")?.completions).isEqualTo(2)
            assertThat(db2.walletDao().getBalance()).isEqualTo(120)
            assertThat(db2.xpDao().getTotalXp()).isEqualTo(25)
            assertThat(db2.storyProgressDao().get("s01")?.bestCorrect).isEqualTo(3)
            assertThat(settings2.settings.first().answerStrictness).isEqualTo(AnswerStrictness.STRICT)
            assertThat(settings2.settings.first().themeMode).isEqualTo(ThemeMode.DARK)
            assertThat(settings2.settings.first().autoCheckUpdates).isFalse()
            assertThat(streak2.streak.first()).isEqualTo(StreakState(7, 14, "2026-12-19"))
            assertThat(hearts2.load()?.hearts).isEqualTo(3)
            db2.close()
        }

    @Test
    fun `invalid or unsupported schema does not wipe existing progress`() =
        runBlocking {
            val db = inMemoryDatabase()
            db.walletDao().insertTx(WalletTxEntity(delta = 75, reason = "LESSON", refId = null, at = 1L))
            val manager = BackupManager(db, FakeSettings(UserSettings()), FakeStreak(StreakState()), FakeHearts(null))

            assertThat(manager.importJson("{bad")).isInstanceOf(BackupImportResult.Invalid::class.java)
            assertThat(
                manager.importJson(
                    """{"backupSchema":99,"appVersion":"9","createdAt":"x","dbVersion":2,"tables":{},"settings":{"answerStrictness":"SOFT","showStress":false,"ttsSpeed":1.0,"slowSpeed":0.7,"autoplayAudio":true,"challengeMode":false,"dailyGoalXp":20,"reminderMinuteOfDay":1140,"notificationsEnabled":true,"themeMode":"SYSTEM","colorTheme":"default","speakingEnabled":true,"onboardingDone":false},"streak":{"current":0,"longest":0}}""",
                ),
            ).isInstanceOf(BackupImportResult.Invalid::class.java)
            assertThat(db.walletDao().getBalance()).isEqualTo(75)
            db.close()
        }

    private class FakeSettings(initial: UserSettings) : SettingsRepository {
        private val flow = MutableStateFlow(initial)
        override val settings = flow

        override suspend fun update(transform: (UserSettings) -> UserSettings) {
            flow.value = transform(flow.value)
        }
    }

    private class FakeStreak(initial: StreakState) : StreakRepository {
        private val flow = MutableStateFlow(initial)
        override val streak = flow

        override suspend fun update(transform: (StreakState) -> StreakState) {
            flow.value = transform(flow.value)
        }
    }

    private class FakeHearts(initial: HeartsState?) : HeartsRepository {
        private var state = initial

        override suspend fun load() = state

        override suspend fun save(state: HeartsState) {
            this.state = state
        }
    }
}
