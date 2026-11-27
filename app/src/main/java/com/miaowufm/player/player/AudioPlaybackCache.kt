@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.miaowufm.player.player

import android.content.Context
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * 流式音频的进程级共享缓存。
 *
 * SimpleCache 要求同一目录在进程内只有一个实例，因此不跟随单个 AudioPlayerManager 释放。
 * 它会保留已播放和已 seek 区间的分片，重播或来回拖动时可直接命中本地。
 */
internal object AudioPlaybackCache {
    private const val MAX_CACHE_BYTES = 256L * 1024L * 1024L

    @Volatile
    private var instance: SimpleCache? = null

    fun get(context: Context): SimpleCache {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: SimpleCache(
                File(context.applicationContext.cacheDir, "audio_stream_cache"),
                LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES),
                StandaloneDatabaseProvider(context.applicationContext)
            ).also { instance = it }
        }
    }
}
