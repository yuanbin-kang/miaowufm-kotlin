package com.miaowufm.player.data.book

import android.os.SystemClock
import android.util.Log
import com.google.gson.reflect.TypeToken
import com.miaowufm.player.BuildConfig
import com.miaowufm.player.data.cache.BookChapterCacheStore
import com.miaowufm.player.data.cache.ContentSnapshotStore
import com.miaowufm.player.data.model.BookIndex
import com.miaowufm.player.data.model.BookIndexContent
import com.miaowufm.player.data.model.BookItem
import com.miaowufm.player.data.model.PageData
import com.miaowufm.player.data.repo.MiaoWuRepository
import com.miaowufm.player.download.OfflineContentManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.lang.reflect.Type
import java.util.LinkedHashMap

/** Owns novel catalog/chapter caching and coalesces identical chapter requests. */
class NovelReaderEngine(private val repository: MiaoWuRepository) {
    private val lock = Any()
    private val memory = object : LinkedHashMap<String, BookIndexContent>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, BookIndexContent>?): Boolean = size > 24
    }
    private val inFlight = mutableMapOf<String, CompletableDeferred<Result<BookIndexContent>>>()

    fun peek(bookId: String, chapter: BookIndex, index: Int): BookIndexContent? = synchronized(lock) {
        memory[chapterKey(bookId, chapter, index)]
    }

    fun clearMemoryExcept(bookId: String) = synchronized(lock) {
        val prefix = "$bookId:"
        memory.keys.removeAll { !it.startsWith(prefix) }
    }

    suspend fun loadChapter(
        bookId: String,
        chapter: BookIndex,
        index: Int,
        forceNetwork: Boolean = false
    ): Result<BookIndexContent> {
        val startedAt = SystemClock.elapsedRealtime()
        val key = chapterKey(bookId, chapter, index)
        if (!forceNetwork) synchronized(lock) { memory[key] }?.let {
            debugLog(index, "memory", startedAt, success = true)
            return Result.success(it)
        }

        var owner = false
        val deferred = synchronized(lock) {
            inFlight[key] ?: CompletableDeferred<Result<BookIndexContent>>().also {
                inFlight[key] = it
                owner = true
            }
        }
        if (!owner) {
            val shared = deferred.await()
            debugLog(index, "in-flight", startedAt, shared.isSuccess)
            return shared
        }

        var source = if (forceNetwork) "network(force)" else "network"
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val storageId = chapter.indexId.ifBlank { "chapter_${index + 1}" }
                // Offline files can contain a full chapter and must never be read on the main
                // thread. Keeping the complete resolution path on IO also prevents a directory
                // jump from being delayed by gzip/UTF-8 decoding or cache writes.
                val offline = if (forceNetwork) null else OfflineContentManager.readBookContent(bookId, storageId)
                val diskCache = if (forceNetwork || offline != null) null else BookChapterCacheStore.get(bookId, storageId)
                val cached = offline ?: diskCache
                source = when {
                    offline != null -> "download"
                    diskCache != null -> "disk"
                    forceNetwork -> "network(force)"
                    else -> "network"
                }
                val content = cached ?: repository.getBookContent(chapter).getOrThrow()
                require(content.content.isNotBlank()) { "章节正文为空" }
                synchronized(lock) { memory[key] = content }
                if (cached == null) BookChapterCacheStore.put(bookId, storageId, content)
                content
            }
        }
        synchronized(lock) { inFlight.remove(key) }
        deferred.complete(result)
        debugLog(index, source, startedAt, result.isSuccess)
        return result
    }

    suspend fun cachedBook(bookId: String): BookItem? =
        ContentSnapshotStore.get(bookDetailKey(bookId), BookItem::class.java, CATALOG_MAX_AGE_MS)

    suspend fun cachedIndexes(bookId: String): PageData<BookIndex>? =
        ContentSnapshotStore.get(bookIndexesKey(bookId), BOOK_INDEX_PAGE_TYPE, CATALOG_MAX_AGE_MS)

    suspend fun storeBook(book: BookItem) {
        if (book.bookId.isNotBlank()) ContentSnapshotStore.put(bookDetailKey(book.bookId), book, BookItem::class.java)
    }

    suspend fun storeIndexes(bookId: String, page: PageData<BookIndex>) {
        if (bookId.isNotBlank() && page.rows.isNotEmpty()) {
            ContentSnapshotStore.put(bookIndexesKey(bookId), page, BOOK_INDEX_PAGE_TYPE)
        }
    }

    private fun chapterKey(bookId: String, chapter: BookIndex, index: Int): String =
        "$bookId:${chapter.indexId.ifBlank { "chapter_${index + 1}" }}"

    private fun bookDetailKey(bookId: String) = "book-detail:$bookId"
    private fun bookIndexesKey(bookId: String) = "book-indexes:$bookId"

    private fun debugLog(index: Int, source: String, startedAt: Long, success: Boolean) {
        if (!BuildConfig.DEBUG) return
        Log.d(
            TAG,
            "chapter=${index + 1} source=$source elapsedMs=${SystemClock.elapsedRealtime() - startedAt} success=$success"
        )
    }

    private companion object {
        const val TAG = "NovelReaderEngine"
        const val CATALOG_MAX_AGE_MS = 7L * 24L * 60L * 60L * 1_000L
        val BOOK_INDEX_PAGE_TYPE: Type = TypeToken.getParameterized(PageData::class.java, BookIndex::class.java).type
    }
}
