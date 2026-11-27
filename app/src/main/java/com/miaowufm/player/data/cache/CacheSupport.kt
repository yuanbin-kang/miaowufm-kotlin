package com.miaowufm.player.data.cache

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File
import java.security.MessageDigest

internal val cacheGson: Gson = GsonBuilder()
    .disableHtmlEscaping()
    .create()

internal fun stableCacheKey(value: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { byte -> "%02x".format(byte) }
}

internal fun cacheFile(directory: File, key: String): File {
    if (!directory.exists()) directory.mkdirs()
    return File(directory, stableCacheKey(key) + ".json")
}

internal fun writeTextAtomically(target: File, content: String) {
    target.parentFile?.mkdirs()
    val temporary = File(target.parentFile, target.name + ".tmp")
    temporary.writeText(content, Charsets.UTF_8)
    if (!temporary.renameTo(target)) {
        target.writeText(content, Charsets.UTF_8)
        temporary.delete()
    }
}

internal fun pruneCacheDirectory(directory: File, maxFiles: Int, maxBytes: Long) {
    val files = directory.listFiles { file -> file.isFile }?.sortedByDescending { it.lastModified() }.orEmpty()
    var bytes = 0L
    files.forEachIndexed { index, file ->
        bytes += file.length()
        if (index >= maxFiles || bytes > maxBytes) file.delete()
    }
}
