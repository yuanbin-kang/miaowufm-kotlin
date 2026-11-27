package com.miaowufm.player.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media.app.NotificationCompat.MediaStyle
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import com.miaowufm.player.MainActivity
import com.miaowufm.player.MiaoWuFMApp
import com.miaowufm.player.R
import com.miaowufm.player.data.api.RetrofitClient
import com.miaowufm.player.player.PlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.util.Locale
import com.miaowufm.player.ui.common.AppGlobalDialog

class PlaybackNotificationService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var observeJob: Job? = null
    private var mediaSession: MediaSessionCompat? = null
    private var lastNotificationKey: String = ""
    private var lastMetadataKey: String = ""
    private var foregroundStarted = false
    private val coverBitmapCache = LinkedHashMap<String, Bitmap>()
    private val loadingCoverUrls = mutableSetOf<String>()
    private var desktopSubtitleEnabled = false
    private val desktopSubtitleOverlay by lazy { DesktopSubtitleOverlay(this) }

    private val playerManager by lazy { (application as MiaoWuFMApp).playerManager }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        mediaSession = MediaSessionCompat(this, "MiaoWuFMPlayback").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = runPlayerCommand {
                    if (!playerManager.isPlaying()) playerManager.togglePlayPause()
                }

                override fun onPause() = runPlayerCommand {
                    if (playerManager.isPlaying()) playerManager.togglePlayPause()
                }

                override fun onSkipToPrevious() = runPlayerCommand { playerManager.prevTrack() }

                override fun onSkipToNext() = runPlayerCommand { playerManager.nextTrack() }

                override fun onRewind() = runPlayerCommand { seekBy(-REWIND_FORWARD_STEP_MS) }

                override fun onFastForward() = runPlayerCommand { seekBy(REWIND_FORWARD_STEP_MS) }

                override fun onStop() = runPlayerCommand {
                    playerManager.pause()
                    stopForegroundCompat(removeNotification = true)
                    stopSelf()
                }

                override fun onSeekTo(pos: Long) = runPlayerCommand {
                    val duration = playerManager.state.value.duration.coerceAtLeast(0L)
                    val safePos = if (duration > 0L) pos.coerceIn(0L, duration) else pos.coerceAtLeast(0L)
                    playerManager.seekTo(safePos)
                }

                override fun onCustomAction(action: String?, extras: Bundle?) = runPlayerCommand {
                    if (action == ACTION_TOGGLE_DESKTOP_SUBTITLE) {
                        toggleDesktopSubtitle()
                    }
                }
            })
            isActive = true
        }
        observePlayerState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY -> playerManager.togglePlayPause()
            ACTION_PREVIOUS -> playerManager.prevTrack()
            ACTION_NEXT -> playerManager.nextTrack()
            ACTION_REWIND_15 -> seekBy(-REWIND_FORWARD_STEP_MS)
            ACTION_FORWARD_15 -> seekBy(REWIND_FORWARD_STEP_MS)
            ACTION_TOGGLE_DESKTOP_SUBTITLE -> toggleDesktopSubtitle()
            ACTION_STOP -> {
                playerManager.pause()
                desktopSubtitleEnabled = false
                DesktopSubtitleStateStore.setEnabled(this, false)
                desktopSubtitleOverlay.hide()
                cancelSubtitleControlNotification()
                stopForegroundCompat(removeNotification = true)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SHOW, null -> Unit
        }
        render(playerManager.state.value, force = true)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        observeJob?.cancel()
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        desktopSubtitleOverlay.hide()
        cancelSubtitleControlNotification()
        serviceScope.cancel()
        super.onDestroy()
    }

    /**
     * MediaSessionCompat 的回调不保证一定运行在播放器主线程。
     * ExoPlayer 只能在创建它的主线程访问，通知栏/耳机按键等入口都统一切回主线程，避免偶发闪退。
     */
    private fun runPlayerCommand(block: () -> Unit) {
        serviceScope.launch {
            runCatching { block() }
        }
    }

    private fun observePlayerState() {
        observeJob?.cancel()
        observeJob = serviceScope.launch {
            playerManager.state.collectLatest { state -> render(state) }
        }
    }

    private fun render(state: PlayerState, force: Boolean = false) {
        if (state.currentUrl == null && state.currentTitle.isBlank()) return

        requestCoverBitmap(state.currentCoverUrl)
        updateMediaSessionState(state)
        syncDesktopSubtitleOverlay(state)

        val positionBucket = state.currentPosition / 1_000L
        val notificationKey = listOf(
            notificationTitle(state),
            notificationChapterTitle(state),
            state.currentCoverUrl.orEmpty(),
            state.isPlaying.toString(),
            state.isLoading.toString(),
            state.currentIndex.toString(),
            state.playlist.size.toString(),
            positionBucket.toString(),
            state.duration.toString(),
            state.error.orEmpty(),
            hasDesktopSubtitleAvailable(state).toString(),
            desktopSubtitleEnabled.toString()
        ).joinToString("|")

        if (!force && notificationKey == lastNotificationKey) return
        lastNotificationKey = notificationKey

        val notification = runCatching { buildNotification(state) }.getOrNull() ?: return
        runCatching {
            if (!foregroundStarted) {
                startForegroundCompat(notification)
                foregroundStarted = true
            } else {
                val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.notify(NOTIFICATION_ID, notification)
            }
        }.onFailure { foregroundStarted = false }

        updateSubtitleControlNotification(state)
    }

    private fun updateMediaSessionState(state: PlayerState) {
        val playbackActions = PlaybackStateCompat.ACTION_PLAY or
                PlaybackStateCompat.ACTION_PAUSE or
                PlaybackStateCompat.ACTION_PLAY_PAUSE or
                PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                PlaybackStateCompat.ACTION_REWIND or
                PlaybackStateCompat.ACTION_FAST_FORWARD or
                PlaybackStateCompat.ACTION_STOP or
                PlaybackStateCompat.ACTION_SEEK_TO

        val playbackState = when {
            state.isLoading -> PlaybackStateCompat.STATE_BUFFERING
            state.isPlaying -> PlaybackStateCompat.STATE_PLAYING
            else -> PlaybackStateCompat.STATE_PAUSED
        }

        runCatching {
            val stateBuilder = PlaybackStateCompat.Builder()
                .setActions(playbackActions)
                .setState(
                    playbackState,
                    state.currentPosition.coerceAtLeast(0L),
                    if (state.isPlaying) state.playbackSpeed else 0f
                )

            if (hasDesktopSubtitleAvailable(state)) {
                stateBuilder.addCustomAction(
                    PlaybackStateCompat.CustomAction.Builder(
                        ACTION_TOGGLE_DESKTOP_SUBTITLE,
                        if (desktopSubtitleEnabled) "关闭桌面字幕" else "打开桌面字幕",
                        R.drawable.ic_webicon_desktop_subtitle
                    ).build()
                )
            }

            mediaSession?.setPlaybackState(stateBuilder.build())
        }

        val metadataKey = listOf(
            notificationTitle(state),
            notificationChapterTitle(state),
            state.currentCoverUrl.orEmpty(),
            state.duration.coerceAtLeast(0L).toString()
        ).joinToString("|")
        if (metadataKey != lastMetadataKey) {
            lastMetadataKey = metadataKey
            val metadataBuilder = MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, notificationTitle(state))
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, notificationChapterTitle(state))
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, state.duration.coerceAtLeast(0L))

            currentCoverBitmap(state)?.let { cover ->
                metadataBuilder
                    .putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, cover)
                    .putBitmap(MediaMetadataCompat.METADATA_KEY_ART, cover)
                    .putBitmap(MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON, cover)
            }

            runCatching { mediaSession?.setMetadata(metadataBuilder.build()) }
        }
    }

    private fun buildNotification(state: PlayerState): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            REQUEST_OPEN_APP,
            openAppIntent,
            pendingIntentFlags()
        )

        val playPauseIcon = if (state.isPlaying) R.drawable.ic_webicon_pause else R.drawable.ic_webicon_play
        val playPauseTitle = if (state.isPlaying) "暂停" else "播放"

        val compactActionIndexes = if (hasDesktopSubtitleAvailable(state) && shouldPrioritizeSubtitleActionInCompactView()) {
            intArrayOf(0, 1, 3)
        } else {
            intArrayOf(0, 1, 2)
        }
        val mediaStyle = MediaStyle()
            .setShowActionsInCompactView(*compactActionIndexes)
        mediaSession?.sessionToken?.let { token -> mediaStyle.setMediaSession(token) }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_miaowu_player)
            .setContentTitle(notificationTitle(state))
            .setContentText(notificationText(state))
            .setSubText(notificationStatusText(state))
            .setContentIntent(contentIntent)
            .setDeleteIntent(serviceIntent(ACTION_STOP, REQUEST_STOP))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setOngoing(state.isPlaying)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setColorized(false)
            .addAction(mediaAction(R.drawable.ic_webicon_skip_previous, "上一集", ACTION_PREVIOUS, REQUEST_PREVIOUS))
            .addAction(mediaAction(playPauseIcon, playPauseTitle, ACTION_TOGGLE_PLAY, REQUEST_TOGGLE_PLAY))
            .addAction(mediaAction(R.drawable.ic_webicon_skip_next, "下一集", ACTION_NEXT, REQUEST_NEXT))
            .setStyle(mediaStyle)

        if (hasDesktopSubtitleAvailable(state)) {
            val subtitleIcon = R.drawable.ic_webicon_desktop_subtitle
            val subtitleTitle = if (desktopSubtitleEnabled) "关闭桌面字幕" else "打开桌面字幕"
            builder.addAction(mediaAction(subtitleIcon, subtitleTitle, ACTION_TOGGLE_DESKTOP_SUBTITLE, REQUEST_DESKTOP_SUBTITLE))
        }

        builder.addAction(mediaAction(R.drawable.ic_webicon_close, "关闭", ACTION_STOP, REQUEST_STOP))

        currentCoverBitmap(state)?.let { cover -> builder.setLargeIcon(cover) }

        if (state.duration > 0L) {
            builder.setProgress(
                state.duration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                state.currentPosition.coerceIn(0L, state.duration).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                false
            )
        } else {
            builder.setProgress(0, 0, false)
        }

        return builder.build()
    }

    /**
     * MIUI / HyperOS 等系统播放器可能隐藏 MediaSession 自定义动作。
     * 这里额外提供一个普通通知按钮作为兜底，保证所有机型都能从下滑栏开关桌面字幕。
     */
    private fun updateSubtitleControlNotification(state: PlayerState) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!hasDesktopSubtitleAvailable(state)) {
            manager.cancel(SUBTITLE_CONTROL_NOTIFICATION_ID)
            return
        }

        val title = if (desktopSubtitleEnabled) "桌面字幕已开启" else "桌面字幕未开启"
        val actionTitle = if (desktopSubtitleEnabled) "关闭桌面字幕" else "打开桌面字幕"
        val actionIcon = R.drawable.ic_webicon_desktop_subtitle

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_miaowu_player)
            .setContentTitle(title)
            .setContentText(actionTitle)
            .setContentIntent(openAppPendingIntent())
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setOngoing(false)
            .setColorized(false)
            .addAction(
                NotificationCompat.Action.Builder(
                    actionIcon,
                    actionTitle,
                    serviceIntent(ACTION_TOGGLE_DESKTOP_SUBTITLE, REQUEST_DESKTOP_SUBTITLE_FALLBACK)
                ).build()
            )
            .build()

        runCatching {
            manager.notify(SUBTITLE_CONTROL_NOTIFICATION_ID, notification)
        }
    }

    private fun cancelSubtitleControlNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(SUBTITLE_CONTROL_NOTIFICATION_ID)
    }

    private fun mediaAction(
        iconRes: Int,
        title: String,
        action: String,
        requestCode: Int,
    ): NotificationCompat.Action {
        return NotificationCompat.Action.Builder(
            iconRes,
            title,
            serviceIntent(action, requestCode)
        ).build()
    }

    private fun seekBy(deltaMs: Long) {
        val state = playerManager.state.value
        val current = state.currentPosition.coerceAtLeast(0L)
        val duration = state.duration.coerceAtLeast(0L)
        val target = if (duration > 0L) {
            (current + deltaMs).coerceIn(0L, duration)
        } else {
            (current + deltaMs).coerceAtLeast(0L)
        }
        playerManager.seekTo(target)
    }

    private fun openAppPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(this, REQUEST_OPEN_APP, intent, pendingIntentFlags())
    }

    private fun currentCoverBitmap(state: PlayerState): Bitmap? {
        val coverUrl = state.currentCoverUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return coverBitmapCache[coverUrl]
    }

    private fun requestCoverBitmap(url: String?) {
        val coverUrl = url?.trim()?.takeIf { it.isNotBlank() } ?: return
        if (coverBitmapCache.containsKey(coverUrl) || loadingCoverUrls.contains(coverUrl)) return
        loadingCoverUrls.add(coverUrl)

        serviceScope.launch(Dispatchers.IO) {
            val bitmap = loadCoverBitmap(coverUrl)
            withContext(Dispatchers.Main) {
                loadingCoverUrls.remove(coverUrl)
                if (bitmap != null) {
                    cacheCoverBitmap(coverUrl, bitmap)
                    if (playerManager.state.value.currentCoverUrl?.trim() == coverUrl) {
                        lastNotificationKey = ""
                        lastMetadataKey = ""
                        render(playerManager.state.value, force = true)
                    }
                }
            }
        }
    }

    private fun loadCoverBitmap(url: String): Bitmap? {
        return try {
            val bytes = when {
                url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true) -> {
                    val request = Request.Builder()
                        .url(url)
                        .header("User-Agent", "okhttp/4.12.0")
                        .build()
                    RetrofitClient.okHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@use null
                        val body = response.body ?: return@use null
                        readBitmapBytes(body.byteStream(), MAX_COVER_BYTES)
                    }
                }
                else -> contentResolver.openInputStream(Uri.parse(url)).use { input ->
                    input?.let { readBitmapBytes(it, MAX_COVER_BYTES) }
                }
            } ?: return null
            decodeCoverBitmap(bytes)
        } catch (_: Throwable) {
            null
        }
    }

    private fun readBitmapBytes(input: java.io.InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream(maxBytes.coerceAtMost(64 * 1024))
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (total < maxBytes) {
            val read = input.read(buffer, 0, minOf(buffer.size, maxBytes - total))
            if (read <= 0) break
            output.write(buffer, 0, read)
            total += read
        }
        return output.toByteArray()
    }

    private fun decodeCoverBitmap(bytes: ByteArray): Bitmap? {
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while ((bounds.outWidth / sampleSize) > MAX_COVER_SIZE || (bounds.outHeight / sampleSize) > MAX_COVER_SIZE) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize.coerceAtLeast(1)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private fun cacheCoverBitmap(url: String, bitmap: Bitmap) {
        coverBitmapCache[url] = bitmap
        while (coverBitmapCache.size > 8) {
            val firstKey = coverBitmapCache.keys.firstOrNull() ?: break
            coverBitmapCache.remove(firstKey)
        }
    }

    private fun toggleDesktopSubtitle() {
        val state = playerManager.state.value
        if (!hasDesktopSubtitleAvailable(state)) {
            desktopSubtitleEnabled = false
            DesktopSubtitleStateStore.setEnabled(this, false)
            desktopSubtitleOverlay.hide()
            lastNotificationKey = ""
            render(state, force = true)
            return
        }

        if (desktopSubtitleEnabled) {
            desktopSubtitleEnabled = false
            DesktopSubtitleStateStore.setEnabled(this, false)
            desktopSubtitleOverlay.hide()
        } else {
            if (!desktopSubtitleOverlay.canDrawOverlays()) {
                requestDesktopSubtitleOverlayPermission()
            } else {
                desktopSubtitleEnabled = true
                DesktopSubtitleStateStore.setEnabled(this, true)
                desktopSubtitleOverlay.showOrUpdate(desktopSubtitleText(state), state.isPlaying)
            }
        }
        lastNotificationKey = ""
        render(playerManager.state.value, force = true)
    }

    private fun syncDesktopSubtitleOverlay(state: PlayerState) {
        if (!hasDesktopSubtitleAvailable(state)) {
            if (desktopSubtitleEnabled) desktopSubtitleEnabled = false
            DesktopSubtitleStateStore.setEnabled(this, false)
            desktopSubtitleOverlay.hide()
            return
        }
        if (desktopSubtitleEnabled) {
            if (desktopSubtitleOverlay.canDrawOverlays()) {
                desktopSubtitleOverlay.showOrUpdate(desktopSubtitleText(state), state.isPlaying)
            } else {
                desktopSubtitleEnabled = false
                DesktopSubtitleStateStore.setEnabled(this, false)
                desktopSubtitleOverlay.hide()
            }
        }
    }

    private fun hasDesktopSubtitleAvailable(state: PlayerState): Boolean {
        val trackHasSubtitle = !currentTrack(state)?.subtitleUrl.isNullOrBlank()
        return trackHasSubtitle ||
            state.hasSubtitle ||
            state.isSubtitleLoading ||
            state.currentSubtitleText.isNotBlank()
    }

    private fun desktopSubtitleText(state: PlayerState): String {
        return when {
            state.currentSubtitleText.isNotBlank() -> state.currentSubtitleText
            state.isSubtitleLoading -> "字幕加载中..."
            state.subtitleError != null -> state.subtitleError.orEmpty()
            else -> ""
        }
    }

    private fun requestDesktopSubtitleOverlayPermission() {
        AppGlobalDialog.show("请先允许喵呜FM显示在其他应用上层")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { startActivity(intent) }
        }
    }

    private fun currentTrack(state: PlayerState) = state.playlist.getOrNull(state.currentIndex)

    private fun notificationTitle(state: PlayerState): String {
        val track = currentTrack(state)
        return track?.dramaName?.trim()?.takeIf { it.isNotBlank() }
            ?: state.currentTitle.ifBlank { "喵呜FM" }
    }

    private fun notificationChapterTitle(state: PlayerState): String {
        val track = currentTrack(state)
        return track?.title?.trim()?.takeIf { it.isNotBlank() }
            ?: state.currentTitle.ifBlank { "当前剧集" }
    }

    private fun notificationText(state: PlayerState): String {
        val chapter = notificationChapterTitle(state)
        val status = notificationStatusText(state)
        val indexText = if (state.playlist.isNotEmpty()) "${state.currentIndex + 1}/${state.playlist.size}" else ""
        return listOf(chapter, indexText, status).filter { it.isNotBlank() }.joinToString(" · ")
    }

    private fun notificationStatusText(state: PlayerState): String {
        return when {
            state.error != null -> "播放失败：${state.error}"
            state.isLoading -> "正在缓冲"
            state.isPlaying -> "正在播放"
            else -> "已暂停"
        }
    }

    private fun playbackTimeText(state: PlayerState): String {
        if (state.duration <= 0L) return "--:-- / --:--"
        return "${formatDuration(state.currentPosition)} / ${formatDuration(state.duration)}"
    }

    private fun formatDuration(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    private fun shouldPrioritizeSubtitleActionInCompactView(): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase(Locale.US)
        val brand = Build.BRAND.orEmpty().lowercase(Locale.US)
        return manufacturer.contains("xiaomi") ||
            manufacturer.contains("redmi") ||
            manufacturer.contains("poco") ||
            brand.contains("xiaomi") ||
            brand.contains("redmi") ||
            brand.contains("poco")
    }

    private fun serviceIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, PlaybackNotificationService::class.java).setAction(action)
        return PendingIntent.getService(this, requestCode, intent, pendingIntentFlags())
    }

    private fun pendingIntentFlags(): Int = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat(removeNotification: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(if (removeNotification) STOP_FOREGROUND_REMOVE else STOP_FOREGROUND_DETACH)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(removeNotification)
        }
        foregroundStarted = false
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "喵呜FM播放栏",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "显示喵呜FM系统播放器和桌面字幕控制"
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "miaowufm_playback"
        private const val NOTIFICATION_ID = 2301
        private const val SUBTITLE_CONTROL_NOTIFICATION_ID = 2302
        private const val MAX_COVER_BYTES = 5 * 1024 * 1024
        private const val MAX_COVER_SIZE = 512

        private const val ACTION_SHOW = "com.miaowufm.player.action.SHOW_PLAYBACK_NOTIFICATION"
        private const val ACTION_TOGGLE_PLAY = "com.miaowufm.player.action.TOGGLE_PLAY"
        private const val ACTION_PREVIOUS = "com.miaowufm.player.action.PREVIOUS"
        private const val ACTION_NEXT = "com.miaowufm.player.action.NEXT"
        private const val ACTION_REWIND_15 = "com.miaowufm.player.action.REWIND_15"
        private const val ACTION_FORWARD_15 = "com.miaowufm.player.action.FORWARD_15"
        private const val ACTION_TOGGLE_DESKTOP_SUBTITLE = "com.miaowufm.player.action.TOGGLE_DESKTOP_SUBTITLE"
        private const val ACTION_STOP = "com.miaowufm.player.action.STOP"

        private const val REQUEST_OPEN_APP = 100
        private const val REQUEST_TOGGLE_PLAY = 101
        private const val REQUEST_PREVIOUS = 102
        private const val REQUEST_NEXT = 104
        private const val REQUEST_STOP = 104
        private const val REQUEST_DESKTOP_SUBTITLE = 105
        private const val REQUEST_REWIND_15 = 106
        private const val REQUEST_FORWARD_15 = 107
        private const val REQUEST_DESKTOP_SUBTITLE_FALLBACK = 108
        private const val REWIND_FORWARD_STEP_MS = 15_000L

        fun show(context: Context) {
            val intent = Intent(context, PlaybackNotificationService::class.java).setAction(ACTION_SHOW)
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }
    }
}
