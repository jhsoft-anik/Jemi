package com.jhsoft.avataragent.agent

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest

class SecurityManager(context: Context) {
    private val prefs: SharedPreferences = try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "jivaai_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Exception) {
        context.getSharedPreferences("jivaai_secure_fallback", Context.MODE_PRIVATE)
    }

    fun saveApiKey(key: String) {
        prefs.edit().putString("api_key", key).apply()
    }

    fun getApiKey(): String = prefs.getString("api_key", "") ?: ""

    fun saveElevenLabsKey(key: String) {
        prefs.edit().putString("eleven_key", key).apply()
    }

    fun getElevenLabsKey(): String = prefs.getString("eleven_key", "") ?: ""

    fun isPinEnabled(): Boolean = prefs.getBoolean("pin_enabled", false) && getPinHash().isNotBlank()

    fun setPinEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("pin_enabled", enabled).apply()
    }

    fun setPin(pin: String) {
        if (pin.length == 4) {
            prefs.edit()
                .putString("pin_hash", sha256(pin))
                .putBoolean("pin_enabled", true)
                .apply()
        }
    }

    fun verifyPin(pin: String): Boolean {
        val saved = getPinHash()
        return saved.isNotBlank() && saved == sha256(pin)
    }

    private fun getPinHash(): String = prefs.getString("pin_hash", "") ?: ""

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
