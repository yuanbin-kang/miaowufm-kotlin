package com.miaowufm.player.data.cache

import android.content.Context
import com.miaowufm.player.data.model.BookIndexContent
import java.io.File
import java.util.LinkedHashMap

object BookChapterCacheStore {
    private const val MAX_MEMORY_ENTRIES = 30
    private const val MAX_DISK_FILES = 240
    private const val MAX_DISK_BYTES = 96L * 1024L * 1024L

    private val lock = Any()
    private val memory = object : LinkedHashMap<String, BookIndexContent>(40, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, BookIndexContent>?): Boolean =
            size > MAX_MEMORY_ENTRIES
    }

    @Volatile
    private var directory: File? = null

    fun initialize(context: Context) {
        synchronized(lock) {
            if (directory != null) return
            directory = File(context.applicationContext.cacheDir, "miaowu_content/book_chapters").apply { mkdirs() }
        }
    }

    fun pruneStartupCache() {
        synchronized(lock) {
            directory?.let { pruneCacheDirectory(it, MAX_DISK_FILES, MAX_DISK_BYTES) }
        }
    }

    fun get(bookId: String, chapterId: String): BookIndexContent? = synchronized(lock) {
        val key = compoundKey(bookId, chapterId) ?: return@synchronized null
        memory[key]?.let { return@synchronized it }
        val dir = directory ?: return@synchronized null
        val file = cacheFile(dir, key)
        val content = runCatching {
            if (!file.isFile) null else cacheGson.fromJson(file.readText(Charsets.UTF_8), BookIndexContent::class.java)
        }.getOrNull()?.takeIf { it.content.isNotBlank() }
        if (content != null) {
            file.setLastModified(System.currentTimeMillis())
            memory[key] = content
        }
        content
    }

    fun put(bookId: String, chapterId: String, content: BookIndexContent) {
        synchronized(lock) {
            val key = compoundKey(bookId, chapterId) ?: return
            if (content.content.isBlank()) return
            memory[key] = content
            val dir = directory ?: return
            runCatching {
                writeTextAtomically(cacheFile(dir, key), cacheGson.toJson(content))
                pruneCacheDirectory(dir, MAX_DISK_FILES, MAX_DISK_BYTES)
            }
        }
    }

    private fun compoundKey(bookId: String, chapterId: String): String? {
        val book = bookId.trim()
        val chapter = chapterId.trim()
        if (book.isBlank() || chapter.isBlank()) return null
        return "$book::$chapter"
    }
}
