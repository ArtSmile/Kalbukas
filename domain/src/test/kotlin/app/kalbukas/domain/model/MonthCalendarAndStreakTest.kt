package app.kalbukas.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate

class MonthCalendarAndStreakTest {
    @Test
    fun `december 2026 starts on Tuesday with 1 leading null and 3 trailing nulls`() {
        val today = LocalDate.of(2026, 12, 16)
        val activity =
            listOf(
                ActivityDay("2026-12-01", xp = 25, lessons = 1, reviews = 0, frozen = false),
                ActivityDay("2026-12-10", xp = 0, lessons = 0, reviews = 0, frozen = true),
                ActivityDay("2026-12-16", xp = 50, lessons = 2, reviews = 1, frozen = false),
            )
        val weeks = buildMonthCalendarWeeks(today, activity)
        assertThat(weeks).hasSize(5)
        weeks.forEach { assertThat(it).hasSize(7) }

        assertThat(weeks[0][0]).isNull()
        assertThat(weeks[0][1]?.dayOfMonth).isEqualTo(1)
        assertThat(weeks[0][1]?.xp).isEqualTo(25)

        val day10 = weeks.flatten().first { it?.dayOfMonth == 10 }!!
        assertThat(day10.frozen).isTrue()
        assertThat(day10.isFuture).isFalse()

        val day16 = weeks.flatten().first { it?.dayOfMonth == 16 }!!
        assertThat(day16.isToday).isTrue()
        assertThat(day16.isFuture).isFalse()
        assertThat(day16.xp).isEqualTo(50)

        val day17 = weeks.flatten().first { it?.dayOfMonth == 17 }!!
        assertThat(day17.isFuture).isTrue()
        assertThat(day17.isToday).isFalse()

        assertThat(weeks[4][3]?.dayOfMonth).isEqualTo(31)
        assertThat(weeks[4][4]).isNull()
        assertThat(weeks[4][5]).isNull()
        assertThat(weeks[4][6]).isNull()
    }

    @Test
    fun `monday-start and sunday-start months align cleanly to 7 columns`() {
        val feb2027 = buildMonthCalendarWeeks(LocalDate.of(2027, 2, 10), emptyList())
        assertThat(feb2027).hasSize(4)
        assertThat(feb2027[0][0]?.dayOfMonth).isEqualTo(1)
        assertThat(feb2027[3][6]?.dayOfMonth).isEqualTo(28)

        val nov2026 = buildMonthCalendarWeeks(LocalDate.of(2026, 11, 5), emptyList())
        assertThat(nov2026).hasSize(6)
        assertThat(nov2026[0].take(6).all { it == null }).isTrue()
        assertThat(nov2026[0][6]?.dayOfMonth).isEqualTo(1)
        assertThat(nov2026[5][0]?.dayOfMonth).isEqualTo(30)
        assertThat(nov2026[5].drop(1).all { it == null }).isTrue()
    }

    @Test
    fun `buildStreakWeekDays assigns DONE, FROZEN, MISSED, TODAY_DONE, UPCOMING`() {
        val today = LocalDate.of(2026, 12, 17) // Thursday
        val days =
            listOf(
                ActivityDay("2026-12-14", xp = 20, lessons = 1, reviews = 0, frozen = false),
                ActivityDay("2026-12-15", xp = 0, lessons = 0, reviews = 0, frozen = true),
                ActivityDay("2026-12-17", xp = 10, lessons = 1, reviews = 0, frozen = false),
            )
        val result = buildStreakWeekDays(today, days)
        assertThat(result).hasSize(7)
        assertThat(result.map { it.dayOfWeek }).containsExactly(1, 2, 3, 4, 5, 6, 7).inOrder()
        assertThat(result.map { it.status })
            .containsExactly(
                WeekDayStatus.DONE,
                WeekDayStatus.FROZEN,
                WeekDayStatus.MISSED,
                WeekDayStatus.TODAY_DONE,
                WeekDayStatus.UPCOMING,
                WeekDayStatus.UPCOMING,
                WeekDayStatus.UPCOMING,
            ).inOrder()
    }

    @Test
    fun `computeStreakChallenge advances through milestone pairs`() {
        val zero = computeStreakChallenge(0)
        assertThat(zero.firstMilestone).isEqualTo(7)
        assertThat(zero.secondMilestone).isEqualTo(14)
        assertThat(zero.firstSegmentProgress).isEqualTo(0f)
        assertThat(zero.secondSegmentProgress).isEqualTo(0f)
        assertThat(zero.activeTarget).isEqualTo(7)
        assertThat(zero.allCompleted).isFalse()

        val one = computeStreakChallenge(1)
        assertThat(one.firstSegmentProgress).isWithin(0.001f).of(1f / 7f)
        assertThat(one.secondSegmentProgress).isEqualTo(0f)
        assertThat(one.activeTarget).isEqualTo(7)

        val seven = computeStreakChallenge(7)
        assertThat(seven.firstMilestone).isEqualTo(7)
        assertThat(seven.secondMilestone).isEqualTo(14)
        assertThat(seven.firstSegmentProgress).isEqualTo(1f)
        assertThat(seven.secondSegmentProgress).isEqualTo(0f)
        assertThat(seven.activeTarget).isEqualTo(14)

        val ten = computeStreakChallenge(10)
        assertThat(ten.firstSegmentProgress).isEqualTo(1f)
        assertThat(ten.secondSegmentProgress).isWithin(0.001f).of(3f / 7f)
        assertThat(ten.activeTarget).isEqualTo(14)

        val fourteen = computeStreakChallenge(14)
        assertThat(fourteen.firstMilestone).isEqualTo(14)
        assertThat(fourteen.secondMilestone).isEqualTo(30)
        assertThat(fourteen.firstSegmentProgress).isEqualTo(1f)
        assertThat(fourteen.secondSegmentProgress).isEqualTo(0f)
        assertThat(fourteen.activeTarget).isEqualTo(30)

        val max = computeStreakChallenge(105)
        assertThat(max.firstMilestone).isEqualTo(50)
        assertThat(max.secondMilestone).isEqualTo(100)
        assertThat(max.firstSegmentProgress).isEqualTo(1f)
        assertThat(max.secondSegmentProgress).isEqualTo(1f)
        assertThat(max.activeTarget).isEqualTo(100)
        assertThat(max.allCompleted).isTrue()
    }
}
