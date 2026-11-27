package com.miaowufm.player.web

import androidx.annotation.Keep
import com.miaowufm.player.data.cache.LocalDramaLibraryStore
import com.miaowufm.player.data.model.DramaDetail
import com.miaowufm.player.data.model.DramaItem
import com.miaowufm.player.data.model.DramaSeries
import com.miaowufm.player.data.model.IndexColumn
import com.miaowufm.player.data.repo.MiaoWuRepository
import com.miaowufm.player.player.AudioPlayerManager
import com.miaowufm.player.player.TrackInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Keep data class WebEnvelope<T>(val ok: Boolean, val data: T? = null, val error: String? = null)
@Keep data class WebMedia(val id: String, val title: String, val coverUrl: String? = null, val synopsis: String? = null, val episodes: Int = 0, val playCount: Long = 0, val contentType: String = "drama")
@Keep data class WebColumn(val id: String, val title: String, val layout: String, val items: List<WebMedia>)
@Keep data class WebBanner(val id: String, val title: String, val imageUrl: String?, val actionType: String, val actionValue: String?)
@Keep data class WebHome(val banners: List<WebBanner>, val notices: List<String>, val columns: List<WebColumn>, val hotSearch: List<String>)
@Keep data class WebSearch(val keyword: String, val total: Long, val items: List<WebMedia>, val hotSearch: List<String>)
@Keep data class WebSeries(val id: String, val title: String, val index: Int, val released: Boolean, val playable: Boolean)
@Keep data class WebDetail(val id: String, val title: String, val coverUrl: String?, val synopsis: String?, val author: String?, val episodes: Int, val playCount: Long, val collectCount: Long, val labels: List<String>, val isFavorite: Boolean, val series: List<WebSeries>)
@Keep data class WebPlayback(val playing: Boolean, val loading: Boolean, val positionMs: Long, val durationMs: Long, val title: String, val dramaId: String?, val seriesId: String?, val index: Int, val playlistSize: Int, val coverUrl: String?, val subtitle: String?, val error: String?)
@Keep data class WebLibraryItem(val id: String, val title: String, val coverUrl: String?, val seriesId: String? = null, val seriesTitle: String? = null, val positionMs: Long = 0, val durationMs: Long = 0, val updatedAt: Long = 0)
@Keep data class WebLibrary(val favorites: List<WebLibraryItem>, val history: List<WebLibraryItem>, val source: String = "local")
@Keep data class WebSession(val csrfToken: String)

