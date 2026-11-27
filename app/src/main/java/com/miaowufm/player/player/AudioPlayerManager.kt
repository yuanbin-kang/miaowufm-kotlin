@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.miaowufm.player.player

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.text.CueGroup
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp3.Mp3Extractor
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.Gson
import com.miaowufm.player.BuildConfig
import com.miaowufm.player.data.api.RetrofitClient
import com.miaowufm.player.data.api.NetworkEnvironment
import com.miaowufm.player.data.api.AuthInterceptor
import com.miaowufm.player.data.auth.CloudAccountStore
import com.miaowufm.player.data.auth.AppControlStore
import com.miaowufm.player.data.cache.DramaPlaybackProgressStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InterruptedIOException
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.TimeUnit

private data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

private data class Mp3FrameHeader(
    val bitRate: Int,
    val sampleRate: Int,
    val frameSize: Int,
    val samplesPerFrame: Int
)

private data class Mp3ProbeStats(
    val mediaBytes: Long,
    val durationSeconds: Double,
    val frameCount: Int
)

private data class Mp3DurationProbe(
    val durationMs: Long
)

enum class RepeatMode {
    NONE, ONE, ALL
}

enum class PlayerEngineType {
    MEDIA3,
    TENCENT
}

@Immutable
data class PlaybackCacheRange(
    val startFraction: Float,
    val endFraction: Float
)

private data class RetainedDiskCacheSegment(
    val startFraction: Float,
    val endFraction: Float,
    val startByte: Long,
    val endByteExclusive: Long
)

@Immutable
data class TrackInfo(
    val seriesId: String,
    val title: String,
    val audioUrl: String,
    val subtitleUrl: String? = null,
    val coverUrl: String? = null,
    val mimeType: String? = null,
    val downloadTaskId: String? = null,
    val dramaId: String? = null,
    val dramaName: String? = null,
    val backupAudioUrl: String? = null
)

@Immutable
data class PlayerState(
    val isPlaying: Boolean = false,
    val currentPosition: Long = 0,
    val duration: Long = 0,
    val isLoading: Boolean = false,
    val error: String? = null,
    val currentTitle: String = "",
    val currentUrl: String? = null,
    val currentCoverUrl: String? = null,
    val cacheProgress: Float = 0f,
    val cacheRanges: List<PlaybackCacheRange> = emptyList(),
    val currentIndex: Int = 0,
    val playlist: List<TrackInfo> = emptyList(),
    val repeatMode: RepeatMode = RepeatMode.NONE,
    val hasSubtitle: Boolean = false,
    val isSubtitleLoading: Boolean = false,
    val subtitleError: String? = null,
    val currentSubtitleText: String = "",
    val subtitleOffsetMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val timerMinutes: Int = 0, // 0 = no timer
    val timerRemainingMs: Long = 0L,
    val timerEpisodeTotal: Int = 0,
    val timerEpisodeRemaining: Int = 0,
    val playerEngineType: PlayerEngineType = PlayerEngineType.MEDIA3,
    val tencentEngineAvailable: Boolean = false,
    val loadSessionId: Long = 0L
)

private data class PersistedPlayerSnapshot(
    val playlist: List<TrackInfo> = emptyList(),
    val currentIndex: Int = 0,
    val currentPosition: Long = 0L,
    val duration: Long = 0L,
    val currentTitle: String = "",
    val currentUrl: String? = null,
    val currentCoverUrl: String? = null,
    val repeatMode: RepeatMode = RepeatMode.NONE,
    val playbackSpeed: Float = 1.0f,
    val updatedAt: Long = 0L
)

private enum class DurationFixMode {
    NONE,
    SUBTITLE_FALLBACK,
    MP3_PROBE
}

class AudioPlayerManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    // 播放器、缓存和网络组件都延迟到首次真正播放时创建。
    // 启动阶段只恢复轻量状态，避免 Application/首帧同步初始化 Media3、磁盘缓存和 OkHttp。
    private val httpDataSourceFactory by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DefaultHttpDataSource.Factory()
            .setUserAgent("okhttp/4.12.0")
            .setConnectTimeoutMs(8_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(true)
    }

    private val rangeChunkedHttpDataSourceFactory by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RangeChunkedDataSourceFactory(httpDataSourceFactory)
    }

    private val subtitleHttpClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RetrofitClient.okHttpClient.newBuilder()
            .connectTimeout(6L, TimeUnit.SECONDS)
            .readTimeout(10L, TimeUnit.SECONDS)
            .callTimeout(14L, TimeUnit.SECONDS)
            .build()
    }

    // PLAYBACK-SEEK-ACCURACY: source files are often VBR MP3 without Xing/VBRI/MLLT.
    // A constant-bitrate seeker can display 01:00 while reading bytes from another moment.
    // IndexSeeker counts real MP3 frames. Disk prefetch below supplies its scans locally.
    private val mp3ExtractorFlags = Mp3Extractor.FLAG_ENABLE_INDEX_SEEKING

    private val cacheDataSourceFactory by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        CacheDataSource.Factory()
            .setCache(AudioPlaybackCache.get(appContext))
            .setUpstreamDataSourceFactory(rangeChunkedHttpDataSourceFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    // 进度显示必须跟 SimpleCache 的真实落盘区间一致。这里包在 CacheDataSource 外层，
    // 记录 Media3 真正请求的 DataSpec 起点；即使该请求完全命中本地缓存、没有触发 HTTP，
    // 也能拿到 seek 对应的字节位置，避免把“第一个网络缺口”误当成缓存起点。
    private val trackedPlaybackCacheDataSourceFactory by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DataSource.Factory {
            val delegate = cacheDataSourceFactory.createDataSource()
            object : DataSource {
                override fun addTransferListener(transferListener: TransferListener) {
                    delegate.addTransferListener(transferListener)
                }

                override fun open(dataSpec: DataSpec): Long {
                    val resolvedLength = delegate.open(dataSpec)
                    onPlaybackDataSourceOpened(dataSpec, resolvedLength)
                    return resolvedLength
                }

                override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                    delegate.read(buffer, offset, length)

                override fun getUri(): Uri? = delegate.uri

                override fun getResponseHeaders(): Map<String, List<String>> = delegate.responseHeaders

                override fun close() {
                    delegate.close()
                }
            }
        }
    }

    // 后台整集预热使用同一个 SimpleCache，但不经过上面的播放 DataSource 跟踪层，
    // 避免 CacheWriter 自己的请求被误认成播放器 seek 后的真实字节落点。
    private val backgroundCacheDataSourceFactory by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        CacheDataSource.Factory()
            .setCache(AudioPlaybackCache.get(appContext))
            .setUpstreamDataSourceFactory(rangeChunkedHttpDataSourceFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    private val mediaSourceFactory by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DefaultMediaSourceFactory(
            DefaultDataSource.Factory(appContext, trackedPlaybackCacheDataSourceFactory),
            DefaultExtractorsFactory().setMp3ExtractorFlags(mp3ExtractorFlags)
        )
    }

    private val loadControl by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                3_000,
                45_000,
                500,
                1_200
            )
            .build()
    }
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var positionJob: Job? = null
    private var subtitleJob: Job? = null
    private var subtitleRefreshJob: Job? = null
    private var timerJob: Job? = null
    private var resolveDownloadJob: Job? = null
    private var durationProbeJob: Job? = null
    private var backgroundCacheJob: Job? = null
    private var detailPreloadJob: Job? = null
    @Volatile private var backgroundCacheWriter: CacheWriter? = null
    @Volatile private var detailPreloadWriter: CacheWriter? = null
    @Volatile private var backgroundCacheTargetUrl: String? = null
    @Volatile private var backgroundCacheKey: String? = null
    @Volatile private var backgroundCacheTargetSessionId: Long = 0L
    @Volatile private var backgroundCacheStartPositionMs: Long = 0L
    @Volatile private var backgroundCacheStartByte: Long? = null
    @Volatile private var backgroundCacheRangeLengthBytes: Long = C.LENGTH_UNSET.toLong()
    @Volatile private var backgroundCacheAwaitingPlaybackByte = false
    @Volatile private var backgroundCacheCompleted = false
    private val retainedCacheRangesByKey = LinkedHashMap<String, MutableList<PlaybackCacheRange>>()
    private val retainedDiskCacheSegmentsByKey = LinkedHashMap<String, MutableList<RetainedDiskCacheSegment>>()
    private var downloadTrackResolver: (suspend (TrackInfo) -> TrackInfo?)? = null
    private var remoteTrackResolver: (suspend (TrackInfo) -> TrackInfo?)? = null
    private var remoteSubtitleResolver: (suspend (TrackInfo) -> Result<String?>)? = null
    private var subtitleCues: List<SubtitleCue> = emptyList()
    private var lastSubtitleText: String = ""
    private var lastSubtitleCueIndex: Int = -1
    private var suppressNativeSubtitleCues = false
    private var pendingRestoredPrepare = false
    private var lastPersistAt = 0L
    private var lastEpisodeProgressSaveAt = 0L
    private var lastEpisodeProgressKey = ""
    private var lastEpisodeProgressPosition = -1L
    private var fixedDurationMs: Long = 0L
    private var provisionalDurationMs: Long = 0L
    private var durationFixMode: DurationFixMode = DurationFixMode.NONE
    private var durationProbePending = false
    private var pendingInitialSeekPositionMs: Long? = null
    private var seekSyncJob: Job? = null
    private var handlingTrackEnded = false
    private var playbackResolveGeneration = 0L
    private var playbackLoadSessionCounter = 0L
    private var liveRefreshRetryLoadSessionId = -1L
    private var backupRetryLoadSessionId = -1L
    private var currentAutoPlayRequested = true
    private var currentEngineType = runCatching {
        PlayerEngineType.valueOf(prefs.getString(PREF_PLAYER_ENGINE, PlayerEngineType.MEDIA3.name).orEmpty())
    }.getOrDefault(PlayerEngineType.MEDIA3).let { saved ->
        if (saved == PlayerEngineType.TENCENT &&
            (!BuildConfig.HAS_TENCENT_PLAYER || BuildConfig.TENCENT_PLAYER_LICENSE_URL.isBlank() || BuildConfig.TENCENT_PLAYER_LICENSE_KEY.isBlank())
        ) PlayerEngineType.MEDIA3 else saved
    }

    private val _state = MutableStateFlow(
        PlayerState(
            playerEngineType = currentEngineType,
            tencentEngineAvailable = BuildConfig.HAS_TENCENT_PLAYER &&
                BuildConfig.TENCENT_PLAYER_LICENSE_URL.isNotBlank() &&
                BuildConfig.TENCENT_PLAYER_LICENSE_KEY.isNotBlank()
        )
    )
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val tencentEngine: TencentAudioEngine by lazy {
        TencentAudioEngine(appContext, object : TencentAudioEngine.Listener {
            override fun onPrepared(durationMs: Long) {
                if (!isTencentEngineActive()) return
                _state.value = _state.value.copy(
                    isLoading = false,
                    duration = readEffectiveDuration(),
                    error = null
                )
                saveCurrentEpisodeProgress(force = true)
                applyPendingInitialSeekOrSync()
            }

            override fun onProgress(positionMs: Long, durationMs: Long, playableDurationMs: Long) {
                if (!isTencentEngineActive()) return
                val duration = readEffectiveDuration()
                val position = clampToFixedTimeline(positionMs, duration)
                val playedProgress = if (duration > 0L) {
                    (position.toDouble() / duration.toDouble()).toFloat().coerceIn(0f, 1f)
                } else {
                    0f
                }
                val playableProgress = if (duration > 0L && playableDurationMs > 0L) {
                    (playableDurationMs.coerceIn(position, duration).toDouble() / duration.toDouble())
                        .toFloat()
                        .coerceIn(playedProgress, 1f)
                } else {
                    playedProgress
                }
                _state.value = _state.value.copy(
                    currentPosition = position,
                    duration = duration,
                    cacheProgress = playableProgress,
                    isLoading = false
                )
                updateSubtitleForPosition(position)
            }

            override fun onBuffering(isBuffering: Boolean) {
                if (!isTencentEngineActive()) return
                _state.value = _state.value.copy(isLoading = isBuffering)
                if (isBuffering) pauseBackgroundCacheForPlayback()
            }

            override fun onPlayingChanged(isPlaying: Boolean) {
                if (!isTencentEngineActive()) return
                _state.value = _state.value.copy(isPlaying = isPlaying)
                if (isPlaying) {
                    startPositionTracking()
                } else {
                    stopPositionTracking()
                    pauseBackgroundCacheForPlayback()
                }
            }

            override fun onEnded() {
                if (isTencentEngineActive()) handleTrackEnded()
            }

            override fun onError(message: String) {
                if (!isTencentEngineActive()) return
                if (!recoverCurrentTrackAfterPlaybackError(message)) {
                    _state.value = _state.value.copy(isLoading = false, error = message)
                }
            }

            override fun onSeekComplete() {
                if (isTencentEngineActive()) syncPositionFromPlayer(force = true, allowEnded = false)
            }
        })
    }

    private val exoPlayerDelegate = lazy(LazyThreadSafetyMode.NONE) {
        val player = ExoPlayer.Builder(appContext)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()
        // STANDARD-PLAYER-SEEK: all normal tracks use an exact media-time seek.
        player.setSeekParameters(SeekParameters.EXACT)
        player.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (isTencentEngineActive()) return
                        _state.value = _state.value.copy(isPlaying = isPlaying)
                        persistPlaybackSnapshot(force = true)
                        if (isPlaying) {
                            startPositionTracking()
                            resumeBackgroundCacheForCurrentTrack()
                        } else {
                            stopPositionTracking()
                            pauseBackgroundCacheForPlayback()
                        }
                        updateSubtitleForPosition(
                            playerPositionToDisplayPosition(player.currentPosition.coerceAtLeast(0L), readEffectiveDuration())
                        )
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (isTencentEngineActive()) return
                        when (playbackState) {
                            Player.STATE_BUFFERING -> {
                                _state.value = _state.value.copy(
                                    isLoading = true,
                                    duration = readEffectiveDuration()
                                )
                                pauseBackgroundCacheForPlayback()
                            }
                            Player.STATE_READY -> {
                                _state.value = _state.value.copy(
                                    isLoading = false,
                                    duration = readEffectiveDuration(),
                                    error = null
                                )
                                updateSubtitleForPosition(
                                    playerPositionToDisplayPosition(player.currentPosition.coerceAtLeast(0L), readEffectiveDuration())
                                )
                                saveCurrentEpisodeProgress(force = true)
                                persistPlaybackSnapshot(force = true)
                                resumeBackgroundCacheForCurrentTrack()
                            }
                            Player.STATE_ENDED -> handleTrackEnded(
                                rawPosition = player.currentPosition.coerceAtLeast(0L),
                                knownDuration = readEndedDuration(player.currentPosition.coerceAtLeast(0L))
                            )
                            Player.STATE_IDLE -> _state.value = _state.value.copy(isLoading = false)
                        }
                    }

                    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                        if (isTencentEngineActive()) return
                        val duration = readEffectiveDuration()
                        if (duration > 0L && duration != _state.value.duration) {
                            _state.value = _state.value.copy(duration = duration)
                            saveCurrentEpisodeProgress(force = true)
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        if (isTencentEngineActive()) return
                        val message = error.localizedMessage ?: "播放出错"
                        if (!recoverCurrentTrackAfterPlaybackError(message)) {
                            _state.value = _state.value.copy(
                                isLoading = false,
                                error = message
                            )
                        }
                    }

                    override fun onCues(cueGroup: CueGroup) {
                        if (isTencentEngineActive()) return
                        val subtitleText = cueGroup.cues
                            .mapNotNull { it.text?.toString()?.trim() }
                            .filter { it.isNotEmpty() }
                            .joinToString("\n")
                        if (!suppressNativeSubtitleCues && subtitleCues.isEmpty() && subtitleText.isNotBlank()) {
                            lastSubtitleText = subtitleText
                            _state.value = _state.value.copy(currentSubtitleText = subtitleText)
                        }
                    }
        })
        player
    }

    private val exoPlayer: ExoPlayer
        get() = exoPlayerDelegate.value

    init {
        restorePersistedPlaybackState()
    }

    private fun startPositionTracking() {
        positionJob?.cancel()
        positionJob = scope.launch {
            while (isActive) {
                if (shouldBlockNetworkResource(_state.value.currentUrl)) {
                    stopForVpnResource()
                    break
                }
                val rawPosition = activePositionMs()
                val duration = readEffectiveDuration()
                val safePosition = playerPositionToDisplayPosition(rawPosition, duration)
                _state.value = _state.value.copy(
                    currentPosition = safePosition,
                    duration = duration
                )
                if (!isTencentEngineActive() && duration > 0L) {
                    publishActualDiskCacheProgress()
                    ensureBackgroundCacheSafetyFloor(safePosition, duration)
                }
                updateSubtitleForPosition(safePosition)
                persistPlaybackSnapshot()
                saveCurrentEpisodeProgress()

                // 进度必须以固定总时长为上限。某些直链音频 seek 后 ExoPlayer 会继续上报超过总时长的 position，
                // 这里直接按固定时间轴收尾，避免进度条越跑越长、字幕时间轴被拖偏。
                if (duration > 0L && safePosition >= duration) {
                    handleTrackEnded(rawPosition = rawPosition, knownDuration = duration)
                    break
                }
                delay(500)
            }
        }
    }

    private fun stopPositionTracking() {
        positionJob?.cancel()
        positionJob = null
    }

    private fun media3PlayerOrNull(): ExoPlayer? =
        if (exoPlayerDelegate.isInitialized()) exoPlayerDelegate.value else null

    private fun rawPlayerDuration(): Long {
        val duration = if (isTencentEngineActive()) {
            tencentEngine.durationMs()
        } else {
            media3PlayerOrNull()?.duration ?: 0L
        }
        return if (duration != C.TIME_UNSET && duration > 0L) duration else 0L
    }

    private fun isTencentEngineActive(): Boolean = currentEngineType == PlayerEngineType.TENCENT

    private fun activePositionMs(): Long = if (isTencentEngineActive()) {
        tencentEngine.positionMs()
    } else {
        media3PlayerOrNull()?.currentPosition?.coerceAtLeast(0L)
            ?: _state.value.currentPosition.coerceAtLeast(0L)
    }

    private fun activeHasMedia(): Boolean = if (isTencentEngineActive()) {
        tencentEngine.hasMedia()
    } else {
        media3PlayerOrNull()?.mediaItemCount?.let { it > 0 } ?: false
    }

    private fun activeIsPlaying(): Boolean = if (isTencentEngineActive()) {
        tencentEngine.isPlaying()
    } else {
        media3PlayerOrNull()?.isPlaying ?: false
    }

    private fun activePause() {
        syncPositionFromPlayer(force = true, allowEnded = false)
        saveCurrentEpisodeProgress(force = true)
        if (isTencentEngineActive()) tencentEngine.pause() else exoPlayer.pause()
    }

    private fun activePlay() {
        if (shouldBlockNetworkResource(_state.value.currentUrl)) {
            stopForVpnResource()
            return
        }
        val statePosition = _state.value.currentPosition.coerceAtLeast(0L)
        val rawPosition = activePositionMs().coerceAtLeast(0L)
        // 部分播放器暂停后恢复会先从 0 发出一瞬间声音，再跳到原进度。
        // 恢复前先把播放器内部时间轴校准到 UI 保存的进度，再开始播放。
        if (activeHasMedia() && statePosition > 1_500L && rawPosition + 1_200L < statePosition) {
            activeSeekTo(statePosition)
        }
        if (isTencentEngineActive()) tencentEngine.play() else exoPlayer.play()
    }

    private fun activeSeekTo(positionMs: Long) {
        if (isTencentEngineActive()) tencentEngine.seekTo(positionMs) else exoPlayer.seekTo(positionMs)
    }

    private fun activeIsBuffering(): Boolean = if (isTencentEngineActive()) {
        tencentEngine.isBuffering()
    } else {
        media3PlayerOrNull()?.playbackState == Player.STATE_BUFFERING
    }

    private fun clampToFixedTimeline(positionMs: Long, durationMs: Long = _state.value.duration): Long {
        val safePosition = positionMs.coerceAtLeast(0L)
        return if (durationMs > 0L) safePosition.coerceIn(0L, durationMs) else safePosition
    }

    private fun playerPositionToDisplayPosition(rawPositionMs: Long, displayDurationMs: Long = readEffectiveDuration()): Long {
        return clampToFixedTimeline(rawPositionMs, displayDurationMs)
    }

    private fun displayPositionToPlayerSeekPosition(
        displayPositionMs: Long,
        displayDurationMs: Long = readEffectiveDuration()
    ): Long = clampToFixedTimeline(displayPositionMs, displayDurationMs)

    private fun readEffectiveDuration(): Long {
        val rawDuration = rawPlayerDuration()

        // 修正模式只修总时长，不参与 seek。进入修正模式后不能再次被同一个异常的
        // ExoPlayer duration 覆盖，否则界面会先显示错误时长、随后修正、再跳回错误值。
        if (durationFixMode != DurationFixMode.NONE && fixedDurationMs > 0L) {
            return fixedDurationMs
        }

        // 播放器一旦解析出真实时长就立即替换预读取时长；缓冲尚未开始或尚未解析完成时，
        // 先使用本地记录/MP3 头部预读取到的总时长，保证固定进度条不会延迟或消失。
        if (rawDuration > 0L) {
            provisionalDurationMs = 0L
            fixedDurationMs = rawDuration
            durationFixMode = DurationFixMode.NONE
            return rawDuration
        }
        if (provisionalDurationMs > 0L) return provisionalDurationMs

        // 远程 MP3 校验仍在进行且尚无任何可用时长时才保持等待。
        if (durationProbePending) return 0L

        // 只有还没有真正加载媒体项的恢复态，才允许使用持久化/StateFlow 中的 duration。
        // 播放新剧集时不能从 stateDuration 反向写回 fixedDurationMs，否则会复用上一次点击剧集的总时长。
        val stateDuration = if (!activeHasMedia()) {
            _state.value.duration.coerceAtLeast(0L)
        } else {
            0L
        }
        if (stateDuration > 0L) return stateDuration

        // 字幕结尾时间只作为“播放器完全拿不到时长”时的兜底，不再参与正常音频修正。
        val subtitleBasedDuration = subtitleBasedDurationMs()
        if (subtitleBasedDuration > 0L) {
            fixedDurationMs = subtitleBasedDuration
            durationFixMode = DurationFixMode.SUBTITLE_FALLBACK
            return subtitleBasedDuration
        }

        return 0L
    }

    private fun subtitleBasedDurationMs(): Long {
        return subtitleCues.lastOrNull()?.endMs
            ?.takeIf { it > 0L }
            ?.plus(1_500L)
            ?: 0L
    }

    private fun readEndedDuration(positionMs: Long): Long {
        val duration = readEffectiveDuration()
        return if (duration > 0L) duration else positionMs.coerceAtLeast(0L)
    }

    private fun handleTrackEnded(
        rawPosition: Long = activePositionMs(),
        knownDuration: Long = readEndedDuration(rawPosition)
    ) {
        if (handlingTrackEnded) return
        handlingTrackEnded = true
        seekSyncJob?.cancel()

        val safeDuration = knownDuration.coerceAtLeast(0L)
        val finalPosition = if (safeDuration > 0L) safeDuration else rawPosition.coerceAtLeast(0L)
        _state.value = _state.value.copy(
            isPlaying = false,
            isLoading = false,
            currentPosition = finalPosition,
            duration = safeDuration,
            currentSubtitleText = ""
        )
        lastSubtitleText = ""
        lastSubtitleCueIndex = -1
        persistPlaybackSnapshot(force = true)
        saveCurrentEpisodeProgress(force = true)

        var endedState = _state.value
        val episodeTimerRemaining = endedState.timerEpisodeRemaining
        if (episodeTimerRemaining > 0) {
            val nextRemaining = (episodeTimerRemaining - 1).coerceAtLeast(0)
            _state.value = _state.value.copy(
                timerEpisodeRemaining = nextRemaining,
                timerEpisodeTotal = if (nextRemaining > 0) endedState.timerEpisodeTotal else 0,
                timerMinutes = 0,
                timerRemainingMs = 0L
            )
            persistPlaybackSnapshot(force = true)
            if (nextRemaining <= 0) {
                if (safeDuration > 0L && activeHasMedia()) {
                    activeSeekTo(safeDuration)
                }
                activePause()
                handlingTrackEnded = false
                return
            }
            endedState = _state.value
        }

        val mode = endedState.repeatMode
        when {
            mode == RepeatMode.ONE -> {
                restartCurrentTrackFromBeginning(endedState)
            }
            endedState.playlist.isNotEmpty() && endedState.currentIndex < endedState.playlist.lastIndex -> {
                nextTrack()
            }
            mode == RepeatMode.ALL && endedState.playlist.isNotEmpty() -> {
                nextTrack()
            }
            else -> {
                if (safeDuration > 0L && activeHasMedia()) {
                    activeSeekTo(safeDuration)
                }
                activePause()
                handlingTrackEnded = false
            }
        }
    }

    private fun restartCurrentTrackFromBeginning(endedState: PlayerState) {
        _state.value = endedState.copy(
            isPlaying = false,
            isLoading = isTencentEngineActive(),
            currentPosition = 0L,
            currentSubtitleText = "",
            error = null
        )
        lastSubtitleText = ""
        lastSubtitleCueIndex = -1

        if (isTencentEngineActive()) {
            val currentUrl = endedState.currentUrl
            if (!currentUrl.isNullOrBlank()) {
                // TXVodPlayer cannot reliably resume after PLAY_EVT_PLAY_END. Re-prepare the
                // current URL so single-track repeat starts a fresh playback session.
                val repeatLoadSessionId = playbackLoadSessionCounter + 1L
                play(
                    url = currentUrl,
                    title = endedState.currentTitle,
                    coverUrl = endedState.currentCoverUrl,
                    subtitleUrl = endedState.playlist.getOrNull(endedState.currentIndex)?.subtitleUrl,
                    audioMimeType = endedState.playlist.getOrNull(endedState.currentIndex)?.mimeType,
                    autoPlay = true,
                    startPositionMs = 0L,
                    initialDurationMs = endedState.duration.coerceAtLeast(0L)
                )
                scope.launch {
                    delay(750L)
                    val current = _state.value
                    if (current.loadSessionId == repeatLoadSessionId &&
                        current.repeatMode == RepeatMode.ONE &&
                        current.currentUrl == currentUrl &&
                        !activeIsPlaying()
                    ) {
                        activePlay()
                    }
                }
                return
            }
        }

        activeSeekTo(0L)
        handlingTrackEnded = false
        activePlay()
        persistPlaybackSnapshot(force = true)
    }


    private fun buildPlaybackCacheKey(url: String): String =
        buildPlaybackCacheKey(_state.value.playlist.getOrNull(_state.value.currentIndex), url)

    private fun buildPlaybackCacheKey(track: TrackInfo?, url: String): String {
        val seriesId = track?.seriesId?.trim().orEmpty()
        if (seriesId.isNotEmpty()) {
            val dramaId = track?.dramaId?.trim().orEmpty().ifEmpty { "_" }
            // 参考成熟播放器的 customCacheKey 做法：同一集即使直链刷新/切 CDN，
            // 仍复用同一份磁盘缓存，而不是把签名 URL 当成新的媒体。
            return "mwfm:drama:$dramaId:series:$seriesId"
        }
        return url
    }

    private fun onPlaybackDataSourceOpened(dataSpec: DataSpec, resolvedLength: Long) {
        if (!backgroundCacheAwaitingPlaybackByte) return
        val cacheKey = backgroundCacheKey ?: return
        val current = _state.value
        if (current.loadSessionId != backgroundCacheTargetSessionId) return
        if ((dataSpec.key ?: dataSpec.uri.toString()) != cacheKey) return

        val targetMs = backgroundCacheStartPositionMs.coerceAtLeast(0L)
        // VBR MP3 seek 时 Media3 可能先打开文件头再跳到真实 seek 字节。
        // 非零 seek 不接受 position=0 的探测请求，等待后续真正的媒体请求。
        if (targetMs >= CACHE_NONZERO_SEEK_THRESHOLD_MS && dataSpec.position <= 0L) return

        backgroundCacheStartByte = dataSpec.position.coerceAtLeast(0L)
        backgroundCacheRangeLengthBytes = when {
            resolvedLength > 0L -> resolvedLength
            dataSpec.length > 0L -> dataSpec.length
            else -> C.LENGTH_UNSET.toLong()
        }
        backgroundCacheAwaitingPlaybackByte = false
        scope.launch {
            publishActualDiskCacheProgress()
            if (!activeIsBuffering()) resumeBackgroundCacheForCurrentTrack()
        }
    }

    private fun setBackgroundCacheTarget(
        url: String,
        cacheKey: String?,
        loadSessionId: Long,
        startPositionMs: Long
    ) {
        pauseBackgroundCacheForPlayback()
        val cacheableUrl = url.takeIf(::isBackgroundCacheableUrl)
        backgroundCacheTargetUrl = cacheableUrl
        backgroundCacheKey = cacheKey.takeIf { cacheableUrl != null && !it.isNullOrBlank() }
        backgroundCacheTargetSessionId = if (backgroundCacheKey != null) loadSessionId else 0L
        backgroundCacheStartPositionMs = startPositionMs.coerceAtLeast(0L)
        backgroundCacheStartByte = null
        backgroundCacheRangeLengthBytes = C.LENGTH_UNSET.toLong()
        backgroundCacheAwaitingPlaybackByte = backgroundCacheKey != null && !isTencentEngineActive()
        backgroundCacheCompleted = false
    }

    private fun isBackgroundCacheableUrl(url: String): Boolean {
        val value = url.trim().lowercase(Locale.ROOT)
        if (!value.startsWith("http://") && !value.startsWith("https://")) return false
        val path = value.substringBefore('?').substringBefore('#')
        return !path.endsWith(".m3u8") && !path.endsWith(".mpd")
    }

    private fun pauseBackgroundCacheForPlayback() {
        backgroundCacheWriter?.cancel()
        backgroundCacheWriter = null
        backgroundCacheJob?.cancel()
        backgroundCacheJob = null
    }

    private fun cancelDetailPreload() {
        detailPreloadWriter?.cancel()
        detailPreloadWriter = null
        detailPreloadJob?.cancel()
        detailPreloadJob = null
    }

    private fun resolveBackgroundCacheRangeLength(cacheKey: String, startByte: Long): Long {
        val knownRange = backgroundCacheRangeLengthBytes.takeIf { it > 0L } ?: C.LENGTH_UNSET.toLong()
        val contentLength = runCatching {
            ContentMetadata.getContentLength(
                AudioPlaybackCache.get(appContext).getContentMetadata(cacheKey)
            )
        }.getOrDefault(C.LENGTH_UNSET.toLong())
        val metadataRange = if (contentLength > startByte) contentLength - startByte else C.LENGTH_UNSET.toLong()
        val resolvedRange = when {
            knownRange > 0L && metadataRange > 0L -> maxOf(knownRange, metadataRange)
            knownRange > 0L -> knownRange
            metadataRange > 0L -> metadataRange
            else -> C.LENGTH_UNSET.toLong()
        }
        if (resolvedRange > 0L) backgroundCacheRangeLengthBytes = resolvedRange
        return resolvedRange
    }

    /**
     * 只读取 SimpleCache 当前真实存在的连续缓存区间。
     * 除了用于 UI 的时间比例，还保留真实字节首尾；靠近缓存末端时的兜底续缓存
     * 必须从真实 endByteExclusive 继续，不能再用播放时间反推字节。
     */
    private fun currentActualDiskCacheSegment(durationMs: Long): RetainedDiskCacheSegment? {
        if (isTencentEngineActive() || durationMs <= 0L) return null
        val cacheKey = backgroundCacheKey ?: return null
        val startByte = backgroundCacheStartByte ?: return null
        val startPositionMs = backgroundCacheStartPositionMs.coerceIn(0L, durationMs)
        val startFraction = (startPositionMs.toDouble() / durationMs.toDouble())
            .toFloat()
            .coerceIn(0f, 1f)
        val rangeLength = resolveBackgroundCacheRangeLength(cacheKey, startByte)
        if (rangeLength <= 0L) return null

        val contiguousCachedBytes = runCatching {
            AudioPlaybackCache.get(appContext).getCachedLength(cacheKey, startByte, rangeLength)
        }.getOrDefault(0L).let { cachedLength ->
            if (cachedLength > 0L) cachedLength.coerceAtMost(rangeLength) else 0L
        }
        if (contiguousCachedBytes <= 0L) return null

        val cachedTailFraction = (contiguousCachedBytes.toDouble() / rangeLength.toDouble())
            .toFloat()
            .coerceIn(0f, 1f)
        val frontier = (startFraction + cachedTailFraction * (1f - startFraction))
            .coerceIn(startFraction, 1f)
        if (frontier <= startFraction + CACHE_RANGE_MIN_VISIBLE_FRACTION) return null
        return RetainedDiskCacheSegment(
            startFraction = startFraction,
            endFraction = frontier,
            startByte = startByte,
            endByteExclusive = startByte + contiguousCachedBytes
        )
    }

    private fun retainedRangesFor(cacheKey: String?): List<PlaybackCacheRange> {
        if (cacheKey.isNullOrBlank()) return emptyList()
        return retainedCacheRangesByKey[cacheKey]?.toList().orEmpty()
    }

    private fun isFractionAlreadyCached(cacheKey: String?, fraction: Float): Boolean {
        if (cacheKey.isNullOrBlank()) return false
        val value = fraction.coerceIn(0f, 1f)
        return retainedCacheRangesByKey[cacheKey].orEmpty().any { range ->
            value + CACHE_RANGE_SEEK_TOLERANCE >= range.startFraction &&
                value <= range.endFraction + CACHE_RANGE_SEEK_TOLERANCE
        }
    }

    private fun retainActualDiskCacheSegment(cacheKey: String, segment: RetainedDiskCacheSegment) {
        if (segment.endByteExclusive <= segment.startByte) return
        val segments = retainedDiskCacheSegmentsByKey.getOrPut(cacheKey) { mutableListOf() }
        segments += segment
        segments.sortBy { it.startByte }

        val merged = ArrayList<RetainedDiskCacheSegment>(segments.size)
        for (item in segments) {
            val last = merged.lastOrNull()
            if (last == null || item.startByte > last.endByteExclusive) {
                merged += item
            } else {
                merged[merged.lastIndex] = RetainedDiskCacheSegment(
                    startFraction = minOf(last.startFraction, item.startFraction),
                    endFraction = maxOf(last.endFraction, item.endFraction),
                    startByte = minOf(last.startByte, item.startByte),
                    endByteExclusive = maxOf(last.endByteExclusive, item.endByteExclusive)
                )
            }
        }
        segments.clear()
        segments.addAll(merged)

        while (retainedDiskCacheSegmentsByKey.size > MAX_RETAINED_CACHE_RANGE_KEYS) {
            val oldest = retainedDiskCacheSegmentsByKey.entries.firstOrNull()?.key ?: break
            retainedDiskCacheSegmentsByKey.remove(oldest)
        }
    }

    private fun retainActualCacheRange(cacheKey: String, actualRange: PlaybackCacheRange) {
        val safeStart = actualRange.startFraction.coerceIn(0f, 1f)
        val safeEnd = actualRange.endFraction.coerceIn(safeStart, 1f)
        if (safeEnd <= safeStart + CACHE_RANGE_MIN_VISIBLE_FRACTION) return

        val ranges = retainedCacheRangesByKey.getOrPut(cacheKey) { mutableListOf() }
        ranges += PlaybackCacheRange(safeStart, safeEnd)
        ranges.sortBy { it.startFraction }

        val merged = ArrayList<PlaybackCacheRange>(ranges.size)
        for (range in ranges) {
            val last = merged.lastOrNull()
            if (last == null || range.startFraction > last.endFraction + CACHE_RANGE_MERGE_TOLERANCE) {
                merged += range
            } else {
                merged[merged.lastIndex] = PlaybackCacheRange(
                    startFraction = minOf(last.startFraction, range.startFraction),
                    endFraction = maxOf(last.endFraction, range.endFraction)
                )
            }
        }
        ranges.clear()
        ranges.addAll(merged)

        while (retainedCacheRangesByKey.size > MAX_RETAINED_CACHE_RANGE_KEYS) {
            val oldest = retainedCacheRangesByKey.entries.firstOrNull()?.key ?: break
            retainedCacheRangesByKey.remove(oldest)
        }
    }

    private fun publishActualDiskCacheProgress() {
        val latest = _state.value
        val durationMs = latest.duration.coerceAtLeast(0L)
        val cacheKey = backgroundCacheKey
        if (durationMs <= 0L || cacheKey.isNullOrBlank()) return

        currentActualDiskCacheSegment(durationMs)?.let { segment ->
            retainActualDiskCacheSegment(cacheKey, segment)
            retainActualCacheRange(
                cacheKey,
                PlaybackCacheRange(segment.startFraction, segment.endFraction)
            )
        }
        val retained = retainedRangesFor(cacheKey)
        if (retained != latest.cacheRanges) {
            _state.value = latest.copy(cacheRanges = retained)
        }
    }

    /**
     * 缓存安全兜底：播放头距离当前已缓存段末端不足阈值时，必须从该段真实字节末端继续缓存。
     * seek 到缓存段内部不会重置已缓存显示；只有接近缓存边界才重新唤醒后台缓存。
     */
    private fun ensureBackgroundCacheSafetyFloor(positionMs: Long, durationMs: Long) {
        if (isTencentEngineActive() || durationMs <= 0L) return
        val cacheKey = backgroundCacheKey ?: return
        val url = backgroundCacheTargetUrl ?: return
        val latest = _state.value
        if (latest.currentUrl != url || latest.loadSessionId != backgroundCacheTargetSessionId) return
        if (latest.isLoading || !latest.isPlaying || activeIsBuffering()) return
        if (backgroundCacheJob?.isActive == true || backgroundCacheWriter != null) return

        val currentFraction = (positionMs.coerceIn(0L, durationMs).toDouble() / durationMs.toDouble())
            .toFloat()
            .coerceIn(0f, 1f)
        val segment = retainedDiskCacheSegmentsByKey[cacheKey].orEmpty()
            .firstOrNull { item ->
                currentFraction + CACHE_RANGE_SEEK_TOLERANCE >= item.startFraction &&
                    currentFraction <= item.endFraction + CACHE_RANGE_SEEK_TOLERANCE
            } ?: return
        if (segment.endFraction >= 1f - CACHE_RANGE_MIN_VISIBLE_FRACTION) return

        val remainingCachedMs = ((segment.endFraction - currentFraction).coerceAtLeast(0f) * durationMs.toDouble())
            .toLong()
        if (remainingCachedMs > BACKGROUND_CACHE_REFILL_GUARD_MS) return

        // 从已经落盘区间的真实字节末端继续，而不是从当前播放时间重新估算字节。
        backgroundCacheStartPositionMs = (segment.endFraction.toDouble() * durationMs.toDouble())
            .toLong()
            .coerceIn(positionMs.coerceAtLeast(0L), durationMs)
        backgroundCacheStartByte = segment.endByteExclusive
        backgroundCacheRangeLengthBytes = C.LENGTH_UNSET.toLong()
        backgroundCacheAwaitingPlaybackByte = false
        backgroundCacheCompleted = false
        resumeBackgroundCacheForCurrentTrack()
    }

    private fun resumeBackgroundCacheForCurrentTrack() {
        // 腾讯播放器的可播放进度由 SDK 自己上报；Media3 才能拿到真实 seek 后的 DataSpec 字节落点。
        if (isTencentEngineActive()) return
        val url = backgroundCacheTargetUrl ?: return
        val cacheKey = backgroundCacheKey ?: return
        val sessionId = backgroundCacheTargetSessionId
        val current = _state.value
        if (backgroundCacheCompleted || backgroundCacheJob?.isActive == true) return
        if (current.loadSessionId != sessionId || current.currentUrl != url || current.isLoading || !current.isPlaying) return

        refreshMediaRequestHeaders()
        backgroundCacheJob = scope.launch {
            var activeWriter: CacheWriter? = null
            try {
                // 参考整曲预热项目：先让真实播放建立安全缓冲，再用剩余带宽补磁盘缓存。
                delay(BACKGROUND_CACHE_START_DELAY_MS)
                var waitedMs = 0L
                while (isActive && waitedMs <= BACKGROUND_CACHE_HEADROOM_MAX_WAIT_MS) {
                    val latest = _state.value
                    if (latest.loadSessionId != sessionId || latest.currentUrl != url ||
                        latest.isLoading || !latest.isPlaying
                    ) {
                        return@launch
                    }
                    val durationMs = latest.duration.coerceAtLeast(0L)
                    if (durationMs <= 0L) {
                        delay(BACKGROUND_CACHE_HEADROOM_POLL_MS)
                        waitedMs += BACKGROUND_CACHE_HEADROOM_POLL_MS
                        continue
                    }
                    val player = media3PlayerOrNull() ?: return@launch
                    val positionMs = player.currentPosition.coerceAtLeast(0L)
                    val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
                    val requiredHeadroomMs = minOf(BACKGROUND_CACHE_MIN_HEADROOM_MS, remainingMs)
                    val bufferedAheadMs = (player.bufferedPosition - positionMs).coerceAtLeast(0L)
                    val hasExactByteAnchor = backgroundCacheStartByte != null && !backgroundCacheAwaitingPlaybackByte
                    if (hasExactByteAnchor && bufferedAheadMs >= requiredHeadroomMs) break
                    delay(BACKGROUND_CACHE_HEADROOM_POLL_MS)
                    waitedMs += BACKGROUND_CACHE_HEADROOM_POLL_MS
                }

                val latestBeforeStart = _state.value
                if (latestBeforeStart.loadSessionId != sessionId || latestBeforeStart.currentUrl != url ||
                    latestBeforeStart.isLoading || !latestBeforeStart.isPlaying
                ) {
                    return@launch
                }
                val durationMs = latestBeforeStart.duration.coerceAtLeast(0L)
                if (durationMs <= 0L) return@launch
                val startPositionMs = backgroundCacheStartPositionMs.coerceIn(0L, durationMs)
                val startFraction = (startPositionMs.toDouble() / durationMs.toDouble()).toFloat().coerceIn(0f, 1f)
                if (startFraction >= 1f) {
                    backgroundCacheCompleted = true
                    publishActualDiskCacheProgress()
                    return@launch
                }

                // CacheWriter 只负责填同一个 SimpleCache；进度不采用它自己的累计值，
                // 而是在回调时重新查询 SimpleCache 的实际连续缓存区间。
                val startByte = backgroundCacheStartByte ?: return@launch
                publishActualDiskCacheProgress()

                val writer = CacheWriter(
                    backgroundCacheDataSourceFactory.createDataSourceForDownloading(),
                    DataSpec.Builder()
                        .setUri(url)
                        .setKey(cacheKey)
                        .setPosition(startByte)
                        .setFlags(DataSpec.FLAG_ALLOW_CACHE_FRAGMENTATION)
                        .build(),
                    null
                ) { requestLength, _, _ ->
                    if (requestLength > 0L) {
                        backgroundCacheRangeLengthBytes = requestLength
                    }
                    scope.launch {
                        val latest = _state.value
                        if (latest.loadSessionId == sessionId && latest.currentUrl == url) {
                            publishActualDiskCacheProgress()
                        }
                    }
                }
                activeWriter = writer
                backgroundCacheWriter = writer
                withContext(Dispatchers.IO) { writer.cache() }
                backgroundCacheCompleted = true
                publishActualDiskCacheProgress()
            } catch (_: InterruptedIOException) {
                // 播放重新 BUFFERING 或用户再次 seek 时立即让路；READY 后 CacheWriter 会跳过已缓存分片继续补。
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // 预热失败不影响真实播放；播放器仍通过同一 CacheDataSource 边播边落盘。
            } finally {
                if (backgroundCacheWriter === activeWriter) backgroundCacheWriter = null
            }
        }
    }

    private fun refreshMediaRequestHeaders() {
        httpDataSourceFactory.setDefaultRequestProperties(buildMediaRequestHeaders())
    }

    private fun buildMediaRequestHeaders(): Map<String, String> {
        val headers = linkedMapOf<String, String>()
        headers["X-App-Version-Code"] = BuildConfig.VERSION_CODE.toString()
        headers["X-App-Build-Type"] = BuildConfig.BUILD_TYPE
        AuthInterceptor.token
            ?.takeIf { it.isNotBlank() }
            ?.let { headers["Authorization"] = "Bearer $it" }
        CloudAccountStore.userToken
            ?.takeIf { it.isNotBlank() }
            ?.let { headers["X-User-Token"] = it }
        AppControlStore.resourceToken
            ?.takeIf { it.isNotBlank() }
            ?.let { headers["X-Resource-Token"] = it }
        NetworkEnvironment.securityHeaders(appContext).forEach { (key, value) -> headers[key] = value }
        return headers
    }

    private fun shouldBlockNetworkResource(url: String?): Boolean {
        val passwordBlocked = AppControlStore.blocksRemoteResources()
        val environmentBlocked = NetworkEnvironment.isRestrictedEnvironment(appContext)
        if (!passwordBlocked && !environmentBlocked) return false
        val value = url?.trim().orEmpty()
        if (value.isBlank() || value.startsWith("remote://")) return true
        val lower = value.lowercase(Locale.ROOT)
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    private fun stopForVpnResource() {
        val message = if (AppControlStore.blocksRemoteResources()) "请先完成资源访问验证" else "网络不可用，请检查网络后重试"
        stopForUnresolvedTrack(message)
    }

    fun play(
        url: String,
        title: String = "",
        coverUrl: String? = null,
        subtitleUrl: String? = null,
        audioMimeType: String? = null,
        autoPlay: Boolean = true,
        startPositionMs: Long = 0L,
        initialDurationMs: Long = 0L,
        loadSessionId: Long = 0L
    ) {
        val normalizedSubtitleUrl = normalizeUrl(subtitleUrl)
        if (shouldBlockNetworkResource(url) || shouldBlockNetworkResource(normalizedSubtitleUrl)) {
            stopForVpnResource()
            return
        }
        val stateBeforePlay = _state.value
        val speed = stateBeforePlay.playbackSpeed
        val savedSubtitleOffset = stateBeforePlay.playlist
            .getOrNull(stateBeforePlay.currentIndex)
            ?.let(::readSavedSubtitleOffset)
            ?: 0L
        val safeStartPosition = startPositionMs.coerceAtLeast(0L)
        val safeInitialDuration = initialDurationMs.coerceAtLeast(0L)
        val activeLoadSessionId = if (loadSessionId > 0L) {
            playbackLoadSessionCounter = maxOf(playbackLoadSessionCounter, loadSessionId)
            loadSessionId
        } else {
            ++playbackLoadSessionCounter
        }
        val playbackCacheKey = if (isBackgroundCacheableUrl(url)) buildPlaybackCacheKey(url) else null

        // 每次切集（即使播放列表只有一集、URL 和索引完全相同）都创建新的加载会话，
        // 播放页据此重新显示统一加载层，避免沿用上一轮已完成的控件状态。
        cancelDetailPreload()
        stopPositionTracking()
        seekSyncJob?.cancel()
        durationProbeJob?.cancel()
        setBackgroundCacheTarget(
            url = url,
            cacheKey = playbackCacheKey,
            loadSessionId = activeLoadSessionId,
            startPositionMs = safeStartPosition
        )
        currentAutoPlayRequested = autoPlay
        if (isTencentEngineActive()) {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        } else {
            tencentEngine.stop(clearMedia = true)
        }
        fixedDurationMs = 0L
        provisionalDurationMs = safeInitialDuration
        durationFixMode = DurationFixMode.NONE
        durationProbePending = false
        pendingInitialSeekPositionMs = null
        handlingTrackEnded = false
        subtitleRefreshJob?.cancel()
        subtitleRefreshJob = null
        subtitleJob?.cancel()
        subtitleCues = emptyList()
        lastSubtitleText = ""
        lastSubtitleCueIndex = -1
        suppressNativeSubtitleCues = false
        _state.value = _state.value.copy(
            currentTitle = title,
            currentUrl = url,
            currentCoverUrl = coverUrl,
            cacheProgress = if (safeInitialDuration > 0L && isTencentEngineActive()) {
                (safeStartPosition.toDouble() / safeInitialDuration.toDouble()).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            },
            cacheRanges = retainedRangesFor(playbackCacheKey),
            hasSubtitle = normalizedSubtitleUrl != null,
            isSubtitleLoading = normalizedSubtitleUrl != null,
            subtitleError = null,
            currentSubtitleText = "",
            subtitleOffsetMs = savedSubtitleOffset,
            playbackSpeed = speed,
            currentPosition = if (safeInitialDuration > 0L) {
                safeStartPosition.coerceIn(0L, safeInitialDuration)
            } else {
                safeStartPosition
            },
            duration = safeInitialDuration,
            isLoading = true,
            error = null,
            loadSessionId = activeLoadSessionId
        )

        if (normalizedSubtitleUrl != null) {
            loadSubtitleTimeline(normalizedSubtitleUrl)
        }

        pendingRestoredPrepare = false
        if (isTencentEngineActive()) {
            val started = tencentEngine.prepare(
                url = url,
                headers = buildMediaRequestHeaders(),
                autoPlay = autoPlay,
                startPositionMs = safeStartPosition,
                speed = speed
            )
            if (!started) _state.value = _state.value.copy(isLoading = false)
        } else {
            refreshMediaRequestHeaders()
            val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(url))
            playbackCacheKey?.let { mediaItemBuilder.setCustomCacheKey(it) }
            resolveAudioMimeType(audioMimeType, url)?.let { mediaItemBuilder.setMimeType(it) }

            // 只把 Media3 原生明确支持的字幕格式交给 ExoPlayer。LRC 或无扩展名字幕由下面的手动解析器处理。
            if (normalizedSubtitleUrl != null && isMedia3SubtitleUrl(normalizedSubtitleUrl)) {
                val subtitleConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(normalizedSubtitleUrl))
                    .setMimeType(guessSubtitleMimeType(normalizedSubtitleUrl))
                    .setLanguage("zh")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                mediaItemBuilder.setSubtitleConfigurations(listOf(subtitleConfig))
            }
            val mediaItem = mediaItemBuilder.build()
            if (safeStartPosition > 0L) {
                exoPlayer.setMediaItem(mediaItem, safeStartPosition)
                pendingInitialSeekPositionMs = null
            } else {
                exoPlayer.setMediaItem(mediaItem)
            }
            exoPlayer.setPlaybackSpeed(speed)

            fun beginMedia3Buffering() {
                val current = _state.value
                if (current.loadSessionId != activeLoadSessionId || current.currentUrl != url) return
                // 首包速度取决于真实媒体请求。时长探测和整文件预取都不能排在 prepare() 前面。
                exoPlayer.prepare()
                if (autoPlay) exoPlayer.play() else exoPlayer.pause()
                startDurationProbeIfNeeded(url, audioMimeType, activeLoadSessionId)
            }
            beginMedia3Buffering()
        }
        persistPlaybackSnapshot(force = true)
    }

    private fun startDurationProbeIfNeeded(url: String, explicitMimeType: String?, loadSessionId: Long) {
        if (!shouldProbeRemoteMp3Duration(url, explicitMimeType)) return
        durationProbePending = true
        durationProbeJob = scope.launch {
            // 首次缓冲期间只让播放器占用网络连接；额外的 Range 探测会争抢首包带宽。
            // 播放器进入 READY 后仍拿不到时长，才启动独立的异常文件修复探测。
            var waitCount = 0
            while (activeIsBuffering() && waitCount < 20) {
                delay(1_000L)
                if (_state.value.currentUrl != url || _state.value.loadSessionId != loadSessionId) return@launch
                waitCount++
            }
            if (_state.value.currentUrl != url || _state.value.loadSessionId != loadSessionId) return@launch

            if (activeIsBuffering()) {
                durationProbePending = false
                return@launch
            }

            val rawBeforeProbe = rawPlayerDuration()
            val stateBeforeProbe = _state.value.duration.coerceAtLeast(0L)
            val subtitleDuration = subtitleBasedDurationMs()
            val playerDurationLooksBad = rawBeforeProbe <= 0L ||
                    (subtitleDuration > 0L && isDurationClearlyOverReported(rawBeforeProbe, subtitleDuration))
            // probe pending 期间 StateFlow 会故意把 duration 留为 0，这不代表媒体有问题。
            val stateDurationLooksBad = stateBeforeProbe > 0L &&
                    subtitleDuration > 0L &&
                    isDurationClearlyOverReported(stateBeforeProbe, subtitleDuration)
            val needsDurationCorrection = playerDurationLooksBad || stateDurationLooksBad
            if (!needsDurationCorrection) {
                finishDurationProbeWithoutCorrection(url, loadSessionId)
                return@launch
            }

            // Subtitles are a safe temporary duration fallback, but never a seek map. IndexSeeker
            // will replace this with the exact frame-counted duration when it reaches end of input.
            if (subtitleDuration > 0L) {
                fixedDurationMs = subtitleDuration
                durationFixMode = DurationFixMode.SUBTITLE_FALLBACK
                durationProbePending = false
                val rawPosition = activePositionMs()
                val safePosition = rawPosition.coerceIn(0L, subtitleDuration)
                _state.value = _state.value.copy(
                    currentPosition = safePosition,
                    duration = subtitleDuration,
                    isLoading = activeIsBuffering(),
                    error = null
                )
                updateSubtitleForPosition(safePosition)
                applyPendingInitialSeekOrSync()
                return@launch
            }

            val probe = withContext(Dispatchers.IO) { probeRemoteMp3Duration(url) }
            if (probe == null || _state.value.currentUrl != url || _state.value.loadSessionId != loadSessionId) {
                finishDurationProbeWithoutCorrection(url, loadSessionId)
                return@launch
            }
            val probedDuration = probe.durationMs

            val rawDuration = rawPlayerDuration()
            val currentDuration = _state.value.duration.coerceAtLeast(0L)
            val shouldApply = needsDurationCorrection && (
                    rawDuration <= 0L ||
                    isDurationClearlyOverReported(rawDuration, probedDuration) ||
                    (currentDuration > 0L && isDurationClearlyOverReported(currentDuration, probedDuration))
                )

            if (!shouldApply) {
                finishDurationProbeWithoutCorrection(url, loadSessionId)
                return@launch
            }

            val rawPosition = activePositionMs()
            fixedDurationMs = probedDuration
            durationFixMode = DurationFixMode.MP3_PROBE
            durationProbePending = false
            val safePosition = playerPositionToDisplayPosition(rawPosition, probedDuration)
            _state.value = _state.value.copy(
                currentPosition = safePosition,
                duration = probedDuration,
                isLoading = activeIsBuffering(),
                error = null
            )
            updateSubtitleForPosition(safePosition)
            persistPlaybackSnapshot(force = true)
            applyPendingInitialSeekOrSync()
        }
    }

    private fun finishDurationProbeWithoutCorrection(url: String, loadSessionId: Long) {
        if (_state.value.currentUrl != url || _state.value.loadSessionId != loadSessionId) return
        durationProbePending = false
        val duration = readEffectiveDuration()
        val position = playerPositionToDisplayPosition(activePositionMs(), duration)
        _state.value = _state.value.copy(
            currentPosition = position,
            duration = duration,
            isLoading = activeIsBuffering(),
            error = null
        )
        updateSubtitleForPosition(position)
        applyPendingInitialSeekOrSync()
    }

    private fun applyPendingInitialSeekOrSync() {
        val pendingSeek = pendingInitialSeekPositionMs
        pendingInitialSeekPositionMs = null
        if (pendingSeek != null && activeHasMedia()) {
            seekTo(pendingSeek)
        } else {
            syncPositionFromPlayer(force = true, allowEnded = false)
        }
    }

    private fun shouldProbeRemoteMp3Duration(url: String, explicitMimeType: String?): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) return false
        val mime = explicitMimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        if (mime == "audio/mpeg" || mime == "audio/mp3") return true
        val cleanUrl = trimmed.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
        return cleanUrl.endsWith(".mp3")
    }

    private fun isDurationClearlyOverReported(candidate: Long, corrected: Long): Boolean {
        if (candidate <= 0L || corrected <= 0L) return false
        return candidate > corrected + 30_000L && candidate > corrected * 3L / 2L
    }

    private suspend fun probeRemoteMp3Duration(url: String): Mp3DurationProbe? = coroutineScope {
        try {
            val contentLength = fetchRemoteContentLength(url)
                ?.takeIf { it in 1L..600L * 1024L * 1024L }
                ?: return@coroutineScope null
            // 首段保留 1 MiB，避免大 ID3 标签把首个有效 MP3 帧挤出探测范围。
            val firstChunkSize = 1024 * 1024
            val firstChunk = fetchRemoteRange(url, 0L, (firstChunkSize - 1).toLong(), firstChunkSize)
                ?: return@coroutineScope null
            val id3Size = readId3TagSize(firstChunk).coerceIn(0, firstChunk.size)
            val firstStats = parseMp3ProbeStats(firstChunk, id3Size) ?: return@coroutineScope null
            val audioBytes = (contentLength - id3Size - 128L).coerceAtLeast(1L)
            val samples = mutableListOf(firstStats)

            // 这些样本只估算“异常文件的总时长”，绝不用于 seek。播放落点始终由
            // Media3 IndexSeeker 对真实 MP3 帧计数后确定。
            val sampleChunkSize = 256 * 1024
            // Nine distributed samples are enough to correct strongly variable MP3 bitrates while
            // avoiding the previous 33-range burst that delayed the first visible duration.
            val sampleCount = 9
            val maxStart = (contentLength - 128L - sampleChunkSize).coerceAtLeast(id3Size.toLong())
            val span = (maxStart - id3Size).coerceAtLeast(0L)
            val starts = (1 until sampleCount).map { index ->
                val start = id3Size + (span * index / (sampleCount - 1))
                start
            }.distinct()
            val requestGate = Semaphore(4)
            val additionalSamples = starts.map { start ->
                async(Dispatchers.IO) {
                    requestGate.withPermit {
                        val bytes = fetchRemoteRange(
                            url,
                            start,
                            start + sampleChunkSize - 1L,
                            sampleChunkSize
                        ) ?: return@withPermit null
                        parseMp3ProbeStats(bytes, 0)
                    }
                }
            }.awaitAll().filterNotNull()
            samples.addAll(additionalSamples)

            val sampledDuration = samples.sumOf { it.durationSeconds }
            val sampledBytes = samples.sumOf { it.mediaBytes }
            if (sampledDuration <= 0.0 || sampledBytes <= 0L) return@coroutineScope null
            val averageBitRate = sampledBytes * 8.0 / sampledDuration
            if (averageBitRate <= 0.0) return@coroutineScope null
            val estimatedSeconds = audioBytes * 8.0 / averageBitRate
            val estimatedMs = (estimatedSeconds * 1000.0).toLong()
            if (estimatedMs !in 30_000L..12L * 60L * 60L * 1000L) return@coroutineScope null
            Mp3DurationProbe(durationMs = estimatedMs)
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchRemoteContentLength(url: String): Long? {
        runCatching {
            val request = mediaRequestBuilder(url).head().build()
            RetrofitClient.okHttpClient.newCall(request).execute().use { response ->
                response.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L }?.let { return it }
                response.header("Content-Range")?.let { parseContentRangeTotal(it)?.let { total -> return total } }
            }
        }
        return runCatching {
            val request = mediaRequestBuilder(url)
                .header("Range", "bytes=0-0")
                .get()
                .build()
            RetrofitClient.okHttpClient.newCall(request).execute().use { response ->
                response.header("Content-Range")?.let { parseContentRangeTotal(it)?.let { total -> return total } }
                response.header("Content-Length")?.toLongOrNull()?.takeIf { it > 1L }
            }
        }.getOrNull()
    }

    private fun fetchRemoteRange(url: String, start: Long, end: Long, maxBytes: Int): ByteArray? {
        if (start < 0L || end < start || maxBytes <= 0) return null
        return runCatching {
            val request = mediaRequestBuilder(url)
                .header("Range", "bytes=$start-$end")
                .get()
                .build()
            RetrofitClient.okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body ?: return@use null
                readLimitedBytes(body.byteStream(), maxBytes)
            }
        }.getOrNull()
    }

    private fun mediaRequestBuilder(url: String): Request.Builder {
        val builder = Request.Builder().url(url)
        buildMediaRequestHeaders().forEach { (name, value) -> builder.header(name, value) }
        return builder
    }

    private fun readLimitedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream(maxBytes.coerceAtMost(32 * 1024))
        val buffer = ByteArray(16 * 1024)
        var remaining = maxBytes
        while (remaining > 0) {
            val read = input.read(buffer, 0, buffer.size.coerceAtMost(remaining))
            if (read <= 0) break
            output.write(buffer, 0, read)
            remaining -= read
        }
        return output.toByteArray()
    }

    private fun parseContentRangeTotal(value: String): Long? {
        return value.substringAfter('/', missingDelimiterValue = "").trim().toLongOrNull()?.takeIf { it > 0L }
    }

    private fun readId3TagSize(bytes: ByteArray): Int {
        if (bytes.size < 10) return 0
        if (bytes[0] != 'I'.code.toByte() || bytes[1] != 'D'.code.toByte() || bytes[2] != '3'.code.toByte()) return 0
        val b6 = bytes[6].toInt() and 0x7F
        val b7 = bytes[7].toInt() and 0x7F
        val b8 = bytes[8].toInt() and 0x7F
        val b9 = bytes[9].toInt() and 0x7F
        val payloadSize = (b6 shl 21) or (b7 shl 14) or (b8 shl 7) or b9
        return (payloadSize + 10).coerceAtLeast(0)
    }

    private fun parseMp3ProbeStats(bytes: ByteArray, preferredStart: Int): Mp3ProbeStats? {
        val start = findFirstMp3FrameOffset(bytes, preferredStart.coerceIn(0, bytes.size))
        if (start < 0) return null
        var offset = start
        var frameCount = 0
        var mediaBytes = 0L
        var durationSeconds = 0.0
        while (offset + 4 <= bytes.size) {
            val header = parseMp3FrameHeader(bytes, offset) ?: break
            if (offset + header.frameSize > bytes.size) break
            frameCount++
            mediaBytes += header.frameSize.toLong()
            durationSeconds += header.samplesPerFrame.toDouble() / header.sampleRate.toDouble()
            offset += header.frameSize
        }
        return Mp3ProbeStats(mediaBytes, durationSeconds, frameCount)
            .takeIf { it.frameCount >= 8 && it.durationSeconds > 0.0 && it.mediaBytes > 0L }
    }

    private fun findFirstMp3FrameOffset(bytes: ByteArray, preferredStart: Int): Int {
        val from = preferredStart.coerceIn(0, bytes.size)
        val to = (from + 16 * 1024).coerceAtMost(bytes.size - 8)
        if (to < from) return -1
        for (offset in from..to) {
            val header = parseMp3FrameHeader(bytes, offset) ?: continue
            val nextOffset = offset + header.frameSize
            if (nextOffset + 4 <= bytes.size && parseMp3FrameHeader(bytes, nextOffset) != null) {
                return offset
            }
        }
        return -1
    }

    private fun parseMp3FrameHeader(bytes: ByteArray, offset: Int): Mp3FrameHeader? {
        if (offset + 4 > bytes.size) return null
        val b0 = bytes[offset].toInt() and 0xFF
        val b1 = bytes[offset + 1].toInt() and 0xFF
        val b2 = bytes[offset + 2].toInt() and 0xFF
        if (b0 != 0xFF || (b1 and 0xE0) != 0xE0) return null

        val versionBits = (b1 shr 3) and 0x03
        val layerBits = (b1 shr 1) and 0x03
        val bitRateIndex = (b2 shr 4) and 0x0F
        val sampleRateIndex = (b2 shr 2) and 0x03
        val padding = (b2 shr 1) and 0x01
        if (versionBits == 0x01 || layerBits == 0 || bitRateIndex == 0 || bitRateIndex == 0x0F || sampleRateIndex == 0x03) return null

        val version = when (versionBits) {
            0x03 -> 1
            0x02 -> 2
            else -> 25
        }
        val layer = 4 - layerBits
        val bitRate = mp3BitRate(version, layer, bitRateIndex) ?: return null
        var sampleRate = when (sampleRateIndex) {
            0 -> 44_100
            1 -> 48_000
            2 -> 32_000
            else -> return null
        }
        if (version == 2) sampleRate /= 2
        if (version == 25) sampleRate /= 4

        val samplesPerFrame = when {
            layer == 1 -> 384
            layer == 3 && version != 1 -> 576
            else -> 1152
        }
        val frameSize = when {
            layer == 1 -> ((12 * bitRate / sampleRate) + padding) * 4
            layer == 3 && version != 1 -> (72 * bitRate / sampleRate) + padding
            else -> (144 * bitRate / sampleRate) + padding
        }
        if (frameSize <= 4 || sampleRate <= 0) return null
        return Mp3FrameHeader(bitRate, sampleRate, frameSize, samplesPerFrame)
    }

    private fun mp3BitRate(version: Int, layer: Int, index: Int): Int? {
        val table = if (version == 1) {
            when (layer) {
                1 -> intArrayOf(0, 32, 64, 96, 128, 160, 192, 224, 256, 288, 320, 352, 384, 416, 448, 0)
                2 -> intArrayOf(0, 32, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 384, 0)
                else -> intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0)
            }
        } else {
            when (layer) {
                1 -> intArrayOf(0, 32, 48, 56, 64, 80, 96, 112, 128, 144, 160, 176, 192, 224, 256, 0)
                else -> intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 0)
            }
        }
        return table.getOrNull(index)?.takeIf { it > 0 }?.times(1000)
    }

    private fun resolveAudioMimeType(explicitMimeType: String?, url: String): String? {
        explicitMimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.startsWith("audio/") }?.let { return it }
        val cleanUrl = url.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
        return when {
            cleanUrl.endsWith(".mp3") -> "audio/mpeg"
            cleanUrl.endsWith(".m4a") || cleanUrl.endsWith(".mp4") -> "audio/mp4"
            cleanUrl.endsWith(".aac") -> "audio/aac"
            cleanUrl.endsWith(".flac") -> "audio/flac"
            cleanUrl.endsWith(".ogg") || cleanUrl.endsWith(".oga") -> "audio/ogg"
            cleanUrl.endsWith(".wav") -> "audio/wav"
            cleanUrl.endsWith(".amr") -> "audio/amr"
            else -> null
        }
    }

    private fun normalizeUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (trimmed.startsWith("//")) return "https:$trimmed"
        if (
            trimmed.startsWith("http://") ||
            trimmed.startsWith("https://") ||
            trimmed.startsWith("file://") ||
            trimmed.startsWith("content://") ||
            trimmed.startsWith("android.resource://")
        ) return trimmed
        val base = RetrofitClient.baseUrl.trimEnd('/')
        return when {
            trimmed.startsWith("/") -> "$base$trimmed"
            else -> "$base/$trimmed"
        }
    }

    private fun loadSubtitleTimeline(url: String, strictReplace: Boolean = false) {
        if (strictReplace) suppressNativeSubtitleCues = true
        subtitleJob = scope.launch {
            val result = withContext(Dispatchers.IO) { fetchAndParseSubtitle(url) }
            subtitleCues = result.getOrDefault(emptyList())
            val error = result.exceptionOrNull()?.localizedMessage
            _state.value = _state.value.copy(
                hasSubtitle = if (strictReplace) subtitleCues.isNotEmpty() else subtitleCues.isNotEmpty() || _state.value.hasSubtitle,
                isSubtitleLoading = false,
                subtitleError = if (subtitleCues.isEmpty()) error ?: "字幕文件没有可识别的时间轴" else null,
                currentSubtitleText = if (subtitleCues.isEmpty()) "" else _state.value.currentSubtitleText
            )
            updateSubtitleForPosition(playerPositionToDisplayPosition(activePositionMs(), readEffectiveDuration()))
        }
    }

    private fun fetchAndParseSubtitle(url: String): Result<List<SubtitleCue>> {
        return try {
            val uri = Uri.parse(url)
            if (uri.scheme in setOf("file", "content", "android.resource")) {
                val bytes = appContext.contentResolver.openInputStream(uri)?.use { input -> input.readBytes() }
                    ?: return Result.failure(IllegalStateException("本地字幕文件不存在"))
                val content = decodeSubtitleBytes(bytes, null)
                if (content.isBlank()) return Result.failure(IllegalStateException("本地字幕内容为空"))
                return Result.success(parseSubtitle(content))
            }
            val request = Request.Builder()
                .url(url)
                .get()
                .build()
            val response = subtitleHttpClient.newCall(request).execute()
            response.use {
                if (!it.isSuccessful) {
                    return Result.failure(IllegalStateException("字幕请求失败：${it.code}"))
                }
                val body = it.body ?: return Result.failure(IllegalStateException("字幕内容为空"))
                val contentTypeCharset = body.contentType()?.charset()
                val content = decodeSubtitleBytes(body.bytes(), contentTypeCharset)
                if (content.isBlank()) {
                    return Result.failure(IllegalStateException("字幕内容为空"))
                }
                Result.success(parseSubtitle(content))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun decodeSubtitleBytes(bytes: ByteArray, contentTypeCharset: Charset?): String {
        if (bytes.isEmpty()) return ""

        when {
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() -> {
                return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
            }
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() -> {
                return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
            }
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() -> {
                return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
            }
        }

        val declaredCharset = contentTypeCharset?.takeUnless { charset ->
            val name = charset.name().uppercase(Locale.ROOT)
            name == "ISO-8859-1" || name == "US-ASCII"
        }
        val candidates = buildList {
            declaredCharset?.let { add(it) }
            add(StandardCharsets.UTF_8)
            add(Charset.forName("GB18030"))
            add(Charset.forName("GBK"))
        }.distinctBy { it.name().uppercase(Locale.ROOT) }

        candidates.forEach { charset ->
            runCatching {
                charset.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString()
            }.getOrNull()?.let { return it }
        }

        return String(bytes, contentTypeCharset ?: StandardCharsets.UTF_8)
    }

    private fun updateSubtitleForPosition(positionMs: Long) {
        if (subtitleCues.isEmpty()) return

        // 字幕显示规则：一条字幕开始后，即使已经超过它自己的结束时间，也继续停留显示，
        // 直到下一条字幕的 startMs 到达。这样播放器字幕和桌面字幕在两条字幕之间不会出现空白。
        val safePosition = (positionMs + _state.value.subtitleOffsetMs).coerceAtLeast(0L)
        var low = 0
        var high = subtitleCues.lastIndex
        var resolvedIndex = -1
        while (low <= high) {
            val mid = (low + high).ushr(1)
            if (subtitleCues[mid].startMs <= safePosition) {
                resolvedIndex = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        val currentCue = subtitleCues.getOrNull(resolvedIndex)
        val previousCue = subtitleCues.getOrNull(resolvedIndex - 1)
        val closeTimestampGap = if (currentCue != null && previousCue != null) {
            currentCue.startMs - previousCue.startMs
        } else {
            Long.MAX_VALUE
        }
        val keepPreviousVisible = previousCue != null &&
            closeTimestampGap >= 0L &&
            closeTimestampGap < SUBTITLE_MIN_READABLE_MS &&
            safePosition < previousCue.startMs + SUBTITLE_MIN_READABLE_MS
        val text = when {
            currentCue == null -> ""
            keepPreviousVisible -> {
                fun oneRow(value: String): String = value.lineSequence()
                    .map(String::trim)
                    .filter(String::isNotEmpty)
                    .joinToString(" ")
                "${oneRow(previousCue?.text.orEmpty())}\n${oneRow(currentCue?.text.orEmpty())}"
            }
            else -> currentCue?.text.orEmpty()
        }
        if (resolvedIndex == lastSubtitleCueIndex && text == lastSubtitleText) return
        lastSubtitleCueIndex = resolvedIndex
        if (text != lastSubtitleText) {
            lastSubtitleText = text
            _state.value = _state.value.copy(currentSubtitleText = text)
        }
    }

    private fun parseSubtitle(raw: String): List<SubtitleCue> {
        val text = raw
            .replace("\uFEFF", "")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()
        if (text.isBlank()) return emptyList()

        val cues = when {
            text.contains("Dialogue:", ignoreCase = true) -> parseAss(text)
            text.lineSequence().any { it.trimStart().startsWith("[") && lrcTimestampRegex.containsMatchIn(it) } -> parseLrc(text)
            text.contains("-->") -> parseSrtOrVtt(text)
            text.startsWith("{") || text.startsWith("[") -> parseJsonLikeSubtitle(text)
            else -> emptyList()
        }

        return cues
            .filter { it.text.isNotBlank() && it.endMs > it.startMs }
            .sortedBy { it.startMs }
    }


    private fun parseJsonLikeSubtitle(text: String): List<SubtitleCue> {
        return try {
            val root = JsonParser.parseString(text)
            val objects = mutableListOf<JsonObject>()
            collectJsonObjects(root, objects)

            val timed = objects.mapNotNull { obj ->
                val start = readTimeValue(obj, listOf("start", "startTime", "start_time", "begin", "beginTime", "begin_time", "from", "time"))
                    ?: return@mapNotNull null
                val end = readTimeValue(obj, listOf("end", "endTime", "end_time", "to", "stop", "stopTime", "stop_time"))
                val body = readStringValue(obj, listOf("text", "content", "caption", "subtitle", "lyric", "word", "words", "line"))
                    ?: return@mapNotNull null
                Triple(start, end, cleanSubtitleText(body))
            }.sortedBy { it.first }

            timed.mapIndexedNotNull { index, item ->
                val end = item.second ?: timed.getOrNull(index + 1)?.first ?: item.first + 4_000L
                if (item.third.isBlank()) null else SubtitleCue(item.first, end, item.third)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun collectJsonObjects(element: JsonElement?, out: MutableList<JsonObject>) {
        if (element == null || element.isJsonNull) return
        when {
            element.isJsonObject -> {
                val obj = element.asJsonObject
                out.add(obj)
                obj.entrySet().forEach { collectJsonObjects(it.value, out) }
            }
            element.isJsonArray -> element.asJsonArray.forEach { collectJsonObjects(it, out) }
        }
    }

    private fun readStringValue(obj: JsonObject, keys: List<String>): String? {
        keys.forEach { key ->
            val value = obj.get(key)
            if (value != null && value.isJsonPrimitive) {
                val text = value.asString?.trim().orEmpty()
                if (text.isNotBlank()) return text
            }
        }
        return null
    }

    private fun readTimeValue(obj: JsonObject, keys: List<String>): Long? {
        keys.forEach { key ->
            val value = obj.get(key)
            if (value != null && value.isJsonPrimitive) {
                val primitive = value.asJsonPrimitive
                if (primitive.isNumber) {
                    return normalizeNumericTime(key, primitive.asDouble)
                }
                val text = primitive.asString?.trim().orEmpty()
                if (text.isNotBlank()) {
                    parseTimestamp(text)?.let { return it }
                    text.toDoubleOrNull()?.let { number -> return normalizeNumericTime(key, number) }
                }
            }
        }
        return null
    }

    private fun normalizeNumericTime(key: String, number: Double): Long {
        val normalizedKey = key.lowercase(Locale.ROOT)
        return if (normalizedKey.contains("ms") || normalizedKey.contains("milli") || number >= 1_000) {
            number.toLong()
        } else {
            (number * 1_000).toLong()
        }
    }

    private fun parseSrtOrVtt(text: String): List<SubtitleCue> {
        val lines = text.lines()
        val cues = mutableListOf<SubtitleCue>()
        var i = 0
        while (i < lines.size) {
            var line = lines[i].trim()
            if (line.isBlank() || line.equals("WEBVTT", ignoreCase = true) || line.startsWith("NOTE")) {
                i++
                continue
            }
            if (!line.contains("-->")) {
                i++
                if (i >= lines.size) break
                line = lines[i].trim()
            }
            if (!line.contains("-->")) {
                i++
                continue
            }

            val parts = line.split("-->", limit = 2)
            val start = parseTimestamp(parts[0])
            val end = parseTimestamp(parts[1])
            if (start == null || end == null) {
                i++
                continue
            }
            i++
            val body = mutableListOf<String>()
            while (i < lines.size && lines[i].isNotBlank()) {
                val bodyLine = cleanSubtitleText(lines[i])
                if (bodyLine.isNotBlank()) body.add(bodyLine)
                i++
            }
            cues.add(SubtitleCue(start, end, body.joinToString("\n")))
            i++
        }
        return cues
    }

    private fun parseLrc(text: String): List<SubtitleCue> {
        val timedLines = mutableListOf<Pair<Long, String>>()
        text.lines().forEach { line ->
            val matches = lrcTimestampRegex.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val lyric = cleanSubtitleText(line.replace(lrcTimestampRegex, "").trim())
            matches.forEach { match ->
                val time = parseLrcTimestamp(match.value)
                if (time != null) timedLines.add(time to lyric)
            }
        }

        val sorted = timedLines.sortedBy { it.first }
        return sorted.mapIndexedNotNull { index, item ->
            val end = sorted.getOrNull(index + 1)?.first ?: item.first + 4_000L
            if (item.second.isBlank()) null else SubtitleCue(item.first, end, item.second)
        }
    }

    private fun parseAss(text: String): List<SubtitleCue> {
        return text.lines().mapNotNull { rawLine ->
            val line = rawLine.trim()
            if (!line.startsWith("Dialogue:", ignoreCase = true)) return@mapNotNull null
            val payload = line.substringAfter(':').trim()
            val fields = payload.split(',', limit = 10)
            if (fields.size < 10) return@mapNotNull null
            val start = parseTimestamp(fields[1]) ?: return@mapNotNull null
            val end = parseTimestamp(fields[2]) ?: return@mapNotNull null
            val body = cleanSubtitleText(fields[9]
                .replace("\\N", "\n")
                .replace("\\n", "\n"))
            SubtitleCue(start, end, body)
        }
    }

    private fun parseTimestamp(raw: String): Long? {
        val clean = subtitleTimestampRegex
            .find(raw.trim().trim('\'', '"'))
            ?.value
            ?.replace(',', '.')
            ?: return null
        val parts = clean.split(':')
        if (parts.size !in 2..3) return null
        val secondsPart = parts.last().split('.', limit = 2)
        val seconds = secondsPart.getOrNull(0)?.toLongOrNull() ?: return null
        val fraction = secondsPart.getOrNull(1).orEmpty()
        val millis = when {
            fraction.isBlank() -> 0L
            fraction.length == 1 -> fraction.toLongOrNull()?.times(100) ?: 0L
            fraction.length == 2 -> fraction.toLongOrNull()?.times(10) ?: 0L
            else -> fraction.take(3).toLongOrNull() ?: 0L
        }
        val minutes = parts[parts.size - 2].toLongOrNull() ?: return null
        val hours = if (parts.size == 3) parts[0].toLongOrNull() ?: return null else 0L
        return hours * 3_600_000L + minutes * 60_000L + seconds * 1_000L + millis
    }

    private fun parseLrcTimestamp(raw: String): Long? {
        val value = raw.removePrefix("[").removeSuffix("]")
        return parseTimestamp(value)
    }

    private fun cleanSubtitleText(text: String): String {
        return text
            .replace(Regex("<[^>]+>"), "")
            .replace(Regex("\\{[^}]+\\}"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .trim()
    }

    private fun isMedia3SubtitleUrl(url: String): Boolean {
        val cleanUrl = url.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
        return cleanUrl.endsWith(".vtt") ||
                cleanUrl.endsWith(".ttml") ||
                cleanUrl.endsWith(".xml") ||
                cleanUrl.endsWith(".ssa") ||
                cleanUrl.endsWith(".ass")
    }

    private fun guessSubtitleMimeType(url: String): String {
        val cleanUrl = url.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
        return when {
            cleanUrl.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            cleanUrl.endsWith(".ttml") || cleanUrl.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
            cleanUrl.endsWith(".ssa") || cleanUrl.endsWith(".ass") -> MimeTypes.TEXT_SSA
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }

    fun setDownloadTrackResolver(resolver: suspend (TrackInfo) -> TrackInfo?) {
        downloadTrackResolver = resolver
    }

    fun setRemoteTrackResolver(resolver: suspend (TrackInfo) -> TrackInfo?) {
        remoteTrackResolver = resolver
    }

    fun setRemoteSubtitleResolver(resolver: suspend (TrackInfo) -> Result<String?>) {
        remoteSubtitleResolver = resolver
    }

    fun refreshCurrentRemoteSubtitle() {
        val current = _state.value
        val index = current.currentIndex
        val track = current.playlist.getOrNull(index) ?: return
        if (track.downloadTaskId != null || track.seriesId.isBlank() || track.dramaId.isNullOrBlank()) return
        val resolver = remoteSubtitleResolver
        if (resolver == null) {
            replaceCurrentSubtitleSource(null, "字幕刷新器未就绪")
            return
        }
        refreshRemoteSubtitleMetadata(track, index, current.loadSessionId, resolver)
    }

    private fun refreshRemoteSubtitleMetadata(
        track: TrackInfo,
        index: Int,
        expectedLoadSessionId: Long,
        resolver: suspend (TrackInfo) -> Result<String?>
    ) {
        if (track.downloadTaskId != null || track.seriesId.isBlank() || track.dramaId.isNullOrBlank()) return
        subtitleRefreshJob?.cancel()
        val expectedSeriesId = track.seriesId
        subtitleRefreshJob = scope.launch {
            val result = try {
                withTimeoutOrNull(REMOTE_TRACK_RESOLVE_TIMEOUT_MS) {
                    withContext(Dispatchers.IO) { resolver.invoke(track) }
                } ?: Result.failure(IllegalStateException("字幕刷新超时"))
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                Result.failure(error)
            }

            val latest = _state.value
            if (latest.currentIndex != index) return@launch
            if (expectedLoadSessionId > 0L && latest.loadSessionId != expectedLoadSessionId) return@launch
            val latestTrack = latest.playlist.getOrNull(index) ?: return@launch
            if (latestTrack.seriesId != expectedSeriesId) return@launch

            result.fold(
                onSuccess = { rawSubtitleUrl ->
                    val freshSubtitleUrl = normalizeUrl(rawSubtitleUrl)
                    val updatedPlaylist = latest.playlist.toMutableList()
                    updatedPlaylist[index] = latestTrack.copy(subtitleUrl = freshSubtitleUrl)
                    _state.value = latest.copy(playlist = updatedPlaylist, currentIndex = index)
                    replaceCurrentSubtitleSource(freshSubtitleUrl)
                    persistPlaybackSnapshot(force = true)
                },
                onFailure = { error ->
                    val updatedPlaylist = latest.playlist.toMutableList()
                    updatedPlaylist[index] = latestTrack.copy(subtitleUrl = null)
                    _state.value = latest.copy(playlist = updatedPlaylist, currentIndex = index)
                    replaceCurrentSubtitleSource(null, error.localizedMessage ?: "字幕刷新失败")
                    persistPlaybackSnapshot(force = true)
                }
            )
        }
    }

    private fun replaceCurrentSubtitleSource(subtitleUrl: String?, error: String? = null) {
        val normalizedSubtitleUrl = normalizeUrl(subtitleUrl)
        subtitleJob?.cancel()
        subtitleCues = emptyList()
        lastSubtitleText = ""
        lastSubtitleCueIndex = -1
        // 当前 MediaItem 可能仍挂着旧字幕轨；实时刷新后永久屏蔽它，禁止旧字幕兜底。
        suppressNativeSubtitleCues = true
        _state.value = _state.value.copy(
            hasSubtitle = normalizedSubtitleUrl != null,
            isSubtitleLoading = normalizedSubtitleUrl != null,
            subtitleError = error,
            currentSubtitleText = ""
        )
        if (normalizedSubtitleUrl != null) {
            loadSubtitleTimeline(normalizedSubtitleUrl, strictReplace = true)
        }
    }

    suspend fun resolveTrackForExternalUse(track: TrackInfo): TrackInfo? {
        if (shouldBlockNetworkResource(track.audioUrl)) return null
        if (!isRemoteTrack(track)) return track
        val resolver = remoteTrackResolver ?: return null
        return withContext(Dispatchers.IO) { resolver.invoke(track) }
    }

    /** Warms only the opening bytes while a drama detail page is visible. */
    fun prewarmTrack(track: TrackInfo) {
        if (isTencentEngineActive() || shouldBlockNetworkResource(track.audioUrl)) return
        cancelDetailPreload()
        detailPreloadJob = scope.launch {
            val resolved = withTimeoutOrNull(REMOTE_TRACK_RESOLVE_TIMEOUT_MS) {
                resolveTrackForExternalUse(track)
            } ?: return@launch
            val url = resolved.audioUrl.trim()
            if (!isBackgroundCacheableUrl(url)) return@launch

            refreshMediaRequestHeaders()
            val writer = CacheWriter(
                backgroundCacheDataSourceFactory.createDataSourceForDownloading(),
                DataSpec.Builder()
                    .setUri(url)
                    .setKey(buildPlaybackCacheKey(resolved, url))
                    .setLength(DETAIL_PRELOAD_BYTES)
                    .setFlags(DataSpec.FLAG_ALLOW_CACHE_FRAGMENTATION)
                    .build(),
                null,
                null
            )
            detailPreloadWriter = writer
            try {
                withContext(Dispatchers.IO) { writer.cache() }
            } catch (_: InterruptedIOException) {
                // Playback takes priority and cancels this optional warm-up.
            } catch (_: Exception) {
                // A failed warm-up must never affect the later real playback request.
            } finally {
                if (detailPreloadWriter === writer) detailPreloadWriter = null
            }
        }
    }

    private fun isStillTargetTrack(generation: Long, index: Int, track: TrackInfo): Boolean {
        val current = _state.value
        val currentTrack = current.playlist.getOrNull(index) ?: return false
        return generation == playbackResolveGeneration &&
            current.currentIndex == index &&
            currentTrack.seriesId == track.seriesId &&
            currentTrack.dramaId == track.dramaId
    }

    private fun stopForUnresolvedTrack(message: String) {
        durationProbeJob?.cancel()
        cancelDetailPreload()
        pauseBackgroundCacheForPlayback()
        backgroundCacheTargetUrl = null
        backgroundCacheKey = null
        backgroundCacheTargetSessionId = 0L
        backgroundCacheStartPositionMs = 0L
        backgroundCacheStartByte = null
        backgroundCacheRangeLengthBytes = C.LENGTH_UNSET.toLong()
        backgroundCacheAwaitingPlaybackByte = false
        backgroundCacheCompleted = false
        subtitleRefreshJob?.cancel()
        subtitleRefreshJob = null
        subtitleJob?.cancel()
        subtitleCues = emptyList()
        lastSubtitleText = ""
        lastSubtitleCueIndex = -1
        suppressNativeSubtitleCues = false
        fixedDurationMs = 0L
        provisionalDurationMs = 0L
        durationFixMode = DurationFixMode.NONE
        runCatching {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            tencentEngine.stop(clearMedia = true)
        }
        _state.value = _state.value.copy(
            isPlaying = false,
            isLoading = false,
            error = message,
            currentUrl = null,
            currentPosition = 0L,
            duration = 0L,
            cacheProgress = 0f,
            cacheRanges = emptyList(),
            hasSubtitle = false,
            isSubtitleLoading = false,
            subtitleError = null,
            currentSubtitleText = ""
        )
        persistPlaybackSnapshot(force = true)
    }

    fun playSingleTrack(track: TrackInfo, startPositionMs: Long = 0L, autoPlay: Boolean = true) {
        playbackResolveGeneration++
        val loadSessionId = ++playbackLoadSessionCounter
        val initialDuration = readSavedEpisodeDuration(track)
        _state.value = _state.value.copy(
            playlist = listOf(track),
            currentIndex = 0,
            loadSessionId = loadSessionId,
            currentTitle = track.title,
            currentUrl = null,
            currentCoverUrl = track.coverUrl,
            currentPosition = startPositionMs.coerceAtLeast(0L),
            duration = initialDuration,
            isLoading = true,
            error = null
        )
        playTrackInfo(
            track = track,
            index = 0,
            startPositionMs = startPositionMs,
            initialDurationMs = initialDuration,
            loadSessionId = loadSessionId,
            autoPlay = autoPlay
        )
    }

    fun setPlaylist(tracks: List<TrackInfo>, startIndex: Int = 0, startPositionMs: Long = 0L) {
        if (tracks.isEmpty()) {
            _state.value = _state.value.copy(playlist = emptyList(), currentIndex = 0)
            persistPlaybackSnapshot(force = true)
            return
        }
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        _state.value = _state.value.copy(playlist = tracks, currentIndex = safeIndex)
        persistPlaybackSnapshot(force = true)
        playTrackAtIndex(safeIndex, startPositionMs.coerceAtLeast(0L))
    }

    fun updatePlaylistKeepingPlayback(
        tracks: List<TrackInfo>,
        expectedCurrentSeriesId: String
    ) {
        if (tracks.isEmpty()) return
        val current = _state.value
        val currentTrack = current.playlist.getOrNull(current.currentIndex) ?: return
        if (expectedCurrentSeriesId.isNotBlank() && currentTrack.seriesId != expectedCurrentSeriesId) return
        val newIndex = tracks.indexOfFirst { it.seriesId == currentTrack.seriesId }
            .takeIf { it >= 0 }
            ?: return
        _state.value = current.copy(playlist = tracks, currentIndex = newIndex)
        persistPlaybackSnapshot(force = true)
    }

    fun nextTrack() {
        if (AppControlStore.blocksRemoteResources()) { stopForVpnResource(); return }
        val s = _state.value
        if (s.playlist.isEmpty()) return
        val next = (s.currentIndex + 1) % s.playlist.size
        playTrackAtIndex(next)
    }

    fun prevTrack() {
        if (AppControlStore.blocksRemoteResources()) { stopForVpnResource(); return }
        val s = _state.value
        if (s.playlist.isEmpty()) return
        val prev = if (s.currentIndex - 1 < 0) s.playlist.size - 1 else s.currentIndex - 1
        playTrackAtIndex(prev)
    }

    fun playTrack(index: Int) {
        if (AppControlStore.blocksRemoteResources()) { stopForVpnResource(); return }
        playTrackAtIndex(index)
    }

    private fun playTrackAtIndex(index: Int, startPositionMs: Long = 0L) {
        val playlist = _state.value.playlist
        if (index !in playlist.indices) return
        val track = playlist[index]
        val restoredPosition = if (startPositionMs > 0L) {
            startPositionMs.coerceAtLeast(0L)
        } else {
            readSavedEpisodeProgress(track)
        }
        val initialDuration = readSavedEpisodeDuration(track)
        val loadSessionId = ++playbackLoadSessionCounter
        _state.value = _state.value.copy(
            currentIndex = index,
            currentTitle = track.title,
            currentUrl = null,
            currentCoverUrl = track.coverUrl,
            currentPosition = if (initialDuration > 0L) {
                restoredPosition.coerceIn(0L, initialDuration)
            } else {
                restoredPosition
            },
            duration = initialDuration,
            isLoading = true,
            error = null,
            loadSessionId = loadSessionId
        )
        playTrackInfo(track, index, restoredPosition, initialDuration, loadSessionId)
    }

    private fun playTrackInfo(
        track: TrackInfo,
        index: Int,
        startPositionMs: Long = 0L,
        initialDurationMs: Long = 0L,
        loadSessionId: Long,
        autoPlay: Boolean = true
    ) {
        _state.value = _state.value.copy(
            currentIndex = index,
            subtitleOffsetMs = readSavedSubtitleOffset(track)
        )
        if (shouldBlockNetworkResource(track.audioUrl) || shouldBlockNetworkResource(track.subtitleUrl)) {
            _state.value = _state.value.copy(currentIndex = index)
            stopForVpnResource()
            return
        }
        stopPositionTracking()
        fixedDurationMs = 0L
        provisionalDurationMs = initialDurationMs.coerceAtLeast(0L)
        durationFixMode = DurationFixMode.NONE
        durationProbeJob?.cancel()
        seekSyncJob?.cancel()
        val requestGeneration = ++playbackResolveGeneration
        if (isRemoteTrack(track)) {
            val resolver = remoteTrackResolver
            if (resolver == null) {
                val fallback = fallbackRemoteTrack(track)
                if (fallback == null) {
                    _state.value = _state.value.copy(isLoading = false, error = "无法获取音频地址")
                } else {
                    play(
                        url = fallback.audioUrl,
                        title = fallback.title,
                        coverUrl = fallback.coverUrl,
                        subtitleUrl = fallback.subtitleUrl,
                        audioMimeType = fallback.mimeType,
                        autoPlay = autoPlay,
                        startPositionMs = startPositionMs.coerceAtLeast(0L),
                        initialDurationMs = initialDurationMs,
                        loadSessionId = loadSessionId
                    )
                }
                return
            }
            resolveDownloadJob?.cancel()
            val pendingTrackHasSubtitle = !track.subtitleUrl.isNullOrBlank()
            _state.value = _state.value.copy(
                currentIndex = index,
                currentTitle = track.title,
                currentUrl = null,
                currentCoverUrl = track.coverUrl,
                currentPosition = if (initialDurationMs > 0L) {
                    startPositionMs.coerceIn(0L, initialDurationMs)
                } else {
                    startPositionMs.coerceAtLeast(0L)
                },
                duration = initialDurationMs.coerceAtLeast(0L),
                isLoading = true,
                error = null,
                hasSubtitle = pendingTrackHasSubtitle,
                isSubtitleLoading = pendingTrackHasSubtitle,
                subtitleError = null,
                currentSubtitleText = "",
                loadSessionId = loadSessionId
            )
            resolveDownloadJob = scope.launch {
                val resolved = try {
                    withTimeoutOrNull(REMOTE_TRACK_RESOLVE_TIMEOUT_MS) {
                        withContext(Dispatchers.IO) { resolver.invoke(track) }
                    }
                } catch (error: Exception) {
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    null
                }
                if (!isStillTargetTrack(requestGeneration, index, track)) return@launch
                val playableTrack = resolved
                    ?.takeIf { it.audioUrl.isNotBlank() && !isRemoteTrack(it) }
                    ?: fallbackRemoteTrack(track)
                if (playableTrack == null) {
                    stopForUnresolvedTrack("当前剧集音频地址获取超时或地址不可用")
                    return@launch
                }
                val currentPlaylist = _state.value.playlist.toMutableList()
                if (index !in currentPlaylist.indices || currentPlaylist[index].seriesId != track.seriesId) return@launch
                currentPlaylist[index] = mergeResolvedRemoteTrack(currentPlaylist[index], playableTrack)
                _state.value = _state.value.copy(playlist = currentPlaylist, currentIndex = index)
                play(
                    url = playableTrack.audioUrl,
                    title = playableTrack.title,
                    coverUrl = playableTrack.coverUrl,
                    subtitleUrl = null,
                    audioMimeType = playableTrack.mimeType,
                    autoPlay = autoPlay,
                    startPositionMs = startPositionMs.coerceAtLeast(0L),
                    initialDurationMs = initialDurationMs,
                    loadSessionId = loadSessionId
                )
                // 在线字幕只认实时字幕解析器；没有结果就保持无字幕，不使用旧 TrackInfo 字幕。
                remoteSubtitleResolver?.let { subtitleResolver ->
                    refreshRemoteSubtitleMetadata(track, index, loadSessionId, subtitleResolver)
                } ?: replaceCurrentSubtitleSource(null, "字幕刷新器未就绪")
            }
            return
        }

        if (track.audioUrl.startsWith("download://") && track.downloadTaskId != null && downloadTrackResolver != null) {
            resolveDownloadJob?.cancel()
            val pendingTrackHasSubtitle = !track.subtitleUrl.isNullOrBlank()
            _state.value = _state.value.copy(
                currentIndex = index,
                currentTitle = track.title,
                currentUrl = null,
                currentCoverUrl = track.coverUrl,
                currentPosition = if (initialDurationMs > 0L) {
                    startPositionMs.coerceIn(0L, initialDurationMs)
                } else {
                    startPositionMs.coerceAtLeast(0L)
                },
                duration = initialDurationMs.coerceAtLeast(0L),
                isLoading = true,
                error = null,
                hasSubtitle = pendingTrackHasSubtitle,
                isSubtitleLoading = pendingTrackHasSubtitle,
                subtitleError = null,
                currentSubtitleText = "",
                loadSessionId = loadSessionId
            )
            resolveDownloadJob = scope.launch {
                val resolved = withContext(Dispatchers.IO) { downloadTrackResolver?.invoke(track) }
                if (!isStillTargetTrack(requestGeneration, index, track)) return@launch
                if (resolved == null) {
                    stopForUnresolvedTrack("本地音频准备失败")
                    return@launch
                }
                val currentPlaylist = _state.value.playlist.toMutableList()
                if (index !in currentPlaylist.indices || currentPlaylist[index].seriesId != track.seriesId) return@launch
                currentPlaylist[index] = resolved
                _state.value = _state.value.copy(playlist = currentPlaylist, currentIndex = index)
                play(
                    url = resolved.audioUrl,
                    title = resolved.title,
                    coverUrl = resolved.coverUrl,
                    subtitleUrl = resolved.subtitleUrl,
                    audioMimeType = resolved.mimeType,
                    autoPlay = autoPlay,
                    startPositionMs = startPositionMs.coerceAtLeast(0L),
                    initialDurationMs = initialDurationMs,
                    loadSessionId = loadSessionId
                )
            }
            return
        }
        play(
            url = track.audioUrl,
            title = track.title,
            coverUrl = track.coverUrl,
            subtitleUrl = track.subtitleUrl,
            audioMimeType = track.mimeType,
            autoPlay = autoPlay,
            startPositionMs = startPositionMs.coerceAtLeast(0L),
            initialDurationMs = initialDurationMs,
            loadSessionId = loadSessionId
        )
    }

    private fun mergeResolvedRemoteTrack(source: TrackInfo, resolved: TrackInfo): TrackInfo {
        val resolvedUrl = resolved.audioUrl.trim()
        val resolvedBackup = resolved.backupAudioUrl
            ?.trim()
            ?.takeIf { it.isHttpUrl() && !it.equals(resolvedUrl, ignoreCase = true) }
        val sourceBackup = source.backupAudioUrl
            ?.trim()
            ?.takeIf { it.isHttpUrl() && !it.equals(resolvedUrl, ignoreCase = true) }
        return source.copy(
            title = resolved.title.ifBlank { source.title },
            subtitleUrl = resolved.subtitleUrl ?: source.subtitleUrl,
            coverUrl = resolved.coverUrl ?: source.coverUrl,
            mimeType = resolved.mimeType ?: source.mimeType,
            backupAudioUrl = resolvedBackup ?: sourceBackup
        )
    }

    private fun canonicalTrackForEngineRestart(track: TrackInfo, currentResolvedUrl: String?): TrackInfo {
        if (track.downloadTaskId != null || track.audioUrl.startsWith("download://")) return track
        val resolvedUrl = currentResolvedUrl
            ?.trim()
            ?.takeIf { value ->
                value.startsWith("https://", ignoreCase = true) ||
                    value.startsWith("http://", ignoreCase = true)
            }
        if (isRemoteTrack(track)) {
            return track.copy(backupAudioUrl = track.backupAudioUrl ?: resolvedUrl)
        }
        if (track.dramaId.isNullOrBlank() || track.seriesId.isBlank() || resolvedUrl == null) return track
        // 旧版本会把解析后的临时直链写回播放列表。切换引擎时恢复为远程剧集标记，
        // 让新引擎重新解析当前有效地址，同时保留旧直链作为超时兜底。
        return track.copy(
            audioUrl = "remote://series/${track.seriesId}",
            backupAudioUrl = track.backupAudioUrl ?: resolvedUrl
        )
    }

    private fun cancelPendingPlaybackPreparationForEngineSwitch() {
        playbackResolveGeneration++
        resolveDownloadJob?.cancel()
        resolveDownloadJob = null
        durationProbeJob?.cancel()
        subtitleRefreshJob?.cancel()
        subtitleRefreshJob = null
        subtitleJob?.cancel()
        suppressNativeSubtitleCues = false
        seekSyncJob?.cancel()
        stopPositionTracking()
        pendingRestoredPrepare = false
        handlingTrackEnded = false
    }

    private fun recoverCurrentTrackAfterPlaybackError(errorMessage: String): Boolean {
        val current = _state.value
        val track = current.playlist.getOrNull(current.currentIndex)
        val resolver = remoteTrackResolver
        val loadSessionId = current.loadSessionId
        val canRefreshLive = track != null &&
            resolver != null &&
            track.downloadTaskId == null &&
            !track.dramaId.isNullOrBlank() &&
            track.seriesId.isNotBlank() &&
            loadSessionId > 0L &&
            liveRefreshRetryLoadSessionId != loadSessionId

        if (!canRefreshLive) return retryCurrentTrackWithBackup()
        val sourceTrack = requireNotNull(track)
        val activeResolver = requireNotNull(resolver)
        val failedUrl = current.currentUrl?.trim().orEmpty()
        val targetIndex = current.currentIndex
        liveRefreshRetryLoadSessionId = loadSessionId
        _state.value = current.copy(isLoading = true, error = null)

        scope.launch {
            val refreshTrack = sourceTrack.copy(audioUrl = "remote://refresh", backupAudioUrl = null)
            val resolved = try {
                withTimeoutOrNull(REMOTE_TRACK_RESOLVE_TIMEOUT_MS) {
                    withContext(Dispatchers.IO) { activeResolver.invoke(refreshTrack) }
                }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                null
            }

            val latest = _state.value
            if (latest.loadSessionId != loadSessionId || latest.currentIndex != targetIndex) return@launch
            val freshTrack = resolved?.takeIf { candidate ->
                candidate.audioUrl.trim().isHttpUrl() &&
                    !candidate.audioUrl.trim().equals(failedUrl, ignoreCase = true)
            }
            if (freshTrack == null) {
                if (!retryCurrentTrackWithBackup()) {
                    _state.value = latest.copy(isLoading = false, error = errorMessage)
                }
                return@launch
            }

            val playlist = latest.playlist.toMutableList()
            if (targetIndex !in playlist.indices || playlist[targetIndex].seriesId != sourceTrack.seriesId) return@launch
            playlist[targetIndex] = mergeResolvedRemoteTrack(playlist[targetIndex], freshTrack)
            _state.value = latest.copy(playlist = playlist, currentIndex = targetIndex)
            play(
                url = freshTrack.audioUrl,
                title = freshTrack.title,
                coverUrl = freshTrack.coverUrl,
                subtitleUrl = freshTrack.subtitleUrl,
                audioMimeType = freshTrack.mimeType,
                autoPlay = currentAutoPlayRequested,
                startPositionMs = latest.currentPosition.coerceAtLeast(0L),
                initialDurationMs = latest.duration.coerceAtLeast(0L),
                loadSessionId = loadSessionId
            )
        }
        return true
    }

    private fun retryCurrentTrackWithBackup(): Boolean {
        val current = _state.value
        val track = current.playlist.getOrNull(current.currentIndex) ?: return false
        val failedUrl = current.currentUrl?.trim().orEmpty()
        val backupUrl = track.backupAudioUrl
            ?.trim()
            ?.takeIf { it.isHttpUrl() && !it.equals(failedUrl, ignoreCase = true) }
            ?: return false
        val loadSessionId = current.loadSessionId
        if (loadSessionId <= 0L || backupRetryLoadSessionId == loadSessionId) return false

        // 同一次用户播放只自动切换一次，避免主备地址都异常时形成错误回调循环。
        backupRetryLoadSessionId = loadSessionId
        play(
            url = backupUrl,
            title = track.title,
            coverUrl = track.coverUrl,
            subtitleUrl = track.subtitleUrl,
            audioMimeType = track.mimeType,
            autoPlay = currentAutoPlayRequested,
            startPositionMs = current.currentPosition.coerceAtLeast(0L),
            initialDurationMs = current.duration.coerceAtLeast(0L),
            loadSessionId = loadSessionId
        )
        return true
    }

    private fun String.isHttpUrl(): Boolean {
        return startsWith("https://", ignoreCase = true) || startsWith("http://", ignoreCase = true)
    }

    private fun fallbackRemoteTrack(track: TrackInfo): TrackInfo? {
        val backupUrl = track.backupAudioUrl
            ?.trim()
            ?.takeIf { it.isHttpUrl() }
            ?: return null
        return track.copy(audioUrl = backupUrl)
    }

    private fun isRemoteTrack(track: TrackInfo): Boolean {
        return track.audioUrl.isBlank() || track.audioUrl.startsWith("remote://")
    }

    fun toggleRepeatMode() {
        val modes = RepeatMode.entries
        val current = _state.value.repeatMode
        val next = modes[(current.ordinal + 1) % modes.size]
        _state.value = _state.value.copy(repeatMode = next)
        persistPlaybackSnapshot(force = true)
    }

    fun adjustSubtitleOffset(deltaMs: Long) {
        setSubtitleOffset(_state.value.subtitleOffsetMs + deltaMs)
    }

    fun resetSubtitleOffset() {
        setSubtitleOffset(0L)
    }

    private fun setSubtitleOffset(offsetMs: Long) {
        val clamped = offsetMs.coerceIn(-SUBTITLE_OFFSET_LIMIT_MS, SUBTITLE_OFFSET_LIMIT_MS)
        val current = _state.value
        if (current.subtitleOffsetMs == clamped) return
        _state.value = current.copy(subtitleOffsetMs = clamped)
        persistSubtitleOffsetForCurrentTrack(clamped)
        lastSubtitleCueIndex = Int.MIN_VALUE
        lastSubtitleText = current.currentSubtitleText
        updateSubtitleForPosition(playerPositionToDisplayPosition(activePositionMs(), readEffectiveDuration()))
    }

    fun setPlaybackSpeed(speed: Float) {
        val normalized = speed.coerceIn(0.5f, 3.0f)
        if (isTencentEngineActive()) tencentEngine.setSpeed(normalized) else exoPlayer.setPlaybackSpeed(normalized)
        _state.value = _state.value.copy(playbackSpeed = normalized)
        persistPlaybackSnapshot(force = true)
    }

    fun switchPlayerEngine(engineType: PlayerEngineType): Boolean {
        if (engineType == currentEngineType) return true
        if (engineType == PlayerEngineType.TENCENT && !tencentEngine.isConfigured) {
            _state.value = _state.value.copy(error = "腾讯播放器需要配置当前应用的 License")
            return false
        }

        val stateBeforeSwitch = _state.value
        val position = if (activeHasMedia()) activePositionMs() else stateBeforeSwitch.currentPosition
        val shouldPlay = activeIsPlaying()
        // Buffering is not a paused state. During an engine switch activeIsPlaying() can be false
        // for the whole first-buffer window even though the user requested playback. Preserve that
        // intent so the new engine actually receives the current media instead of being left empty.
        val shouldResumeAfterSwitch = shouldPlay ||
            (stateBeforeSwitch.isLoading && currentAutoPlayRequested)
        val safeIndex = stateBeforeSwitch.currentIndex.coerceIn(
            0,
            (stateBeforeSwitch.playlist.size - 1).coerceAtLeast(0)
        )
        val sourceTrack = stateBeforeSwitch.playlist.getOrNull(safeIndex)
            ?.let { canonicalTrackForEngineRestart(it, stateBeforeSwitch.currentUrl) }
            ?: stateBeforeSwitch.currentUrl?.let { currentUrl ->
                TrackInfo(
                    seriesId = "restored-${System.currentTimeMillis()}",
                    title = stateBeforeSwitch.currentTitle,
                    audioUrl = currentUrl,
                    coverUrl = stateBeforeSwitch.currentCoverUrl
                )
            }

        saveCurrentEpisodeProgress(force = true)
        persistPlaybackSnapshot(force = true)
        cancelPendingPlaybackPreparationForEngineSwitch()
        media3PlayerOrNull()?.let { player ->
            player.stop()
            player.clearMediaItems()
        }
        tencentEngine.stop(clearMedia = true)

        currentEngineType = engineType
        prefs.edit().putString(PREF_PLAYER_ENGINE, engineType.name).apply()
        val nextPlaylist = if (sourceTrack != null && stateBeforeSwitch.playlist.isNotEmpty()) {
            stateBeforeSwitch.playlist.toMutableList().also { tracks ->
                if (safeIndex in tracks.indices) tracks[safeIndex] = sourceTrack
            }
        } else {
            stateBeforeSwitch.playlist
        }
        val loadSessionId = ++playbackLoadSessionCounter
        _state.value = stateBeforeSwitch.copy(
            playlist = nextPlaylist,
            currentIndex = safeIndex,
            playerEngineType = engineType,
            isPlaying = false,
            isLoading = false,
            error = null,
            currentPosition = position.coerceAtLeast(0L),
            loadSessionId = loadSessionId
        )

        // 暂停状态只切换引擎，不在设置页后台启动一次重加载。
        // 用户下次点击继续时再由 canonical track 重新解析和准备，避免旧引擎状态残留。
        if (shouldResumeAfterSwitch && sourceTrack != null) {
            playTrackInfo(
                track = sourceTrack,
                index = safeIndex,
                startPositionMs = position,
                initialDurationMs = stateBeforeSwitch.duration.coerceAtLeast(0L),
                loadSessionId = loadSessionId,
                autoPlay = true
            )
        } else {
            persistPlaybackSnapshot(force = true)
        }
        return true
    }

    fun setTimer(minutes: Int) {
        timerJob?.cancel()
        if (minutes <= 0) {
            clearTimer()
            return
        }

        val totalMs = minutes * 60_000L
        val endAt = System.currentTimeMillis() + totalMs
        _state.value = _state.value.copy(
            timerMinutes = minutes,
            timerRemainingMs = totalMs,
            timerEpisodeTotal = 0,
            timerEpisodeRemaining = 0
        )
        timerJob = scope.launch {
            while (isActive) {
                val remaining = (endAt - System.currentTimeMillis()).coerceAtLeast(0L)
                _state.value = _state.value.copy(timerRemainingMs = remaining)
                if (remaining <= 0L) {
                    activePause()
                    _state.value = _state.value.copy(
                        timerMinutes = 0,
                        timerRemainingMs = 0L,
                        timerEpisodeTotal = 0,
                        timerEpisodeRemaining = 0,
                        isPlaying = false
                    )
                    persistPlaybackSnapshot(force = true)
                    break
                }
                delay(1_000L)
            }
        }
        persistPlaybackSnapshot(force = true)
    }

    fun setEpisodeTimer(episodes: Int) {
        timerJob?.cancel()
        val normalized = episodes.coerceAtLeast(0)
        if (normalized <= 0) {
            clearTimer()
            return
        }
        _state.value = _state.value.copy(
            timerMinutes = 0,
            timerRemainingMs = 0L,
            timerEpisodeTotal = normalized,
            timerEpisodeRemaining = normalized
        )
        persistPlaybackSnapshot(force = true)
    }

    fun clearTimer() {
        timerJob?.cancel()
        _state.value = _state.value.copy(
            timerMinutes = 0,
            timerRemainingMs = 0L,
            timerEpisodeTotal = 0,
            timerEpisodeRemaining = 0
        )
        persistPlaybackSnapshot(force = true)
    }

    fun togglePlayPause() {
        if (!activeIsPlaying() && AppControlStore.blocksRemoteResources()) {
            stopForVpnResource()
            return
        }
        if (activeIsPlaying()) {
            activePause()
            persistPlaybackSnapshot(force = true)
            return
        }
        val currentState = _state.value
        val hasRestorableTrack = currentState.playlist.getOrNull(currentState.currentIndex) != null ||
            currentState.currentUrl != null
        if ((!activeHasMedia() || currentState.isLoading) && hasRestorableTrack) {
            prepareRestoredCurrentTrack(autoPlay = true)
        } else {
            if (_state.value.duration > 0L && _state.value.currentPosition >= _state.value.duration) {
                handlingTrackEnded = false
                activeSeekTo(0)
                _state.value = _state.value.copy(currentPosition = 0L, currentSubtitleText = "")
            }
            handlingTrackEnded = false
            activePlay()
            persistPlaybackSnapshot(force = true)
        }
    }

    fun pause() {
        activePause()
        _state.value = _state.value.copy(isPlaying = false)
        persistPlaybackSnapshot(force = true)
    }

    fun seekTo(positionMs: Long) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            scope.launch { seekTo(positionMs) }
            return
        }
        val duration = readEffectiveDuration()
        val targetPosition = clampToFixedTimeline(positionMs, duration)
        val cacheAnchor = if (duration > 0L) {
            (targetPosition.toDouble() / duration.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
        if (backgroundCacheTargetUrl != null) {
            pauseBackgroundCacheForPlayback()
            val targetAlreadyCached = !isTencentEngineActive() &&
                isFractionAlreadyCached(backgroundCacheKey, cacheAnchor)
            if (!targetAlreadyCached) {
                // 只有拖到尚未缓存的区间，才把后台缓存锚点切到新的播放位置。
                // 已缓存区间保留，不因 seek 重新显示或重新计算。
                backgroundCacheStartPositionMs = targetPosition
                backgroundCacheStartByte = null
                backgroundCacheRangeLengthBytes = C.LENGTH_UNSET.toLong()
                backgroundCacheAwaitingPlaybackByte = !isTencentEngineActive() && backgroundCacheKey != null
                backgroundCacheCompleted = false
            }
        }
        val shouldResume = if (isTencentEngineActive()) {
            tencentEngine.shouldResumeAfterSeek()
        } else {
            exoPlayer.playWhenReady || exoPlayer.isPlaying
        }
        handlingTrackEnded = false
        seekSyncJob?.cancel()

        if (activeHasMedia()) {
            // 拖动进度条后先把 UI 更新时间轴，避免界面停在旧位置，
            // 真正播放落点随后再从 ExoPlayer 同步。
            _state.value = _state.value.copy(
                currentPosition = targetPosition,
                duration = duration,
                cacheProgress = if (isTencentEngineActive()) cacheAnchor else _state.value.cacheProgress,
                isLoading = true,
                error = null
            )
            updateSubtitleForPosition(targetPosition)
            val playerSeekPosition = displayPositionToPlayerSeekPosition(targetPosition, duration)
            activeSeekTo(playerSeekPosition)
            if (shouldResume) activePlay()
        }

        seekSyncJob = scope.launch {
            repeat(6) {
                delay(100L)
                syncPositionFromPlayer(force = true, allowEnded = false)
            }

            repeat(8) {
                delay(100L)
                syncPositionFromPlayer(force = true, allowEnded = false)
            }
            syncPositionFromPlayer(force = true, allowEnded = true)
            if (!activeIsBuffering()) resumeBackgroundCacheForCurrentTrack()
        }
        persistPlaybackSnapshot(force = true)
    }

    private fun syncPositionFromPlayer(force: Boolean = false, allowEnded: Boolean = true) {
        val duration = readEffectiveDuration()
        val rawPosition = activePositionMs()
        val safePosition = playerPositionToDisplayPosition(rawPosition, duration)
        val stillBuffering = activeIsBuffering()
        val playedProgress = if (duration > 0L) {
            (safePosition.toDouble() / duration.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
        _state.value = _state.value.copy(
            currentPosition = safePosition,
            duration = duration,
            cacheProgress = if (isTencentEngineActive()) {
                maxOf(playedProgress, _state.value.cacheProgress).coerceIn(playedProgress, 1f)
            } else {
                _state.value.cacheProgress
            },
            isLoading = stillBuffering
        )
        if (!isTencentEngineActive() && duration > 0L) {
            publishActualDiskCacheProgress()
            ensureBackgroundCacheSafetyFloor(safePosition, duration)
        }
        updateSubtitleForPosition(safePosition)
        if (allowEnded && duration > 0L && safePosition >= duration && !handlingTrackEnded) {
            handleTrackEnded(rawPosition = rawPosition, knownDuration = duration)
        }
        if (force) persistPlaybackSnapshot(force = true)
    }


    private fun readSavedEpisodeProgress(track: TrackInfo): Long {
        return DramaPlaybackProgressStore.readPosition(appContext, track.dramaId, track.seriesId)
    }


    private fun readSavedEpisodeDuration(track: TrackInfo): Long {
        return DramaPlaybackProgressStore.readDuration(appContext, track.dramaId, track.seriesId)
    }

    private fun readSavedSubtitleOffset(track: TrackInfo): Long {
        return DramaPlaybackProgressStore
            .readSubtitleOffset(appContext, track.dramaId, track.seriesId)
            .coerceIn(-SUBTITLE_OFFSET_LIMIT_MS, SUBTITLE_OFFSET_LIMIT_MS)
    }

    private fun persistSubtitleOffsetForCurrentTrack(offsetMs: Long) {
        val current = _state.value
        val track = current.playlist.getOrNull(current.currentIndex) ?: return
        if (track.seriesId.isBlank()) return
        DramaPlaybackProgressStore.saveSubtitleOffset(
            context = appContext,
            dramaId = track.dramaId,
            seriesId = track.seriesId,
            offsetMs = offsetMs
        )
    }

    private fun saveCurrentEpisodeProgress(force: Boolean = false) {
        val s = _state.value
        val track = s.playlist.getOrNull(s.currentIndex) ?: return
        val dramaId = track.dramaId?.trim().orEmpty()
        val seriesId = track.seriesId.trim()
        if (dramaId.isBlank() || seriesId.isBlank()) return

        val position = s.currentPosition.coerceAtLeast(0L)
        val duration = s.duration.coerceAtLeast(0L)
        if (!force && position < 3_000L) return

        val now = System.currentTimeMillis()
        val key = "$dramaId::$seriesId"
        if (!force && key == lastEpisodeProgressKey) {
            val timeDelta = now - lastEpisodeProgressSaveAt
            val positionDelta = kotlin.math.abs(position - lastEpisodeProgressPosition)
            if (timeDelta < 5_000L && positionDelta < 5_000L) return
        }
        lastEpisodeProgressSaveAt = now
        lastEpisodeProgressKey = key
        lastEpisodeProgressPosition = position

        scope.launch(Dispatchers.IO) {
            DramaPlaybackProgressStore.save(appContext, dramaId, seriesId, position, duration)
        }
    }

    private fun prepareRestoredCurrentTrack(autoPlay: Boolean) {
        val s = _state.value
        val playlist = s.playlist
        val index = s.currentIndex.coerceIn(0, (playlist.size - 1).coerceAtLeast(0))
        val fallbackTrack = s.currentUrl?.let { restoredUrl ->
            val restoredSeriesId = restoredUrl
                .removePrefix("remote://series/")
                .removePrefix("remote://")
                .takeIf { it.isNotBlank() }
                ?: restoredUrl
            TrackInfo(
                seriesId = restoredSeriesId,
                title = s.currentTitle,
                audioUrl = restoredUrl,
                coverUrl = s.currentCoverUrl
            )
        }
        val rawTrack = playlist.getOrNull(index) ?: fallbackTrack ?: return
        val track = canonicalTrackForEngineRestart(rawTrack, s.currentUrl)
        val startPosition = s.currentPosition.coerceAtLeast(0L)
        val loadSessionId = ++playbackLoadSessionCounter
        _state.value = _state.value.copy(
            isLoading = true,
            error = null,
            loadSessionId = loadSessionId
        )
        if (shouldBlockNetworkResource(track.audioUrl) || shouldBlockNetworkResource(track.subtitleUrl)) {
            stopForVpnResource()
            return
        }
        if (isRemoteTrack(track)) {
            val resolver = remoteTrackResolver
            if (resolver == null) {
                val fallback = fallbackRemoteTrack(track)
                if (fallback == null) {
                    _state.value = _state.value.copy(isLoading = false, error = "无法获取音频地址")
                    persistPlaybackSnapshot(force = true)
                } else {
                    play(
                        url = fallback.audioUrl,
                        title = fallback.title,
                        coverUrl = fallback.coverUrl,
                        subtitleUrl = fallback.subtitleUrl,
                        audioMimeType = fallback.mimeType,
                        autoPlay = autoPlay,
                        startPositionMs = startPosition,
                        initialDurationMs = s.duration.coerceAtLeast(0L),
                        loadSessionId = loadSessionId
                    )
                }
                return
            }
            resolveDownloadJob?.cancel()
            val restoreGeneration = ++playbackResolveGeneration
            _state.value = _state.value.copy(isLoading = true, error = null)
            resolveDownloadJob = scope.launch {
                val resolved = try {
                    withTimeoutOrNull(REMOTE_TRACK_RESOLVE_TIMEOUT_MS) {
                        withContext(Dispatchers.IO) { resolver.invoke(track) }
                    }
                } catch (error: Exception) {
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    null
                }
                if (!isStillTargetTrack(restoreGeneration, index, track)) return@launch
                val playableTrack = resolved
                    ?.takeIf { it.audioUrl.isNotBlank() && !isRemoteTrack(it) }
                    ?: fallbackRemoteTrack(track)
                if (playableTrack == null) {
                    stopForUnresolvedTrack("当前剧集音频地址获取超时或地址不可用")
                    return@launch
                }
                val currentPlaylist = _state.value.playlist.toMutableList()
                if (index !in currentPlaylist.indices || currentPlaylist[index].seriesId != track.seriesId) return@launch
                currentPlaylist[index] = mergeResolvedRemoteTrack(currentPlaylist[index], playableTrack)
                _state.value = _state.value.copy(playlist = currentPlaylist, currentIndex = index)
                play(
                    url = playableTrack.audioUrl,
                    title = playableTrack.title,
                    coverUrl = playableTrack.coverUrl,
                    subtitleUrl = null,
                    audioMimeType = playableTrack.mimeType,
                    autoPlay = autoPlay,
                    startPositionMs = startPosition,
                    initialDurationMs = s.duration.coerceAtLeast(0L),
                    loadSessionId = loadSessionId
                )
                remoteSubtitleResolver?.let { subtitleResolver ->
                    refreshRemoteSubtitleMetadata(track, index, loadSessionId, subtitleResolver)
                } ?: replaceCurrentSubtitleSource(null, "字幕刷新器未就绪")
            }
            return
        }
        if (track.audioUrl.startsWith("download://") && track.downloadTaskId != null && downloadTrackResolver != null) {
            resolveDownloadJob?.cancel()
            val restoreGeneration = ++playbackResolveGeneration
            _state.value = _state.value.copy(isLoading = true, error = null)
            resolveDownloadJob = scope.launch {
                val resolved = withContext(Dispatchers.IO) { downloadTrackResolver?.invoke(track) }
                if (!isStillTargetTrack(restoreGeneration, index, track)) return@launch
                if (resolved == null) {
                    stopForUnresolvedTrack("本地音频准备失败")
                    return@launch
                }
                val currentPlaylist = _state.value.playlist.toMutableList()
                if (index !in currentPlaylist.indices || currentPlaylist[index].seriesId != track.seriesId) return@launch
                currentPlaylist[index] = resolved
                _state.value = _state.value.copy(playlist = currentPlaylist, currentIndex = index)
                play(
                    url = resolved.audioUrl,
                    title = resolved.title,
                    coverUrl = resolved.coverUrl,
                    subtitleUrl = resolved.subtitleUrl,
                    audioMimeType = resolved.mimeType,
                    autoPlay = autoPlay,
                    startPositionMs = startPosition,
                    initialDurationMs = s.duration.coerceAtLeast(0L),
                    loadSessionId = loadSessionId
                )
            }
            return
        }
        play(
            url = track.audioUrl,
            title = track.title,
            coverUrl = track.coverUrl,
            subtitleUrl = track.subtitleUrl,
            audioMimeType = track.mimeType,
            autoPlay = autoPlay,
            startPositionMs = startPosition,
            initialDurationMs = s.duration.coerceAtLeast(0L),
            loadSessionId = loadSessionId
        )
    }

    private fun restorePersistedPlaybackState() {
        val json = prefs.getString(PREF_PLAYER_STATE, null) ?: return
        scope.launch(Dispatchers.IO) {
            val snapshot = runCatching {
                gson.fromJson(json, PersistedPlayerSnapshot::class.java)
            }.getOrNull() ?: return@launch
            val playlist = snapshot.playlist.filter { it.audioUrl.isNotBlank() }
            val safeIndex = if (playlist.isNotEmpty()) {
                snapshot.currentIndex.coerceIn(0, playlist.lastIndex)
            } else {
                0
            }
            val track = playlist.getOrNull(safeIndex)
            val currentUrl = snapshot.currentUrl ?: track?.audioUrl
            if (currentUrl.isNullOrBlank() && playlist.isEmpty()) return@launch
            val title = snapshot.currentTitle.ifBlank { track?.title.orEmpty() }
            val restoredDuration = snapshot.duration.coerceAtLeast(0L)
            val restoredPosition = if (restoredDuration > 0L) {
                snapshot.currentPosition.coerceIn(0L, restoredDuration)
            } else {
                snapshot.currentPosition.coerceAtLeast(0L)
            }

            withContext(Dispatchers.Main.immediate) {
                // 用户已主动开始新播放时，不再让旧快照覆盖当前状态。
                if (_state.value.currentUrl != null || _state.value.playlist.isNotEmpty()) return@withContext
                _state.value = _state.value.copy(
                    isPlaying = false,
                    currentPosition = restoredPosition,
                    duration = restoredDuration,
                    isLoading = false,
                    error = null,
                    currentTitle = title,
                    currentUrl = currentUrl,
                    currentCoverUrl = snapshot.currentCoverUrl ?: track?.coverUrl,
                    currentIndex = safeIndex,
                    playlist = playlist,
                    repeatMode = snapshot.repeatMode,
                    hasSubtitle = track?.subtitleUrl != null,
                    isSubtitleLoading = false,
                    subtitleError = null,
                    currentSubtitleText = "",
                    subtitleOffsetMs = track?.let(::readSavedSubtitleOffset) ?: 0L,
                    playbackSpeed = snapshot.playbackSpeed.coerceIn(0.5f, 3.0f),
                    timerMinutes = 0,
                    timerRemainingMs = 0L,
                    timerEpisodeTotal = 0,
                    timerEpisodeRemaining = 0
                )
                pendingRestoredPrepare = true
            }
        }
    }

    private fun persistPlaybackSnapshot(force: Boolean = false) {
        val s = _state.value
        val currentUrl = s.currentUrl ?: s.playlist.getOrNull(s.currentIndex)?.audioUrl
        if (currentUrl.isNullOrBlank() && s.playlist.isEmpty()) return
        val now = System.currentTimeMillis()
        if (!force && now - lastPersistAt < 2_000L) return
        lastPersistAt = now
        val rawPosition = if (activeHasMedia()) {
            activePositionMs()
        } else {
            s.currentPosition.coerceAtLeast(0L)
        }
        val duration = if (activeHasMedia()) {
            readEffectiveDuration()
        } else {
            s.duration.coerceAtLeast(0L)
        }
        val position = playerPositionToDisplayPosition(rawPosition, duration)
        val playlistForPersist = s.playlist.map { track ->
            if (track.downloadTaskId != null && track.audioUrl.startsWith("file:")) {
                track.copy(audioUrl = "download://${track.downloadTaskId}")
            } else {
                track
            }
        }
        val currentTrackForPersist = playlistForPersist.getOrNull(s.currentIndex)
        val currentUrlForPersist = if (currentTrackForPersist?.downloadTaskId != null) {
            currentTrackForPersist.audioUrl
        } else {
            currentUrl
        }
        val snapshot = PersistedPlayerSnapshot(
            playlist = playlistForPersist,
            currentIndex = s.currentIndex,
            currentPosition = position,
            duration = duration,
            currentTitle = s.currentTitle,
            currentUrl = currentUrlForPersist,
            currentCoverUrl = s.currentCoverUrl,
            repeatMode = s.repeatMode,
            playbackSpeed = s.playbackSpeed,
            updatedAt = now
        )
        prefs.edit().putString(PREF_PLAYER_STATE, gson.toJson(snapshot)).apply()
    }

    fun savePlaybackSnapshot() {
        persistPlaybackSnapshot(force = true)
    }

    fun release() {
        persistPlaybackSnapshot(force = true)
        stopPositionTracking()
        subtitleRefreshJob?.cancel()
        subtitleRefreshJob = null
        subtitleJob?.cancel()
        timerJob?.cancel()
        resolveDownloadJob?.cancel()
        durationProbeJob?.cancel()
        pauseBackgroundCacheForPlayback()
        tencentEngine.release()
        scope.cancel()
        if (exoPlayerDelegate.isInitialized()) {
            exoPlayerDelegate.value.release()
        }
    }

    fun isPlaying(): Boolean = activeIsPlaying()

    private companion object {
        private const val CACHE_RANGE_MIN_VISIBLE_FRACTION = 0.0005f
        private const val CACHE_RANGE_MERGE_TOLERANCE = 0.002f
        private const val CACHE_RANGE_SEEK_TOLERANCE = 0.0015f
        private const val MAX_RETAINED_CACHE_RANGE_KEYS = 24
        private const val PREFS_NAME = "miaowufm_player_state"
        private const val PREF_PLAYER_STATE = "last_player_state"
        private const val PREF_PLAYER_ENGINE = "player_engine"
        private const val REMOTE_TRACK_RESOLVE_TIMEOUT_MS = 14_000L
        private const val DETAIL_PRELOAD_BYTES = 768L * 1024L
        private const val BACKGROUND_CACHE_START_DELAY_MS = 1_500L
        private const val BACKGROUND_CACHE_MIN_HEADROOM_MS = 12_000L
        private const val BACKGROUND_CACHE_REFILL_GUARD_MS = 45_000L
        private const val BACKGROUND_CACHE_HEADROOM_POLL_MS = 300L
        private const val BACKGROUND_CACHE_HEADROOM_MAX_WAIT_MS = 30_000L
        private const val CACHE_NONZERO_SEEK_THRESHOLD_MS = 3_000L
        private const val SUBTITLE_OFFSET_LIMIT_MS = 30_000L
        private const val SUBTITLE_MIN_READABLE_MS = 2_500L
        val subtitleTimestampRegex = Regex("\\d{1,2}:\\d{2}:\\d{2}(?:[.,]\\d{1,3})?|\\d{1,2}:\\d{2}(?:[.,]\\d{1,3})?")
        val lrcTimestampRegex = Regex("\\[(\\d{1,2}:)?\\d{1,2}:\\d{1,2}(?:[.,]\\d{1,3})?\\]")
    }

}
