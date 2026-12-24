package com.jhsoft.avataragent.agent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class ChatHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("jivaai_chat_history", Context.MODE_PRIVATE)
    private val key = "messages"

    fun loadAll(): List<ChatMessage> {
        val raw = prefs.getString(key, "[]") ?: "[]"
        val arr = JSONArray(raw)
        val out = mutableListOf<ChatMessage>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            out.add(
                ChatMessage(
                    role = obj.optString("role", "user"),
                    text = obj.optString("text", ""),
                    characterName = obj.optString("characterName", ""),
                    emotion = obj.optString("emotion", "neutral")
                )
            )
        }
        return out
    }

    fun saveAll(messages: List<ChatMessage>) {
        val arr = JSONArray()
        messages.takeLast(100).forEach { msg ->
            arr.put(JSONObject().apply {
                put("role", msg.role)
                put("text", msg.text)
                put("characterName", msg.characterName)
                put("emotion", msg.emotion)
            })
        }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    fun clear() {
        prefs.edit().remove(key).apply()
    }
}
