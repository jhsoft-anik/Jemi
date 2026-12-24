package com.jhsoft.avataragent.agent

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

object DeviceTaskExecutor {
    fun findContactNumber(context: Context, nameQuery: String): Pair<String, String>? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%$nameQuery%")
        context.contentResolver.query(uri, projection, selection, args, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val name = cursor.getString(0) ?: nameQuery
                val num = cursor.getString(1) ?: ""
                if (num.isNotBlank()) return name to num
            }
        }
        return null
    }

    fun execute(context: Context, action: String, target: String = "", extra: String = ""): String {
        val cmd = action.trim().lowercase()
        val tgt = target.trim()
        val ext = extra.trim()
        DebugLogStore.log("Task", "$cmd | $tgt | $ext")

        return try {
            when (cmd) {
                "open_url" -> {
                    if (tgt.startsWith("http")) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tgt)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        "লিঙ্ক ওপেন করা হয়েছে: $tgt"
                    } else "সঠিক URL পাওয়া যায়নি।"
                }
                "search" -> {
                    val url = "https://www.google.com/search?q=" + Uri.encode(tgt)
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "গুগলে সার্চ করা হচ্ছে: $tgt"
                }
                "youtube" -> {
                    val url = "https://www.youtube.com/results?search_query=" + Uri.encode(tgt)
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "ইউটিউবে খোঁজা হচ্ছে: $tgt"
                }
                "maps" -> {
                    val uri = Uri.parse("geo:0,0?q=" + Uri.encode(tgt))
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "ম্যাপে লোকেশন খোলা হচ্ছে: $tgt"
                }
                "whatsapp" -> {
                    val cleanPhone = tgt.replace(Regex("[^0-9+]"), "")
                    val url = if (cleanPhone.isNotBlank()) {
                        "https://wa.me/$cleanPhone?text=" + Uri.encode(ext)
                    } else {
                        "https://api.whatsapp.com/send?text=" + Uri.encode(ext.ifBlank { tgt })
                    }
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "হোয়াটসঅ্যাপ ওপেন করা হয়েছে।"
                }
                "email" -> {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$tgt")).apply {
                        putExtra(Intent.EXTRA_SUBJECT, "Message from Jemi")
                        putExtra(Intent.EXTRA_TEXT, ext)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "ইমেইল ড্রাফট খোলা হয়েছে।"
                }
                "calendar" -> {
                    val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).apply {
                        putExtra(CalendarContract.Events.TITLE, tgt.ifBlank { "Jemi Event" })
                        putExtra(CalendarContract.Events.DESCRIPTION, ext)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "ক্যালেন্ডার ইভেন্ট খোলা হয়েছে।"
                }
                "open_app" -> {
                    val pm = context.packageManager
                    val apps = pm.getInstalledApplications(0)
                    val matched = apps.firstOrNull { app ->
                        val label = pm.getApplicationLabel(app).toString().lowercase()
                        label.contains(tgt.lowercase()) || app.packageName.lowercase().contains(tgt.lowercase())
                    }
                    val launchIntent = matched?.let { pm.getLaunchIntentForPackage(it.packageName) }
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(launchIntent)
                        "অ্যাপ খোলা হয়েছে: ${pm.getApplicationLabel(matched)}"
                    } else {
                        "অ্যাপ খুঁজে পাওয়া যায়নি: $tgt"
                    }
                }
                "alarm" -> {
                    val timeParts = tgt.ifBlank { "07:00" }.split(":")
                    val hour = timeParts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
                    val min = timeParts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, hour)
                        putExtra(AlarmClock.EXTRA_MINUTES, min)
                        putExtra(AlarmClock.EXTRA_MESSAGE, ext.ifBlank { "Jemi Alarm" })
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "অ্যালার্ম সেট করা হচ্ছে ($hour:${min.toString().padStart(2, '0')})"
                }
                "timer" -> {
                    val seconds = tgt.toIntOrNull()?.coerceAtLeast(1) ?: 60
                    val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                        putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                        putExtra(AlarmClock.EXTRA_MESSAGE, ext.ifBlank { "Jemi Timer" })
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "$seconds সেকেন্ডের টাইমার চালু করা হচ্ছে।"
                }
                "clock" -> {
                    val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    "ক্লক ও অ্যালার্ম অ্যাপ খোলা হয়েছে।"
                }
                "dial" -> {
                    val num = if (tgt.any { it.isDigit() }) tgt else (findContactNumber(context, tgt)?.second ?: tgt)
                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "ডায়ালার ওপেন করা হয়েছে: $num"
                }
                "sms" -> {
                    val num = if (tgt.any { it.isDigit() }) tgt else (findContactNumber(context, tgt)?.second ?: tgt)
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$num")).apply {
                        putExtra("sms_body", ext)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "মেসেজ ড্রাফট খোলা হয়েছে: $num"
                }
                "read_screen" -> JivaAccessibilityService.instance?.readScreenText()
                    ?: "Accessibility Service চালু নেই। Settings থেকে চালু করুন।"
                "click_text" -> {
                    val ok = JivaAccessibilityService.instance?.clickByText(tgt) ?: false
                    if (ok) "স্ক্রিনে '$tgt' ক্লিক করা হয়েছে।" else "'$tgt' ক্লিক করা যায়নি।"
                }
                "scroll_down" -> {
                    val ok = JivaAccessibilityService.instance?.scrollDown() ?: false
                    if (ok) "স্ক্রিন নিচে স্ক্রল করা হয়েছে।" else "Accessibility Service চালু নেই।"
                }
                "go_home" -> {
                    val ok = JivaAccessibilityService.instance?.goHome() ?: false
                    if (ok) "হোম স্ক্রিনে যাওয়া হয়েছে।" else "Accessibility Service চালু নেই।"
                }
                "go_back" -> {
                    val ok = JivaAccessibilityService.instance?.goBack() ?: false
                    if (ok) "পেছনে যাওয়া হয়েছে।" else "Accessibility Service চালু নেই।"
                }
                else -> "অজানা অ্যাকশন: $action"
            }
        } catch (e: Exception) {
            DebugLogStore.log("TaskError", "${e.message}")
            "টাস্ক চালু করা যায়নি: ${e.localizedMessage}"
        }
    }

    fun execute(context: Context, rawTask: String): String {
        val parts = rawTask.split("|").map { it.trim() }
        return execute(
            context = context,
            action = parts.getOrNull(0).orEmpty(),
            target = parts.getOrNull(1).orEmpty(),
            extra = parts.getOrNull(2).orEmpty()
        )
    }
}
