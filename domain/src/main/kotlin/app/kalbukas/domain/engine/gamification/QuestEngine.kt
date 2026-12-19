package app.kalbukas.domain.engine.gamification

import app.kalbukas.domain.engine.random.SplitMix64
import app.kalbukas.domain.model.QuestDifficulty
import app.kalbukas.domain.model.QuestMetric
import app.kalbukas.domain.model.QuestTemplate
import java.time.LocalDate

data class GeneratedQuest(
    val slot: Int,
    val templateId: String,
    val target: Int,
)

/**
 * Deterministic daily quest generator and progress rules (SPEC.md §3.8, §5.5).
 * Always picks 3 quests per local date: 1 EASY, 1 MEDIUM, 1 HARD.
 */
object QuestEngine {
    fun generateForDate(
        date: LocalDate,
        templates: List<QuestTemplate>,
    ): List<GeneratedQuest> {
        if (templates.isEmpty()) return emptyList()
        val rng = SplitMix64(SplitMix64.seedOf("quests:$date"))
        val orderedDifficulties = listOf(QuestDifficulty.EASY, QuestDifficulty.MEDIUM, QuestDifficulty.HARD)
        return orderedDifficulties.mapIndexedNotNull { slot, difficulty ->
            val pool = templates.filter { it.difficulty == difficulty }.sortedBy { it.id }
            if (pool.isEmpty()) return@mapIndexedNotNull null
            val chosen = pool[rng.nextInt(pool.size)]
            val target = if (chosen.targets.isEmpty()) 1 else chosen.targets[rng.nextInt(chosen.targets.size)]
            GeneratedQuest(slot = slot, templateId = chosen.id, target = target)
        }
    }

    fun formatTitle(
        template: QuestTemplate,
        target: Int,
    ): String = template.textRu.replace("{n}", target.toString())

    /** Updates progress for a quest given an additive [delta] or a peak [candidate] value (for BEST_COMBO). */
    fun advanceProgress(
        metric: QuestMetric,
        current: Int,
        target: Int,
        delta: Int,
    ): Int =
        when (metric) {
            QuestMetric.BEST_COMBO -> maxOf(current, delta).coerceAtMost(target)
            else -> (current + delta).coerceAtLeast(current).coerceAtMost(target)
        }
}
