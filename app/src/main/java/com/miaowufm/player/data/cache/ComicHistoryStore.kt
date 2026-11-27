package com.miaowufm.player.data.cache

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.miaowufm.player.data.model.ComicReadRecord

object ComicHistoryStore {
    private const val PREFS_NAME = "miaowufm_comic_history"
    private const val KEY_RECORDS = "records"
    private const val KEY_FAVORITE_IDS = "favorite_ids"
    private const val MAX_RECORDS = 100

    @Volatile
    private var appContext: Context? = null
    private val gson = Gson()
    private val listType = TypeToken.getParameterized(List::class.java, ComicReadRecord::class.java).type

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun list(): List<ComicReadRecord> {
        val context = appContext ?: return emptyList()
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_RECORDS, null)
        return runCatching {
            gson.fromJson<List<ComicReadRecord>>(raw ?: "[]", listType).orEmpty()
        }.getOrDefault(emptyList())
            .filter { it.comicId.isNotBlank() }
            .sortedByDescending { it.updatedAt }
            .distinctBy { it.comicId }
    }

    fun upsert(record: ComicReadRecord): List<ComicReadRecord> {
        val context = appContext ?: return listOf(record)
        val normalized = record.copy(updatedAt = if (record.updatedAt > 0L) record.updatedAt else System.currentTimeMillis())
        val next = (listOf(normalized) + list().filterNot { it.comicId == normalized.comicId })
            .filter { it.comicId.isNotBlank() }
            .take(MAX_RECORDS)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECORDS, gson.toJson(next))
            .apply()
        return next
    }

    fun delete(comicId: String): List<ComicReadRecord> {
        val context = appContext ?: return emptyList()
        val next = list().filterNot { it.comicId == comicId }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECORDS, gson.toJson(next))
            .apply()
        return next
    }

    fun replaceAll(records: List<ComicReadRecord>): List<ComicReadRecord> {
        val context = appContext ?: return records
        val next = records
            .filter { it.comicId.isNotBlank() }
            .sortedByDescending { it.updatedAt }
            .distinctBy { it.comicId }
            .take(MAX_RECORDS)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECORDS, gson.toJson(next))
            .apply()
        return next
    }

    fun favoriteIds(): Set<String> {
        val context = appContext ?: return emptySet()
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_FAVORITE_IDS, emptySet())
            .orEmpty()
            .filter { it.isNotBlank() }
            .toSet()
    }

    fun setFavorite(comicId: String, favorite: Boolean): Set<String> {
        val context = appContext ?: return emptySet()
        val next = favoriteIds().toMutableSet()
        if (favorite) next.add(comicId) else next.remove(comicId)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_FAVORITE_IDS, next)
            .apply()
        return next
    }

    fun clear(): List<ComicReadRecord> {
        val context = appContext ?: return emptyList()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_RECORDS)
            .apply()
        return emptyList()
    }
}
