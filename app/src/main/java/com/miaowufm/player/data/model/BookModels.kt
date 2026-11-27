package com.miaowufm.player.data.model

import com.google.gson.annotations.SerializedName

/** 小说列表项：按可可FM脚本可用接口字段适配。 */
data class BookItem(
    @SerializedName(value = "bookId", alternate = ["id", "novelId"])
    val bookId: String = "",
    @SerializedName(value = "bookName", alternate = ["name", "title", "novelName"])
    val bookName: String = "",
    @SerializedName(value = "authorName", alternate = ["author", "writer"])
    val authorName: String = "",
    @SerializedName(value = "bookDesc", alternate = ["desc", "description", "synopsis", "intro"])
    val bookDesc: String = "",
    @SerializedName(
        value = "coverImgUrl",
        alternate = [
            "cover", "coverUrl", "coverImg", "coverImgName", "coverImageUrl",
            "bookCover", "bookCoverUrl", "bookCoverImg", "bookCoverImage",
            "novelCover", "novelCoverUrl", "novelCoverImg", "novelCoverImage",
            "image", "imageUrl", "img", "imgUrl",
            "pic", "poster", "posterUrl", "posterImage",
            "thumb", "thumbUrl", "thumbnail", "thumbnailUrl",
            "verticalCoverImgUrl", "horizontalCoverImgUrl"
        ]
    )
    val coverImgUrl: String? = null,
    @SerializedName(value = "picUrl", alternate = ["picture", "pictureUrl", "backgroundImgUrl", "backgroundImageUrl"])
    val picUrl: String? = null,
    @SerializedName(value = "coverImgOssId", alternate = ["coverOssId", "coverId", "ossId"])
    val coverImgOssId: String? = null,
    @SerializedName("wordCount")
    val wordCount: Long = 0,
    @SerializedName("isVip")
    val isVip: Int = 0,
    @SerializedName("categoryName")
    val categoryName: String = "",
    @SerializedName("indexTotal")
    val indexTotal: Int = 0,
    @SerializedName("bookStatus")
    val bookStatus: Int = 0,
    @SerializedName("visitCount")
    val visitCount: Long = 0,
    @SerializedName("fullTextUrl")
    val fullTextUrl: String? = null
) {
    val displayCoverUrl: String?
        get() = firstUsableBookCover(coverImgUrl, picUrl, coverImgOssId)
}

private fun firstUsableBookCover(vararg values: String?): String? {
    return values.firstOrNull { value ->
        val text = value?.trim()
        !text.isNullOrBlank() &&
            !text.equals("null", ignoreCase = true) &&
            !text.all { it.isDigit() } &&
            (text.startsWith("http://", ignoreCase = true) ||
                text.startsWith("https://", ignoreCase = true) ||
                text.startsWith("content://", ignoreCase = true) ||
                text.startsWith("file://", ignoreCase = true) ||
                text.startsWith("data:image", ignoreCase = true) ||
                text.startsWith("//") ||
                text.startsWith("/") ||
                (text.contains('/') && text.contains('.')))
    }?.trim()
}

/** 小说章节索引。脚本里目录行正文地址在 content 字段中。 */
data class BookIndex(
    @SerializedName(value = "indexId", alternate = ["id", "chapterId"])
    val indexId: String = "",
    @SerializedName(value = "indexName", alternate = ["title", "name", "chapterName"])
    val indexName: String = "",
    @SerializedName(value = "content", alternate = ["contentUrl", "url", "txtUrl", "textUrl"])
    val content: String? = null,
    @SerializedName("orderNum")
    val orderNum: Int = 0,
    @SerializedName("isVip")
    val isVip: Int = 0,
    @SerializedName("price")
    val price: String? = null
) {
    val displayTitle: String
        get() = indexName.ifBlank { if (orderNum > 0) "第${orderNum}章" else "章节" }

    val contentUrl: String?
        get() = content?.takeIf { it.isNotBlank() }
}

/** 小说章节内容。 */
data class BookIndexContent(
    @SerializedName("indexId") val indexId: String = "",
    @SerializedName(value = "title", alternate = ["indexName", "name", "chapterName"])
    val title: String = "",
    @SerializedName(value = "content", alternate = ["text", "body", "chapterContent"])
    val content: String = "",
    @SerializedName("prevIndexId") val prevIndexId: String? = null,
    @SerializedName("nextIndexId") val nextIndexId: String? = null
)

/** 小说云端社交状态。 */
data class BookSocialState(
    @SerializedName("bookId") val bookId: String = "",
    @SerializedName("likeCount") val likeCount: Int = 0,
    @SerializedName("tipCoinTotal") val tipCoinTotal: Int = 0,
    @SerializedName("liked") val liked: Boolean = false
)

/** 小说云端阅读记录。 */
data class BookReadRecord(
    @SerializedName("bookId") val bookId: String = "",
    @SerializedName("bookName") val bookName: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("coverImgUrl") val coverImgUrl: String? = null,
    @SerializedName("indexId") val indexId: String = "",
    @SerializedName("indexName") val indexName: String = "",
    @SerializedName("chapterIndex") val chapterIndex: Int = 0,
    @SerializedName("chapterTotal") val chapterTotal: Int = 0,
    @SerializedName("pageIndex") val pageIndex: Int = 0,
    @SerializedName("pageTotal") val pageTotal: Int = 0,
    @SerializedName("progressPercent") val progressPercent: Int = 0,
    @SerializedName("updatedAt") val updatedAt: Long = 0
)
