package app.kalbukas.platform.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.kalbukas.MainActivity
import app.kalbukas.R
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.domain.model.LocalCalendar
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.repository.StreakRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.Clock

/**
 * Daily reminder worker (SPEC.md §7):
 * - If no activity today and streak > 0 → "Серия N дней под угрозой".
 * - Otherwise if >= 10 FSRS cards are due → "N карточек ждут повторения".
 */
class DailyReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerEntryPoint {
        fun db(): KalbukasDatabase

        fun settings(): SettingsRepository

        fun streak(): StreakRepository

        fun clock(): Clock

        fun scheduler(): ReminderScheduler
    }

    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, WorkerEntryPoint::class.java)
        val settings = deps.settings().settings.first()
        if (!settings.notificationsEnabled) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return Result.success()
        }

        val now = deps.clock().instant()
        val today = LocalCalendar.localDate(now, deps.clock().zone).toString()
        val activityToday = deps.db().xpDao().getDay(today)
        val hasActivityToday = (activityToday?.xp ?: 0) > 0
        val streak = deps.streak().streak.first()

        val (title, body) =
            when {
                !hasActivityToday && streak.current > 0 -> {
                    applicationContext.getString(R.string.reminder_title_streak, streak.current) to
                        applicationContext.getString(R.string.reminder_body_streak)
                }

                else -> {
                    val dueCount = deps.db().fsrsDao().countDueSeen(now.toEpochMilli())
                    if (dueCount < MIN_DUE_CARDS) return Result.success()
                    applicationContext.resources.getQuantityString(
                        R.plurals.reminder_title_cards,
                        dueCount,
                        dueCount,
                    ) to
                        applicationContext.getString(R.string.reminder_body_cards)
                }
            }

        deps.scheduler().ensureChannel()
        val intent =
            Intent(applicationContext, MainActivity::class.java)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pendingIntent =
            PendingIntent.getActivity(
                applicationContext,
                NOTIFICATION_ID,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val notification =
            NotificationCompat
                .Builder(applicationContext, ReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_flame)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
        }
        return Result.success()
    }

    private companion object {
        const val NOTIFICATION_ID = 1001
        const val MIN_DUE_CARDS = 10
    }
}
