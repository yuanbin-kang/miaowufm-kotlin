package com.miaowufm.player.player

import android.content.Context

/**
 * Lightweight-variant implementation. It preserves the player-manager contract without
 * referencing or packaging any Tencent LiteAV classes.
 */
internal class TencentAudioEngine(
    context: Context,
    private val listener: Listener
) {
    interface Listener {
        fun onPrepared(durationMs: Long)
        fun onProgress(positionMs: Long, durationMs: Long, playableDurationMs: Long)
        fun onBuffering(isBuffering: Boolean)
        fun onPlayingChanged(isPlaying: Boolean)
        fun onEnded()
        fun onError(message: String)
        fun onSeekComplete()
    }

    val isConfigured: Boolean = false

    fun prepare(
        url: String,
        headers: Map<String, String>,
        autoPlay: Boolean,
        startPositionMs: Long,
        speed: Float
    ): Boolean {
        listener.onError("当前轻量版未包含腾讯播放器，请使用系统播放器或安装 full 版本")
        return false
    }

    fun play() = Unit
    fun pause() = Unit
    fun seekTo(positionMs: Long) = Unit
    fun setSpeed(speed: Float) = Unit
    fun stop(clearMedia: Boolean) = Unit
    fun release() = Unit
    fun isPlaying(): Boolean = false
    fun hasMedia(): Boolean = false
    fun isBuffering(): Boolean = false
    fun positionMs(): Long = 0L
    fun durationMs(): Long = 0L
    fun shouldResumeAfterSeek(): Boolean = false
}
