package com.miaowufm.player.data.model

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName
import com.google.gson.JsonElement

/** 通用 API 响应包装 */
data class ApiResponse<T>(
    @SerializedName("code") val code: Int,
    @SerializedName("msg") val msg: String?,
    @SerializedName("data") val data: T?
)

/** 后端 health 状态。安装引导未完成时，后端会返回 installationRequired=true。 */
data class BackendHealthData(
    @SerializedName("ok") val ok: Boolean = false,
    @SerializedName("installationRequired") val installationRequired: Boolean = false,
    @SerializedName("installUrl") val installUrl: String? = null,
    @SerializedName("databaseReady") val databaseReady: Boolean = false,
    @SerializedName("runtimeConfigInDb") val runtimeConfigInDb: Boolean = false,
    @SerializedName("envMode") val envMode: String? = null,
    @SerializedName("databaseDriver") val databaseDriver: String? = null,
    @SerializedName("message") val message: String? = null
)

/** 分页数据 */
data class PageData<T>(
    @SerializedName("total") val total: Long = 0,
    @SerializedName("rows") val rows: List<T> = emptyList()
)

/** 广播剧分类条目：服务端后台可维护 classId / classesname。 */
data class DramaClassItem(
    @SerializedName(value = "classId", alternate = ["classid", "id", "subjectId"]) val classId: String = "",
    @SerializedName(value = "classesname", alternate = ["classesName", "className", "name", "title"]) val classesname: String = ""
)


/** 剧集页三类内容的标签分组。type 可为 drama / book / comic。 */
data class SeriesClassGroup(
    @SerializedName(value = "classId", alternate = ["classid", "classesid", "categoryId", "id", "groupId"]) val classId: String = "",
    @SerializedName(value = "className", alternate = ["classesname", "classesName", "name", "title", "groupName", "subjectClass"]) val className: String = "",
    @SerializedName(value = "labelInfoList", alternate = ["labelList", "labels", "children", "items", "list"]) val labelInfoList: List<SeriesClassLabel> = emptyList()
)

data class SeriesClassLabel(
    // 同一个 Gson 类型内，每个 JSON 名称只能归属一个字段。旧写法把 categoryId/classId
    // 同时分配给 labelId 和 classId，创建 TypeAdapter 时会直接抛异常。
    @SerializedName(value = "labelId", alternate = ["categoryId", "id", "subjectId"]) val labelId: String = "",
    @SerializedName(value = "labelName", alternate = ["subjectName", "subjectname", "name", "title", "subjectClass"]) val labelName: String = "",
    @SerializedName(value = "classId", alternate = ["classid", "classesid", "groupId"]) val classId: String? = null,
    @SerializedName(value = "className", alternate = ["classesname", "classesName", "groupName"]) val className: String? = null,
    /**
     * 筛选类型：label 表示通过 labelIds 匹配，class 表示通过 classId 匹配，subject 表示通过 subjectId 匹配，category 表示小说 categoryId。
     * 该字段只影响请求参数，不改变 UI 展示。
     */
    @SerializedName(value = "filterType", alternate = ["matchType", "kind"]) val filterType: String? = null,
    @SerializedName(value = "orderNum", alternate = ["sortNum", "sort", "order"]) val orderNum: Int = 0
)


internal fun firstLoadableDisplayMediaUrl(vararg values: String?): String? {
    return values.firstNotNullOfOrNull { raw ->
        val value = raw?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: return@firstNotNullOfOrNull null
        if (value.matches(Regex("^\\d+$"))) return@firstNotNullOfOrNull null
        when {
            value.startsWith("http://", ignoreCase = true) ||
                value.startsWith("https://", ignoreCase = true) ||
                value.startsWith("//") ||
                value.startsWith("content://", ignoreCase = true) ||
                value.startsWith("file://", ignoreCase = true) ||
                value.startsWith("data:image", ignoreCase = true) -> value
            value.startsWith("/") -> value
            value.contains('.') && value.contains('/') -> value
            looksLikeInlineBase64Image(value) -> "data:image/jpeg;base64,$value"
            else -> null
        }
    }
}

private fun looksLikeInlineBase64Image(value: String): Boolean {
    val clean = value.replace("\n", "").replace("\r", "").trim()
    if (clean.length < 120 || clean.length % 4 != 0) return false
    return clean.all { it.isLetterOrDigit() || it == '+' || it == '/' || it == '=' }
}

/** 剧目列表项 */
data class DramaItem(
    @SerializedName(value = "dramaId", alternate = ["comicId", "id", "drama_id"]) val dramaId: String,
    @SerializedName(value = "name", alternate = ["comicName", "title"]) val name: String = "",
    @SerializedName(value = "dramaType", alternate = ["type"]) val dramaType: Int? = null,
    @SerializedName(value = "contentType", alternate = ["content_type", "channel", "homeChannel", "resourceType", "mediaType"])
    val contentType: String? = null,
    @SerializedName(value = "synopsis", alternate = ["comicDesc", "desc", "description"]) val synopsis: String? = null,
    @SerializedName("coverImgUrl") val coverImgUrl: String? = null,
    @SerializedName("cover") val cover: String? = null,
    @SerializedName("coverUrl") val coverUrl: String? = null,
    @SerializedName("coverImg") val coverImg: String? = null,
    @SerializedName("coverImgName") val coverImgName: String? = null,
    @SerializedName("coverImageUrl") val coverImageUrl: String? = null,
    @SerializedName("imageUrl") val imageUrl: String? = null,
    @SerializedName("imgUrl") val imgUrl: String? = null,
    @SerializedName("picUrl") val picUrl: String? = null,
    @SerializedName("posterImage") val posterImage: String? = null,
    @SerializedName("posterUrl") val posterUrl: String? = null,
    @SerializedName("backgroundImgUrl") val backgroundImgUrl: String? = null,
    @SerializedName("backgroundImageUrl") val backgroundImageUrl: String? = null,
    @SerializedName("bannerImgUrl") val bannerImgUrl: String? = null,
    @SerializedName("verticalCoverImgUrl") val verticalCoverImgUrl: String? = null,
    @SerializedName("horizontalCoverImgUrl") val horizontalCoverImgUrl: String? = null,
    @SerializedName("comicsCover") val comicsCover: String? = null,
    @SerializedName("comicPic") val comicPic: String? = null,
    @SerializedName("comicsCoverBase64") val comicsCoverBase64: String? = null,
    @SerializedName("coverImgOssId") val coverImgOssId: String? = null,
    @SerializedName(value = "authorName", alternate = ["author", "writer"]) val authorName: String? = null,
    @SerializedName("stateFlag") val stateFlag: String? = null,
    @SerializedName("dramaSeriesTotal") val dramaSeriesTotal: Int = 0,
    @SerializedName("playNum") val playNum: Long = 0,
    @SerializedName("listenPermission") val listenPermission: Int = 0,
    @SerializedName("price") val price: String? = null,
    @SerializedName("dramaLabelNameList") val dramaLabelNameList: List<String>? = null,
    @SerializedName("isRelease") val isRelease: Int = 0,
    @SerializedName("collectNum") val collectNum: Long = 0
) {
    val displayCoverUrl: String?
        get() = firstLoadableDisplayMediaUrl(
            coverImgUrl,
            cover,
            coverUrl,
            coverImg,
            coverImgName,
            coverImageUrl,
            imageUrl,
            imgUrl,
            picUrl,
            posterImage,
            posterUrl,
            verticalCoverImgUrl,
            horizontalCoverImgUrl,
            comicsCover,
            comicPic
        )
}

/** 剧目详情（含系列集列表） */
data class DramaDetail(
    @SerializedName(value = "dramaId", alternate = ["comicId", "id", "drama_id"]) val dramaId: String,
    @SerializedName(value = "name", alternate = ["comicName", "title"]) val name: String = "",
    @SerializedName(value = "dramaType", alternate = ["type"]) val dramaType: Int? = null,
    @SerializedName(value = "synopsis", alternate = ["comicDesc", "desc", "description"]) val synopsis: String? = null,
    @SerializedName("coverImgUrl") val coverImgUrl: String? = null,
    @SerializedName("cover") val cover: String? = null,
    @SerializedName("coverUrl") val coverUrl: String? = null,
    @SerializedName("coverImg") val coverImg: String? = null,
    @SerializedName("coverImgName") val coverImgName: String? = null,
    @SerializedName("coverImageUrl") val coverImageUrl: String? = null,
    @SerializedName("imageUrl") val imageUrl: String? = null,
    @SerializedName("imgUrl") val imgUrl: String? = null,
    @SerializedName("picUrl") val picUrl: String? = null,
    @SerializedName("posterImage") val posterImage: String? = null,
    @SerializedName("posterUrl") val posterUrl: String? = null,
    @SerializedName("backgroundImgUrl") val backgroundImgUrl: String? = null,
    @SerializedName("backgroundImageUrl") val backgroundImageUrl: String? = null,
    @SerializedName("bannerImgUrl") val bannerImgUrl: String? = null,
    @SerializedName("verticalCoverImgUrl") val verticalCoverImgUrl: String? = null,
    @SerializedName("horizontalCoverImgUrl") val horizontalCoverImgUrl: String? = null,
    @SerializedName("comicsCover") val comicsCover: String? = null,
    @SerializedName("comicPic") val comicPic: String? = null,
    @SerializedName("comicsCoverBase64") val comicsCoverBase64: String? = null,
    @SerializedName("coverImgOssId") val coverImgOssId: String? = null,
    @SerializedName(value = "authorName", alternate = ["author", "writer"]) val authorName: String? = null,
    @SerializedName("stateFlag") val stateFlag: String? = null,
    @SerializedName("dramaSeriesTotal") val dramaSeriesTotal: Int = 0,
    @SerializedName("dramaSeriesList") val dramaSeriesList: List<DramaSeries>? = null,
    @SerializedName("dramaLabelNameList") val dramaLabelNameList: List<String>? = null,
    @SerializedName("listenPermission") val listenPermission: Int = 0,
    @SerializedName("price") val price: String? = null,
    @SerializedName("playNum") val playNum: Long = 0,
    @SerializedName("collectNum") val collectNum: Long = 0,
    @SerializedName("isRelease") val isRelease: Int = 0,
    @SerializedName("avatar") val avatar: String? = null,
    @SerializedName("bulletScreenNum") val bulletScreenNum: Any? = null,
    @SerializedName("buyNum") val buyNum: Long? = null,
    @SerializedName("classId") val classId: String? = null,
    @SerializedName("className") val className: Any? = null,
    @SerializedName("correctName") val correctName: Any? = null,
    @SerializedName("coverLabelList") val coverLabelList: List<String>? = null,
    @SerializedName("coverLabelNameList") val coverLabelNameList: List<Map<String, Any?>>? = null,
    @SerializedName("createTime") val createTime: String? = null,
    @SerializedName("dataIndex") val dataIndex: Long? = null,
    @SerializedName("daySoarNum") val daySoarNum: Long? = null,
    @SerializedName("dramaLabelList") val dramaLabelList: List<String>? = null,
    @SerializedName("dramaLikeNum") val dramaLikeNum: Long? = null,
    @SerializedName("firstLetter") val firstLetter: String? = null,
    @SerializedName("flag") val flag: Boolean? = null,
    @SerializedName("index") val index: Any? = null,
    @SerializedName("isCache") val isCache: Boolean? = null,
    @SerializedName("isHot") val isHot: Long? = null,
    @SerializedName("isLink") val isLink: Boolean? = null,
    @SerializedName("isNewDrama") val isNewDrama: Boolean? = null,
    @SerializedName("isSubtitleFile") val isSubtitleFile: Long? = null,
    @SerializedName("lastUpdate") val lastUpdate: String? = null,
    @SerializedName("memberId") val memberId: String? = null,
    @SerializedName("memberName") val memberName: Any? = null,
    @SerializedName("monthCollectNum") val monthCollectNum: Long? = null,
    @SerializedName("monthPopularityNum") val monthPopularityNum: Long? = null,
    @SerializedName("monthSearchNum") val monthSearchNum: Long? = null,
    @SerializedName("monthSoarNum") val monthSoarNum: Long? = null,
    @SerializedName("onlineNum") val onlineNum: Long? = null,
    @SerializedName("popularityNum") val popularityNum: Long? = null,
    @SerializedName("rankInfo") val rankInfo: List<Map<String, Any?>>? = null,
    @SerializedName("realityReleaseUser") val realityReleaseUser: String? = null,
    @SerializedName("releaseTime") val releaseTime: String? = null,
    @SerializedName("searchNum") val searchNum: Long? = null,
    @SerializedName("seriesLastUpdate") val seriesLastUpdate: String? = null,
    @SerializedName("sevendayPlayNum") val sevendayPlayNum: Long? = null,
    @SerializedName("state") val state: Long? = null,
    @SerializedName("subscribeNum") val subscribeNum: Long? = null,
    @SerializedName("textFlag") val textFlag: Any? = null,
    @SerializedName("thirtydayPlayNum") val thirtydayPlayNum: Long? = null,
    @SerializedName("thisWeekPlayNum") val thisWeekPlayNum: Long? = null,
    @SerializedName("todayCollectNum") val todayCollectNum: Long? = null,
    @SerializedName("todayPlayNum") val todayPlayNum: Long? = null,
    @SerializedName("todayPopularityNum") val todayPopularityNum: Long? = null,
    @SerializedName("todaySearchNum") val todaySearchNum: Long? = null,
    @SerializedName("updateTime") val updateTime: String? = null,
    @SerializedName("weekCollectNum") val weekCollectNum: Long? = null,
    @SerializedName("weekPopularityNum") val weekPopularityNum: Long? = null,
    @SerializedName("weekSearchNum") val weekSearchNum: Long? = null,
    @SerializedName("weekSoarNum") val weekSoarNum: Long? = null) {
    val displayCoverUrl: String?
        get() = firstLoadableDisplayMediaUrl(
            coverImgUrl,
            cover,
            coverUrl,
            coverImg,
            coverImgName,
            coverImageUrl,
            imageUrl,
            imgUrl,
            picUrl,
            posterImage,
            posterUrl,
            verticalCoverImgUrl,
            horizontalCoverImgUrl,
            comicsCover,
            comicPic
        )
}

