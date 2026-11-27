package com.miaowufm.player.data.comic

import android.content.Context
import android.webkit.CookieManager
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.miaowufm.player.data.model.DramaDetail
import com.miaowufm.player.data.model.DramaItem
import com.miaowufm.player.data.model.DramaSeriesDetail
import com.miaowufm.player.data.model.IndexColumn
import com.miaowufm.player.data.model.PageData
import com.miaowufm.player.data.model.ResourcePasswordConfig
import com.miaowufm.player.data.model.ResourcePasswordRequiredException
import java.io.IOException
import okhttp3.OkHttpClient

/**
 * 漫画章节/详情走的是裸 OkHttp，不经过 safeApi，闸门判据要在这里按同一套规则认一次：
 * 服务端把漫画正文也纳入资源口令闸门后，业务码 460 若不还原成 ResourcePasswordRequiredException，
 * 阅读页只会显示一句「加载失败」，用户根本没有输入口令的入口。
 *
 * 只认业务码 460，不认 HTTP 423：第三方漫画源的口令用的是同一状态码 + 业务码 461
 * （ManwaProxy::require_third_party_source_access），把它误判成 App 资源口令会抢掉
 * 漫画页自己的第三方验证流程。
 */
internal fun comicResourceGateException(httpCode: Int, root: JsonObject, fallbackMessage: String): Throwable {
    val businessCode = root.get("code")?.takeIf { it.isJsonPrimitive }
        ?.let { runCatching { it.asInt }.getOrDefault(0) } ?: httpCode
    if (businessCode != 460) return IOException(fallbackMessage)
    val message = root.get("msg")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }.orEmpty()
    val config = root.getAsJsonObject("data")
        ?.get("resourcePassword")
        ?.takeIf { it.isJsonObject }
        ?.let { runCatching { Gson().fromJson(it, ResourcePasswordConfig::class.java) }.getOrNull() }
    return ResourcePasswordRequiredException(
        (config ?: ResourcePasswordConfig(enabled = true)).copy(enabled = true),
        message
    )
}

data class ComicSourceDescriptor(
    val id: String,
    val displayName: String,
    val description: String,
    val mirrors: List<String> = emptyList(),
    val supportsCustomMirror: Boolean = false,
    val supportsWebLogin: Boolean = false,
    val visibleInUi: Boolean = true,
    val requiresAccessAuthorization: Boolean = false
)

/**
 * A single, Mihon-style contract for external comic sources.
 *
 * Adding a source only requires implementing this interface and registering it in
 * [ComicSourceRegistry]. Repository routing and the settings UI are source-agnostic.
 */
interface ComicSourceAdapter {
    val descriptor: ComicSourceDescriptor
    fun owns(contentId: String): Boolean
    suspend fun list(page: Int, keyword: String?): Result<PageData<DramaItem>>
    suspend fun homeColumns(): Result<List<IndexColumn>>
    suspend fun detail(id: String): Result<DramaDetail>
    suspend fun chapter(id: String): Result<DramaSeriesDetail>
}

internal object ComicSourceRegistry {
    const val NATIVE_SOURCE_ID = "miaowu"

    val nativeSource = ComicSourceDescriptor(
        id = NATIVE_SOURCE_ID,
        displayName = "喵呜 FM",
        description = "仅使用喵呜 FM 后端漫画数据"
    )

    private val adapters: LinkedHashMap<String, ComicSourceAdapter> by lazy {
        linkedMapOf(
            ManwaComicSource.descriptor.id to ManwaComicSource,
            MiaowuComicSource.descriptor.id to MiaowuComicSource
        )
    }

    fun sources(): List<ComicSourceDescriptor> =
        listOf(nativeSource) + adapters.values.map { it.descriptor }

    fun adapter(sourceId: String): ComicSourceAdapter? = adapters[sourceId]

    fun selectedAdapter(): ComicSourceAdapter? =
        adapter(ComicSourceSettings.selectedSourceId())

    fun adapterForContent(contentId: String): ComicSourceAdapter? =
        adapters.values.firstOrNull { it.owns(contentId) }

