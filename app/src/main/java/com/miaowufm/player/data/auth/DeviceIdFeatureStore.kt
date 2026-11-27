package com.miaowufm.player.data.auth

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.util.Locale

data class DeviceIdFeatureState(
    val oldDeviceLoginEnabled: Boolean = true,
    val disabledReason: String = ""
)

/**
 * 稳定设备 ID 与免密登录功能状态。
 *
 * 设备身份用于客户端会话、设备管理和服务端设备登记，必须独立于“旧设备免密登录”开关持续发送。
 * 免密开关只控制是否允许使用旧设备一键登录，不能再把设备身份本身一起关闭。
 * 设备 ID 只使用 ANDROID_ID，不使用 Widevine、不使用随机本地 ID、不把 ID 保存到本地。
 */
object DeviceIdFeatureStore {
    private const val PREFS_NAME = "miaowu_device_id_feature"
    private const val KEY_OLD_DEVICE_LOGIN_ENABLED = "old_device_login_enabled"
    private const val DEVICE_ID_PREFIX = "mw-"
    private const val DEVICE_ID_SALT = "MiaoWuFM.DeviceId.AndroidIdOnly.V1"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var cachedDeviceId: String? = null

    private val _state = MutableStateFlow(DeviceIdFeatureState())
    val state: StateFlow<DeviceIdFeatureState> = _state.asStateFlow()

    fun initialize(context: Context) {
        val app = context.applicationContext
        appContext = app
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _state.value = DeviceIdFeatureState(
            oldDeviceLoginEnabled = prefs.getBoolean(KEY_OLD_DEVICE_LOGIN_ENABLED, true),
            disabledReason = ""
        )
        // 设备身份是网络/设备管理基础能力，与免密登录开关解耦；初始化时提前预热，
        // 避免第一个客户端会话在设备 ID 尚未准备好时签发一个不含 deviceId 的 token。
        cachedDeviceId = null
        getDeviceIdOrNull()
    }

    fun isOldDeviceLoginEnabled(): Boolean = _state.value.oldDeviceLoginEnabled

    fun setOldDeviceLoginEnabled(enabled: Boolean) {
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean(KEY_OLD_DEVICE_LOGIN_ENABLED, enabled)
            ?.apply()
        _state.value = _state.value.copy(
            oldDeviceLoginEnabled = enabled,
            disabledReason = if (enabled) "" else _state.value.disabledReason
        )
    }

    fun getDeviceIdOrNull(): String? {
        cachedDeviceId?.let { return it }
        // 初始化前不要把一次正常的生命周期竞态永久记录成“设备 ID 不可用”。
        if (appContext == null) return null

        return runCatching { buildStrictAndroidId() }
            .onSuccess { cachedDeviceId = it }
            .onFailure { error ->
                disableBecauseDeviceIdUnavailable(
                    error.message?.takeIf { it.isNotBlank() } ?: "当前设备无法生成稳定设备 ID，免密登录已自动关闭"
                )
            }
            .getOrNull()
    }

    fun requireDeviceIdForOldDeviceLogin(): String? {
        if (!_state.value.oldDeviceLoginEnabled) return null
        return getDeviceIdOrNull()
    }

    fun disableBecauseDeviceIdUnavailable(reason: String) {
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putBoolean(KEY_OLD_DEVICE_LOGIN_ENABLED, false)
            ?.apply()
        _state.value = DeviceIdFeatureState(
            oldDeviceLoginEnabled = false,
            disabledReason = reason.ifBlank { "当前设备无法生成稳定设备 ID，免密登录已自动关闭" }
        )
    }

    @SuppressLint("HardwareIds")
    private fun buildStrictAndroidId(): String {
        val context = appContext ?: throw IllegalStateException("AuthInterceptor 尚未初始化，无法读取设备 ID")
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        )?.trim().orEmpty()

        require(androidId.isNotBlank()) {
            "当前设备未返回 ANDROID_ID，免密登录已自动关闭"
        }
        require(!androidId.equals("9774d56d682e549c", ignoreCase = true)) {
            "当前设备返回了无效的系统默认 ANDROID_ID，免密登录已自动关闭"
        }

        val source = "android_id:${context.packageName}:$androidId"
        return DEVICE_ID_PREFIX + sha256Hex("$DEVICE_ID_SALT|$source").take(12)
    }

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte ->
            String.format(Locale.US, "%02x", byte.toInt() and 0xFF)
        }
    }
}