class LanWebFacade(
    private val repository: MiaoWuRepository,
    private val playerManager: AudioPlayerManager
) {
    private val playerCommands = Mutex()

    suspend fun home(): WebEnvelope<WebHome> = try {
        withContext(Dispatchers.IO) {
            val bootstrap = repository.getHomeBootstrap().getOrNull()
            val drama = repository.getIndexData().getOrElse { bootstrap?.columns.orEmpty().filter { it.channel.orEmpty().contains("drama", true) } }
            val comic = repository.getHomeComicColumns().getOrDefault(emptyList())
            val book = repository.getHomeBookColumns().getOrDefault(emptyList())
            val banners = repository.getHomeBanners().getOrElse { bootstrap?.banners.orEmpty() }
            val notice = repository.getHomeNotice().getOrElse { bootstrap?.notice }
            val hot = repository.getHotSearch().getOrDefault(com.miaowufm.player.data.model.HotSearchData()).keywords
            WebEnvelope(true, WebHome(
                banners.map { WebBanner(it.id, it.title, it.imageProxyUrl ?: it.webpCompatImageUrl ?: it.imageUrl ?: it.originalImageUrl, it.resolvedActionType, it.actionValue ?: it.dramaId ?: it.url) },
                notice?.items.orEmpty(),
                (drama + comic + book).map(::column).filter { it.items.isNotEmpty() },
                hot
            ))
        }
    } catch (e: Exception) {
        WebEnvelope(false, error = e.message ?: "首页加载失败")
    }

    suspend fun search(keyword: String): WebEnvelope<WebSearch> = withContext(Dispatchers.IO) {
        val normalized = keyword.trim().take(80)
        if (normalized.isBlank()) return@withContext WebEnvelope(false, error = "请输入搜索关键词")
        val result = repository.searchDrama(normalized)
        val hot = repository.getHotSearch().getOrDefault(com.miaowufm.player.data.model.HotSearchData()).keywords
        result.fold({ page -> WebEnvelope(true, WebSearch(normalized, page.total, page.rows.map { media(it, "drama") }, hot)) }, { WebEnvelope(false, error = it.message ?: "搜索失败") })
    }

    suspend fun detail(id: String): WebEnvelope<WebDetail> = withContext(Dispatchers.IO) {
        val normalized = id.trim()
        if (normalized.isBlank()) return@withContext WebEnvelope(false, error = "缺少剧目 ID")
        repository.getDramaDetail(normalized).fold({ detail ->
            val series = repository.getDramaSeriesList(normalized, 1, 200).getOrDefault(com.miaowufm.player.data.model.PageData<DramaSeries>()).rows
            WebEnvelope(true, detail.toWeb(series, LocalDramaLibraryStore.favoriteIds().contains(normalized)))
        }, { WebEnvelope(false, error = it.message ?: "详情加载失败") })
    }

    suspend fun library(): WebEnvelope<WebLibrary> = withContext(Dispatchers.IO) {
        WebEnvelope(true, WebLibrary(
            LocalDramaLibraryStore.favorites().map { WebLibraryItem(it.dramaId, it.name, it.displayCoverUrl) },
            LocalDramaLibraryStore.playbackRecords().map { WebLibraryItem(it.dramaId, it.name, it.coverImgUrl, it.seriesId, it.seriesName, it.positionMs, it.durationMs, it.updatedAt) }
        ))
    }

    suspend fun state(): WebPlayback = withContext(Dispatchers.Main.immediate) { playback() }

    suspend fun playEpisode(dramaId: String, seriesId: String, index: Int = 0, positionMs: Long = 0): WebEnvelope<WebPlayback> = playerCommands.withLock {
        val detail = withContext(Dispatchers.IO) { repository.getDramaDetail(dramaId.trim()).getOrNull() }
            ?: return WebEnvelope(false, error = "剧目详情不可用")
        val rows = withContext(Dispatchers.IO) { repository.getDramaSeriesList(dramaId.trim(), 1, 200).getOrDefault(com.miaowufm.player.data.model.PageData<DramaSeries>()).rows }
        val chosen = rows.firstOrNull { it.dramaSeriesId == seriesId.trim() } ?: return WebEnvelope(false, error = "分集不存在")
        val resolved = withContext(Dispatchers.IO) { repository.getDramaSeriesDetail(chosen.dramaSeriesId).getOrNull() }
        if (resolved?.playableUrl.isNullOrBlank()) return WebEnvelope(false, error = "该分集当前不可播放")
        val tracks = rows.map { track(it, detail) }
        val selected = tracks.indexOfFirst { it.seriesId == chosen.dramaSeriesId }.takeIf { it >= 0 } ?: index.coerceIn(0, tracks.lastIndex)
        withContext(Dispatchers.Main.immediate) { playerManager.setPlaylist(tracks, selected, positionMs.coerceAtLeast(0)) }
        WebEnvelope(true, playback())
    }

    suspend fun command(name: String, value: Long? = null): WebEnvelope<WebPlayback> = playerCommands.withLock {
        withContext(Dispatchers.Main.immediate) {
            when (name) {
                "play", "toggle" -> playerManager.togglePlayPause()
                "pause" -> playerManager.pause()
                "next" -> playerManager.nextTrack()
                "previous" -> playerManager.prevTrack()
                "seek" -> playerManager.seekTo(value?.coerceAtLeast(0) ?: return@withContext WebEnvelope(false, error = "缺少 positionMs"))
                else -> return@withContext WebEnvelope(false, error = "不支持的播放命令")
            }
            WebEnvelope(true, playback())
        }
    }

    private fun playback(): WebPlayback {
        val state = playerManager.state.value
        val track = state.playlist.getOrNull(state.currentIndex)
        return WebPlayback(state.isPlaying, state.isLoading, state.currentPosition.coerceAtLeast(0), state.duration.coerceAtLeast(0), state.currentTitle, track?.dramaId, track?.seriesId, state.currentIndex, state.playlist.size, state.currentCoverUrl, state.currentSubtitleText.takeIf { it.isNotBlank() }, state.error)
    }

    private fun column(value: IndexColumn): WebColumn = WebColumn(value.columnId.orEmpty(), value.title.orEmpty(), value.layout.orEmpty().ifBlank { "list" }, value.data.orEmpty().map { media(it, value.channel.orEmpty().ifBlank { "drama" }) } + value.bookData.orEmpty().map { WebMedia(it.bookId, it.bookName, it.displayCoverUrl, it.bookDesc, it.indexTotal, it.visitCount, "book") })

    private fun media(value: DramaItem, type: String) = WebMedia(value.dramaId, value.name, value.displayCoverUrl, value.synopsis, value.dramaSeriesTotal, value.playNum, type)

    private fun detail(value: DramaDetail, favorite: Boolean, series: List<DramaSeries>) = value.toWeb(series, favorite)
    private fun track(value: DramaSeries, detail: DramaDetail) = TrackInfo("${value.dramaSeriesId}", value.name, "remote://series/${value.dramaSeriesId}", dramaId = detail.dramaId, dramaName = detail.name, coverUrl = detail.displayCoverUrl)
}

private fun DramaDetail.toWeb(series: List<DramaSeries>, favorite: Boolean) = WebDetail(dramaId, name, displayCoverUrl, synopsis, authorName, dramaSeriesTotal.coerceAtLeast(series.size), playNum, collectNum, dramaLabelNameList.orEmpty(), favorite, series.map { WebSeries(it.dramaSeriesId, it.name, it.orderNum, it.isRelease != 0, !it.playableUrl.isNullOrBlank()) })

private fun <T> Result<T>.toEnvelope(): WebEnvelope<T> = fold({ WebEnvelope(true, it) }, { WebEnvelope(false, error = it.message ?: "请求失败") })
