package com.miaowufm.player.wxapi

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.miaowufm.player.data.oauth.SocialLoginManager

/**
 * 微信登录已移除后的兼容入口。
 *
 * 旧版本项目里可能还残留 AndroidManifest 或源码引用到 wxapi.WXEntryActivity。
 * 这里不再接入微信 SDK，只负责吃掉回调 Intent，避免编译期继续引用旧的 SDK / 旧方法。
 */
class WXEntryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SocialLoginManager.handleWechatIntent(intent)
        finish()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        SocialLoginManager.handleWechatIntent(intent)
        finish()
    }
}
