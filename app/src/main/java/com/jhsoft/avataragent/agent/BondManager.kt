package com.jhsoft.avataragent.agent

import android.content.Context

class BondManager(context: Context) {
    private val prefs = context.getSharedPreferences("jivaai_bond", Context.MODE_PRIVATE)

    fun recordInteraction(characterId: String): Int {
        val key = "xp_$characterId"
        val nextXp = prefs.getInt(key, 0) + 1
        prefs.edit().putInt(key, nextXp).apply()
        return getLevel(characterId)
    }

    fun getXp(characterId: String): Int = prefs.getInt("xp_$characterId", 0)

    fun getLevel(characterId: String): Int {
        val xp = getXp(characterId)
        return (xp / 5) + 1
    }

    fun buildBondPrompt(characterId: String): String {
        val lvl = getLevel(characterId)
        return "Bond Level with user: $lvl/20 (higher means warmer, closer, and more familiar tone)."
    }
}