/** 系列集 */
data class DramaSeries(
    @SerializedName("dramaSeriesId") val dramaSeriesId: String,
    @SerializedName("name") val name: String = "",
    @SerializedName("orderNum") val orderNum: Int = 0,
    @SerializedName("isRelease") val isRelease: Int = 0,
    @SerializedName(value = "url", alternate = ["audioUrl", "playUrl", "fileUrl", "filePath", "mediaUrl", "sourceUrl", "src"]) val url: String? = null,
    @SerializedName(value = "spareUrl", alternate = ["backupUrl", "fallbackUrl", "spare_url", "backup_url", "mirrorUrl", "backupAudioUrl", "backupPlayableUrl"]) val spareUrl: String? = null,
    @SerializedName(value = "m3u8", alternate = ["m3u8Url", "m3u8_url", "hlsUrl", "hls_url"]) val m3u8: String? = null,
    @SerializedName(
        value = "subtitleFileUrl",
        alternate = [
            "subtitleUrl", "subtitle", "subtitleFile", "subtitlePath", "subtitleFilePath",
            "captionUrl", "captionsUrl", "srtUrl", "vttUrl", "lrc", "lrcUrl",
            "lyricUrl", "lyricsUrl", "subtitle_file_url", "subtitle_file_path"
        ]
    )
    val subtitleFileUrl: String? = null,
    @SerializedName(value = "dramaId", alternate = ["comicId", "bookId"]) val dramaId: String? = null,
    @SerializedName(value = "resourceId", alternate = ["resId", "resource_id"]) val resourceId: String? = null,
    @SerializedName(value = "originalName", alternate = ["originName", "rawName"]) val originalName: String? = null,
    @SerializedName(value = "fileName", alternate = ["filename", "file_name"]) val fileName: String? = null,
    @SerializedName(value = "coverImgUrl", alternate = ["coverImg", "coverImageUrl", "imageUrl"]) val coverImgUrl: String? = null,
    @SerializedName("coverUrl") val coverUrl: String? = null,
    @SerializedName("cover") val cover: String? = null,
    @SerializedName("imgUrl") val imgUrl: String? = null,
    @SerializedName("picUrl") val picUrl: String? = null,
    @SerializedName("isAllowPlay") val isAllowPlay: Boolean = false,
    @SerializedName("listenPermission") val listenPermission: Int = 0,
    @SerializedName("isM3u8") val isM3u8: Int = 0,
    @SerializedName("buyNum") val buyNum: Long? = null,
    @SerializedName("dramaInfoVo") val dramaInfoVo: Any? = null,
    @SerializedName("dramaSeriesImgVos") val dramaSeriesImgVos: List<Any?>? = null,
    @SerializedName("duration") val duration: Any? = null,
    @SerializedName("fileList") val fileList: Any? = null,
    @SerializedName("fileSize") val fileSize: Any? = null,
    @SerializedName("isLast") val isLast: Long? = null,
    @SerializedName("price") val price: String? = null,
    @SerializedName("synopsis") val synopsis: Any? = null) {
    val playableUrl: String?
        get() = firstPlayableMediaUrl(url, spareUrl, m3u8)

    val backupPlayableUrl: String?
        get() = firstPlayableMediaUrl(spareUrl)

    val displayCoverUrl: String?
        get() = firstLoadableDisplayMediaUrl(coverImgUrl, coverUrl, cover, imgUrl, picUrl)
}

/** 系列集详情（含音频URL） */
@Keep
data class DramaSeriesDetail(
    @SerializedName("dramaSeriesId") val dramaSeriesId: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("orderNum") val orderNum: Int = 0,
    @SerializedName(value = "url", alternate = ["audioUrl", "playUrl", "fileUrl", "filePath", "mediaUrl", "sourceUrl", "src"]) val url: String? = null,
    @SerializedName(value = "spareUrl", alternate = ["backupUrl", "fallbackUrl", "spare_url", "backup_url", "mirrorUrl"]) val spareUrl: String? = null,
    @SerializedName("originalName") val originalName: String? = null,
    @SerializedName(
        value = "subtitleFileUrl",
        alternate = [
            "subtitleUrl", "subtitle", "subtitleFile", "subtitlePath", "subtitleFilePath",
            "captionUrl", "captionsUrl", "srtUrl", "vttUrl", "lrc", "lrcUrl",
            "lyricUrl", "lyricsUrl", "subtitle_file_url", "subtitle_file_path"
        ]
    )
    val subtitleFileUrl: String? = null,
    @SerializedName(value = "dramaSeriesImgVos", alternate = ["imgList", "imageList", "images", "pages", "picList"])
    val dramaSeriesImgVos: List<ComicImage>? = null,
    @SerializedName(value = "coverImgUrl", alternate = ["coverUrl", "cover", "imgUrl", "picUrl"]) val coverImgUrl: String? = null,
    @SerializedName(value = "m3u8", alternate = ["m3u8Url", "m3u8_url", "hlsUrl", "hls_url"]) val m3u8: String? = null,
    @SerializedName("dramaId") val dramaId: String? = null,
    @SerializedName("isRelease") val isRelease: Int = 0,
    @SerializedName("buyNum") val buyNum: Long? = null,
    @SerializedName("dramaInfoVo") val dramaInfoVo: Map<String, Any?>? = null,
    @SerializedName("duration") val duration: Any? = null,
    @SerializedName("fileList") val fileList: Any? = null,
    @SerializedName("fileName") val fileName: String? = null,
    @SerializedName("fileSize") val fileSize: Any? = null,
    @SerializedName("isAllowPlay") val isAllowPlay: Boolean? = null,
    @SerializedName("isLast") val isLast: Long? = null,
    @SerializedName("isM3u8") val isM3u8: Long? = null,
    @SerializedName("listenPermission") val listenPermission: Long? = null,
    @SerializedName("price") val price: String? = null,
    @SerializedName("resourceId") val resourceId: String? = null,
    @SerializedName("synopsis") val synopsis: Any? = null) {
    val playableUrl: String?
        get() = firstPlayableMediaUrl(url, spareUrl, m3u8)

    val backupPlayableUrl: String?
        get() = firstPlayableMediaUrl(spareUrl)
}

fun firstPlayableMediaUrl(vararg values: String?): String? {
    return values.asSequence()
        .mapNotNull { it?.trim() }
        .firstOrNull { value ->
            value.isNotBlank() &&
                !value.equals("null", ignoreCase = true) &&
                !value.startsWith("remote://", ignoreCase = true)
        }
}

/** 用户信息 */
data class MemberInfo(
    @SerializedName("userName") val userName: String?,
    @SerializedName("memberId") val memberId: String?,
    @SerializedName("avatar") val avatar: String?,
    @SerializedName("phonenumber") val phonenumber: String?,
    @SerializedName("validTime") val validTime: String?,
    @SerializedName("tempValidTime") val tempValidTime: String?,
    @SerializedName("svipValidTime") val svipValidTime: String?,
    @SerializedName("bambooBeanBalance") val bambooBeanBalance: String?,
    @SerializedName("integralAmount") val integralAmount: String?,
    @SerializedName("vipRechargeTotal") val vipRechargeTotal: Int = 0,
    @SerializedName("isForeverVip") val isForeverVip: Int = 0
)

/** 首页栏目：严格按上游 column 栏目结构解析。 */
data class IndexColumn(
    @SerializedName("columnId") val columnId: String?,
    @SerializedName("title") val title: String?,
    @SerializedName("type") val type: Int = 0,
    @SerializedName("param") val param: String? = null,
    @SerializedName("icon") val icon: String? = null,
    @SerializedName("iconOssId") val iconOssId: String? = null,
    @SerializedName("orderNum") val orderNum: Int = 0,
    @SerializedName(value = "data", alternate = ["dramaData", "comicData"]) val data: List<DramaItem>? = null,
    @SerializedName("bookData") val bookData: List<BookItem>? = null,
    @SerializedName("dataType") val dataType: Int = 0,
    @SerializedName(value = "miniText", alternate = ["subtitle", "desc", "description"]) val miniText: String? = null,
    @SerializedName(value = "layout", alternate = ["style", "displayStyle", "display", "viewType", "mode"]) val layout: String? = null,
    @SerializedName("layoutName") val layoutName: String? = null,
    @SerializedName(value = "channel", alternate = ["homeChannel", "contentType", "tab"]) val channel: String? = null,
    @SerializedName(value = "platforms", alternate = ["clients", "clientTypes", "terminals"]) val platforms: List<String>? = null,
    @SerializedName(value = "managedByServer", alternate = ["configured", "serverConfigured"]) val managedByServer: Boolean = false,
    @SerializedName(value = "source", alternate = ["clientSource", "sectionSource"]) val source: String? = null,
    @SerializedName("showMore") val showMore: Boolean? = null
)

/** Canonical Home column channel; UI and state merging must share this resolver. */
enum class HomeContentChannel(val wireName: String) {
    DRAMA("drama"),
    COMIC("comic"),
    BOOK("book")
}

fun IndexColumn.homeContentChannel(): HomeContentChannel {
    val rawChannel = channel.orEmpty().trim().lowercase()
    return when {
        rawChannel == "book" || rawChannel.contains("小说") -> HomeContentChannel.BOOK
        rawChannel == "comic" || rawChannel.contains("漫画") -> HomeContentChannel.COMIC
        rawChannel == "drama" || rawChannel.contains("广播剧") -> HomeContentChannel.DRAMA
        dataType == 1 -> HomeContentChannel.BOOK
        dataType == 2 -> HomeContentChannel.COMIC
        title.orEmpty().contains("小说") -> HomeContentChannel.BOOK
        title.orEmpty().contains("漫画") -> HomeContentChannel.COMIC
        else -> HomeContentChannel.DRAMA
    }
}

/** 登录响应 */
data class LoginData(
    @SerializedName("token") val token: String,
    @SerializedName("expiresIn") val expiresIn: Long = 0,
    @SerializedName("isNewUser") val isNewUser: Boolean = false
)


