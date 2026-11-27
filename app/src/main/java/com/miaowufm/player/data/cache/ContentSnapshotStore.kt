package com.miaowufm.player.data.cache

import android.content.Context
import com.google.gson.JsonElement
import java.io.File
import java.lang.reflect.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ContentSnapshotStore {
    private const val MAX_DISK_FILES = 160
    private const val MAX_DISK_BYTES = 48L * 1024L * 1024L

    private data class SnapshotEnvelope(
        val savedAt: Long = 0L,
        val value: JsonElement? = null
    )

    @Volatile
    private var directory: File? = null

    fun initialize(context: Context) {
        if (directory != null) return
        synchronized(this) {
            if (directory == null) {
                directory = File(context.applicationContext.cacheDir, "miaowu_content/snapshots").apply { mkdirs() }
            }
        }
    }

    fun pruneStartupCache() {
        synchronized(this) {
            directory?.let { pruneCacheDirectory(it, MAX_DISK_FILES, MAX_DISK_BYTES) }
        }
    }

    suspend fun <T> get(key: String, clazz: Class<T>, maxAgeMs: Long): T? =
        getInternal(key, clazz, maxAgeMs)

    suspend fun <T> get(key: String, type: Type, maxAgeMs: Long): T? =
        getInternal(key, type, maxAgeMs)

    suspend fun <T> put(key: String, value: T, clazz: Class<T>) {
        putInternal(key, value, clazz)
    }

    suspend fun <T> put(key: String, value: T, type: Type) {
        putInternal(key, value, type)
    }

    private suspend fun <T> getInternal(key: String, type: Type, maxAgeMs: Long): T? = withContext(Dispatchers.IO) {
        val normalizedKey = key.trim()
        val dir = directory
        if (normalizedKey.isBlank() || dir == null) return@withContext null
        val file = cacheFile(dir, normalizedKey)
        if (!file.isFile) return@withContext null
        runCatching {
            val envelope = cacheGson.fromJson(file.readText(Charsets.UTF_8), SnapshotEnvelope::class.java)
            val savedAt = envelope.savedAt.takeIf { it > 0L } ?: file.lastModified()
            if (maxAgeMs >= 0L && System.currentTimeMillis() - savedAt > maxAgeMs) {
                file.delete()
                return@runCatching null
            }
            val element = envelope.value ?: return@runCatching null
            file.setLastModified(System.currentTimeMillis())
            cacheGson.fromJson<T>(element, type)
        }.getOrNull()
    }

    private suspend fun <T> putInternal(key: String, value: T, type: Type) = withContext(Dispatchers.IO) {
        val normalizedKey = key.trim()
        val dir = directory
        if (normalizedKey.isBlank() || dir == null) return@withContext
        runCatching {
            val envelope = SnapshotEnvelope(
                savedAt = System.currentTimeMillis(),
                value = cacheGson.toJsonTree(value, type)
            )
            writeTextAtomically(cacheFile(dir, normalizedKey), cacheGson.toJson(envelope))
            pruneCacheDirectory(dir, MAX_DISK_FILES, MAX_DISK_BYTES)
        }
    }
}
