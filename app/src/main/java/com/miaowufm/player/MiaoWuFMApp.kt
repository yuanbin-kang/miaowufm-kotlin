package com.miaowufm.player

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.miaowufm.player.data.api.RetrofitClient
import com.miaowufm.player.crash.AppCrashHandler
import com.miaowufm.player.data.cache.AvatarPreloader
import com.miaowufm.player.data.cache.ComicHistoryStore
import com.miaowufm.player.data.cache.ComicChapterCacheStore
import com.miaowufm.player.data.cache.BookChapterCacheStore
import com.miaowufm.player.data.cache.ContentSnapshotStore
import com.miaowufm.player.data.cache.LocalDramaLibraryStore
import com.miaowufm.player.data.cache.LocalBookLibraryStore
import com.miaowufm.player.data.cache.LocalLibrarySyncStore
import com.miaowufm.player.data.cache.CloudLibraryDeleteStore
import com.miaowufm.player.data.comic.ComicSourceManager
import com.miaowufm.player.data.security.SecureValueStore
import com.miaowufm.player.download.AudioDownloadManager
import com.miaowufm.player.download.OfflineContentManager
import com.miaowufm.player.player.AudioPlayerManager
import com.miaowufm.player.security.AntiCloneGuard
import com.miaowufm.player.ui.syncMiaoWuLaunchNightMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MiaoWuFMApp : Application(), ImageLoaderFactory {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var playerManager: AudioPlayerManager
        private set

    lateinit var downloadManager: AudioDownloadManager
        private set

    override fun onCreate() {
        super.onCreate()
        syncMiaoWuLaunchNightMode(this)
        if (AppCrashHandler.isCrashProcess(this)) return
        // 先安装崩溃处理，再执行仅 Release 启用的签名校验。
        // 这样正式包的签名配置异常也能进入项目自己的崩溃日志页，而不是无提示退出。
        AppCrashHandler.install(this)
        AntiCloneGuard.enforce(this)
        ComicSourceManager.initialize(this)

        // 腾讯 LiteAV 原生库与 License 初始化延迟到真正选择腾讯播放器时执行。
        // 默认原生播放器启动时不加载腾讯 so，避免 Application 首帧被播放器 SDK 初始化阻塞。

        playerManager = AudioPlayerManager(this)
        downloadManager = AudioDownloadManager(this)
        playerManager.setDownloadTrackResolver { track ->
            track.downloadTaskId?.let { taskId ->
                downloadManager.prepareDownloadedTrack(taskId).getOrNull()
            }
        }

        // 头像预加载必须在 ViewModel 拉取 profile / 评论 / 消息前完成；否则 AvatarPreloader.prefetch 会因为没有 Context 直接返回。
        AvatarPreloader.initialize(this)
        ComicHistoryStore.initialize(this)
        ComicChapterCacheStore.initialize(this)
        BookChapterCacheStore.initialize(this)
        ContentSnapshotStore.initialize(this)
        // 缓存目录必须立即可用，但全目录排序/容量清理属于维护工作，不能占用冷启动主线程。
        appScope.launch {
            ComicChapterCacheStore.pruneStartupCache()
            BookChapterCacheStore.pruneStartupCache()
            ContentSnapshotStore.pruneStartupCache()
        }
        // 清过数据后第一次写令牌会在调用线程做硬件级 Keystore generateKey()，而那次写正好落在
        // 主线程的 loadAppControlBlocking 里。先把键建出来，首帧路径只剩 AES-GCM 与落盘。
        appScope.launch { SecureValueStore.warmUpSecretKey() }
        LocalDramaLibraryStore.initialize(this)
        LocalBookLibraryStore.initialize(this)
        LocalLibrarySyncStore.initialize(this)
        CloudLibraryDeleteStore.initialize(this)

        // 离线任务可能包含较大的 JSON 队列，放到 IO 线程恢复，避免阻塞 Application 首帧。
        appScope.launch {
            OfflineContentManager.initialize(this@MiaoWuFMApp)
        }

        // 初始化自己的 API Broker。这里只保存 Context 和基础配置，不执行上游请求。
        RetrofitClient.initialize(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(ComicSourceManager.imageClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    // 漫画属于大图连续阅读场景；这是可由系统/设置清理的普通缓存，不是下载内容。
                    .maxSizeBytes(384L * 1024L * 1024L)
                    .build()
            }
            .components {
                // 显式接入 Coil 解码器，兼容静态 WebP / 动态 WebP / GIF。
                // Android 9+ 用 ImageDecoder；低版本保留 GifDecoder 兜底。
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            // 不严格依赖远端图床的 Cache-Control，头像代理/图床即使返回短缓存也允许 Coil 落盘，减少二次进入页面的等待。
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()
    }

}
