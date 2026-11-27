package com.miaowufm.player.data.comic

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.miaowufm.player.data.api.RetrofitClient
import com.miaowufm.player.data.auth.AppControlStore
import com.miaowufm.player.data.model.ComicImage
import com.miaowufm.player.data.model.DramaDetail
import com.miaowufm.player.data.model.DramaItem
import com.miaowufm.player.data.model.DramaSeries
import com.miaowufm.player.data.model.DramaSeriesDetail
import com.miaowufm.player.data.model.IndexColumn
import com.miaowufm.player.data.model.PageData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ThirdPartySourceAccessStatus(
    val enabled: Boolean = false,
    val authorized: Boolean = true,
    val vipExempt: Boolean = false,
    val passwordFingerprint: String = "",
    val nextSwitchAt: Long = 0L,
    val dailyRefreshTime: String = "",
    val title: String = "第三方漫画源访问验证",
    val content: String = "非 VIP 用户请输入第三方漫画源访问密码。",
    val hint: String = "请输入第三方源密码",
    val buttonText: String = "验证并进入",
    val helpButtonText: String = "获取密码",
    val helpUrl: String = "",
    val vipButtonText: String = "开通 VIP 免密码",
    val verifyFailedText: String = "第三方源密码错误",
    val trialEnabled: Boolean = false,
    val trialMaxCount: Int = 0,
    val trialDurationMinutes: Int = 0,
    val trialButtonText: String = "免费试用",
    val trialDescription: String = "",
    val trialSuccessText: String = "",
    val trialFailedText: String = ""
)

/**
 * Manwa is now a backend-distributed source. The Android client never contacts
 * Manwa, stores its cookies, sees upstream image URLs, or contains its AES key.
 */
object ManwaComicSource : ComicSourceAdapter {
    private const val ID_PREFIX = "manwa:"
    private const val HOME_CACHE_MAX_AGE_MS = 10 * 60 * 1000L

    private data class HomeCacheEntry(
        val columns: List<IndexColumn>,
        val cachedAtMs: Long
    )

    @Volatile
    private var homeCacheEntry: HomeCacheEntry? = null

    /**
     * Used only after the Manwa access gate has been checked. The hub can render
     * the last successful homepage immediately while refreshing it in background.
     */
    @Synchronized
    fun cachedHomeColumnsForFastDisplay(): List<IndexColumn>? {
        val entry = homeCacheEntry ?: return null
        if (System.currentTimeMillis() - entry.cachedAtMs > HOME_CACHE_MAX_AGE_MS) {
            homeCacheEntry = null
            return null
        }
        return entry.columns
    }

    @Synchronized
    private fun rememberHomeColumns(columns: List<IndexColumn>) {
        homeCacheEntry = HomeCacheEntry(
            columns = columns.map { column -> column.copy(data = column.data?.toList()) },
            cachedAtMs = System.currentTimeMillis()
        )
    }

    override val descriptor = ComicSourceDescriptor(
        id = "manwa",
        displayName = "Manwa",
        description = "由喵呜 FM 服务端中转",
        mirrors = emptyList(),
        supportsCustomMirror = false,
        supportsWebLogin = false,
        requiresAccessAuthorization = true
    )

