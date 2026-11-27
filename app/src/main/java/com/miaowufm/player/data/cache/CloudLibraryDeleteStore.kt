package com.miaowufm.player.data.cache

import android.content.Context
import android.content.SharedPreferences

object CloudLibraryDeleteStore {
    const val DRAMA_FAVORITE = "drama_favorite"
    const val DRAMA_PLAYBACK = "drama_playback"
    const val BOOK_FAVORITE = "book_favorite"
    const val BOOK_READ = "book_read"
    const val COMIC_READ = "comic_read"

    private const val PREFS_NAME = "miaowu_cloud_library_deleted"
    private val lock = Any()

    @Volatile
    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        synchronized(lock) {
            if (preferences == null) {
                preferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            }
        }
    }

    fun mark(userKey: String, kind: String, id: String) {
        synchronized(lock) {
            val normalizedId = id.trim()
            if (normalizedId.isBlank()) return
            val key = storageKey(userKey, kind) ?: return
            val next = preferences?.getStringSet(key, emptySet()).orEmpty().toMutableSet().apply { add(normalizedId) }
            preferences?.edit()?.putStringSet(key, next)?.apply()
        }
    }

    fun unmark(userKey: String, kind: String, id: String) {
        synchronized(lock) {
            val normalizedId = id.trim()
            if (normalizedId.isBlank()) return
            val key = storageKey(userKey, kind) ?: return
            val next = preferences?.getStringSet(key, emptySet()).orEmpty().toMutableSet().apply { remove(normalizedId) }
            preferences?.edit()?.putStringSet(key, next)?.apply()
        }
    }

    fun ids(userKey: String, kind: String): Set<String> = synchronized(lock) {
        val key = storageKey(userKey, kind) ?: return@synchronized emptySet()
        preferences?.getStringSet(key, emptySet()).orEmpty()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
    }

    private fun storageKey(userKey: String, kind: String): String? {
        val user = userKey.trim()
        val type = kind.trim()
        if (user.isBlank() || type.isBlank()) return null
        return stableCacheKey("$user::$type")
    }
}
