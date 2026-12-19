package app.kalbukas.platform.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules the daily inexact study reminder via WorkManager (SPEC.md §7).
 * Never uses `SCHEDULE_EXACT_ALARM`.
 */
@Singleton
class ReminderScheduler
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val clock: Clock,
    ) {
        fun ensureChannel() {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel =
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(app.kalbukas.R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(app.kalbukas.R.string.reminder_channel_desc)
                }
            manager.createNotificationChannel(channel)
        }

        fun schedule(
            enabled: Boolean,
            minuteOfDay: Int,
        ) {
            ensureChannel()
            val workManager = WorkManager.getInstance(context)
            if (!enabled) {
                workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }
            val delayMs = initialDelayMillis(minuteOfDay)
            val request =
                PeriodicWorkRequestBuilder<DailyReminderWorker>(1, TimeUnit.DAYS)
                    .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                    .build()
            workManager.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }

        internal fun initialDelayMillis(minuteOfDay: Int): Long {
            val clamped = minuteOfDay.coerceIn(0, MINUTES_IN_DAY - 1)
            val now = ZonedDateTime.now(clock)
            val targetTime = LocalTime.of(clamped / 60, clamped % 60)
            var nextRun = LocalDate.now(clock).atTime(targetTime).atZone(clock.zone)
            if (!nextRun.isAfter(now)) {
                nextRun = nextRun.plusDays(1)
            }
            return Duration.between(now, nextRun).toMillis().coerceAtLeast(MIN_DELAY_MS)
        }

        companion object {
            const val CHANNEL_ID = "reminders"
            const val UNIQUE_WORK_NAME = "kalbukas.daily_reminder"
            private const val MINUTES_IN_DAY = 24 * 60
            private const val MIN_DELAY_MS = 60_000L
        }
    }
