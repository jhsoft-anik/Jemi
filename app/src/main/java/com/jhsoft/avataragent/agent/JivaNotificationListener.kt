package com.jhsoft.avataragent.agent

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CapturedNotification(
    val app: String,
    val title: String,
    val text: String,
    val time: String
)

class JivaNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
        if (title.isBlank() && text.isBlank()) return

        val appLabel = sbn.packageName.substringAfterLast('.')
        val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(sbn.postTime))
        synchronized(recentNotifications) {
            recentNotifications.add(0, CapturedNotification(appLabel, title, text, timeStr))
            if (recentNotifications.size > 25) {
                recentNotifications.removeAt(recentNotifications.lastIndex)
            }
        }
    }

    companion object {
        private val recentNotifications = mutableListOf<CapturedNotification>()

        fun getRecentSummary(limit: Int = 8): String {
            synchronized(recentNotifications) {
                if (recentNotifications.isEmpty()) {
                    return "কোনো নতুন নোটিফিকেশন নেই (অথবা Settings থেকে Notification Access অন করুন)।"
                }
                return recentNotifications.take(limit).joinToString("\n") {
                    "- [${it.time}] (${it.app}) ${it.title}: ${it.text}"
                }
            }
        }
    }
}
