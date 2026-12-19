package app.kalbukas.domain.engine.lesson

import kotlin.math.roundToInt

/** XP and Gintarai rules for one session (SPEC.md §5.3). */
object Rewards {
    const val LESSON_XP = 15
    const val PERFECT_BONUS_XP = 5
    const val COMBO_MIN_STREAK = 3
    const val COMBO_MAX_XP = 5
    const val MISTAKE_FIX_XP = 1
    const val MISTAKES_MAX_XP = 10
    const val CHALLENGE_MULTIPLIER = 1.25
    const val BOOSTER_MULTIPLIER = 2.0
    const val DRILL_XP = 1
    const val DRILL_MAX_XP = 10
    const val REVIEW_CARD_XP = 1
    const val REVIEW_MAX_XP = 20
    const val STORY_XP = 10
    const val DUEL_WIN_XP = 15
    const val DUEL_LOSS_XP = 5
    const val LESSON_GINTARAI = 5
    const val PERFECT_BONUS_GINTARAI = 5

    fun multiplier(
        challengeMode: Boolean,
        boosterActive: Boolean,
    ): Double =
        (if (challengeMode) CHALLENGE_MULTIPLIER else 1.0) *
            (if (boosterActive) BOOSTER_MULTIPLIER else 1.0)

    fun lessonXp(
        perfect: Boolean,
        comboXp: Int,
        multiplier: Double,
    ): XpBreakdown {
        val base = LESSON_XP
        val bonus = if (perfect) PERFECT_BONUS_XP else 0
        val combo = comboXp.coerceIn(0, COMBO_MAX_XP)
        return XpBreakdown(base, bonus, combo, multiplier, ((base + bonus + combo) * multiplier).roundToInt())
    }

    fun mistakesXp(
        fixed: Int,
        multiplier: Double,
    ): XpBreakdown {
        val base = (fixed * MISTAKE_FIX_XP).coerceAtMost(MISTAKES_MAX_XP)
        return XpBreakdown(base, 0, 0, multiplier, (base * multiplier).roundToInt())
    }

    /** Case drills: 1 XP per first-try correct answer, at most 10 per session. */
    fun drillXp(
        correct: Int,
        multiplier: Double,
    ): XpBreakdown {
        val base = (correct * DRILL_XP).coerceAtMost(DRILL_MAX_XP)
        return XpBreakdown(base, 0, 0, multiplier, (base * multiplier).roundToInt())
    }

    /** Smart review: 1 XP per card rated, at most 20 per session. */
    fun reviewXp(cards: Int): Int = (cards * REVIEW_CARD_XP).coerceIn(0, REVIEW_MAX_XP)

    fun lessonGintarai(perfect: Boolean): Int = LESSON_GINTARAI + if (perfect) PERFECT_BONUS_GINTARAI else 0
}

data class XpBreakdown(
    val base: Int,
    val perfectBonus: Int,
    val combo: Int,
    val multiplier: Double,
    val total: Int,
)
