package com.miaowufm.player.data.media

import com.miaowufm.player.data.model.DramaSeriesDetail
import com.miaowufm.player.data.repo.MiaoWuRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

/**
 * Shared resource resolver for drama episodes, comic chapters and the full player.
 *
 * A series detail may be requested by a detail page, reader prefetch, download preparation and
 * playback at the same time. Only identical requests that are active at the same moment are
 * coalesced. Playable URLs are never retained here because upstream signatures can expire.
 */
class SeriesResourceEngine(private val repository: MiaoWuRepository) {
    private val lock = Any()
    private val inFlight = mutableMapOf<String, CompletableDeferred<Result<DramaSeriesDetail>>>()

    suspend fun load(seriesId: String): Result<DramaSeriesDetail> {
        val id = seriesId.trim()
        if (id.isBlank()) return Result.failure(IllegalArgumentException("分集 ID 无效"))

        var owner = false
        val deferred = synchronized(lock) {
            inFlight[id] ?: CompletableDeferred<Result<DramaSeriesDetail>>().also {
                inFlight[id] = it
                owner = true
            }
        }
        if (!owner) return deferred.await()

        var cancellation: CancellationException? = null
        val result = try {
            repository.getDramaSeriesDetail(id)
        } catch (error: CancellationException) {
            cancellation = error
            Result.failure(error)
        } catch (error: Throwable) {
            Result.failure(error)
        }

        synchronized(lock) { inFlight.remove(id) }
        deferred.complete(result)
        cancellation?.let { throw it }
        return result
    }
}
