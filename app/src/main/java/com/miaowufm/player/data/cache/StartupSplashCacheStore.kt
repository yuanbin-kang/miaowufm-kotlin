package com.miaowufm.player.data.cache

import android.content.Context
import com.miaowufm.player.data.model.SplashConfig
import com.miaowufm.player.data.model.SplashItem
import com.miaowufm.player.data.model.activeItems
import com.miaowufm.player.data.model.isVideoSplash
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 启动素材只消费“上一轮已经完整落盘”的本地文件。
 *
 * 图片、GIF、视频统一保存到应用 filesDir 根目录，不使用 cacheDir，因此系统/应用的“清除缓存”
 * 不会删除这些启动素材。网络配置和下一份启动素材只在主界面可用后后台分片预热，冷启动本身
 * 永远不等待远程链接。
 */
object StartupSplashCacheStore {
    private const val PREFS_NAME = "miaowufm_startup_splash_cache_v1"
    private const val KEY_BOOTSTRAPPED = "bootstrapped"
    private const val KEY_CONFIG_JSON = "config_json"
    private const val KEY_NEXT_ITEM = "next_item"
    private const val KEY_LAST_SHOWN = "last_shown_item"

    private const val FILE_PREFIX = "startup_splash_"
    private const val MEDIA_SUFFIX = ".media"
    private const val PART_SUFFIX = ".part"
    private const val LEGACY_CACHE_DIR = "startup_splash_cache"
    private const val LEGACY_IMAGE_SUFFIX = ".img"

    private const val MAX_WARMUP_BYTES_PER_CHUNK = 4L * 1024L * 1024L
    private const val MAX_SPLASH_IMAGE_BYTES = 30L * 1024L * 1024L
    private const val MAX_SPLASH_VIDEO_BYTES = 512L * 1024L * 1024L

    data class LaunchSelection(
        val config: SplashConfig,
        val item: SplashItem,
        val mediaFile: File
    )

    @Volatile
    private var suppressSplashForCurrentProcess = false

    /**
     * 第一次安装后的首个 App 进程始终不展示启动图；Activity 因旋转/系统重建也不能在同一首启进程里突然补出启动图。
     * 下一次真正的冷启动进程才允许消费已经准备好的本地文件。
     */
    fun shouldSuppressForFirstRun(context: Context): Boolean {
        if (suppressSplashForCurrentProcess) return true
        val prefs = prefs(context)
        if (prefs.getBoolean(KEY_BOOTSTRAPPED, false)) return false
        suppressSplashForCurrentProcess = true
        prefs.edit().putBoolean(KEY_BOOTSTRAPPED, true).apply()
        return true
    }

    fun loadSelectionForLaunch(context: Context): LaunchSelection? {
        if (shouldSuppressForFirstRun(context)) return null
        val config = loadConfig(context) ?: return null
        if (!config.enabled) return null
        val active = config.activeItems()
        if (active.isEmpty()) return null

        // 只在"已经完整落盘"的素材里随机挑：之前是拿一个 next 指针按列表顺序推进，
        // 指针一旦落在还没缓存好的那份（大视频按分片预热，一次只推进 4MB）上就直接 return null，
        // 结果既不是随机、也会整轮不再出现启动素材。next 现在只当预热提示，不再决定显示。
        val ready = active.filter { isReady(context, it) }
        if (ready.isEmpty()) return null
        val lastKey = prefs(context).getString(KEY_LAST_SHOWN, null)
        val candidate = (ready.filterNot { itemKey(it) == lastKey }.ifEmpty { ready }).random()

        val localMedia = mediaFile(context, candidate)
        if (!localMedia.isFile || localMedia.length() <= 0L) return null
        prefs(context).edit().putString(KEY_LAST_SHOWN, itemKey(candidate)).apply()
        return LaunchSelection(config = config, item = candidate, mediaFile = localMedia)
    }

    /** 保存最新完整后台启动素材配置；本次已经选中的启动素材不会被在线配置中途替换。 */
    fun saveConfig(context: Context, config: SplashConfig, protectedItem: SplashItem? = null) {
        prefs(context).edit().putString(KEY_CONFIG_JSON, cacheGson.toJson(config)).apply()
        val validKeys = config.items.mapTo(mutableSetOf(), ::itemKey)
        protectedItem?.let { validKeys += itemKey(it) }
        cleanupPersistentFiles(context, validKeys)
        cleanupLegacyFiles(context, validKeys)

        val currentNext = prefs(context).getString(KEY_NEXT_ITEM, null)
        val active = if (config.enabled) config.activeItems() else emptyList()
        if (active.isEmpty()) {
            prefs(context).edit().remove(KEY_NEXT_ITEM).apply()
        } else if (active.none { itemKey(it) == currentNext }) {
            val firstReady = active.firstOrNull { isReady(context, it) }
            val next = firstReady ?: active.first()
            prefs(context).edit().putString(KEY_NEXT_ITEM, itemKey(next)).apply()
        }
    }

