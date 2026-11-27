package com.miaowufm.player.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.miaowufm.player.BuildConfig
import com.miaowufm.player.ui.common.AppGlobalDialog
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
private const val MAX_REDIRECTS = 5
private const val MAX_UPDATE_BYTES = 600L * 1024L * 1024L

enum class UpdateDownloadStatus {
    IDLE,
    CONNECTING,
    DOWNLOADING,
    INSTALLING,
    COMPLETED,
    FAILED
}

data class UpdateDownloadState(
    val status: UpdateDownloadStatus = UpdateDownloadStatus.IDLE,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val message: String = "",
    val error: String? = null
) {
    val isActive: Boolean
        get() = status == UpdateDownloadStatus.CONNECTING ||
            status == UpdateDownloadStatus.DOWNLOADING ||
            status == UpdateDownloadStatus.INSTALLING
}

object AppUpdateDownloader {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(UpdateDownloadState())
    val state: StateFlow<UpdateDownloadState> = _state.asStateFlow()
    private var activeJob: Job? = null

    fun start(context: Context, rawUrls: List<String>, onAllRoutesFailed: () -> Unit = {}): Boolean {
        val urls = rawUrls.map(String::trim).filter(::isHttpsUrl).distinct()
        if (urls.isEmpty()) return false

        if (activeJob?.isActive == true) {
            AppGlobalDialog.show("更新包正在下载中")
            return true
        }

        val appContext = context.applicationContext
        activeJob = scope.launch {
            _state.value = UpdateDownloadState(
                status = UpdateDownloadStatus.CONNECTING,
                message = "正在检测更新包"
            )
            runCatching {
                val apkFile = withContext(Dispatchers.IO) { prepareApkFromRoutes(appContext, urls) }
                _state.value = UpdateDownloadState(
                    status = UpdateDownloadStatus.INSTALLING,
                    progress = 1f,
                    downloadedBytes = apkFile.length(),
                    totalBytes = apkFile.length(),
                    message = "更新包已就绪，正在打开安装界面"
                )
                val installerOpened = installApk(appContext, apkFile)
                _state.value = UpdateDownloadState(
                    status = UpdateDownloadStatus.COMPLETED,
                    progress = 1f,
                    downloadedBytes = apkFile.length(),
                    totalBytes = apkFile.length(),
                    message = if (installerOpened) {
                        "更新包已就绪，请按系统提示安装"
                    } else {
                        "更新包已下载，请完成系统授权后重新点击安装"
                    }
                )
            }.onFailure { throwable ->
                _state.value = UpdateDownloadState(
                    status = UpdateDownloadStatus.FAILED,
                    message = "更新包下载失败",
                    error = throwable.message ?: "请尝试浏览器更新"
                )
                onAllRoutesFailed()
            }
        }
        return true
    }

    fun resetFinishedState() {
        val status = _state.value.status
        if (status == UpdateDownloadStatus.COMPLETED || status == UpdateDownloadStatus.FAILED) {
            _state.value = UpdateDownloadState()
        }
    }

    private fun prepareApkFromRoutes(context: Context, urls: List<String>): File {
        var lastError: Throwable? = null
        urls.forEachIndexed { index, url ->
            _state.value = UpdateDownloadState(
                status = UpdateDownloadStatus.CONNECTING,
                message = "正在尝试下载线路 ${index + 1}/${urls.size}"
            )
            try {
                return prepareApk(context, url)
            } catch (error: Throwable) {
                lastError = error
            }
        }
        throw IOException("所有直链线路均不可用", lastError)
    }