    /** Registration point for future built-in or dynamically loaded source adapters. */
    @Synchronized
    fun register(adapter: ComicSourceAdapter) {
        require(adapter.descriptor.id != NATIVE_SOURCE_ID) {
            "外部漫画源不能使用保留 ID：$NATIVE_SOURCE_ID"
        }
        adapters[adapter.descriptor.id] = adapter
    }
}

internal object ComicSourceSettings {
    private const val PREFS_NAME = "miaowu_settings"
    private const val SOURCE_KEY = "comic_source"
    private const val MIRROR_KEY_PREFIX = "comic_source_mirror_"
    private const val CUSTOM_MIRROR_KEY_PREFIX = "comic_source_custom_mirror_"
    private const val TOKEN_KEY_PREFIX = "comic_source_token_"
    private const val LEGACY_MANWA_MIRROR_KEY = "manwa_mirror"
    private const val LEGACY_MANWA_CUSTOM_MIRROR_KEY = "manwa_custom_mirror"

    @Volatile
    private var applicationContext: Context? = null

    fun initialize(context: Context) {
        applicationContext = context.applicationContext
        migrateLegacyManwaSettings()
    }

    fun selectedSourceId(): String {
        val stored = preferencesOrNull()?.getString(SOURCE_KEY, ComicSourceRegistry.NATIVE_SOURCE_ID)
        return stored?.takeIf { id -> ComicSourceRegistry.sources().any { it.id == id } }
            ?: ComicSourceRegistry.NATIVE_SOURCE_ID
    }

    fun selectedSource(): ComicSourceDescriptor =
        ComicSourceRegistry.sources().first { it.id == selectedSourceId() }

    fun select(sourceId: String) {
        require(ComicSourceRegistry.sources().any { it.id == sourceId }) { "未知漫画源：$sourceId" }
        preferences().edit().putString(SOURCE_KEY, sourceId).apply()
    }

    fun selectedMirror(sourceId: String): String {
        val source = descriptor(sourceId)
        return preferencesOrNull()?.getString(MIRROR_KEY_PREFIX + sourceId, source.mirrors.firstOrNull())
            .orEmpty()
    }

    fun selectMirror(sourceId: String, url: String) {
        preferences().edit().putString(MIRROR_KEY_PREFIX + sourceId, normalizeUrl(url)).apply()
    }

    fun customMirror(sourceId: String): String =
        preferencesOrNull()?.getString(CUSTOM_MIRROR_KEY_PREFIX + sourceId, "").orEmpty()

    fun setCustomMirror(sourceId: String, url: String) {
        require(descriptor(sourceId).supportsCustomMirror) { "该漫画源不支持自定义镜像" }
        val normalized = normalizeUrl(url)
        preferences().edit()
            .putString(CUSTOM_MIRROR_KEY_PREFIX + sourceId, normalized)
            .putString(MIRROR_KEY_PREFIX + sourceId, normalized)
            .apply()
    }

    fun effectiveMirror(sourceId: String): String {
        val source = descriptor(sourceId)
        val selected = selectedMirror(sourceId)
        return customMirror(sourceId).takeIf { it.isNotBlank() && selected == it }
            ?: selected.ifBlank { source.mirrors.firstOrNull().orEmpty() }
    }

    fun token(sourceId: String): String {
        preferencesOrNull()?.getString(TOKEN_KEY_PREFIX + sourceId, "").orEmpty()
            .trim().takeIf { it.isNotBlank() }?.let { return it }
        return tokenFromCookies(sourceId)
    }

    fun captureTokenFromCookies(sourceId: String): String {
        val value = tokenFromCookies(sourceId)
        if (value.isNotBlank()) {
            preferences().edit().putString(TOKEN_KEY_PREFIX + sourceId, value).apply()
        }
        return value
    }