    private val coilImageClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RetrofitClient.comicApiClient.newBuilder()
            .connectionPool(ConnectionPool(8, 90, TimeUnit.SECONDS))
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectTimeout(10, TimeUnit.SECONDS)
            // Miaowu's public cover CDN can take 60–120 seconds to deliver a large image.
            .readTimeout(150, TimeUnit.SECONDS)
            .callTimeout(180, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    val imageClient: OkHttpClient
        get() = coilImageClient

    suspend fun accessStatus(): Result<ThirdPartySourceAccessStatus> = backendResult {
        get("/api/manwa/access/status").toAccessStatus().also { status ->
            if (status.enabled && !status.authorized) {
                AppControlStore.clearThirdPartySourceAccess()
            }
        }
    }

    suspend fun verifyAccess(password: String): Result<ThirdPartySourceAccessStatus> = backendResult {
        val passwordHash = MessageDigest.getInstance("SHA-256")
            .digest(password.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val url = (RetrofitClient.baseUrl.trimEnd('/') + "/api/manwa/access/verify").toHttpUrl()
        val body = """{"passwordHash":"$passwordHash"}"""
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        RetrofitClient.comicApiClient.newCall(Request.Builder().url(url).post(body).build()).execute().use { response ->
            val root = JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
            val code = root.get("code")?.asInt ?: response.code
            if (!response.isSuccessful || code != 200) {
                throw IOException(root.get("msg")?.asString ?: "第三方源密码验证失败")
            }
            val data = root.getAsJsonObject("data") ?: JsonObject()
            AppControlStore.saveThirdPartySourceAccess(
                data.string("resourceToken"),
                data.string("passwordFingerprint")
            )
        }
        get("/api/manwa/access/status").toAccessStatus()
    }

    suspend fun requestTrialAccess(): Result<Pair<ThirdPartySourceAccessStatus, String>> = backendResult {
        val url = (RetrofitClient.baseUrl.trimEnd('/') + "/api/manwa/access/trial").toHttpUrl()
        val body = "{}".toRequestBody("application/json; charset=utf-8".toMediaType())
        var message = ""
        RetrofitClient.comicApiClient.newCall(Request.Builder().url(url).post(body).build()).execute().use { response ->
            val root = JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
            val code = root.get("code")?.asInt ?: response.code
            if (!response.isSuccessful || code != 200) {
                throw IOException(root.get("msg")?.asString ?: "第三方源试用开启失败")
            }
            message = root.get("msg")?.asString.orEmpty()
            val data = root.getAsJsonObject("data") ?: JsonObject()
            AppControlStore.saveThirdPartySourceAccess(
                data.string("resourceToken"),
                data.string("passwordFingerprint")
            )
        }
        get("/api/manwa/access/status").toAccessStatus() to message
    }

    override fun owns(contentId: String): Boolean = contentId.startsWith(ID_PREFIX)

    override suspend fun list(page: Int, keyword: String?): Result<PageData<DramaItem>> =
        backendResult {
            val data = get(
                "/api/manwa/list",
                mapOf("page" to page.toString(), "keyword" to keyword.orEmpty())
            )
            val rows = data.array("rows").map { it.asJsonObject.toDramaItem() }
            PageData(
                total = if (data.bool("hasMore")) page * 50L + 1 else rows.size.toLong(),
                rows = rows
            )
        }

    override suspend fun homeColumns(): Result<List<IndexColumn>> = backendResult {
        val columns = get("/api/manwa/home").array("sections").mapIndexed { index, value ->
            val section = value.asJsonObject
            IndexColumn(
                columnId = section.string("id").ifBlank { "manwa-home-$index" },
                title = section.string("title"),
                type = 2,
                orderNum = index,
                data = section.array("items").map { it.asJsonObject.toDramaItem() },
                dataType = 2,
                channel = "comic",
                source = descriptor.id,
                showMore = true
            )
        }
        rememberHomeColumns(columns)
        columns
    }

    override suspend fun detail(id: String): Result<DramaDetail> = backendResult {
        val data = get("/api/manwa/detail", mapOf("id" to id))
        val chapters = data.array("chapters").mapIndexed { index, value ->
            val row = value.asJsonObject
            DramaSeries(
                dramaSeriesId = row.string("id"),
                name = row.string("name"),
                orderNum = row.int("order").takeIf { it > 0 } ?: index + 1,
                isRelease = 1,
                dramaId = id
            )
        }
        DramaDetail(
            dramaId = id,
            name = data.string("name"),
            dramaType = 1,
            synopsis = data.string("synopsis").takeIf(String::isNotBlank),
            coverImgUrl = data.string("cover").takeIf(String::isNotBlank),
            authorName = data.string("author").takeIf(String::isNotBlank),
            stateFlag = data.string("status").takeIf(String::isNotBlank),
            dramaSeriesTotal = chapters.size,
            dramaSeriesList = chapters,
            dramaLabelNameList = data.array("labels").mapNotNull {
                runCatching { it.asString }.getOrNull()
            },
            isRelease = 1
        )
    }

    override suspend fun chapter(id: String): Result<DramaSeriesDetail> = backendResult {
        val data = get("/api/manwa/chapter", mapOf("id" to id))
        DramaSeriesDetail(
            dramaSeriesId = id,
            name = data.string("name"),
            dramaSeriesImgVos = data.array("images").mapIndexed { index, value ->
                val row = value.asJsonObject
                ComicImage(
                    imgName = row.string("url"),
                    sort = row.int("sort").takeIf { it > 0 } ?: index + 1
                )
            },
            isRelease = 1
        )
    }

    private suspend fun <T> backendResult(block: () -> T): Result<T> =
        withContext(Dispatchers.IO) { runCatching(block) }

    private fun get(path: String, query: Map<String, String> = emptyMap()): JsonObject {
        val url = (RetrofitClient.baseUrl.trimEnd('/') + path).toHttpUrl().newBuilder().apply {
            query.forEach { (key, value) -> addQueryParameter(key, value) }
        }.build()
        RetrofitClient.comicApiClient.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
            val root = JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
            val code = root.get("code")?.asInt ?: response.code
            if (!response.isSuccessful || code != 200) {
                throw comicResourceGateException(
                    response.code,
                    root,
                    root.get("msg")?.asString ?: "Manwa 服务端请求失败"
                )
            }
            return root.getAsJsonObject("data") ?: JsonObject()
        }
    }

    private fun JsonObject.toDramaItem() = DramaItem(
        dramaId = string("id"),
        name = string("name"),
        dramaType = 1,
        synopsis = string("synopsis").takeIf(String::isNotBlank),
        coverImgUrl = string("cover"),
        dramaLabelNameList = array("labels").mapNotNull { runCatching { it.asString }.getOrNull() }
    )

    private fun JsonObject.string(key: String): String =
        get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty()
    private fun JsonObject.int(key: String): Int =
        runCatching { get(key)?.asInt ?: 0 }.getOrDefault(0)
    private fun JsonObject.long(key: String): Long =
        runCatching { get(key)?.asLong ?: 0L }.getOrDefault(0L)
    private fun JsonObject.bool(key: String): Boolean =
        runCatching { get(key)?.asBoolean ?: false }.getOrDefault(false)
    private fun JsonObject.array(key: String) =
        getAsJsonArray(key)?.toList().orEmpty()

    private fun JsonObject.toAccessStatus() = ThirdPartySourceAccessStatus(
        enabled = bool("enabled"),
        authorized = bool("authorized"),
        vipExempt = bool("vipExempt"),
        passwordFingerprint = string("passwordFingerprint"),
        nextSwitchAt = long("nextSwitchAt"),
        dailyRefreshTime = string("dailyRefreshTime"),
        title = string("title").ifBlank { "第三方漫画源访问验证" },
        content = string("content").ifBlank { "非 VIP 用户请输入第三方漫画源访问密码。" },
        hint = string("hint").ifBlank { "请输入第三方源密码" },
        buttonText = string("buttonText").ifBlank { "验证并进入" },
        helpButtonText = string("helpButtonText").ifBlank { "获取密码" },
        helpUrl = string("helpUrl"),
        vipButtonText = string("vipButtonText").ifBlank { "开通 VIP 免密码" },
        verifyFailedText = string("verifyFailedText").ifBlank { "第三方源密码错误" },
        trialEnabled = bool("trialEnabled"),
        trialMaxCount = int("trialMaxCount"),
        trialDurationMinutes = int("trialDurationMinutes"),
        trialButtonText = string("trialButtonText").ifBlank { "免费试用" },
        trialDescription = string("trialDescription"),
        trialSuccessText = string("trialSuccessText"),
        trialFailedText = string("trialFailedText")
    )
}
