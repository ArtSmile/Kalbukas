package app.kalbukas.domain.engine.duel

import app.kalbukas.domain.model.BotArchetype
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class GhostTimelineTest {
    @Test
    fun `ghost timeline is deterministic and bounded inside duel duration`() {
        val a = GhostTimeline.generate(42L, tier = 3, archetype = BotArchetype.RIVAL)
        val b = GhostTimeline.generate(42L, tier = 3, archetype = BotArchetype.RIVAL)
        assertThat(a).isEqualTo(b)
        assertThat(a.events).isNotEmpty()
        assertThat(a.events.last().timeMs).isAtMost(GhostTimeline.DUEL_DURATION_MS)
        assertThat(a.events.zipWithNext().all { (x, y) -> y.timeMs > x.timeMs }).isTrue()
    }

    @Test
    fun `higher tier generates stronger ghost scores on average`() {
        val lowScores =
            (1..20).map {
                GhostTimeline
                    .generate(
                        it.toLong(),
                        tier = 1,
                        BotArchetype.STEADY,
                    ).scoreAt(120_000L)
            }
        val highScores =
            (1..20).map {
                GhostTimeline
                    .generate(
                        it.toLong(),
                        tier = 6,
                        BotArchetype.STEADY,
                    ).scoreAt(120_000L)
            }
        assertThat(highScores.average()).isGreaterThan(lowScores.average())
    }

    @Test
    fun `winner uses score first then earlier last correct timestamp`() {
        val timeline =
            GhostTimeline(
                durationMs = 120_000L,
                events = listOf(GhostAnswer(5_000L, true), GhostAnswer(10_000L, true)),
            )
        assertThat(timeline.playerWon(playerScore = 3, playerLastCorrectMs = 90_000L)).isTrue()
        assertThat(timeline.playerWon(playerScore = 1, playerLastCorrectMs = 1_000L)).isFalse()
        assertThat(timeline.playerWon(playerScore = 2, playerLastCorrectMs = 8_000L)).isTrue()
        assertThat(timeline.playerWon(playerScore = 2, playerLastCorrectMs = 12_000L)).isFalse()
    }
}
