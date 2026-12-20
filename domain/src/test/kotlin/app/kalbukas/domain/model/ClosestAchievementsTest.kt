package app.kalbukas.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ClosestAchievementsTest {
    private fun achievement(
        id: String,
        order: Int,
        value: Long,
        tiers: List<Int>,
        tierReached: Int,
    ) = AchievementStatus(
        definition =
            AchievementDefinition(
                id = id,
                order = order,
                titleRu = id,
                descriptionRu = null,
                metric = AchievementMetric.TOTAL_XP,
                tiers = tiers,
                rewardGintarai = listOf(10, 20, 30),
                icon = null,
            ),
        value = value,
        tierReached = tierReached,
        unlockedAt = null,
    )

    @Test
    fun `sorts incomplete by highest ratio then smallest remaining then order`() {
        val items =
            listOf(
                achievement("low", order = 1, value = 10, tiers = listOf(100), tierReached = 0),
                achievement("half_big", order = 2, value = 50, tiers = listOf(100), tierReached = 0),
                achievement("half_small", order = 3, value = 5, tiers = listOf(10), tierReached = 0),
                achievement("almost", order = 4, value = 9, tiers = listOf(10), tierReached = 0),
                achievement("maxed", order = 5, value = 100, tiers = listOf(100), tierReached = 1),
            )

        val picked = selectClosestAchievements(items, limit = 3)
        assertThat(picked.map { it.definition.id })
            .containsExactly("almost", "half_small", "half_big")
            .inOrder()
    }

    @Test
    fun `fills remaining slots with maxed achievements ordered by definition order`() {
        val items =
            listOf(
                achievement("max_b", order = 2, value = 10, tiers = listOf(10), tierReached = 1),
                achievement("inc", order = 3, value = 1, tiers = listOf(10), tierReached = 0),
                achievement("max_a", order = 1, value = 10, tiers = listOf(10), tierReached = 1),
            )

        val picked = selectClosestAchievements(items, limit = 3)
        assertThat(picked.map { it.definition.id })
            .containsExactly("inc", "max_a", "max_b")
            .inOrder()
    }

    @Test
    fun `handles empty list and zero limit`() {
        assertThat(selectClosestAchievements(emptyList(), 3)).isEmpty()
        assertThat(
            selectClosestAchievements(
                listOf(achievement("a", 1, 1, listOf(2), 0)),
                limit = 0,
            ),
        ).isEmpty()
    }
}
