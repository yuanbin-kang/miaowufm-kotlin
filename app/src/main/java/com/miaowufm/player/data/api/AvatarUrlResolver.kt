package com.miaowufm.player.data.api

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Normalizes avatar resources without weakening the app-wide HTTPS policy.
 * Legacy absolute HTTP avatar URLs are rebased onto the currently configured HTTPS backend.
 */
object AvatarUrlResolver {
    fun resolve(raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            ?: return null

        if (value.startsWith("content://", ignoreCase = true) ||
            value.startsWith("file://", ignoreCase = true) ||
            value.startsWith("data:image", ignoreCase = true)
        ) {
            return value
        }

        if (value.startsWith("//")) {
            return "https:$value"
        }

        val backend = RetrofitClient.baseUrl.toHttpUrlOrNull() ?: return null
        val absolute = value.toHttpUrlOrNull()
        if (absolute != null) {
            if (absolute.isHttps) return absolute.toString()
            if (absolute.scheme == "http" && isBackendAvatarPath(absolute)) {
                return rebaseOnBackend(absolute, backend)
            }
            return null
        }

        return backend.resolve("/" + value.trimStart('/'))?.toString()
    }

    private fun isBackendAvatarPath(url: HttpUrl): Boolean {
        val path = url.encodedPath
        return path.startsWith("/uploads/avatars/") ||
            path.startsWith("/api/avatar/") ||
            path.startsWith("/storage/avatars/")
    }

    private fun rebaseOnBackend(source: HttpUrl, backend: HttpUrl): String {
        return backend.newBuilder()
            .encodedPath(source.encodedPath)
            .encodedQuery(source.encodedQuery)
            .fragment(source.fragment)
            .build()
            .toString()
    }
}
