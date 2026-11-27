package com.miaowufm.player.data.repo

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import com.miaowufm.player.data.api.RetrofitClient
import com.miaowufm.player.data.auth.CloudAccountStore
import com.miaowufm.player.data.auth.AppControlStore
import com.miaowufm.player.data.model.*
import com.miaowufm.player.data.comic.ComicSourceManager
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import java.util.concurrent.TimeUnit
import java.io.IOException
import java.security.MessageDigest
import java.nio.charset.Charset
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import okhttp3.OkHttpClient
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.net.ssl.SSLException

/**
 * 云账号本地登录态失效。
 *
 * 只用于让客户端清空本地账号状态，不把服务端的登录失效原因继续透出给页面。
 */
class CloudLoginExpiredException(
    message: String = "请先登录喵呜FM账号"
) : Exception(message)

data class QqPublicProfile(val nickname: String, val avatarUrl: String)

/**
 * 数据仓库 - 封装所有 API 调用
 */
class MiaoWuRepository {

    private val api by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { RetrofitClient.apiService }
    private val publicApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { RetrofitClient.publicApiService }
    private val gson = Gson()
    private val rawTextClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val dispatcher = Dispatcher().apply {
            maxRequests = 16
            maxRequestsPerHost = 8
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(com.miaowufm.player.data.api.NetworkRetryInterceptor(maxRetryCount = 1, retryDelayMs = 40L))
            .build()
    }

