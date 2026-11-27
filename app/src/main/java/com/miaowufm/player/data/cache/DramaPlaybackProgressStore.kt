package com.miaowufm.player.data.cache

import android.content.Context

object DramaPlaybackProgressStore {
    private const val PREFS_NAME = "miaowu_episode_playback_progress"

    fun readPosition(context: Context, dramaId: String?, seriesId: String): Long {
        val key = entryKey(dramaId, seriesId) ?: return 0L
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong("${key}_position", 0L)
            .coerceAtLeast(0L)
    }

    fun readDuration(context: Context, dramaId: String?, seriesId: String): Long {
        val key = entryKey(dramaId, seriesId) ?: return 0L
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong("${key}_duration", 0L)
            .coerceAtLeast(0L)
    }

    fun readSubtitleOffset(context: Context, dramaId: String?, seriesId: String): Long {
        val key = entryKey(dramaId, seriesId) ?: return 0L
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong("${key}_subtitle_offset", 0L)
    }

    fun save(context: Context, dramaId: String?, seriesId: String, position: Long, duration: Long) {
        val key = entryKey(dramaId, seriesId) ?: return
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong("${key}_position", position.coerceAtLeast(0L))
            .putLong("${key}_duration", duration.coerceAtLeast(0L))
            .apply()
    }

    fun saveSubtitleOffset(context: Context, dramaId: String?, seriesId: String, offsetMs: Long) {
        val key = entryKey(dramaId, seriesId) ?: return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        if (offsetMs == 0L) {
            editor.remove("${key}_subtitle_offset")
        } else {
            editor.putLong("${key}_subtitle_offset", offsetMs)
        }
        // 微调是用户显式操作，数据极小；同步落盘保证刚调完就清后台也不会丢记录。
        editor.commit()
    }

    private fun entryKey(dramaId: String?, seriesId: String): String? {
        val drama = dramaId?.trim().orEmpty()
        val series = seriesId.trim()
        if (series.isBlank()) return null
        return stableCacheKey("$drama::$series")
    }
}