/** 云端账号资料 */
data class CloudUser(
    @SerializedName(value = "userId", alternate = ["user_id", "uid"]) val userId: String = "",
    @SerializedName("account") val account: String = "",
    @SerializedName(value = "inviteCode", alternate = ["invite_code", "code"]) val inviteCode: String = "",
    @SerializedName("nickname") val nickname: String = "",
    @SerializedName("signature") val signature: String = "",
    @SerializedName(value = "avatarUrl", alternate = ["avatar_url", "avatarURL", "headImg", "headImgUrl", "head_img", "headimgurl"]) val avatarUrl: String? = null,
    @SerializedName("avatar") val avatar: String? = null,
    @SerializedName(value = "rawAvatarUrl", alternate = ["raw_avatar_url", "originAvatarUrl", "origin_avatar_url", "originalAvatarUrl", "original_avatar_url"]) val rawAvatarUrl: String? = null,
    @SerializedName("email") val email: String = "",
    @SerializedName(value = "emailVerified", alternate = ["email_verified"]) val emailVerified: Boolean = false,
    @SerializedName("createdAt") val createdAt: Long = 0,
    @SerializedName("lastLoginAt") val lastLoginAt: Long = 0,
    @SerializedName("isVip") val isVip: Boolean = false,
    @SerializedName("vipExpireAt") val vipExpireAt: Long = 0,
    @SerializedName("vipPermanent") val vipPermanent: Boolean = false,
    @SerializedName("vipLevel") val vipLevel: String = "VIP",
    @SerializedName("vipSource") val vipSource: String = "",
    @SerializedName("vipUpdatedAt") val vipUpdatedAt: Long = 0,
    @SerializedName("favoriteCount") val favoriteCount: Int = 0,
    @SerializedName("historyCount") val historyCount: Int = 0,
    @SerializedName("userGroup") val userGroup: String = "user",
    @SerializedName("groupName") val groupName: String = "普通用户",
    @SerializedName("role") val role: String = "user",
    @SerializedName("isAdmin") val isAdmin: Boolean = false,
    @SerializedName("adminBadge") val adminBadge: String = "",
    @SerializedName(value = "isCertified", alternate = ["certified"]) val isCertified: Boolean = false,
    @SerializedName(value = "certificationLabel", alternate = ["certification_label"]) val certificationLabel: String = "",
    @SerializedName(value = "certifiedAt", alternate = ["certified_at"]) val certifiedAt: Long = 0,
    @SerializedName(value = "isBanned", alternate = ["banned"]) val isBanned: Boolean = false,
    @SerializedName(value = "accountStatus", alternate = ["status"]) val accountStatus: String = "active",
    @SerializedName(value = "accountRenamedAt", alternate = ["account_renamed_at"]) val accountRenamedAt: Long = 0,
    @SerializedName(value = "banUntil", alternate = ["ban_until"]) val banUntil: Long = 0,
    @SerializedName(value = "banUntilText", alternate = ["ban_until_text"]) val banUntilText: String = "",
    @SerializedName(value = "banReason", alternate = ["ban_reason"]) val banReason: String = "",
    @SerializedName(value = "banMode", alternate = ["ban_mode"]) val banMode: String = "",
    @SerializedName(value = "banDays", alternate = ["ban_days"]) val banDays: Int = 0,
    @SerializedName(value = "banStartAt", alternate = ["ban_start_at"]) val banStartAt: Long = 0,
    @SerializedName(value = "appealEnabled", alternate = ["appeal_enabled"]) val appealEnabled: Boolean = true,
    @SerializedName(value = "vipName", alternate = ["vip_name"]) val vipName: String = "",
    @SerializedName(value = "isActive", alternate = ["is_active"]) val isActive: Boolean = false,
    @SerializedName(value = "isTestAccount", alternate = ["is_test_account"]) val isTestAccount: Boolean = false,
    @SerializedName(value = "activeStatus", alternate = ["active_status"]) val activeStatus: String = "",
    @SerializedName(value = "lastActiveAt", alternate = ["last_active_at"]) val lastActiveAt: Long = 0L,
    @SerializedName(value = "maxLoginDevices", alternate = ["max_login_devices"]) val maxLoginDevices: Int = 0,
    @SerializedName(value = "activeDeviceCount", alternate = ["active_device_count"]) val activeDeviceCount: Int = 0,
    @SerializedName("now") val now: Long = 0L,
    @SerializedName(value = "invitedByAccount", alternate = ["invited_by_account"]) val invitedByAccount: String = "",
    @SerializedName("permissions") val permissions: UserPermissionFlags = UserPermissionFlags(),
)

/** 社区话题。 */
data class CommunityTopic(
    @SerializedName("id") val id: String = "chat",
    @SerializedName("name") val name: String = "闲聊",
    @SerializedName("icon") val icon: String = "comment",
    @SerializedName("description") val description: String = "分享此刻的想法与发现",
    @SerializedName("announcement") val announcement: String = "友善交流，一起分享热爱",
    @SerializedName("memberCount") val memberCount: Int = 0,
    @SerializedName("accent") val accent: String = "red",
    @SerializedName("joined") val joined: Boolean = false,
    @SerializedName("coverUrl") val coverUrl: String? = null,
    @SerializedName("intro") val intro: String = "",
    @SerializedName("rules") val rules: String = "",
    @SerializedName("category") val category: String = "",
    @SerializedName("sort") val sort: Int = 0,
    @SerializedName("postCount") val postCount: Int = 0,
    @SerializedName("featuredCount") val featuredCount: Int = 0,
    @SerializedName("ownerId") val ownerId: String = "",
    @SerializedName("isUserCreated") val isUserCreated: Boolean = false,
    @SerializedName("status") val status: String = "visible",
    @SerializedName("tags") val tags: List<CommunityTag> = emptyList(),
    @SerializedName("tabs") val tabs: List<CommunityTab> = emptyList()
)

data class CommunityTag(
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("color") val color: String = ""
)

data class CommunityTab(
    @SerializedName("id") val id: String = "posts",
    @SerializedName("name") val name: String = ""
)

data class CommunityCategory(@SerializedName("id") val id: String = "", @SerializedName("name") val name: String = "", @SerializedName("icon") val icon: String = "", @SerializedName("sort") val sort: Int = 0)
data class CommunityBanner(@SerializedName("id") val id: String = "", @SerializedName("title") val title: String = "", @SerializedName("subtitle") val subtitle: String = "", @SerializedName("imageUrl") val imageUrl: String = "", @SerializedName("accent") val accent: String = "", @SerializedName("actionType") val actionType: String = "", @SerializedName("actionValue") val actionValue: String = "", @SerializedName("sort") val sort: Int = 0,)
data class CommunityHotTopic(@SerializedName("id") val id: String = "", @SerializedName("title") val title: String = "", @SerializedName("subtitle") val subtitle: String = "", @SerializedName("groupId") val groupId: String = "", @SerializedName("kind") val kind: String = "", @SerializedName("startAt") val startAt: Long = 0, @SerializedName("endAt") val endAt: Long = 0, @SerializedName("active") val active: Boolean = false, @SerializedName("sort") val sort: Int = 0,)
data class CommunityUserTopic(
    @SerializedName("id") val id: String = "",
    @SerializedName("ownerId") val ownerId: String = "",
    @SerializedName("groupId") val groupId: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("description") val description: String = "",
    @SerializedName("status") val status: String = "visible",
    @SerializedName("createdAt") val createdAt: Long = 0,
    @SerializedName("postCount") val postCount: Int = 0
)
data class CommunityLinkedType(@SerializedName("id") val id: String = "", @SerializedName("name") val name: String = "", @SerializedName("description") val description: String = "", @SerializedName("sort") val sort: Int = 0,)
data class CommunityDeclaration(@SerializedName("id") val id: String = "", @SerializedName("title") val title: String = "", @SerializedName("description") val description: String = "", @SerializedName("name") val name: String = "", @SerializedName("sort") val sort: Int = 0,)
data class CommunityComposerConfig(@SerializedName("maxMediaCount") val maxMediaCount: Int = 9, @SerializedName("maxMediaBytes") val maxMediaBytes: Long = 20L * 1024 * 1024, @SerializedName("titleMax") val titleMax: Int = 60, @SerializedName("contentMax") val contentMax: Int = 5000, @SerializedName("linkedTypes") val linkedTypes: List<CommunityLinkedType> = emptyList(), @SerializedName("declarations") val declarations: List<CommunityDeclaration> = emptyList(), @SerializedName("requireGroup") val requireGroup: Boolean = false)
data class CommunityConfigData(@SerializedName("version") val version: String = "", @SerializedName("groups") val groups: List<CommunityTopic> = emptyList(), @SerializedName("categories") val categories: List<CommunityCategory> = emptyList(), @SerializedName("banners") val banners: List<CommunityBanner> = emptyList(), @SerializedName("hotTopics") val hotTopics: List<CommunityHotTopic> = emptyList(), @SerializedName("userTopics") val userTopics: List<CommunityUserTopic> = emptyList(), @SerializedName("composer") val composer: CommunityComposerConfig = CommunityComposerConfig())

data class CommunityCreatedContent(
    @SerializedName("groups") val groups: List<CommunityTopic> = emptyList(),
    @SerializedName("topics") val topics: List<CommunityUserTopic> = emptyList()
)
data class CommunityGroupCreateResult(@SerializedName("group") val group: CommunityTopic? = null)
data class CommunityTopicCreateResult(@SerializedName("topic") val topic: CommunityUserTopic? = null)

data class CommunityGroupJoinResult(
    @SerializedName("topicId") val topicId: String = "",
    @SerializedName("joined") val joined: Boolean = false,
    @SerializedName("memberCount") val memberCount: Int = 0
)

/** 社区帖子回复。 */
data class CommunityReply(
    @SerializedName("id") val id: String = "",
    @SerializedName("postId") val postId: String = "",
    @SerializedName("userId") val userId: String = "",
    @SerializedName("nickname") val nickname: String = "喵友",
    @SerializedName("avatarUrl") val avatarUrl: String? = null,
    @SerializedName("content") val content: String = "",
    @SerializedName(value = "imageUrls", alternate = ["image_urls", "images"]) val imageUrls: List<String> = emptyList(),
    @SerializedName("createdAt") val createdAt: Long = 0,
    @SerializedName("likeCount") val likeCount: Int = 0,
    @SerializedName("liked") val liked: Boolean = false,
    @SerializedName("isOwn") val isOwn: Boolean = false,
    @SerializedName("parentReplyId") val parentReplyId: String? = null,
    @SerializedName("replyToUserId") val replyToUserId: String? = null,
    @SerializedName("replyToNickname") val replyToNickname: String? = null
)

/** 社区帖子。内容、互动和作品关联均来自服务端。 */
data class CommunityPost(
    @SerializedName("id") val id: String = "",
    @SerializedName("userId") val userId: String = "",
    @SerializedName("account") val account: String = "",
    @SerializedName("nickname") val nickname: String = "喵友",
    @SerializedName("avatarUrl") val avatarUrl: String? = null,
    @SerializedName("topic") val topic: String = "chat",
    @SerializedName("topicName") val topicName: String = "闲聊",
    @SerializedName("content") val content: String = "",
    @SerializedName("imageUrl") val imageUrl: String? = null,
    @SerializedName("linkedType") val linkedType: String = "",
    @SerializedName("linkedId") val linkedId: String = "",
    @SerializedName("linkedTitle") val linkedTitle: String = "",
    @SerializedName("linkedCoverUrl") val linkedCoverUrl: String? = null,
    @SerializedName("createdAt") val createdAt: Long = 0,
    @SerializedName("updatedAt") val updatedAt: Long = 0,
    @SerializedName("likeCount") val likeCount: Int = 0,
    @SerializedName("replyCount") val replyCount: Int = 0,
    @SerializedName("liked") val liked: Boolean = false,
    @SerializedName("followed") val followed: Boolean = false,
    @SerializedName("isOwn") val isOwn: Boolean = false,
    @SerializedName("replies") val replies: List<CommunityReply> = emptyList(),
    @SerializedName("title") val title: String = "",
    @SerializedName("mediaUrls") val mediaUrls: List<String> = emptyList(),
    @SerializedName("tagIds") val tagIds: List<String> = emptyList(),
    @SerializedName("declarationId") val declarationId: String = "",
    @SerializedName("declarationTitle") val declarationTitle: String = "",
    @SerializedName("featured") val featured: Boolean = false,
    @SerializedName("pinned") val pinned: Boolean = false,
    @SerializedName("shareCount") val shareCount: Int = 0,
    @SerializedName("collectCount") val collectCount: Int = 0,
    @SerializedName("collected") val collected: Boolean = false
)

