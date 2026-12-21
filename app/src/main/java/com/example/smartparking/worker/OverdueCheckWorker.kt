package com.example.smartparking.worker

import android.R
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.smartparking.MainActivity
import com.example.smartparking.data.local.AppDatabase
import com.example.smartparking.data.local.PreferencesManager

class OverdueCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefs = PreferencesManager(applicationContext)
        if (!prefs.notificationsEnabled) {
            return Result.success()
        }

        val db = AppDatabase.getInstance(applicationContext)
        val thresholdDays = prefs.overdueThresholdDays
        val overdueCutoff = System.currentTimeMillis() - (thresholdDays * 24L * 3600L * 1000L)

        // Query count of overdue pending sessions
        val database = db.openHelper.readableDatabase
        val cursor = database.query(
            "SELECT COUNT(*) FROM parking_sessions WHERE status = 'PENDING' AND entryDateTime <= $overdueCutoff"
        )

        var overdueCount = 0
        if (cursor.moveToFirst()) {
            overdueCount = cursor.getInt(0)
        }
        cursor.close()

        if (overdueCount > 0) {
            sendOverdueNotification(overdueCount, thresholdDays)
        }

        return Result.success()
    }

    private fun sendOverdueNotification(overdueCount: Int, thresholdDays: Int) {
        val context = applicationContext
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channelId = "smart_parking_overdue_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Overdue Vehicle Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for vehicles parked longer than $thresholdDays days"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("navigate_to", "pending")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_dialog_alert)
            .setContentTitle("⚠️ Overdue Vehicle Alert!")
            .setContentText("$overdueCount vehicle(s) have been parked for more than $thresholdDays days.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$overdueCount vehicle(s) in your parking facility have exceeded the $thresholdDays-day threshold. Tap to review and process pending vehicles.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(1001, notification)
    }
}