    fun loadConfig(context: Context): SplashConfig? {
        val raw = prefs(context).getString(KEY_CONFIG_JSON, null)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { cacheGson.fromJson(raw, SplashConfig::class.java) }.getOrNull()
    }

    /**
     * 每次启动只推进一个目标：首次补当前待展示素材；展示 current 时只补它的下一份素材。
     */
    fun warmupTarget(
        context: Context,
        config: SplashConfig,
        displayedItem: SplashItem?
    ): SplashItem? {
        if (!config.enabled) return null
        val active = config.activeItems()
        if (active.isEmpty()) return null

        // 先补还没缓存好的那一份（随机取，避免总在同一条上打转）；全都齐了就没有要预热的，
        // 让显示端去随机挑，而不是再固定推进一格。
        val displayedKey = displayedItem?.let(::itemKey)
        val pending = active.filter { itemKey(it) != displayedKey && !isReady(context, it) }
        if (pending.isNotEmpty()) return pending.random()
        if (displayedItem != null) return null

        val nextKey = prefs(context).getString(KEY_NEXT_ITEM, null)
        return active.firstOrNull { itemKey(it) == nextKey } ?: active.first()
    }

    /**
     * 图片、GIF、直链视频统一按 Range 分片续传。
     *
     * 每次调用最多推进一个固定大小分片；调用方可以在后台连续调用，从而在一次 App 会话中快速完成，
     * 进程被杀后也会保留 .part，下一次继续从已有字节位置下载。服务端不支持 Range 时，为避免每次都
     * 从头下载，检测到 Range 被忽略后会在该后台请求里把当前素材完整拉完，再原子落盘。
     */
    fun warmupMediaChunk(context: Context, item: SplashItem): Boolean {
        if (isReady(context, item)) return true
        if (isStreamingPlaylist(item)) return false

        val remoteUrl = item.imageUrl.trim()
        if (!remoteUrl.startsWith("https://", true) && !remoteUrl.startsWith("http://", true)) return false

        val partial = partialFile(context, item)
        val complete = mediaFile(context, item)
        val maxBytes = maxMediaBytes(item)
        partial.parentFile?.mkdirs()
        var existing = partial.takeIf { it.isFile }?.length()?.coerceAtLeast(0L) ?: 0L
        if (existing > maxBytes) {
            partial.delete()
            existing = 0L
        }

        var connection: HttpURLConnection? = null
        return try {
            val activeConnection = (URL(remoteUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = if (item.isVideoSplash()) 20_000 else 12_000
                instanceFollowRedirects = true
                useCaches = false
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")
                setRequestProperty(
                    "Accept",
                    if (item.isVideoSplash()) "video/*,application/octet-stream,*/*;q=0.8"
                    else "image/avif,image/webp,image/apng,image/gif,image/*,*/*;q=0.8"
                )
                setRequestProperty("Accept-Encoding", "identity")
                if (existing > 0L) setRequestProperty("Range", "bytes=$existing-")
            }
            connection = activeConnection
            val code = activeConnection.responseCode
            if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) return false

            val rangeAccepted = existing > 0L && code == HttpURLConnection.HTTP_PARTIAL
            val rangeIgnored = existing > 0L && code == HttpURLConnection.HTTP_OK
            if (!rangeAccepted) {
                partial.delete()
                existing = 0L
            }

            val total = responseTotalBytes(activeConnection, existing)
            if (total > maxBytes) {
                partial.delete()
                return false
            }

            var budget = (if (rangeIgnored) maxBytes else MAX_WARMUP_BYTES_PER_CHUNK)
                .coerceAtMost(maxBytes - existing)
            var eof = false
            activeConnection.inputStream.use { input ->
                FileOutputStream(partial, rangeAccepted).use { output ->
                    val buffer = ByteArray(128 * 1024)
                    while (budget > 0L) {
                        val read = input.read(buffer, 0, minOf(buffer.size.toLong(), budget).toInt())
                        if (read < 0) {
                            eof = true
                            break
                        }
                        if (read == 0) continue
                        output.write(buffer, 0, read)
                        budget -= read
                        if (partial.length() > maxBytes) {
                            partial.delete()
                            return false
                        }
                    }
                    output.flush()
                }
            }

            val size = partial.takeIf { it.isFile }?.length() ?: 0L
            if (size <= 0L || (!eof && (total <= 0L || size < total))) return false

            if (complete.exists() && !complete.delete()) return false
            val finalized = partial.renameTo(complete) || runCatching {
                partial.copyTo(complete, overwrite = true)
                partial.delete()
                true
            }.getOrDefault(false)
            finalized && complete.isFile && complete.length() > 0L
        } catch (_: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }

    private fun responseTotalBytes(connection: HttpURLConnection, existing: Long): Long {
        val rangeTotal = connection.getHeaderField("Content-Range").orEmpty()
            .substringAfterLast('/', "")
            .takeIf { it.isNotBlank() && it != "*" }
            ?.toLongOrNull()
        if (rangeTotal != null && rangeTotal > 0L) return rangeTotal
        val length = connection.contentLengthLong.takeIf { it > 0L } ?: return -1L
        return if (connection.responseCode == HttpURLConnection.HTTP_PARTIAL) existing + length else length
    }

    /** 只有完整本地媒体文件存在时才推进轮播指针；半成品永远不能成为下次启动候选。 */
    fun markReadyForNextLaunch(context: Context, item: SplashItem) {
        if (!isReady(context, item)) return
        prefs(context).edit().putString(KEY_NEXT_ITEM, itemKey(item)).apply()
    }

    fun isReady(context: Context, item: SplashItem): Boolean {
        if (isStreamingPlaylist(item)) return false
        val file = mediaFile(context, item)
        return file.isFile && file.length() > 0L
    }

    fun invalidateMedia(context: Context, item: SplashItem) {
        mediaFile(context, item).delete()
        partialFile(context, item).delete()
        legacyImageFile(context, item).delete()
        legacyPartialFile(context, item).delete()
    }

    fun mediaFile(context: Context, item: SplashItem): File {
        val target = File(context.applicationContext.filesDir, FILE_PREFIX + itemKey(item) + MEDIA_SUFFIX)
        if (target.isFile && target.length() > 0L) return target

        // 兼容已经下载好的旧版启动图片/GIF，迁移到 filesDir 根目录后继续直接使用。
        val legacy = legacyImageFile(context, item)
        if (legacy.isFile && legacy.length() > 0L) {
            runCatching {
                if (!legacy.renameTo(target)) {
                    legacy.copyTo(target, overwrite = true)
                    legacy.delete()
                }
            }
        }
        return target
    }

    fun partialFile(context: Context, item: SplashItem): File {
        val target = File(context.applicationContext.filesDir, FILE_PREFIX + itemKey(item) + PART_SUFFIX)
        if (target.isFile) return target

        val legacy = legacyPartialFile(context, item)
        if (legacy.isFile && legacy.length() > 0L) {
            runCatching {
                if (!legacy.renameTo(target)) {
                    legacy.copyTo(target, overwrite = true)
                    legacy.delete()
                }
            }
        }
        return target
    }

    fun itemKey(item: SplashItem): String =
        stableCacheKey(item.id.trim() + "\u001F" + item.imageUrl.trim())

    private fun maxMediaBytes(item: SplashItem): Long =
        if (item.isVideoSplash()) MAX_SPLASH_VIDEO_BYTES else MAX_SPLASH_IMAGE_BYTES

    /** HLS 是播放列表而不是单一视频文件；不能伪装成本地完整视频后再偷偷联网拉分片。 */
    private fun isStreamingPlaylist(item: SplashItem): Boolean {
        if (!item.isVideoSplash()) return false
        val path = item.imageUrl.substringBefore('?').substringBefore('#').lowercase()
        return path.endsWith(".m3u8")
    }

    private fun cleanupPersistentFiles(context: Context, validKeys: Set<String>) {
        context.applicationContext.filesDir.listFiles().orEmpty().forEach { file ->
            if (!file.name.startsWith(FILE_PREFIX)) return@forEach
            val rawName = when {
                file.name.endsWith(MEDIA_SUFFIX) -> file.name.removePrefix(FILE_PREFIX).removeSuffix(MEDIA_SUFFIX)
                file.name.endsWith(PART_SUFFIX) -> file.name.removePrefix(FILE_PREFIX).removeSuffix(PART_SUFFIX)
                else -> return@forEach
            }
            if (rawName !in validKeys) file.delete()
        }
    }

    private fun cleanupLegacyFiles(context: Context, validKeys: Set<String>) {
        legacyDirectory(context).listFiles().orEmpty().forEach { file ->
            val rawName = when {
                file.name.endsWith(LEGACY_IMAGE_SUFFIX) -> file.name.removeSuffix(LEGACY_IMAGE_SUFFIX)
                file.name.endsWith(PART_SUFFIX) -> file.name.removeSuffix(PART_SUFFIX)
                else -> return@forEach
            }
            if (rawName !in validKeys) file.delete()
        }
    }

    private fun legacyImageFile(context: Context, item: SplashItem): File =
        File(legacyDirectory(context), itemKey(item) + LEGACY_IMAGE_SUFFIX)

    private fun legacyPartialFile(context: Context, item: SplashItem): File =
        File(legacyDirectory(context), itemKey(item) + PART_SUFFIX)

    private fun legacyDirectory(context: Context): File =
        File(context.applicationContext.filesDir, LEGACY_CACHE_DIR).apply { if (!exists()) mkdirs() }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
