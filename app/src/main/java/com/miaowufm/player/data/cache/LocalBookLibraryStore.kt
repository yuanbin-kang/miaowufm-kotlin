package com.miaowufm.player.data.cache

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.miaowufm.player.data.model.BookIndex
import com.miaowufm.player.data.model.BookItem
import com.miaowufm.player.data.model.BookReadRecord

/**
 * 非 VIP / 未登录用户使用的本地小说收藏和阅读记录。
 * 这里只落到本机 SharedPreferences，不调用云端接口，不参与多端同步。
 */
object LocalBookLibraryStore {
    private const val PREFS_NAME = "miaowufm_local_book_library"
    private const val KEY_FAVORITES = "favorites_json"
    private const val KEY_READ_HISTORY = "read_history_json"
    private const val MAX_FAVORITES = 300
    private const val MAX_HISTORY = 300

    @Volatile
    private var appContext: Context? = null
    private val gson = Gson()
    private val bookListType = TypeToken.getParameterized(List::class.java, BookItem::class.java).type
    private val readListType = TypeToken.getParameterized(List::class.java, BookReadRecord::class.java).type

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun favoriteIds(): Set<String> = favorites().map { it.bookId }.filter { it.isNotBlank() }.toSet()

    fun favorites(): List<BookItem> {
        val context = appContext ?: return emptyList()
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_FAVORITES, null)
        return runCatching { gson.fromJson<List<BookItem>>(raw ?: "[]", bookListType).orEmpty() }
            .getOrDefault(emptyList())
            .filter { it.bookId.isNotBlank() }
            .distinctBy { it.bookId }
            .take(MAX_FAVORITES)
    }

    fun setFavorite(book: BookItem, favorite: Boolean): List<BookItem> {
        val bid = book.bookId.trim()
        if (bid.isBlank()) return favorites()
        val current = favorites().filterNot { it.bookId == bid }
        val next = if (favorite) listOf(book) + current else current
        writeFavorites(next.take(MAX_FAVORITES))
        return favorites()
    }

    fun deleteFavorites(bookIds: Set<String>): List<BookItem> {
        val ids = bookIds.filter { it.isNotBlank() }.toSet()
        val next = favorites().filterNot { it.bookId in ids }
        writeFavorites(next)
        return favorites()
    }

    fun readHistory(): List<BookReadRecord> {
        val context = appContext ?: return emptyList()
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_READ_HISTORY, null)
        return runCatching { gson.fromJson<List<BookReadRecord>>(raw ?: "[]", readListType).orEmpty() }
            .getOrDefault(emptyList())
            .filter { it.bookId.isNotBlank() }
            .sortedByDescending { it.updatedAt }
            .distinctBy { it.bookId }
            .take(MAX_HISTORY)
    }

    fun upsertReadProgress(
        book: BookItem?,
        bookId: String,
        bookName: String,
        coverImgUrl: String?,
        chapter: BookIndex,
        chapterIndex: Int,
        chapterTotal: Int,
        pageIndex: Int = 0,
        pageTotal: Int = 0
    ): List<BookReadRecord> {
        val bid = bookId.trim().ifBlank { book?.bookId?.trim().orEmpty() }
        if (bid.isBlank()) return readHistory()
        val safeChapterTotal = chapterTotal.coerceAtLeast(0)
        val safeChapterIndex = chapterIndex.coerceAtLeast(0)
        val safePageTotal = pageTotal.coerceAtLeast(0)
        val safePageIndex = if (safePageTotal > 0) pageIndex.coerceIn(0, safePageTotal - 1) else pageIndex.coerceAtLeast(0)
        val progress = if (safeChapterTotal > 0) {
            val pagePart = if (safePageTotal > 0) ((safePageIndex + 1).toFloat() / safePageTotal.toFloat()) else 1f
            (((safeChapterIndex + pagePart) * 100f) / safeChapterTotal).toInt().coerceIn(0, 100)
        } else {
            0
        }
        val record = BookReadRecord(
            bookId = bid,
            bookName = book?.bookName?.takeIf { it.isNotBlank() } ?: bookName.ifBlank { "小说" },
            name = book?.bookName?.takeIf { it.isNotBlank() } ?: bookName.ifBlank { "小说" },
            coverImgUrl = coverImgUrl ?: book?.displayCoverUrl,
            indexId = chapter.indexId,
            indexName = chapter.displayTitle,
            chapterIndex = safeChapterIndex,
            chapterTotal = safeChapterTotal,
            pageIndex = safePageIndex,
            pageTotal = safePageTotal,
            progressPercent = progress,
            updatedAt = System.currentTimeMillis()
        )
        val next = (listOf(record) + readHistory().filterNot { it.bookId == bid })
            .sortedByDescending { it.updatedAt }
            .take(MAX_HISTORY)
        writeReadHistory(next)
        return readHistory()
    }

    fun deleteReadHistory(bookIds: Set<String>): List<BookReadRecord> {
        val ids = bookIds.filter { it.isNotBlank() }.toSet()
        val next = readHistory().filterNot { it.bookId in ids }
        writeReadHistory(next)
        return readHistory()
    }

    private fun writeFavorites(items: List<BookItem>) {
        val context = appContext ?: return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FAVORITES, gson.toJson(items.filter { it.bookId.isNotBlank() }.distinctBy { it.bookId }.take(MAX_FAVORITES)))
            .apply()
    }

    private fun writeReadHistory(items: List<BookReadRecord>) {
        val context = appContext ?: return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_READ_HISTORY, gson.toJson(items.filter { it.bookId.isNotBlank() }.distinctBy { it.bookId }.take(MAX_HISTORY)))
            .apply()
    }
}
