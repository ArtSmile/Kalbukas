package app.kalbukas.domain.engine.random

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class SplitMix64Test {
    @Test
    fun `matches the reference SplitMix64 sequence`() {
        // Reference values for seed 0 (Vigna, splitmix64.c).
        val rng = SplitMix64(0)
        assertThat(rng.nextLong()).isEqualTo(0xe220a8397b1dcdafuL.toLong())
        assertThat(rng.nextLong()).isEqualTo(0x6e789e6aa1b965f4uL.toLong())
    }

    @Test
    fun `same seed gives the same shuffle`() {
        val items = (1..10).toList()
        val a = SplitMix64(42).shuffled(items)
        val b = SplitMix64(42).shuffled(items)
        assertThat(a).isEqualTo(b)
        assertThat(a).containsExactlyElementsIn(items)
        assertThat(SplitMix64(43).shuffled(items)).isNotEqualTo(a)
    }

    @Test
    fun `bounded values stay in range`() {
        val rng = SplitMix64(7)
        repeat(1_000) {
            assertThat(rng.nextInt(5)).isIn(0..4)
            assertThat(rng.nextDouble()).isAtLeast(0.0)
        }
    }
}