data class CommunityLikeResult(
    @SerializedName("postId") val postId: String = "",
    @SerializedName("liked") val liked: Boolean = false,
    @SerializedName("likeCount") val likeCount: Int = 0
)

data class CommunityReplyLikeResult(
    @SerializedName("replyId") val replyId: String = "",
    @SerializedName("liked") val liked: Boolean = false,
    @SerializedName("likeCount") val likeCount: Int = 0
)

data class CommunityFollowResult(
    @SerializedName("userId") val userId: String = "",
    @SerializedName("followed") val followed: Boolean = false
)

data class CommunityBookmarkResult(@SerializedName("postId") val postId: String = "", @SerializedName("collected") val collected: Boolean = false, @SerializedName("collectCount") val collectCount: Int = 0)
data class CommunityShareResult(@SerializedName("postId") val postId: String = "", @SerializedName("shareCount") val shareCount: Int = 0)
data class CommunityReportResult(@SerializedName("id") val id: String = "", @SerializedName("status") val status: String = "")

data class CommunityUserProfile(
    @SerializedName("userId") val userId: String = "",
    @SerializedName("account") val account: String = "",
    @SerializedName("nickname") val nickname: String = "喵友",
    @SerializedName("avatarUrl") val avatarUrl: String? = null,
    @SerializedName("followerCount") val followerCount: Int = 0,
    @SerializedName("followingCount") val followingCount: Int = 0,
    @SerializedName("postCount") val postCount: Int = 0,
    @SerializedName("followed") val followed: Boolean = false,
    @SerializedName("isOwn") val isOwn: Boolean = false,
    @SerializedName("isVip") val isVip: Boolean = false,
    @SerializedName("vipLevel") val vipLevel: String = "VIP",
    @SerializedName("signature") val signature: String = "这个人很神秘，还没有留下签名",
    @SerializedName("region") val region: String = ""
)

data class CommunityUserSummary(
    @SerializedName("userId") val userId: String = "",
    @SerializedName("account") val account: String = "",
    @SerializedName("nickname") val nickname: String = "喵友",
    @SerializedName("avatarUrl") val avatarUrl: String? = null,
    @SerializedName("signature") val signature: String = "这个人很神秘，还没有留下签名",
    @SerializedName("followerCount") val followerCount: Int = 0,
    @SerializedName("followed") val followed: Boolean = false,
    @SerializedName("isOwn") val isOwn: Boolean = false,
    @SerializedName("isVip") val isVip: Boolean = false,
    @SerializedName("vipLevel") val vipLevel: String = "VIP"
)

data class CommunityImageUploadResult(
    @SerializedName("url") val url: String = ""
)


/** 邀请系统数据 */
data class InviteSummaryData(
    @SerializedName(value = "inviteCode", alternate = ["invite_code", "code"]) val inviteCode: String = "",
    @SerializedName(value = "inviteLink", alternate = ["invite_link", "link", "shareLink", "share_link"]) val inviteLink: String = "",
    @SerializedName(value = "qrImageUrl", alternate = ["qr_image_url", "qrUrl", "qr_url", "qrcode", "qrCodeUrl", "qr_code_url"]) val qrImageUrl: String = "",
    @SerializedName(value = "invitedCount", alternate = ["invited_count"]) val invitedCount: Int = 0,
    @SerializedName(value = "rewardDays", alternate = ["reward_days"]) val rewardDays: Int = 0,
    @SerializedName(value = "bindRewardDays", alternate = ["bind_reward_days"]) val bindRewardDays: Int = 1,
    @SerializedName(value = "paymentRewardDays", alternate = ["payment_reward_days"]) val paymentRewardDays: Int = 0,
    @SerializedName(value = "permanentRebateDays", alternate = ["permanent_rebate_days"]) val permanentRebateDays: Int? = null,
    @SerializedName(
        value = "rebatePercent",
        alternate = [
            "rebate_percent", "inviteRebatePercent", "invite_rebate_percent",
            "paymentRebatePercent", "payment_rebate_percent", "commissionPercent", "commission_percent"
        ]
    ) val rebatePercent: Double? = null,
    @SerializedName(
        value = "rebateRate",
        alternate = [
            "rebate_rate", "inviteRebateRate", "invite_rebate_rate",
            "paymentRebateRate", "payment_rebate_rate", "paymentRewardRate", "payment_reward_rate",
            "commissionRate", "commission_rate", "rebateRatio", "rebate_ratio",
            "inviteRebateRatio", "invite_rebate_ratio", "paymentRebateRatio", "payment_rebate_ratio"
        ]
    ) val rebateRate: Double? = null,
    @SerializedName(value = "rewardRuleText", alternate = ["reward_rule_text", "bindRewardRuleText", "bind_reward_rule_text"]) val rewardRuleText: String = "",
    @SerializedName(value = "rebateRuleText", alternate = ["rebate_rule_text", "paymentRebateRuleText", "payment_rebate_rule_text"]) val rebateRuleText: String = "",
    @SerializedName(value = "shareText", alternate = ["share_text"]) val shareText: String = "",
    @SerializedName(value = "rewardTiers", alternate = ["reward_tiers"]) val rewardTiers: List<InviteRewardTier> = emptyList(),
)

data class CertificationQuestion(
    @SerializedName("id") val id: String = "",
    @SerializedName(value = "type", alternate = ["questionType"]) val type: String = "single",
    @SerializedName("question") val question: String = "",
    @SerializedName("options") val options: List<String> = emptyList()
) {
    val isMultipleChoice: Boolean get() = type.equals("multiple", ignoreCase = true)
    val isJudge: Boolean get() = type.equals("judge", ignoreCase = true)
    val typeLabel: String get() = when {
        isMultipleChoice -> "多选题"
        isJudge -> "判断题"
        else -> "单选题"
    }
}

data class CertificationPayload(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("authorizationEnabled") val authorizationEnabled: Boolean = false,
    @SerializedName("label") val label: String = "认证用户",
    @SerializedName("passScore") val passScore: Int = 1,
    @SerializedName(value = "singleCount", alternate = ["single_count"]) val singleCount: Int = 0,
    @SerializedName(value = "multipleCount", alternate = ["multiple_count"]) val multipleCount: Int = 0,
    @SerializedName(value = "judgeCount", alternate = ["judge_count"]) val judgeCount: Int = 0,
    @SerializedName(value = "questionCount", alternate = ["totalQuestions", "total"] ) val questionCount: Int = 0,
    @SerializedName(value = "isCertified", alternate = ["certified"]) val isCertified: Boolean = false,
    @SerializedName(value = "certifiedAt", alternate = ["certified_at"]) val certifiedAt: Long = 0,
    @SerializedName("questions") val questions: List<CertificationQuestion> = emptyList()
)

data class CertificationAnswerDetail(
    @SerializedName("id") val id: String = "",
    @SerializedName("correct") val correct: Boolean = false,
    @SerializedName("answer") val answer: String = "",
    @SerializedName("answers") val answers: List<String> = emptyList(),
    @SerializedName("explain") val explain: String = ""
)

data class CertificationSubmitResult(
    @SerializedName("passed") val passed: Boolean = false,
    @SerializedName("score") val score: Int = 0,
    @SerializedName("total") val total: Int = 0,
    @SerializedName("passScore") val passScore: Int = 1,
    @SerializedName("user") val user: CloudUser? = null,
    @SerializedName("details") val details: List<CertificationAnswerDetail> = emptyList()
)

/** 云端账号登录/注册响应 */
data class CloudLoginData(
    @SerializedName("userToken") val userToken: String = "",
    @SerializedName("expiresIn") val expiresIn: Long = 0,
    @SerializedName("user") val user: CloudUser = CloudUser()
)

data class SocialLoginStartData(
    @SerializedName("authUrl") val authUrl: String = "",
    @SerializedName("state") val state: String = "",
    @SerializedName("expiresIn") val expiresIn: Long = 0,
    @SerializedName("type") val type: String = ""
)

data class SocialLoginStatusData(
    @SerializedName("status") val status: String = "pending",
    @SerializedName("purpose") val purpose: String = "login",
    @SerializedName("login") val login: CloudLoginData? = null,
    @SerializedName("binding") val binding: SocialBindingsData? = null
)

data class SocialBindingItem(
    @SerializedName("bound") val bound: Boolean = false,
    @SerializedName("nickname") val nickname: String = ""
)

data class SocialBindingsData(
    @SerializedName("qq") val qq: SocialBindingItem = SocialBindingItem(),
    @SerializedName("wx") val wx: SocialBindingItem = SocialBindingItem()
)

data class DeviceLoginAccount(
    @SerializedName("account") val account: String = "",
    @SerializedName(value = "inviteCode", alternate = ["invite_code", "code"]) val inviteCode: String = "",
    @SerializedName("nickname") val nickname: String = "",
    @SerializedName(value = "avatarUrl", alternate = ["avatar_url", "avatar"]) val avatarUrl: String = "",
    @SerializedName("email") val email: String = "",
    @SerializedName(value = "lastSeenAt", alternate = ["last_seen_at"]) val lastSeenAt: Long = 0
)

data class DeviceLoginAccountsData(
    @SerializedName("deviceId") val deviceId: String = "",
    @SerializedName("accounts") val accounts: List<DeviceLoginAccount> = emptyList(),
    @SerializedName(value = "deviceIdAvailable", alternate = ["device_id_available"]) val deviceIdAvailable: Boolean = false,
)



data class UserDeviceInfo(
    @SerializedName(value = "deviceId", alternate = ["device_id"]) val deviceId: String = "",
    @SerializedName(value = "deviceName", alternate = ["device_name", "name"]) val deviceName: String = "未知设备",
    @SerializedName("current") val current: Boolean = false,
    @SerializedName(value = "createdAt", alternate = ["created_at"]) val createdAt: Long = 0,
    @SerializedName(value = "lastSeenAt", alternate = ["last_seen_at"]) val lastSeenAt: Long = 0,
    @SerializedName(value = "userAgent", alternate = ["user_agent"]) val userAgent: String = ""
)

data class UserDevicePayload(
    @SerializedName("maxDevices") val maxDevices: Int = 1,
    @SerializedName("deviceCount") val deviceCount: Int = 0,
    @SerializedName("devices") val devices: List<UserDeviceInfo> = emptyList(),
    @SerializedName("rule") val rule: String = ""
)

data class CloudFavoriteToggleResult(
    @SerializedName("favorite") val favorite: Boolean = false,
    @SerializedName("favoriteCount") val favoriteCount: Int = 0
)

data class CloudFavoriteCheckResult(
    @SerializedName("favorite") val favorite: Boolean = false
)

/** VIP 状态/套餐/订单 */
data class VipStatus(
    @SerializedName("isVip") val isVip: Boolean = false,
    @SerializedName("vipExpireAt") val vipExpireAt: Long = 0,
    @SerializedName("vipPermanent") val vipPermanent: Boolean = false,
    @SerializedName("vipLevel") val vipLevel: String = "VIP",
    @SerializedName("vipSource") val vipSource: String = "",
    @SerializedName("vipName") val vipName: String = "普通用户",
    @SerializedName("now") val now: Long = 0,
    @SerializedName("userGroup") val userGroup: String = "user",
    @SerializedName("groupName") val groupName: String = "普通用户",
    @SerializedName("role") val role: String = "user",
    @SerializedName("isAdmin") val isAdmin: Boolean = false,
    @SerializedName("adminBadge") val adminBadge: String = "",
    @SerializedName(value = "accountStatus", alternate = ["account_status"]) val accountStatus: String = "active",
    @SerializedName(value = "isBanned", alternate = ["is_banned"]) val isBanned: Boolean = false,
    @SerializedName(value = "banReason", alternate = ["ban_reason"]) val banReason: String = "",
    @SerializedName(value = "banUntil", alternate = ["ban_until"]) val banUntil: Long = 0L,
    @SerializedName("certified") val certified: Boolean = false,
    @SerializedName(value = "certifiedAt", alternate = ["certified_at"]) val certifiedAt: Long = 0L,
    @SerializedName(value = "isCertified", alternate = ["is_certified"]) val isCertified: Boolean = false,
    @SerializedName(value = "certificationLabel", alternate = ["certification_label"]) val certificationLabel: String = "",
    @SerializedName("permissions") val permissions: UserPermissionFlags = UserPermissionFlags(),
)

