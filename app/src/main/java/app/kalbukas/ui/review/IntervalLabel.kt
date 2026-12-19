package app.kalbukas.ui.review

import androidx.annotation.StringRes
import app.kalbukas.R
import java.time.Duration
import java.util.Locale
import kotlin.math.roundToLong

/** "10 мин", "3 дн", "2 мес": the next-review label under a rating button. */
data class IntervalLabel(
    @param:StringRes val format: Int,
    val value: String,
)

private const val MINUTES_PER_HOUR = 60L
private const val HOURS_PER_DAY = 24L
private const val DAYS_PER_MONTH = 30.0
private const val DAYS_PER_YEAR = 365.0
private const val MONTHS_IN_YEAR = 12

fun intervalLabel(interval: Duration): IntervalLabel {
    val minutes = interval.toMinutes().coerceAtLeast(1)
    val days = interval.toDays()
    return when {
        minutes < MINUTES_PER_HOUR -> {
            IntervalLabel(R.string.interval_minutes, "$minutes")
        }

        interval.toHours() < HOURS_PER_DAY -> {
            IntervalLabel(R.string.interval_hours, "${interval.toHours()}")
        }

        days < DAYS_PER_MONTH -> {
            IntervalLabel(R.string.interval_days, "$days")
        }

        (days / DAYS_PER_MONTH).roundToLong() < MONTHS_IN_YEAR -> {
            IntervalLabel(R.string.interval_months, "${(days / DAYS_PER_MONTH).roundToLong()}")
        }

        else -> {
            val years = days / DAYS_PER_YEAR
            val text =
                if (years <
                    10
                ) {
                    String.format(Locale.ROOT, "%.1f", years).replace('.', ',')
                } else {
                    "${years.roundToLong()}"
                }
            IntervalLabel(R.string.interval_years, text)
        }
    }
}
