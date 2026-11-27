package com.miaowufm.player.data.api

import android.content.Context
import com.miaowufm.player.BuildConfig
import com.miaowufm.player.data.auth.CloudAccountStore
import com.miaowufm.player.data.auth.AppControlStore
import com.miaowufm.player.data.auth.DeviceIdFeatureStore
import com.miaowufm.player.data.auth.VisitorIdFeatureStore
import okhttp3.OkHttpClient
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Retrofit 网络客户端
 *
 * 当前版本只连接你自己的喵呜FM API Broker：
 * 1. App 不再内嵌上游账号/密码
 * 2. App 启动后只向 /api/client/session 换取自己的客户端会话 token
 * 3. 上游服务账号 token 由服务端统一管理，避免多设备刷新 token 互相顶掉
 */
object RetrofitClient {

    /**
     * 后端公网地址：对应后端安装引导页里的“公网地址”。
     * 正式打包时通过 local.properties、Gradle 属性或同名环境变量注入 MIAOWU_API_BASE_URL。
     */
    val API_BASE_URL: String = BuildConfig.MIAOWU_API_BASE_URL

    /**
     * 客户端引导密钥：对应后端数据库运行配置里的 CLIENT_BOOTSTRAP_KEY。
     * 如果后端重新生成密钥，请从后台复制后通过构建环境注入，禁止写入源码文件。
     */
    val CLIENT_BOOTSTRAP_KEY: String = BuildConfig.MIAOWU_CLIENT_BOOTSTRAP_KEY

    @Volatile
    var baseUrl: String = API_BASE_URL
        private set

    private val apiDispatcher = Dispatcher().apply {
        maxRequests = 32
        maxRequestsPerHost = 12
    }
    private val apiConnectionPool = ConnectionPool(12, 5, TimeUnit.MINUTES)
    private val authInterceptor = AuthInterceptor(apiConnectionPool, apiDispatcher)

    val okHttpClient: OkHttpClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        OkHttpClient.Builder()
            .dispatcher(apiDispatcher)
            .connectionPool(apiConnectionPool)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(ServerResourceGuardInterceptor())
            .addInterceptor(NetworkRetryInterceptor(maxRetryCount = 1, retryDelayMs = 40L))
            .addInterceptor(authInterceptor)
            .build()
    }

    // Comic upstreams may need a mirror retry or a slow first response. Keep
    // this longer timeout isolated from audio, account, and ordinary APIs.
    val comicApiClient: OkHttpClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        okHttpClient.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(75, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var _retrofit: Retrofit? = null
    @Volatile
    private var _publicApiService: PublicApiService? = null
    @Volatile
    private var _apiService: MiaoWuApiService? = null
    private val retrofitLock = Any()

    private val retrofit: Retrofit
        get() = _retrofit ?: synchronized(retrofitLock) {
            _retrofit ?: createRetrofit(baseUrl).also { created ->
                _retrofit = created
            }
        }

    val publicApiService: PublicApiService
        get() = _publicApiService ?: synchronized(retrofitLock) {
            _publicApiService ?: retrofit.create(PublicApiService::class.java).also { created ->
                _publicApiService = created
            }
        }

    val apiService: MiaoWuApiService
        get() = _apiService ?: synchronized(retrofitLock) {
            _apiService ?: retrofit.create(MiaoWuApiService::class.java).also { created ->
                _apiService = created
            }
        }

    private fun createRetrofit(baseUrl: String): Retrofit {
        val url = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val parsed = url.toHttpUrlOrNull()
            ?: throw IllegalStateException("API 地址格式无效")
        check(parsed.isHttps || (BuildConfig.DEBUG && isAllowedLocalDebugHost(parsed.host))) {
            "正式接口必须使用 HTTPS；Debug 的 HTTP 接口只能指向本机、模拟器宿主机或私有局域网"
        }
        return Retrofit.Builder()
            .baseUrl(parsed)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    fun initialize(context: Context): Boolean {
        // 设备身份必须先于鉴权/网络层初始化，确保首次 /api/client/session 就携带 deviceId。
        DeviceIdFeatureStore.initialize(context.applicationContext)
        VisitorIdFeatureStore.initialize(context.applicationContext)
        AuthInterceptor.initialize(context.applicationContext)
        NetworkAvailability.initialize(context.applicationContext)
        NetworkEnvironment.initialize(context.applicationContext)
        CloudAccountStore.initialize(context.applicationContext)
        AppControlStore.initialize(context.applicationContext)
        baseUrl = API_BASE_URL
        synchronized(retrofitLock) {
            // 只保存基础配置；OkHttp/Retrofit 延迟到第一个实际接口请求时在 IO 线程创建。
            _retrofit = null
            _publicApiService = null
            _apiService = null
        }
        return true
    }

    fun loginSync(): Boolean = authInterceptor.loginSync()

    private fun isAllowedLocalDebugHost(host: String): Boolean {
        val normalized = host.lowercase()
        if (normalized == "localhost" || normalized == "10.0.2.2" || normalized == "127.0.0.1" || normalized == "::1") {
            return true
        }
        val octets = normalized.split('.').mapNotNull(String::toIntOrNull)
        if (octets.size != 4 || octets.any { it !in 0..255 }) return false
        return octets[0] == 10 ||
            (octets[0] == 172 && octets[1] in 16..31) ||
            (octets[0] == 192 && octets[1] == 168)
    }
}
