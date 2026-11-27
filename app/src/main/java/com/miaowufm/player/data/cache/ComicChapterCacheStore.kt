package com.miaowufm.player.data.cache

import android.content.Context
import com.miaowufm.player.data.model.DramaSeriesDetail
import java.io.File
import java.util.LinkedHashMap

object ComicChapterCacheStore {
    private const val MAX_MEMORY_ENTRIES = 24
    private const val MAX_DISK_FILES = 180
    private const val MAX_DISK_BYTES = 160L * 1024L * 1024L

    private val lock = Any()
    private val memory = object : LinkedHashMap<String, DramaSeriesDetail>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DramaSeriesDetail>?): Boolean =
            size > MAX_MEMORY_ENTRIES
    }

    @Volatile
    private var directory: File? = null

    fun initialize(context: Context) {
        synchronized(lock) {
            if (directory != null) return
            directory = File(context.applicationContext.cacheDir, "miaowu_content/comic_chapters").apply { mkdirs() }
        }
    }

    fun pruneStartupCache() {
        synchronized(lock) {
            directory?.let { pruneCacheDirectory(it, MAX_DISK_FILES, MAX_DISK_BYTES) }
        }
    }

    fun get(seriesId: String): DramaSeriesDetail? = synchronized(lock) {
        val key = seriesId.trim()
        if (key.isBlank()) return@synchronized null
        memory[key]?.let { return@synchronized it }
        val dir = directory ?: return@synchronized null
        val file = cacheFile(dir, key)
        val detail = runCatching {
            if (!file.isFile) null else cacheGson.fromJson(file.readText(Charsets.UTF_8), DramaSeriesDetail::class.java)
        }.getOrNull()?.takeIf { it.dramaSeriesId.isNotBlank() || it.dramaSeriesImgVos != null }
        if (detail != null) {
            file.setLastModified(System.currentTimeMillis())
            memory[key] = detail
        }
        detail
    }

    fun put(seriesId: String, detail: DramaSeriesDetail) {
        synchronized(lock) {
            val key = seriesId.trim().ifBlank { detail.dramaSeriesId.trim() }
            if (key.isBlank()) return
            memory[key] = detail
            val dir = directory ?: return
            runCatching {
                writeTextAtomically(cacheFile(dir, key), cacheGson.toJson(detail))
                pruneCacheDirectory(dir, MAX_DISK_FILES, MAX_DISK_BYTES)
            }
        }
    }
}