data class VipPlan(
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("days") val days: Int = 0,
    @SerializedName("price") val price: String = "",
    @SerializedName("description") val description: String = "",
    @SerializedName("payUrl") val payUrl: String? = null
)

data class VipPayMode(
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("enabled") val enabled: Boolean = true,
    @SerializedName("status") val status: String = "active",
    @SerializedName("description") val description: String = ""
) {
    val isAvailable: Boolean
        get() = enabled && !status.equals("disabled", ignoreCase = true) &&
            !status.equals("inactive", ignoreCase = true) &&
            !status.equals("off", ignoreCase = true)
}

data class VipPaidConfig(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("authorizationEnabled") val authorizationEnabled: Boolean = false,
    @SerializedName("autoActivate") val autoActivate: Boolean = false,
    @SerializedName("payUrl") val payUrl: String? = null,
    @SerializedName("message") val message: String = "",
    @SerializedName("payModes") val payModes: List<VipPayMode> = emptyList(),
    @SerializedName("provider") val provider: String = "",
)

data class VipBenefitItem(
    @SerializedName("title") val title: String = "",
    @SerializedName(value = "subtitle", alternate = ["subTitle", "sub_title"]) val subtitle: String = "",
    @SerializedName(value = "description", alternate = ["detail", "desc"]) val description: String = "",
    // 图标：http(s) 链接走 Coil 加载；其它值按 res/drawable 名字取内置图标。
    @SerializedName(value = "icon", alternate = ["iconUrl", "icon_url", "image", "imageUrl"])
    val icon: String = ""
)

data class VipPlansData(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("authorizationEnabled") val authorizationEnabled: Boolean = false,
    @SerializedName("title") val title: String = "",
    @SerializedName("description") val description: String = "",
    @SerializedName("benefits") val benefits: List<String> = emptyList(),
    @SerializedName(value = "benefitItems", alternate = ["benefit_items"])
    val benefitItems: List<VipBenefitItem> = emptyList(),
    @SerializedName("plans") val plans: List<VipPlan> = emptyList(),
    @SerializedName("paid") val paid: VipPaidConfig = VipPaidConfig()
)

data class VipRedeemResult(
    @SerializedName("vip") val vip: VipStatus = VipStatus(),
    @SerializedName("user") val user: CloudUser? = null,
    @SerializedName("days") val days: Int = 0
)

data class VipOrderResult(
    @SerializedName("orderNo") val orderNo: String = "",
    @SerializedName("status") val status: String = "",
    @SerializedName("payUrl") val payUrl: String? = null,
    @SerializedName(value = "qrCode", alternate = ["qrcode", "qr_code", "paymentQrContent"]) val qrCode: String? = null,
    @SerializedName(
        value = "qrImageUrl",
        alternate = ["qr_image_url", "paymentQrImageUrl", "img", "image", "image_url", "qrimg", "qr_img"]
    ) val qrImageUrl: String? = null,
    @SerializedName("payMode") val payMode: String = "",
    @SerializedName(
        value = "actualAmount",
        alternate = ["paymentAmount", "amount", "money", "payMoney", "pay_money"]
    ) val actualAmount: String = "",
    @SerializedName("expiresAt") val expiresAt: Long = 0,
    @SerializedName("message") val message: String = "",
    @SerializedName("plan") val plan: VipPlan? = null,
    @SerializedName("vip") val vip: VipStatus = VipStatus()
) {
    val isPaid: Boolean get() = status.equals("paid", ignoreCase = true)
    val isPending: Boolean get() = status.equals("pending", ignoreCase = true) || status.isBlank()
    val hasPaymentQr: Boolean get() = !qrCode.isNullOrBlank() || !qrImageUrl.isNullOrBlank()
}


/** 云端播放记录，一条记录代表某一部剧的最近一次播放进度 */
data class CloudPlaybackRecord(
    @SerializedName("dramaId") val dramaId: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("coverImgUrl") val coverImgUrl: String? = null,
    @SerializedName("seriesId") val seriesId: String = "",
    @SerializedName("seriesName") val seriesName: String = "",
    @SerializedName(value = "positionMs", alternate = ["position_ms", "position", "currentPosition", "current_position", "playPosition"]) val positionMs: Long = 0,
    @SerializedName(value = "durationMs", alternate = ["duration_ms", "duration", "totalDuration", "total_duration"]) val durationMs: Long = 0,
    @SerializedName(value = "progressPercent", alternate = ["progress_percent", "progress", "percent"]) val progressPercent: Int = 0,
    @SerializedName(value = "contentType", alternate = ["content_type", "channel", "homeChannel", "resourceType", "mediaType"])
    val contentType: String? = null,
    @SerializedName("dramaType") val dramaType: Int? = null,
    @SerializedName("updatedAt") val updatedAt: Long = 0
)

/** One authoritative discriminator for mixed legacy library payloads. */
enum class LibraryContentKind { DRAMA, COMIC, BOOK }

private fun libraryContentKind(
    explicitType: String?,
    dramaType: Int?,
    labels: List<String> = emptyList(),
    legacyComicMarkers: List<String?> = emptyList()
): LibraryContentKind {
    when (explicitType.orEmpty().trim().lowercase()) {
        "book", "books", "novel", "novels", "fiction", "小说" -> return LibraryContentKind.BOOK
        "comic", "comics", "manga", "漫画" -> return LibraryContentKind.COMIC
        "drama", "audio", "audio_drama", "广播剧" -> return LibraryContentKind.DRAMA
    }
    if (dramaType == 1) return LibraryContentKind.COMIC
    if (labels.any { it.contains("漫画") || it.contains("comic", ignoreCase = true) }) return LibraryContentKind.COMIC
    if (legacyComicMarkers.any { marker ->
            marker.orEmpty().contains("/comic", ignoreCase = true) ||
                marker.orEmpty().contains("comic_", ignoreCase = true)
        }
    ) return LibraryContentKind.COMIC
    return LibraryContentKind.DRAMA
}

fun DramaItem.libraryContentKind(): LibraryContentKind = libraryContentKind(
    explicitType = contentType,
    dramaType = dramaType,
    labels = dramaLabelNameList.orEmpty(),
    legacyComicMarkers = listOf(comicsCover, comicPic, comicsCoverBase64, coverImgUrl, coverUrl, imageUrl, imgUrl, picUrl)
)

fun CloudPlaybackRecord.libraryContentKind(): LibraryContentKind = libraryContentKind(
    explicitType = contentType,
    dramaType = dramaType
)
/** 漫画阅读记录，一条记录代表某一部漫画最近阅读到的话数 */
data class ComicReadRecord(
    @SerializedName("comicId") val comicId: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("coverImgUrl") val coverImgUrl: String? = null,
    @SerializedName("seriesId") val seriesId: String = "",
    @SerializedName("seriesName") val seriesName: String = "",
    @SerializedName("chapterIndex") val chapterIndex: Int = 0,
    @SerializedName("chapterTotal") val chapterTotal: Int = 0,
    @SerializedName("pageIndex") val pageIndex: Int = 0,
    @SerializedName("pageTotal") val pageTotal: Int = 0,
    @SerializedName("progressPercent") val progressPercent: Int = 0,
    @SerializedName("updatedAt") val updatedAt: Long = 0
)



/** 首页幻灯片/滚动公告/热搜/评论/头像 */
data class HomeBanner(
    @SerializedName("id") val id: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName(
        value = "imageUrl",
        alternate = [
            "image", "image_url", "imageURL", "imageurl",
            "img", "imgUrl", "img_url",
            "picUrl", "pic_url", "pic", "picture", "pictureUrl",
            "coverImgUrl", "cover_img_url", "cover",
            "poster", "posterUrl", "thumb", "thumbUrl", "thumbnail", "thumbnailUrl",
            "bannerImage", "banner_image", "bannerImg", "banner_img", "bannerUrl", "banner_url",
            "src", "source", "path", "file", "fileUrl", "file_url", "uploadUrl", "upload_url"
        ]
    )
    val imageUrl: String? = null,
    @SerializedName(value = "imageProxyUrl", alternate = ["proxyImageUrl", "proxiedImageUrl", "bannerProxyUrl", "bannerImageProxyUrl"])
    val imageProxyUrl: String? = null,
    @SerializedName(value = "webpCompatImageUrl", alternate = ["imagePngUrl", "pngImageUrl", "convertedImageUrl", "compatImageUrl", "webpPngUrl"])
    val webpCompatImageUrl: String? = null,
    @SerializedName(value = "originalImageUrl", alternate = ["rawImageUrl", "originImageUrl", "sourceImageUrl", "original_image_url"])
    val originalImageUrl: String? = null,
    @SerializedName("dramaId") val dramaId: String? = null,
    @SerializedName("url") val url: String? = null,
    @SerializedName("actionType") val actionType: String? = null,
    @SerializedName("actionValue") val actionValue: String? = null,
    @SerializedName("jsonUrl") val jsonUrl: String? = null,
    @SerializedName(value = "column", alternate = ["columnId", "sectionId"]) val column: String? = null,
    @SerializedName("messageId") val messageId: String? = null,
    @SerializedName("messageKey") val messageKey: String? = null,
    @SerializedName(value = "channel", alternate = ["homeChannel", "contentType", "tab"]) val channel: String? = null,
    @SerializedName(value = "platforms", alternate = ["clients", "clientTypes", "terminals"]) val platforms: List<String>? = null
) {
    val resolvedActionType: String
        get() = actionType?.takeIf { it.isNotBlank() }
            ?: when {
                !dramaId.isNullOrBlank() -> "drama"
                !column.isNullOrBlank() -> "column"
                !messageKey.isNullOrBlank() || !messageId.isNullOrBlank() -> "message"
                !jsonUrl.isNullOrBlank() -> "json"
                !url.isNullOrBlank() -> "url"
                else -> "none"
            }
}

data class HomeNoticeData(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("authorizationEnabled") val authorizationEnabled: Boolean = false,
    @SerializedName("items") val items: List<String> = emptyList(),
    @SerializedName(value = "itemsByChannel", alternate = ["channelItems", "noticesByChannel"])
    val itemsByChannel: Map<String, List<String>> = emptyMap(),
    @SerializedName("marquee") val marquee: Boolean = true,
    @SerializedName("speed") val speed: Int = 1
)

/** 首页秒开快照。服务端提前生成，客户端首次打开也优先使用它渲染。 */
data class HomeBootstrapData(
    @SerializedName("generatedAt") val generatedAt: Long = 0,
    @SerializedName("source") val source: String = "",
    @SerializedName("columns") val columns: List<IndexColumn> = emptyList(),
    @SerializedName("banners") val banners: List<HomeBanner> = emptyList(),
    @SerializedName("notice") val notice: HomeNoticeData = HomeNoticeData(),
    @SerializedName(value = "configHash", alternate = ["config_hash"]) val configHash: String = "",
) {
    fun hasContent(): Boolean = columns.isNotEmpty() || banners.isNotEmpty() || notice.items.isNotEmpty()
}

data class BannerJsonListData(
    @SerializedName("title") val title: String = "相关列表",
    @SerializedName("total") val total: Long = 0,
    @SerializedName("rows") val rows: List<DramaItem> = emptyList()
)

data class HotSearchData(
    @SerializedName("keywords") val keywords: List<String> = emptyList()
)

