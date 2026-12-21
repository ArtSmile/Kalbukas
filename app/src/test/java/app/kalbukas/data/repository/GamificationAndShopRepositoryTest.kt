package app.kalbukas.data.repository

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalbukas.data.content.AndroidAssetSource
import app.kalbukas.data.content.ContentImporter
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.entity.ActivityDayEntity
import app.kalbukas.data.db.entity.DailyQuestEntity
import app.kalbukas.data.db.entity.LessonProgressEntity
import app.kalbukas.data.db.entity.MistakeEntity
import app.kalbukas.data.db.entity.WalletTxEntity
import app.kalbukas.data.db.entity.XpEventEntity
import app.kalbukas.domain.engine.gamification.DomainEventBus
import app.kalbukas.domain.engine.lesson.HeartsPolicy
import app.kalbukas.domain.engine.lesson.HeartsState
import app.kalbukas.domain.model.DomainEvent
import app.kalbukas.domain.model.LocalCalendar
import app.kalbukas.domain.model.PurchaseResult
import app.kalbukas.domain.model.StreakState
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.model.WeekDayStatus
import app.kalbukas.domain.model.XpSource
import app.kalbukas.domain.repository.HeartsRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.repository.StreakRepository
import app.kalbukas.inMemoryDatabase
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class GamificationAndShopRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val t1 = Instant.parse("2026-12-16T10:00:00Z") // Wednesday W51
    private val t2 = Instant.parse("2026-12-22T10:00:00Z") // Tuesday W52
    private val clock = Clock.fixed(t1, ZoneOffset.UTC)
    private lateinit var db: KalbukasDatabase
    private lateinit var settings: FakeSettings
    private lateinit var hearts: FakeHearts
    private lateinit var streak: FakeStreak
    private lateinit var eventBus: DomainEventBus

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        settings = FakeSettings()
        hearts = FakeHearts(HeartsState(2, t1))
        streak = FakeStreak()
        eventBus = DomainEventBus()
        runBlocking { ContentImporter(AndroidAssetSource(context.assets), db, clock, Dispatchers.IO).sync() }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `league sync creates 16 members, is idempotent, and finalizes ended week`() =
        runBlocking {
            val repo = LeagueRepositoryImpl(db, clock, eventBus)
            val snap1 = repo.sync(t1)
            assertThat(snap1.standings).hasSize(16)
            assertThat(snap1.weekId).isEqualTo("2026-W51")

            val snap1Repeat = repo.sync(t1)
            assertThat(snap1Repeat.standings).isEqualTo(snap1.standings)

            // Move into next week: W51 finalizes and W52 group is created.
            val snap2 = repo.sync(t2)
            assertThat(snap2.weekId).isEqualTo("2026-W52")
            assertThat(snap2.history).hasSize(1)
            assertThat(snap2.history.first().weekId).isEqualTo("2026-W51")
        }

    @Test
    fun `shop enforces balance, max freezes, heart refill, and excludes themes and accessories`() =
        runBlocking {
            val shop = ShopRepositoryImpl(db, hearts, clock)
            val ids = shop.observeCatalog().first().map { it.item.id }

            assertThat(ids).doesNotContain("theme.baltic_night")
            assertThat(ids).doesNotContain("theme.linen_meadow")
            assertThat(ids).doesNotContain("acc.hat_straw")
            assertThat(ids).doesNotContain("acc.crown_oak")
            assertThat(ids).doesNotContain("acc.scarf_amber")
            assertThat(ids).doesNotContain("acc.glasses_round")

            assertThat(shop.buy("shop.freeze", t1)).isEqualTo(PurchaseResult.NotEnoughGintarai)

            db.walletDao().insertTx(
                WalletTxEntity(delta = 1_500, reason = "TEST", refId = null, at = t1.toEpochMilli()),
            )

            assertThat(shop.buy("shop.freeze", t1)).isInstanceOf(PurchaseResult.Success::class.java)
            assertThat(shop.buy("shop.freeze", t1)).isInstanceOf(PurchaseResult.Success::class.java)
            assertThat(shop.buy("shop.freeze", t1)).isEqualTo(PurchaseResult.MaxOwnedReached)

            assertThat(shop.buy("shop.hearts", t1)).isInstanceOf(PurchaseResult.Success::class.java)
            assertThat(hearts.load()?.hearts).isEqualTo(HeartsPolicy.MAX_HEARTS)
            assertThat(shop.buy("shop.hearts", t1)).isEqualTo(PurchaseResult.HeartsAlreadyFull)

            assertThat(shop.buy("theme.baltic_night", t1)).isEqualTo(PurchaseResult.ItemNotFound)
            assertThat(shop.buy("acc.hat_straw", t1)).isEqualTo(PurchaseResult.ItemNotFound)
        }

    @Test
    fun `claiming all three daily quests grants the bonus exactly once`() =
        runBlocking {
            val repo = GamificationRepositoryImpl(db, streak, settings, hearts, eventBus, clock)
            repo.refreshDaily(t1)
            val today = LocalCalendar.localDate(t1, ZoneOffset.UTC).toString()
            val rows = db.gamificationDao().getQuests(today)
            assertThat(rows).hasSize(3)
            // Mark all 3 complete.
            db.gamificationDao().upsertQuests(rows.map { it.copy(progress = it.target) })

            val r0 = repo.claimQuest(0, t1)
            val r1 = repo.claimQuest(1, t1)
            val r2 = repo.claimQuest(2, t1)
            assertThat(r0).isEqualTo(10)
            assertThat(r1).isEqualTo(15)
            // Third claim includes the +15 all-three bonus.
            assertThat(r2).isEqualTo(35)
            assertThat(db.walletDao().getBalance()).isEqualTo(60)
            // Re-claiming yields 0.
            assertThat(repo.claimQuest(2, t1)).isEqualTo(0)
        }

    @Test
    fun `profile calendar covers current month and streak splash triggers once per day`() =
        runBlocking {
            val repo = GamificationRepositoryImpl(db, streak, settings, hearts, eventBus, clock)
            repo.refreshDaily(t1)

            val stats = repo.observeProfileStats().first()
            assertThat(stats.todayDate).isEqualTo("2026-12-16")
            assertThat(stats.activityDays).hasSize(31)
            assertThat(stats.activityDays.first().localDate).isEqualTo("2026-12-01")
            assertThat(stats.activityDays.last().localDate).isEqualTo("2026-12-31")

            assertThat(repo.streakCelebration.value).isNull()
            eventBus.publish(DomainEvent.XpGained(10, XpSource.LESSON, t1))
            val deadline = System.currentTimeMillis() + 2_000
            while (repo.streakCelebration.value == null && System.currentTimeMillis() < deadline) {
                kotlinx.coroutines.delay(15)
            }
            val first = repo.streakCelebration.value
            assertThat(first).isNotNull()
            assertThat(first!!.streakDays).isEqualTo(1)
            assertThat(first.hoursLeftToday).isEqualTo(14)
            assertThat(first.weekDays.first { it.dayOfWeek == 3 }.status).isEqualTo(WeekDayStatus.TODAY_DONE)

            repo.dismissStreakCelebration()
            eventBus.publish(DomainEvent.XpGained(15, XpSource.REVIEW, t1.plusSeconds(60)))
            kotlinx.coroutines.delay(120)
            assertThat(repo.streakCelebration.value).isNull()
        }

    @Test
    fun `resetProgress clears all user progress while preserving settings and curriculum`() =
        runBlocking {
            val repo = GamificationRepositoryImpl(db, streak, settings, hearts, eventBus, clock)
            settings.update { it.copy(themeMode = ThemeMode.DARK, dailyGoalXp = 50, onboardingDone = true) }
            streak.update { StreakState(current = 4, longest = 9, lastActiveDate = "2026-12-16") }
            db.lessonProgressDao().upsert(LessonProgressEntity("u01.l01", "COMPLETED", 1f, 1, t1.toEpochMilli()))
            db.xpDao().insertEvent(
                XpEventEntity(
                    amount = 40,
                    multiplier = 1.0,
                    source = "LESSON",
                    weekId = "2026-W51",
                    localDate = "2026-12-16",
                    at = t1.toEpochMilli(),
                ),
            )
            db.xpDao().upsertDay(ActivityDayEntity("2026-12-16", 40, 1, 0, false))
            db.walletDao().insertTx(WalletTxEntity(delta = 200, reason = "TEST", refId = null, at = t1.toEpochMilli()))
            db.mistakeDao().insert(
                MistakeEntity(
                    exerciseId = "u01.l01.e01",
                    drillId = null,
                    grammarTag = null,
                    vocabRefsJson = "[]",
                    userAnswer = "a",
                    expected = "b",
                    createdAt = t1.toEpochMilli(),
                    fixedAt = null,
                    fixCount = 0,
                ),
            )

            repo.resetProgress(t1)

            assertThat(db.xpDao().getTotalXp()).isEqualTo(0)
            assertThat(db.lessonProgressDao().countCompleted()).isEqualTo(0)
            assertThat(db.mistakeDao().getOpen()).isEmpty()
            assertThat(db.walletDao().getBalance()).isEqualTo(0)
            assertThat(streak.streak.first()).isEqualTo(StreakState())
            assertThat(hearts.load()).isNull()
            assertThat(repo.streakCelebration.value).isNull()

            val today = LocalCalendar.localDate(t1, ZoneOffset.UTC).toString()
            val freshQuests = db.gamificationDao().getQuests(today)
            assertThat(freshQuests).hasSize(3)
            assertThat(freshQuests.all { it.progress == 0 && !it.claimed }).isTrue()
            assertThat(db.contentDao().counts().units).isEqualTo(12)

            val savedSettings = settings.settings.first()
            assertThat(savedSettings.themeMode).isEqualTo(ThemeMode.DARK)
            assertThat(savedSettings.dailyGoalXp).isEqualTo(50)
            assertThat(savedSettings.onboardingDone).isTrue()
        }

    private class FakeSettings : SettingsRepository {
        private val flow = MutableStateFlow(UserSettings())
        override val settings = flow

        override suspend fun update(transform: (UserSettings) -> UserSettings) {
            flow.value = transform(flow.value)
        }
    }

    private class FakeHearts(initial: HeartsState?) : HeartsRepository {
        private var state = initial

        override suspend fun load() = state

        override suspend fun save(state: HeartsState) {
            this.state = state
        }

        override suspend fun clear() {
            this.state = null
        }
    }

    private class FakeStreak : StreakRepository {
        private val flow = MutableStateFlow(StreakState())
        override val streak = flow

        override suspend fun update(transform: (StreakState) -> StreakState) {
            flow.value = transform(flow.value)
        }
    }
}
