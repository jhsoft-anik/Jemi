package com.jhsoft.avataragent.agent

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object OfflineCommandBrain {
    /**
     * Handles instant local commands even when offline or before calling Gemini API.
     * Returns null if the prompt should go to the AI model.
     */
    fun tryHandleLocally(context: Context, rawPrompt: String): AgentReply? {
        val p = rawPrompt.trim().lowercase()

        // Time / Date queries
        if (p == "কয়টা বাজে" || p == "সময় কত" || p == "what time is it") {
            val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            return AgentReply(text = "এখন সময় $time।", emotion = "happy", action = "nod")
        }
        if (p == "আজ কি বার" || p == "আজকের তারিখ কত" || p == "what is the date") {
            val date = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date())
            return AgentReply(text = "আজ $date।", emotion = "happy", action = "nod")
        }

        // Direct open app offline: "open youtube", "youtube খোলো"
        if (p.startsWith("open ") && !p.contains("http")) {
            val appName = rawPrompt.trim().substringAfter(" ").trim()
            if (appName.isNotBlank() && appName.split(" ").size <= 2) {
                val res = DeviceTaskExecutor.execute(context, "open_app", appName, "")
                if (!res.contains("পাওয়া যায়নি")) {
                    return AgentReply(text = res, emotion = "happy", action = "salute")
                }
            }
        }

        return null
    }
}
