package com.miaowufm.player.data.api

import android.content.Context
import android.os.Build
import com.google.gson.Gson
import com.miaowufm.player.BuildConfig
import com.miaowufm.player.data.auth.CloudAccountStore
import com.miaowufm.player.data.auth.AppControlStore
import com.miaowufm.player.data.auth.DeviceIdFeatureStore
import com.miaowufm.player.data.auth.VisitorIdFeatureStore
import com.miaowufm.player.data.model.LoginData
import okhttp3.Interceptor
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicReference

/**
 * 客户端会话拦截器
 *
 * 注意：这里不再保存上游账号/密码，也不再刷新上游 token。
 * App 只向自己的 API Broker 申请一个客户端 token；真正的服务账号 token 只存在服务端。
 */
class AuthInterceptor(
    private val sharedConnectionPool: ConnectionPool? = null,
    private val sharedDispatcher: Dispatcher? = null
) : Interceptor {

    companion object {
        @Volatile
        var token: String? = null
            private set

        @Volatile
        var loginData: LoginData? = null
            private set

        @Volatile
        var lastLoginError: String? = null
            private set

        @Volatile
        var lastLoginNetworkFailure: Boolean = false
            private set

        @Volatile
        private var appContext: Context? = null

        private val loginInFlight = AtomicReference<CompletableFuture<Boolean>?>(null)

        fun initialize(context: Context) {
            appContext = context.applicationContext
        }
    }

    private val gson = Gson()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val loginClient = OkHttpClient.Builder()
        .apply {
            sharedConnectionPool?.let { connectionPool(it) }
            sharedDispatcher?.let { dispatcher(it) }
        }
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun loginSync(): Boolean {
        if (token != null) return true

        while (true) {
            val existing = loginInFlight.get()
            if (existing != null) {
                return awaitLoginResult(existing)
            }

            val created = CompletableFuture<Boolean>()
            if (!loginInFlight.compareAndSet(null, created)) continue

            val result = performLogin()
            created.complete(result)
            loginInFlight.compareAndSet(created, null)
            return result
        }
    }

    private fun awaitLoginResult(future: CompletableFuture<Boolean>): Boolean {
        return try {
            future.get(35, TimeUnit.SECONDS)
        } catch (_: TimeoutException) {
            lastLoginNetworkFailure = true
            lastLoginError = "客户端会话创建超时"
            token != null
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            lastLoginNetworkFailure = true
            lastLoginError = "客户端会话创建被中断"
            token != null
        } catch (e: Exception) {
            lastLoginNetworkFailure = false
            lastLoginError = e.cause?.message?.takeIf { it.isNotBlank() }
                ?: e.message?.takeIf { it.isNotBlank() }
                ?: "客户端会话创建失败"
            token != null
        }
    }

    private fun performLogin(): Boolean {
        if (token != null) return true
        lastLoginError = null
        lastLoginNetworkFailure = false
        return try {
            val url = RetrofitClient.baseUrl.trimEnd('/') + "/api/client/session"
            val deviceId = DeviceIdFeatureStore.getDeviceIdOrNull()
            val bodyMap = linkedMapOf<String, Any>("deviceName" to getDeviceName())
            if (!deviceId.isNullOrBlank()) bodyMap["deviceId"] = deviceId
            VisitorIdFeatureStore.getVisitorIdOrNull()?.takeIf { it.isNotBlank() }?.let { visitorId ->
                bodyMap["visitorId"] = visitorId
            }
            getFirstInstallAtSeconds()?.let { bodyMap["firstInstallAt"] = it }
            val bodyJson = gson.toJson(bodyMap)
            val request = Request.Builder()
                .url(url)
                .post(bodyJson.toRequestBody(jsonMediaType))
                .header("X-App-Key", RetrofitClient.CLIENT_BOOTSTRAP_KEY)
                .build()
            val response = executeLoginRequestWithRetry(request)
            response.use {
                val body = it.body?.string()
                if (!it.isSuccessful || body == null) {
                    lastLoginError = "客户端会话创建失败：HTTP ${it.code}"
                    false
                } else {
                    val json = gson.fromJson(body, Map::class.java)
                    val code = (json["code"] as? Double)?.toInt() ?: 0
                    val msg = json["msg"] as? String
                    if (code == 200) {
                        val data = json["data"] as? Map<*, *>
                        val nextToken = data?.get("token") as? String
                        val expiresIn = (data?.get("expiresIn") as? Double)?.toLong() ?: 0L
                        if (!nextToken.isNullOrBlank()) {
                            token = nextToken
                            loginData = LoginData(token = nextToken, expiresIn = expiresIn)
                            true
                        } else {
                            lastLoginError = "客户端会话创建成功但服务端没有返回 token"
                            false
                        }
                    } else {
                        lastLoginError = msg?.takeIf { it.isNotBlank() }
                            ?: "客户端会话创建失败：code=$code"
                        false
                    }
                }
            }
        } catch (e: IOException) {
            lastLoginNetworkFailure = true
            lastLoginError = e.message?.takeIf { it.isNotBlank() }
                ?: "网络不可用或服务端暂时连接不上"
            false
        } catch (e: Exception) {
            lastLoginNetworkFailure = false
            lastLoginError = e.message?.takeIf { it.isNotBlank() }
                ?: e.javaClass.simpleName
            false
        }
    }

    private fun executeLoginRequestWithRetry(request: Request): Response {
        var lastException: IOException? = null
        for (attempt in 0..1) {
            try {
                val response = loginClient.newCall(request).execute()
                if (attempt == 0 && shouldRetryLoginResponse(response.code)) {
                    response.close()
                    sleepBeforeLoginRetry()
                    continue
                }
                return response
            } catch (e: IOException) {
                lastException = e
                if (attempt >= 1) throw e
                sleepBeforeLoginRetry()
            }
        }
        throw lastException ?: IOException("客户端会话请求失败")
    }

    private fun shouldRetryLoginResponse(code: Int): Boolean {
        return code == 408 || code == 502 || code == 503 || code == 504
    }

    private fun sleepBeforeLoginRetry() {
        try {
            Thread.sleep(80L)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun refreshSessionAfterUnauthorized(failedToken: String?): Boolean =
        synchronized(AuthInterceptor::class.java) {
            // A delayed 401 from an older parallel request must not clear a newer
            // session token; otherwise app-resume bursts can exhaust the server's
            // client-session rate limit and strand the app without a Bearer token.
            val currentToken = token
            if (!currentToken.isNullOrBlank() && currentToken != failedToken) return@synchronized true
            token = null
            loginSync()
        }

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val path = originalRequest.url.encodedPath

        // Coil 会复用这套 OkHttp 加载远端图床图片。外部域名不能附带喵呜 API 的
        // Authorization / 用户 token / 设备与资源访问头，也不能触发登录或更新门禁。
        val apiHost = BuildConfig.MIAOWU_API_BASE_URL.toHttpUrlOrNull()?.host
        if (apiHost != null && !originalRequest.url.host.equals(apiHost, ignoreCase = true)) {
            return chain.proceed(originalRequest)
        }

        if (path.contains("/api/client/session") || path == "/health" || path.startsWith("/install")) {
            return chain.proceed(originalRequest)
        }
        if (AppControlStore.updateRequired && path != "/api/app/control") {
            throw IOException("发现新版本，请更新后继续使用")
        }

        if (token == null && !loginSync() && token == null) {
            throw IOException(lastLoginError?.takeIf { it.isNotBlank() } ?: "客户端会话创建失败")
        }

        val requestBuilder = originalRequest.newBuilder()
            .header("X-Device-Name", getSafeDeviceNameHeader())
            .header("X-App-Version-Code", BuildConfig.VERSION_CODE.toString())
            .header("X-App-Build-Type", BuildConfig.BUILD_TYPE)
            .header("X-App-Version-Name", BuildConfig.VERSION_NAME)
            // Explicit opt-in for the generated resource-password mode. The
            // server ignores that mode for older APKs without this header.
            .header("X-MWFM-Resource-Pool", "1")
            .header("X-Android-Version", Build.VERSION.RELEASE.orEmpty())
            .header("X-Android-SDK", Build.VERSION.SDK_INT.toString())
            .header("X-Device-Brand", Build.BRAND.orEmpty().lowercase())
        VisitorIdFeatureStore.getVisitorIdOrNull()?.takeIf { it.isNotBlank() }?.let { visitorId ->
            requestBuilder.header("X-Visitor-ID", visitorId)
        }
        if (path == "/api/app/control" || path == "/api/app/resource-password/status") {
            // 后台控制项可随时关闭，绝不能复用客户端、CDN 或网关中的旧配置。
            requestBuilder.header("Cache-Control", "no-cache, no-store, max-age=0")
            requestBuilder.header("Pragma", "no-cache")
        }
        DeviceIdFeatureStore.getDeviceIdOrNull()?.takeIf { it.isNotBlank() }?.let { deviceId ->
            requestBuilder.header("X-Device-ID", deviceId)
        }
        val requestToken = token
        if (!requestToken.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $requestToken")
        }
        CloudAccountStore.userToken?.takeIf { it.isNotBlank() }?.let { userToken ->
            requestBuilder.header("X-User-Token", userToken)
        }
        val resourceToken = AppControlStore.resourceToken?.takeIf { it.isNotBlank() }
        resourceToken?.let { token ->
            requestBuilder.header("X-Resource-Token", token)
        }
        AppControlStore.thirdPartySourceToken?.takeIf { it.isNotBlank() }?.let { sourceToken ->
            requestBuilder.header("X-Third-Party-Source-Token", sourceToken)
        }
        appContext?.let { context ->
            NetworkEnvironment.securityHeaders(context).forEach { (key, value) ->
                requestBuilder.header(key, value)
            }
        }
        val request = requestBuilder.build()

        val response = chain.proceed(request)

        // A resource-password verification can finish while the first detail request is
        // already in flight. Retry that one stale authorization response with the token
        // that was just stored instead of making the user open the drama a second time.
        val refreshedResourceToken = AppControlStore.resourceToken?.takeIf { it.isNotBlank() }
        if ((response.code == 423 || response.code == 460) && refreshedResourceToken != null && refreshedResourceToken != resourceToken) {
            response.close()
            return chain.proceed(
                request.newBuilder()
                    .header("X-Resource-Token", refreshedResourceToken)
                    .build()
            )
        }

        if (response.code == 401) {
            response.close()
            if (refreshSessionAfterUnauthorized(requestToken)) {
                val refreshedToken = token ?: throw IOException("客户端会话刷新失败")
                val retryBuilder = originalRequest.newBuilder()
                    .header("Authorization", "Bearer $refreshedToken")
                    .header("X-Device-Name", getSafeDeviceNameHeader())
                    .header("X-App-Version-Code", BuildConfig.VERSION_CODE.toString())
                    .header("X-App-Version-Name", BuildConfig.VERSION_NAME)
                    .header("X-App-Build-Type", BuildConfig.BUILD_TYPE)
                    .header("X-MWFM-Resource-Pool", "1")
                    .header("X-Android-Version", Build.VERSION.RELEASE.orEmpty())
                    .header("X-Android-SDK", Build.VERSION.SDK_INT.toString())
                    .header("X-Device-Brand", Build.BRAND.orEmpty().lowercase())
                VisitorIdFeatureStore.getVisitorIdOrNull()?.takeIf { it.isNotBlank() }?.let { visitorId ->
                    retryBuilder.header("X-Visitor-ID", visitorId)
                }
                DeviceIdFeatureStore.getDeviceIdOrNull()?.takeIf { it.isNotBlank() }?.let { deviceId ->
                    retryBuilder.header("X-Device-ID", deviceId)
                }
                CloudAccountStore.userToken?.takeIf { it.isNotBlank() }?.let { userToken ->
                    retryBuilder.header("X-User-Token", userToken)
                }
                AppControlStore.resourceToken?.takeIf { it.isNotBlank() }?.let { resourceAccessToken ->
                    retryBuilder.header("X-Resource-Token", resourceAccessToken)
                }
                AppControlStore.thirdPartySourceToken?.takeIf { it.isNotBlank() }?.let { sourceToken ->
                    retryBuilder.header("X-Third-Party-Source-Token", sourceToken)
                }
                if (path == "/api/app/control" || path == "/api/app/resource-password/status") {
                    retryBuilder
                        .header("Cache-Control", "no-cache, no-store, max-age=0")
                        .header("Pragma", "no-cache")
                }
                appContext?.let { context ->
                    NetworkEnvironment.securityHeaders(context).forEach { (key, value) ->
                        retryBuilder.header(key, value)
                    }
                }
                return chain.proceed(retryBuilder.build())
            }
            throw IOException(lastLoginError?.takeIf { it.isNotBlank() } ?: "客户端会话刷新失败")
        }

        return response
    }

    private fun getDeviceName(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val name = when {
            manufacturer.isBlank() && model.isBlank() -> "Android 设备"
            manufacturer.isBlank() -> model
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model"
        }
        return "$name · Android ${Build.VERSION.RELEASE}".take(128)
    }

    private fun getFirstInstallAtSeconds(): Long? {
        val context = appContext ?: return null
        return runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
                .takeIf { it > 0L }
                ?.div(1000L)
        }.getOrNull()
    }

    /**
     * OkHttp 的请求头值只能安全使用可打印 ASCII 字符。
     * 设备名可能包含中文、点号“·”等字符，直接写入 Header 会触发
     * IllegalArgumentException: Unexpected char ... in X-Device-Name value。
     *
     * 这里仅清理 Header 版本的设备名；登录请求体中的 deviceName 仍保留原始可读名称，
     * 便于服务端保存完整设备名称。
     */
    private fun getSafeDeviceNameHeader(): String {
        return sanitizeHttpHeaderValue(getDeviceName(), fallback = "Android Device")
    }

    private fun sanitizeHttpHeaderValue(value: String, fallback: String): String {
        val cleaned = buildString {
            value.trim().forEach { ch ->
                when {
                    ch.code in 0x20..0x7E -> append(ch)
                    ch.isWhitespace() -> append(' ')
                    else -> append('-')
                }
            }
        }
            .replace(Regex("\\s+"), " ")
            .replace(Regex("-{2,}"), "-")
            .trim(' ', '-')
            .take(128)
        return cleaned.ifBlank { fallback }
    }

}
