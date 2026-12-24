package com.jhsoft.avataragent.agent

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.jhsoft.avataragent.MainActivity
import java.util.concurrent.TimeUnit

class CheckInWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    override fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("jivaai_prefs", Context.MODE_PRIVATE)
        val modeId = prefs.getString("selected_mode_id", CompanionMode.FRIEND.id)
        val msg = when (modeId) {
            CompanionMode.GIRLFRIEND.id -> "কেমন আছো? অনেকক্ষণ কথা হয়নি, একটু এসে গল্প করো!"
            CompanionMode.TEACHER.id -> "আজকের পড়াশোনা বা নতুন কিছু শেখার জন্য আমি প্রস্তুত আছি!"
            else -> "হাই বন্ধু! আজকে দিনটা কেমন যাচ্ছে? একটু আড্ডা দেওয়া যাক!"
        }

        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "jivaai_checkin"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "Jemi Daily Check-in", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }

        val intent = Intent(applicationContext, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            applicationContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Jemi")
            .setContentText(msg)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        nm.notify(1001, notification)
        return Result.success()
    }

    companion object {
        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork("jivaai_daily_checkin")
                return
            }
            val req = PeriodicWorkRequestBuilder<CheckInWorker>(12, TimeUnit.HOURS).build()
            wm.enqueueUniquePeriodicWork(
                "jivaai_daily_checkin",
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}
