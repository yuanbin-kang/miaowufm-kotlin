package com.miaowufm.player.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 全局瞬态加载层状态。
 *
 * 所有页面级、支付、搜索和下拉刷新加载都登记到同一个窗口级 Host，避免 OEM 对 Dialog
 * content 区域/insets 处理不同导致“视觉居中但并非物理屏幕居中”。同一时间允许多个调用方登记，
 * 只有最后一个请求结束后加载层才会真正消失。
 */
@Stable
class GlobalLoadingOverlayState {
    private val requests = mutableStateMapOf<Any, Float>()

    val isVisible: Boolean
        get() = requests.isNotEmpty()

    val alpha: Float
        get() = requests.values.maxOrNull()?.coerceIn(0f, 1f) ?: 0f

    fun update(token: Any, alpha: Float) {
        val normalized = alpha.coerceIn(0f, 1f)
        if (normalized <= 0f) {
            requests.remove(token)
        } else {
            requests[token] = normalized
        }
    }

    fun remove(token: Any) {
        requests.remove(token)
    }
}

val LocalGlobalLoadingOverlay = staticCompositionLocalOf<GlobalLoadingOverlayState?> { null }
