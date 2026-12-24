package com.jhsoft.avataragent.agent

import android.content.Context
import org.json.JSONArray

class MemoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("jivaai_memory", Context.MODE_PRIVATE)
    private val key = "user_memories"

    fun getAll(): List<String> {
        val raw = prefs.getString(key, "[]") ?: "[]"
        val arr = JSONArray(raw)
        return List(arr.length()) { i -> arr.optString(i) }.filter { it.isNotBlank() }
    }

    fun addMemory(fact: String) {
        val clean = fact.trim()
        if (clean.isBlank()) return
        val current = getAll().toMutableList()
        if (!current.any { it.equals(clean, ignoreCase = true) }) {
            current.add(clean)
            if (current.size > 30) current.removeAt(0)
            saveList(current)
        }
    }

    fun deleteAt(index: Int) {
        val current = getAll().toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            saveList(current)
        }
    }

    fun clearAll() {
        prefs.edit().remove(key).apply()
    }

    fun buildPromptBlock(): String {
        val items = getAll()
        if (items.isEmpty()) return ""
        return "\n\nRemembered user facts:\n" + items.joinToString("\n") { "- $it" }
    }

    private fun saveList(items: List<String>) {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}