    fun saveLoginCookies(sourceId: String, cookies: String, loginUrl: String): String {
        val normalized = cookies.trim()
        if (normalized.isBlank()) return ""
        preferences().edit().putString(TOKEN_KEY_PREFIX + sourceId, normalized).apply()
        if (loginUrl.isNotBlank()) {
            normalized.split(';').map { it.trim() }.filter { '=' in it }.forEach {
                CookieManager.getInstance().setCookie(loginUrl, "$it; Path=/")
            }
        }
        applyTokenCookies(sourceId, normalized)
        return normalized
    }

    fun setToken(sourceId: String, value: String) {
        val normalized = value.trim()
        require(normalized.isNotBlank()) { "Token 不能为空" }
        preferences().edit().putString(TOKEN_KEY_PREFIX + sourceId, normalized).apply()
        applyTokenCookies(sourceId, normalized)
    }

    fun clearToken(sourceId: String) {
        preferences().edit().remove(TOKEN_KEY_PREFIX + sourceId).apply()
        sourceUrls(sourceId).forEach { url ->
            val cookieNames = CookieManager.getInstance().getCookie(url).orEmpty()
                .split(';')
                .map { it.substringBefore('=').trim() }
                .filter { it.isNotBlank() }
                .toSet() + TOKEN_COOKIE_NAMES
            cookieNames.forEach { name ->
                CookieManager.getInstance().setCookie(url, "$name=; Max-Age=0; Path=/")
            }
        }
        CookieManager.getInstance().flush()
    }

    private fun tokenFromCookies(sourceId: String): String {
        sourceUrls(sourceId).forEach { url ->
            val cookies = CookieManager.getInstance().getCookie(url).orEmpty()
            cookies.split(';').forEach { part ->
                val name = part.substringBefore('=').trim()
                val value = part.substringAfter('=', "").trim()
                if (value.isNotBlank() && TOKEN_COOKIE_NAMES.any { it.equals(name, ignoreCase = true) }) {
                    return value
                }
            }
        }
        return ""
    }

    private fun applyTokenCookies(sourceId: String, token: String) {
        val cookieValues = if ('=' in token) {
            token.split(';').map { it.trim() }.filter { '=' in it }
        } else {
            listOf("token=$token")
        }
        sourceUrls(sourceId).forEach { url ->
            cookieValues.forEach { CookieManager.getInstance().setCookie(url, "$it; Path=/") }
        }
        CookieManager.getInstance().flush()
    }

    private fun sourceUrls(sourceId: String): List<String> {
        val source = descriptor(sourceId)
        return (source.mirrors + customMirror(sourceId) + effectiveMirror(sourceId))
            .filter { it.isNotBlank() }
            .distinct()
    }

    private val TOKEN_COOKIE_NAMES = setOf(
        "token", "access_token", "accessToken", "auth_token", "authToken",
        "user_token", "userToken", "remember_token", "jwt"
    )

    private fun descriptor(sourceId: String): ComicSourceDescriptor =
        ComicSourceRegistry.sources().firstOrNull { it.id == sourceId }
            ?: error("未知漫画源：$sourceId")

    private fun normalizeUrl(url: String): String = url.trim().trimEnd('/')

    private fun migrateLegacyManwaSettings() {
        val prefs = preferences()
        val editor = prefs.edit()
        if (!prefs.contains(MIRROR_KEY_PREFIX + "manwa") && prefs.contains(LEGACY_MANWA_MIRROR_KEY)) {
            editor.putString(MIRROR_KEY_PREFIX + "manwa", prefs.getString(LEGACY_MANWA_MIRROR_KEY, null))
        }
        if (!prefs.contains(CUSTOM_MIRROR_KEY_PREFIX + "manwa") &&
            prefs.contains(LEGACY_MANWA_CUSTOM_MIRROR_KEY)
        ) {
            editor.putString(
                CUSTOM_MIRROR_KEY_PREFIX + "manwa",
                prefs.getString(LEGACY_MANWA_CUSTOM_MIRROR_KEY, null)
            )
        }
        editor.apply()
    }

    private fun preferencesOrNull() =
        applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun preferences() =
        checkNotNull(applicationContext) { "ComicSourceSettings 尚未初始化" }
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}

