package com.miaowufm.player.data.model

import com.google.gson.annotations.SerializedName

// 漫画真实接口复用 dramaList/dramaDetail/dramaSeriesDetail：
// 列表项和详情沿用 DramaItem/DramaDetail，章节沿用 DramaSeries。
// dramaSeriesDetail 返回的图片列表兼容以下字段。

data class ComicImage(
    @SerializedName(value = "imgName", alternate = ["url", "imgUrl", "imageUrl", "image", "imageName", "picUrl", "pic", "src", "fileUrl", "filePath", "path"])
    val imgName: String? = null,
    @SerializedName(value = "sort", alternate = ["orderNum", "order", "index", "sortNum", "sortNo", "page", "pageNo", "pageNum", "serialNum", "num"])
    val sort: Int = 0
) {
    val imageUrl: String get() = imgName.orEmpty()
}

/** 兼容旧独立漫画接口的保留模型。 */
data class ComicItem(
    @SerializedName("comicId") val comicId: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName(
        value = "coverImgUrl",
        alternate = [
            "cover", "coverUrl", "coverImg", "coverImgName", "comicsCover", "comics_cover", "image", "imageUrl", "img", "imgUrl",
            "pic", "picUrl", "poster", "posterUrl", "posterImage", "posterImg", "backgroundImgUrl", "backgroundImageUrl", "thumb", "thumbUrl", "thumbnail", "thumbnailUrl",
            "verticalCover", "verticalCoverUrl", "verticalCoverImgUrl", "horizontalCover", "horizontalCoverUrl", "horizontalCoverImgUrl"
        ]
    ) val coverImgUrl: String? = null,
    @SerializedName("authorName") val authorName: String = "",
    @SerializedName("chapterTotal") val chapterTotal: Int = 0,
    @SerializedName("updateTip") val updateTip: String = "",
    @SerializedName("categoryName") val categoryName: String = ""
)

data class ComicChapter(
    @SerializedName("chapterId") val chapterId: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("orderNum") val orderNum: Int = 0,
    @SerializedName("imageCount") val imageCount: Int = 0
)

data class ComicChapterDetail(
    @SerializedName("chapterId") val chapterId: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("imageUrls") val imageUrls: List<String> = emptyList(),
    @SerializedName("prevChapterId") val prevChapterId: String? = null,
    @SerializedName("nextChapterId") val nextChapterId: String? = null
)
