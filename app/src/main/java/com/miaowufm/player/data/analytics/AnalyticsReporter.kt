package com.miaowufm.player.data.analytics

import com.miaowufm.player.data.api.RetrofitClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Lightweight fire-and-forget analytics reporter.
 * Business requests remain the source of truth for login/search/playback/content views;
 * this reporter is only for client-only UI actions such as home-column clicks.
 */
object AnalyticsReporter {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun track(
        event: String,
        contentType: String = "",
        contentId: String = "",
        seriesId: String = "",
        columnId: String = "",
        value: Double? = null,
        metadata: Map<String, Any?> = emptyMap()
    ) {
        val normalizedEvent = event.trim()
        if (normalizedEvent.isBlank()) return

        val body = linkedMapOf<String, Any?>()
        body["event"] = normalizedEvent
        if (contentType.isNotBlank()) body["contentType"] = contentType.trim()
        if (contentId.isNotBlank()) body["contentId"] = contentId.trim()
        if (seriesId.isNotBlank()) body["seriesId"] = seriesId.trim()
        if (columnId.isNotBlank()) body["columnId"] = columnId.trim()
        value?.let { body["value"] = it }
        if (metadata.isNotEmpty()) body["metadata"] = metadata

        scope.launch {
            runCatching { RetrofitClient.apiService.trackAnalytics(body) }
        }
    }
}