data class DramaCommentReply(
    @SerializedName("id") val id: String = "",
    @SerializedName("commentId") val commentId: String = "",
    @SerializedName("dramaId") val dramaId: String = "",
    @SerializedName(value = "userId", alternate = ["user_id", "uid"]) val userId: String = "",
    @SerializedName("nickname") val nickname: String = "",
    @SerializedName(
        value = "avatarUrl",
        alternate = [
            "avatar_url", "avatar", "headImg", "headImgUrl", "head_img", "head_image",
            "userAvatar", "user_avatar", "fromAvatarUrl", "from_avatar_url", "photo", "face"
        ]
    ) val avatarUrl: String? = null,
    @SerializedName("content") val content: String = "",
    @SerializedName(value = "imageUrls", alternate = ["image_urls", "images"]) val imageUrls: List<String> = emptyList(),
    @SerializedName("createdAt") val createdAt: Long = 0,
    @SerializedName("isVip") val isVip: Boolean = false,
    @SerializedName("vipPermanent") val vipPermanent: Boolean = false,
    @SerializedName("vipLevel") val vipLevel: String = "VIP",
    @SerializedName("isAdmin") val isAdmin: Boolean = false,
    @SerializedName("userGroup") val userGroup: String = "user",
    @SerializedName("groupName") val groupName: String = "普通用户",
    @SerializedName("role") val role: String = "user",
    @SerializedName("adminBadge") val adminBadge: String = "",
    @SerializedName(value = "isCertified", alternate = ["certified"]) val isCertified: Boolean = false,
    @SerializedName(value = "certificationLabel", alternate = ["certification_label"]) val certificationLabel: String = "",
    @SerializedName(value = "certifiedAt", alternate = ["certified_at"]) val certifiedAt: Long = 0,
    @SerializedName("parentReplyId") val parentReplyId: String? = null,
    @SerializedName("replyToUserId") val replyToUserId: String? = null,
    @SerializedName("replyToNickname") val replyToNickname: String? = null,
    @SerializedName(value = "replyToAvatarUrl", alternate = ["reply_to_avatar_url", "replyToAvatar", "reply_to_avatar"]) val replyToAvatarUrl: String? = null,
    @SerializedName("replyToDeleted") val replyToDeleted: Boolean = false,
    @SerializedName("likeCount") val likeCount: Int = 0,
    @SerializedName("liked") val liked: Boolean = false,
    @SerializedName("canDelete") val canDelete: Boolean = false
)

data class DramaComment(
    @SerializedName("id") val id: String = "",
    @SerializedName("dramaId") val dramaId: String = "",
    @SerializedName("seriesId") val seriesId: String? = null,
    @SerializedName(value = "userId", alternate = ["user_id", "uid"]) val userId: String = "",
    @SerializedName("nickname") val nickname: String = "",
    @SerializedName(
        value = "avatarUrl",
        alternate = [
            "avatar_url", "avatar", "headImg", "headImgUrl", "head_img", "head_image",
            "userAvatar", "user_avatar", "fromAvatarUrl", "from_avatar_url", "photo", "face"
        ]
    ) val avatarUrl: String? = null,
    @SerializedName("content") val content: String = "",
    @SerializedName("createdAt") val createdAt: Long = 0,
    @SerializedName("isVip") val isVip: Boolean = false,
    @SerializedName("vipPermanent") val vipPermanent: Boolean = false,
    @SerializedName("vipLevel") val vipLevel: String = "VIP",
    @SerializedName("isAdmin") val isAdmin: Boolean = false,
    @SerializedName("userGroup") val userGroup: String = "user",
    @SerializedName("groupName") val groupName: String = "普通用户",
    @SerializedName("role") val role: String = "user",
    @SerializedName("adminBadge") val adminBadge: String = "",
    @SerializedName(value = "isCertified", alternate = ["certified"]) val isCertified: Boolean = false,
    @SerializedName(value = "certificationLabel", alternate = ["certification_label"]) val certificationLabel: String = "",
    @SerializedName(value = "certifiedAt", alternate = ["certified_at"]) val certifiedAt: Long = 0,
    @SerializedName("replyCount") val replyCount: Int = 0,
    @SerializedName("replies") val replies: List<DramaCommentReply> = emptyList(),
    @SerializedName("likeCount") val likeCount: Int = 0,
    @SerializedName("liked") val liked: Boolean = false,
    @SerializedName("canDelete") val canDelete: Boolean = false,
    @SerializedName(value = "imageUrls", alternate = ["image_urls", "images"]) val imageUrls: List<String> = emptyList(),
    @SerializedName(value = "coinReward", alternate = ["coin_reward"]) val coinReward: CoinRewardResult? = null
)

data class UserMessage(
    @SerializedName("id") val id: String = "",
    @SerializedName(value = "platformMessageId", alternate = ["platform_message_id"]) val platformMessageId: Long = 0L,
    @SerializedName("type") val type: String = "system",
    @SerializedName("title") val title: String = "",
    @SerializedName("content") val content: String = "",
    @SerializedName(value = "contentType", alternate = ["content_type", "format", "mimeType"])
    val contentType: String = "text",
    @SerializedName("summary") val summary: String = "",
    @SerializedName("imageUrl") val imageUrl: String? = null,
    @SerializedName("actionText") val actionText: String = "",
    @SerializedName("actionType") val actionType: String = "none",
    @SerializedName("actionValue") val actionValue: String = "",
    @SerializedName("messageKey") val messageKey: String = "",
    @SerializedName("extra") val extra: JsonElement? = null,
    @SerializedName("fromUserId") val fromUserId: String = "",
    @SerializedName("fromNickname") val fromNickname: String = "",
    @SerializedName(value = "fromAvatarUrl", alternate = ["from_avatar_url", "fromAvatar", "avatarUrl", "avatar_url", "avatar"]) val fromAvatarUrl: String? = null,
    @SerializedName("fromIsVip") val fromIsVip: Boolean = false,
    @SerializedName("fromIsAdmin") val fromIsAdmin: Boolean = false,
    @SerializedName("fromAdminBadge") val fromAdminBadge: String = "",
    @SerializedName("fromUserGroup") val fromUserGroup: String = "user",
    @SerializedName("dramaId") val dramaId: String? = null,
    @SerializedName("commentId") val commentId: String? = null,
    @SerializedName("replyId") val replyId: String? = null,
    @SerializedName(value = "createdAt", alternate = ["created_at"]) val createdAt: Long = 0,
    @SerializedName("readAt") val readAt: Long = 0
) {
    val unread: Boolean get() = readAt <= 0
    val isOfficialMessage: Boolean get() = type.equals("official", ignoreCase = true) || platformMessageId > 0L
    // 除后台人工下发的官方消息外，其余邮箱奖励、回复、点赞、关注等自动事件都归入系统消息。
    val isSystemMessage: Boolean get() = !isOfficialMessage
    val previewText: String get() = summary.ifBlank { content }
}

data class UserMessageUnread(
    @SerializedName("unread") val unread: Int = 0
)

data class CoinRewardConfig(
    @SerializedName("signInBase") val signInBase: Int = 5,
    @SerializedName("signInVipExtra") val signInVipExtra: Int = 10,
    @SerializedName("firstCommentBase") val firstCommentBase: Int = 5,
    @SerializedName("firstCommentVipExtra") val firstCommentVipExtra: Int = 5,
    @SerializedName("tipMin") val tipMin: Int = 1,
    @SerializedName("tipMax") val tipMax: Int = 999,
    @SerializedName(value = "subtitleRequest", alternate = ["subtitle_request"]) val subtitleRequest: CoinSubtitleRequestReward = CoinSubtitleRequestReward(),
    @SerializedName("shop") val shop: CoinShopReward = CoinShopReward(),
)

data class CoinWallet(
    @SerializedName("name") val name: String = "喵币",
    @SerializedName("balance") val balance: Int = 0,
    @SerializedName("updatedAt") val updatedAt: Long = 0,
    @SerializedName("rewardConfig") val rewardConfig: CoinRewardConfig = CoinRewardConfig()
)

data class CoinShopProduct(
    @SerializedName("key") val key: String = "",
    @SerializedName("enabled") val enabled: Boolean = true,
    @SerializedName("title") val title: String = "",
    @SerializedName("description") val description: String = "",
    @SerializedName("price") val price: Int = 0,
    @SerializedName("quota") val quota: Int = 1
)

data class CoinQuotaBalances(
    @SerializedName("download") val download: Int = 0,
    @SerializedName("subtitle") val subtitle: Int = 0
)

data class SubtitleQuotaStatus(
    @SerializedName("isVip") val isVip: Boolean = false,
    @SerializedName("dailyLimit") val dailyLimit: Int = 0,
    @SerializedName("dailyUsed") val dailyUsed: Int = 0,
    @SerializedName("dailyRemaining") val dailyRemaining: Int = 0,
    @SerializedName("purchasedRemaining") val purchasedRemaining: Int = 0,
    @SerializedName("totalRemaining") val totalRemaining: Int = 0,
    @SerializedName("day") val day: String = ""
)

data class CoinShopPurchase(
    @SerializedName("productKey") val productKey: String = "",
    @SerializedName("quantity") val quantity: Int = 0,
    @SerializedName("quotaAdded") val quotaAdded: Int = 0,
    @SerializedName("quotaBalance") val quotaBalance: Int = 0,
    @SerializedName("cost") val cost: Int = 0
)

data class CoinShopData(
    @SerializedName("wallet") val wallet: CoinWallet = CoinWallet(),
    @SerializedName("products") val products: List<CoinShopProduct> = emptyList(),
    @SerializedName("quotas") val quotas: CoinQuotaBalances = CoinQuotaBalances(),
    @SerializedName("subtitleRequest") val subtitleRequest: SubtitleQuotaStatus = SubtitleQuotaStatus(),
    @SerializedName("purchase") val purchase: CoinShopPurchase? = null
)

data class SubtitleRequestResult(
    @SerializedName("id") val id: String = "",
    @SerializedName("dramaId") val dramaId: String = "",
    @SerializedName("seriesId") val seriesId: String = "",
    @SerializedName("status") val status: String = "",
    @SerializedName("updatedAt") val updatedAt: Long = 0L,
    @SerializedName("duplicate") val duplicate: Boolean = false,
    @SerializedName("quotaSource") val quotaSource: String = "none",
    @SerializedName("quota") val quota: SubtitleQuotaStatus = SubtitleQuotaStatus(),
    @SerializedName("resubmitted") val resubmitted: Boolean = false
)

data class CoinLedgerItem(
    @SerializedName("id") val id: String = "",
    @SerializedName("type") val type: String = "",
    @SerializedName("amount") val amount: Int = 0,
    @SerializedName("refType") val refType: String = "",
    @SerializedName("refId") val refId: String = "",
    @SerializedName("description") val description: String = "",
    @SerializedName("createdAt") val createdAt: Long = 0
)

data class CoinRewardResult(
    @SerializedName("rewarded") val rewarded: Boolean = false,
    @SerializedName("amount") val amount: Int = 0,
    @SerializedName("vipExtra") val vipExtra: Int = 0,
    @SerializedName("wallet") val wallet: CoinWallet = CoinWallet()
)

data class DramaSocialState(
    @SerializedName("dramaId") val dramaId: String = "",
    @SerializedName("likeCount") val likeCount: Int = 0,
    @SerializedName("tipCoinTotal") val tipCoinTotal: Int = 0,
    @SerializedName("favoriteCount") val favoriteCount: Long = 0L,
    @SerializedName("commentCount") val commentCount: Long = 0L,
    @SerializedName("liked") val liked: Boolean = false
)

data class DownloadTicketResult(
    @SerializedName("hasTicket") val hasTicket: Boolean = false,
    @SerializedName("wallet") val wallet: CoinWallet = CoinWallet(),
    @SerializedName("purchaseSource") val purchaseSource: String = "",
    @SerializedName("downloadQuotaRemaining") val downloadQuotaRemaining: Int = 0
)

data class DownloadLinksResult(
    @SerializedName("authorized") val authorized: Boolean = false,
    @SerializedName("links") val links: List<VerifiedDownloadLink> = emptyList(),
    @SerializedName("wallet") val wallet: CoinWallet = CoinWallet()
)

data class VerifiedDownloadLink(
    @SerializedName("contentType") val contentType: String = "",
    @SerializedName("dramaId") val dramaId: String = "",
    @SerializedName("seriesId") val seriesId: String = "",
    @SerializedName("bookId") val bookId: String = "",
    @SerializedName("chapterId") val chapterId: String = "",
    @SerializedName("chapterIndex") val chapterIndex: Int = -1,
    @SerializedName("chapterTitle") val chapterTitle: String = "",
    @SerializedName("url") val url: String? = null,
    @SerializedName("spareUrl") val spareUrl: String? = null,
    @SerializedName("subtitleUrl") val subtitleUrl: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("images") val images: List<VerifiedDownloadImage> = emptyList()
) {
    val primaryUrl: String
        get() = url?.takeIf { it.isNotBlank() } ?: spareUrl?.takeIf { it.isNotBlank() } ?: ""

    val bookContentOrUrl: String
        get() = url?.takeIf { it.isNotBlank() } ?: content?.takeIf { it.isNotBlank() } ?: ""
}

data class VerifiedDownloadImage(
    @SerializedName(value = "url", alternate = ["imgName", "imgUrl", "imageUrl"]) val url: String = "",
    @SerializedName("sort") val sort: Int = 0
)

