package com.miaowufm.player.data.oauth

import android.app.Activity
import android.content.Context
import android.content.Intent

/**
 * QQ / 微信登录已从当前开发版移除。
 *
 * 这个文件只保留一个不依赖任何第三方 SDK 的兼容占位实现，用来覆盖旧版本中仍然引用
 * 旧版本里引用了 QQ / 微信 SDK 类型，增量覆盖项目时如果旧源码残留，就会继续报未解析引用。
 */
data class SocialUser(
    val platform: String,
    val openId: String = "",
    val unionId: String = "",
    val accessToken: String = "",
    val nickname: String = "",
    val avatar: String = ""
)

typealias SocialLoginResult = SocialUser

interface SocialLoginCallback {
    fun onSuccess(result: SocialLoginResult) = Unit
    fun onError(message: String) = Unit
    fun onCancel() = Unit
}

object SocialLoginManager {
    const val QQ_LOGIN_DISABLED_MESSAGE: String = "QQ 登录已移除，请使用账号登录"
    const val WECHAT_LOGIN_DISABLED_MESSAGE: String = "微信登录已移除，请使用账号登录"

    fun init(context: Context) = Unit

    fun release() = Unit

    fun loginQQ(
        activity: Activity,
        onSuccess: (SocialLoginResult) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        onError(QQ_LOGIN_DISABLED_MESSAGE)
    }

    fun loginQQ(activity: Activity, callback: SocialLoginCallback) {
        callback.onError(QQ_LOGIN_DISABLED_MESSAGE)
    }

    fun loginWithQQ(
        activity: Activity,
        onSuccess: (SocialLoginResult) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        loginQQ(activity, onSuccess, onError)
    }

    fun loginWithQQ(activity: Activity, callback: SocialLoginCallback) {
        callback.onError(QQ_LOGIN_DISABLED_MESSAGE)
    }

    fun loginWechat(
        context: Context,
        onSuccess: (SocialLoginResult) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        onError(WECHAT_LOGIN_DISABLED_MESSAGE)
    }

    fun loginWechat(context: Context, callback: SocialLoginCallback) {
        callback.onError(WECHAT_LOGIN_DISABLED_MESSAGE)
    }

    fun loginWeChat(
        context: Context,
        onSuccess: (SocialLoginResult) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        loginWechat(context, onSuccess, onError)
    }

    fun loginWeChat(context: Context, callback: SocialLoginCallback) {
        callback.onError(WECHAT_LOGIN_DISABLED_MESSAGE)
    }

    fun loginWithWechat(
        context: Context,
        onSuccess: (SocialLoginResult) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        loginWechat(context, onSuccess, onError)
    }

    fun loginWithWechat(context: Context, callback: SocialLoginCallback) {
        callback.onError(WECHAT_LOGIN_DISABLED_MESSAGE)
    }

    fun loginWithWeChat(
        context: Context,
        onSuccess: (SocialLoginResult) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        loginWechat(context, onSuccess, onError)
    }

    fun loginWithWeChat(context: Context, callback: SocialLoginCallback) {
        callback.onError(WECHAT_LOGIN_DISABLED_MESSAGE)
    }

    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean = false

    fun handleActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean = false

    fun handleWxIntent(intent: Intent?): Boolean = false

    fun handleWxIntent(intent: Intent?, callback: SocialLoginCallback): Boolean {
        callback.onError(WECHAT_LOGIN_DISABLED_MESSAGE)
        return false
    }


    fun handleWechatIntent(intent: Intent?): Boolean = false

    fun handleWechatIntent(intent: Intent?, callback: SocialLoginCallback): Boolean {
        callback.onError(WECHAT_LOGIN_DISABLED_MESSAGE)
        return false
    }

    fun handleWeChatIntent(intent: Intent?): Boolean = false

    fun handleWeChatIntent(intent: Intent?, callback: SocialLoginCallback): Boolean {
        callback.onError(WECHAT_LOGIN_DISABLED_MESSAGE)
        return false
    }
}
