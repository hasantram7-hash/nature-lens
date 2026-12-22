package com.example.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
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
import androidx.work.workDataOf
import com.example.R
import java.util.concurrent.TimeUnit

class ReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val reminderId = inputData.getString(KEY_REMINDER_ID) ?: return Result.success()
        val speciesName = inputData.getString(KEY_SPECIES_NAME) ?: "Plant"
        val taskLabel = inputData.getString(KEY_TASK_LABEL) ?: "Care check"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("$taskLabel — $speciesName")
            .setContentText("Scheduled reminder in your local NatureLens field journal.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .notify(reminderId.hashCode(), notification)
        }
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "naturelens_care_reminders"
        const val KEY_REMINDER_ID = "reminder_id"
        const val KEY_SPECIES_NAME = "species_name"
        const val KEY_TASK_LABEL = "task_label"

        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationManager::class.java)
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Plant Care Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Local reminders for watering and caring for saved plants."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }
}

object ReminderScheduler {
    fun schedule(
        context: Context,
        reminderId: String,
        speciesName: String,
        taskLabel: String,
        dueEpochMs: Long
    ) {
        val delayMs = (dueEpochMs - System.currentTimeMillis()).coerceAtLeast(10_000L)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    ReminderWorker.KEY_REMINDER_ID to reminderId,
                    ReminderWorker.KEY_SPECIES_NAME to speciesName,
                    ReminderWorker.KEY_TASK_LABEL to taskLabel
                )
            )
            .addTag("reminder_$reminderId")
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "naturelens_reminder_$reminderId",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context, reminderId: String) {
        WorkManager.getInstance(context).cancelUniqueWork("naturelens_reminder_$reminderId")
    }
}
