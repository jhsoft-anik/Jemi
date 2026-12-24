package com.jhsoft.avataragent.agent

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DebugLogStore {
    private val logs = mutableListOf<String>()

    fun log(tag: String, message: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        synchronized(logs) {
            logs.add(0, "[$ts][$tag] $message")
            if (logs.size > 120) logs.removeAt(logs.lastIndex)
        }
    }

    fun getAll(): List<String> = synchronized(logs) { logs.toList() }

    fun clear() {
        synchronized(logs) { logs.clear() }
    }
}
