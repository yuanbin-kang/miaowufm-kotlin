package com.miaowufm.player.download

import android.content.Context
import android.net.Uri
import okhttp3.MediaType
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.miaowufm.player.data.api.RetrofitClient
import com.miaowufm.player.player.TrackInfo
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** 下载状态 */
enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED
}

/** 下载队列任务 */
data class DownloadTask(
    val id: String,
    val dramaId: String,
    val seriesId: String,
    val dramaName: String,
    val seriesName: String,
    val title: String,
    val url: String,
    val fileName: String,
    val spareUrl: String? = null,
    val filePath: String = "",
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val errorMessage: String? = null,
    val mimeType: String? = null,
    val fileExtension: String? = null,
    val subtitleUrl: String? = null,
    val coverUrl: String? = null,
    val localSubtitlePath: String = "",
    val localCoverPath: String = ""
)

/** 解密后的本地播放信息。 */
data class PlayableDownload(
    val audioUrl: String,
    val title: String,
    val coverUrl: String?,
    val subtitleUrl: String?,
    val mimeType: String?
)

/** 下载剧目播放队列。 */
data class DownloadPlaybackQueue(
    val tracks: List<TrackInfo>,
    val startIndex: Int
)

/** 下载剧目的完整目录快照，用于离线详情仍展示完整在线目录结构。 */
data class DownloadDirectoryEntry(
    val seriesId: String,
    val title: String,
    val orderNum: Int,
    val subtitleUrl: String? = null,
    val coverUrl: String? = null
)