/**
 * The only comic-source entry point used by the app layer.
 *
 * This mirrors Mihon's separation: screens/repositories talk to a source manager,
 * while concrete sources and their settings remain implementation details.
 */
object ComicSourceManager {
    fun initialize(context: Context) = ComicSourceSettings.initialize(context)

    fun sources(): List<ComicSourceDescriptor> = ComicSourceRegistry.sources()
    fun externalSources(): List<ComicSourceDescriptor> =
        ComicSourceRegistry.sources().filter {
            it.visibleInUi && ComicSourceRegistry.adapter(it.id) != null
        }
    fun selectedVisibleExternalSource(): ComicSourceDescriptor? =
        externalSources().firstOrNull { it.id == selectedSourceId() } ?: externalSources().firstOrNull()
    fun source(sourceId: String): ComicSourceDescriptor? =
        sources().firstOrNull { it.id == sourceId }

    fun selectedSourceId(): String = ComicSourceSettings.selectedSourceId()
    fun selectedSource(): ComicSourceDescriptor = ComicSourceSettings.selectedSource()
    fun select(sourceId: String) = ComicSourceSettings.select(sourceId)

    fun selectedMirror(sourceId: String): String = ComicSourceSettings.selectedMirror(sourceId)
    fun selectMirror(sourceId: String, url: String) = ComicSourceSettings.selectMirror(sourceId, url)
    fun customMirror(sourceId: String): String = ComicSourceSettings.customMirror(sourceId)
    fun setCustomMirror(sourceId: String, url: String) =
        ComicSourceSettings.setCustomMirror(sourceId, url)
    fun effectiveMirror(sourceId: String): String = ComicSourceSettings.effectiveMirror(sourceId)
    fun token(sourceId: String): String = ComicSourceSettings.token(sourceId)
    fun hasToken(sourceId: String): Boolean = token(sourceId).isNotBlank()
    fun captureTokenFromCookies(sourceId: String): String =
        ComicSourceSettings.captureTokenFromCookies(sourceId)
    fun saveLoginCookies(sourceId: String, cookies: String, loginUrl: String): String =
        ComicSourceSettings.saveLoginCookies(sourceId, cookies, loginUrl)
    fun setToken(sourceId: String, value: String) = ComicSourceSettings.setToken(sourceId, value)
    fun clearToken(sourceId: String) = ComicSourceSettings.clearToken(sourceId)

    fun isExternal(sourceId: String): Boolean = ComicSourceRegistry.adapter(sourceId) != null
    fun isExternalContent(contentId: String): Boolean =
        ComicSourceRegistry.adapterForContent(contentId) != null
    fun sourceForContent(contentId: String): ComicSourceDescriptor? =
        ComicSourceRegistry.adapterForContent(contentId)?.descriptor

    suspend fun list(page: Int, keyword: String?): Result<PageData<DramaItem>>? =
        ComicSourceRegistry.selectedAdapter()?.list(page, keyword)

    suspend fun homeColumns(): Result<List<IndexColumn>>? =
        ComicSourceRegistry.selectedAdapter()?.homeColumns()

    suspend fun sourceList(sourceId: String, page: Int, keyword: String?): Result<PageData<DramaItem>>? =
        ComicSourceRegistry.adapter(sourceId)?.list(page, keyword)

    suspend fun sourceHomeColumns(sourceId: String): Result<List<IndexColumn>>? =
        ComicSourceRegistry.adapter(sourceId)?.homeColumns()

    suspend fun detail(id: String): Result<DramaDetail>? =
        ComicSourceRegistry.adapterForContent(id)?.detail(id)

    suspend fun chapter(id: String): Result<DramaSeriesDetail>? =
        ComicSourceRegistry.adapterForContent(id)?.chapter(id)

    /**
     * Shared image pipeline exposed to Coil. Source-specific decoding stays behind
     * this facade; additional adapters can later contribute interceptors here.
     */
    val imageClient: OkHttpClient
        get() = ManwaComicSource.imageClient
}
