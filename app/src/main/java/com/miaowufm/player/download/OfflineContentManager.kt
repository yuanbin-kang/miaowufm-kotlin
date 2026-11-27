package com.miaowufm.player.download

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.miaowufm.player.data.api.RetrofitClient
import com.miaowufm.player.data.comic.ComicSourceManager
import com.miaowufm.player.data.model.BookIndex
import com.miaowufm.player.data.model.BookIndexContent
import com.miaowufm.player.data.model.BookItem
import com.miaowufm.player.data.model.ComicImage
import com.miaowufm.player.data.model.DramaDetail
import com.miaowufm.player.data.model.DramaSeries
import com.miaowufm.player.data.model.DramaSeriesDetail
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** 小说/漫画离线下载类型。 */
enum class OfflineContentType { BOOK, COMIC }

/** 小说章节或漫画单页的离线下载任务。 */
data class OfflineContentTask(
    val id: String,
    val type: OfflineContentType,
    val contentId: String,
    val contentTitle: String,
    val chapterId: String,
    val chapterTitle: String,
    val chapterIndex: Int = 0,
    val chapterTotal: Int = 0,
    val pageIndex: Int = 0,
    val pageTotal: Int = 0,
    val url: String = "",
    val fileName: String,
    val filePath: String = "",
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val errorMessage: String? = null,
    val coverUrl: String? = null,
    val localCoverPath: String = "",
    val fileExtension: String = "bin"
)

data class OfflineContentGroup(
    val type: OfflineContentType,
    val contentId: String,
    val title: String,
    val coverUrl: String?,
    val tasks: List<OfflineContentTask>
) {
    val completedCount: Int get() = tasks.count { it.status == DownloadStatus.COMPLETED }
    val failedCount: Int get() = tasks.count { it.status == DownloadStatus.FAILED }
    val downloadingCount: Int get() = tasks.count { it.status == DownloadStatus.DOWNLOADING }
    val queuedCount: Int get() = tasks.count { it.status == DownloadStatus.QUEUED }
    val pausedCount: Int get() = tasks.count { it.status == DownloadStatus.PAUSED }
    val totalCount: Int get() = tasks.size
    val isCompleted: Boolean get() = tasks.isNotEmpty() && completedCount == tasks.size
}

/**
 * 小说/漫画离线内容管理器。
 *
 * 小说保存为 App 私有目录里的 txt；漫画保存为 App 私有目录里的图片文件。
 * 外部文件管理器不可直接访问，阅读时通过 file:// URI 交给正文页/Coil 加载。
 */
object OfflineContentManager {
    private const val PREFS_NAME = "miaowufm_offline_content"
    private const val PREF_TASKS = "tasks"
    private const val ROOT_DIR = "miaowufm_offline_content"
    private const val DOWNLOAD_USER_AGENT = "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36"
    private const val DOWNLOAD_CONNECT_TIMEOUT_SECONDS = 30L
    private const val DOWNLOAD_READ_TIMEOUT_SECONDS = 300L
    private const val DOWNLOAD_WRITE_TIMEOUT_SECONDS = 120L

