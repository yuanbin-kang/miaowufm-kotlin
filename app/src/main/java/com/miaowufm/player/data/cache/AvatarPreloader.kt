package com.miaowufm.player.data.cache

import android.content.Context
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest

object AvatarPreloader {
    @Volatile
    private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun prefetch(url: String?) {
        val context = appContext ?: return
        val target = url?.trim()?.takeIf {
            it.isNotBlank() && !it.equals("null", ignoreCase = true)
        } ?: return

        val request = ImageRequest.Builder(context)
            .data(target)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .build()
        context.imageLoader.enqueue(request)
    }

    fun prefetch(urls: Iterable<String?>) {
        urls.asSequence()
            .mapNotNull { it?.trim() }
            .filter { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            .distinct()
            .forEach(::prefetch)
    }
}
