package com.miaowufm.player.player

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.miaowufm.player.BuildConfig
import com.tencent.rtmp.ITXVodPlayListener
import com.tencent.rtmp.TXLiveBase
import com.tencent.rtmp.TXLiveConstants
import com.tencent.rtmp.TXVodPlayConfig
import com.tencent.rtmp.TXVodPlayer

/**
 * 腾讯云 TXVodPlayer 音频适配层。
 *
 * 播放器始终以 autoPlay=false 预加载，并只在收到 2013（播放器已准备完成）后
 * 执行 seek/resume，避免 License 尚未生效或媒体尚未准备时提前调用播放导致无声。
 */
internal class TencentAudioEngine(
    context: Context,
    private val listener: Listener
) {
    interface Listener {
        fun onPrepared(durationMs: Long)
        fun onProgress(positionMs: Long, durationMs: Long, playableDurationMs: Long)
        fun onBuffering(isBuffering: Boolean)
        fun onPlayingChanged(isPlaying: Boolean)
        fun onEnded()
        fun onError(message: String)
        fun onSeekComplete()
    }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var player: TXVodPlayer? = null
    private var prepared = false
    private var playWhenReady = false
    private var mediaLoaded = false
    private var lastPositionMs = 0L
    private var lastDurationMs = 0L
    private var prepareTimeoutRunnable: Runnable? = null

    val isConfigured: Boolean
        get() = BuildConfig.HAS_TENCENT_PLAYER &&
            BuildConfig.TENCENT_PLAYER_LICENSE_URL.isNotBlank() &&
            BuildConfig.TENCENT_PLAYER_LICENSE_KEY.isNotBlank()

    fun prepare(
        url: String,
        headers: Map<String, String>,
        autoPlay: Boolean,
        startPositionMs: Long,
        speed: Float
    ): Boolean {
        val playUrl = url.trim()
        if (!isConfigured) {
            listener.onError("腾讯播放器 License 未正确配置")
            return false
        }
        if (!ensureTencentSdkInitialized(appContext)) {
            listener.onError("腾讯播放器 License 未正确配置")
            return false
        }
        if (playUrl.isBlank()) {
            listener.onError("腾讯播放器没有可播放的音频地址")
            return false
        }

        stop(clearMedia = true)

        val vodPlayer = TXVodPlayer(appContext)
        player = vodPlayer
        prepared = false
        mediaLoaded = true
        playWhenReady = autoPlay
        lastPositionMs = startPositionMs.coerceAtLeast(0L)
        lastDurationMs = 0L
        debugLog {
            val parsed = runCatching { Uri.parse(playUrl) }.getOrNull()
            val extension = parsed?.lastPathSegment?.substringAfterLast('.', missingDelimiterValue = "").orEmpty()
            "prepare host=${parsed?.host.orEmpty()} ext=$extension autoPlay=$autoPlay " +
                "startMs=$lastPositionMs headers=${headers.keys.sorted()}"
        }

        val config = TXVodPlayConfig().apply {
            setEnableRenderProcess(false)
            // 与确认可用的原项目保持一致：让 SDK 自行选择默认内核和媒体类型。
            setEnableAccurateSeek(true)
            setProgressInterval(200)
            if (headers.isNotEmpty()) setHeaders(headers)
        }
        vodPlayer.setConfig(config)
        // 原项目先预加载，收到 2013 后再按 playWhenReady resume；不能让 SDK 在 License/
        // seek 尚未完成时自行开播。
        vodPlayer.setAutoPlay(false)
        vodPlayer.setRate(speed.coerceIn(0.5f, 3f))
        vodPlayer.setVodListener(object : ITXVodPlayListener {
            override fun onNetStatus(player: TXVodPlayer?, bundle: Bundle?) = Unit

            override fun onPlayEvent(player: TXVodPlayer?, event: Int, bundle: Bundle?) {
                val data = bundle ?: Bundle.EMPTY
                if (BuildConfig.DEBUG && event != EVENT_PROGRESS) {
                    Log.d(TAG, "event=$event description=${data.getString(KEY_DESCRIPTION).orEmpty()}")
                }
                mainHandler.post { handleEvent(vodPlayer, event, data) }
            }
        })

        val startCode = runCatching { vodPlayer.startVodPlay(playUrl) }
            .getOrElse {
                if (BuildConfig.DEBUG) Log.e(TAG, "startVodPlay threw", it)
                stop(clearMedia = true)
                listener.onError(it.localizedMessage ?: "腾讯播放器启动失败")
                return false
            }
        if (startCode != 0) {
            if (BuildConfig.DEBUG) Log.e(TAG, "startVodPlay returned code=$startCode")
            stop(clearMedia = true)
            listener.onError(
                if (startCode == EVENT_LICENCE_CHECK_FAIL) licenceFailureMessage()
                else "腾讯播放器启动失败（错误码 $startCode）"
            )
            return false
        }

        listener.onBuffering(true)
        schedulePrepareTimeout(vodPlayer)
        return true
    }

    private fun handleEvent(vodPlayer: TXVodPlayer, event: Int, data: Bundle) {
        if (player !== vodPlayer) return

        // 腾讯 License 校验失败会回调 -5。旧实现没有处理该事件，导致 isLoading 永远保持 true。
        // 其他未枚举的负数事件也统一按失败处理，确保播放页不会无限加载。
        if (event < 0) {
            val message = buildPlaybackError(event, data)
            if (BuildConfig.DEBUG) Log.e(TAG, "playback failure event=$event message=$message")
            // 失败后立即释放当前媒体状态；否则 isBuffering() 仍会因为 mediaLoaded=true、prepared=false
            // 返回 true，状态轮询会把播放页重新置为加载中。
            stop(clearMedia = true)
            listener.onPlayingChanged(false)
            listener.onBuffering(false)
            listener.onError(message)
            return
        }

        when (event) {
            EVENT_PROGRESS -> {
                lastPositionMs = data.getInt(KEY_PROGRESS_MS, lastPositionMs.toInt())
                    .toLong()
                    .coerceAtLeast(0L)
                lastDurationMs = data.getInt(KEY_DURATION_MS, lastDurationMs.toInt())
                    .toLong()
                    .coerceAtLeast(0L)
                val playable = data.getInt(KEY_PLAYABLE_DURATION_MS, 0)
                    .toLong()
                    .coerceAtLeast(0L)
                if (!prepared && (lastDurationMs > 0L || playable > 0L)) {
                    debugLog { "progress confirmed ready durationMs=$lastDurationMs playableMs=$playable" }
                    completePreparation(vodPlayer, playbackAlreadyStarted = playWhenReady)
                }
                listener.onProgress(lastPositionMs, lastDurationMs, playable)
            }

            EVENT_PREPARED -> {
                completePreparation(vodPlayer, playbackAlreadyStarted = false)
            }

            EVENT_PLAY_BEGIN -> {
                completePreparation(vodPlayer, playbackAlreadyStarted = true)
                listener.onBuffering(false)
                listener.onPlayingChanged(playWhenReady)
            }

            EVENT_LOADING_BEGIN -> listener.onBuffering(true)
            EVENT_LOADING_END -> {
                completePreparation(vodPlayer, playbackAlreadyStarted = false)
                listener.onBuffering(false)
            }
            EVENT_RECONNECTING -> listener.onBuffering(true)

            EVENT_PLAY_END -> {
                playWhenReady = false
                listener.onBuffering(false)
                listener.onPlayingChanged(false)
                listener.onEnded()
            }

            EVENT_SEEK_COMPLETE -> listener.onSeekComplete()

        }
    }

    private fun completePreparation(vodPlayer: TXVodPlayer, playbackAlreadyStarted: Boolean) {
        if (prepared || player !== vodPlayer) return
        cancelPrepareTimeout()
        prepared = true
        lastDurationMs = (vodPlayer.duration * 1000f)
            .toLong()
            .coerceAtLeast(lastDurationMs)
        debugLog {
            "prepared durationMs=$lastDurationMs startMs=$lastPositionMs " +
                "playWhenReady=$playWhenReady alreadyStarted=$playbackAlreadyStarted"
        }
        if (lastPositionMs > 0L) {
            runCatching { vodPlayer.seek(lastPositionMs / 1000f, false) }
        }
        listener.onPrepared(lastDurationMs)
        listener.onBuffering(false)
        when {
            playWhenReady && !playbackAlreadyStarted -> vodPlayer.resume()
            !playWhenReady -> vodPlayer.pause()
        }
        listener.onPlayingChanged(playWhenReady)
    }


    private fun schedulePrepareTimeout(vodPlayer: TXVodPlayer) {
        cancelPrepareTimeout()
        val task = Runnable {
            if (player !== vodPlayer || prepared) return@Runnable
            stop(clearMedia = true)
            if (BuildConfig.DEBUG) {
                val licenceInfo = runCatching { TXLiveBase.getInstance().getLicenceInfo(appContext) }
                    .getOrNull()
                    .orEmpty()
                Log.e(TAG, "prepare timeout licenceInfo=$licenceInfo")
            }
            listener.onBuffering(false)
            listener.onPlayingChanged(false)
            listener.onError("腾讯播放器准备超时，请检查播放地址、网络和播放器 License")
        }
        prepareTimeoutRunnable = task
        mainHandler.postDelayed(task, PREPARE_TIMEOUT_MS)
    }

    private fun cancelPrepareTimeout() {
        prepareTimeoutRunnable?.let(mainHandler::removeCallbacks)
        prepareTimeoutRunnable = null
    }

    private fun buildPlaybackError(event: Int, data: Bundle): String {
        val description = data.getString(KEY_DESCRIPTION).orEmpty().trim()
        if (event == EVENT_LICENCE_CHECK_FAIL) {
            val licenceInfo = runCatching { TXLiveBase.getInstance().getLicenceInfo(appContext) }
                .getOrNull()
                .orEmpty()
                .trim()
            return buildString {
                append(licenceFailureMessage())
                if (description.isNotBlank()) append("：$description")
                if (licenceInfo.isNotBlank() && licenceInfo != description) append("；$licenceInfo")
            }
        }
        return description.ifBlank { "腾讯播放器加载失败（错误码 $event）" }
    }

    fun play() {
        playWhenReady = true
        val vodPlayer = player ?: return
        if (!prepared) {
            listener.onBuffering(true)
            return
        }
        if (lastPositionMs > 1_500L) {
            runCatching { vodPlayer.seek(lastPositionMs / 1000f, false) }
        }
        vodPlayer.resume()
        listener.onPlayingChanged(true)
    }

    fun pause() {
        playWhenReady = false
        lastPositionMs = positionMs().coerceAtLeast(lastPositionMs)
        player?.pause()
        listener.onPlayingChanged(false)
    }

    fun seekTo(positionMs: Long) {
        lastPositionMs = positionMs.coerceAtLeast(0L)
        if (prepared) {
            player?.seek(lastPositionMs / 1000f, false)
        }
    }

    fun setSpeed(speed: Float) {
        player?.setRate(speed.coerceIn(0.5f, 3f))
    }

    fun stop(clearMedia: Boolean) {
        cancelPrepareTimeout()
        player?.setVodListener(null)
        runCatching { player?.stopPlay(true) }
        player = null
        prepared = false
        playWhenReady = false
        if (clearMedia) {
            mediaLoaded = false
            lastPositionMs = 0L
            lastDurationMs = 0L
        }
    }

    fun release() = stop(clearMedia = true)

    fun isPlaying(): Boolean = player?.isPlaying == true
    fun hasMedia(): Boolean = mediaLoaded
    fun isBuffering(): Boolean = mediaLoaded && !prepared
    fun positionMs(): Long = runCatching { (player?.currentPlaybackTime ?: 0f) * 1000f }
        .getOrDefault(lastPositionMs.toFloat())
        .toLong()
        .coerceAtLeast(lastPositionMs)
    fun durationMs(): Long = runCatching { (player?.duration ?: 0f) * 1000f }
        .getOrDefault(lastDurationMs.toFloat())
        .toLong()
        .coerceAtLeast(lastDurationMs)
    fun shouldResumeAfterSeek(): Boolean = playWhenReady || isPlaying()

    private inline fun debugLog(message: () -> String) {
        if (BuildConfig.DEBUG) Log.d(TAG, message())
    }

    private fun licenceFailureMessage(): String {
        return "腾讯播放器 License 校验失败（-5）：请确认 License 已授权包名 ${BuildConfig.APPLICATION_ID}，" +
            "且 URL、Key、有效期和设备时间均正确"
    }

    private companion object {
        private const val TAG = "TencentAudioEngine"
        @Volatile
        private var sdkInitialized = false
        private val sdkInitLock = Any()

        private fun ensureTencentSdkInitialized(context: Context): Boolean {
            if (sdkInitialized) return true
            if (BuildConfig.TENCENT_PLAYER_LICENSE_URL.isBlank() ||
                BuildConfig.TENCENT_PLAYER_LICENSE_KEY.isBlank()
            ) {
                return false
            }
            synchronized(sdkInitLock) {
                if (sdkInitialized) return true
                // 只有用户实际选择腾讯播放器时才加载 LiteAV 原生库和 License。
                // LiteAV INFO 日志会打印完整媒体 URL 和 Authorization 请求头；所有构建均禁止输出。
                // 调试只使用本适配层经过脱敏的 TencentAudioEngine 日志。
                TXLiveBase.setLogLevel(TXLiveConstants.LOG_LEVEL_ERROR)
                TXLiveBase.setConsoleEnabled(false)
                if (BuildConfig.DEBUG) {
                    val licenceHost = runCatching {
                        Uri.parse(BuildConfig.TENCENT_PLAYER_LICENSE_URL).host
                    }.getOrNull().orEmpty()
                    Log.i(
                        TAG,
                        "initializing LiteAV licenceHost=$licenceHost " +
                            "licenceKeyLength=${BuildConfig.TENCENT_PLAYER_LICENSE_KEY.length}"
                    )
                }
                TXLiveBase.getInstance().setLicence(
                    context.applicationContext,
                    BuildConfig.TENCENT_PLAYER_LICENSE_URL,
                    BuildConfig.TENCENT_PLAYER_LICENSE_KEY
                )
                if (BuildConfig.DEBUG) {
                    Handler(Looper.getMainLooper()).postDelayed({
                        val licenceInfo = runCatching {
                            TXLiveBase.getInstance().getLicenceInfo(context.applicationContext)
                        }.getOrNull().orEmpty()
                        Log.i(TAG, "licenceInfo=$licenceInfo")
                    }, LICENCE_DIAGNOSTIC_DELAY_MS)
                }
                sdkInitialized = true
            }
            return true
        }

        private const val EVENT_PLAY_BEGIN = 2004
        private const val EVENT_PROGRESS = 2005
        private const val EVENT_PLAY_END = 2006
        private const val EVENT_LOADING_BEGIN = 2007
        private const val EVENT_PREPARED = 2013
        private const val EVENT_LOADING_END = 2014
        private const val EVENT_SEEK_COMPLETE = 2019
        private const val EVENT_RECONNECTING = 2103

        private const val EVENT_LICENCE_CHECK_FAIL = -5
        private const val PREPARE_TIMEOUT_MS = 15_000L
        private const val LICENCE_DIAGNOSTIC_DELAY_MS = 2_000L

        private const val KEY_PROGRESS_MS = "EVT_PLAY_PROGRESS_MS"
        private const val KEY_DURATION_MS = "EVT_PLAY_DURATION_MS"
        private const val KEY_PLAYABLE_DURATION_MS = "EVT_PLAYABLE_DURATION_MS"
        private const val KEY_DESCRIPTION = "EVT_DESCRIPTION"
    }
}
