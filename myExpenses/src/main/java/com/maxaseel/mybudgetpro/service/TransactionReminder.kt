package com.maxaseel.mybudgetpro.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.NotificationManager
import android.content.ContentUris
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.util.NotificationBuilderWrapper
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

internal data class ReminderChoice(val daysBefore: Int, val minutes: Int) {
    fun at(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()) =
        date.minusDays(daysBefore.toLong()).atTime(LocalTime.of(minutes / 60, minutes % 60))
            .atZone(zone).toInstant()
}

internal object TransactionReminder {
    private const val PREFS = "transaction_reminders"
    private fun key(id: Long) = "reminder_$id"
    private fun timeKey(id: Long) = "reminder_time_$id"
    private fun workName(id: Long) = "transaction_reminder_$id"

    fun load(context: Context, id: Long): ReminderChoice? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val value = prefs.getString(key(id), null)?.split(':') ?: return null
        val days = value.getOrNull(0)?.toIntOrNull() ?: return null
        val minutes = value.getOrNull(1)?.toIntOrNull() ?: return null
        return if (days in 0..7 && minutes in 0 until 1440) ReminderChoice(days, minutes) else null
    }

    fun save(context: Context, id: Long, date: LocalDate, choice: ReminderChoice?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val manager = WorkManager.getInstance(context)
        if (choice == null) {
            prefs.edit().remove(key(id)).remove(timeKey(id)).apply()
            manager.cancelUniqueWork(workName(id))
            return
        }
        val at = choice.at(date).toEpochMilli()
        val data = Data.Builder().putLong("transaction_id", id).putLong("scheduled_at", at).build()
        val request = OneTimeWorkRequestBuilder<TransactionReminderWorker>()
            .setInputData(data)
            .setInitialDelay((at - System.currentTimeMillis()).coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .build()
        prefs.edit().putString(key(id), "${choice.daysBefore}:${choice.minutes}")
            .putLong(timeKey(id), at).apply()
        manager.enqueueUniqueWork(workName(id), ExistingWorkPolicy.REPLACE, request)
    }

    fun isCurrent(context: Context, id: Long, scheduledAt: Long): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(timeKey(id), -1) == scheduledAt

    fun clearIfCurrent(context: Context, id: Long, scheduledAt: Long) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong(timeKey(id), -1) == scheduledAt) {
            prefs.edit().remove(key(id)).remove(timeKey(id)).apply()
        }
    }
}

class TransactionReminderWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    @SuppressLint("MissingPermission")
    override suspend fun doWork(): Result {
        val id = inputData.getLong("transaction_id", -1)
        val scheduledAt = inputData.getLong("scheduled_at", -1)
        if (id <= 0 || scheduledAt < 0) return Result.failure()
        if (!TransactionReminder.isCurrent(applicationContext, id, scheduledAt)) return Result.success()
        val exists = try {
            applicationContext.contentResolver.query(
                ContentUris.withAppendedId(TransactionProvider.TRANSACTIONS_URI, id),
                arrayOf("_id"), null, null, null
            )?.use { it.moveToFirst() } ?: return Result.retry()
        } catch (_: Exception) {
            return Result.retry()
        }
        if (!exists) {
            TransactionReminder.clearIfCurrent(applicationContext, id, scheduledAt)
            return Result.success()
        }
        val manager = NotificationManagerCompat.from(applicationContext)
        if (!manager.areNotificationsEnabled() ||
            manager.getNotificationChannel(NotificationBuilderWrapper.CHANNEL_ID_PLANNER)?.importance == NotificationManager.IMPORTANCE_NONE
        ) return Result.retry()
        if (!TransactionReminder.isCurrent(applicationContext, id, scheduledAt)) return Result.success()
        val launchIntent = applicationContext.packageManager.getLaunchIntentForPackage(applicationContext.packageName)
        val notification = NotificationCompat.Builder(applicationContext, NotificationBuilderWrapper.CHANNEL_ID_PLANNER)
            .setSmallIcon(R.drawable.ic_stat_notification_sigma)
            .setContentTitle(applicationContext.getString(R.string.transaction_reminder))
            .setContentText(applicationContext.getString(R.string.transaction_reminder_message))
            .setAutoCancel(true)
        if (launchIntent != null) {
            notification.setContentIntent(PendingIntent.getActivity(applicationContext, id.hashCode(), launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
        try {
            manager.notify("transaction_reminder", id.hashCode(), notification.build())
        } catch (_: SecurityException) {
            return Result.retry()
        }
        TransactionReminder.clearIfCurrent(applicationContext, id, scheduledAt)
        return Result.success()
    }
}