    private val gson = Gson()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadClient by lazy {
        RetrofitClient.okHttpClient.newBuilder()
            .connectTimeout(DOWNLOAD_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(DOWNLOAD_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(DOWNLOAD_WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
    private val lock = Any()

    private lateinit var appContext: Context
    private var initialized = false
    private var isProcessing = false

    private val _tasks = MutableStateFlow<List<OfflineContentTask>>(emptyList())
    val tasks: StateFlow<List<OfflineContentTask>> = _tasks.asStateFlow()

    fun initialize(context: Context) {
        if (initialized) return
        appContext = context.applicationContext
        initialized = true
        _tasks.value = loadPersistedTasks()
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "offline initialize: tasks=${_tasks.value.size}, queued=${_tasks.value.count { it.status == DownloadStatus.QUEUED }}")
        if (_tasks.value.any { it.status == DownloadStatus.QUEUED }) startQueueIfNeeded()
    }

    fun enqueueComicImageTasks(newTasks: List<OfflineContentTask>): Int {
        ensureInitialized()
        val added = synchronized(lock) {
            val existingIds = _tasks.value
                .filter { it.status != DownloadStatus.FAILED }
                .map { it.id }
                .toSet()
            newTasks
                .filter { it.type == OfflineContentType.COMIC && it.url.isNotBlank() && it.id !in existingIds }
        }
        if (added.isEmpty()) {
            if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "comic enqueue ignored: incoming=${newTasks.size}, reason=empty_or_duplicate_or_blank_url")
            return 0
        }
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(
            appContext,
            "comic enqueue added=${added.size}, incoming=${newTasks.size}, firstTask=${added.firstOrNull()?.id.orEmpty()}, firstUrl=${DownloadDebugLogger.safeUrl(added.firstOrNull()?.url.orEmpty())}"
        )
        val addedIds = added.map { it.id }.toSet()
        mutateTasks { current -> current.filterNot { it.id in addedIds && it.status == DownloadStatus.FAILED } + added }
        startQueueIfNeeded()
        return added.size
    }

    fun markBookChapterDownloading(
        book: BookItem?,
        bookId: String,
        bookTitle: String,
        chapter: BookIndex,
        chapterIndex: Int,
        chapterTotal: Int
    ) {
        ensureInitialized()
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "book mark downloading: bookId=$bookId, chapter=${chapter.indexId}, index=$chapterIndex/$chapterTotal")
        val task = createBookTask(book, bookId, bookTitle, chapter, chapterIndex, chapterTotal, DownloadStatus.DOWNLOADING)
        mutateTasks { current -> current.filterNot { it.id == task.id } + task }
    }

    fun saveBookChapter(
        book: BookItem?,
        bookId: String,
        bookTitle: String,
        chapter: BookIndex,
        chapterIndex: Int,
        chapterTotal: Int,
        content: BookIndexContent
    ) {
        ensureInitialized()
        val task = createBookTask(book, bookId, bookTitle, chapter, chapterIndex, chapterTotal, DownloadStatus.COMPLETED)
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "book save start: taskId=${task.id}, title=${task.chapterTitle}, contentLength=${content.content.length}")
        val file = storedFileFor(task)
        val text = buildString {
            val title = content.title.ifBlank { chapter.displayTitle }
            if (title.isNotBlank()) {
                append(title.trim())
                append("\n\n")
            }
            append(content.content)
        }
        file.parentFile?.mkdirs()
        file.writeText(text, Charsets.UTF_8)
        val completed = task.copy(
            filePath = file.absolutePath,
            progress = 1f,
            downloadedBytes = file.length(),
            totalBytes = file.length(),
            errorMessage = null
        )
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "book save success: taskId=${task.id}, file=${file.absolutePath}, size=${file.length()}")
        mutateTasks { current -> current.filterNot { it.id == task.id } + completed }
        if (!completed.coverUrl.isNullOrBlank()) {
            scope.launch {
                val coverPath = downloadCompanionCover(completed)
                if (coverPath.isNotBlank()) updateTask(completed.id) { it.copy(localCoverPath = coverPath) }
            }
        }
    }

    fun markBookChapterFailed(
        book: BookItem?,
        bookId: String,
        bookTitle: String,
        chapter: BookIndex,
        chapterIndex: Int,
        chapterTotal: Int,
        error: String
    ) {
        ensureInitialized()
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.e(appContext, "book mark failed: bookId=$bookId, chapter=${chapter.indexId}, index=$chapterIndex/$chapterTotal, error=$error")
        val task = createBookTask(book, bookId, bookTitle, chapter, chapterIndex, chapterTotal, DownloadStatus.FAILED)
            .copy(errorMessage = error)
        mutateTasks { current -> current.filterNot { it.id == task.id } + task }
    }

    fun retry(taskId: String) {
        ensureInitialized()
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "offline retry requested: taskId=$taskId")
        mutateTasks { tasks ->
            tasks.map { task ->
                if (task.id == taskId && task.status == DownloadStatus.FAILED && task.type == OfflineContentType.COMIC && task.url.isNotBlank()) {
                    storedFileFor(task).delete()
                    task.copy(
                        status = DownloadStatus.QUEUED,
                        progress = 0f,
                        downloadedBytes = 0L,
                        totalBytes = -1L,
                        errorMessage = null,
                        filePath = ""
                    )
                } else task
            }
        }
        startQueueIfNeeded()
    }

    fun retryContent(type: OfflineContentType, contentId: String) {
        ensureInitialized()
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "offline retry content: type=$type, contentId=$contentId")
        mutateTasks { tasks ->
            tasks.map { task ->
                if (task.type == type && task.contentId == contentId && task.status == DownloadStatus.FAILED && task.type == OfflineContentType.COMIC && task.url.isNotBlank()) {
                    storedFileFor(task).delete()
                    task.copy(status = DownloadStatus.QUEUED, progress = 0f, downloadedBytes = 0L, totalBytes = -1L, errorMessage = null, filePath = "")
                } else task
            }
        }
        startQueueIfNeeded()
    }

    fun pauseContent(type: OfflineContentType, contentId: String) {
        ensureInitialized()
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "offline pause content: type=$type, contentId=$contentId")
        if (type != OfflineContentType.COMIC) return
        mutateTasks { tasks ->
            tasks.map { task ->
                if (task.type == type && task.contentId == contentId && task.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING)) {
                    task.copy(status = DownloadStatus.PAUSED, errorMessage = null)
                } else task
            }
        }
    }

    fun resumeContent(type: OfflineContentType, contentId: String) {
        ensureInitialized()
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "offline resume content: type=$type, contentId=$contentId")
        if (type != OfflineContentType.COMIC) return
        mutateTasks { tasks ->
            tasks.map { task ->
                if (task.type == type && task.contentId == contentId && task.status == DownloadStatus.PAUSED && task.url.isNotBlank()) {
                    task.copy(status = DownloadStatus.QUEUED, errorMessage = null)
                } else task
            }
        }
        startQueueIfNeeded()
    }

    fun remove(taskId: String) {
        ensureInitialized()
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "offline remove requested: taskId=$taskId")
        val task = _tasks.value.firstOrNull { it.id == taskId && it.status != DownloadStatus.DOWNLOADING }
        task?.let { storedFileFor(it).delete() }
        mutateTasks { tasks -> tasks.filterNot { it.id == taskId && it.status != DownloadStatus.DOWNLOADING } }
    }

    fun removeContent(type: OfflineContentType, contentId: String) {
        ensureInitialized()
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "offline remove content: type=$type, contentId=$contentId")
        _tasks.value
            .filter { it.type == type && it.contentId == contentId && it.status != DownloadStatus.DOWNLOADING }
            .forEach { storedFileFor(it).delete() }
        mutateTasks { tasks -> tasks.filterNot { it.type == type && it.contentId == contentId && it.status != DownloadStatus.DOWNLOADING } }
    }

    fun groups(type: OfflineContentType): List<OfflineContentGroup> {
        ensureInitialized()
        return _tasks.value
            .filter { it.type == type }
            .groupBy { it.contentId }
            .map { (contentId, items) ->
                val sorted = items.sortedWith(compareBy<OfflineContentTask> { it.chapterIndex }.thenBy { it.pageIndex })
                OfflineContentGroup(
                    type = type,
                    contentId = contentId,
                    title = sorted.firstOrNull()?.contentTitle?.ifBlank { contentId } ?: contentId,
                    coverUrl = sorted.firstOrNull { it.localCoverPath.isNotBlank() && File(it.localCoverPath).exists() }
                        ?.localCoverPath
                        ?.let { Uri.fromFile(File(it)).toString() }
                        ?: sorted.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
                    tasks = sorted
                )
            }
            .sortedBy { it.title }
    }

    fun completedCount(type: OfflineContentType, contentId: String): Int {
        ensureInitialized()
        return _tasks.value.count { it.type == type && it.contentId == contentId && it.status == DownloadStatus.COMPLETED }
    }

    fun totalCount(type: OfflineContentType, contentId: String): Int {
        ensureInitialized()
        return _tasks.value.count { it.type == type && it.contentId == contentId }
    }

    fun readBookContent(bookId: String, chapterId: String): BookIndexContent? {
        ensureInitialized()
        val task = _tasks.value.firstOrNull {
            it.type == OfflineContentType.BOOK &&
                it.contentId == bookId &&
                it.chapterId == chapterId &&
                it.status == DownloadStatus.COMPLETED
        } ?: return null
        val file = storedFileFor(task)
        if (!file.exists() || file.length() == 0L) return null
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        return BookIndexContent(
            indexId = task.chapterId,
            title = task.chapterTitle,
            content = text
        )
    }

    fun offlineBookIndexes(bookId: String): List<BookIndex> {
        ensureInitialized()
        return _tasks.value
            .filter { it.type == OfflineContentType.BOOK && it.contentId == bookId && it.status == DownloadStatus.COMPLETED }
            .sortedBy { it.chapterIndex }
            .distinctBy { it.chapterId }
            .map { task ->
                BookIndex(
                    indexId = task.chapterId,
                    indexName = task.chapterTitle,
                    content = "offline://book/${task.contentId}/${task.chapterId}",
                    orderNum = task.chapterIndex + 1
                )
            }
    }

    fun offlineBookItem(bookId: String): BookItem? {
        ensureInitialized()
        val first = _tasks.value.firstOrNull { it.type == OfflineContentType.BOOK && it.contentId == bookId } ?: return null
        return BookItem(
            bookId = first.contentId,
            bookName = first.contentTitle,
            coverImgUrl = first.localCoverPath.takeIf { it.isNotBlank() && File(it).exists() }?.let { Uri.fromFile(File(it)).toString() } ?: first.coverUrl,
            indexTotal = first.chapterTotal
        )
    }

    fun offlineComicDetail(comicId: String): DramaDetail? {
        ensureInitialized()
        val tasks = _tasks.value.filter { it.type == OfflineContentType.COMIC && it.contentId == comicId }
        val first = tasks.firstOrNull() ?: return null
        val knownChapterCount = tasks.map { it.chapterId }.distinct().size
        val expectedChapterTotal = tasks.maxOfOrNull { it.chapterTotal.takeIf { total -> total > 0 } ?: 0 }
            ?.takeIf { it > 0 }
            ?: knownChapterCount
        val allCompleted = tasks.isNotEmpty() && tasks.all { it.status == DownloadStatus.COMPLETED }
        return DramaDetail(
            dramaId = first.contentId,
            name = first.contentTitle,
            dramaType = 1,
            coverImgUrl = first.localCoverPath.takeIf { it.isNotBlank() && File(it).exists() }?.let { Uri.fromFile(File(it)).toString() } ?: first.coverUrl,
            stateFlag = if (allCompleted) "已下载" else "下载中",
            dramaSeriesTotal = expectedChapterTotal,
            dramaSeriesList = offlineComicSeriesList(comicId)
        )
    }

    fun offlineComicSeriesList(comicId: String): List<DramaSeries> {
        ensureInitialized()
        return _tasks.value
            .filter { it.type == OfflineContentType.COMIC && it.contentId == comicId }
            .groupBy { it.chapterId }
            .mapNotNull { (_, items) ->
                val first = items.minByOrNull { it.chapterIndex } ?: return@mapNotNull null
                DramaSeries(
                    dramaSeriesId = first.chapterId,
                    name = first.chapterTitle,
                    orderNum = first.chapterIndex + 1,
                    isRelease = 1
                )
            }
            .sortedBy { it.orderNum }
    }

    fun offlineComicSeriesDetail(comicId: String, chapterId: String): DramaSeriesDetail? {
        ensureInitialized()
        val items = _tasks.value
            .filter {
                it.type == OfflineContentType.COMIC &&
                    it.contentId == comicId &&
                    it.chapterId == chapterId &&
                    it.status == DownloadStatus.COMPLETED
            }
            .sortedBy { it.pageIndex }
        if (items.isEmpty()) return null
        return DramaSeriesDetail(
            dramaSeriesId = chapterId,
            name = items.first().chapterTitle,
            orderNum = items.first().chapterIndex + 1,
            dramaId = comicId,
            dramaSeriesImgVos = items.mapIndexed { index, task ->
                ComicImage(imgName = Uri.fromFile(storedFileFor(task)).toString(), sort = index + 1)
            }
        )
    }

    fun createComicImageTasks(
        detail: DramaDetail,
        chapter: DramaSeries,
        seriesDetail: DramaSeriesDetail,
        chapterIndex: Int,
        chapterTotal: Int
    ): List<OfflineContentTask> {
        val images = seriesDetail.dramaSeriesImgVos.orEmpty()
            .filter { it.imageUrl.isNotBlank() }
            .sortedWith(compareBy<ComicImage> { it.sort.takeIf { sort -> sort > 0 } ?: Int.MAX_VALUE }.thenBy { it.imageUrl })
        return images.mapIndexed { pageIndex, image ->
            val imageUrl = image.imageUrl.trim()
            val taskId = "comic_${detail.dramaId}_${chapter.dramaSeriesId}_${pageIndex + 1}"
            val ext = extensionFromUrl(imageUrl, fallback = "jpg")
            OfflineContentTask(
                id = taskId,
                type = OfflineContentType.COMIC,
                contentId = detail.dramaId,
                contentTitle = detail.name.ifBlank { "漫画" },
                chapterId = chapter.dramaSeriesId,
                chapterTitle = chapter.name.ifBlank { "第${chapterIndex + 1}话" },
                chapterIndex = chapterIndex,
                chapterTotal = chapterTotal,
                pageIndex = pageIndex,
                pageTotal = images.size,
                url = imageUrl,
                fileName = "${sha256("$taskId|$imageUrl")}.${ext}",
                coverUrl = detail.coverImgUrl,
                fileExtension = ext
            )
        }
    }

    private fun createBookTask(
        book: BookItem?,
        bookId: String,
        bookTitle: String,
        chapter: BookIndex,
        chapterIndex: Int,
        chapterTotal: Int,
        status: DownloadStatus
    ): OfflineContentTask {
        val safeBookId = book?.bookId?.takeIf { it.isNotBlank() } ?: bookId
        val safeBookTitle = book?.bookName?.takeIf { it.isNotBlank() } ?: bookTitle.ifBlank { "小说" }
        val chapterId = chapter.indexId.ifBlank { "chapter_${chapterIndex + 1}" }
        val taskId = "book_${safeBookId}_$chapterId"
        return OfflineContentTask(
            id = taskId,
            type = OfflineContentType.BOOK,
            contentId = safeBookId,
            contentTitle = safeBookTitle,
            chapterId = chapterId,
            chapterTitle = chapter.displayTitle.ifBlank { "第${chapterIndex + 1}章" },
            chapterIndex = chapterIndex,
            chapterTotal = chapterTotal,
            pageIndex = 0,
            pageTotal = 1,
            url = chapter.contentUrl.orEmpty(),
            fileName = "${sha256(taskId)}.txt",
            status = status,
            coverUrl = book?.displayCoverUrl,
            fileExtension = "txt"
        )
    }

    private fun startQueueIfNeeded() {
        val shouldStart = synchronized(lock) {
            if (isProcessing) false else {
                isProcessing = true
                true
            }
        }
        if (!shouldStart) return
        scope.launch {
            try {
                processQueue()
            } finally {
                synchronized(lock) { isProcessing = false }
                if (_tasks.value.any { it.status == DownloadStatus.QUEUED }) startQueueIfNeeded()
            }
        }
    }

    private suspend fun processQueue() {
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "offline queue start: queued=${_tasks.value.count { it.status == DownloadStatus.QUEUED }}")
        while (true) {
            val task = _tasks.value.firstOrNull { it.status == DownloadStatus.QUEUED } ?: break
            if (task.type == OfflineContentType.COMIC) downloadBinaryTask(task) else {
                if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.e(appContext, "offline unsupported queued task: id=${task.id}, type=${task.type}")
                updateTask(task.id) { it.copy(status = DownloadStatus.FAILED, errorMessage = "小说章节需通过正文接口保存") }
            }
        }
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "offline queue end: failed=${_tasks.value.count { it.status == DownloadStatus.FAILED }}, completed=${_tasks.value.count { it.status == DownloadStatus.COMPLETED }}")
    }

    private suspend fun downloadBinaryTask(task: OfflineContentTask) = withContext(Dispatchers.IO) {
        val targetFile = storedFileFor(task)
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(
            appContext,
            "comic task start: id=${task.id}, contentId=${task.contentId}, chapterId=${task.chapterId}, page=${task.pageIndex + 1}/${task.pageTotal}, target=${targetFile.absolutePath}, url=${DownloadDebugLogger.safeUrl(task.url)}"
        )
        updateTask(task.id) { it.copy(status = DownloadStatus.DOWNLOADING, filePath = targetFile.absolutePath, errorMessage = null) }
        try {
            targetFile.parentFile?.mkdirs()
            if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "comic request start: id=${task.id}, url=${DownloadDebugLogger.safeUrl(task.url)}, referer=${refererForUrl(task.url).orEmpty()}")
            val request = buildDownloadRequest(task.url)
            var written = 0L
            var total = -1L
            val client = if (ComicSourceManager.isExternalContent(task.contentId)) {
                ComicSourceManager.imageClient
            } else {
                downloadClient
            }
            client.newCall(request).execute().use { response ->
                if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(
                    appContext,
                    "comic response: id=${task.id}, code=${response.code}, message=${response.message}, contentLength=${response.body?.contentLength() ?: -1L}, contentType=${response.body?.contentType()}"
                )
                if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
                val body = response.body ?: throw IllegalStateException("响应内容为空")
                total = body.contentLength()
                body.byteStream().use { input ->
                    targetFile.outputStream().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            written += read
                            val progress = if (total > 0) (written.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                            updateTask(task.id) { current -> current.copy(progress = progress, downloadedBytes = written, totalBytes = total) }
                            if (_tasks.value.firstOrNull { it.id == task.id }?.status == DownloadStatus.PAUSED) {
                                if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "comic task paused: id=${task.id}, bytes=$written/$total")
                                targetFile.delete()
                                updateTask(task.id) { current ->
                                    current.copy(progress = 0f, downloadedBytes = 0L, totalBytes = total, filePath = "", errorMessage = null)
                                }
                                return@withContext
                            }
                        }
                        output.flush()
                    }
                }
            }
            if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "comic task success: id=${task.id}, bytes=$written/$total, file=${targetFile.absolutePath}, size=${targetFile.length()}")
            val coverPath = downloadCompanionCover(task)
            updateTask(task.id) {
                it.copy(
                    status = DownloadStatus.COMPLETED,
                    progress = 1f,
                    downloadedBytes = written,
                    totalBytes = total,
                    filePath = targetFile.absolutePath,
                    localCoverPath = coverPath.ifBlank { it.localCoverPath },
                    errorMessage = null
                )
            }
        } catch (e: Exception) {
            if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.e(
                appContext,
                "comic task failed: id=${task.id}, page=${task.pageIndex + 1}/${task.pageTotal}, partialSize=${targetFile.length()}, url=${DownloadDebugLogger.safeUrl(task.url)}, error=${e.javaClass.simpleName}: ${e.message}",
                e
            )
            targetFile.delete()
            updateTask(task.id) {
                it.copy(status = DownloadStatus.FAILED, progress = 0f, filePath = "", errorMessage = e.message ?: "下载失败")
            }
        }
    }


    private suspend fun downloadCompanionCover(task: OfflineContentTask): String = withContext(Dispatchers.IO) {
        val url = task.coverUrl?.trim().orEmpty()
        if (url.isBlank() || !(url.startsWith("http://", true) || url.startsWith("https://", true))) return@withContext ""
        val target = coverFileFor(task)
        if (target.exists() && target.length() > 0L) return@withContext target.absolutePath
        runCatching {
            target.parentFile?.mkdirs()
            val client = if (ComicSourceManager.isExternalContent(task.contentId)) {
                ComicSourceManager.imageClient
            } else {
                downloadClient
            }
            client.newCall(buildDownloadRequest(url)).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body ?: error("封面响应为空")
                body.byteStream().use { input -> target.outputStream().use { output -> input.copyTo(output) } }
            }
            target.takeIf { it.exists() && it.length() > 0L }?.absolutePath.orEmpty()
        }.getOrElse {
            target.delete()
            if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.e(appContext, "cover download failed: contentId=${task.contentId}, error=${it.message}", it)
            ""
        }
    }

    private fun coverFileFor(task: OfflineContentTask): File {
        ensureInitialized()
        val typeDir = if (task.type == OfflineContentType.BOOK) "books" else "comics"
        val root = File(appContext.filesDir, "$ROOT_DIR/$typeDir/${sha256(task.contentId).take(16)}/resources")
        val ext = extensionFromUrl(task.coverUrl.orEmpty(), "jpg")
        return File(root, "cover.$ext")
    }

    private fun buildDownloadRequest(url: String): Request {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", DOWNLOAD_USER_AGENT)
            .header("Accept", "image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .header("Accept-Encoding", "identity")
            .header("Connection", "keep-alive")
            .header("Cache-Control", "no-cache")
        refererForUrl(url)?.let { referer ->
            builder.header("Referer", referer)
            originForUrl(referer)?.let { builder.header("Origin", it) }
        }
        return builder.build()
    }

    private fun refererForUrl(url: String): String? {
        return runCatching {
            val uri = Uri.parse(url)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            if ((scheme != "http" && scheme != "https") || host.isNullOrBlank()) return@runCatching null
            val port = if (uri.port > 0) ":${uri.port}" else ""
            val base = "$scheme://$host$port"
            val path = uri.encodedPath.orEmpty()
            if (path.contains('/')) {
                val dir = path.substringBeforeLast('/', missingDelimiterValue = "")
                if (dir.isNotBlank()) return@runCatching "$base$dir/"
            }
            "$base/"
        }.getOrNull()
    }

    private fun originForUrl(url: String): String? {
        return runCatching {
            val uri = Uri.parse(url)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            if ((scheme == "http" || scheme == "https") && !host.isNullOrBlank()) {
                val port = if (uri.port > 0) ":${uri.port}" else ""
                "$scheme://$host$port"
            } else null
        }.getOrNull()
    }

    private fun updateTask(taskId: String, mapper: (OfflineContentTask) -> OfflineContentTask) {
        mutateTasks { tasks -> tasks.map { if (it.id == taskId) mapper(it) else it } }
    }

    private fun mutateTasks(mapper: (List<OfflineContentTask>) -> List<OfflineContentTask>) {
        synchronized(lock) {
            val next = mapper(_tasks.value)
                .sortedWith(compareBy<OfflineContentTask> { it.type.name }.thenBy { it.contentTitle }.thenBy { it.chapterIndex }.thenBy { it.pageIndex })
            _tasks.value = next
            persistTasks(next)
        }
    }

    private fun storedFileFor(task: OfflineContentTask): File {
        ensureInitialized()
        val typeDir = when (task.type) {
            OfflineContentType.BOOK -> "books"
            OfflineContentType.COMIC -> "comics"
        }
        val root = File(appContext.filesDir, "$ROOT_DIR/$typeDir/${sha256(task.contentId).take(16)}")
        val name = task.fileName.ifBlank { "${sha256(task.id)}.${task.fileExtension}" }
        return File(root, name)
    }

    private fun loadPersistedTasks(): List<OfflineContentTask> {
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(PREF_TASKS, null) ?: return emptyList()
        return try {
            val type = TypeToken.getParameterized(List::class.java, OfflineContentTask::class.java).type
            val loaded: List<OfflineContentTask> = gson.fromJson(json, type) ?: emptyList()
            loaded.map { task ->
                when (task.status) {
                    DownloadStatus.DOWNLOADING -> task.copy(status = DownloadStatus.QUEUED, progress = 0f, downloadedBytes = 0L, totalBytes = -1L, errorMessage = null, filePath = "")
                    DownloadStatus.COMPLETED -> {
                        val file = storedFileFor(task)
                        if (file.exists() && file.length() > 0L) task.copy(filePath = file.absolutePath) else task.copy(status = DownloadStatus.FAILED, filePath = "", errorMessage = "本地文件不存在")
                    }
                    else -> task
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistTasks(tasks: List<OfflineContentTask>) {
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(PREF_TASKS, gson.toJson(tasks)).apply()
    }

    private fun ensureInitialized() {
        check(initialized) { "OfflineContentManager 尚未初始化" }
    }

    private fun extensionFromUrl(url: String, fallback: String): String {
        val ext = url.substringBefore('?').substringBefore('#').substringAfterLast('.', "")
            .lowercase()
            .trim()
        return if (ext.length in 2..5 && ext.all { it.isLetterOrDigit() }) ext else fallback
    }

    private fun sha256(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
