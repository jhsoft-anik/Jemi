package com.jhsoft.avataragent.agent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class VoiceMacro(
    val trigger: String,
    val instruction: String
)

class VoiceMacroManager(context: Context) {
    private val prefs = context.getSharedPreferences("jivaai_macros", Context.MODE_PRIVATE)
    private val key = "macros"

    init {
        if (getAll().isEmpty()) {
            saveAll(
                listOf(
                    VoiceMacro("গুড মর্নিং", "আমার নতুন নোটিফিকেশনগুলো পড়ে শোনাও, আজকের আবহাওয়া ওয়েব সার্চ করে বলো, এবং আমাকে মিষ্টি করে সকালের শুভেচ্ছা জানাও।"),
                    VoiceMacro("নাইট রুটিন", "আজকের কথাবার্তা থেকে আমার মুড কেমন ছিল তা এক লাইনে বলো এবং কাল সকাল ৭টার অ্যালার্ম সেট করার প্রস্তাব দাও।")
                )
            )
        }
    }

    fun getAll(): List<VoiceMacro> {
        val raw = prefs.getString(key, "[]") ?: "[]"
        val arr = JSONArray(raw)
        return List(arr.length()) { i ->
            val o = arr.optJSONObject(i) ?: JSONObject()
            VoiceMacro(o.optString("trigger"), o.optString("instruction"))
        }.filter { it.trigger.isNotBlank() }
    }

    fun addMacro(trigger: String, instruction: String) {
        if (trigger.isBlank() || instruction.isBlank()) return
        val list = getAll().toMutableList()
        list.removeAll { it.trigger.equals(trigger.trim(), ignoreCase = true) }
        list.add(VoiceMacro(trigger.trim(), instruction.trim()))
        saveAll(list)
    }

    fun deleteAt(index: Int) {
        val list = getAll().toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            saveAll(list)
        }
    }

    fun expandIfMatched(prompt: String): String {
        val clean = prompt.trim().lowercase()
        val match = getAll().firstOrNull { clean.contains(it.trigger.lowercase()) }
        return if (match != null) {
            "${prompt}\n[Voice Macro '${match.trigger}' triggered]: ${match.instruction}"
        } else prompt
    }

    private fun saveAll(list: List<VoiceMacro>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().apply {
                put("trigger", m.trigger)
                put("instruction", m.instruction)
            })
        }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}