data class DownloadDramaDirectory(
    val dramaId: String,
    val dramaName: String,
    val coverUrl: String? = null,
    val entries: List<DownloadDirectoryEntry> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 统一音频下载管理器。
 *
 * 下载后的音频会保存到 App 私有 internal files 目录，并使用 Android Keystore AES-GCM 加密。
 * 文件名为不可读 hash + .mwfmenc，不展示真实路径；播放时只在 App 私有 cache 中临时解密。
 */
class AudioDownloadManager(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // 下载网络栈延迟到首次真正下载时创建，避免启动首帧同步构建额外 OkHttpClient。
    private val client by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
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
    private val gson = Gson()
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val lock = Any()
    private val cacheLock = Any()
    private val preparingCacheTaskIds = mutableSetOf<String>()
    private var isProcessing = false

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()
    private val _directories = MutableStateFlow<List<DownloadDramaDirectory>>(emptyList())
    val directories: StateFlow<List<DownloadDramaDirectory>> = _directories.asStateFlow()

    init {
        // 下载任务和目录 JSON 可能较大，并且恢复时还会检查本地文件。
        // 全部放到 IO 线程，避免 Application.onCreate 在首帧前同步解析和遍历文件。
        scope.launch {
            val persistedTasks = loadPersistedTasks()
            val persistedDirectories = loadPersistedDirectories()

            synchronized(lock) {
                // 初始化期间如果页面已经新增任务，以当前内存状态为准，不能被旧快照覆盖。
                val mergedTasks = linkedMapOf<String, DownloadTask>()
                persistedTasks.forEach { task -> mergedTasks[task.id] = task }
                _tasks.value.forEach { task -> mergedTasks[task.id] = task }
                _tasks.value = mergedTasks.values.toList()

                val mergedDirectories = linkedMapOf<String, DownloadDramaDirectory>()
                persistedDirectories.forEach { directory -> mergedDirectories[directory.dramaId] = directory }
                _directories.value.forEach { directory -> mergedDirectories[directory.dramaId] = directory }
                _directories.value = mergedDirectories.values.sortedBy { it.dramaName }
            }

            if (_tasks.value.any { it.status == DownloadStatus.QUEUED }) {
                startQueueIfNeeded()
            }
            prewarmRecentCompletedDownloads()
            repairMissingCompanionResources()
        }
    }

    fun directoryFor(dramaId: String): DownloadDramaDirectory? {
        val normalized = dramaId.trim()
        if (normalized.isEmpty()) return null
        return _directories.value.firstOrNull { it.dramaId == normalized }
    }

    fun saveDramaDirectoryFromTracks(
        dramaId: String,
        dramaName: String,
        coverUrl: String?,
        tracks: List<TrackInfo>
    ) {
        val normalizedDramaId = dramaId.trim().ifBlank {
            tracks.firstNotNullOfOrNull { it.dramaId?.trim()?.takeIf(String::isNotEmpty) }.orEmpty()
        }
        if (normalizedDramaId.isEmpty() || tracks.isEmpty()) return
        val entries = tracks.mapIndexedNotNull { index, track ->
            val seriesId = track.seriesId.trim()
            if (seriesId.isEmpty()) null else DownloadDirectoryEntry(
                seriesId = seriesId,
                title = track.title.ifBlank { "第${index + 1}集" },
                orderNum = index,
                subtitleUrl = track.subtitleUrl,
                coverUrl = track.coverUrl
            )
        }.distinctBy { it.seriesId }
        saveDramaDirectory(
            DownloadDramaDirectory(
                dramaId = normalizedDramaId,
                dramaName = dramaName.trim().ifBlank {
                    tracks.firstNotNullOfOrNull { it.dramaName?.trim()?.takeIf(String::isNotEmpty) }.orEmpty()
                }.ifBlank { "未知剧目" },
                coverUrl = coverUrl?.trim()?.takeIf { it.isNotEmpty() }
                    ?: tracks.firstNotNullOfOrNull { it.coverUrl?.trim()?.takeIf(String::isNotEmpty) },
                entries = entries,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun saveDramaDirectory(directory: DownloadDramaDirectory) {
        scope.launch {
            saveDramaDirectoryBlocking(directory)
        }
    }

    private fun saveDramaDirectoryBlocking(directory: DownloadDramaDirectory) {
        val normalizedId = directory.dramaId.trim()
        val normalizedEntries = directory.entries
            .filter { it.seriesId.isNotBlank() }
            .distinctBy { it.seriesId }
            .sortedBy { it.orderNum }
        if (normalizedId.isEmpty() || normalizedEntries.isEmpty()) return
        synchronized(lock) {
            val existing = _directories.value.firstOrNull { it.dramaId == normalizedId }
            // 目录可能分多页逐步返回。始终按 seriesId 合并新旧快照，既不让短分页覆盖完整目录，
            // 也不会因为旧快照条目更多而丢掉新上线的剧集或更新后的标题/字幕地址。
            val mergedById = linkedMapOf<String, DownloadDirectoryEntry>()
            existing?.entries?.sortedBy { it.orderNum }?.forEach { mergedById[it.seriesId] = it }
            normalizedEntries.forEach { incoming ->
                val previous = mergedById[incoming.seriesId]
                mergedById[incoming.seriesId] = incoming.copy(
                    title = incoming.title.ifBlank { previous?.title.orEmpty() },
                    subtitleUrl = incoming.subtitleUrl ?: previous?.subtitleUrl,
                    coverUrl = incoming.coverUrl ?: previous?.coverUrl
                )
            }
            val mergedEntries = mergedById.values
                .sortedWith(compareBy<DownloadDirectoryEntry> { it.orderNum }.thenBy { it.title })
            val next = _directories.value.filterNot { it.dramaId == normalizedId } + directory.copy(
                dramaId = normalizedId,
                dramaName = directory.dramaName.ifBlank { existing?.dramaName ?: "未知剧目" },
                coverUrl = directory.coverUrl ?: existing?.coverUrl,
                entries = mergedEntries,
                updatedAt = System.currentTimeMillis()
            )
            _directories.value = next.sortedBy { it.dramaName }
            persistDirectories(_directories.value)
        }
    }

    fun enqueue(newTasks: List<DownloadTask>): Int {
        if (newTasks.isEmpty()) return 0
        val tasksToAdd = synchronized(lock) {
            val existingTaskIds = _tasks.value
                .filter { it.status != DownloadStatus.FAILED }
                .map { it.id }
                .toSet()
            newTasks.filter { task ->
                task.url.isNotBlank() && task.id !in existingTaskIds
            }
        }
        if (tasksToAdd.isEmpty()) {
            if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "audio enqueue ignored: incoming=${newTasks.size}, reason=empty_or_duplicate_or_blank_url")
            return 0
        }

        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(
            appContext,
            "audio enqueue added=${tasksToAdd.size}, incoming=${newTasks.size}, firstTask=${tasksToAdd.firstOrNull()?.id.orEmpty()}, firstUrl=${DownloadDebugLogger.safeUrl(tasksToAdd.firstOrNull()?.url.orEmpty())}"
        )
        mutateTasks { current -> current + tasksToAdd }
        startQueueIfNeeded()
        return tasksToAdd.size
    }

    fun retry(taskId: String) {
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "audio retry requested: taskId=$taskId")
        mutateTasks { tasks ->
            tasks.map { task ->
                if (task.id == taskId && task.status == DownloadStatus.FAILED) {
                    deleteStoredFiles(task)
                    task.copy(
                        status = DownloadStatus.QUEUED,
                        progress = 0f,
                        downloadedBytes = 0L,
                        totalBytes = -1L,
                        errorMessage = null,
                        filePath = ""
                    )
                } else {
                    task
                }
            }
        }
        startQueueIfNeeded()
    }

    fun remove(taskId: String) {
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "audio remove requested: taskId=$taskId")
        val removed = _tasks.value.firstOrNull { it.id == taskId && it.status != DownloadStatus.DOWNLOADING }
        if (removed != null) {
            deleteStoredFiles(removed)
        }
        mutateTasks { tasks ->
            tasks.filterNot { task ->
                task.id == taskId && task.status != DownloadStatus.DOWNLOADING
            }
        }
    }

    fun clearCompleted() {
        _tasks.value.filter { it.status == DownloadStatus.COMPLETED }.forEach { deleteStoredFiles(it) }
        mutateTasks { tasks -> tasks.filterNot { it.status == DownloadStatus.COMPLETED } }
    }

    suspend fun preparePlayback(taskId: String): Result<PlayableDownload> = withContext(Dispatchers.IO) {
        val task = _tasks.value.firstOrNull { it.id == taskId }
            ?: return@withContext Result.failure(IllegalArgumentException("下载任务不存在"))
        if (task.status != DownloadStatus.COMPLETED) {
            return@withContext Result.failure(IllegalStateException("当前剧集还没有下载完成"))
        }

        try {
            val encryptedFile = storedFileFor(task)
            if (!encryptedFile.exists() || encryptedFile.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("本地音频文件不存在"))
            }
            val tempFile = ensurePlayableCacheFile(task)
            Result.success(
                PlayableDownload(
                    audioUrl = Uri.fromFile(tempFile).toString(),
                    title = task.title.ifBlank { task.seriesName },
                    coverUrl = task.resolvedCoverUrl(),
                    subtitleUrl = task.resolvedSubtitleUrl(),
                    mimeType = extensionMimeType(tempFile.extension) ?: task.resolvedMimeType()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun prepareDownloadedTrack(taskId: String): Result<TrackInfo> = withContext(Dispatchers.IO) {
        val task = _tasks.value.firstOrNull { it.id == taskId }
            ?: return@withContext Result.failure(IllegalArgumentException("下载任务不存在"))
        if (task.status != DownloadStatus.COMPLETED) {
            return@withContext Result.failure(IllegalStateException("当前剧集还没有下载完成"))
        }
        try {
            Result.success(task.toPlayableTrack(ensurePlayableCacheFile(task)))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun prewarmDrama(dramaId: String) {
        scope.launch {
            val completedTasks = _tasks.value
                .filter { it.dramaId == dramaId && it.status == DownloadStatus.COMPLETED }
                .sortedWith(compareBy<DownloadTask> { it.seriesName }.thenBy { it.seriesId })
            completedTasks.forEach { task ->
                runCatching { ensurePlayableCacheFile(task, repairOnFailure = false) }
            }
        }
    }

    private fun prewarmRecentCompletedDownloads() {
        scope.launch {
            _tasks.value
                .filter { it.status == DownloadStatus.COMPLETED }
                .take(6)
                .forEach { task -> runCatching { ensurePlayableCacheFile(task, repairOnFailure = false) } }
        }
    }

    /**
     * 兼容旧版本已完成但未保存封面/字幕的任务。
     * 只补齐缺失的配套资源，不重复下载音频。
     */
    private fun repairMissingCompanionResources() {
        scope.launch {
            _tasks.value
                .filter { task ->
                    task.status == DownloadStatus.COMPLETED && (
                        task.needsLocalCompanion(task.coverUrl, task.localCoverPath) ||
                            task.needsLocalCompanion(task.subtitleUrl, task.localSubtitlePath)
                        )
                }
                .forEach { task ->
                    val repaired = downloadCompanionResources(task)
                    if (repaired != task) {
                        updateTask(task.id) { repaired }
                    }
                }
        }
    }

    private fun DownloadTask.needsLocalCompanion(remoteUrl: String?, localPath: String): Boolean {
        val remote = remoteUrl?.trim().orEmpty()
        if (!remote.startsWith("http://") && !remote.startsWith("https://")) return false
        val local = localPath.takeIf { it.isNotBlank() }?.let(::File)
        return local == null || !local.exists() || local.length() <= 0L
    }

    suspend fun prepareDramaPlayback(dramaId: String, startTaskId: String): Result<DownloadPlaybackQueue> = withContext(Dispatchers.IO) {
        val normalizedDramaId = dramaId.trim()
        val completedTasks = _tasks.value
            .filter { it.dramaId == normalizedDramaId && it.status == DownloadStatus.COMPLETED }
            .sortedWith(compareBy<DownloadTask> { it.seriesName }.thenBy { it.seriesId })

        if (completedTasks.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("这个剧目还没有已下载完成的剧集"))
        }

        val startTask = completedTasks.firstOrNull { it.id == startTaskId } ?: completedTasks.first()
        val completedBySeriesId = completedTasks.associateBy { it.seriesId }
        val directory = directoryFor(normalizedDramaId)
        val directoryEntryBuffer = mutableListOf<DownloadDirectoryEntry>()
        directoryEntryBuffer.addAll(directory?.entries.orEmpty().sortedBy { entry -> entry.orderNum })
        val existingSeriesIds = directoryEntryBuffer
            .mapTo(mutableSetOf()) { entry -> entry.seriesId }
        completedTasks
            .filterNot { task -> existingSeriesIds.contains(task.seriesId) }
            .forEach { task ->
                directoryEntryBuffer.add(
                    DownloadDirectoryEntry(
                        seriesId = task.seriesId,
                        title = task.title.ifBlank { task.seriesName },
                        orderNum = directoryEntryBuffer.size,
                        subtitleUrl = task.subtitleUrl,
                        coverUrl = task.coverUrl
                    )
                )
            }
        val directoryEntries = directoryEntryBuffer.distinctBy { entry -> entry.seriesId }

        try {
            val tracks = directoryEntries.map { entry ->
                val task = completedBySeriesId[entry.seriesId]
                when {
                    task == null -> TrackInfo(
                        seriesId = entry.seriesId,
                        title = entry.title.ifBlank { entry.seriesId },
                        audioUrl = "remote://series/${entry.seriesId}",
                        subtitleUrl = entry.subtitleUrl,
                        coverUrl = entry.coverUrl ?: directory?.coverUrl,
                        dramaId = normalizedDramaId,
                        dramaName = directory?.dramaName?.takeIf { it.isNotBlank() }
                            ?: startTask.dramaName
                    )
                    task.id == startTask.id -> task.toPlayableTrack(ensurePlayableCacheFile(task))
                    else -> {
                        val cachedFile = findPlayableCacheFile(task)
                        if (cachedFile != null) task.toPlayableTrack(cachedFile) else task.toPlaceholderTrack()
                    }
                }
            }

            val startIndex = tracks.indexOfFirst { it.seriesId == startTask.seriesId }
                .takeIf { it >= 0 } ?: 0
            prewarmDrama(normalizedDramaId)
            Result.success(DownloadPlaybackQueue(tracks = tracks, startIndex = startIndex))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun startQueueIfNeeded() {
        val shouldStart = synchronized(lock) {
            if (isProcessing) {
                false
            } else {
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
                if (_tasks.value.any { it.status == DownloadStatus.QUEUED }) {
                    startQueueIfNeeded()
                }
            }
        }
    }

    private suspend fun processQueue() {
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "audio queue start: queued=${_tasks.value.count { it.status == DownloadStatus.QUEUED }}")
        while (true) {
            val nextTask = _tasks.value.firstOrNull { it.status == DownloadStatus.QUEUED } ?: break
            downloadTask(nextTask)
        }
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "audio queue end: failed=${_tasks.value.count { it.status == DownloadStatus.FAILED }}, completed=${_tasks.value.count { it.status == DownloadStatus.COMPLETED }}")
    }

    private suspend fun downloadTask(task: DownloadTask) {
        val targetFile = storedFileFor(task)
        val candidateUrls = task.downloadCandidateUrls()
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(
            appContext,
            "audio task start: id=${task.id}, dramaId=${task.dramaId}, seriesId=${task.seriesId}, title=${task.title}, candidates=${candidateUrls.size}, target=${targetFile.absolutePath}"
        )
        updateTask(task.id) {
            it.copy(
                status = DownloadStatus.DOWNLOADING,
                filePath = targetFile.absolutePath,
                errorMessage = null
            )
        }

        withContext(Dispatchers.IO) {
            var lastError: Exception? = null
            for ((candidateIndex, sourceUrl) in candidateUrls.withIndex()) {
                try {
                    targetFile.delete()
                    targetFile.parentFile?.mkdirs()
                    if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(
                        appContext,
                        "audio request start: id=${task.id}, candidate=${candidateIndex + 1}/${candidateUrls.size}, url=${DownloadDebugLogger.safeUrl(sourceUrl)}, referer=${refererForUrl(sourceUrl).orEmpty()}"
                    )
                    val request = buildDownloadRequest(sourceUrl)
                    var downloaded = 0L
                    var total = -1L
                    var responseMimeType: String? = null
                    var responseExtension: String? = null

                    client.newCall(request).execute().use { response ->
                        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(
                            appContext,
                            "audio response: id=${task.id}, candidate=${candidateIndex + 1}, code=${response.code}, message=${response.message}, contentLength=${response.body?.contentLength() ?: -1L}, contentType=${response.body?.contentType()}"
                        )
                        if (!response.isSuccessful) {
                            throw IllegalStateException("HTTP ${response.code}")
                        }
                        val body = response.body ?: throw IllegalStateException("响应内容为空")
                        total = body.contentLength()
                        responseMimeType = body.contentType()?.withoutParameters()
                        responseExtension = extensionFromMimeType(responseMimeType) ?: extensionFromUrl(sourceUrl)
                        updateTask(task.id) {
                            it.copy(
                                mimeType = responseMimeType ?: it.mimeType,
                                fileExtension = responseExtension
                            )
                        }

                        body.byteStream().use { input ->
                            downloaded = encryptStreamToFile(input, targetFile) { written ->
                                val rawAudioProgress = if (total > 0) {
                                    (written.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                val hasCompanionResources = task.hasRemoteCompanionResources()
                                val audioProgressCeiling = if (hasCompanionResources) 0.90f else 1f
                                val progress = rawAudioProgress * audioProgressCeiling
                                updateTask(task.id) {
                                    it.copy(
                                        progress = progress,
                                        downloadedBytes = written,
                                        totalBytes = total
                                    )
                                }
                            }
                        }
                    }

                    val hasCompanionResources = task.hasRemoteCompanionResources()
                    val audioProgressCeiling = if (hasCompanionResources) 0.90f else 1f
                    val downloadedAudioTask = task.copy(
                        url = sourceUrl,
                        status = DownloadStatus.DOWNLOADING,
                        progress = audioProgressCeiling,
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        filePath = targetFile.absolutePath,
                        mimeType = responseMimeType ?: task.mimeType ?: extensionMimeType(responseExtension ?: extensionFromUrl(sourceUrl)),
                        fileExtension = responseExtension ?: task.fileExtension ?: extensionFromUrl(sourceUrl),
                        errorMessage = null
                    )
                    updateTask(task.id) { downloadedAudioTask }
                    val withResources = downloadCompanionResources(
                        task = downloadedAudioTask,
                        requireSubtitle = true,
                        onProgress = { companionProgress ->
                            val totalProgress = audioProgressCeiling + (1f - audioProgressCeiling) * companionProgress
                            updateTask(task.id) { current -> current.copy(progress = totalProgress.coerceIn(0f, 0.999f)) }
                        }
                    )
                    val completedWithResources = withResources.copy(status = DownloadStatus.COMPLETED, progress = 1f)
                    runCatching { ensurePlayableCacheFile(completedWithResources, repairOnFailure = false) }
                    if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(
                        appContext,
                        "audio task success: id=${task.id}, bytes=$downloaded/$total, encryptedSize=${targetFile.length()}, mime=${completedWithResources.mimeType}, ext=${completedWithResources.fileExtension}, subtitleLocal=${completedWithResources.localSubtitlePath.isNotBlank()}"
                    )
                    updateTask(task.id) { completedWithResources }
                    return@withContext
                } catch (e: Exception) {
                    lastError = e
                    if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.e(
                        appContext,
                        "audio candidate failed: id=${task.id}, candidate=${candidateIndex + 1}/${candidateUrls.size}, url=${DownloadDebugLogger.safeUrl(sourceUrl)}, partialSize=${targetFile.length()}, error=${e.javaClass.simpleName}: ${e.message}",
                        e
                    )
                    targetFile.delete()
                }
            }
            if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.e(
                appContext,
                "audio task failed: id=${task.id}, title=${task.title}, lastError=${lastError?.javaClass?.simpleName}: ${lastError?.message}",
                lastError
            )
            updateTask(task.id) {
                it.copy(
                    status = DownloadStatus.FAILED,
                    progress = 0f,
                    filePath = "",
                    errorMessage = lastError?.message ?: "下载失败"
                )
            }
        }
    }

    private fun updateTask(taskId: String, mapper: (DownloadTask) -> DownloadTask) {
        mutateTasks { tasks ->
            tasks.map { task -> if (task.id == taskId) mapper(task) else task }
        }
    }

    private fun mutateTasks(mapper: (List<DownloadTask>) -> List<DownloadTask>) {
        synchronized(lock) {
            val next = mapper(_tasks.value)
            _tasks.value = next
            persistTasks(next)
        }
    }

    private fun storedFileFor(task: DownloadTask): File {
        val root = File(appContext.filesDir, SECURE_DOWNLOAD_DIR)
        val fileName = task.fileName.ifBlank { "${sha256(task.id)}.mwfmenc" }
        return File(root, fileName)
    }

    private fun makePlaybackCacheFile(task: DownloadTask, extension: String): File {
        val root = File(appContext.cacheDir, PLAYBACK_CACHE_DIR)
        return File(root, "${sha256(task.id).take(24)}.$extension")
    }

    private suspend fun ensurePlayableCacheFile(task: DownloadTask, repairOnFailure: Boolean = true): File {
        findPlayableCacheFile(task)?.let { return it }

        while (true) {
            val acquired = synchronized(cacheLock) {
                if (task.id in preparingCacheTaskIds) {
                    false
                } else {
                    preparingCacheTaskIds.add(task.id)
                    true
                }
            }
            if (acquired) break
            delay(80)
            findPlayableCacheFile(task)?.let { return it }
        }

        return try {
            findPlayableCacheFile(task) ?: decryptToPlayableCacheFile(task, repairOnFailure)
        } finally {
            synchronized(cacheLock) { preparingCacheTaskIds.remove(task.id) }
        }
    }

    private fun findPlayableCacheFile(task: DownloadTask): File? {
        val root = File(appContext.cacheDir, PLAYBACK_CACHE_DIR)
        val prefix = sha256(task.id).take(24)
        return root.listFiles()
            ?.filter { file ->
                file.isFile &&
                        file.length() > 0L &&
                        file.name.startsWith("$prefix.") &&
                        !file.name.endsWith(".tmp") &&
                        !file.name.endsWith(".dec")
            }
            ?.maxByOrNull { it.lastModified() }
    }

    private fun DownloadTask.toPlayableTrack(file: File): TrackInfo {
        return TrackInfo(
            seriesId = seriesId,
            title = title.ifBlank { seriesName },
            audioUrl = Uri.fromFile(file).toString(),
            subtitleUrl = resolvedSubtitleUrl(),
            coverUrl = resolvedCoverUrl(),
            mimeType = extensionMimeType(file.extension) ?: resolvedMimeType(),
            downloadTaskId = id,
            dramaId = dramaId,
            dramaName = dramaName
        )
    }

    private fun DownloadTask.toPlaceholderTrack(): TrackInfo {
        return TrackInfo(
            seriesId = seriesId,
            title = title.ifBlank { seriesName },
            audioUrl = "download://$id",
            subtitleUrl = resolvedSubtitleUrl(),
            coverUrl = resolvedCoverUrl(),
            mimeType = resolvedMimeType(),
            downloadTaskId = id,
            dramaId = dramaId,
            dramaName = dramaName
        )
    }

    private suspend fun decryptToPlayableCacheFile(task: DownloadTask, repairOnFailure: Boolean = true): File {
        val root = File(appContext.cacheDir, PLAYBACK_CACHE_DIR)
        root.mkdirs()
        val prefix = sha256(task.id).take(24)
        val tempFile = File(root, "$prefix.${System.nanoTime()}.tmp")
        if (tempFile.exists()) tempFile.delete()

        try {
            decryptFile(storedFileFor(task), tempFile)
        } catch (firstError: Exception) {
            tempFile.delete()
            if (!repairOnFailure) throw firstError
            // 兼容旧版本/损坏的下载文件：播放时自动重新下载并按当前加密格式修复一次。
            // 这样用户不用手动删除旧任务；如果重下仍失败，再返回清晰的错误。
            repairDownloadedFile(task, firstError)
            try {
                decryptFile(storedFileFor(task), tempFile)
            } catch (secondError: Exception) {
                tempFile.delete()
                throw IllegalStateException("本地下载音频已损坏，请删除该集后重新下载", secondError)
            }
        }

        if (!tempFile.exists() || tempFile.length() == 0L) {
            tempFile.delete()
            throw IllegalStateException("本地音频解密后为空，请删除该集后重新下载")
        }

        val extension = (sniffAudioExtension(tempFile)
            ?: task.fileExtension
            ?: extensionFromMimeType(task.mimeType)
            ?: extensionFromUrl(task.url))
            .normalizeAudioExtension()
        val finalFile = makePlaybackCacheFile(task, extension)
        if (finalFile.exists() && finalFile.length() > 0L) {
            tempFile.delete()
            return finalFile
        }
        if (finalFile.exists()) finalFile.delete()
        if (!tempFile.renameTo(finalFile)) {
            tempFile.copyTo(finalFile, overwrite = true)
            tempFile.delete()
        }
        return finalFile
    }

    private fun DownloadTask.resolvedCoverUrl(): String? {
        val local = localCoverPath.takeIf { it.isNotBlank() }?.let(::File)
        return if (local != null && local.exists() && local.length() > 0L) Uri.fromFile(local).toString() else coverUrl
    }

    private fun DownloadTask.resolvedSubtitleUrl(): String? {
        val local = localSubtitlePath.takeIf { it.isNotBlank() }?.let(::File)
        return if (local != null && local.exists() && local.length() > 0L) Uri.fromFile(local).toString() else subtitleUrl
    }

    private fun DownloadTask.hasRemoteCompanionResources(): Boolean {
        return listOf(coverUrl, subtitleUrl).any { url ->
            val value = url?.trim().orEmpty()
            value.startsWith("http://") || value.startsWith("https://")
        }
    }

    private fun downloadCompanionResources(
        task: DownloadTask,
        requireSubtitle: Boolean = false,
        onProgress: (Float) -> Unit = {}
    ): DownloadTask {
        data class Resource(val kind: String, val url: String, val extension: String)
        val resources = buildList {
            task.coverUrl?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                ?.let { add(Resource("cover", it, "jpg")) }
            task.subtitleUrl?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                ?.let { add(Resource("subtitle", it, "txt")) }
        }
        if (resources.isEmpty()) {
            onProgress(1f)
            return task
        }

        var result = task
        resources.forEachIndexed { index, resource ->
            val file = downloadResourceFile(
                url = resource.url,
                taskId = task.id,
                kind = resource.kind,
                defaultExtension = resource.extension
            ) { resourceProgress ->
                onProgress(((index + resourceProgress.coerceIn(0f, 1f)) / resources.size.toFloat()).coerceIn(0f, 1f))
            }
            if (file == null) {
                if (resource.kind == "subtitle" && requireSubtitle) {
                    throw IllegalStateException("字幕下载失败，未完成离线下载")
                }
            } else if (resource.kind == "subtitle") {
                result = result.copy(localSubtitlePath = file.absolutePath)
            } else {
                result = result.copy(localCoverPath = file.absolutePath)
            }
            onProgress((index + 1f) / resources.size.toFloat())
        }
        return result
    }

    private fun downloadResourceFile(
        url: String,
        taskId: String,
        kind: String,
        defaultExtension: String,
        onProgress: (Float) -> Unit = {}
    ): File? {
        return runCatching {
            val rawPath = url.substringBefore('?').substringBefore('#')
            val candidateExtension = rawPath.substringAfterLast('.', missingDelimiterValue = "").lowercase()
            val extension = candidateExtension.takeIf { it.length in 2..8 && it.all(Char::isLetterOrDigit) }
                ?: defaultExtension
            val root = File(appContext.filesDir, COMPANION_RESOURCE_DIR).apply { mkdirs() }
            val target = File(root, "${sha256(taskId).take(24)}_${kind}.$extension")
            val temp = File(root, target.name + ".tmp")
            temp.delete()
            val requestBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", DOWNLOAD_USER_AGENT)
                .header("Accept", if (kind == "subtitle") "text/vtt,text/plain,application/x-subrip,*/*;q=0.8" else "image/*,*/*;q=0.8")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .header("Accept-Encoding", "identity")
                .header("Connection", "keep-alive")
                .header("Cache-Control", "no-cache")
            refererForUrl(url)?.let { requestBuilder.header("Referer", it) }
            val request = requestBuilder.build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body ?: error("响应内容为空")
                val total = body.contentLength()
                var copied = 0L
                FileOutputStream(temp).use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            copied += read
                            if (total > 0L) onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                        output.flush()
                    }
                }
            }
            if (!temp.exists() || temp.length() <= 0L) error("下载内容为空")
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            onProgress(1f)
            target
        }.onFailure {
            if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.e(appContext, "companion resource failed: id=$taskId, kind=$kind, error=${it.message}", it)
        }.getOrNull()
    }

    private fun clearPlaybackCache() {
        File(appContext.cacheDir, PLAYBACK_CACHE_DIR)
            .listFiles()
            ?.forEach { it.deleteRecursively() }
    }

    private fun deleteStoredFiles(task: DownloadTask) {
        storedFileFor(task).delete()
        task.localSubtitlePath.takeIf { it.isNotBlank() }?.let { File(it).delete() }
        task.localCoverPath.takeIf { it.isNotBlank() }?.let { File(it).delete() }
        File(appContext.cacheDir, PLAYBACK_CACHE_DIR)
            .listFiles()
            ?.filter { it.name.startsWith(sha256(task.id).take(24)) }
            ?.forEach { it.deleteRecursively() }
    }

    private fun persistDirectories(directories: List<DownloadDramaDirectory>) {
        prefs.edit().putString(PREF_DIRECTORIES, gson.toJson(directories)).apply()
    }

    private fun loadPersistedDirectories(): List<DownloadDramaDirectory> {
        val json = prefs.getString(PREF_DIRECTORIES, null) ?: return emptyList()
        return runCatching {
            val type = TypeToken.getParameterized(List::class.java, DownloadDramaDirectory::class.java).type
            val loaded: List<DownloadDramaDirectory> = gson.fromJson(json, type) ?: emptyList()
            loaded.mapNotNull { directory ->
                val entries = directory.entries.filter { it.seriesId.isNotBlank() }.distinctBy { it.seriesId }.sortedBy { it.orderNum }
                directory.takeIf { it.dramaId.isNotBlank() && entries.isNotEmpty() }?.copy(entries = entries)
            }
        }.getOrElse { emptyList() }
    }

    private fun persistTasks(tasks: List<DownloadTask>) {
        prefs.edit().putString(PREF_TASKS, gson.toJson(tasks)).apply()
    }

    private fun loadPersistedTasks(): List<DownloadTask> {
        val json = prefs.getString(PREF_TASKS, null) ?: return emptyList()
        return try {
            val type = TypeToken.getParameterized(List::class.java, DownloadTask::class.java).type
            val loaded: List<DownloadTask> = gson.fromJson(json, type) ?: emptyList()
            loaded.mapNotNull { task ->
                val normalizedBase = task.copy(
                    mimeType = task.mimeType ?: extensionMimeType(task.fileExtension ?: extensionFromUrl(task.url)),
                    fileExtension = task.fileExtension ?: extensionFromMimeType(task.mimeType) ?: extensionFromUrl(task.url)
                )
                val normalized = when (normalizedBase.status) {
                    DownloadStatus.DOWNLOADING -> normalizedBase.copy(
                        status = DownloadStatus.QUEUED,
                        progress = 0f,
                        downloadedBytes = 0L,
                        totalBytes = -1L,
                        errorMessage = null,
                        filePath = ""
                    )
                    DownloadStatus.COMPLETED -> {
                        val file = storedFileFor(normalizedBase)
                        if (file.exists() && file.length() > 0L) normalizedBase.copy(filePath = file.absolutePath)
                        else normalizedBase.copy(status = DownloadStatus.FAILED, filePath = "", errorMessage = "本地音频文件不存在")
                    }
                    else -> normalizedBase
                }
                normalized
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encryptStreamToFile(input: InputStream, targetFile: File, onProgress: (Long) -> Unit = {}): Long {
        val cipher = createEncryptCipher()
        var written = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        val encryptedBuffer = ByteArray(DEFAULT_BUFFER_SIZE + 32)

        FileOutputStream(targetFile).use { output ->
            output.write(MAGIC)
            output.write(cipher.iv.size)
            output.write(cipher.iv)

            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                val encryptedSize = cipher.update(buffer, 0, read, encryptedBuffer)
                if (encryptedSize > 0) {
                    output.write(encryptedBuffer, 0, encryptedSize)
                }
                written += read
                onProgress(written)
            }

            val finalBytes = cipher.doFinal()
            if (finalBytes.isNotEmpty()) {
                output.write(finalBytes)
            }
            output.flush()
        }
        return written
    }

    private suspend fun repairDownloadedFile(task: DownloadTask, cause: Exception) {
        if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.e(appContext, "audio repair start: id=${task.id}, cause=${cause.javaClass.simpleName}: ${cause.message}", cause)
        val targetFile = storedFileFor(task)
        targetFile.parentFile?.mkdirs()
        var lastError: Exception = cause
        val repairCandidates = task.downloadCandidateUrls()
        for ((candidateIndex, sourceUrl) in repairCandidates.withIndex()) {
            try {
                targetFile.delete()
                if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "audio repair request: id=${task.id}, candidate=${candidateIndex + 1}/${repairCandidates.size}, url=${DownloadDebugLogger.safeUrl(sourceUrl)}")
                val request = buildDownloadRequest(sourceUrl)
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("本地文件损坏，重新下载失败：HTTP ${response.code}", cause)
                    }
                    val body = response.body ?: throw IllegalStateException("本地文件损坏，重新下载失败：响应为空", cause)
                    val responseMimeType = body.contentType()?.withoutParameters()
                    val responseExtension = extensionFromMimeType(responseMimeType) ?: extensionFromUrl(sourceUrl)
                    val total = body.contentLength()
                    body.byteStream().use { input ->
                        val downloaded = encryptStreamToFile(input, targetFile)
                        updateTask(task.id) {
                            it.copy(
                                url = sourceUrl,
                                status = DownloadStatus.COMPLETED,
                                progress = 1f,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                                filePath = targetFile.absolutePath,
                                mimeType = responseMimeType ?: it.mimeType,
                                fileExtension = responseExtension,
                                errorMessage = null
                            )
                        }
                    }
                }
                if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.d(appContext, "audio repair success: id=${task.id}, encryptedSize=${targetFile.length()}")
                return
            } catch (e: Exception) {
                lastError = e
                if (DownloadDebugLogger.ENABLED) DownloadDebugLogger.e(appContext, "audio repair candidate failed: id=${task.id}, candidate=${candidateIndex + 1}/${repairCandidates.size}, error=${e.javaClass.simpleName}: ${e.message}", e)
                targetFile.delete()
            }
        }
        throw lastError
    }

    private fun DownloadTask.downloadCandidateUrls(): List<String> {
        return listOf(url, spareUrl.orEmpty())
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun buildDownloadRequest(url: String): Request {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", DOWNLOAD_USER_AGENT)
            .header("Accept", "audio/*,video/*,application/octet-stream,*/*;q=0.8")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .header("Accept-Encoding", "identity")
            .header("Connection", "keep-alive")
            .header("Cache-Control", "no-cache")
        refererForUrl(url)?.let { builder.header("Referer", it) }
        return builder.build()
    }

    private fun refererForUrl(url: String): String? {
        return runCatching {
            val uri = Uri.parse(url)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            if ((scheme == "http" || scheme == "https") && !host.isNullOrBlank()) "$scheme://$host/" else null
        }.getOrNull()
    }

    private fun createEncryptCipher(): Cipher {
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        }
    }

    private fun createDecryptCipher(iv: ByteArray): Cipher {
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun decryptFile(source: File, target: File) {
        FileInputStream(source).use { input ->
            val magic = ByteArray(MAGIC.size)
            readFully(input, magic)
            if (!magic.contentEquals(MAGIC)) {
                throw IllegalStateException("本地音频文件不是当前版本下载格式")
            }
            val ivLength = input.read()
            if (ivLength <= 0 || ivLength > 32) {
                throw IllegalStateException("本地音频文件数据损坏")
            }
            val iv = ByteArray(ivLength)
            readFully(input, iv)
            val cipher = createDecryptCipher(iv)
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            val decryptedBuffer = ByteArray(DEFAULT_BUFFER_SIZE + 32)

            FileOutputStream(target).use { output ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    val decryptedSize = cipher.update(buffer, 0, read, decryptedBuffer)
                    if (decryptedSize > 0) {
                        output.write(decryptedBuffer, 0, decryptedSize)
                    }
                }

                val finalBytes = cipher.doFinal()
                if (finalBytes.isNotEmpty()) {
                    output.write(finalBytes)
                }
                output.flush()
            }
        }
    }

    private fun readFully(input: FileInputStream, target: ByteArray) {
        var offset = 0
        while (offset < target.size) {
            val read = input.read(target, offset, target.size - offset)
            if (read == -1) throw IllegalStateException("下载文件数据不完整")
            offset += read
        }
    }

    private fun DownloadTask.resolvedMimeType(): String? {
        return mimeType?.withoutParameters() ?: extensionMimeType(fileExtension ?: extensionFromUrl(url))
    }

    private fun String.normalizeAudioExtension(): String {
        val clean = lowercase().trim().trimStart('.')
        return if (clean.matches(Regex("[a-z0-9]{2,5}"))) clean else "mp3"
    }

    private fun sniffAudioExtension(file: File): String? {
        val header = ByteArray(16)
        val read = FileInputStream(file).use { it.read(header) }
        if (read <= 0) return null
        return when {
            read >= 3 && header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte() -> "mp3"
            read >= 2 && header[0] == 0xFF.toByte() && (header[1].toInt() and 0xE0) == 0xE0 -> "mp3"
            read >= 12 && header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() && header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte() -> "m4a"
            read >= 4 && header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() && header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() -> "wav"
            read >= 4 && header[0] == 'O'.code.toByte() && header[1] == 'g'.code.toByte() && header[2] == 'g'.code.toByte() && header[3] == 'S'.code.toByte() -> "ogg"
            read >= 4 && header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() && header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte() -> "flac"
            else -> null
        }
    }

    companion object {
        private const val PREFS_NAME = "miaowufm_secure_downloads"
        private const val PREF_TASKS = "tasks"
        private const val PREF_DIRECTORIES = "drama_directories_v1"
        private const val SECURE_DOWNLOAD_DIR = "miaowufm_secure_downloads"
        private const val COMPANION_RESOURCE_DIR = "miaowu_download_resources"
        private const val PLAYBACK_CACHE_DIR = "miaowufm_playback_cache"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "miaowufm_download_audio_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private val MAGIC = byteArrayOf('M'.code.toByte(), 'W'.code.toByte(), 'F'.code.toByte(), 'M'.code.toByte(), 'E'.code.toByte(), 'N'.code.toByte(), 'C'.code.toByte(), '1'.code.toByte())
        private const val DOWNLOAD_USER_AGENT = "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36"
        private const val DOWNLOAD_CONNECT_TIMEOUT_SECONDS = 30L
        private const val DOWNLOAD_READ_TIMEOUT_SECONDS = 300L
        private const val DOWNLOAD_WRITE_TIMEOUT_SECONDS = 120L

        fun createTask(
            dramaId: String,
            seriesId: String,
            dramaName: String,
            seriesName: String,
            audioUrl: String,
            spareUrl: String? = null,
            subtitleUrl: String? = null,
            coverUrl: String? = null
        ): DownloadTask {
            val safeDramaName = dramaName.ifBlank { "未知剧目" }
            val safeSeriesName = seriesName.ifBlank { seriesId }
            val taskId = "${dramaId}_${seriesId}"
            return DownloadTask(
                id = taskId,
                dramaId = dramaId,
                seriesId = seriesId,
                dramaName = safeDramaName,
                seriesName = safeSeriesName,
                title = safeSeriesName,
                url = audioUrl,
                fileName = "${sha256("$taskId|$audioUrl")}.mwfmenc",
                spareUrl = spareUrl,
                subtitleUrl = subtitleUrl,
                coverUrl = coverUrl
            )
        }

        fun extensionFromUrl(url: String): String {
            val path = url.substringBefore('?').substringBefore('#')
            val ext = path.substringAfterLast('.', missingDelimiterValue = "")
                .lowercase()
            return if (ext.length in 2..5 && ext.all { it.isLetterOrDigit() }) ext else "mp3"
        }

        fun extensionFromMimeType(mimeType: String?): String? {
            return when (mimeType?.withoutParameters()) {
                "audio/mpeg", "audio/mp3", "audio/x-mpeg", "audio/mpeg3", "audio/x-mp3" -> "mp3"
                "audio/mp4", "audio/m4a", "audio/x-m4a", "audio/aac", "audio/x-aac" -> "m4a"
                "audio/flac", "audio/x-flac" -> "flac"
                "audio/ogg", "application/ogg" -> "ogg"
                "audio/wav", "audio/x-wav", "audio/wave" -> "wav"
                "audio/amr" -> "amr"
                else -> null
            }
        }

        fun extensionMimeType(extension: String): String? {
            return when (extension.lowercase().trimStart('.')) {
                "mp3" -> "audio/mpeg"
                "m4a", "mp4" -> "audio/mp4"
                "aac" -> "audio/aac"
                "flac" -> "audio/flac"
                "ogg", "oga" -> "audio/ogg"
                "wav" -> "audio/wav"
                "amr" -> "audio/amr"
                else -> null
            }
        }

        fun MediaType.withoutParameters(): String {
            return "$type/$subtype".lowercase()
        }

        fun String.withoutParameters(): String {
            return substringBefore(';').trim().lowercase()
        }

        fun sanitizeFileName(name: String): String {
            return name.replace(Regex("[\\\\/:*?\"<>|]+"), "_")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "audio.mp3" }
        }

        private fun sha256(value: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
            return bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
        }
    }
}