data class CommentLikeResult(
    @SerializedName("commentId") val commentId: String = "",
    @SerializedName("replyId") val replyId: String = "",
    @SerializedName("liked") val liked: Boolean = false,
    @SerializedName("likeCount") val likeCount: Int = 0
)

data class DanmakuItem(
    @SerializedName("id") val id: String = "",
    @SerializedName("dramaId") val dramaId: String = "",
    @SerializedName("seriesId") val seriesId: String = "",
    @SerializedName(value = "userId", alternate = ["user_id", "uid"]) val userId: String = "",
    @SerializedName("nickname") val nickname: String = "",
    @SerializedName(value = "avatarUrl", alternate = ["avatar_url", "avatar"]) val avatarUrl: String? = null,
    @SerializedName("content") val content: String = "",
    @SerializedName("positionMs") val positionMs: Long = 0,
    @SerializedName("createdAt") val createdAt: Long = 0,
    @SerializedName("isVip") val isVip: Boolean = false,
    @SerializedName("vipPermanent") val vipPermanent: Boolean = false,
    @SerializedName("vipLevel") val vipLevel: String = "VIP",
    @SerializedName("isAdmin") val isAdmin: Boolean = false,
    @SerializedName("styleType") val styleType: String = "normal"
)

data class AvatarUploadResult(
    @SerializedName(value = "avatarUrl", alternate = ["avatar_url", "url", "avatar", "src", "link"]) val avatarUrl: String = "",
    @SerializedName(value = "rawAvatarUrl", alternate = ["raw_avatar_url", "originAvatarUrl", "origin_avatar_url", "originalAvatarUrl", "original_avatar_url"]) val rawAvatarUrl: String = "",
    @SerializedName("user") val user: CloudUser? = null
)

/** 网络弹窗/资源密码配置 */
data class AppControlConfig(
    @SerializedName("announcement") val announcement: NetworkDialogConfig? = null,
    @SerializedName("announcements") val announcements: List<NetworkDialogConfig> = emptyList(),
    @SerializedName("maintenance") val maintenance: MaintenanceConfig = MaintenanceConfig(),
    @SerializedName("update") val update: NetworkDialogConfig? = null,
    @SerializedName(value = "resourcePassword", alternate = ["resource_password"]) val resourcePassword: ResourcePasswordConfig? = null,
    @SerializedName("siteInfo") val siteInfo: SiteInfoConfig = SiteInfoConfig(),
    @SerializedName("contact") val contact: ContactConfig = ContactConfig(),
    @SerializedName("updateLogs") val updateLogs: UpdateLogData = UpdateLogData(),
    @SerializedName(value = "accountRule", alternate = ["account_rule", "usernameRule", "username_rule"]) val accountRule: AccountRuleConfig = AccountRuleConfig(),
    @SerializedName("splash") val splash: SplashConfig = SplashConfig(),
    @SerializedName(value = "homeLayoutOrder", alternate = ["homeSectionsOrder", "homeOrder"]) val homeLayoutOrder: List<String> = emptyList(),
    @SerializedName(value = "environmentSecurity", alternate = ["environment_security", "security"]) val environmentSecurity: EnvironmentSecurityConfig = EnvironmentSecurityConfig(),
    @SerializedName(value = "featureFlags", alternate = ["feature_flags"]) val featureFlags: AppFeatureFlags = AppFeatureFlags(),
    @SerializedName("invitation") val invitation: AppInvitationConfig = AppInvitationConfig(),
    @SerializedName(value = "registrationLimit", alternate = ["registration_limit"]) val registrationLimit: AppRegistrationLimit = AppRegistrationLimit(),
)

data class EnvironmentSecurityConfig(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("authorizationEnabled") val authorizationEnabled: Boolean = false,
    @SerializedName(value = "vpn", alternate = ["blockVpn", "vpnEnabled"]) val vpn: Boolean = true,
    @SerializedName(value = "proxy", alternate = ["blockProxy", "proxyEnabled"]) val proxy: Boolean = true,
    @SerializedName(value = "capture", alternate = ["packetCapture", "packet_capture", "blockCapture"]) val capture: Boolean = true,
    @SerializedName(value = "emulator", alternate = ["virtualMachine", "blockEmulator", "emulatorEnabled"]) val emulator: Boolean = true,
    @SerializedName(value = "multiOpen", alternate = ["multi_open", "clone", "blockMultiOpen"]) val multiOpen: Boolean = true,
    @SerializedName(value = "root", alternate = ["rooted", "blockRoot"]) val root: Boolean = true,
    @SerializedName(value = "tamper", alternate = ["debug", "hook", "blockTamper"]) val tamper: Boolean = true,
    @SerializedName("message") val message: String = "网络不可用，请检查网络后重试"
)

data class MaintenanceConfig(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("authorizationEnabled") val authorizationEnabled: Boolean = false,
    @SerializedName("title") val title: String = "系统维护中",
    @SerializedName("content") val content: String = "服务正在维护，请稍后再试。",
    @SerializedName(value = "buttonText", alternate = ["button_text"]) val buttonText: String = "退出APP",
    @SerializedName("version") val version: String = "",
    @SerializedName(value = "forceExit", alternate = ["force_exit"]) val forceExit: Boolean = true
)

data class AccountRuleConfig(
    @SerializedName("enabled") val enabled: Boolean = true,
    @SerializedName("pattern") val pattern: String = "^[a-zA-Z0-9]{3,32}$",
    @SerializedName("message") val message: String = "账号只能使用 3-32 位数字和字母",
    @SerializedName(value = "guideTitle", alternate = ["guide_title"]) val guideTitle: String = "账号名需要规范化",
    @SerializedName(value = "guideMessage", alternate = ["guide_message", "guideContent", "guide_content"]) val guideMessage: String = "当前账号名不符合新的账号规范，请修改为 3-32 位数字和字母，修改后登录和找回账号会更稳定。",
    @SerializedName(value = "guideButtonText", alternate = ["guide_button_text"]) val guideButtonText: String = "去修改账号名",
    @SerializedName(value = "renameHint", alternate = ["rename_hint", "renameMessage", "rename_message"]) val renameHint: String = "",
    @SerializedName(value = "normalRenameCycleDays", alternate = ["normal_rename_cycle_days"]) val normalRenameCycleDays: Int = 30,
    @SerializedName(value = "normalRenameMaxCount", alternate = ["normal_rename_max_count"]) val normalRenameMaxCount: Int = 1,
    @SerializedName(value = "vipRenameCycleDays", alternate = ["vip_rename_cycle_days"]) val vipRenameCycleDays: Int = 7,
    @SerializedName(value = "vipRenameMaxCount", alternate = ["vip_rename_max_count"]) val vipRenameMaxCount: Int = 3
)


data class SplashConfig(
    @SerializedName("enabled") val enabled: Boolean = true,
    @SerializedName("skipSeconds") val skipSeconds: Int = 3,
    @SerializedName("showSkip") val showSkip: Boolean = true,
    @SerializedName("serverTime") val serverTime: Long = 0L,
    @SerializedName("items") val items: List<SplashItem> = emptyList(),
    @SerializedName(value = "configuredEnabled", alternate = ["configured_enabled"]) val configuredEnabled: Boolean = false,
    @SerializedName(value = "imageUrl", alternate = ["image_url"]) val imageUrl: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("subtitle") val subtitle: String = "",
    @SerializedName(value = "targetUrl", alternate = ["target_url"]) val targetUrl: String = "",
)

data class SplashItem(
    @SerializedName("id") val id: String = "",
    @SerializedName("enabled") val enabled: Boolean = true,
    @SerializedName("title") val title: String = "",
    @SerializedName("subtitle") val subtitle: String = "",
    @SerializedName(value = "imageUrl", alternate = ["image", "cover", "banner", "mediaUrl"]) val imageUrl: String = "",
    @SerializedName(value = "mediaType", alternate = ["media_type", "type"]) val mediaType: String = "image",
    @SerializedName("startAt") val startAt: Long = 0L,
    @SerializedName("endAt") val endAt: Long = 0L,
    @SerializedName("actionType") val actionType: String = "none",
    @SerializedName("actionValue") val actionValue: String = "",
    @SerializedName(value = "targetUrl", alternate = ["url"]) val targetUrl: String = ""
)

fun SplashItem.isVideoSplash(): Boolean {
    if (mediaType.trim().equals("video", ignoreCase = true)) return true
    val path = imageUrl.substringBefore('?').substringBefore('#').lowercase()
    return listOf(".mp4", ".m4v", ".3gp", ".webm", ".m3u8").any(path::endsWith)
}

fun SplashConfig.activeItems(nowEpochSeconds: Long = System.currentTimeMillis() / 1000L): List<SplashItem> =
    items.filter { item ->
        item.enabled && item.imageUrl.isNotBlank() &&
            (item.startAt <= 0L || nowEpochSeconds >= item.startAt) &&
            (item.endAt <= 0L || nowEpochSeconds < item.endAt)
    }

fun SplashConfig.randomActiveItem(nowEpochSeconds: Long = System.currentTimeMillis() / 1000L): SplashItem? =
    activeItems(nowEpochSeconds).let { active -> if (active.isEmpty()) null else active.random() }

fun SplashConfig.hasActiveSplashImage(nowEpochSeconds: Long = System.currentTimeMillis() / 1000L): Boolean =
    enabled && activeItems(nowEpochSeconds).isNotEmpty()

data class SiteInfoConfig(
    @SerializedName("enabled") val enabled: Boolean = true,
    @SerializedName("title") val title: String = "喵呜FM",
    @SerializedName("officialWebsite") val officialWebsite: String = "",
    @SerializedName("domain") val domain: String = "",
    @SerializedName("description") val description: String = ""
)

data class ContactConfig(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("authorizationEnabled") val authorizationEnabled: Boolean = false,
    @SerializedName("title") val title: String = "联系我们",
    @SerializedName("description") val description: String = "",
    @SerializedName("channels") val channels: List<ContactChannel> = emptyList()
)

data class ContactChannel(
    @SerializedName("key") val key: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("value") val value: String = "",
    @SerializedName("url") val url: String = "",
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("authorizationEnabled") val authorizationEnabled: Boolean = false,
    @SerializedName("orderNum") val orderNum: Int = 0
)

data class UpdateLogData(
    @SerializedName("title") val title: String = "更新日志",
    @SerializedName("logs") val logs: List<UpdateLogItem> = emptyList()
)

data class UpdateLogItem(
    @SerializedName("versionCode") val versionCode: Long = 0,
    @SerializedName("versionName") val versionName: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("content") val content: String = "",
    @SerializedName("createdAt") val createdAt: Long = 0,
    @SerializedName("id") val id: String = "",
)

data class NetworkDialogConfig(
    @SerializedName("id") val id: String = "",
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("authorizationEnabled") val authorizationEnabled: Boolean = false,
    // 更新弹窗需要版本号做新旧版本对比；公告弹窗不依赖这个字段。
    @SerializedName("version") val version: String = "",
    @SerializedName("versionName") val versionName: String = "",
    @SerializedName("versionCode") val versionCode: Long = 0,
    @SerializedName("versionKey") val versionKey: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("content") val content: String = "",
    @SerializedName("buttonText") val buttonText: String = "确定",
    @SerializedName("cancelText") val cancelText: String = "稍后",
    @SerializedName(value = "url", alternate = ["downloadUrl"]) val url: String? = null,
    @SerializedName(value = "directUrls", alternate = ["urls", "updateUrls", "downloadUrls"]) val directUrls: List<String> = emptyList(),
    @SerializedName(value = "browserUrl", alternate = ["webUrl", "browserUpdateUrl"]) val browserUrl: String? = null,
    @SerializedName("force") val force: Boolean = false,
    @SerializedName("openButtonText") val openButtonText: String = "直接进入",
    @SerializedName(value = "displayMode", alternate = ["display_mode", "showMode", "show_mode", "popupMode", "popup_mode"]) val displayMode: String = "once",
    @SerializedName(value = "alwaysShow", alternate = ["always_show", "showAlways", "show_always"]) val alwaysShow: Boolean = false,
    @SerializedName(value = "orderNum", alternate = ["order_num"]) val orderNum: Int = 0,
    @SerializedName(value = "blockResources", alternate = ["block_resources"]) val blockResources: Boolean = false,
)

