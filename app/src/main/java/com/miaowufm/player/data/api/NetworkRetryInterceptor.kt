package com.miaowufm.player.data.api

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * 只对无副作用的 GET/HEAD 请求做一次快速重试。
 *
 * 重试继续使用 OkHttp 的连接池；主动发送 Connection: close 会让频繁刷新反复握手，
 * 也会抵消同主机并发请求带来的速度收益。
 */
class NetworkRetryInterceptor(
    private val maxRetryCount: Int = 2,
    private val retryDelayMs: Long = 40L
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val canRetry = originalRequest.method.equals("GET", ignoreCase = true) ||
            originalRequest.method.equals("HEAD", ignoreCase = true)
        val maxAttempts = if (canRetry) maxRetryCount + 1 else 1
        var lastException: IOException? = null

        for (attempt in 0 until maxAttempts) {
            try {
                val response = chain.proceed(originalRequest)
                if (shouldRetryResponse(response.code, attempt, maxAttempts)) {
                    response.close()
                    sleepBeforeRetry(attempt)
                    continue
                }
                return response
            } catch (e: IOException) {
                lastException = e
                if (attempt >= maxAttempts - 1) throw e
                sleepBeforeRetry(attempt)
            }
        }

        throw lastException ?: IOException("网络请求失败")
    }

    private fun shouldRetryResponse(code: Int, attempt: Int, maxAttempts: Int): Boolean {
        if (attempt >= maxAttempts - 1) return false
        return code == 408 || code == 502 || code == 503 || code == 504
    }

    private fun sleepBeforeRetry(attempt: Int) {
        try {
            Thread.sleep(retryDelayMs * (attempt + 1))
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }
}
