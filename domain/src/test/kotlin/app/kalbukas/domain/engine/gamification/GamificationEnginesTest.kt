package app.kalbukas.domain.engine.gamification

import app.kalbukas.domain.model.AchievementDefinition
import app.kalbukas.domain.model.AchievementMetric
import app.kalbukas.domain.model.DailyQuest
import app.kalbukas.domain.model.QuestBoard
import app.kalbukas.domain.model.QuestDifficulty
import app.kalbukas.domain.model.QuestMetric
import app.kalbukas.domain.model.QuestTemplate
import app.kalbukas.domain.model.StreakState
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class GamificationEnginesTest {
    @Test
    fun `streak increments on consecutive days and tracks longest`() {
        val day1 = LocalDate.of(2026, 12, 10)
        val s1 = StreakEngine.onActivity(StreakState(), day1, availableFreezes = 0)
        assertThat(s1.state).isEqualTo(StreakState(1, 1, "2026-12-10"))

        val s2 = StreakEngine.onActivity(s1.state, day1.plusDays(1), availableFreezes = 0)
        assertThat(s2.state).isEqualTo(StreakState(2, 2, "2026-12-11"))

        // Second activity on same day does not double-increment.
        val s2b = StreakEngine.onActivity(s2.state, day1.plusDays(1), availableFreezes = 0)
        assertThat(s2b.state).isEqualTo(s2.state)
    }

    @Test
    fun `streak consumes freeze when day missed and resets when freezes run out`() {
        val state = StreakState(current = 5, longest = 10, lastActiveDate = "2026-12-10")
        val twoDaysLater = LocalDate.of(2026, 12, 12) // missed 2026-12-11

        val frozen = StreakEngine.evaluateOnOpen(state, twoDaysLater, availableFreezes = 1)
        assertThat(frozen.freezesUsed).isEqualTo(1)
        assertThat(frozen.frozenDates).containsExactly(LocalDate.of(2026, 12, 11))
        assertThat(frozen.state.current).isEqualTo(5)
        assertThat(frozen.wasReset).isFalse()

        val afterActivity = StreakEngine.onActivity(state, twoDaysLater, availableFreezes = 1)
        assertThat(afterActivity.state.current).isEqualTo(6)
        assertThat(afterActivity.freezesUsed).isEqualTo(1)

        val reset = StreakEngine.evaluateOnOpen(state, twoDaysLater, availableFreezes = 0)
        assertThat(reset.wasReset).isTrue()
        assertThat(reset.state.current).isEqualTo(0)
        assertThat(reset.state.longest).isEqualTo(10)
    }

    @Test
    fun `quest generator deterministically picks one easy, one medium, and one hard quest`() {
        val templates =
            listOf(
                QuestTemplate("e1", QuestDifficulty.EASY, QuestMetric.XP_TODAY, listOf(30, 60), "Набери {n} XP"),
                QuestTemplate("e2", QuestDifficulty.EASY, QuestMetric.STORIES_COMPLETED, listOf(1), "История"),
                QuestTemplate("m1", QuestDifficulty.MEDIUM, QuestMetric.FSRS_REVIEWS, listOf(15), "Повтори {n}"),
                QuestTemplate("h1", QuestDifficulty.HARD, QuestMetric.DUELS_WON, listOf(1), "Дуэль"),
            )
        val date = LocalDate.of(2026, 12, 19)
        val q1 = QuestEngine.generateForDate(date, templates)
        val q2 = QuestEngine.generateForDate(date, templates)
        assertThat(q1).isEqualTo(q2)
        assertThat(q1).hasSize(3)
        assertThat(q1.map { it.slot }).containsExactly(0, 1, 2)

        assertThat(QuestEngine.advanceProgress(QuestMetric.XP_TODAY, 10, 30, 25)).isEqualTo(30)
        assertThat(QuestEngine.advanceProgress(QuestMetric.BEST_COMBO, 5, 10, 8)).isEqualTo(8)
        assertThat(QuestEngine.advanceProgress(QuestMetric.BEST_COMBO, 8, 10, 4)).isEqualTo(8)
    }

    @Test
    fun `achievement engine awards newly crossed tiers without duplicates`() {
        val def =
            AchievementDefinition(
                id = "ach.xp",
                order = 0,
                titleRu = "XP",
                descriptionRu = null,
                metric = AchievementMetric.TOTAL_XP,
                tiers = listOf(100, 500, 1000),
                rewardGintarai = listOf(10, 25, 50),
                icon = "bolt",
            )
        val first = AchievementEngine.evaluate(def, previousTierReached = 0, currentValue = 600)
        assertThat(first.newTierReached).isEqualTo(2)
        assertThat(first.rewardGintarai).isEqualTo(35)
        assertThat(first.newlyUnlocked).isTrue()

        val again = AchievementEngine.evaluate(def, previousTierReached = 2, currentValue = 700)
        assertThat(again.newTierReached).isEqualTo(2)
        assertThat(again.rewardGintarai).isEqualTo(0)
        assertThat(again.newlyUnlocked).isFalse()
    }

    @Test
    fun `quest board isAllDone requires all completed claimed and bonus granted for three quests`() {
        fun quest(
            slot: Int,
            completed: Boolean,
            claimed: Boolean,
        ) = DailyQuest(
            localDate = "2026-12-22",
            slot = slot,
            templateId = "t$slot",
            difficulty = QuestDifficulty.EASY,
            metric = QuestMetric.XP_TODAY,
            titleRu = "Quest $slot",
            target = 10,
            progress = if (completed) 10 else 5,
            rewardGintarai = 10,
            claimed = claimed,
        )

        val empty = QuestBoard("2026-12-22", emptyList(), allThreeBonus = 25, bonusClaimed = false)
        assertThat(empty.isAllDone).isFalse()

        val oneUnclaimed =
            QuestBoard(
                "2026-12-22",
                listOf(quest(0, true, true), quest(1, true, true), quest(2, true, false)),
                allThreeBonus = 25,
                bonusClaimed = false,
            )
        assertThat(oneUnclaimed.isAllDone).isFalse()

        val claimedNoBonus =
            QuestBoard(
                "2026-12-22",
                listOf(quest(0, true, true), quest(1, true, true), quest(2, true, true)),
                allThreeBonus = 25,
                bonusClaimed = false,
            )
        assertThat(claimedNoBonus.isAllDone).isFalse()

        val allDone = claimedNoBonus.copy(bonusClaimed = true)
        assertThat(allDone.isAllDone).isTrue()

        val twoDone =
            QuestBoard(
                "2026-12-22",
                listOf(quest(0, true, true), quest(1, true, true)),
                allThreeBonus = 25,
                bonusClaimed = false,
            )
        assertThat(twoDone.isAllDone).isTrue()
    }
}
