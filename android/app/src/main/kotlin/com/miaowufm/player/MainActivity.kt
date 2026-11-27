package com.miaowufm.player

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Uri
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.miaowufm.player.notification.DesktopSubtitleOverlay
import com.miaowufm.player.notification.DesktopSubtitleStateStore
import com.miaowufm.player.player.TencentAudioEngine
import com.ryanheise.audioservice.AudioServiceActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodChannel
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.NetworkInterface
import java.nio.charset.Charset
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class MainActivity : AudioServiceActivity() {
    companion object {
        private const val CHANNEL = "com.miaowufm.player/platform"
        private const val TENCENT_CHANNEL = "com.miaowufm.player/tencent_audio"
        private const val TENCENT_EVENTS = "com.miaowufm.player/tencent_audio/events"

        /**
         * 新版漫画阅读页的键位通道（与 UI_REVERSE_ENGINEERING 前端一致）。
         *
         * 原版 ReadActivity 在 `this.U`（设置里的「音量键翻页」）为真且
         * action == ACTION_DOWN 时拦下音量键：25(下) → 下一页，24(上) → 上一页，
         * 否则放行给系统调音量。Flutter 侧拿不到音量键事件，所以复刻同一个入口：
         * 开关状态由 Dart 通过 `setVolumePage` 同步过来，命中时把 keyCode 回传，
         * 由 ReadPage 执行「暂停自动阅读 + 翻页」。
         * 同时提供 `batteryPercent` 供阅读页右上角阅读信息胶囊显示电量
         * （等价原版 BATTERY_CHANGED receiver 的 N0 字段）。
         */
        private const val COMIC_KEY_CHANNEL = "mccms_clone/keys"
        private const val DEVICE_ID_SALT = "MiaoWuFM.DeviceId.AndroidIdOnly.V1"
        private const val VISITOR_PREFS = "miaowu_visitor_id_feature"
        private const val VISITOR_KEY = "visitor_id"
        private const val DOWNLOAD_KEY_ALIAS = "miaowufm_download_audio_key_v1"
        private const val DOWNLOAD_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val DOWNLOAD_GCM_TAG_BITS = 128
        private val DOWNLOAD_MAGIC = byteArrayOf(
            'M'.code.toByte(), 'W'.code.toByte(), 'F'.code.toByte(), 'M'.code.toByte(),
            'E'.code.toByte(), 'N'.code.toByte(), 'C'.code.toByte(), '1'.code.toByte()
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkLaunchWindow = usesDarkLaunchWindow()
        window.setBackgroundDrawableResource(
            if (darkLaunchWindow) R.drawable.launch_window_first_layer_dark
            else R.drawable.launch_window_first_layer_light
        )
    }

    private fun usesDarkLaunchWindow(): Boolean {
        val mode = getSharedPreferences("FlutterSharedPreferences", Context.MODE_PRIVATE)
            .getString("flutter.miaowu_settings.theme_mode", "浅色")
            ?: "浅色"
        return when (mode) {
            "深色" -> true
            "跟随系统" ->
                resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                    Configuration.UI_MODE_NIGHT_YES
            else -> false
        }
    }


    private var tencentAudioEngine: TencentAudioEngine? = null
    private var tencentEventSink: EventChannel.EventSink? = null
    private var readerVolumeEventSink: EventChannel.EventSink? = null
    private var desktopSubtitleEventSink: EventChannel.EventSink? = null
    private var desktopSubtitleOverlay: DesktopSubtitleOverlay? = null
    @Volatile private var readerVolumeKeysEnabled = false

    /** 新版漫画阅读页的「音量键翻页」开关（对应原版 ReadActivity.U，默认关闭）。 */
    @Volatile private var comicVolumePageEnabled = false

    /** 新版漫画阅读页的键位通道，供 dispatchKeyEvent 回传 keyCode。 */
    private var comicKeyChannel: MethodChannel? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        comicKeyChannel =
            MethodChannel(flutterEngine.dartExecutor.binaryMessenger, COMIC_KEY_CHANNEL)
                .also { channel ->
                    channel.setMethodCallHandler { call, result ->
                        when (call.method) {
                            "setVolumePage" -> {
                                comicVolumePageEnabled = call.arguments == true
                                result.success(null)
                            }
                            // 原版 ReadActivity.N0：电量百分比，-1 表示未知。
                            // 原版靠 BATTERY_CHANGED receiver 被动收广播；这里按需查询。
                            // Android 14（targetSdk 34+）对动态注册的 receiver 强制要求
                            // RECEIVER_EXPORTED / RECEIVER_NOT_EXPORTED 标记，用 receiver
                            // 收 ACTION_BATTERY_CHANGED 会抛 SecurityException 让整次调用
                            // 变成 PlatformException，所以直接读 BatteryManager 属性。
                            "batteryPercent" -> {
                                val manager = getSystemService(
                                    android.os.BatteryManager::class.java,
                                )
                                val percent = manager?.getIntProperty(
                                    android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY,
                                ) ?: -1
                                result.success(if (percent in 0..100) percent else -1)
                            }
                            else -> result.notImplemented()
                        }
                    }
                }

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "setSystemBarsAppearance" -> {
                        val statusDarkBackground =
                            call.argument<Boolean>("statusDarkBackground") ?: false
                        val navigationDarkBackground =
                            call.argument<Boolean>("navigationDarkBackground") ?: false
                        applySystemBarsAppearance(
                            statusDarkBackground = statusDarkBackground,
                            navigationDarkBackground = navigationDarkBackground,
                        )
                        result.success(null)
                    }
                    "getIdentity" -> {
                        try {
                            result.success(getIdentity())
                        } catch (error: Exception) {
                            result.error("IDENTITY_ERROR", error.message, null)
                        }
                    }
                    "getEnvironmentDiagnostics" -> {
                        Thread {
                            try {
                                val snapshot = DiagnosticsPlatform.environment(applicationContext)
                                runOnUiThread { result.success(snapshot) }
                            } catch (error: Exception) {
                                runOnUiThread {
                                    result.error("ENV_DIAGNOSTICS_ERROR", error.message, null)
                                }
                            }
                        }.start()
                    }
                    "getNetworkDiagnosticsEnvironment" -> {
                        Thread {
                            try {
                                val snapshot = DiagnosticsPlatform.network(applicationContext)
                                runOnUiThread { result.success(snapshot) }
                            } catch (error: Exception) {
                                runOnUiThread {
                                    result.error("NETWORK_DIAGNOSTICS_ERROR", error.message, null)
                                }
                            }
                        }.start()
                    }
                    "getLegacySettings" -> {
                        result.success(getLegacySettings())
                    }
                    "getLegacyLocalLibrary" -> {
                        try {
                            val drama = getSharedPreferences("miaowufm_local_drama_library", Context.MODE_PRIVATE)
                            val book = getSharedPreferences("miaowufm_local_book_library", Context.MODE_PRIVATE)
                            val comic = getSharedPreferences("miaowufm_comic_history", Context.MODE_PRIVATE)
                            result.success(
                                mapOf(
                                    "dramaFavoritesJson" to (drama.getString("favorites_json", "[]") ?: "[]"),
                                    "dramaPlaybackJson" to (drama.getString("playback_json", "[]") ?: "[]"),
                                    "bookFavoritesJson" to (book.getString("favorites_json", "[]") ?: "[]"),
                                    "bookReadHistoryJson" to (book.getString("read_history_json", "[]") ?: "[]"),
                                    "comicReadHistoryJson" to (comic.getString("records", "[]") ?: "[]"),
                                    "comicFavoriteIds" to comic.getStringSet("favorite_ids", emptySet()).orEmpty().toList()
                                )
                            )
                        } catch (error: Exception) {
                            result.error("LEGACY_LIBRARY_ERROR", error.message, null)
                        }
                    }
                    "getBuildInfo" -> {
                        result.success(
                            mapOf(
                                "applicationId" to BuildConfig.APPLICATION_ID,
                                "versionCode" to BuildConfig.VERSION_CODE,
                                "versionName" to BuildConfig.VERSION_NAME,
                                "buildType" to BuildConfig.BUILD_TYPE,
                                "flavor" to BuildConfig.FLAVOR,
                                "hasTencentPlayer" to BuildConfig.HAS_TENCENT_PLAYER,
                                "tencentLicenseConfigured" to ensureTencentAudioEngine().isConfigured
                            )
                        )
                    }
                    "shareText" -> {
                        val text = call.argument<String>("text")?.trim().orEmpty()
                        val title = call.argument<String>("title")?.trim().orEmpty()
                        if (text.isEmpty()) {
                            result.error("EMPTY_SHARE_TEXT", "Share text is empty.", null)
                        } else {
                            try {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                startActivity(
                                    Intent.createChooser(
                                        intent,
                                        title.ifEmpty { "分享" }
                                    )
                                )
                                result.success(true)
                            } catch (error: Exception) {
                                result.error("SHARE_ERROR", error.message, null)
                            }
                        }
                    }
                    "saveImageToGallery" -> {
                        val bytes = call.argument<ByteArray>("bytes")
                        val fileName = call.argument<String>("fileName")
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                            ?: "miaowufm_image_${System.currentTimeMillis()}.png"
                        if (bytes == null || bytes.isEmpty()) {
                            result.error("EMPTY_IMAGE", "Image bytes are empty.", null)
                        } else {
                            try {
                                result.success(saveImageToGallery(bytes, fileName))
                            } catch (error: Exception) {
                                result.error("SAVE_IMAGE_ERROR", error.message, null)
                            }
                        }
                    }
                    "setReaderBrightness" -> {
                        val brightness = call.argument<Number>("brightness")?.toFloat() ?: -1f
                        window.attributes = window.attributes.apply {
                            screenBrightness = if (brightness < 0f) -1f else brightness.coerceIn(0.05f, 1f)
                        }
                        result.success(null)
                    }
                    "setReaderVolumeKeysEnabled" -> {
                        readerVolumeKeysEnabled = call.argument<Boolean>("enabled") ?: false
                        result.success(null)
                    }
                    "decodeText" -> {
                        val bytes = call.argument<ByteArray>("bytes")
                        val charsetName = call.argument<String>("charset")
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                            ?: "GB18030"
                        if (bytes == null) {
                            result.error("EMPTY_TEXT_BYTES", "Text bytes are missing.", null)
                        } else {
                            try {
                                result.success(String(bytes, Charset.forName(charsetName)))
                            } catch (error: Exception) {
                                result.error("TEXT_DECODE_ERROR", error.message, null)
                            }
                        }
                    }
                    "desktopSubtitleCanDraw" -> {
                        result.success(ensureDesktopSubtitleOverlay().canDrawOverlays())
                    }
                    "desktopSubtitleRequestPermission" -> {
                        try {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:$packageName")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            startActivity(intent)
                            result.success(true)
                        } catch (error: Exception) {
                            result.error("OVERLAY_PERMISSION_ERROR", error.message, null)
                        }
                    }
                    "desktopSubtitleGetEnabled" -> {
                        result.success(
                            DesktopSubtitleStateStore.isEnabled(applicationContext) &&
                                ensureDesktopSubtitleOverlay().canDrawOverlays()
                        )
                    }
                    "desktopSubtitleSetEnabled" -> {
                        val enabled = call.argument<Boolean>("enabled") ?: false
                        val overlay = ensureDesktopSubtitleOverlay()
                        if (enabled && !overlay.canDrawOverlays()) {
                            DesktopSubtitleStateStore.setEnabled(applicationContext, false)
                            result.success(false)
                        } else {
                            DesktopSubtitleStateStore.setEnabled(applicationContext, enabled)
                            if (!enabled) overlay.hide()
                            result.success(enabled)
                        }
                    }
                    "desktopSubtitleUpdate" -> {
                        val text = call.argument<String>("text").orEmpty()
                        val playing = call.argument<Boolean>("isPlaying") ?: false
                        val overlay = ensureDesktopSubtitleOverlay()
                        val enabled = DesktopSubtitleStateStore.isEnabled(applicationContext)
                        if (enabled && overlay.canDrawOverlays()) {
                            overlay.showOrUpdate(text, playing)
                            result.success(true)
                        } else {
                            overlay.hide()
                            result.success(false)
                        }
                    }
                    "desktopSubtitleHide" -> {
                        ensureDesktopSubtitleOverlay().hide()
                        result.success(null)
                    }
                    "isEncryptedDownloadFile" -> {
                        val path = call.argument<String>("path").orEmpty()
                        try {
                            result.success(isEncryptedDownloadFile(requirePrivateFile(path)))
                        } catch (error: Exception) {
                            result.error("DOWNLOAD_FILE_CHECK_ERROR", error.message, null)
                        }
                    }
                    "encryptDownloadFile" -> {
                        val sourcePath = call.argument<String>("sourcePath").orEmpty()
                        val targetPath = call.argument<String>("targetPath").orEmpty()
                        Thread {
                            try {
                                val source = requirePrivateFile(sourcePath)
                                val target = requirePrivateFile(targetPath)
                                encryptDownloadFile(source, target)
                                runOnUiThread { result.success(target.absolutePath) }
                            } catch (error: Exception) {
                                runOnUiThread {
                                    result.error("DOWNLOAD_ENCRYPT_ERROR", error.message, null)
                                }
                            }
                        }.start()
                    }
                    "decryptDownloadFile" -> {
                        val sourcePath = call.argument<String>("sourcePath").orEmpty()
                        val targetPath = call.argument<String>("targetPath").orEmpty()
                        Thread {
                            try {
                                val source = requirePrivateFile(sourcePath)
                                val target = requirePrivateFile(targetPath)
                                decryptDownloadFile(source, target)
                                runOnUiThread { result.success(target.absolutePath) }
                            } catch (error: Exception) {
                                runOnUiThread {
                                    result.error("DOWNLOAD_DECRYPT_ERROR", error.message, null)
                                }
                            }
                        }.start()
                    }
                    else -> result.notImplemented()
                }
            }

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, TENCENT_CHANNEL)
            .setMethodCallHandler { call, result ->
                try {
                    when (call.method) {
                        "getCapabilities" -> {
                            val engine = ensureTencentAudioEngine()
                            result.success(
                                mapOf(
                                    "available" to engine.isConfigured,
                                    "included" to BuildConfig.HAS_TENCENT_PLAYER,
                                    "flavor" to BuildConfig.FLAVOR
                                )
                            )
                        }
                        "prepare" -> {
                            val url = call.argument<String>("url").orEmpty()
                            val rawHeaders = call.argument<Map<String, Any?>>("headers").orEmpty()
                            val headers = rawHeaders.mapValues { (_, value) -> value?.toString().orEmpty() }
                            val autoPlay = call.argument<Boolean>("autoPlay") ?: false
                            val startPositionMs = call.argument<Number>("startPositionMs")?.toLong() ?: 0L
                            val speed = call.argument<Number>("speed")?.toFloat() ?: 1f
                            result.success(
                                ensureTencentAudioEngine().prepare(
                                    url = url,
                                    headers = headers,
                                    autoPlay = autoPlay,
                                    startPositionMs = startPositionMs,
                                    speed = speed
                                )
                            )
                        }
                        "play" -> {
                            ensureTencentAudioEngine().play()
                            result.success(null)
                        }
                        "pause" -> {
                            ensureTencentAudioEngine().pause()
                            result.success(null)
                        }
                        "seekTo" -> {
                            ensureTencentAudioEngine().seekTo(
                                call.argument<Number>("positionMs")?.toLong() ?: 0L
                            )
                            result.success(null)
                        }
                        "setSpeed" -> {
                            ensureTencentAudioEngine().setSpeed(
                                call.argument<Number>("speed")?.toFloat() ?: 1f
                            )
                            result.success(null)
                        }
                        "stop" -> {
                            ensureTencentAudioEngine().stop(
                                clearMedia = call.argument<Boolean>("clearMedia") ?: true
                            )
                            result.success(null)
                        }
                        "getState" -> {
                            val engine = ensureTencentAudioEngine()
                            result.success(
                                mapOf(
                                    "isPlaying" to engine.isPlaying(),
                                    "hasMedia" to engine.hasMedia(),
                                    "isBuffering" to engine.isBuffering(),
                                    "positionMs" to engine.positionMs(),
                                    "durationMs" to engine.durationMs(),
                                    "shouldResumeAfterSeek" to engine.shouldResumeAfterSeek()
                                )
                            )
                        }
                        "release" -> {
                            tencentAudioEngine?.release()
                            tencentAudioEngine = null
                            result.success(null)
                        }
                        else -> result.notImplemented()
                    }
                } catch (error: Exception) {
                    result.error("TENCENT_PLAYER_ERROR", error.message, null)
                }
            }

        EventChannel(flutterEngine.dartExecutor.binaryMessenger, TENCENT_EVENTS)
            .setStreamHandler(object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                    tencentEventSink = events
                }

                override fun onCancel(arguments: Any?) {
                    tencentEventSink = null
                }
            })

        EventChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            "com.miaowufm.player/reader_volume"
        ).setStreamHandler(object : EventChannel.StreamHandler {
            override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                readerVolumeEventSink = events
            }

            override fun onCancel(arguments: Any?) {
                readerVolumeEventSink = null
            }
        })

        EventChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            "com.miaowufm.player/desktop_subtitle/events"
        ).setStreamHandler(object : EventChannel.StreamHandler {
            override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                desktopSubtitleEventSink = events
            }

            override fun onCancel(arguments: Any?) {
                desktopSubtitleEventSink = null
            }
        })
    }


    private fun applySystemBarsAppearance(
        statusDarkBackground: Boolean,
        navigationDarkBackground: Boolean,
    ) {
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        var flags = window.decorView.systemUiVisibility
        flags = if (statusDarkBackground) {
            flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
        } else {
            flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        flags = if (navigationDarkBackground) {
            flags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
        } else {
            flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        window.decorView.systemUiVisibility = flags
    }

    private fun ensureDesktopSubtitleOverlay(): DesktopSubtitleOverlay {
        desktopSubtitleOverlay?.let { return it }
        return DesktopSubtitleOverlay(applicationContext) { action ->
            runOnUiThread {
                if (action == DesktopSubtitleOverlay.ACTION_CLOSE) {
                    DesktopSubtitleStateStore.setEnabled(applicationContext, false)
                }
                desktopSubtitleEventSink?.success(action)
            }
        }.also { desktopSubtitleOverlay = it }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // 新版漫画阅读页：音量键翻页。语义与原版 ReadActivity.U() 对齐——
        // KEYCODE_VOLUME_DOWN(25) = 下一页，KEYCODE_VOLUME_UP(24) = 上一页。
        if (comicVolumePageEnabled &&
            (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
                event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                comicKeyChannel?.invokeMethod("volumeKey", event.keyCode)
            }
            return true
        }
        if (readerVolumeKeysEnabled &&
            (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
                event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                readerVolumeEventSink?.success(
                    if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP) "previous" else "next"
                )
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun ensureTencentAudioEngine(): TencentAudioEngine {
        tencentAudioEngine?.let { return it }
        return TencentAudioEngine(applicationContext, object : TencentAudioEngine.Listener {
            override fun onPrepared(durationMs: Long) {
                emitTencentEvent("prepared", mapOf("durationMs" to durationMs))
            }

            override fun onProgress(positionMs: Long, durationMs: Long, playableDurationMs: Long) {
                emitTencentEvent(
                    "progress",
                    mapOf(
                        "positionMs" to positionMs,
                        "durationMs" to durationMs,
                        "playableDurationMs" to playableDurationMs
                    )
                )
            }

            override fun onBuffering(isBuffering: Boolean) {
                emitTencentEvent("buffering", mapOf("isBuffering" to isBuffering))
            }

            override fun onPlayingChanged(isPlaying: Boolean) {
                emitTencentEvent("playingChanged", mapOf("isPlaying" to isPlaying))
            }

            override fun onEnded() {
                emitTencentEvent("ended")
            }

            override fun onError(message: String) {
                emitTencentEvent("error", mapOf("message" to message))
            }

            override fun onSeekComplete() {
                emitTencentEvent("seekComplete")
            }
        }).also { tencentAudioEngine = it }
    }

    private fun emitTencentEvent(type: String, values: Map<String, Any?> = emptyMap()) {
        runOnUiThread {
            val sink = tencentEventSink ?: return@runOnUiThread
            sink.success(mapOf("type" to type) + values)
        }
    }

    override fun onDestroy() {
        tencentAudioEngine?.release()
        tencentAudioEngine = null
        tencentEventSink = null
        readerVolumeEventSink = null
        desktopSubtitleEventSink = null
        desktopSubtitleOverlay?.hide()
        desktopSubtitleOverlay = null
        super.onDestroy()
    }

    private fun requirePrivateFile(path: String): File {
        require(path.isNotBlank()) { "文件路径不能为空" }
        val file = File(path).canonicalFile
        val allowedRoots = listOf(filesDir.canonicalFile, cacheDir.canonicalFile, noBackupFilesDir.canonicalFile)
        val allowed = allowedRoots.any { root ->
            file.path == root.path || file.path.startsWith(root.path + File.separator)
        }
        require(allowed) { "只允许访问应用私有目录" }
        return file
    }

    private fun isEncryptedDownloadFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() <= DOWNLOAD_MAGIC.size) return false
        return runCatching {
            FileInputStream(file).use { input ->
                val header = ByteArray(DOWNLOAD_MAGIC.size)
                readFully(input, header)
                header.contentEquals(DOWNLOAD_MAGIC)
            }
        }.getOrDefault(false)
    }

    private fun encryptDownloadFile(source: File, target: File) {
        require(source.exists() && source.isFile && source.length() > 0L) { "待加密音频文件不存在或为空" }
        if (isEncryptedDownloadFile(source)) {
            target.parentFile?.mkdirs()
            if (source.canonicalPath != target.canonicalPath) {
                source.copyTo(target, overwrite = true)
            }
            return
        }

        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, target.name + ".tmp")
        if (temp.exists()) temp.delete()
        try {
            val cipher = createDownloadEncryptCipher()
            FileInputStream(source).use { input ->
                FileOutputStream(temp).use { output ->
                    output.write(DOWNLOAD_MAGIC)
                    output.write(cipher.iv.size)
                    output.write(cipher.iv)
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        val encrypted = cipher.update(buffer, 0, read)
                        if (encrypted != null && encrypted.isNotEmpty()) {
                            output.write(encrypted)
                        }
                    }
                    val finalBytes = cipher.doFinal()
                    if (finalBytes.isNotEmpty()) output.write(finalBytes)
                    output.flush()
                }
            }
            require(temp.exists() && temp.length() > DOWNLOAD_MAGIC.size) { "加密后的音频文件为空" }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        } catch (error: Exception) {
            temp.delete()
            throw error
        }
    }

    private fun decryptDownloadFile(source: File, target: File) {
        require(source.exists() && source.isFile && source.length() > 0L) { "加密音频文件不存在或为空" }
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, target.name + ".tmp")
        if (temp.exists()) temp.delete()
        try {
            FileInputStream(source).use { input ->
                val magic = ByteArray(DOWNLOAD_MAGIC.size)
                readFully(input, magic)
                require(magic.contentEquals(DOWNLOAD_MAGIC)) { "本地音频文件不是当前版本下载格式" }
                val ivLength = input.read()
                require(ivLength in 1..32) { "本地音频文件数据损坏" }
                val iv = ByteArray(ivLength)
                readFully(input, iv)
                val cipher = createDownloadDecryptCipher(iv)
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        val decrypted = cipher.update(buffer, 0, read)
                        if (decrypted != null && decrypted.isNotEmpty()) {
                            output.write(decrypted)
                        }
                    }
                    val finalBytes = cipher.doFinal()
                    if (finalBytes.isNotEmpty()) output.write(finalBytes)
                    output.flush()
                }
            }
            require(temp.exists() && temp.length() > 0L) { "本地音频解密后为空" }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        } catch (error: Exception) {
            temp.delete()
            throw error
        }
    }

    private fun createDownloadEncryptCipher(): Cipher {
        return Cipher.getInstance(DOWNLOAD_TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, getOrCreateDownloadSecretKey())
        }
    }

    private fun createDownloadDecryptCipher(iv: ByteArray): Cipher {
        return Cipher.getInstance(DOWNLOAD_TRANSFORMATION).apply {
            init(
                Cipher.DECRYPT_MODE,
                getOrCreateDownloadSecretKey(),
                GCMParameterSpec(DOWNLOAD_GCM_TAG_BITS, iv)
            )
        }
    }

    private fun getOrCreateDownloadSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getEntry(DOWNLOAD_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let {
            return it.secretKey
        }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )
        val spec = KeyGenParameterSpec.Builder(
            DOWNLOAD_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun readFully(input: FileInputStream, target: ByteArray) {
        var offset = 0
        while (offset < target.size) {
            val read = input.read(target, offset, target.size - offset)
            if (read == -1) throw IllegalStateException("下载文件数据不完整")
            offset += read
        }
    }

    private fun saveImageToGallery(bytes: ByteArray, fileName: String): Boolean {
        val safeName = fileName
            .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
            .let { if (it.endsWith(".png", ignoreCase = true)) it else "$it.png" }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/MiaoWuFM"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values
            ) ?: return false
            try {
                contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                } ?: return false
                val complete = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                contentResolver.update(uri, complete, null, null)
                return true
            } catch (error: Exception) {
                contentResolver.delete(uri, null, null)
                throw error
            }
        }

        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: return false
        return try {
            val saved = MediaStore.Images.Media.insertImage(
                contentResolver,
                bitmap,
                safeName.removeSuffix(".png"),
                "MiaoWuFM"
            )
            !saved.isNullOrBlank()
        } finally {
            bitmap.recycle()
        }
    }

    private fun getLegacySettings(): Map<String, Any?> {
        val settings = getSharedPreferences("miaowu_settings", Context.MODE_PRIVATE)
        val device = getSharedPreferences("miaowu_device_id_feature", Context.MODE_PRIVATE)
        val cloud = getSharedPreferences("miaowufm_cloud_account", Context.MODE_PRIVATE)
        return mapOf(
            "themeMode" to (settings.getString("theme_mode", "浅色") ?: "浅色"),
            "themeColorId" to (settings.getString("theme_color_id", "classic_red") ?: "classic_red"),
            "oldDeviceLoginEnabled" to device.getBoolean("old_device_login_enabled", true),
            "vipSplashSkipEnabled" to cloud.getBoolean("vip_splash_skip_enabled", false)
        )
    }

    private fun getIdentity(): Map<String, Any?> {
        val androidId = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ANDROID_ID
        )?.trim().orEmpty()

        val deviceId = if (androidId.isNotBlank() && androidId != "9774d56d682e549c") {
            val source = "android_id:" + packageName + ":" + androidId
            "mw-" + sha256(DEVICE_ID_SALT + "|" + source).take(12)
        } else {
            null
        }

        val visitorId = getVisitorId()
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val deviceLabel = when {
            manufacturer.isBlank() && model.isBlank() -> "Android 设备"
            manufacturer.isBlank() -> model
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> manufacturer + " " + model
        }
        val deviceName = (deviceLabel + " · Android " + Build.VERSION.RELEASE).take(128)
        val safeHeaderName = sanitizeHeader(deviceName)
        val firstInstallAt = runCatching {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).firstInstallTime
                .takeIf { it > 0L }?.div(1000L)
        }.getOrNull()

        val vpn = isVpnActive()
        val proxy = isProxyEnabled()
        val emulator = isEmulator()
        val emulatorSignals = qemuBootSignals()
        val emulatorForDiagnostics = emulator || emulatorSignals.values.any { it }
        val rooted = isRooted()
        val capture = isPacketCaptureEnvironment(vpn, proxy)
        val multiOpen = isLikelyMultiOpen()
        val tamper = isDebugOrHooked()

        val envHeaders = linkedMapOf(
            "X-MW-ENV-VPN" to boolHeader(vpn),
            "X-MW-ENV-PROXY" to boolHeader(proxy),
            "X-MW-ENV-CAPTURE" to boolHeader(capture),
            "X-MW-ENV-EMULATOR" to boolHeader(emulator),
            "X-MW-ENV-MULTI-OPEN" to boolHeader(multiOpen),
            "X-MW-ENV-ROOT" to boolHeader(rooted),
            "X-MW-ENV-TAMPER" to boolHeader(tamper)
        )

        return linkedMapOf(
            "deviceId" to deviceId,
            "visitorId" to visitorId,
            "deviceName" to deviceName,
            "headerDeviceName" to safeHeaderName,
            "androidVersion" to Build.VERSION.RELEASE.orEmpty(),
            "androidSdk" to Build.VERSION.SDK_INT,
            "deviceBrand" to Build.BRAND.orEmpty(),
            "firstInstallAt" to firstInstallAt,
            "isEmulatorForDiagnostics" to emulatorForDiagnostics,
            "emulatorDiagnosticsSignals" to emulatorSignals,
            "environmentHeaders" to envHeaders
        )
    }

    private fun getVisitorId(): String {
        val preferences = getSharedPreferences(VISITOR_PREFS, Context.MODE_PRIVATE)
        val existing = preferences.getString(VISITOR_KEY, null)
            ?.trim()?.lowercase(Locale.ROOT)
        if (existing != null && Regex("^mv-[0-9a-f]{12}$").matches(existing)) {
            return existing
        }
        val bytes = ByteArray(6)
        SecureRandom().nextBytes(bytes)
        val generated = "mv-" + bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
        preferences.edit().putString(VISITOR_KEY, generated).apply()
        return generated
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte ->
            String.format(Locale.US, "%02x", byte.toInt() and 0xff)
        }
    }

    private fun sanitizeHeader(value: String): String {
        val cleaned = buildString {
            value.trim().forEach { char ->
                when {
                    char.code in 0x20..0x7e -> append(char)
                    char.isWhitespace() -> append(' ')
                    else -> append('-')
                }
            }
        }.replace(Regex("\\s+"), " ")
            .replace(Regex("-{2,}"), "-")
            .trim(' ', '-')
            .take(128)
        return cleaned.ifBlank { "Android Device" }
    }

    private fun boolHeader(value: Boolean): String = if (value) "1" else "0"

    private fun isVpnActive(): Boolean {
        val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val active = manager?.activeNetwork
        val capabilities = active?.let { manager.getNetworkCapabilities(it) }
        if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) return true
        return runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()?.any { item ->
                val name = item.name.orEmpty().lowercase(Locale.ROOT)
                item.isUp && listOf("tun", "tap", "ppp", "pptp", "ipsec", "wg", "utun", "vpn")
                    .any { name.contains(it) }
            } == true
        }.getOrDefault(false)
    }

    private fun isProxyEnabled(): Boolean {
        return runCatching {
            listOf("http.proxyHost", "http.proxyPort", "https.proxyHost", "https.proxyPort")
                .any { System.getProperty(it).orEmpty().isNotBlank() }
        }.getOrDefault(false)
    }

    private fun isEmulator(): Boolean {
        return Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.startsWith("unknown") ||
            Build.MODEL.contains("google_sdk", true) ||
            Build.MODEL.contains("Emulator", true) ||
            Build.MODEL.contains("Android SDK built for", true) ||
            Build.MANUFACTURER.contains("Genymotion", true) ||
            Build.HARDWARE.contains("goldfish", true) ||
            Build.HARDWARE.contains("ranchu", true) ||
            Build.PRODUCT.contains("sdk", true)
    }

    /**
     * Extra signal for the user-facing diagnostics screen only.
     * Keep the security request header above on the original detector so this
     * UI correction does not change backend anti-fraud or resource-gate rules.
     */
    private fun qemuBootSignals(): Map<String, Boolean> {
        val qemuAssignment = Regex(
            """(?i)(?:^|[\s"])(?:(?:androidboot|ro\.boot)\.)?qemu\s*=\s*"?1"?(?:$|[\s"])"""
        )
        fun containsQemuAssignment(path: String): Boolean =
            runCatching {
                val file = java.io.File(path)
                file.isFile && file.canRead() && qemuAssignment.containsMatchIn(file.readText())
            }.getOrDefault(false)

        val qemuArtifacts = listOf(
            "/dev/qemu_pipe",
            "/dev/qemu_trace",
            "/sys/qemu_trace",
            "/system/lib/libc_malloc_debug_qemu.so"
        ).any { path -> java.io.File(path).exists() }

        // Some virtual-device images expose the boot property through procfs
        // even when spawning /system/bin/getprop is restricted to app UIDs.
        return linkedMapOf(
            "ro.boot.qemu" to (readSystemProperty("ro.boot.qemu") == "1"),
            "ro.kernel.qemu" to (readSystemProperty("ro.kernel.qemu") == "1"),
            "/proc/bootconfig" to containsQemuAssignment("/proc/bootconfig"),
            "/proc/cmdline" to containsQemuAssignment("/proc/cmdline"),
            "qemu device files" to qemuArtifacts
        )
    }

    private fun readSystemProperty(name: String): String? {
        return runCatching {
            val process = ProcessBuilder("/system/bin/getprop", name)
                .redirectErrorStream(true)
                .start()
            if (!process.waitFor(500, TimeUnit.MILLISECONDS)) {
                process.destroyForcibly()
                return@runCatching null
            }
            process.inputStream.bufferedReader().use { it.readText().trim() }
        }.getOrNull()
    }

    private fun isRooted(): Boolean {
        val paths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/system/app/Superuser.apk",
            "/data/adb/magisk",
            "/system/bin/.ext/.su"
        )
        return paths.any { java.io.File(it).exists() }
    }

    private fun isPacketCaptureEnvironment(vpn: Boolean, proxy: Boolean): Boolean {
        if (vpn || proxy) return true
        if (BuildConfig.DEBUG) return false
        if (hasCapturePackages()) return true
        val certificateDirectories = listOf(
            "/data/misc/user/0/cacerts-added",
            "/data/misc/keychain/certs-added",
            "/data/misc/keystore/user_0"
        )
        return certificateDirectories.any { path ->
            runCatching {
                val directory = java.io.File(path)
                directory.exists() && directory.listFiles()?.isNotEmpty() == true
            }.getOrDefault(false)
        }
    }

    private fun isLikelyMultiOpen(): Boolean {
        val dataDir = applicationInfo.dataDir.orEmpty().lowercase(Locale.ROOT)
        val normalizedPackage = packageName.lowercase(Locale.ROOT)
        val suspiciousPath = listOf(
            "/parallel", "/virtual", "/dual", "/clone", "/island", "/xspace",
            "/999/", "/user/999/", "com.lody.virtual", "parallelspace",
            "dualspace", "cloneapp", "virtualxposed", "taichi"
        ).any(dataDir::contains)
        val packageMismatch = dataDir.isNotBlank() &&
            normalizedPackage.isNotBlank() &&
            !dataDir.contains(normalizedPackage)
        return suspiciousPath || packageMismatch
    }

    private fun isDebugOrHooked(): Boolean {
        val hooked = runCatching {
            val markers = listOf("frida", "xposed", "substrate", "lsposed")
            java.io.File("/proc/self/maps")
                .takeIf { it.canRead() }
                ?.useLines { lines ->
                    lines.any { line ->
                        val lower = line.lowercase(Locale.ROOT)
                        markers.any(lower::contains)
                    }
                } ?: false
        }.getOrDefault(false)
        if (hooked) return true

        val adbEnabled = runCatching {
            Settings.Global.getInt(contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)
        if (!adbEnabled) return false
        return !isDebuggable()
    }

    private fun isDebuggable(): Boolean {
        return (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }

    private fun isHookFrameworkPresent(): Boolean {
        return runCatching {
            Class.forName("de.robv.android.xposed.XposedBridge")
            true
        }.getOrDefault(false)
    }

    private fun hasCapturePackages(): Boolean {
        val names = listOf(
            "app.greyshirts.sslcapture",
            "com.guoshi.httpcanary",
            "com.guoshi.httpcanary.premium",
            "com.minhui.networkcapture",
            "com.reqable.android",
            "com.emanuelef.remote_capture",
            "com.charlesproxy.android",
            "com.fiddler.android",
            "org.proxydroid",
            "com.github.megatronking.netbare",
            "com.evbadroid.proxymon"
        )
        return names.any { name ->
            runCatching {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(name, PackageManager.GET_META_DATA)
                true
            }.getOrDefault(false)
        }
    }
}
