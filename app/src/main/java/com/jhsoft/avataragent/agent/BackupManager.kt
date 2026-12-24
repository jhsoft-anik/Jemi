package com.jhsoft.avataragent.agent

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

object BackupManager {
    fun exportJson(
        context: Context,
        uri: Uri,
        memoryStore: MemoryStore,
        chatHistoryStore: ChatHistoryStore,
        macroManager: VoiceMacroManager
    ): Boolean {
        return try {
            val root = JSONObject().apply {
                put("version", 1)
                put("memories", JSONArray(memoryStore.getAll()))
                val chats = JSONArray()
                chatHistoryStore.loadAll().forEach { m ->
                    chats.put(JSONObject().apply {
                        put("role", m.role)
                        put("text", m.text)
                        put("characterName", m.characterName)
                        put("emotion", m.emotion)
                    })
                }
                put("chats", chats)
                val macros = JSONArray()
                macroManager.getAll().forEach { mac ->
                    macros.put(JSONObject().apply {
                        put("trigger", mac.trigger)
                        put("instruction", mac.instruction)
                    })
                }
                put("macros", macros)
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
            }
            true
        } catch (e: Exception) {
            DebugLogStore.log("Backup", "Export failed: ${e.message}")
            false
        }
    }

    fun importJson(
        context: Context,
        uri: Uri,
        memoryStore: MemoryStore,
        chatHistoryStore: ChatHistoryStore,
        macroManager: VoiceMacroManager
    ): Boolean {
        return try {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: return false
            val root = JSONObject(raw)
            val mems = root.optJSONArray("memories")
            if (mems != null) {
                for (i in 0 until mems.length()) memoryStore.addMemory(mems.optString(i))
            }
            val chats = root.optJSONArray("chats")
            if (chats != null) {
                val list = mutableListOf<ChatMessage>()
                for (i in 0 until chats.length()) {
                    val o = chats.optJSONObject(i) ?: continue
                    list.add(ChatMessage(o.optString("role"), o.optString("text"), o.optString("characterName"), o.optString("emotion")))
                }
                chatHistoryStore.saveAll(list)
            }
            val macros = root.optJSONArray("macros")
            if (macros != null) {
                for (i in 0 until macros.length()) {
                    val o = macros.optJSONObject(i) ?: continue
                    macroManager.addMacro(o.optString("trigger"), o.optString("instruction"))
                }
            }
            true
        } catch (e: Exception) {
            DebugLogStore.log("Backup", "Import failed: ${e.message}")
            false
        }
    }
}
