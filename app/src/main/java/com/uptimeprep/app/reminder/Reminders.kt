package com.uptimeprep.app.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.uptimeprep.app.MainActivity
import com.uptimeprep.app.R
import com.uptimeprep.app.data.AppStore
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object Reminders {
    private const val WORK_NAME = "daily-reminder"
    const val CHANNEL_ID = "daily-reminder"

    /**
     * Schedules the next check at [hour]:00 local time, or cancels it. Each run schedules the
     * next one, so the reminder follows the local clock across daylight-saving changes (a fixed
     * 24-hour period would drift by an hour). [policy] REPLACE applies a changed hour at once;
     * the worker uses APPEND_OR_REPLACE so it doesn't cancel itself.
     */
    fun schedule(context: Context, enabled: Boolean, hour: Int, policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayUntil(ZonedDateTime.now(), hour).toMillis(), TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniqueWork(WORK_NAME, policy, request)
    }

    /** Time from [now] until the next [hour]:00 on the local clock. */
    fun delayUntil(now: ZonedDateTime, hour: Int): Duration {
        val today = now.toLocalDate()
        val next = today.atTime(hour, 0).atZone(now.zone).takeIf { it.isAfter(now) }
            ?: today.plusDays(1).atTime(hour, 0).atZone(now.zone)
        return Duration.between(now, next)
    }

    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Daily reminder", NotificationManager.IMPORTANCE_DEFAULT)
            .apply { description = "Reminds you to practise when today's goal isn't met" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val state = AppStore(applicationContext).loadState()
        val settings = state.settings
        Reminders.schedule(applicationContext, settings.reminderEnabled, settings.reminderHour, ExistingWorkPolicy.APPEND_OR_REPLACE)
        val today = LocalDate.now()
        val xp = state.progress.xpOn(today)
        if (!settings.reminderEnabled || xp >= settings.dailyGoalXp) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        Reminders.ensureChannel(applicationContext)
        val streak = state.progress.streak(today)
        val text = if (streak > 0) "Keep your $streak-day streak alive — a 3-minute lesson does it."
            else "Five minutes today beats a cram session the night before your interview."
        val intent = PendingIntent.getActivity(
            applicationContext, 0,
            Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(applicationContext, Reminders.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Time to practise")
            .setContentText(text)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(1, notification)
        return Result.success()
    }
}
