package com.miaowufm.player.data.auth

import android.content.Context
import com.miaowufm.player.data.security.SecureValueStore

object AppControlStore {
    private const val PREFS_NAME = "miaowufm_app_control"
    // v2：强制资源密码后废弃旧 VIP/管理员免密码 token，避免旧 token 继续让弹窗不显示。
    private const val KEY_RESOURCE_TOKEN = "resource_token_v2"
    private const val KEY_RESOURCE_FINGERPRINT = "resource_fingerprint_v2"
    private const val KEY_RESOURCE_EXPIRES_AT = "resource_expires_at_v1"
    private const val KEY_THIRD_PARTY_SOURCE_TOKEN = "third_party_source_token_v1"
    private const val KEY_THIRD_PARTY_SOURCE_FINGERPRINT = "third_party_source_fingerprint_v1"
    private const val KEY_DISMISSED_PREFIX = "dismissed_"
    private val shownThisLaunch = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    @Volatile
    private var appContext: Context? = null

    @Volatile
    var updateRequired: Boolean = false
        private set

    // 后台"功能开关"（/api/app/control 的 featureFlags）在服务端下线某个板块时，
    // 客户端要能真的不再展示入口；之前这个字段只是被解析出来、没人读。
    // 默认全开：服务端没发过控制接口时不能把用户已经能用的功能藏掉。
    @Volatile
    private var featureFlags: com.miaowufm.player.data.model.AppFeatureFlags =
        com.miaowufm.player.data.model.AppFeatureFlags()

    fun updateFeatureFlags(flags: com.miaowufm.player.data.model.AppFeatureFlags) {
        featureFlags = flags
    }

    fun isFeatureEnabled(key: String): Boolean = when (key) {
        "drama" -> featureFlags.drama
        "book" -> featureFlags.book
        "comic" -> featureFlags.comic
        "search" -> featureFlags.search
        "download" -> featureFlags.download
        "tip" -> featureFlags.tip
        "comment" -> featureFlags.comment
        "danmaku" -> featureFlags.danmaku
        "resource_password" -> featureFlags.resourcePassword
        "payment" -> featureFlags.payment
        // 认不出的键一律放行：新增开关应该由服务端与客户端一起认，
        // 不能让一个老版本客户端因为不认识就把功能藏掉。
        else -> true
    }

    @Volatile
    var resourceAccessRequired: Boolean = false
        private set

    @Volatile
    var resourceToken: String? = null
        private set

    @Volatile
    var resourceFingerprint: String? = null
        private set

    @Volatile
    private var resourceExpiresAt: Long = 0L

    @Volatile
    var thirdPartySourceToken: String? = null
        private set

    @Volatile
    var thirdPartySourceFingerprint: String? = null
        private set

    fun initialize(context: Context) {
        appContext = context.applicationContext
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        resourceToken = SecureValueStore.getString(context, prefs, KEY_RESOURCE_TOKEN)
        resourceFingerprint = SecureValueStore.getString(context, prefs, KEY_RESOURCE_FINGERPRINT)
        val storedResourceExpiresAt = SecureValueStore.getString(context, prefs, KEY_RESOURCE_EXPIRES_AT)
        resourceExpiresAt = storedResourceExpiresAt?.toLongOrNull() ?: 0L
        // 旧版 release/debug 只保存 token/fingerprint，没有单独保存 expiresIn。
        // 资源接口继续由服务端验签；令牌失效时，AuthInterceptor 收到 423/460 后清理。
        // 第三方源授权按服务端密码指纹持久保存。密码变化后服务端会返回未授权，
        // 客户端随即清除旧令牌并重新显示输入页；密码不变时无需重复输入。
        thirdPartySourceToken = SecureValueStore.getString(context, prefs, KEY_THIRD_PARTY_SOURCE_TOKEN)
        thirdPartySourceFingerprint = SecureValueStore.getString(context, prefs, KEY_THIRD_PARTY_SOURCE_FINGERPRINT)
    }

    fun setUpdateRequired(required: Boolean) {
        updateRequired = required
    }

