package com.miaowufm.player.data.media

import com.miaowufm.player.data.model.DramaDetail
import com.miaowufm.player.data.repo.MiaoWuRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

/** Coalesces only currently active identical detail requests; it never retains response data. */
class DramaDetailResourceEngine(private val repository: MiaoWuRepository) {
    private val lock = Any()
    private val inFlight = mutableMapOf<String, CompletableDeferred<Result<DramaDetail>>>()

    suspend fun load(dramaId: String, contentType: String? = null): Result<DramaDetail> {
        val id = dramaId.trim()
        if (id.isBlank()) return Result.failure(IllegalArgumentException("剧目 ID 无效"))

        val requestKey = "${contentType.orEmpty().lowercase()}:$id"
        var owner = false
        val deferred = synchronized(lock) {
            inFlight[requestKey] ?: CompletableDeferred<Result<DramaDetail>>().also {
                inFlight[requestKey] = it
                owner = true
            }
        }
        if (!owner) return deferred.await()

        var cancellation: CancellationException? = null
        val result = try {
            repository.getDramaDetail(id, contentType)
        } catch (error: CancellationException) {
            cancellation = error
            Result.failure(error)
        } catch (error: Throwable) {
            Result.failure(error)
        }

        synchronized(lock) { inFlight.remove(requestKey) }
        deferred.complete(result)
        cancellation?.let { throw it }
        return result
    }
}