    suspend fun hasUsableDownloadedApk(context: Context, rawUrl: String): Boolean = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (!isHttpsUrl(url)) return@withContext false
        val downloadsDir = context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.applicationContext.filesDir, "updates")
        isReusableDownloadedApk(
            context.applicationContext,
            File(downloadsDir, buildApkFileName(url)),
            expectedLength = null
        )
    }

    private fun prepareApk(context: Context, rawUrl: String): File {
        val fileName = buildApkFileName(rawUrl)
        val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "updates")
        if (!downloadsDir.exists() && !downloadsDir.mkdirs()) {
            throw IOException("无法创建更新包保存目录")
        }
        val apkFile = File(downloadsDir, fileName)
        val partFile = File(downloadsDir, "$fileName.part")

        val remoteLength = fetchRemoteContentLength(rawUrl)
        if (remoteLength != null && remoteLength > MAX_UPDATE_BYTES) {
            throw IOException("更新包大小异常")
        }
        if (isReusableDownloadedApk(context, apkFile, remoteLength)) {
            _state.value = UpdateDownloadState(
                status = UpdateDownloadStatus.COMPLETED,
                progress = 1f,
                downloadedBytes = apkFile.length(),
                totalBytes = apkFile.length(),
                message = "已检测到完整更新包，可直接安装"
            )
            return apkFile
        }

        if (apkFile.exists()) runCatching { apkFile.delete() }
        downloadApk(rawUrl, partFile, apkFile, remoteLength)
        val finalLength = remoteLength ?: apkFile.length().takeIf { it > 0L }
        if (!isReusableDownloadedApk(context, apkFile, finalLength)) {
            runCatching { apkFile.delete() }
            throw IOException("更新包签名或版本校验失败")
        }
        return apkFile
    }

    private fun downloadApk(rawUrl: String, partFile: File, apkFile: File, knownTotal: Long?) {
        var resumeFrom = partFile.length().coerceAtLeast(0L)
        if (knownTotal != null && resumeFrom >= knownTotal) {
            runCatching { partFile.delete() }
            resumeFrom = 0L
        }

        var connection = openHttpsConnection(
            rawUrl = rawUrl,
            method = "GET",
            rangeStart = resumeFrom.takeIf { it > 0L }
        )
        try {
            var code = connection.responseCode
            if (resumeFrom > 0L && code != HttpURLConnection.HTTP_PARTIAL) {
                connection.disconnect()
                runCatching { partFile.delete() }
                resumeFrom = 0L
                connection = openHttpsConnection(rawUrl, "GET", null)
                code = connection.responseCode
            }
            if (code !in 200..299) throw IOException("下载线路返回异常：$code")

            val contentLength = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                connection.contentLengthLong
            } else {
                @Suppress("DEPRECATION")
                connection.contentLength.toLong()
            }.takeIf { it > 0L }
            val total = parseContentRangeTotal(connection.getHeaderField("Content-Range"))
                ?: knownTotal
                ?: contentLength?.let { it + resumeFrom }
                ?: -1L
            if (total > MAX_UPDATE_BYTES) throw IOException("更新包大小异常")

            _state.value = UpdateDownloadState(
                status = UpdateDownloadStatus.DOWNLOADING,
                progress = if (total > 0L) resumeFrom.toFloat() / total.toFloat() else 0f,
                downloadedBytes = resumeFrom,
                totalBytes = total,
                message = if (resumeFrom > 0L) "正在续传更新包" else "正在下载更新包"
            )

            connection.inputStream.use { input ->
                FileOutputStream(partFile, resumeFrom > 0L).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var downloaded = resumeFrom
                    var lastUpdateAt = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        downloaded += read
                        if (downloaded > MAX_UPDATE_BYTES) throw IOException("更新包大小异常")
                        output.write(buffer, 0, read)
                        val now = System.currentTimeMillis()
                        if (now - lastUpdateAt >= 160L || downloaded == total) {
                            lastUpdateAt = now
                            _state.value = UpdateDownloadState(
                                status = UpdateDownloadStatus.DOWNLOADING,
                                progress = if (total > 0L) downloaded.toFloat() / total.toFloat() else 0f,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                                message = if (resumeFrom > 0L) "正在续传更新包" else "正在下载更新包"
                            )
                        }
                    }
                }
            }

            if (!partFile.exists() || partFile.length() <= 0L) throw IOException("下载到的更新包为空")
            if (total > 0L && partFile.length() != total) throw IOException("更新包未下载完整，可再次点击继续下载")
            if (apkFile.exists()) runCatching { apkFile.delete() }
            if (!partFile.renameTo(apkFile)) {
                partFile.copyTo(apkFile, overwrite = true)
                runCatching { partFile.delete() }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchRemoteContentLength(rawUrl: String): Long? {
        return runCatching {
            val connection = openHttpsConnection(rawUrl, "HEAD", null)
            try {
                val code = connection.responseCode
                if (code in 200..299) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        connection.contentLengthLong
                    } else {
                        @Suppress("DEPRECATION")
                        connection.contentLength.toLong()
                    }
                } else {
                    null
                }
            } finally {
                connection.disconnect()
            }
        }.getOrNull()?.takeIf { it in 1..MAX_UPDATE_BYTES }
    }

    private fun openHttpsConnection(rawUrl: String, method: String, rangeStart: Long?): HttpURLConnection {
        var current = URL(rawUrl)
        repeat(MAX_REDIRECTS + 1) { redirectCount ->
            if (!current.protocol.equals("https", ignoreCase = true) ||
                current.host.isBlank() ||
                current.userInfo != null
            ) {
                throw IOException("更新地址必须使用安全的 HTTPS 地址")
            }
            val connection = (current.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                instanceFollowRedirects = false
                connectTimeout = if (method == "HEAD") 5_000 else 8_000
                readTimeout = if (method == "HEAD") 5_000 else 25_000
                setRequestProperty("User-Agent", "MiaoWuFM/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "application/vnd.android.package-archive,application/octet-stream,*/*")
                rangeStart?.let { setRequestProperty("Range", "bytes=$it-") }
            }
            val code = connection.responseCode
            if (code !in listOf(301, 302, 303, 307, 308)) return connection
            val location = connection.getHeaderField("Location")?.trim().orEmpty()
            connection.disconnect()
            if (location.isBlank() || redirectCount >= MAX_REDIRECTS) throw IOException("更新地址重定向异常")
            current = URL(current, location)
        }
        throw IOException("更新地址重定向过多")
    }

    private fun isReusableDownloadedApk(context: Context, apkFile: File, expectedLength: Long?): Boolean {
        if (!apkFile.exists() || apkFile.length() !in 1..MAX_UPDATE_BYTES) return false
        if (expectedLength != null && apkFile.length() != expectedLength) return false

        val archiveInfo = packageArchiveInfo(context, apkFile) ?: return false
        if (archiveInfo.packageName != context.packageName) return false
        val installedInfo = installedPackageInfo(context) ?: return false
        if (longVersionCode(archiveInfo) <= longVersionCode(installedInfo)) return false

        val installedCertificates = signingDigests(installedInfo, includeHistory = true)
        val archiveCertificates = signingDigests(archiveInfo, includeHistory = true)
        return installedCertificates.isNotEmpty() && archiveCertificates.isNotEmpty() &&
            archiveCertificates.any(installedCertificates::contains)
    }

    private fun packageArchiveInfo(context: Context, apkFile: File): PackageInfo? {
        val manager = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                manager.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
        }.getOrNull()
    }

    private fun installedPackageInfo(context: Context): PackageInfo? {
        val manager = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                manager.getPackageInfo(context.packageName, flags)
            }
        }.getOrNull()
    }

    private fun signingDigests(info: PackageInfo, includeHistory: Boolean): Set<String> {
        val signatures: Array<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            when {
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                includeHistory -> signingInfo.signingCertificateHistory
                else -> signingInfo.apkContentsSigners
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures ?: emptyArray()
        }
        return signatures.mapTo(linkedSetOf()) { signature ->
            MessageDigest.getInstance("SHA-256")
                .digest(signature.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }
    }

    private fun longVersionCode(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    private fun parseContentRangeTotal(value: String?): Long? {
        val total = value?.substringAfter('/')?.trim().orEmpty()
        if (total.isBlank() || total == "*") return null
        return total.toLongOrNull()?.takeIf { it > 0L }
    }

    private fun buildApkFileName(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(16)
        return "miaowufm-update-$digest.apk"
    }

    private fun isHttpsUrl(value: String): Boolean {
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) &&
            !uri.host.isNullOrBlank() &&
            uri.userInfo == null
    }

    private suspend fun installApk(context: Context, apkFile: File): Boolean {
        val isVerified = withContext(Dispatchers.IO) {
            isReusableDownloadedApk(context, apkFile, apkFile.length())
        }
        if (!isVerified) {
            AppGlobalDialog.show("更新包安全校验失败")
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            AppGlobalDialog.show("请允许喵呜FM安装未知应用后，再重新点击安装")
            val settingsIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(settingsIntent) }
            return false
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            context.startActivity(installIntent)
            true
        }.getOrElse {
            AppGlobalDialog.show("无法打开更新安装包")
            false
        }
    }
}
