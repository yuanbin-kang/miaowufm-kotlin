package com.miaowufm.player.ui.reader

import android.view.KeyEvent

/**
 * 阅读器音量键翻页的全局分发器。
 * 只在小说/漫画阅读页开启设置时注册处理器，离开阅读页或关闭设置后恢复系统音量键默认行为。
 */
object ReaderVolumeKeyPageTurnDispatcher {
    private data class RegisteredHandler(
        val token: Any,
        val onPageTurn: (ReaderVolumePageTurnDirection) -> Boolean
    )

    @Volatile
    private var registeredHandler: RegisteredHandler? = null

    fun register(token: Any, onPageTurn: (ReaderVolumePageTurnDirection) -> Boolean) {
        registeredHandler = RegisteredHandler(token, onPageTurn)
    }

    fun unregister(token: Any) {
        if (registeredHandler?.token === token) {
            registeredHandler = null
        }
    }

    fun dispatch(event: KeyEvent): Boolean {
        val direction = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> ReaderVolumePageTurnDirection.PREVIOUS
            KeyEvent.KEYCODE_VOLUME_DOWN -> ReaderVolumePageTurnDirection.NEXT
            else -> return false
        }
        val handler = registeredHandler ?: return false
        if (event.action != KeyEvent.ACTION_DOWN) return true
        if (event.repeatCount > 0) return true
        return handler.onPageTurn(direction)
    }
}

enum class ReaderVolumePageTurnDirection {
    PREVIOUS,
    NEXT
}