data class ResourcePasswordConfig(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("authorizationEnabled") val authorizationEnabled: Boolean = false,
    @SerializedName("authorized") val authorized: Boolean = false,
    @SerializedName(value = "authorizedUntil", alternate = ["authorized_until"]) val authorizedUntil: Long = 0L,
    @SerializedName(value = "resourceMode", alternate = ["resource_mode"]) val resourceMode: String = "",
    @SerializedName("version") val version: String = "",
    @SerializedName(value = "passwordFingerprint", alternate = ["password_fingerprint"]) val passwordFingerprint: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("content") val content: String = "",
    @SerializedName("hint") val hint: String = "",
    @SerializedName(value = "buttonText", alternate = ["button_text"]) val buttonText: String = "",
    @SerializedName(value = "helpButtonText", alternate = ["help_button_text"]) val helpButtonText: String = "",
    @SerializedName(value = "helpUrl", alternate = ["help_url"]) val helpUrl: String? = null,
    @SerializedName(value = "authorizationContent", alternate = ["authorization_content", "helpContent", "help_content"]) val authorizationContent: String? = null,
    @SerializedName(value = "authorizationImageUrl", alternate = ["authorization_image_url", "helpImageUrl", "help_image_url"]) val authorizationImageUrl: String? = null,
    @SerializedName(value = "vipButtonText", alternate = ["vip_button_text"]) val vipButtonText: String = "",
    @SerializedName(value = "emptyPasswordText", alternate = ["empty_password_text"]) val emptyPasswordText: String = "",
    @SerializedName(value = "verifyFailedText", alternate = ["verify_failed_text"]) val verifyFailedText: String = "",
    @SerializedName(value = "trialSuccessText", alternate = ["trial_success_text"]) val trialSuccessText: String = "",
    @SerializedName(value = "trialFailedText", alternate = ["trial_failed_text"]) val trialFailedText: String = "",
    @SerializedName(value = "trialEnabled", alternate = ["trial_enabled"]) val trialEnabled: Boolean = false,
    @SerializedName(value = "trialButtonText", alternate = ["trial_button_text"]) val trialButtonText: String = "",
    @SerializedName(value = "trialDurationMinutes", alternate = ["trial_duration_minutes"]) val trialDurationMinutes: Int = 0,
    @SerializedName(value = "trialMaxCount", alternate = ["trial_max_count"]) val trialMaxCount: Int = 0,
    @SerializedName(value = "trialDescription", alternate = ["trial_description"]) val trialDescription: String = "",
    @SerializedName(value = "newUserDelayDays", alternate = ["new_user_delay_days"]) val newUserDelayDays: Int = 0,
    @SerializedName(value = "newUserGraceUntil", alternate = ["new_user_grace_until"]) val newUserGraceUntil: Long = 0L,
    @SerializedName(value = "newUserTrialActive", alternate = ["new_user_trial_active"]) val newUserTrialActive: Boolean = false,
    @SerializedName(value = "newUserTrialUntil", alternate = ["new_user_trial_until"]) val newUserTrialUntil: Long = 0L,
    @SerializedName(value = "nextSwitchAt", alternate = ["next_switch_at"]) val nextSwitchAt: Long = 0L,
    @SerializedName(value = "activeEndAt", alternate = ["active_end_at"]) val activeEndAt: Long = 0L,
    @SerializedName(value = "activeStartAt", alternate = ["active_start_at"]) val activeStartAt: Long = 0L,
    @SerializedName(value = "activeScheduleName", alternate = ["active_schedule_name"]) val activeScheduleName: String = "",
    @SerializedName(value = "scheduleActive", alternate = ["schedule_active"]) val scheduleActive: Boolean = false,
    @SerializedName(value = "scheduleCount", alternate = ["schedule_count"]) val scheduleCount: Int = 0,
    @SerializedName(value = "dailyEnabled", alternate = ["daily_enabled"]) val dailyEnabled: Boolean = false,
    @SerializedName(value = "dailyRefreshTime", alternate = ["daily_refresh_time"]) val dailyRefreshTime: String = "00:00",
    @SerializedName(value = "dailyPasswordLength", alternate = ["daily_password_length"]) val dailyPasswordLength: Int = 0,
    @SerializedName(value = "dailyPasswordCharset", alternate = ["daily_password_charset"]) val dailyPasswordCharset: String = "",
    @SerializedName(value = "dailyPasswordCustomChars", alternate = ["daily_password_custom_chars"]) val dailyPasswordCustomChars: String = "",
    @SerializedName(value = "poolEnabled", alternate = ["pool_enabled"]) val poolEnabled: Boolean = false,
    @SerializedName(value = "poolPasswordLength", alternate = ["pool_password_length"]) val poolPasswordLength: Int = 0,
    @SerializedName(value = "poolPasswordCharset", alternate = ["pool_password_charset"]) val poolPasswordCharset: String = "",
    @SerializedName(value = "poolPasswordCustomChars", alternate = ["pool_password_custom_chars"]) val poolPasswordCustomChars: String = "",
    @SerializedName(value = "poolPasswordExpireMinutes", alternate = ["pool_password_expire_minutes"]) val poolPasswordExpireMinutes: Int = 0,
    @SerializedName(value = "poolAccessDurationMinutes", alternate = ["pool_access_duration_minutes"]) val poolAccessDurationMinutes: Int = 1440,
    @SerializedName(value = "poolMinimumAvailable", alternate = ["pool_minimum_available"]) val poolMinimumAvailable: Int = 0,
    @SerializedName(value = "authorizationMiniAppUrl", alternate = ["authorization_mini_app_url"]) val authorizationMiniAppUrl: String = "",
    @SerializedName(value = "authorizationDurationMinutes", alternate = ["authorization_duration_minutes"]) val authorizationDurationMinutes: Int = 1440,
    @SerializedName(value = "authorizationDailyLimit", alternate = ["authorization_daily_limit"]) val authorizationDailyLimit: Int = 0,
    @SerializedName(value = "authorizationCooldownSeconds", alternate = ["authorization_cooldown_seconds"]) val authorizationCooldownSeconds: Int = 0,
    @SerializedName(value = "authorizationTrialEnabled", alternate = ["authorization_trial_enabled"]) val authorizationTrialEnabled: Boolean = false,
    @SerializedName(value = "authorizationTrialDurationMinutes", alternate = ["authorization_trial_duration_minutes"]) val authorizationTrialDurationMinutes: Int = 0,
    @SerializedName(value = "authorizationTrialMaxCount", alternate = ["authorization_trial_max_count"]) val authorizationTrialMaxCount: Int = 0,
    @SerializedName(value = "vipExempt", alternate = ["vip_exempt"]) val vipExempt: Boolean = false,
    @SerializedName(value = "passwordInputEnabled", alternate = ["password_input_enabled"]) val passwordInputEnabled: Boolean = false,
    // Independent random password-pool mode. It reuses the existing
    // resource dialog/verify flow.
    @SerializedName("pool") val pool: ResourcePasswordPoolConfig? = null
)

data class ResourcePasswordPoolConfig(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("authorizationEnabled") val authorizationEnabled: Boolean = false,
    @SerializedName("passwordLength") val passwordLength: Int = 0,
    @SerializedName("passwordCharset") val passwordCharset: String = "",
    @SerializedName("accessDurationMinutes") val accessDurationMinutes: Int = 0,
    @SerializedName("passwordExpireMinutes") val passwordExpireMinutes: Int = 0,
    @SerializedName("minimumAvailable") val minimumAvailable: Int = 0,
)

data class ResourcePasswordVerifyData(
    @SerializedName("version") val version: String = "",
    @SerializedName(value = "passwordFingerprint", alternate = ["password_fingerprint"]) val passwordFingerprint: String = "",
    @SerializedName(value = "resourceToken", alternate = ["resource_token"]) val resourceToken: String = "",
    @SerializedName("expiresIn") val expiresIn: Long = 0
)

class ResourcePasswordRequiredException(
    val config: ResourcePasswordConfig,
    message: String = ""
) : Exception(message)

/** 板块总闸：服务端没给的那一项按"开"处理，缺配置不能把板块凭空抹掉。 */
data class AppFeatureFlags(
    @SerializedName("drama") val drama: Boolean = true,
    @SerializedName("book") val book: Boolean = true,
    @SerializedName("comic") val comic: Boolean = true,
    @SerializedName("search") val search: Boolean = true,
    @SerializedName("download") val download: Boolean = true,
    @SerializedName("tip") val tip: Boolean = true,
    @SerializedName("comment") val comment: Boolean = true,
    @SerializedName("danmaku") val danmaku: Boolean = true,
    @SerializedName(value = "resourcePassword", alternate = ["resource_password"]) val resourcePassword: Boolean = true,
    @SerializedName("payment") val payment: Boolean = true
)

data class InviteRewardTier(
    @SerializedName("min") val min: Int = 0,
    @SerializedName("max") val max: Int = 0,
    @SerializedName("days") val days: Int = 0
)

data class AppInvitationConfig(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("message") val message: String = "",
    @SerializedName(value = "bindRewardDays", alternate = ["bind_reward_days"]) val bindRewardDays: Int = 0,
    @SerializedName(value = "permanentRebateDays", alternate = ["permanent_rebate_days"]) val permanentRebateDays: Int = 0,
    @SerializedName(value = "paymentRebateRatio", alternate = ["payment_rebate_ratio"]) val paymentRebateRatio: Double = 0.0,
    @SerializedName(value = "dailyDeviceBindLimit", alternate = ["daily_device_bind_limit"]) val dailyDeviceBindLimit: Int = 0,
    @SerializedName(value = "dailyIpBindLimit", alternate = ["daily_ip_bind_limit"]) val dailyIpBindLimit: Int = 0,
    @SerializedName(value = "dailyEmailChangeLimit", alternate = ["daily_email_change_limit"]) val dailyEmailChangeLimit: Int = 0,
    @SerializedName(value = "blockDisposableEmail", alternate = ["block_disposable_email"]) val blockDisposableEmail: Boolean = false,
    @SerializedName(value = "blockRandomEmailLocalPart", alternate = ["block_random_email_local_part"]) val blockRandomEmailLocalPart: Boolean = false,
    @SerializedName(value = "strictEmailDomainWhitelist", alternate = ["strict_email_domain_whitelist"]) val strictEmailDomainWhitelist: Boolean = false,
    @SerializedName(value = "allowedEmailDomains", alternate = ["allowed_email_domains"]) val allowedEmailDomains: List<String> = emptyList(),
    @SerializedName(value = "rewardTiers", alternate = ["reward_tiers"]) val rewardTiers: List<InviteRewardTier> = emptyList()
)

data class AppRegistrationLimit(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName(value = "dailyDeviceLimit", alternate = ["daily_device_limit"]) val dailyDeviceLimit: Int = 0,
    @SerializedName(value = "dailyIpLimit", alternate = ["daily_ip_limit"]) val dailyIpLimit: Int = 0,
    @SerializedName("message") val message: String = ""
)

data class UserPermissionFlags(
    @SerializedName(value = "adminAllAccess", alternate = ["admin_all_access"]) val adminAllAccess: Boolean = false,
    @SerializedName(value = "deleteAnyComment", alternate = ["delete_any_comment"]) val deleteAnyComment: Boolean = false,
    @SerializedName(value = "bypassVip", alternate = ["bypass_vip"]) val bypassVip: Boolean = false
)

data class CoinSubtitleRequestReward(
    @SerializedName(value = "normalDailyLimit", alternate = ["normal_daily_limit"]) val normalDailyLimit: Int = 0,
    @SerializedName(value = "vipDailyLimit", alternate = ["vip_daily_limit"]) val vipDailyLimit: Int = 0
)

data class CoinShopQuotaItem(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("title") val title: String = "",
    @SerializedName("description") val description: String = "",
    @SerializedName("price") val price: Int = 0,
    @SerializedName("quota") val quota: Int = 0
)

data class CoinShopReward(
    @SerializedName(value = "downloadQuota", alternate = ["download_quota"]) val downloadQuota: CoinShopQuotaItem = CoinShopQuotaItem(),
    @SerializedName(value = "subtitleQuota", alternate = ["subtitle_quota"]) val subtitleQuota: CoinShopQuotaItem = CoinShopQuotaItem()
)
