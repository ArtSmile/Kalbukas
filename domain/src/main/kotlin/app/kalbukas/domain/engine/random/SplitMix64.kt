package app.kalbukas.domain.engine.random

/**
 * Small seedable generator (SplitMix64). Engines use it instead of [kotlin.random.Random.Default] so the same seed
 * always gives the same order of tiles, bots and fuzz (CLAUDE.md, rule 6).
 */
class SplitMix64(seed: Long) {
    private var state = seed

    fun nextLong(): Long {
        state += GOLDEN_GAMMA
        var z = state
        z = (z xor (z ushr 30)) * MIX_1
        z = (z xor (z ushr 27)) * MIX_2
        return z xor (z ushr 31)
    }

    /** Uniform integer in `[0, bound)`. */
    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        return ((nextLong() ushr 1) % bound).toInt()
    }

    /** Uniform double in `[0, 1)`. */
    fun nextDouble(): Double = (nextLong() ushr DOUBLE_SHIFT) * DOUBLE_UNIT

    /** Fisher–Yates shuffle into a new list. */
    fun <T> shuffled(items: List<T>): List<T> {
        val result = items.toMutableList()
        for (i in result.lastIndex downTo 1) {
            val j = nextInt(i + 1)
            val tmp = result[i]
            result[i] = result[j]
            result[j] = tmp
        }
        return result
    }

    companion object {
        private const val GOLDEN_GAMMA = -0x61c8864680b583ebL
        private const val MIX_1 = -0x40a7b892e31b1a47L
        private const val MIX_2 = -0x6b2fb644ecceee15L
        private const val DOUBLE_SHIFT = 11
        private const val DOUBLE_UNIT = 1.0 / (1L shl 53)

        /** Stable seed from text: [String.hashCode] is specified by the JLS, so it is the same on every device. */
        fun seedOf(
            text: String,
            salt: Int = 0,
        ): Long = text.hashCode().toLong() * 31 + salt
    }
}
