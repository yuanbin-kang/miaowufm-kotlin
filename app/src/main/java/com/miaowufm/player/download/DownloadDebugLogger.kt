package com.miaowufm.player.download

import android.content.Context
import android.net.Uri
import android.util.Log

/**
 * 下载诊断默认在编译期关闭。调用点也受 [ENABLED] 常量保护，因此关闭时不会构造
 * 包含 URL、文件路径和任务状态的日志字符串；临时排障后必须恢复为 false。
 */
object DownloadDebugLogger {
    const val ENABLED = false
    private const val TAG = "MiaoWuDownload"

    fun d(@Suppress("UNUSED_PARAMETER") context: Context, message: String) {
        if (ENABLED) Log.d(TAG, message)
    }

    fun e(@Suppress("UNUSED_PARAMETER") context: Context, message: String, throwable: Throwable? = null) {
        if (ENABLED) Log.e(TAG, message, throwable)
    }

    fun safeUrl(url: String): String {
        val text = url.trim()
        if (text.isBlank()) return ""
        return runCatching {
            val uri = Uri.parse(text)
            val scheme = uri.scheme
            val host = uri.host
            if (scheme.isNullOrBlank() || host.isNullOrBlank()) {
                return@runCatching text.take(220)
            }
            val noQuery = uri.buildUpon().encodedQuery(null).fragment(null).build().toString()
            val queryLength = uri.encodedQuery?.length ?: 0
            val suffix = if (queryLength > 0) "?queryLength=$queryLength" else ""
            (noQuery + suffix).take(260)
        }.getOrElse { text.take(220) }
    }
}