    /**
     * 评论/社区图片上传使用独立短连接，避免大 multipart 请求复用已经异常的 TLS 连接。
     * 强制 HTTP/1.1 是为了规避部分 Android/中间代理组合下偶发的 BAD_RECORD_MAC。
     * SSL 校验仍保持系统默认，绝不关闭证书校验。
     */
    private val imageUploadConnectionPool = ConnectionPool(0, 1, TimeUnit.SECONDS)
    private val imageUploadClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RetrofitClient.okHttpClient.newBuilder()
            .connectionPool(imageUploadConnectionPool)
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .callTimeout(50, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("Connection", "close")
                        .build()
                )
            }
            .build()
    }
    private val imageUploadApi by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val url = RetrofitClient.baseUrl.let { if (it.endsWith('/')) it else "$it/" }
        Retrofit.Builder()
            .baseUrl(url)
            .client(imageUploadClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(com.miaowufm.player.data.api.MiaoWuApiService::class.java)
    }

    private fun sha256Hex(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { b -> "%02x".format(b) }
    }

    // ============ 后端安装状态 / 网络控制 / 弹窗 ============

    suspend fun getBackendHealth(): Result<BackendHealthData> = withContext(Dispatchers.IO) {
        try {
            Result.success(publicApi.getHealth())
        } catch (e: HttpException) {
            val errorText = runCatching { e.response()?.errorBody()?.string().orEmpty() }.getOrDefault("")
            val errorBody = runCatching { gson.fromJson(errorText, BackendHealthData::class.java) }.getOrNull()
            Result.success(
                errorBody ?: BackendHealthData(
                    ok = false,
                    message = "后端 health 请求失败：HTTP ${e.code()}"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // App control/resource authorization only needs the app session. A stale
    // optional user token must not log the cloud account out when the app
    // resumes from the external ad/authorization page.
    suspend fun getAppControl(): Result<AppControlConfig> = safeApi(clearCloudAccountOnUnauthorized = false) {
        api.getAppControl(System.currentTimeMillis())
    }.onSuccess { AppControlStore.updateFeatureFlags(it.featureFlags) }

    suspend fun getResourcePasswordStatus(): Result<ResourcePasswordConfig> = safeApi(clearCloudAccountOnUnauthorized = false) {
        api.getResourcePasswordStatus(System.currentTimeMillis())
    }

    suspend fun verifyResourcePassword(password: String): Result<ResourcePasswordVerifyData> {
        val passwordHash = sha256Hex(password)
        return safeApi(clearCloudAccountOnUnauthorized = false) {
            api.verifyResourcePassword(mapOf("passwordHash" to passwordHash))
        }
            .onSuccess { AppControlStore.saveResourceAccess(it.resourceToken, it.passwordFingerprint.ifBlank { it.version }, it.expiresIn) }
    }

    suspend fun requestVipResourceAccess(): Result<ResourcePasswordVerifyData> {
        return safeApi(clearCloudAccountOnUnauthorized = false) {
            api.verifyResourcePassword(mapOf("vipBypass" to true))
        }
            .onSuccess { AppControlStore.saveResourceAccess(it.resourceToken, it.passwordFingerprint.ifBlank { it.version }, it.expiresIn) }
    }

    suspend fun requestResourcePasswordTrial(): Result<ResourcePasswordVerifyData> {
        return safeApi(clearCloudAccountOnUnauthorized = false) {
            api.requestResourcePasswordTrial()
        }
            .onSuccess { AppControlStore.saveResourceAccess(it.resourceToken, it.passwordFingerprint.ifBlank { it.version }, it.expiresIn) }
    }

    // ============ 首页 ============

    suspend fun getHomeBootstrap(): Result<HomeBootstrapData> = safeApi {
        api.getHomeBootstrap()
    }.map { bootstrap ->
        bootstrap.copy(columns = bootstrap.columns.map { it.withNormalizedCovers() })
    }

    suspend fun getIndexData(): Result<List<IndexColumn>> =
        loadHomeColumnsWithRetry(
            channelHint = "drama",
            errorMessage = "首页广播剧加载失败"
        ) { api.getIndexData() }

    private suspend fun loadHomeColumnsWithRetry(
        channelHint: String,
        errorMessage: String,
        request: suspend () -> ApiResponse<JsonElement>
    ): Result<List<IndexColumn>> {
        var lastError: Throwable? = null
        var definitiveServerAnswer = false
        repeat(3) { attempt ->
            try {
                val response = request()
                if (response.code != 200 || response.data == null) {
                    lastError = Exception(response.msg ?: errorMessage)
                    // 服务端明确回了业务码（例如中转失败的 502）就不是网络抖动：
                    // 再敲两次只会拿到同一个答案，白白把一次冷启动变成 3 个请求。
                    if (response.code != 200) definitiveServerAnswer = true
                } else {
                    val columns = parseIndexColumns(response.data, channelHint)
                    val hasRows = columns.any { column ->
                        if (channelHint == "book") !column.bookData.isNullOrEmpty()
                        else !column.data.isNullOrEmpty()
                    }
                    if (columns.isNotEmpty() && hasRows) return Result.success(columns)
                    lastError = Exception("$errorMessage：服务端暂时返回空栏目")
                }
            } catch (e: Exception) {
                lastError = e
            }
            if (definitiveServerAnswer) return@repeat
            if (attempt < 2) delay(if (attempt == 0) 350L else 900L)
        }
        return Result.failure(lastError ?: Exception(errorMessage))
    }

    private fun parseIndexColumns(element: JsonElement, channelHint: String? = null): List<IndexColumn> {
        val array = findColumnArray(element) ?: return emptyList()
        return array.mapIndexedNotNull { index, item ->
            val obj = item.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapIndexedNotNull null

            // 只识别上游 column 栏目：必须有 columnId。旧版 id/rows/items 这类非 column 结构不再作为首页栏目。
            val columnId = firstString(obj, "columnId").trim()
            if (columnId.isBlank()) return@mapIndexedNotNull null

            val title = firstString(obj, "title").ifBlank { "栏目" }
            // `/api/index/data` is a mixed Home feed. Its column-level discriminator
            // must win: treating the whole endpoint as drama leaks comics such as
            // "魔咒" into drama detail recommendations. Dedicated comic/book feeds
            // remain endpoint-authoritative because some upstream rows reuse 0.
            val endpointDataType = when (channelHint) {
                "book" -> 1
                "comic" -> 2
                "drama" -> 0
                else -> null
            }
            val rawChannel = firstString(obj, "channel", "homeChannel", "contentType", "tab")
                .trim()
                .lowercase()
            val declaredChannelDataType = when {
                rawChannel == "book" || rawChannel.contains("小说") -> 1
                rawChannel == "comic" || rawChannel.contains("漫画") -> 2
                rawChannel == "drama" || rawChannel.contains("广播剧") -> 0
                else -> null
            }
            val payloadDataType = firstNumber(obj, "dataType")?.toInt()
            val dataType = when {
                channelHint == "comic" || channelHint == "book" -> endpointDataType!!
                declaredChannelDataType != null -> declaredChannelDataType
                payloadDataType != null -> payloadDataType
                else -> endpointDataType
                ?: when {
                    obj.get("bookData")?.isJsonArray == true -> 1
                    obj.get("data")?.isJsonArray == true && rawChannel.contains("comic") -> 2
                    else -> 0
                }
            }
            val dramaItems = obj.get("data")
                ?.takeIf { it.isJsonArray }
                ?.asJsonArray
                ?.mapNotNull { parseDramaItem(it)?.withNormalizedCover() }
                .orEmpty()
            val bookItems = obj.get("bookData")
                ?.takeIf { it.isJsonArray }
                ?.asJsonArray
                ?.mapNotNull { parseBookItem(it) }
                .orEmpty()

            IndexColumn(
                columnId = columnId,
                title = title,
                type = firstNumber(obj, "type")?.toInt() ?: 0,
                param = firstString(obj, "param").ifBlank { null },
                icon = firstString(obj, "icon").ifBlank { null },
                iconOssId = firstString(obj, "iconOssId").ifBlank { null },
                orderNum = firstNumber(obj, "orderNum")?.toInt() ?: index,
                data = dramaItems,
                bookData = bookItems,
                dataType = dataType,
                miniText = firstString(obj, "miniText", "subtitle", "desc", "description").ifBlank { null },
                layout = firstString(obj, "layout", "style", "displayStyle", "display", "viewType", "mode").ifBlank { null },
                channel = when {
                    channelHint == "comic" || channelHint == "book" -> channelHint
                    declaredChannelDataType != null -> when (declaredChannelDataType) {
                        1 -> "book"
                        2 -> "comic"
                        else -> "drama"
                    }
                    else -> when (dataType) {
                        1 -> "book"
                        2 -> "comic"
                        else -> channelHint ?: rawChannel.ifBlank { null }
                    }
                }
            )
        }.sortedWith(compareBy<IndexColumn> { it.orderNum }.thenBy { it.title.orEmpty() })
    }

    private fun findColumnArray(element: JsonElement, depth: Int = 0): List<JsonElement>? {
        if (depth > 8 || element.isJsonNull) return null
        if (element.isJsonArray) {
            val values = element.asJsonArray.toList()
            val containsColumn = values.any { child ->
                child.isJsonObject && firstString(child.asJsonObject, "columnId", "columnID", "column_id").isNotBlank()
            }
            if (containsColumn) return values
            values.forEach { child ->
                findColumnArray(child, depth + 1)?.let { return it }
            }
            return null
        }
        if (!element.isJsonObject) return null
        val obj = element.asJsonObject
        val preferredKeys = listOf("data", "columns", "columnList", "list", "rows", "items", "records", "result")
        preferredKeys.forEach { key ->
            obj.get(key)?.let { child ->
                findColumnArray(child, depth + 1)?.let { return it }
            }
        }
        obj.entrySet().forEach { (_, child) ->
            findColumnArray(child, depth + 1)?.let { return it }
        }
        return null
    }

    private fun parseBookItem(element: JsonElement): BookItem? {
        val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return null
        val bookId = firstString(obj, "bookId").trim()
        if (bookId.isBlank()) return null
        return runCatching { gson.fromJson(obj, BookItem::class.java) }.getOrNull()?.withNormalizedCover()
    }

    private fun parseDramaItem(element: JsonElement): DramaItem? {
        val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return null
        val dramaId = firstString(obj, "dramaId", "id", "drama_id").trim()
        if (dramaId.isBlank()) return null
        val labelsElement = obj.get("dramaLabelNameList")
        val labels = labelsElement
            ?.takeIf { it.isJsonArray }
            ?.asJsonArray
            ?.mapNotNull { label -> label.takeIf { it.isJsonPrimitive }?.asString }
        return DramaItem(
            dramaId = dramaId,
            name = normalizeMetadataTitle(firstString(obj, "name", "comicName", "title")),
            dramaType = firstNumber(obj, "dramaType", "type")?.toInt(),
            contentType = firstString(obj, "contentType", "content_type", "channel", "homeChannel", "resourceType", "mediaType").ifBlank { null },
            synopsis = normalizeMetadataText(firstString(obj, "synopsis", "comicDesc", "desc", "description")),
            coverImgUrl = firstNonBlankString(
                obj,
                "coverImgUrl", "cover", "coverUrl", "coverImg", "coverImgName",
                "coverImageUrl", "imageUrl", "imgUrl", "picUrl", "posterImage", "posterUrl",
                "backgroundImgUrl", "backgroundImageUrl", "bannerImgUrl",
                "verticalCoverImgUrl", "horizontalCoverImgUrl", "comicsCover", "comicPic", "comicsCoverBase64", "coverImgOssId"
            ).ifBlank { null },
            stateFlag = firstString(obj, "stateFlag").ifBlank { null },
            dramaSeriesTotal = firstNumber(obj, "dramaSeriesTotal", "seriesTotal", "total", "episodeCount")?.toInt() ?: 0,
            playNum = firstNumber(obj, "playNum", "playCount", "views")?.toLong() ?: 0L,
            listenPermission = firstNumber(obj, "listenPermission")?.toInt() ?: 0,
            price = firstString(obj, "price").ifBlank { null },
            dramaLabelNameList = labels,
            isRelease = firstNumber(obj, "isRelease")?.toInt() ?: 1,
            collectNum = firstNumber(obj, "collectNum")?.toLong() ?: 0L
        )
    }

    private fun firstString(obj: com.google.gson.JsonObject, vararg keys: String): String {
        for (key in keys) {
            val value = obj.get(key) ?: continue
            if (value.isJsonNull) continue
            if (value.isJsonPrimitive) return runCatching { value.asString }.getOrDefault("")
        }
        return ""
    }

    private fun firstNonBlankString(obj: com.google.gson.JsonObject, vararg keys: String): String {
        for (key in keys) {
            val value = obj.get(key) ?: continue
            if (value.isJsonNull) continue
            if (!value.isJsonPrimitive) continue
            val text = runCatching { value.asString }.getOrDefault("").trim()
            if (text.isNotBlank() && !text.equals("null", ignoreCase = true)) return text
        }
        return ""
    }

    private fun firstNonBlankValue(vararg values: String?): String? {
        return values.firstOrNull { value ->
            val text = value?.trim()
            !text.isNullOrBlank() && !text.equals("null", ignoreCase = true)
        }?.trim()
    }

    private fun firstNormalizedMediaUrl(vararg values: String?): String? {
        values.forEach { value ->
            val normalized = normalizeMediaUrl(value)
            if (!normalized.isNullOrBlank()) return normalized
        }
        return null
    }

    private fun firstNumber(obj: com.google.gson.JsonObject, vararg keys: String): Number? {
        for (key in keys) {
            val value = obj.get(key) ?: continue
            if (!value.isJsonPrimitive) continue
            runCatching { return value.asNumber }
        }
        return null
    }

    private fun normalizeMediaUrl(raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: return null
        return when {
            value.startsWith("http://", ignoreCase = true) ||
                value.startsWith("https://", ignoreCase = true) ||
                value.startsWith("content://", ignoreCase = true) ||
                value.startsWith("file://", ignoreCase = true) ||
                value.startsWith("data:image", ignoreCase = true) -> value
            looksLikeBase64Image(value) -> "data:image/jpeg;base64,$value"
            value.startsWith("//") -> "https:$value"
            value.startsWith("/") -> RetrofitClient.baseUrl.trimEnd('/') + value
            value.contains('.') && value.contains('/') -> "https://$value"
            else -> null
        }
    }

    private fun looksLikeBase64Image(value: String): Boolean {
        if (value.length < 120) return false
        val clean = value.replace("\n", "").replace("\r", "").trim()
        if (clean.length < 120 || clean.length % 4 != 0) return false
        return clean.all { it.isLetterOrDigit() || it == '+' || it == '/' || it == '=' }
    }

    private fun DramaItem.withNormalizedCover(): DramaItem = copy(
        name = normalizeMetadataTitle(name),
        synopsis = normalizeMetadataText(synopsis),
        coverImgUrl = firstNormalizedMediaUrl(
            coverImgUrl, cover, coverUrl, coverImg, coverImgName, coverImageUrl,
            imageUrl, imgUrl, picUrl, backgroundImgUrl, backgroundImageUrl, bannerImgUrl,
            verticalCoverImgUrl, horizontalCoverImgUrl, comicsCover, comicPic,
            posterImage, posterUrl, comicsCoverBase64, coverImgOssId
        ),
        stateFlag = normalizeMetadataText(stateFlag)
    )

    private fun BookItem.withNormalizedCover(): BookItem {
        val cover = firstNormalizedMediaUrl(coverImgUrl, picUrl, coverImgOssId)
        // Gson can populate Kotlin non-null String fields with Java null when the
        // backend explicitly returns null. data-class copy() then crashes before
        // it can preserve the rest of the home channels, so rebuild and sanitize.
        return BookItem(
            bookId = bookId.orEmpty(),
            bookName = bookName.orEmpty(),
            authorName = authorName.orEmpty(),
            bookDesc = bookDesc.orEmpty(),
            coverImgUrl = cover,
            picUrl = cover ?: picUrl,
            coverImgOssId = coverImgOssId,
            wordCount = wordCount,
            isVip = isVip,
            categoryName = categoryName.orEmpty(),
            indexTotal = indexTotal,
            bookStatus = bookStatus,
            visitCount = visitCount,
            fullTextUrl = fullTextUrl
        )
    }

    private fun IndexColumn.withNormalizedCovers(): IndexColumn = copy(
        data = data?.map { it.withNormalizedCover() },
        bookData = bookData?.map { it.withNormalizedCover() }
    )


    private fun DramaDetail.withNormalizedCover(): DramaDetail = copy(
        name = normalizeMetadataTitle(name),
        synopsis = normalizeMetadataText(synopsis),
        coverImgUrl = firstNormalizedMediaUrl(
            coverImgUrl, cover, coverUrl, coverImg, coverImgName, coverImageUrl,
            imageUrl, imgUrl, picUrl, backgroundImgUrl, backgroundImageUrl, bannerImgUrl,
            verticalCoverImgUrl, horizontalCoverImgUrl, comicsCover, comicPic,
            posterImage, posterUrl, comicsCoverBase64, coverImgOssId
        ),
        stateFlag = normalizeMetadataText(stateFlag)
    )

    suspend fun getHomeBanners(): Result<List<HomeBanner>> = safeApi { api.getHomeBanners() }

    suspend fun getHomeNotice(): Result<HomeNoticeData> = safeApi { api.getHomeNotice() }

    suspend fun getHomeJsonList(url: String): Result<BannerJsonListData> = safeApi { api.getHomeJsonList(url) }

    suspend fun getHotSearch(): Result<HotSearchData> = safeApi { api.getHotSearch() }

    suspend fun trackSearch(keyword: String): Result<Map<String, Any>> = safeApi { api.trackSearch(mapOf("keyword" to keyword)) }

    // ============ 剧目 ============


    suspend fun getContentClasses(type: String): Result<List<SeriesClassGroup>> = safeApi {
        api.getContentClasses(type)
    }.map { payload ->
        parseSeriesClassGroups(payload, type)
    }

    suspend fun getDramaClasses(): Result<List<DramaClassItem>> = safeApi {
        api.getDramaClasses()
    }.map { rows ->
        rows.map { item ->
            item.copy(classId = item.classId.trim(), classesname = item.classesname.trim())
        }.filter { it.classId.isNotBlank() && it.classesname.isNotBlank() }.distinctBy { it.classId }
    }

    suspend fun getDramaList(
        page: Int = 1,
        pageSize: Int = 50,
        keyword: String? = null,
        orderBy: String? = null,
        classId: String? = null,
        classesname: String? = null,
        labelId: String? = null
    ): Result<PageData<DramaItem>> = safeApi {
        val safeClassId = classId?.trim().orEmpty()
        val safeLabelId = labelId?.trim().orEmpty()
        val safeClassName = classesname?.trim().orEmpty()
        // 广播剧标签筛选不能把父级 classId 和真实 labelId 混在一堆同义字段里。
        // 旧版接口实际使用 labelIds 承载具体标签；classId 只保留父级分类。
        // 例如“言情”：classId=1, labelIds=1711685018676178945，而不是 classId=171... 或同时传 labelId/subjectId/tagId。
        val parentClassId = safeClassId
            .takeIf { it.isNotBlank() && it != safeLabelId && !it.matches(Regex("^\\d{10,}$")) }
        api.getDramaList(
            pageNum = page,
            pageSize = pageSize,
            name = keyword,
            orderByColumn = orderBy,
            dramaType = "0",
            classId = parentClassId ?: safeClassId.takeIf { safeLabelId.isBlank() && it.isNotBlank() },
            classid = null,
            classesname = safeClassName.takeIf { it.isNotBlank() && safeLabelId.isBlank() },
            className = null,
            subjectId = null,
            labelId = null,
            labelid = null,
            labelIds = safeLabelId.takeIf { it.isNotBlank() },
            tagId = null,
            labelName = null
        )
    }.map { pageData ->
        pageData.copy(rows = pageData.rows.map { it.withNormalizedCover() })
    }

    suspend fun getDramaListByTag(tag: String, page: Int = 1, pageSize: Int = 50): Result<PageData<DramaItem>> {
        val normalizedTag = tag.trim()
        val primary = safeApi {
            api.getDramaByTag(tag = normalizedTag, pageNum = page, pageSize = pageSize)
        }.map { pageData ->
            pageData.copy(rows = pageData.rows.map { it.withNormalizedCover() })
        }
        val primaryData = primary.getOrNull()
        if (primary.isSuccess && primaryData != null && primaryData.rows.isNotEmpty()) return primary

        // 兜底：部分后端版本的 by-tag 只做名称搜索或没有接入上游 labelId，会返回空。
        // 这里改走 dramaList 的标签名称参数，避免详情页点标签后空列表。
        return safeApi {
            api.getDramaList(
                pageNum = page,
                pageSize = pageSize,
                classesname = normalizedTag.takeIf { it.isNotBlank() },
                className = normalizedTag.takeIf { it.isNotBlank() }
            )
        }.map { pageData ->
            pageData.copy(rows = pageData.rows.map { it.withNormalizedCover() })
        }
    }

    suspend fun getDramaDetail(dramaId: String, contentType: String? = null): Result<DramaDetail> =
        ComicSourceManager.detail(dramaId) ?: retryDetailApi("剧目详情") {
        safeApi { api.getDramaDetail(dramaId, contentType) }.map { it.withNormalizedCover() }
    }

    suspend fun getDramaSeriesList(
        dramaId: String,
        page: Int = 1,
        pageSize: Int = 200
    ): Result<PageData<DramaSeries>> = retryDetailApi("剧集列表") {
        try {
            val response = api.getDramaSeriesList(dramaId = dramaId, pageNum = page, pageSize = pageSize)
            if (response.code == 200 && response.data != null) {
                Result.success(parseDramaSeriesPage(response.data))
            } else {
                Result.failure(Exception(response.msg ?: "剧集列表请求失败"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getDramaSeriesDetail(seriesId: String): Result<DramaSeriesDetail> =
        ComicSourceManager.chapter(seriesId) ?: retryDetailApi("分集详情") {
        safeApi { api.getDramaSeriesDetail(seriesId) }
    }

    // ============ 用户 ============

    suspend fun getMemberInfo(): Result<MemberInfo> = safeApi {
        api.getMemberInfo()
    }

    suspend fun getMyCollectList(page: Int = 1): Result<PageData<DramaItem>> = safeApi {
        api.getMyCollectList(pageNum = page)
    }.map { pageData ->
        pageData.copy(rows = pageData.rows.map { it.withNormalizedCover() })
    }



    // ============ VIP ============

    suspend fun getVipStatus(): Result<VipStatus> = safeApi {
        api.getVipStatus()
    }

    suspend fun getVipPlans(): Result<VipPlansData> = safeApi {
        api.getVipPlans()
    }

    suspend fun redeemVipCard(cardCode: String): Result<VipRedeemResult> {
        return safeApi { api.redeemVipCard(mapOf("cardCode" to cardCode)) }
            .onSuccess { result -> result.user?.let { CloudAccountStore.updateUser(it) } }
    }

    suspend fun createVipOrder(planId: String, payMode: String): Result<VipOrderResult> = safePaymentApi {
        api.createVipOrder(mapOf("planId" to planId, "payMode" to payMode))
    }

    suspend fun getVipOrderStatus(orderNo: String, sync: Boolean = true): Result<VipOrderResult> = safePaymentApi {
        api.getVipOrderStatus(orderNo = orderNo, sync = if (sync) 1 else 0)
    }


    // ============ 喵呜FM云账号 ============

    suspend fun registerCloudUser(account: String, password: String, nickname: String, inviteCode: String = ""): Result<CloudLoginData> {
        val body = mutableMapOf<String, Any>("account" to account, "password" to password, "nickname" to nickname)
        if (inviteCode.isNotBlank()) body["inviteCode"] = inviteCode.trim()
        return safeApi { api.registerCloudUser(body) }
            .onSuccess { CloudAccountStore.save(it.userToken, it.user) }
    }

    suspend fun loginCloudUser(account: String, password: String, loginType: String = "account"): Result<CloudLoginData> {
        val type = if (loginType == "email") "email" else "account"
        val body = if (type == "email") {
            mapOf("email" to account, "password" to password, "loginType" to "email")
        } else {
            mapOf("account" to account, "password" to password, "loginType" to "account")
        }
        return safeApi { api.loginCloudUser(body) }
            .onSuccess { CloudAccountStore.save(it.userToken, it.user) }
    }

    suspend fun startSocialLogin(type: String): Result<SocialLoginStartData> = safeApi {
        api.startSocialLogin(type)
    }

    suspend fun getSocialLoginStatus(state: String): Result<SocialLoginStatusData> = safeApi {
        api.getSocialLoginStatus(state)
    }.onSuccess { result ->
        result.login?.let { CloudAccountStore.save(it.userToken, it.user) }
    }

    suspend fun startSocialBinding(type: String): Result<SocialLoginStartData> = safeApi {
        api.startSocialBinding(type)
    }

    suspend fun getSocialBindings(): Result<SocialBindingsData> = safeApi { api.getSocialBindings() }

    suspend fun unbindSocial(type: String): Result<SocialBindingsData> = safeApi {
        api.unbindSocial(mapOf("type" to type))
    }

    suspend fun deviceLoginCloudUser(account: String = ""): Result<CloudLoginData> {
        val body = buildMap<String, Any> {
            account.trim().takeIf { it.isNotBlank() }?.let { put("account", it) }
        }
        return safeApi { api.deviceLoginCloudUser(body) }
            .onSuccess { CloudAccountStore.save(it.userToken, it.user) }
    }

    suspend fun getDeviceLoginAccounts(): Result<DeviceLoginAccountsData> = safeApi {
        api.getDeviceLoginAccounts()
    }

    suspend fun logoutCloudUser(userToken: String? = CloudAccountStore.userToken): Result<Map<String, Any>> = safeApi {
        api.logoutCloudUser(userToken)
    }

    suspend fun deleteCloudAccount(password: String, confirmation: String): Result<Map<String, Any>> = safeApi {
        api.deleteCloudAccount(
            mapOf(
                "password" to password,
                "confirmation" to confirmation
            )
        )
    }

    suspend fun getCloudProfile(): Result<CloudUser> {
        return safeApi { api.getCloudProfile() }
            .onSuccess {
                CloudAccountStore.updateUser(it)
            }
    }

    /** Fetch nickname and avatar from the single configured third-party QQ profile service. */
    suspend fun getQqProfile(qq: String): Result<QqPublicProfile> = withContext(Dispatchers.IO) {
        if (!qq.matches(Regex("[1-9]\\d{4,11}"))) {
            return@withContext Result.failure(IllegalArgumentException("Invalid QQ number"))
        }
        runCatching {
            val url = "https://api.xcboke.cn/api/qqinfo?qq=$qq"
            rawTextClient.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val root = JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
                val data = root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: error("Invalid QQ profile response")
                val nickname = data.get("name")?.takeUnless { it.isJsonNull }?.asString?.trim().orEmpty()
                val avatarUrl = data.get("img")?.takeUnless { it.isJsonNull }?.asString?.trim().orEmpty()
                if (nickname.isBlank() || nickname.all(Char::isDigit) ||
                    nickname.startsWith("http", ignoreCase = true) ||
                    nickname.any { it.code in 0..31 || it == '\uFFFD' }
                ) error("QQ nickname is unavailable")
                if (!avatarUrl.startsWith("https://", ignoreCase = true)) error("QQ avatar is unavailable")
                QqPublicProfile(nickname.take(24), avatarUrl)
            }
        }
    }

    suspend fun getInviteSummary(): Result<InviteSummaryData> = safeApi {
        api.getInviteSummary()
    }

    suspend fun updateCloudProfile(nickname: String = "", avatarUrl: String = "", signature: String? = null): Result<CloudUser> {
        val body = mutableMapOf<String, Any>()
        nickname.trim().takeIf { it.isNotBlank() }?.let { body["nickname"] = it }
        avatarUrl.trim().takeIf { it.isNotBlank() }?.let { body["avatarUrl"] = it }
        signature?.let { body["signature"] = it.trim() }
        return safeApi { api.updateCloudProfile(body) }
            .onSuccess {
                CloudAccountStore.updateUser(it)
            }
    }

    suspend fun uploadAvatar(fileName: String, mimeType: String, bytes: ByteArray): Result<AvatarUploadResult> {
        val body = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("avatar", fileName, body)
        return safeApi { api.uploadAvatar(part) }
            .onSuccess { result ->
                result.user?.let { CloudAccountStore.updateUser(it) }
            }
    }

    suspend fun changeCloudAccount(account: String): Result<CloudLoginData> {
        return safeApi { api.changeCloudAccount(mapOf("account" to account.trim())) }
            .onSuccess { CloudAccountStore.save(it.userToken, it.user) }
    }

    suspend fun changeCloudPassword(oldPassword: String, newPassword: String): Result<Map<String, Any>> = safeApi {
        api.changeCloudPassword(mapOf("oldPassword" to oldPassword, "newPassword" to newPassword))
    }

    suspend fun bindCloudEmail(email: String): Result<CloudUser> {
        // 绑定邮箱是待确认流程：发送确认邮件后不能用返回值覆盖本地用户资料。
        return safeApi { api.bindCloudEmail(mapOf("email" to email)) }
    }

    suspend fun requestCloudPasswordReset(email: String): Result<Map<String, Any>> = safeApi {
        api.requestCloudPasswordReset(mapOf("email" to email))
    }

    suspend fun resetCloudPasswordByEmail(email: String, code: String, newPassword: String): Result<Map<String, Any>> = safeApi {
        api.resetCloudPasswordByEmail(mapOf("email" to email, "code" to code, "newPassword" to newPassword))
    }

    suspend fun getUserDevices(): Result<UserDevicePayload> = safeApi {
        api.getUserDevices()
    }

    suspend fun kickUserDevice(deviceId: String): Result<UserDevicePayload> = safeApi {
        api.kickUserDevice(mapOf("deviceId" to deviceId))
    }

    suspend fun getCloudFavorites(
        page: Int = 1,
        pageSize: Int = 50,
        clearCloudAccountOnUnauthorized: Boolean = true
    ): Result<PageData<DramaItem>> = safeApi(clearCloudAccountOnUnauthorized = clearCloudAccountOnUnauthorized) {
        api.getCloudFavorites(pageNum = page, pageSize = pageSize)
    }.map { pageData ->
        pageData.copy(rows = pageData.rows.map { it.withNormalizedCover() })
    }

    suspend fun checkCloudFavorite(dramaId: String): Result<Boolean> {
        return safeApi { api.checkCloudFavorite(dramaId) }.map { it.favorite }
    }

    suspend fun toggleCloudFavorite(detail: DramaDetail, favorite: Boolean? = null, isComic: Boolean = false): Result<CloudFavoriteToggleResult> {
        val labels = detail.dramaLabelNameList.orEmpty().toMutableList().apply {
            if (isComic && none { it.contains("漫画") }) add("漫画")
        }
        val body = linkedMapOf<String, Any?>(
            "dramaId" to detail.dramaId,
            "name" to detail.name,
            "synopsis" to detail.synopsis,
            "coverImgUrl" to detail.displayCoverUrl,
            "stateFlag" to detail.stateFlag,
            "dramaSeriesTotal" to detail.dramaSeriesTotal,
            "playNum" to detail.playNum,
            "collectNum" to detail.collectNum,
            "dramaType" to if (isComic) 1 else detail.dramaType,
            "contentType" to if (isComic) "comic" else "drama",
            "dramaLabelNameList" to labels,
            "comicsCover" to if (isComic) detail.displayCoverUrl else detail.comicsCover
        )
        if (favorite != null) body["favorite"] = favorite
        return safeApi { api.toggleCloudFavorite(body) }
    }

    suspend fun toggleCloudFavoriteItem(item: DramaItem, favorite: Boolean? = null, isComic: Boolean = false): Result<CloudFavoriteToggleResult> {
        val labels = item.dramaLabelNameList.orEmpty().toMutableList().apply {
            if (isComic && none { it.contains("漫画") }) add("漫画")
        }
        val body = linkedMapOf<String, Any?>(
            "dramaId" to item.dramaId,
            "name" to item.name,
            "synopsis" to item.synopsis,
            "coverImgUrl" to item.displayCoverUrl,
            "stateFlag" to item.stateFlag,
            "dramaSeriesTotal" to item.dramaSeriesTotal,
            "playNum" to item.playNum,
            "collectNum" to item.collectNum,
            "dramaType" to if (isComic) 1 else item.dramaType,
            "contentType" to if (isComic) "comic" else item.contentType?.takeIf { it.isNotBlank() } ?: "drama",
            "dramaLabelNameList" to labels,
            "comicsCover" to if (isComic) item.displayCoverUrl else item.comicsCover
        )
        if (favorite != null) body["favorite"] = favorite
        return safeApi { api.toggleCloudFavorite(body) }
    }

    suspend fun getCloudPlaybackList(
        page: Int = 1,
        pageSize: Int = 50,
        clearCloudAccountOnUnauthorized: Boolean = true
    ): Result<PageData<CloudPlaybackRecord>> = safeApi(clearCloudAccountOnUnauthorized = clearCloudAccountOnUnauthorized) {
        api.getCloudPlaybackList(pageNum = page, pageSize = pageSize)
    }

    suspend fun saveCloudPlayback(
        dramaId: String,
        dramaName: String,
        coverImgUrl: String?,
        seriesId: String,
        seriesName: String,
        positionMs: Long,
        durationMs: Long,
        contentType: String = "drama"
    ): Result<CloudPlaybackRecord> {
        val body = linkedMapOf<String, Any?>(
            "dramaId" to dramaId,
            "dramaName" to dramaName,
            "name" to dramaName,
            "coverImgUrl" to coverImgUrl,
            "seriesId" to seriesId,
            "seriesName" to seriesName,
            "positionMs" to positionMs,
            "durationMs" to durationMs,
            "contentType" to contentType
        )
        return safeApi { api.saveCloudPlayback(body) }
    }

    suspend fun deleteCloudPlayback(dramaId: String): Result<Map<String, Any>> = safeApi {
        api.deleteCloudPlayback(mapOf("dramaId" to dramaId))
    }

    suspend fun clearCloudPlayback(): Result<Map<String, Any>> = safeApi {
        api.clearCloudPlayback()
    }



    // ============ 漫画 ============

    suspend fun getComicList(
        page: Int = 1,
        pageSize: Int = 50,
        keyword: String? = null,
        classId: String? = null,
        classesname: String? = null,
        labelId: String? = null,
        subjectId: String? = null
    ): Result<PageData<DramaItem>> {
        return safeApi {
        val safeClassId = classId?.trim().orEmpty()
        val safeClassName = classesname?.trim().orEmpty()
        val rawLabelId = labelId?.trim().orEmpty()
        val explicitSubjectId = subjectId?.trim().orEmpty()
        val subjectFromLabel = rawLabelId.removePrefix("subject:").takeIf { rawLabelId.startsWith("subject:") }
        val safeSubjectId = explicitSubjectId.ifBlank { subjectFromLabel.orEmpty() }
        val safeLabelId = rawLabelId.takeUnless { it.startsWith("subject:") }.orEmpty()
        api.getDramaList(
            pageNum = page,
            pageSize = pageSize,
            name = keyword,
            dramaType = "1",
            classId = safeClassId.takeIf { it.isNotBlank() && safeLabelId.isBlank() && safeSubjectId.isBlank() },
            classid = null,
            classesname = safeClassName.takeIf { it.isNotBlank() && safeLabelId.isBlank() && safeSubjectId.isBlank() },
            className = null,
            labelIds = safeLabelId.takeIf { it.isNotBlank() },
            labelId = null,
            labelid = null,
            tagId = null,
            subjectId = safeSubjectId.takeIf { it.isNotBlank() },
            labelName = null
        )
        }.map { pageData ->
            pageData.copy(rows = pageData.rows.map { it.withNormalizedCover() })
        }
    }

    suspend fun getHomeComicColumns(): Result<List<IndexColumn>> {
        return loadHomeColumnsWithRetry(
            channelHint = "comic",
            errorMessage = "首页漫画加载失败"
        ) { api.getIndexComicsData() }
    }

    suspend fun getHomeBookColumns(): Result<List<IndexColumn>> =
        loadHomeColumnsWithRetry(
            channelHint = "book",
            errorMessage = "首页小说加载失败"
        ) { api.getIndexBookData() }

    // ============ 小说 ============

    suspend fun getBookList(
        page: Int = 1,
        pageSize: Int = 50,
        keyword: String? = null,
        categoryId: String? = null,
        categoryName: String? = null
    ): Result<PageData<BookItem>> = safeApi {
        api.getBookList(
            pageNum = page,
            pageSize = pageSize,
            bookName = keyword,
            categoryId = categoryId?.takeIf { it.isNotBlank() },
            categoryName = categoryName?.takeIf { it.isNotBlank() },
            classId = categoryId?.takeIf { it.isNotBlank() },
            classesname = categoryName?.takeIf { it.isNotBlank() }
        )
    }

    suspend fun getBookDetail(bookId: String): Result<BookItem> = retryDetailApi("小说详情") {
        safeApi { api.getBookDetail(bookId) }.map { it.withNormalizedCover() }
    }


    suspend fun getBookFavorites(
        page: Int = 1,
        pageSize: Int = 50,
        clearCloudAccountOnUnauthorized: Boolean = true
    ): Result<PageData<BookItem>> = safeApi(clearCloudAccountOnUnauthorized = clearCloudAccountOnUnauthorized) {
        api.getBookFavorites(pageNum = page, pageSize = pageSize)
    }

    suspend fun checkBookFavorite(bookId: String): Result<Boolean> {
        return safeApi { api.checkBookFavorite(bookId) }.map { it.favorite }
    }

    suspend fun toggleBookFavorite(book: BookItem, favorite: Boolean? = null): Result<CloudFavoriteToggleResult> {
        val body = linkedMapOf<String, Any?>(
            "bookId" to book.bookId,
            "bookName" to book.bookName,
            "name" to book.bookName,
            "authorName" to book.authorName,
            "bookDesc" to book.bookDesc,
            "coverImgUrl" to book.displayCoverUrl,
            "wordCount" to book.wordCount,
            "indexTotal" to book.indexTotal,
            "visitCount" to book.visitCount
        )
        if (favorite != null) body["favorite"] = favorite
        return safeApi { api.toggleBookFavorite(body) }
    }


    suspend fun getBookReadHistory(
        page: Int = 1,
        pageSize: Int = 50,
        clearCloudAccountOnUnauthorized: Boolean = true
    ): Result<PageData<BookReadRecord>> = safeApi(clearCloudAccountOnUnauthorized = clearCloudAccountOnUnauthorized) {
        api.getBookReadHistory(pageNum = page, pageSize = pageSize)
    }

    suspend fun deleteBookReadHistory(bookId: String): Result<Map<String, Any>> = safeApi {
        api.deleteBookReadHistory(mapOf("bookId" to bookId))
    }

    suspend fun deleteComicReadHistory(comicId: String): Result<Map<String, Any>> = safeApi {
        api.deleteComicReadHistory(mapOf("comicId" to comicId, "dramaId" to comicId))
    }

    suspend fun getBookSocial(bookId: String): Result<BookSocialState> = safeApi {
        api.getBookSocial(bookId)
    }

    suspend fun likeBook(bookId: String): Result<BookSocialState> = safeApi {
        api.likeBook(mapOf("bookId" to bookId))
    }

    suspend fun tipBook(bookId: String, amount: Int = 1): Result<BookSocialState> {
        return safeApi { api.tipBook(mapOf("bookId" to bookId, "amount" to amount)) }.map { payload ->
            gson.fromJson(gson.toJson(payload["social"]), BookSocialState::class.java)
        }
    }

    suspend fun saveBookReadProgress(
        book: BookItem?,
        bookId: String,
        bookName: String,
        coverImgUrl: String?,
        indexId: String,
        indexName: String,
        chapterIndex: Int,
        chapterTotal: Int,
        pageIndex: Int = 0,
        pageTotal: Int = 0,
        progressPercent: Int? = null
    ): Result<BookReadRecord> {
        val body = linkedMapOf<String, Any?>(
            "bookId" to bookId,
            "bookName" to (book?.bookName?.takeIf { it.isNotBlank() } ?: bookName),
            "name" to (book?.bookName?.takeIf { it.isNotBlank() } ?: bookName),
            "authorName" to (book?.authorName ?: ""),
            "bookDesc" to (book?.bookDesc ?: ""),
            "coverImgUrl" to (book?.displayCoverUrl ?: coverImgUrl),
            "indexId" to indexId,
            "indexName" to indexName,
            "chapterIndex" to chapterIndex,
            "chapterTotal" to chapterTotal,
            "pageIndex" to pageIndex.coerceAtLeast(0),
            "pageTotal" to pageTotal.coerceAtLeast(0),
            "progressPercent" to (progressPercent ?: calculateReadProgressPercent(chapterIndex, chapterTotal, pageIndex, pageTotal))
        )
        return safeApi { api.saveBookReadProgress(body) }
    }

    suspend fun getComicReadHistory(
        pageNum: Int = 1,
        pageSize: Int = 50,
        clearCloudAccountOnUnauthorized: Boolean = true
    ): Result<PageData<ComicReadRecord>> = safeApi(clearCloudAccountOnUnauthorized = clearCloudAccountOnUnauthorized) {
        api.getComicReadHistory(pageNum = pageNum, pageSize = pageSize)
    }

    suspend fun saveComicReadProgress(
        comicId: String,
        name: String,
        coverImgUrl: String?,
        seriesId: String,
        seriesName: String,
        chapterIndex: Int,
        chapterTotal: Int,
        pageIndex: Int = 0,
        pageTotal: Int = 0,
        progressPercent: Int = calculateReadProgressPercent(chapterIndex, chapterTotal, pageIndex, pageTotal)
    ): Result<ComicReadRecord> {
        val body = linkedMapOf<String, Any?>(
            "comicId" to comicId,
            "dramaId" to comicId,
            "name" to name,
            "coverImgUrl" to coverImgUrl,
            "seriesId" to seriesId,
            "seriesName" to seriesName,
            "chapterIndex" to chapterIndex,
            "chapterTotal" to chapterTotal,
            "pageIndex" to pageIndex.coerceAtLeast(0),
            "pageTotal" to pageTotal.coerceAtLeast(0),
            "progressPercent" to progressPercent.coerceIn(0, 100)
        )
        return safeApi { api.saveComicReadProgress(body) }
    }

    private fun calculateReadProgressPercent(chapterIndex: Int, chapterTotal: Int, pageIndex: Int, pageTotal: Int): Int {
        val total = chapterTotal.coerceAtLeast(1)
        val pagePart = if (pageTotal > 0) ((pageIndex.coerceIn(0, pageTotal - 1) + 1).toFloat() / pageTotal.toFloat()) else 1f
        return ((((chapterIndex.coerceAtLeast(0) + pagePart) * 100f) / total.toFloat()).toInt()).coerceIn(0, 100)
    }

    suspend fun getBookIndexes(bookId: String): Result<PageData<BookIndex>> = retryDetailApi("小说目录") {
        try {
            val response = api.getBookIndexRaw(bookId, pageNum = 1, pageSize = 500)
            if (response.code != 200 || response.data == null) {
                Result.failure(Exception(response.msg ?: "小说目录加载失败"))
            } else {
                Result.success(parseBookIndexPage(response.data))
            }
        } catch (e: Exception) {
            // 目录接口 /api/book/getIndex 也在资源口令闸门里，非 2xx 会被 Retrofit 抛成
            // HttpException；不还原成闸门异常，小说目录就只显示一句错误，用户没有输入口令的入口。
            Result.failure(if (e is HttpException) (parseResourcePasswordRequiredException(e) ?: e) else e)
        }
    }

    suspend fun getBookContent(chapter: BookIndex): Result<BookIndexContent> {
        val title = chapter.displayTitle
        // 当前生产目录接口已经在 content 字段返回正文地址，但旧版客户端
        // 只请求 /api/book/chapter/{indexId}。该接口在部分部署上会返回 500，
        // 导致目录正常而正文永远为空。优先使用服务端下发的正文地址；
        // 若没有地址，再保留章节接口作为兼容回退。
        chapter.contentUrl?.let { rawUrl ->
            normalizeBookTextUrl(rawUrl)?.let { url ->
                return fetchBookTextFromUrl(url, chapter.indexId, title)
            }
        }
        // 正文必须由服务端的受保护章节接口返回；不能直接信任目录中的 contentUrl，
        // 否则普通用户可以绕过广告资源闸门直连上游正文。
        if (chapter.indexId.isBlank()) return Result.failure(Exception("章节内容地址为空"))
        return safeApi { api.getBookChapterRaw(chapter.indexId) }.fold(
            onSuccess = { data ->
                val parsed = parseBookContentElement(data, chapter.indexId, title)
                val content = parsed.content.trim()
                if (content.startsWith("http://", ignoreCase = true) || content.startsWith("https://", ignoreCase = true)) {
                    fetchBookTextFromUrl(content, parsed.indexId.ifBlank { chapter.indexId }, parsed.title.ifBlank { title })
                } else {
                    Result.success(parsed.copy(content = normalizeBookTextString(parsed.content)))
                }
            },
            onFailure = { error -> Result.failure(error) }
        )
    }

    private fun normalizeBookTextUrl(raw: String): String? {
        val value = raw.trim()
        if (value.isBlank()) return null
        if (value.startsWith("https://", ignoreCase = true) || value.startsWith("http://", ignoreCase = true)) {
            return value
        }
        if (value.startsWith("/api/book/text", ignoreCase = true)) {
            return RetrofitClient.baseUrl.trimEnd('/') + value
        }
        return null
    }

    private fun parseBookIndexPage(element: JsonElement): PageData<BookIndex> {
        val listType = TypeToken.getParameterized(List::class.java, BookIndex::class.java).type
        if (element.isJsonArray) {
            val rows: List<BookIndex> = gson.fromJson(element, listType) ?: emptyList()
            return PageData(total = rows.size.toLong(), rows = normalizeBookIndexes(rows))
        }
        if (element.isJsonObject) {
            val obj = element.asJsonObject
            val rowsElement = listOf("rows", "list", "records", "data", "indexList", "chapterList", "bookIndexList")
                .asSequence()
                .mapNotNull { key -> obj.get(key) }
                .firstOrNull { it.isJsonArray }
            val rows: List<BookIndex> = if (rowsElement != null) gson.fromJson(rowsElement, listType) ?: emptyList() else emptyList()
            val total = listOf("total", "totalCount", "count", "indexTotal")
                .asSequence()
                .mapNotNull { key -> obj.get(key) }
                .firstOrNull { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
                ?.asLong ?: rows.size.toLong()
            return PageData(total = total, rows = normalizeBookIndexes(rows))
        }
        return PageData(total = 0, rows = emptyList())
    }

    private fun normalizeBookIndexes(rows: List<BookIndex>): List<BookIndex> {
        val distinct = rows.filter { it.indexId.isNotBlank() || !it.content.isNullOrBlank() || it.indexName.isNotBlank() }
        return if (distinct.any { it.orderNum > 0 }) distinct.sortedBy { if (it.orderNum > 0) it.orderNum else Int.MAX_VALUE } else distinct
    }

    private fun parseBookContentElement(element: JsonElement, fallbackIndexId: String, fallbackTitle: String): BookIndexContent {
        if (element.isJsonPrimitive) {
            val text = element.asString.orEmpty()
            return BookIndexContent(indexId = fallbackIndexId, title = fallbackTitle, content = normalizeBookTextString(text))
        }
        if (!element.isJsonObject) return BookIndexContent(indexId = fallbackIndexId, title = fallbackTitle, content = "")
        val obj = element.asJsonObject
        val indexId = firstString(obj, "indexId", "id", "chapterId").ifBlank { fallbackIndexId }
        val title = firstString(obj, "indexName", "title", "name", "chapterName").ifBlank { fallbackTitle }
        val content = firstString(obj, "content", "contentUrl", "url", "txtUrl", "textUrl", "text", "body", "chapterContent")
        return BookIndexContent(indexId = indexId, title = title, content = normalizeBookTextString(content))
    }

    private suspend fun fetchBookTextFromUrl(url: String, indexId: String, title: String): Result<BookIndexContent> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0 Safari/537.36")
                .header("Accept", "text/plain, text/html, */*")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .build()
            val httpClient = if (url.startsWith(RetrofitClient.baseUrl.trimEnd('/') + '/', ignoreCase = true)) {
                RetrofitClient.okHttpClient
            } else {
                rawTextClient
            }
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    // 正文代理现在排在闸门之后：423/460 必须还原成同一个闸门异常，
                    // 否则小说只会显示「正文下载失败：HTTP 423」，用户没有任何入口输入口令。
                    val raw = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
                    return@withContext Result.failure(
                        bookTextGateException(response.code, raw)
                            ?: Exception("正文下载失败：HTTP ${response.code}")
                    )
                }
                val body = response.body ?: return@withContext Result.failure(Exception("正文为空"))
                val bytes = body.bytes()
                val charset = body.contentType()?.charset()?.name()
                val text = decodeBookText(bytes, charset).trim()
                if (text.isBlank()) return@withContext Result.failure(Exception("正文为空"))
                Result.success(BookIndexContent(indexId = indexId, title = title, content = text))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 判据与 safeApi 里的 parseResourcePasswordRequiredException 同形（业务码 460），但只认业务码，
     * 不认状态码 423 —— 版本闸门(426)和第三方源口令(461)也用 423，认状态码会让它们错误地弹资源口令框。
     * 正文下载走的是裸 OkHttp，拿不到 HttpException，所以按原始报文再认一次。
     */
    private fun bookTextGateException(httpCode: Int, raw: String): ResourcePasswordRequiredException? {
        if (httpCode != 423 && httpCode != 460) return null
        if (raw.isBlank()) return ResourcePasswordRequiredException(ResourcePasswordConfig(enabled = true), "")
        return runCatching {
            val root = JsonParser.parseString(raw).asJsonObject
            val code = root.get("code")?.takeIf { it.isJsonPrimitive }
                ?.let { runCatching { it.asInt }.getOrDefault(0) } ?: 0
            if (code != 460) return null
            val msg = root.get("msg")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() } ?: ""
            val resourcePasswordJson = root.getAsJsonObject("data")?.get("resourcePassword")
            val config = if (resourcePasswordJson != null && resourcePasswordJson.isJsonObject) {
                gson.fromJson(resourcePasswordJson, ResourcePasswordConfig::class.java)
            } else {
                ResourcePasswordConfig(enabled = true)
            }
            ResourcePasswordRequiredException(config.copy(enabled = true), msg)
        }.getOrNull()
    }

    private fun decodeBookText(bytes: ByteArray, serverCharset: String?): String {
        val charsetNames = mutableListOf<String>()
        val server = serverCharset.orEmpty().trim()
        if (server.isNotBlank() && !server.equals("ISO-8859-1", true) && !server.equals("latin-1", true) && !server.equals("ascii", true)) {
            charsetNames += server
        }
        // 小说 TXT 来源不统一：同一部书里可能混用 UTF-8、GB18030/GBK、Big5，不能只信响应头。
        charsetNames += listOf("UTF-8", "GB18030", "GBK", "GB2312", "Big5")

        val candidates = mutableListOf<String>()
        charsetNames.distinct().forEach { charset ->
            decodeWithCharset(bytes, charset)?.let { decoded ->
                addBookTextCandidates(candidates, decoded)
            }
        }
        if (candidates.isEmpty()) addBookTextCandidates(candidates, String(bytes, Charsets.UTF_8))
        return candidates.distinct().maxByOrNull { textQuality(it) }.orEmpty().trimStart('\uFEFF')
    }

    private fun decodeWithCharset(bytes: ByteArray, charsetName: String): String? {
        return runCatching {
            val charset = Charset.forName(charsetName)
            // 所有候选编码都使用严格解码。之前只有 UTF-8 严格，GBK/GB18030 会把非法字节替换成 �，
            // 反而可能被评分误选，表现就是“绗�1绔� / 锘€ / 铅€”这类 UTF-8 被当 GBK 读的乱码。
            charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
                .trimStart('\uFEFF')
        }.getOrNull()
    }

    private fun addBookTextCandidates(out: MutableList<String>, text: String) {
        if (text.isBlank()) return
        out += text
        repairMojibakeCandidates(text).forEach { repaired ->
            if (repaired.isNotBlank() && repaired != text) out += repaired
        }
    }

    private fun normalizeMetadataTitle(text: String): String {
        return normalizeMetadataText(text) ?: text.trim()
    }

    private fun normalizeMetadataText(text: String?): String? {
        val value = text?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val cleanValue = value.trimStart('\uFEFF')
        // 详情页/列表简介原来能正常显示，后续问题出在“无条件尝试修复”会把正常文本误当乱码处理。
        // 现在只有命中明确乱码特征时才尝试修复；修复失败时保留原文，绝不把内容隐藏成空简介。
        if (!looksLikeMetadataMojibake(cleanValue)) return cleanValue
        val candidates = mutableListOf(cleanValue)
        candidates += repairMojibakeCandidates(cleanValue)
        val best = candidates.distinct().maxByOrNull { metadataTextQuality(it) }?.trim().orEmpty()
        return best.ifBlank { cleanValue }.trimStart('\uFEFF')
    }

    private fun looksLikeMetadataMojibake(text: String): Boolean {
        val sample = text.take(1200)
        if (sample.any { it == '�' || it == '€' || it.code in 0x80..0x9F }) return true
        val markers = listOf(
            "ã", "æ", "è", "é", "å", "ä", "ç", "ï¼", "â", "Â", "Ã",
            "涓€", "涓", "鍙", "鐨", "浠", "浣", "犲", "瀹", "绗", "绔",
            "锘", "锟", "鈥", "铅€", "鍗", "鐢", "鎴", "锛"
        )
        return markers.any { marker -> sample.contains(marker) }
    }

    private fun metadataTextQuality(text: String): Int {
        val sample = text.take(2000)
        val cjk = sample.count { it in '一'..'鿿' }
        val punctuation = sample.count { it in "，。！？；：“”‘’（）《》、" }
        val normalAscii = sample.count { it.isLetterOrDigit() || it.isWhitespace() }
        val replacement = sample.count { it == '�' }
        val euro = sample.count { it == '€' }
        val controls = sample.count { it.code in 0x80..0x9F }
        val latinMojibake = listOf("ã", "æ", "è", "é", "å", "ä", "ç", "ï¼", "â", "Â", "Ã")
            .sumOf { marker -> countOccurrences(sample, marker) }
        val gbkMojibake = listOf("涓€", "涓", "鍙", "锛", "鎴", "鐨", "浠", "浣", "犲", "瀹", "绗", "绔", "鏄", "杩", "缁", "锘", "锟", "鈥", "铅€", "鍗", "鐢")
            .sumOf { marker -> countOccurrences(sample, marker) }
        return cjk * 8 + punctuation * 8 + normalAscii - replacement * 120 - euro * 80 - controls * 80 - latinMojibake * 40 - gbkMojibake * 45
    }

    private fun isUnrecoverableMojibake(text: String): Boolean {
        val sample = text.take(1000)
        val replacement = sample.count { it == '�' }
        val euro = sample.count { it == '€' }
        val cjk = sample.count { it in '一'..'鿿' }
        val punctuation = sample.count { it in "，。！？；：“”‘’（）《》、" }
        val suspicious = listOf("��", "锘", "锟", "绗", "绔", "鈥", "铅€", "鍙", "鐨", "涓")
            .sumOf { marker -> countOccurrences(sample, marker) }
        if (replacement >= 8) return true
        if (replacement >= 3 && replacement * 5 >= sample.length.coerceAtLeast(1)) return true
        if (replacement + euro + suspicious >= 6 && cjk + punctuation < (replacement + euro + suspicious) * 2) return true
        return false
    }

    private fun normalizeBookTextString(text: String): String {
        if (text.isBlank()) return text
        val candidates = mutableListOf(text)
        candidates += repairMojibakeCandidates(text)
        return candidates.distinct().maxByOrNull { textQuality(it) }.orEmpty().trimStart('\uFEFF')
    }

    private fun repairMojibakeCandidates(text: String): List<String> {
        // 兼容两类常见乱码：
        // 1) UTF-8 字节被 Latin-1 / Windows-1252 解码，表现为 æ、è、å、Ã 等。
        // 2) UTF-8 字节被 GBK/GB18030 解码，表现为 鍙、鐨、涓、浣、绗 等。
        val sourceEncodings = listOf("ISO-8859-1", "windows-1252", "GB18030", "GBK")
        return sourceEncodings.mapNotNull { enc ->
            runCatching {
                val bytes = text.toByteArray(Charset.forName(enc))
                val decoded = Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString()
                    .trimStart('\uFEFF')
                decoded.takeIf { it != text }
            }.getOrNull()
        }
    }

    private fun textQuality(text: String): Int {
        val sample = text.take(6000)
        val cjk = sample.count { it in '一'..'鿿' }
        val punctuation = sample.count { it in "，。！？；：“”‘’（）《》、" }
        val lineBreaks = sample.count { it == '\n' || it == '\r' }
        val replacement = sample.count { it == '�' }
        val controls = sample.count { it.code in 0x80..0x9F }
        val euro = sample.count { it == '€' }
        val latinMojibake = listOf("ã", "æ", "è", "é", "å", "ä", "ç", "ï¼", "â", "Â", "Ã")
            .sumOf { marker -> countOccurrences(sample, marker) }
        val gbkMojibake = listOf(
            // UTF-8 被 GBK/GB18030 错读常见片段。
            "涓€", "涓", "鍙", "锛", "鎴", "鐨", "浠", "浣", "犲", "瀹", "绗", "绔", "鏄", "杩", "缁",
            "姣", "妯", "澶", "闂", "侊", "堕", "層", "層", "屴", "屹", "屿", "屺", "屼", "傛", "嬫", "熶", "佸", "槸", "笂",
            "锘", "锟", "鈥", "铅€", "鍗", "鐢", "鍛", "愭", "婊", "撶", "滄", "冩", "栧", "氱",
            "嗗", "忔", "眰", "鍟", "勭", "幓", "欐", "炵", "ョ", "嚱", "濆", "祛", "勫"
        ).sumOf { marker -> countOccurrences(sample, marker) }
        val suspiciousPairs = listOf("��", "绗�", "绔�", "锘€", "铅€", "鈥�")
            .sumOf { marker -> countOccurrences(sample, marker) }
        // 正常小说正文通常有较多中文标点；乱码虽然也落在 CJK 区，但会伴随 €、�、锘、绗、鈥 等高危片段。
        return cjk * 6 + punctuation * 8 + lineBreaks * 2 -
            latinMojibake * 30 - gbkMojibake * 34 - suspiciousPairs * 80 -
            replacement * 90 - euro * 70 - controls * 70
    }

    private fun countOccurrences(text: String, marker: String): Int {
        if (marker.isEmpty()) return 0
        var count = 0
        var index = text.indexOf(marker)
        while (index >= 0) {
            count++
            index = text.indexOf(marker, index + marker.length)
        }
        return count
    }

    // ============ 搜索 ============

    suspend fun searchDrama(keyword: String, page: Int = 1): Result<PageData<DramaItem>> = safeApi {
        api.getDramaList(pageNum = page, name = keyword, dramaType = "0")
    }.map { pageData ->
        pageData.copy(rows = pageData.rows.map { it.withNormalizedCover() })
    }

    suspend fun getDramaComments(dramaId: String, page: Int = 1, pageSize: Int = 20): Result<PageData<DramaComment>> = safeApi {
        api.getDramaComments(dramaId = dramaId, pageNum = page, pageSize = pageSize)
    }

    suspend fun addDramaComment(dramaId: String, content: String, seriesId: String? = null, imageUrls: List<String> = emptyList()): Result<DramaComment> {
        val body = linkedMapOf<String, Any?>("dramaId" to dramaId, "content" to content)
        if (!seriesId.isNullOrBlank()) body["seriesId"] = seriesId
        if (imageUrls.isNotEmpty()) body["imageUrls"] = imageUrls.take(4)
        return safeApi { api.addDramaComment(body) }
    }

    suspend fun deleteDramaComment(commentId: String, replyId: String? = null): Result<Map<String, Any>> = safeApi {
        val body = linkedMapOf<String, Any?>("commentId" to commentId)
        if (!replyId.isNullOrBlank()) body["replyId"] = replyId
        api.deleteDramaComment(body)
    }

    suspend fun likeDramaComment(commentId: String, replyId: String? = null): Result<CommentLikeResult> = safeApi {
        val body = linkedMapOf<String, Any?>("commentId" to commentId)
        if (!replyId.isNullOrBlank()) body["replyId"] = replyId
        api.likeDramaComment(body)
    }

    suspend fun getCoinWallet(clearCloudAccountOnUnauthorized: Boolean = true): Result<CoinWallet> =
        safeApi(clearCloudAccountOnUnauthorized = clearCloudAccountOnUnauthorized) { api.getCoinWallet() }

    suspend fun signInCoin(): Result<CoinRewardResult> = safeApi { api.signInCoin() }

    suspend fun getCoinLedger(page: Int = 1, pageSize: Int = 30): Result<PageData<CoinLedgerItem>> = safeApi {
        api.getCoinLedger(pageNum = page, pageSize = pageSize)
    }

    suspend fun getCoinShop(): Result<CoinShopData> = safeApi { api.getCoinShop() }

    suspend fun purchaseCoinShopProduct(productKey: String, quantity: Int = 1): Result<CoinShopData> = safeApi {
        api.purchaseCoinShopProduct(mapOf("productKey" to productKey.trim(), "quantity" to quantity.coerceIn(1, 99)))
    }

    suspend fun getDramaSocial(dramaId: String): Result<DramaSocialState> = safeApi {
        api.getDramaSocial(dramaId)
    }

    suspend fun likeDrama(dramaId: String): Result<DramaSocialState> = safeApi {
        api.likeDrama(mapOf("dramaId" to dramaId))
    }

    suspend fun tipDrama(dramaId: String, amount: Int = 1): Result<DramaSocialState> {
        return safeApi { api.tipDrama(mapOf("dramaId" to dramaId, "amount" to amount)) }.map { payload ->
            gson.fromJson(gson.toJson(payload["social"]), DramaSocialState::class.java)
        }
    }

    suspend fun buyDownloadTicket(dramaId: String, seriesId: String): Result<DownloadTicketResult> = safeApi {
        api.buyDownloadTicket(mapOf("dramaId" to dramaId, "seriesId" to seriesId, "contentType" to "drama"))
    }

    suspend fun buyBookDownloadTicket(bookId: String, bookName: String = ""): Result<DownloadTicketResult> = safeApi {
        api.buyDownloadTicket(
            mapOf(
                "dramaId" to "book:$bookId",
                "seriesId" to "book:$bookId",
                "contentType" to "book",
                "bookId" to bookId,
                "bookName" to bookName,
                "cost" to 1
            )
        )
    }

    suspend fun buyComicDownloadTicket(comicId: String, seriesId: String, comicName: String = "", seriesName: String = ""): Result<DownloadTicketResult> = safeApi {
        api.buyDownloadTicket(
            mapOf(
                "dramaId" to comicId,
                "seriesId" to seriesId,
                "contentType" to "comic",
                "comicId" to comicId,
                "comicName" to comicName,
                "seriesName" to seriesName,
                "cost" to 1
            )
        )
    }

    suspend fun getVerifiedDramaDownloadLinks(pairs: List<Pair<String, String>>): Result<Map<String, VerifiedDownloadLink>> {
        val items = pairs.mapNotNull { (dramaId, seriesId) ->
            val d = dramaId.trim()
            val s = seriesId.trim()
            if (d.isBlank() || s.isBlank()) null else mapOf("dramaId" to d, "seriesId" to s)
        }.distinct()
        if (items.isEmpty()) return Result.success(emptyMap())
        return safeApi {
            api.getVerifiedDownloadLinks(mapOf("contentType" to "drama", "items" to items))
        }.map { result ->
            result.links.filter { it.seriesId.isNotBlank() }.associateBy { it.seriesId }
        }
    }

    suspend fun getVerifiedBookDownloadLinks(bookId: String, chapters: List<Pair<Int, BookIndex>>): Result<Map<String, VerifiedDownloadLink>> {
        val id = bookId.trim()
        if (id.isBlank() || chapters.isEmpty()) return Result.success(emptyMap())
        val items = chapters.map { (index, chapter) ->
            mapOf(
                "chapterId" to chapter.indexId,
                "chapterIndex" to index,
                "chapterTitle" to chapter.displayTitle
            )
        }
        return safeApi {
            api.getVerifiedDownloadLinks(mapOf("contentType" to "book", "bookId" to id, "items" to items))
        }.map { result ->
            result.links.associateBy { link -> link.chapterId.ifBlank { "index:${link.chapterIndex}" } }
        }
    }

    suspend fun getVerifiedComicDownloadLinks(comicId: String, chapters: List<DramaSeries>): Result<Map<String, VerifiedDownloadLink>> {
        val id = comicId.trim()
        if (id.isBlank() || chapters.isEmpty()) return Result.success(emptyMap())
        if (ComicSourceManager.isExternalContent(id)) {
            return runCatching {
                chapters.associate { chapter ->
                    val chapterDetail = ComicSourceManager.chapter(chapter.dramaSeriesId)
                        ?.getOrThrow()
                        ?: error("外部漫画源无法解析章节")
                    chapter.dramaSeriesId to VerifiedDownloadLink(
                        contentType = "comic",
                        dramaId = id,
                        seriesId = chapter.dramaSeriesId,
                        chapterTitle = chapter.name,
                        images = chapterDetail.dramaSeriesImgVos.orEmpty().mapIndexedNotNull { index, image ->
                            image.imageUrl.trim().takeIf { it.isNotBlank() }?.let { url ->
                                VerifiedDownloadImage(
                                    url = url,
                                    sort = image.sort.takeIf { it > 0 } ?: index + 1
                                )
                            }
                        }
                    )
                }
            }
        }
        val items = chapters.map { chapter ->
            mapOf(
                "dramaId" to id,
                "seriesId" to chapter.dramaSeriesId,
                "chapterTitle" to chapter.name
            )
        }.filter { it["seriesId"].orEmpty().isNotBlank() }.distinct()
        return safeApi {
            api.getVerifiedDownloadLinks(mapOf("contentType" to "comic", "dramaId" to id, "items" to items))
        }.map { result ->
            result.links.filter { it.seriesId.isNotBlank() }.associateBy { it.seriesId }
        }
    }

    suspend fun getCommentReplies(commentId: String, page: Int = 1, pageSize: Int = 30): Result<PageData<DramaCommentReply>> = safeApi {
        api.getCommentReplies(commentId = commentId, pageNum = page, pageSize = pageSize)
    }

    suspend fun addCommentReply(commentId: String, content: String, replyId: String? = null, imageUrls: List<String> = emptyList()): Result<DramaCommentReply> {
        val body = mutableMapOf<String, Any?>("commentId" to commentId, "content" to content)
        if (!replyId.isNullOrBlank()) body["replyId"] = replyId
        if (imageUrls.isNotEmpty()) body["imageUrls"] = imageUrls.take(4)
        return safeApi { api.addCommentReply(body) }
    }

    suspend fun getCommunityTopics(): Result<List<CommunityTopic>> = safeApi {
        api.getCommunityTopics()
    }

    suspend fun getCommunityConfig(): Result<CommunityConfigData> = safeApi { api.getCommunityConfig() }

    suspend fun getCommunityFeed(
        scope: String = "recommend",
        topic: String? = null,
        keyword: String? = null,
        userId: String? = null,
        page: Int = 1,
        pageSize: Int = 20,
        sort: String = "latest",
        featured: Boolean = false,
        tag: String? = null
    ): Result<PageData<CommunityPost>> = safeApi {
        api.getCommunityFeed(scope, topic, keyword, userId, page, pageSize, sort, featured, tag)
    }

    suspend fun getCommunityUserProfile(userId: String): Result<CommunityUserProfile> = safeApi {
        api.getCommunityUserProfile(userId)
    }

    suspend fun getCommunityUsers(
        keyword: String? = null,
        relation: String? = null,
        userId: String? = null,
        page: Int = 1,
        pageSize: Int = 30
    ): Result<PageData<CommunityUserSummary>> = safeApi {
        api.getCommunityUsers(
            keyword = keyword,
            relation = relation,
            userId = userId,
            pageNum = page,
            pageSize = pageSize
        )
    }

    suspend fun getCommunityPost(postId: String): Result<CommunityPost> = safeApi {
        api.getCommunityPost(postId)
    }

    suspend fun createCommunityPost(
        content: String,
        topic: String,
        imageUrl: String? = null,
        title: String? = null,
        mediaUrls: List<String> = emptyList(),
        tagIds: List<String> = emptyList(),
        declarationId: String? = null,
        linkedType: String? = null,
        linkedId: String? = null,
        linkedTitle: String? = null,
        linkedCoverUrl: String? = null
    ): Result<CommunityPost> {
        val body = linkedMapOf<String, Any?>("content" to content, "topic" to topic)
        title?.takeIf { it.isNotBlank() }?.let { body["title"] = it }
        imageUrl?.takeIf { it.isNotBlank() }?.let { body["imageUrl"] = it }
        if (mediaUrls.isNotEmpty()) body["mediaUrls"] = mediaUrls
        if (tagIds.isNotEmpty()) body["tagIds"] = tagIds
        declarationId?.takeIf { it.isNotBlank() }?.let { body["declarationId"] = it }
        linkedType?.takeIf { it.isNotBlank() }?.let { body["linkedType"] = it }
        linkedId?.takeIf { it.isNotBlank() }?.let { body["linkedId"] = it }
        linkedTitle?.takeIf { it.isNotBlank() }?.let { body["linkedTitle"] = it }
        linkedCoverUrl?.takeIf { it.isNotBlank() }?.let { body["linkedCoverUrl"] = it }
        return safeApi { api.createCommunityPost(body) }
    }

    suspend fun updateCommunityPost(
        postId: String,
        title: String,
        content: String,
        topic: String,
        mediaUrls: List<String> = emptyList(),
        tagIds: List<String> = emptyList(),
        declarationId: String = "",
        linkedType: String = "",
        linkedId: String = "",
        linkedTitle: String = "",
        linkedCoverUrl: String = ""
    ): Result<CommunityPost> = safeApi {
        api.updateCommunityPost(linkedMapOf(
            "postId" to postId,
            "title" to title,
            "content" to content,
            "topic" to topic,
            "mediaUrls" to mediaUrls,
            "tagIds" to tagIds,
            "declarationId" to declarationId,
            "linkedType" to linkedType,
            "linkedId" to linkedId,
            "linkedTitle" to linkedTitle,
            "linkedCoverUrl" to linkedCoverUrl
        ))
    }

    suspend fun deleteCommunityPost(postId: String): Result<Map<String, Any>> = safeApi {
        api.deleteCommunityPost(mapOf("postId" to postId))
    }

    suspend fun likeCommunityPost(postId: String): Result<CommunityLikeResult> = safeApi {
        api.likeCommunityPost(mapOf("postId" to postId))
    }

    suspend fun bookmarkCommunityPost(postId: String): Result<CommunityBookmarkResult> = safeApi { api.bookmarkCommunityPost(mapOf("postId" to postId)) }
    suspend fun shareCommunityPost(postId: String): Result<CommunityShareResult> = safeApi { api.shareCommunityPost(mapOf("postId" to postId)) }
    suspend fun reportCommunityContent(targetType: String, targetId: String, reason: String, detail: String? = null): Result<CommunityReportResult> = safeApi {
        api.reportCommunityContent(linkedMapOf<String, Any?>("targetType" to targetType, "targetId" to targetId, "reason" to reason).apply { detail?.takeIf { it.isNotBlank() }?.let { put("detail", it) } })
    }

    suspend fun replyCommunityPost(postId: String, content: String, parentReplyId: String? = null, replyToUserId: String? = null, replyToNickname: String? = null): Result<CommunityReply> = safeApi {
        api.replyCommunityPost(linkedMapOf<String, Any?>("postId" to postId, "content" to content).apply {
            parentReplyId?.takeIf { it.isNotBlank() }?.let { put("parentReplyId", it) }
            replyToUserId?.takeIf { it.isNotBlank() }?.let { put("replyToUserId", it) }
            replyToNickname?.takeIf { it.isNotBlank() }?.let { put("replyToNickname", it) }
        })
    }

    suspend fun deleteCommunityReply(replyId: String): Result<Map<String, Any>> = safeApi {
        api.deleteCommunityReply(mapOf("replyId" to replyId))
    }

    suspend fun updateCommunityReply(replyId: String, content: String): Result<CommunityReply> = safeApi {
        api.updateCommunityReply(mapOf("replyId" to replyId, "content" to content))
    }

    suspend fun likeCommunityReply(replyId: String): Result<CommunityReplyLikeResult> = safeApi {
        api.likeCommunityReply(mapOf("replyId" to replyId))
    }

    suspend fun followCommunityUser(userId: String): Result<CommunityFollowResult> = safeApi {
        api.followCommunityUser(mapOf("userId" to userId))
    }

    suspend fun toggleCommunityGroupJoin(topicId: String): Result<CommunityGroupJoinResult> = safeApi {
        api.toggleCommunityGroupJoin(mapOf("topicId" to topicId))
    }

    suspend fun getCommunityGroupMembers(groupId: String, page: Int = 1, pageSize: Int = 50): Result<PageData<CommunityUserSummary>> = safeApi {
        api.getCommunityGroupMembers(groupId = groupId, pageNum = page, pageSize = pageSize)
    }

    suspend fun getCommunityCreatedContent(): Result<CommunityCreatedContent> = safeApi {
        api.getCommunityCreatedContent()
    }

    suspend fun createCommunityGroup(name: String, description: String, announcement: String = "", coverUrl: String = "", intro: String = "", rules: String = ""): Result<CommunityTopic> =
        safeApi {
            api.createCommunityGroup(linkedMapOf<String, Any?>("name" to name, "description" to description, "announcement" to announcement, "coverUrl" to coverUrl, "intro" to intro, "rules" to rules))
        }.fold(
            onSuccess = { response -> response.group?.let { Result.success(it) } ?: Result.failure(IOException("服务端未返回新圈子")) },
            onFailure = { Result.failure(it) }
        )

    suspend fun updateCommunityGroup(groupId: String, name: String, description: String, coverUrl: String = "", announcement: String = "", intro: String = "", rules: String = ""): Result<CommunityTopic> =
        safeApi {
            api.updateCommunityGroup(linkedMapOf<String, Any?>("groupId" to groupId, "name" to name, "description" to description, "coverUrl" to coverUrl, "announcement" to announcement, "intro" to intro, "rules" to rules))
        }.fold(
            onSuccess = { response -> response.group?.let { Result.success(it) } ?: Result.failure(IOException("服务端未返回更新后的圈子")) },
            onFailure = { Result.failure(it) }
        )

    suspend fun createCommunityTopic(name: String, groupId: String, description: String = ""): Result<CommunityUserTopic> =
        safeApi {
            api.createCommunityTopic(linkedMapOf<String, Any?>("name" to name, "groupId" to groupId, "description" to description))
        }.fold(
            onSuccess = { response -> response.topic?.let { Result.success(it) } ?: Result.failure(IOException("服务端未返回新话题")) },
            onFailure = { Result.failure(it) }
        )

    suspend fun updateCommunityTopic(topicId: String, name: String, groupId: String, description: String = ""): Result<CommunityUserTopic> =
        safeApi {
            api.updateCommunityTopic(linkedMapOf<String, Any?>("topicId" to topicId, "name" to name, "groupId" to groupId, "description" to description))
        }.fold(
            onSuccess = { response -> response.topic?.let { Result.success(it) } ?: Result.failure(IOException("服务端未返回更新后的话题")) },
            onFailure = { Result.failure(it) }
        )

    suspend fun deleteCommunityGroup(groupId: String): Result<Map<String, Any>> = safeApi {
        api.deleteCommunityGroup(mapOf("groupId" to groupId))
    }

    suspend fun deleteCommunityTopic(topicId: String): Result<Map<String, Any>> = safeApi {
        api.deleteCommunityTopic(mapOf("topicId" to topicId))
    }

    suspend fun uploadCommunityImage(bytes: ByteArray, fileName: String, mimeType: String): Result<String> {
        val request = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("image", fileName, request)
        var result = safeApi { imageUploadApi.uploadCommunityImage(part) }.map { it.url }
        if (result.isFailure && isUploadSslFailure(result.exceptionOrNull())) {
            imageUploadConnectionPool.evictAll()
            delay(120L)
            result = safeApi { imageUploadApi.uploadCommunityImage(part) }.map { it.url }
        }
        return if (result.isFailure && isUploadSslFailure(result.exceptionOrNull())) {
            Result.failure(IOException("图片上传连接异常，请重试"))
        } else {
            result
        }
    }

    private fun isUploadSslFailure(error: Throwable?): Boolean {
        var current = error
        repeat(6) {
            val cause = current ?: return false
            if (cause is SSLException) return true
            val message = cause.message.orEmpty().lowercase()
            if ("bad record mac" in message || "ssl library" in message || "ssl protocol" in message) return true
            current = cause.cause
        }
        return false
    }

    suspend fun getDanmakuList(dramaId: String, seriesId: String, page: Int = 1, pageSize: Int = 300): Result<PageData<DanmakuItem>> = safeApi {
        api.getDanmakuList(dramaId = dramaId, seriesId = seriesId, pageNum = page, pageSize = pageSize)
    }

    suspend fun addDanmaku(dramaId: String, seriesId: String, content: String, positionMs: Long): Result<DanmakuItem> {
        val body = linkedMapOf<String, Any?>(
            "dramaId" to dramaId,
            "seriesId" to seriesId,
            "content" to content,
            "positionMs" to positionMs.coerceAtLeast(0L)
        )
        return safeApi { api.addDanmaku(body) }
    }

    suspend fun requestSubtitle(
        dramaId: String,
        seriesId: String,
        dramaName: String,
        seriesName: String
    ): Result<SubtitleRequestResult> {
        val normalizedSeriesId = seriesId.trim()
            .removePrefix("remote://series/")
            .removePrefix("remote://")
        val body = linkedMapOf<String, Any?>(
            "dramaId" to dramaId.trim(),
            "seriesId" to normalizedSeriesId,
            "dramaName" to dramaName.trim(),
            "seriesName" to seriesName.trim()
        )
        return safeApi { api.requestSubtitle(body) }
    }

    suspend fun getUserMessages(page: Int = 1, pageSize: Int = 50, type: String? = null): Result<PageData<UserMessage>> = safeApi {
        api.getUserMessages(pageNum = page, pageSize = pageSize, type = type)
    }

    suspend fun getUserMessageDetail(messageId: String? = null, messageKey: String? = null): Result<UserMessage> = safeApi {
        api.getUserMessageDetail(messageId = messageId, messageKey = messageKey)
    }

    suspend fun getUserMessageUnreadCount(clearCloudAccountOnUnauthorized: Boolean = true): Result<UserMessageUnread> = safeApi(
        clearCloudAccountOnUnauthorized = clearCloudAccountOnUnauthorized
    ) {
        api.getUserMessageUnreadCount()
    }

    suspend fun getCertificationQuestions(): Result<CertificationPayload> = safeApi {
        api.getCertificationQuestions()
    }

    suspend fun submitCertificationAnswers(answers: Map<String, String>): Result<CertificationSubmitResult> = safeApi {
        api.submitCertificationAnswers(mapOf("answers" to answers))
    }

    suspend fun submitBanAppeal(account: String, userId: String, reason: String): Result<Map<String, Any>> = safeApi {
        api.submitBanAppeal(mapOf("account" to account, "userId" to userId, "reason" to reason))
    }

    suspend fun markUserMessagesRead(messageId: String? = null, all: Boolean = false): Result<UserMessageUnread> {
        val body = linkedMapOf<String, Any?>("all" to all)
        if (!messageId.isNullOrBlank()) body["messageId"] = messageId
        return safeApi { api.markUserMessagesRead(body) }
    }

    private fun parseDramaSeriesPage(data: JsonElement): PageData<DramaSeries> {
        val listType = TypeToken.getParameterized(List::class.java, DramaSeries::class.java).type

        if (data.isJsonArray) {
            val rows: List<DramaSeries> = gson.fromJson(data, listType) ?: emptyList()
            return PageData(total = rows.size.toLong(), rows = rows)
        }

        if (data.isJsonObject) {
            val obj = data.asJsonObject
            val rowsElement = listOf("rows", "list", "records", "data", "dramaSeriesList", "seriesList")
                .asSequence()
                .mapNotNull { key -> obj.get(key) }
                .firstOrNull { it.isJsonArray }

            val rows: List<DramaSeries> = if (rowsElement != null) {
                gson.fromJson(rowsElement, listType) ?: emptyList()
            } else {
                emptyList()
            }

            val total = listOf("total", "totalCount", "count")
                .asSequence()
                .mapNotNull { key -> obj.get(key) }
                .firstOrNull { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
                ?.asLong
                ?: rows.size.toLong()

            return PageData(total = total, rows = rows)
        }

        return PageData(total = 0, rows = emptyList())
    }


    private fun parseSeriesClassGroups(payload: JsonElement?, type: String): List<SeriesClassGroup> {
        val rows = jsonArrayItems(payload)
        if (rows.isEmpty()) return emptyList()

        val hasGroupedRows = rows.any { row ->
            // 漫画上游 /api/class/queryList 会返回扁平的 classId/className/type=1；
            // 不能只因为存在 className 就把它当成“分组行”，否则标签列表会变成空。
            firstJsonArray(row, "labelInfoList", "labelList", "labels", "children", "items", "list") != null
        }

        val rawGroups = if (!hasGroupedRows) {
            val fallbackClassId = when (type.lowercase()) {
                "book" -> "book-category"
                "comic" -> "comic-category"
                else -> "drama-category"
            }
            val fallbackClassName = "题材"
            val labels = rows.mapNotNull { parseSeriesClassLabel(it, fallbackClassId, fallbackClassName, type) }
            if (labels.isEmpty()) emptyList() else listOf(SeriesClassGroup(fallbackClassId, fallbackClassName, labels))
        } else {
            rows.mapNotNull { row ->
                val classId = firstNonBlankString(row, "classId", "classid", "classesid", "categoryId", "id", "groupId", "subjectId")
                val className = firstNonBlankString(row, "className", "classesname", "classesName", "name", "title", "groupName", "subjectClass").ifBlank { classId }
                val labelsArray = firstJsonArray(row, "labelInfoList", "labelList", "labels", "children", "items", "list")
                val labels = labelsArray?.mapNotNull { el ->
                    el.asJsonObjectOrNull()?.let { parseSeriesClassLabel(it, classId, className, type) }
                }.orEmpty()
                if (classId.isBlank() && className.isBlank() && labels.isEmpty()) null
                else SeriesClassGroup(
                    classId = classId.ifBlank { className },
                    className = className.ifBlank { classId.ifBlank { "分类" } },
                    labelInfoList = labels
                )
            }
        }

        return rawGroups.mapNotNull { group ->
            val labels = group.labelInfoList
                .mapNotNull { label ->
                    val id = label.labelId.trim()
                    val name = label.labelName.trim()
                    if (id.isBlank() && name.isBlank()) null else label.copy(
                        labelId = id.ifBlank { name },
                        labelName = name.ifBlank { id },
                        classId = label.classId ?: group.classId,
                        className = label.className ?: group.className
                    )
                }
                .distinctBy { it.labelId.ifBlank { it.labelName } }
                .sortedWith(compareBy<SeriesClassLabel> { it.orderNum }.thenBy { it.labelName })
            val className = group.className.trim().ifBlank { group.classId.trim() }
            if (className.isBlank() && labels.isEmpty()) null else group.copy(
                className = className,
                labelInfoList = labels
            )
        }
    }

    private fun parseSeriesClassLabel(obj: com.google.gson.JsonObject, fallbackClassId: String, fallbackClassName: String, contentType: String): SeriesClassLabel? {
        val id = firstNonBlankString(obj, "labelId", "labelid", "categoryId", "categoryid", "classId", "classid", "classesid", "id", "subjectId", "subjectid")
        val name = firstNonBlankString(obj, "labelName", "labelname", "subjectName", "subjectname", "name", "classesname", "classesName", "className", "subjectClass", "title")
        if (id.isBlank() && name.isBlank()) return null
        val order = firstInt(obj, "orderNum", "sortNum", "sort", "order")
        val explicitFilterType = firstNonBlankString(obj, "filterType", "matchType", "kind")
        val inferredFilterType = when {
            explicitFilterType.isNotBlank() -> explicitFilterType
            contentType.equals("comic", ignoreCase = true) && firstNonBlankString(obj, "subjectId", "subjectid").isNotBlank() -> "subject"
            contentType.equals("comic", ignoreCase = true) && firstNonBlankString(obj, "labelId", "labelid").isBlank() && firstNonBlankString(obj, "classId", "classid", "classesid").isNotBlank() -> "class"
            contentType.equals("book", ignoreCase = true) -> "category"
            else -> "label"
        }
        val rawRealId = id.ifBlank { name }
        val realId = rawRealId.removePrefix("class:").removePrefix("label:").removePrefix("subject:")
        val realName = name.ifBlank { realId }
        return SeriesClassLabel(
            labelId = when (inferredFilterType) { "class" -> "class:$realId"; "subject" -> "subject:$realId"; else -> realId },
            labelName = realName,
            classId = if (inferredFilterType == "class") realId else firstNonBlankString(obj, "parentClassId", "groupId", "subjectClassId").ifBlank { fallbackClassId },
            className = if (inferredFilterType == "class") realName else firstNonBlankString(obj, "parentClassName", "groupName", "subjectClass").ifBlank { fallbackClassName },
            filterType = inferredFilterType.ifBlank { null },
            orderNum = order
        )
    }

    private fun jsonArrayItems(payload: JsonElement?): List<com.google.gson.JsonObject> {
        val array = extractJsonArray(payload) ?: return emptyList()
        return array.mapNotNull { it.asJsonObjectOrNull() }
    }

    private fun extractJsonArray(payload: JsonElement?): com.google.gson.JsonArray? {
        if (payload == null || payload.isJsonNull) return null
        if (payload.isJsonArray) return payload.asJsonArray
        val obj = payload.asJsonObjectOrNull() ?: return null
        for (key in listOf("data", "rows", "list", "items", "labels", "labelInfoList", "children")) {
            val value = obj.get(key) ?: continue
            if (value.isJsonArray) return value.asJsonArray
            if (value.isJsonObject) {
                val nested = extractJsonArray(value)
                if (nested != null) return nested
            }
        }
        return null
    }

    private fun firstJsonArray(obj: com.google.gson.JsonObject, vararg keys: String): com.google.gson.JsonArray? {
        for (key in keys) {
            val value = obj.get(key) ?: continue
            if (value.isJsonArray) return value.asJsonArray
            if (value.isJsonObject) {
                val nested = extractJsonArray(value)
                if (nested != null) return nested
            }
        }
        return null
    }

    private fun JsonElement.asJsonObjectOrNull(): com.google.gson.JsonObject? {
        return if (!isJsonNull && isJsonObject) asJsonObject else null
    }

    private fun firstInt(obj: com.google.gson.JsonObject, vararg keys: String): Int {
        for (key in keys) {
            val value = obj.get(key) ?: continue
            if (value.isJsonPrimitive) {
                runCatching { value.asInt }.getOrNull()?.let { return it }
                runCatching { value.asString.toIntOrNull() }.getOrNull()?.let { return it }
            }
        }
        return 0
    }

    // ============ 辅助 ============


    private suspend fun <T> retryDetailApi(label: String, call: suspend () -> Result<T>): Result<T> {
        // 详情接口由服务端负责上游重试与旧缓存兜底。客户端再次完整重试会把一次慢请求
        // 放大为两次 30~45 秒请求，页面看起来就像永远加载。这里改为单次有界请求。
        return try {
            val result = withTimeout(32_000L) { call() }
            if (result.isFailure && isTimeoutException(result.exceptionOrNull())) {
                Result.failure(Exception("${label}加载超时，请稍后重试"))
            } else {
                result
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            if (isTimeoutException(e)) Result.failure(Exception("${label}加载超时，请稍后重试"))
            else Result.failure(e)
        }
    }

    private fun isTimeoutException(error: Throwable?): Boolean {
        var current = error
        repeat(5) {
            if (current == null) return false
            val name = current!!::class.java.name.lowercase()
            val message = current!!.message.orEmpty().lowercase()
            if ("timeout" in name || "timeout" in message || "timed out" in message || "超时" in message) return true
            current = current!!.cause
        }
        return false
    }

    private suspend fun <T> safePaymentApi(call: suspend () -> ApiResponse<T>): Result<T> =
        try {
            // Payment polling is user-visible and must not inherit the general 30-second API timeout.
            withTimeout(10_000) { safeApi(call = call) }
        } catch (_: TimeoutCancellationException) {
            Result.failure(IOException("支付服务响应超时，请稍后重试"))
        }

    private suspend fun <T> safeApi(
        clearCloudAccountOnUnauthorized: Boolean = true,
        call: suspend () -> ApiResponse<T>
    ): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                val response = call()
                if (clearCloudAccountOnUnauthorized && isCloudLoginExpiredResponse(response.code, response.msg, response.data)) {
                    CloudAccountStore.clear()
                    Result.failure(CloudLoginExpiredException())
                } else if (response.code == 200 && response.data != null) {
                    Result.success(response.data)
                } else {
                    val gate = resourcePasswordRequiredException(response.code, response.msg, response.data)
                    if (gate != null) {
                        Result.failure(gate)
                    } else {
                        Result.failure(Exception(response.msg ?: "请求失败"))
                    }
                }
            } catch (e: HttpException) {
                Result.failure(
                    parseSubtitleRequestServerError(e)
                        ?: parseCloudLoginExpiredException(e, clearCloudAccountOnUnauthorized)
                        ?: parseResourcePasswordRequiredException(e)
                        ?: e
                )
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(e)
            }
        }

    /**
     * Older production brokers returned a plain-text HTTP 500 for the request
     * endpoint before the JSON error envelope was deployed. Keep that legacy
     * response user-friendly and, importantly, do not treat it as a login
     * expiry. The server-side route remains the real fix; this is only a safe
     * compatibility fallback while mixed deployments are being rolled out.
     */
    private fun parseSubtitleRequestServerError(error: HttpException): Exception? {
        val response = error.response() ?: return null
        if (response.raw().request.url.encodedPath != "/api/subtitle/request") return null
        if (error.code() < 500) return null
        val raw = runCatching { response.errorBody()?.string().orEmpty() }.getOrDefault("").trim()
        val bodyMessage = runCatching {
            (gson.fromJson(raw, Map::class.java)["msg"] as? String)?.takeIf { it.isNotBlank() }
        }.getOrNull()
        val message = bodyMessage ?: "字幕服务暂时不可用，请稍后重试"
        return Exception(message)
    }

    private fun isCloudLoginExpiredResponse(code: Int, message: String?, data: Any?): Boolean {
        if (code != 401) return false
        val msg = message.orEmpty()
        if (msg.contains("客户端登录已失效")) return false
        if (hasLoginExpiredFlag(data)) return true
        return msg.contains("请先登录") ||
            msg.contains("登录已失效") ||
            msg.contains("登录状态已失效") ||
            msg.contains("账号登录状态异常") ||
            msg.contains("重新登录")
    }

    private fun hasLoginExpiredFlag(data: Any?): Boolean {
        return when (data) {
            is Map<*, *> -> listOf("needLogin", "clearUserToken", "userSessionInvalid").any { key -> isTruthy(data[key]) }
            is JsonElement -> {
                if (!data.isJsonObject) return false
                val obj = data.asJsonObject
                listOf("needLogin", "clearUserToken", "userSessionInvalid").any { key ->
                    obj.get(key)?.let { element ->
                        when {
                            element.isJsonPrimitive && element.asJsonPrimitive.isBoolean -> element.asBoolean
                            element.isJsonPrimitive && element.asJsonPrimitive.isNumber -> runCatching { element.asInt != 0 }.getOrDefault(false)
                            element.isJsonPrimitive -> isTruthy(element.asString)
                            else -> false
                        }
                    } ?: false
                }
            }
            else -> false
        }
    }

    private fun isTruthy(value: Any?): Boolean {
        return when (value) {
            is Boolean -> value
            is Number -> value.toInt() != 0
            is String -> value.equals("true", ignoreCase = true) || value == "1" || value.equals("yes", ignoreCase = true)
            else -> false
        }
    }

    private fun parseCloudLoginExpiredException(
        error: HttpException,
        clearCloudAccountOnUnauthorized: Boolean = true
    ): CloudLoginExpiredException? {
        if (error.code() != 401) return null
        if (!clearCloudAccountOnUnauthorized) return null
        val raw = runCatching { error.response()?.errorBody()?.string().orEmpty() }.getOrDefault("")
        val expired = if (raw.isBlank()) {
            true
        } else {
            runCatching {
                val root = JsonParser.parseString(raw)
                if (!root.isJsonObject) return@runCatching true
                val obj = root.asJsonObject
                val code = obj.get("code")?.takeIf { it.isJsonPrimitive }?.let { element ->
                    runCatching { element.asInt }.getOrDefault(error.code())
                } ?: error.code()
                val msg = obj.get("msg")?.takeIf { it.isJsonPrimitive }?.asString
                val data = obj.get("data")
                isCloudLoginExpiredResponse(code, msg, data)
            }.getOrDefault(true)
        }
        if (!expired) return null
        CloudAccountStore.clear()
        return CloudLoginExpiredException()
    }

    private fun resourcePasswordRequiredException(code: Int, message: String?, data: Any?): ResourcePasswordRequiredException? {
        if (code != 460) return null
        val config = when (data) {
            is ResourcePasswordConfig -> data
            else -> null
        } ?: return ResourcePasswordRequiredException(ResourcePasswordConfig(enabled = true), message.orEmpty())
        return ResourcePasswordRequiredException(config, message.orEmpty())
    }

    private fun parseResourcePasswordRequiredException(error: HttpException): ResourcePasswordRequiredException? {
        if (error.code() != 423 && error.code() != 460) return null
        val raw = runCatching { error.response()?.errorBody()?.string().orEmpty() }.getOrDefault("")
        if (raw.isBlank()) return ResourcePasswordRequiredException(ResourcePasswordConfig(enabled = true), "")
        return runCatching {
            val root = JsonParser.parseString(raw).asJsonObject
            val code = root.get("code")?.asInt ?: 0
            if (code != 460 && error.code() != 423) return@runCatching null
            val msg = root.get("msg")?.asString?.takeIf { it.isNotBlank() } ?: ""
            val resourcePasswordJson = root.getAsJsonObject("data")?.get("resourcePassword")
            val config = if (resourcePasswordJson != null && resourcePasswordJson.isJsonObject) {
                gson.fromJson(resourcePasswordJson, ResourcePasswordConfig::class.java)
            } else {
                ResourcePasswordConfig(enabled = true)
            }
            ResourcePasswordRequiredException(config.copy(enabled = true), msg)
        }.getOrNull() ?: ResourcePasswordRequiredException(ResourcePasswordConfig(enabled = true), "")
    }
}
