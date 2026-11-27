@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.miaowufm.player.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener

/**
 * 把一个连续音频流拆成多个 HTTP Range 请求，但对 Media3 暴露为同一个连续 DataSource。
 *
 * 首块很小，用于尽快拿到可解码音频帧并开始播放；后续使用较大的块继续顺序拉取。
 * 该实现放在 CacheDataSource 的 upstream 层，因此每个 Range 块仍会写入现有 SimpleCache，
 * 不改变播放器看到的媒体长度，也不把单个分片误判成整集结束。
 */
internal class RangeChunkedDataSourceFactory(
    private val upstreamFactory: DataSource.Factory,
    private val firstChunkBytes: Long = 256L * 1024L,
    private val nextChunkBytes: Long = 2L * 1024L * 1024L
) : DataSource.Factory {

    override fun createDataSource(): DataSource = RangeChunkedDataSource(
        upstreamFactory = upstreamFactory,
        firstChunkBytes = firstChunkBytes.coerceAtLeast(64L * 1024L),
        nextChunkBytes = nextChunkBytes.coerceAtLeast(firstChunkBytes)
    )
}

private class RangeChunkedDataSource(
    private val upstreamFactory: DataSource.Factory,
    private val firstChunkBytes: Long,
    private val nextChunkBytes: Long
) : DataSource {

    private val transferListeners = mutableListOf<TransferListener>()
    private var sourceSpec: DataSpec? = null
    private var delegate: DataSource? = null
    private var nextPosition: Long = 0L
    private var remainingRequestedBytes: Long = C.LENGTH_UNSET.toLong()
    private var sourceEndExclusive: Long = C.LENGTH_UNSET.toLong()
    private var chunkTargetBytes: Long = 0L
    private var chunkReadBytes: Long = 0L
    private var chunkResolvedBytes: Long = C.LENGTH_UNSET.toLong()
    private var chunkIndex: Int = 0
    private var latestUri: Uri? = null
    private var latestHeaders: Map<String, List<String>> = emptyMap()

    override fun addTransferListener(transferListener: TransferListener) {
        transferListeners += transferListener
        delegate?.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        close()
        sourceSpec = dataSpec
        nextPosition = dataSpec.position
        remainingRequestedBytes = dataSpec.length
        sourceEndExclusive = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            dataSpec.position + dataSpec.length
        } else {
            C.LENGTH_UNSET.toLong()
        }
        chunkIndex = 0
        openNextChunk()

        return when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            sourceEndExclusive != C.LENGTH_UNSET.toLong() -> (sourceEndExclusive - dataSpec.position).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        while (true) {
            val current = delegate ?: return C.RESULT_END_OF_INPUT
            val read = current.read(buffer, offset, length)
            if (read > 0) {
                val amount = read.toLong()
                chunkReadBytes += amount
                nextPosition += amount
                if (remainingRequestedBytes != C.LENGTH_UNSET.toLong()) {
                    remainingRequestedBytes = (remainingRequestedBytes - amount).coerceAtLeast(0L)
                }
                return read
            }
            if (read != C.RESULT_END_OF_INPUT) return read

            val knownSourceEnded = sourceEndExclusive != C.LENGTH_UNSET.toLong() && nextPosition >= sourceEndExclusive
            val requestedEnded = remainingRequestedBytes == 0L
            val shortChunk = chunkResolvedBytes != C.LENGTH_UNSET.toLong() && chunkResolvedBytes < chunkTargetBytes
            val endedBeforeBoundary = chunkReadBytes < chunkTargetBytes && chunkResolvedBytes == C.LENGTH_UNSET.toLong()
            closeDelegate()
            if (knownSourceEnded || requestedEnded || shortChunk || endedBeforeBoundary) {
                return C.RESULT_END_OF_INPUT
            }
            openNextChunk()
        }
    }

    override fun getUri(): Uri? = latestUri

    override fun getResponseHeaders(): Map<String, List<String>> = latestHeaders

    override fun close() {
        closeDelegate()
        sourceSpec = null
        nextPosition = 0L
        remainingRequestedBytes = C.LENGTH_UNSET.toLong()
        sourceEndExclusive = C.LENGTH_UNSET.toLong()
        chunkTargetBytes = 0L
        chunkReadBytes = 0L
        chunkResolvedBytes = C.LENGTH_UNSET.toLong()
        chunkIndex = 0
        latestUri = null
        latestHeaders = emptyMap()
    }

    private fun openNextChunk() {
        val original = sourceSpec ?: return
        if (remainingRequestedBytes == 0L) return

        val preferredChunk = if (chunkIndex == 0) firstChunkBytes else nextChunkBytes
        val length = if (remainingRequestedBytes == C.LENGTH_UNSET.toLong()) {
            preferredChunk
        } else {
            minOf(preferredChunk, remainingRequestedBytes)
        }
        if (length <= 0L) return

        val nextSpec = original.buildUpon()
            .setPosition(nextPosition)
            .setLength(length)
            .build()

        val nextDelegate = upstreamFactory.createDataSource()
        transferListeners.forEach(nextDelegate::addTransferListener)
        delegate = nextDelegate
        chunkTargetBytes = length
        chunkReadBytes = 0L
        chunkResolvedBytes = try {
            nextDelegate.open(nextSpec)
        } catch (error: Throwable) {
            closeDelegate()
            throw error
        }
        latestUri = nextDelegate.uri
        latestHeaders = nextDelegate.responseHeaders
        parseContentRangeTotal(latestHeaders)?.let { total ->
            if (total > 0L) sourceEndExclusive = total
        }
        chunkIndex++
    }

    private fun closeDelegate() {
        val current = delegate
        delegate = null
        if (current != null) runCatching { current.close() }
    }

    private fun parseContentRangeTotal(headers: Map<String, List<String>>): Long? {
        val value = headers.entries
            .firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
            ?.value
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (value.isBlank()) return null
        val total = value.substringAfter('/', missingDelimiterValue = "").trim()
        if (total.isBlank() || total == "*") return null
        return total.toLongOrNull()?.takeIf { it > 0L }
    }
}