    fun setResourceAccessRequired(required: Boolean) {
        resourceAccessRequired = required
    }

    fun blocksRemoteResources(): Boolean = resourceAccessRequired && resourceToken.isNullOrBlank()

    fun resourceAccessExpiresAt(): Long = resourceExpiresAt

    fun saveResourceAccess(token: String, fingerprint: String, expiresInSeconds: Long = 0L) {
        resourceToken = token.takeIf { it.isNotBlank() }
        resourceFingerprint = fingerprint.takeIf { it.isNotBlank() }
        resourceExpiresAt = if (expiresInSeconds > 0L) {
            (System.currentTimeMillis() / 1000L) + expiresInSeconds
        } else {
            0L
        }
        val context = appContext ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        SecureValueStore.putString(context, prefs, KEY_RESOURCE_TOKEN, resourceToken)
        SecureValueStore.putString(context, prefs, KEY_RESOURCE_FINGERPRINT, resourceFingerprint)
        // 始终写入标记；"0" 代表服务端本次未给出本地过期时间，
        // 与旧版“从未保存过有效期”区分，避免每次启动误清新授权。
        SecureValueStore.putString(context, prefs, KEY_RESOURCE_EXPIRES_AT, resourceExpiresAt.toString())
        if (!resourceToken.isNullOrBlank()) resourceAccessRequired = false
    }

    fun clearResourceAccess() {
        resourceToken = null
        resourceFingerprint = null
        resourceExpiresAt = 0L
        val context = appContext ?: return
        SecureValueStore.remove(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
            KEY_RESOURCE_TOKEN,
            KEY_RESOURCE_FINGERPRINT,
            KEY_RESOURCE_EXPIRES_AT
        )
    }

    fun saveThirdPartySourceAccess(token: String, fingerprint: String) {
        thirdPartySourceToken = token.takeIf { it.isNotBlank() }
        thirdPartySourceFingerprint = fingerprint.takeIf { it.isNotBlank() }
        val context = appContext ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        SecureValueStore.putString(context, prefs, KEY_THIRD_PARTY_SOURCE_TOKEN, thirdPartySourceToken)
        SecureValueStore.putString(context, prefs, KEY_THIRD_PARTY_SOURCE_FINGERPRINT, thirdPartySourceFingerprint)
    }

    fun clearThirdPartySourceAccess() {
        thirdPartySourceToken = null
        thirdPartySourceFingerprint = null
        val context = appContext ?: return
        SecureValueStore.remove(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
            KEY_THIRD_PARTY_SOURCE_TOKEN,
            KEY_THIRD_PARTY_SOURCE_FINGERPRINT
        )
    }

    fun hasValidResourceAccess(fingerprint: String?): Boolean {
        // 资源密码开启时，服务端必须下发非空 fingerprint。fingerprint 为空不能视为已通过，
        // 否则旧配置迁移或接口异常时客户端会误判为已验证，从而不弹出密码框。
        if (fingerprint.isNullOrBlank()) return false
        if (resourceToken.isNullOrBlank()) return false
        if (resourceFingerprint != fingerprint) return false

        val nowSeconds = System.currentTimeMillis() / 1000L
        if (resourceExpiresAt > 0L && nowSeconds >= resourceExpiresAt) {
            clearResourceAccess()
            return false
        }
        return true
    }

    fun isDismissed(type: String, key: String?): Boolean {
        if (key.isNullOrBlank()) return false
        val context = appContext ?: return false
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DISMISSED_PREFIX + type + "_" + key, false)
    }

    fun wasShownThisLaunch(type: String, key: String?): Boolean {
        if (key.isNullOrBlank()) return false
        return shownThisLaunch.contains(type + "_" + key)
    }

    fun markShownThisLaunch(type: String, key: String?) {
        if (key.isNullOrBlank()) return
        shownThisLaunch.add(type + "_" + key)
    }

    fun markDismissed(type: String, key: String?) {
        if (key.isNullOrBlank()) return
        val context = appContext ?: return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DISMISSED_PREFIX + type + "_" + key, true)
            .apply()
    }
}
