package app.kalbukas.domain.engine.lesson

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class HeartsPolicyTest {
    private val t0 = Instant.parse("2026-12-19T10:00:00Z")

    @Test
    fun `first launch starts full`() {
        assertThat(HeartsPolicy.current(null, t0)).isEqualTo(HeartsState(5, t0))
    }

    @Test
    fun `one heart comes back every 30 minutes`() {
        val state = HeartsState(1, t0)
        assertThat(HeartsPolicy.current(state, t0.plus(Duration.ofMinutes(29))).hearts).isEqualTo(1)
        val later = HeartsPolicy.current(state, t0.plus(Duration.ofMinutes(65)))
        assertThat(later).isEqualTo(HeartsState(3, t0.plus(Duration.ofMinutes(60))))
        assertThat(HeartsPolicy.current(state, t0.plus(Duration.ofHours(5))).hearts).isEqualTo(5)
    }

    @Test
    fun `clock going back changes nothing`() {
        val state = HeartsState(2, t0)
        assertThat(HeartsPolicy.current(state, t0.minus(Duration.ofHours(1)))).isEqualTo(state)
    }

    @Test
    fun `losing hearts from full starts the refill clock`() {
        val full = HeartsState(5, t0)
        val now = t0.plus(Duration.ofMinutes(10))
        assertThat(HeartsPolicy.afterSession(full, 3, now)).isEqualTo(HeartsState(3, now))
        val partial = HeartsState(4, t0)
        assertThat(HeartsPolicy.afterSession(partial, 2, now)).isEqualTo(HeartsState(2, t0))
        assertThat(HeartsPolicy.afterSession(partial, 4, now)).isEqualTo(partial)
    }
}
