package com.miaowufm.player.data.cache

import android.content.Context
import android.content.SharedPreferences

object LocalLibrarySyncStore {
    private const val PREFS_NAME = "miaowu_local_library_sync"

    @Volatile
    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        if (preferences != null) return
        synchronized(this) {
            if (preferences == null) {
                preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            }
        }
    }

    fun isSynced(userKey: String, fingerprint: String): Boolean {
        val user = userKey.trim()
        val value = fingerprint.trim()
        if (user.isBlank() || value.isBlank()) return false
        return preferences?.getString(keyFor(user), null) == value
    }

    fun markSynced(userKey: String, fingerprint: String) {
        val user = userKey.trim()
        val value = fingerprint.trim()
        if (user.isBlank() || value.isBlank()) return
        preferences?.edit()?.putString(keyFor(user), value)?.apply()
    }

    private fun keyFor(userKey: String): String = "user_" + stableCacheKey(userKey)
}
