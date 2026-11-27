package com.miaowufm.player.data.comic

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.miaowufm.player.data.api.RetrofitClient
import com.miaowufm.player.data.model.ComicImage
import com.miaowufm.player.data.model.DramaDetail
import com.miaowufm.player.data.model.DramaItem
import com.miaowufm.player.data.model.DramaSeries
import com.miaowufm.player.data.model.DramaSeriesDetail
import com.miaowufm.player.data.model.IndexColumn
import com.miaowufm.player.data.model.PageData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.IOException

/** 喵呜漫画只通过喵呜 FM 服务端代理访问，上游环境与凭据不会进入客户端。 */
object MiaowuComicSource : ComicSourceAdapter {
    private const val ID_PREFIX = "miaowu_comic:"
    private const val API_PREFIX = "/api/miaowu-comic"

    override val descriptor = ComicSourceDescriptor(
        id = "miaowu_comic",
        displayName = "喵呜漫画",
        description = "由喵呜 FM 服务端中转",
        mirrors = emptyList(),
        supportsCustomMirror = false,
        supportsWebLogin = false,
        visibleInUi = true
    )

    override fun owns(contentId: String): Boolean = contentId.startsWith(ID_PREFIX)

    override suspend fun list(page: Int, keyword: String?): Result<PageData<DramaItem>> = backendResult {
        val data = get("$API_PREFIX/list", mapOf("page" to page.toString(), "keyword" to keyword.orEmpty()))
        val rows = data.array("rows").map { it.asJsonObject.toDramaItem() }
        PageData(total = if (data.bool("hasMore")) page * 20L + 1 else rows.size.toLong(), rows = rows)
    }

    override suspend fun homeColumns(): Result<List<IndexColumn>> = backendResult {
        get("$API_PREFIX/home").array("sections").mapIndexed { index, value ->
            val section = value.asJsonObject
            IndexColumn(
                columnId = section.string("id").ifBlank { "miaowu-comic-home-$index" },
                title = section.string("title"), type = 2, orderNum = index,
                data = section.array("items").map { it.asJsonObject.toDramaItem() },
                dataType = 2, channel = "comic", source = descriptor.id, showMore = true
            )
        }
    }

    override suspend fun detail(id: String): Result<DramaDetail> = backendResult {
        val data = get("$API_PREFIX/detail", mapOf("id" to id))
        val chapters = data.array("chapters").mapIndexed { index, value ->
            val row = value.asJsonObject
            DramaSeries(
                dramaSeriesId = row.string("id"), name = row.string("name"),
                orderNum = row.int("order").takeIf { it > 0 } ?: index + 1,
                isRelease = 1, dramaId = id
            )
        }
        DramaDetail(
            dramaId = id, name = data.string("name"), dramaType = 1,
            synopsis = data.string("synopsis").takeIf(String::isNotBlank),
            coverImgUrl = data.string("cover").takeIf(String::isNotBlank),
            authorName = data.string("author").takeIf(String::isNotBlank),
            stateFlag = data.string("status").takeIf(String::isNotBlank),
            dramaSeriesTotal = chapters.size, dramaSeriesList = chapters,
            dramaLabelNameList = data.array("labels").mapNotNull { runCatching { it.asString }.getOrNull() },
            isRelease = 1
        )
    }

    override suspend fun chapter(id: String): Result<DramaSeriesDetail> = backendResult {
        val data = get("$API_PREFIX/chapter", mapOf("id" to id))
        DramaSeriesDetail(
            dramaSeriesId = id, name = data.string("name"),
            dramaSeriesImgVos = data.array("images").mapIndexed { index, value ->
                val row = value.asJsonObject
                ComicImage(imgName = row.string("url"), sort = row.int("sort").takeIf { it > 0 } ?: index + 1)
            },
            isRelease = 1
        )
    }

    private suspend fun <T> backendResult(block: () -> T): Result<T> =
        withContext(Dispatchers.IO) { runCatching(block) }

    private fun get(path: String, query: Map<String, String> = emptyMap()): JsonObject {
        val url = (RetrofitClient.baseUrl.trimEnd('/') + path).toHttpUrl().newBuilder().apply {
            query.forEach { (key, value) -> addQueryParameter(key, value) }
        }.build()
        RetrofitClient.comicApiClient.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
            val root = JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
            val code = root.get("code")?.asInt ?: response.code
            if (!response.isSuccessful || code != 200) {
                throw comicResourceGateException(
                    response.code,
                    root,
                    root.get("msg")?.asString ?: "漫画服务端请求失败"
                )
            }
            return root.getAsJsonObject("data") ?: JsonObject()
        }
    }

    private fun JsonObject.toDramaItem() = DramaItem(
        dramaId = string("id"), name = string("name"), dramaType = 1,
        synopsis = string("synopsis").takeIf(String::isNotBlank), coverImgUrl = string("cover"),
        dramaLabelNameList = array("labels").mapNotNull { runCatching { it.asString }.getOrNull() }
    )

    private fun JsonObject.string(key: String): String = get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty()
    private fun JsonObject.int(key: String): Int = runCatching { get(key)?.asInt ?: 0 }.getOrDefault(0)
    private fun JsonObject.bool(key: String): Boolean = runCatching { get(key)?.asBoolean ?: false }.getOrDefault(false)
    private fun JsonObject.array(key: String) = getAsJsonArray(key)?.toList().orEmpty()
}
