package com.miaowufm.player.data.auth

import android.annotation.SuppressLint
import android.content.Context
import com.google.gson.Gson
import com.miaowufm.player.data.model.CloudUser
import com.miaowufm.player.data.security.SecureValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object CloudAccountStore {
    private val _pendingInviteCodeFlow = MutableStateFlow("")
    val pendingInviteCodeFlow: StateFlow<String> = _pendingInviteCodeFlow
    private val _pendingInviteOpenRequestFlow = MutableStateFlow(0L)
    val pendingInviteOpenRequestFlow: StateFlow<Long> = _pendingInviteOpenRequestFlow
    private val _loginState = MutableStateFlow(false)
    val loginState: StateFlow<Boolean> = _loginState
    private const val PREFS_NAME = "miaowufm_cloud_account"
    private const val KEY_USER_TOKEN = "user_token"
    private const val KEY_USER = "user"
    private const val KEY_AVATAR_URL = "avatar_url"
    private const val KEY_PENDING_INVITE_CODE = "pending_invite_code"
    private const val KEY_VIP_SPLASH_SKIP_ENABLED = "vip_splash_skip_enabled"

    @Volatile
    private var appContext: Context? = null
    private val gson = Gson()

    private fun primaryAvatarOf(user: CloudUser?): String {
        user ?: return ""
        // rawAvatarUrl 是服务端/图床原始可访问地址，优先级必须高于代理头像地址。
        // 代理地址异常时仍然能显示头像，避免“上传成功但头像不显示”。
        return sequenceOf(user.rawAvatarUrl, user.avatarUrl, user.avatar)
            .map { it?.trim().orEmpty() }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
    }

    @Volatile
    var userToken: String? = null
        private set

    @Volatile
    var currentUser: CloudUser? = null
        private set

    fun initialize(context: Context) {
        appContext = context.applicationContext
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        userToken = SecureValueStore.getString(context, prefs, KEY_USER_TOKEN)
        val cachedAvatar = SecureValueStore.getString(context, prefs, KEY_USER)?.let { raw ->
            runCatching { gson.fromJson(raw, CloudUser::class.java) }.getOrNull()
        }
        val savedAvatar = SecureValueStore.getString(context, prefs, KEY_AVATAR_URL)?.trim().orEmpty()
        currentUser = cachedAvatar?.let { user ->
            // 只保留服务端头像地址，不使用本地 file:// 兜底，避免掩盖服务端 404 问题。
            val avatar = primaryAvatarOf(user).ifBlank { savedAvatar }
            if (avatar.isNotBlank()) user.copy(avatarUrl = avatar, avatar = avatar) else user
        }
        _pendingInviteCodeFlow.value = pendingInviteCode()
        _loginState.value = isLoggedIn()
    }

    fun save(userToken: String, user: CloudUser) {
        this.userToken = userToken
        val merged = mergeKeepAvatar(user)
        this.currentUser = merged
        _loginState.value = true
        val context = appContext ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        SecureValueStore.putString(context, prefs, KEY_USER_TOKEN, userToken)
        SecureValueStore.putString(context, prefs, KEY_USER, gson.toJson(merged))
        primaryAvatarOf(merged).takeIf(String::isNotBlank)?.let {
            SecureValueStore.putString(context, prefs, KEY_AVATAR_URL, it)
        }
    }

    fun updateUser(user: CloudUser) {
        val merged = mergeKeepAvatar(user)
        currentUser = merged
        if (!userToken.isNullOrBlank()) _loginState.value = true
        val context = appContext ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        SecureValueStore.putString(context, prefs, KEY_USER, gson.toJson(merged))
        primaryAvatarOf(merged).takeIf(String::isNotBlank)?.let {
            SecureValueStore.putString(context, prefs, KEY_AVATAR_URL, it)
        }
    }

    private fun mergeKeepAvatar(user: CloudUser): CloudUser {
        // 云端返回的新头像优先，旧缓存其次；不再使用本地 file:// 兜底。
        val newAvatar = primaryAvatarOf(user)
        if (newAvatar.isNotBlank()) return user.copy(avatarUrl = newAvatar, avatar = newAvatar)

        val old = currentUser
        val context = appContext
        val oldAvatar = (old?.avatarUrl ?: old?.avatar ?: context?.let {
            SecureValueStore.getString(it, it.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE), KEY_AVATAR_URL)
        })?.trim().orEmpty()
        if (oldAvatar.isNotBlank()) return user.copy(avatarUrl = oldAvatar, avatar = oldAvatar)

        return user
    }


    fun savePendingInviteCode(code: String) {
        val normalized = code.filter { it.isLetterOrDigit() }.take(8).uppercase()
        if (normalized.length != 8) return
        val context = appContext ?: return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_INVITE_CODE, normalized)
            .apply()
        _pendingInviteCodeFlow.value = normalized
        // 使用递增请求号而不是一次性布尔值：冷启动和 singleTask 的 onNewIntent
        // 都能可靠通知 Compose 导航层打开注册入口，同时避免同一链接被重复处理。
        _pendingInviteOpenRequestFlow.value = _pendingInviteOpenRequestFlow.value + 1L
    }

    fun pendingInviteCode(): String {
        val context = appContext ?: return ""
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PENDING_INVITE_CODE, "")
            ?.filter { it.isLetterOrDigit() }
            ?.take(8)
            ?.uppercase()
            .orEmpty()
    }


    fun clearPendingInviteCode() {
        val context = appContext ?: return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PENDING_INVITE_CODE)
            .apply()
    }

    @SuppressLint("ApplySharedPref")
    fun clear() {
        userToken = null
        currentUser = null
        _loginState.value = false
        val context = appContext ?: return
        // 注销必须在返回前同步清除令牌，避免进程突然结束后旧会话被恢复。
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    fun isLoggedIn(): Boolean = !userToken.isNullOrBlank() && currentUser != null

    fun vipSplashSkipEnabled(): Boolean {
        val context = appContext ?: return false
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_VIP_SPLASH_SKIP_ENABLED, false)
    }

    fun setVipSplashSkipEnabled(enabled: Boolean) {
        val context = appContext ?: return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_VIP_SPLASH_SKIP_ENABLED, enabled)
            .apply()
    }

    fun reconcileVipSplashSkip(canUseVipSkip: Boolean) {
        if (!canUseVipSkip) setVipSplashSkipEnabled(false)
    }

    fun shouldSkipSplashForVip(): Boolean {
        val user = currentUser ?: return false
        val now = System.currentTimeMillis() / 1000L
        val eligible = user.isAdmin || user.vipPermanent || user.vipExpireAt > now
        return eligible && vipSplashSkipEnabled()
    }
}
