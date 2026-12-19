package app.kalbukas.ui.review

import app.kalbukas.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Duration

class IntervalLabelTest {
    @Test
    fun `intervals read as minutes, hours, days, months and years`() {
        assertThat(intervalLabel(Duration.ofSeconds(30))).isEqualTo(IntervalLabel(R.string.interval_minutes, "1"))
        assertThat(intervalLabel(Duration.ofSeconds(330))).isEqualTo(IntervalLabel(R.string.interval_minutes, "5"))
        assertThat(intervalLabel(Duration.ofHours(3))).isEqualTo(IntervalLabel(R.string.interval_hours, "3"))
        assertThat(intervalLabel(Duration.ofDays(16))).isEqualTo(IntervalLabel(R.string.interval_days, "16"))
        assertThat(intervalLabel(Duration.ofDays(150))).isEqualTo(IntervalLabel(R.string.interval_months, "5"))
        assertThat(intervalLabel(Duration.ofDays(520))).isEqualTo(IntervalLabel(R.string.interval_years, "1,4"))
        assertThat(intervalLabel(Duration.ofDays(36_500))).isEqualTo(IntervalLabel(R.string.interval_years, "100"))
    }
}
