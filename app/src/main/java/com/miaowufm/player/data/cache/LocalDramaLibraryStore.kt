package com.miaowufm.player.data.cache

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.miaowufm.player.data.model.CloudPlaybackRecord
import com.miaowufm.player.data.model.DramaDetail
import com.miaowufm.player.data.model.DramaItem
import com.miaowufm.player.player.TrackInfo

/**
 * 非 VIP / 未登录用户使用的本地收藏和历史。
 * 这里只落到本机 SharedPreferences，不调用云端接口，不参与多端同步。
 */
object LocalDramaLibraryStore {
    private const val PREFS_NAME = "miaowufm_local_drama_library"
    private const val KEY_FAVORITES = "favorites_json"
    private const val KEY_PLAYBACK = "playback_json"
    private const val MAX_FAVORITES = 300
    private const val MAX_PLAYBACK = 200

    @Volatile
    private var appContext: Context? = null
    private val gson = Gson()
    private val dramaListType = TypeToken.getParameterized(List::class.java, DramaItem::class.java).type
    private val playbackListType = TypeToken.getParameterized(List::class.java, CloudPlaybackRecord::class.java).type

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun favoriteIds(): Set<String> = favorites().map { it.dramaId }.filter { it.isNotBlank() }.toSet()

    fun favorites(): List<DramaItem> {
        val context = appContext ?: return emptyList()
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_FAVORITES, null)
        return runCatching { gson.fromJson<List<DramaItem>>(raw ?: "[]", dramaListType).orEmpty() }
            .getOrDefault(emptyList())
            .filter { it.dramaId.isNotBlank() }
            .distinctBy { it.dramaId }
            .take(MAX_FAVORITES)
    }

    fun playbackRecords(): List<CloudPlaybackRecord> {
        val context = appContext ?: return emptyList()
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_PLAYBACK, null)
        return runCatching { gson.fromJson<List<CloudPlaybackRecord>>(raw ?: "[]", playbackListType).orEmpty() }
            .getOrDefault(emptyList())
            .filter { it.dramaId.isNotBlank() }
            .sortedByDescending { it.updatedAt }
            .distinctBy { it.dramaId to it.seriesId }
            .take(MAX_PLAYBACK)
    }

    fun setFavorite(detail: DramaDetail, favorite: Boolean): List<DramaItem> {
        val did = detail.dramaId.trim()
        if (did.isBlank()) return favorites()
        val current = favorites().filterNot { it.dramaId == did }
        val next = if (favorite) listOf(detail.toDramaItem()) + current else current
        writeFavorites(next.take(MAX_FAVORITES))
        return favorites()
    }

    fun setFavoriteByItem(item: DramaItem, favorite: Boolean): List<DramaItem> {
        val did = item.dramaId.trim()
        if (did.isBlank()) return favorites()
        val current = favorites().filterNot { it.dramaId == did }
        val next = if (favorite) listOf(item) + current else current
        writeFavorites(next.take(MAX_FAVORITES))
        return favorites()
    }

    fun deleteFavorites(dramaIds: Set<String>): List<DramaItem> {
        val ids = dramaIds.filter { it.isNotBlank() }.toSet()
        val next = favorites().filterNot { it.dramaId in ids }
        writeFavorites(next)
        return favorites()
    }

    fun upsertPlayback(track: TrackInfo, positionMs: Long, durationMs: Long): List<CloudPlaybackRecord> {
        val did = track.dramaId?.trim().orEmpty()
        val sid = track.seriesId.trim()
        if (did.isBlank() || sid.isBlank()) return playbackRecords()
        val safeDuration = durationMs.coerceAtLeast(0L)
        val safePosition = if (safeDuration > 0L && positionMs >= safeDuration - 15_000L) 0L else positionMs.coerceAtLeast(0L)
        val percent = if (safeDuration > 0L) ((safePosition * 100L) / safeDuration).toInt().coerceIn(0, 100) else 0
        val record = CloudPlaybackRecord(
            dramaId = did,
            name = track.dramaName ?: "未知剧目",
            coverImgUrl = track.coverUrl,
            seriesId = sid,
            seriesName = track.title,
            positionMs = safePosition,
            durationMs = safeDuration,
            progressPercent = percent,
            updatedAt = System.currentTimeMillis()
        )
        val next = (listOf(record) + playbackRecords().filterNot { it.dramaId == did && it.seriesId == sid })
            .sortedByDescending { it.updatedAt }
            .take(MAX_PLAYBACK)
        writePlayback(next)
        return playbackRecords()
    }

    fun deletePlayback(dramaIds: Set<String>): List<CloudPlaybackRecord> {
        val ids = dramaIds.filter { it.isNotBlank() }.toSet()
        val next = playbackRecords().filterNot { it.dramaId in ids }
        writePlayback(next)
        return playbackRecords()
    }

    fun clearPlayback(): List<CloudPlaybackRecord> {
        writePlayback(emptyList())
        return emptyList()
    }

    private fun writeFavorites(items: List<DramaItem>) {
        val context = appContext ?: return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FAVORITES, gson.toJson(items.filter { it.dramaId.isNotBlank() }.distinctBy { it.dramaId }.take(MAX_FAVORITES)))
            .apply()
    }

    private fun writePlayback(items: List<CloudPlaybackRecord>) {
        val context = appContext ?: return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PLAYBACK, gson.toJson(items.filter { it.dramaId.isNotBlank() }.distinctBy { it.dramaId }.take(MAX_PLAYBACK)))
            .apply()
    }

    private fun DramaDetail.toDramaItem(): DramaItem = DramaItem(
        dramaId = dramaId,
        name = name,
        dramaType = dramaType,
        synopsis = synopsis,
        coverImgUrl = coverImgUrl,
        cover = cover,
        coverUrl = coverUrl,
        coverImg = coverImg,
        coverImgName = coverImgName,
        coverImageUrl = coverImageUrl,
        imageUrl = imageUrl,
        imgUrl = imgUrl,
        picUrl = picUrl,
        posterImage = posterImage,
        posterUrl = posterUrl,
        backgroundImgUrl = backgroundImgUrl,
        backgroundImageUrl = backgroundImageUrl,
        bannerImgUrl = bannerImgUrl,
        verticalCoverImgUrl = verticalCoverImgUrl,
        horizontalCoverImgUrl = horizontalCoverImgUrl,
        comicsCover = comicsCover,
        comicPic = comicPic,
        comicsCoverBase64 = comicsCoverBase64,
        coverImgOssId = coverImgOssId,
        stateFlag = stateFlag,
        dramaSeriesTotal = dramaSeriesTotal,
        playNum = playNum,
        listenPermission = listenPermission,
        price = price,
        dramaLabelNameList = dramaLabelNameList,
        collectNum = collectNum,
        isRelease = isRelease
    )
}
