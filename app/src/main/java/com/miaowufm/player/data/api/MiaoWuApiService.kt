package com.miaowufm.player.data.api

import androidx.annotation.Keep

import com.google.gson.JsonElement
import com.miaowufm.player.data.model.*
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

@Keep
interface MiaoWuApiService {

    // ============ 首页 ============

    @GET("api/home/bootstrap")
    suspend fun getHomeBootstrap(): ApiResponse<HomeBootstrapData>

    @GET("api/index/data")
    suspend fun getIndexData(): ApiResponse<JsonElement>

    @GET("api/index/comicsData")
    suspend fun getIndexComicsData(): ApiResponse<JsonElement>

    @GET("api/index/bookData")
    suspend fun getIndexBookData(): ApiResponse<JsonElement>

    @GET("api/config/appConfig")
    suspend fun getAppConfig(): ApiResponse<Any>

    @GET("api/app/control")
    suspend fun getAppControl(@Query("_mwfm_refresh") refresh: Long): ApiResponse<AppControlConfig>

    @GET("api/home/banner")
    suspend fun getHomeBanners(): ApiResponse<List<HomeBanner>>

    @GET("api/home/notice")
    suspend fun getHomeNotice(): ApiResponse<HomeNoticeData>

    @GET("api/home/json-list")
    suspend fun getHomeJsonList(@Query("url") url: String): ApiResponse<BannerJsonListData>

    @GET("api/search/hot")
    suspend fun getHotSearch(): ApiResponse<HotSearchData>

    @POST("api/search/track")
    suspend fun trackSearch(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<Map<String, Any>>

    @POST("api/analytics/track")
    suspend fun trackAnalytics(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<Map<String, Any>>

    @GET("api/app/resource-password/status")
    suspend fun getResourcePasswordStatus(@Query("_mwfm_refresh") refresh: Long): ApiResponse<ResourcePasswordConfig>

    @POST("api/app/resource-password/verify")
    suspend fun verifyResourcePassword(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<ResourcePasswordVerifyData>

    @POST("api/app/resource-password/trial")
    suspend fun requestResourcePasswordTrial(): ApiResponse<ResourcePasswordVerifyData>

    // ============ 剧目 ============

    @GET("api/drama/classes")
    suspend fun getDramaClasses(): ApiResponse<List<DramaClassItem>>

    @GET("api/content/classes")
    suspend fun getContentClasses(@Query("type") type: String): ApiResponse<JsonElement>

    @GET("api/drama/by-tag")
    suspend fun getDramaByTag(
        @Query("tag") tag: String,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): ApiResponse<PageData<DramaItem>>

    @GET("api/drama/dramaList")
    suspend fun getDramaList(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 50,
        @Query("name") name: String? = null,
        @Query("orderByColumn") orderByColumn: String? = null,
        @Query("isRelease") isRelease: Int? = null,
        @Query("dramaType") dramaType: String? = null,
        @Query("classId") classId: String? = null,
        @Query("classid") classid: String? = null,
        @Query("classesname") classesname: String? = null,
        @Query("className") className: String? = null,
        @Query("subjectId") subjectId: String? = null,
        @Query("labelId") labelId: String? = null,
        @Query("labelid") labelid: String? = null,
        @Query("labelIds") labelIds: String? = null,
        @Query("tagId") tagId: String? = null,
        @Query("labelName") labelName: String? = null
    ): ApiResponse<PageData<DramaItem>>

    @GET("api/drama/dramaDetail/{dramaId}")
    suspend fun getDramaDetail(
        @Path("dramaId") dramaId: String,
        @Header("X-Content-Type") contentType: String? = null
    ): ApiResponse<DramaDetail>

    @GET("api/drama/dramaSeriesList")
    suspend fun getDramaSeriesList(
        @Query("dramaId") dramaId: String,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 200,
        @Query("orderByColumn") orderByColumn: String? = "orderNum",
        @Query("isAsc") isAsc: String? = "asc",
        @Query("isRelease") isRelease: Int? = null
    ): ApiResponse<JsonElement>

    @GET("api/drama/dramaSeriesDetail/{dramaSeriesId}")
    suspend fun getDramaSeriesDetail(
        @Path("dramaSeriesId") dramaSeriesId: String
    ): ApiResponse<DramaSeriesDetail>

    @GET("api/drama/subjectList")
    suspend fun getSubjectList(): ApiResponse<List<Any>>

    // ============ 用户 ============

    @GET("api/member/getMemberInfo")
    suspend fun getMemberInfo(): ApiResponse<MemberInfo>

    @GET("api/collect/myList")
    suspend fun getMyCollectList(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): ApiResponse<PageData<DramaItem>>


    // ============ VIP ============

    @GET("api/vip/status")
    suspend fun getVipStatus(): ApiResponse<VipStatus>

    @GET("api/vip/plans")
    suspend fun getVipPlans(): ApiResponse<VipPlansData>

    @POST("api/vip/card/redeem")
    suspend fun redeemVipCard(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<VipRedeemResult>

    @POST("api/vip/order/create")
    suspend fun createVipOrder(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<VipOrderResult>

    @GET("api/vip/order/status")
    suspend fun getVipOrderStatus(
        @Query("orderNo") orderNo: String,
        @Query("sync") sync: Int = 1
    ): ApiResponse<VipOrderResult>

    // ============ 喵呜FM云账号 ============

    @POST("api/user/register")
    suspend fun registerCloudUser(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<CloudLoginData>

    @POST("api/user/login")
    suspend fun loginCloudUser(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<CloudLoginData>

    @GET("api/user/social/start")
    suspend fun startSocialLogin(@Query("type") type: String): ApiResponse<SocialLoginStartData>

    @GET("api/user/social/status")
    suspend fun getSocialLoginStatus(@Query("state") state: String): ApiResponse<SocialLoginStatusData>

    @GET("api/user/social/bind/start")
    suspend fun startSocialBinding(@Query("type") type: String): ApiResponse<SocialLoginStartData>

    @GET("api/user/social/bindings")
    suspend fun getSocialBindings(): ApiResponse<SocialBindingsData>

    @POST("api/user/social/unbind")
    suspend fun unbindSocial(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<SocialBindingsData>

    @POST("api/user/device-login")
    suspend fun deviceLoginCloudUser(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<CloudLoginData>

    @GET("api/user/device-login/accounts")
    suspend fun getDeviceLoginAccounts(): ApiResponse<DeviceLoginAccountsData>

    @POST("api/user/logout")
    suspend fun logoutCloudUser(
        @Header("X-User-Token") userToken: String?,
        @Body body: Map<String, @JvmSuppressWildcards Any> = emptyMap()
    ): ApiResponse<Map<String, Any>>

    @POST("api/user/account/delete")
    suspend fun deleteCloudAccount(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<Map<String, Any>>

    @GET("api/user/profile")
    suspend fun getCloudProfile(): ApiResponse<CloudUser>

    @GET("api/user/invite/summary")
    suspend fun getInviteSummary(): ApiResponse<InviteSummaryData>

    @GET("api/user/certification/questions")
    suspend fun getCertificationQuestions(): ApiResponse<CertificationPayload>

    @POST("api/user/certification/submit")
    suspend fun submitCertificationAnswers(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<CertificationSubmitResult>

    @POST("api/user/ban/appeal")
    suspend fun submitBanAppeal(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<Map<String, Any>>

    @POST("api/user/profile/update")
    suspend fun updateCloudProfile(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<CloudUser>

    @POST("api/user/account/change")
    suspend fun changeCloudAccount(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<CloudLoginData>

    @POST("api/user/password/change")
    suspend fun changeCloudPassword(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<Map<String, Any>>

    @POST("api/user/email/bind")
    suspend fun bindCloudEmail(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<CloudUser>

    @POST("api/user/password/reset/request")
    suspend fun requestCloudPasswordReset(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<Map<String, Any>>

    @POST("api/user/password/reset/confirm")
    suspend fun resetCloudPasswordByEmail(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<Map<String, Any>>

    @Multipart
    @POST("api/user/avatar/upload")
    suspend fun uploadAvatar(@Part avatar: MultipartBody.Part): ApiResponse<AvatarUploadResult>

    @GET("api/user/favorites")
    suspend fun getCloudFavorites(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): ApiResponse<PageData<DramaItem>>

    @GET("api/user/favorites/check")
    suspend fun checkCloudFavorite(@Query("dramaId") dramaId: String): ApiResponse<CloudFavoriteCheckResult>

    @POST("api/user/favorites/toggle")
    suspend fun toggleCloudFavorite(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CloudFavoriteToggleResult>

    @GET("api/user/playback/list")
    suspend fun getCloudPlaybackList(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): ApiResponse<PageData<CloudPlaybackRecord>>

    @POST("api/user/playback/save")
    suspend fun saveCloudPlayback(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CloudPlaybackRecord>

    @POST("api/user/playback/delete")
    suspend fun deleteCloudPlayback(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<Map<String, Any>>

    @POST("api/user/playback/clear")
    suspend fun clearCloudPlayback(@Body body: Map<String, @JvmSuppressWildcards Any> = emptyMap()): ApiResponse<Map<String, Any>>

    @GET("api/comment/list")
    suspend fun getDramaComments(
        @Query("dramaId") dramaId: String,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): ApiResponse<PageData<DramaComment>>

    @POST("api/comment/add")
    suspend fun addDramaComment(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<DramaComment>

    @POST("api/comment/delete")
    suspend fun deleteDramaComment(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<Map<String, Any>>

    @POST("api/comment/like")
    suspend fun likeDramaComment(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommentLikeResult>

    @GET("api/coin/wallet")
    suspend fun getCoinWallet(): ApiResponse<CoinWallet>

    @POST("api/coin/sign-in")
    suspend fun signInCoin(@Body body: Map<String, @JvmSuppressWildcards Any?> = emptyMap()): ApiResponse<CoinRewardResult>

    @GET("api/coin/ledger")
    suspend fun getCoinLedger(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 30
    ): ApiResponse<PageData<CoinLedgerItem>>

    @GET("api/coin/shop")
    suspend fun getCoinShop(): ApiResponse<CoinShopData>

    @POST("api/coin/shop/purchase")
    suspend fun purchaseCoinShopProduct(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CoinShopData>

    @GET("api/drama/social")
    suspend fun getDramaSocial(@Query("dramaId") dramaId: String): ApiResponse<DramaSocialState>

    @POST("api/drama/like")
    suspend fun likeDrama(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<DramaSocialState>

    @POST("api/drama/tip")
    suspend fun tipDrama(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<Map<String, Any>>

    @POST("api/download/ticket/buy")
    suspend fun buyDownloadTicket(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<DownloadTicketResult>

    @POST("api/download/links")
    suspend fun getVerifiedDownloadLinks(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<DownloadLinksResult>

    @GET("api/comment/replies")
    suspend fun getCommentReplies(
        @Query("commentId") commentId: String,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 30
    ): ApiResponse<PageData<DramaCommentReply>>

    @POST("api/comment/reply")
    suspend fun addCommentReply(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<DramaCommentReply>

    // ============ 社区 ============

    @GET("api/community/topics")
    suspend fun getCommunityTopics(): ApiResponse<List<CommunityTopic>>

    @GET("api/community/v2/config")
    suspend fun getCommunityConfig(): ApiResponse<CommunityConfigData>

    @GET("api/community/feed")
    suspend fun getCommunityFeed(
        @Query("scope") scope: String = "recommend",
        @Query("topic") topic: String? = null,
        @Query("keyword") keyword: String? = null,
        @Query("userId") userId: String? = null,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
        @Query("sort") sort: String = "latest",
        @Query("featured") featured: Boolean = false,
        @Query("tag") tag: String? = null
    ): ApiResponse<PageData<CommunityPost>>

    @GET("api/community/feed")
    suspend fun getCommunityUserProfile(@Query("profileUserId") userId: String): ApiResponse<CommunityUserProfile>

    @GET("api/community/feed")
    suspend fun getCommunityUsers(
        @Query("userList") userList: Int = 1,
        @Query("keyword") keyword: String? = null,
        @Query("relation") relation: String? = null,
        @Query("userId") userId: String? = null,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 30
    ): ApiResponse<PageData<CommunityUserSummary>>

    @GET("api/community/post")
    suspend fun getCommunityPost(@Query("postId") postId: String): ApiResponse<CommunityPost>

    @POST("api/community/post")
    suspend fun createCommunityPost(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityPost>

    @POST("api/community/post/update")
    suspend fun updateCommunityPost(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityPost>

    @POST("api/community/delete")
    suspend fun deleteCommunityPost(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<Map<String, Any>>

    @POST("api/community/like")
    suspend fun likeCommunityPost(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityLikeResult>

    @POST("api/community/bookmark")
    suspend fun bookmarkCommunityPost(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityBookmarkResult>

    @POST("api/community/share")
    suspend fun shareCommunityPost(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityShareResult>

    @POST("api/community/report")
    suspend fun reportCommunityContent(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityReportResult>

    @POST("api/community/reply")
    suspend fun replyCommunityPost(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityReply>

    @POST("api/community/reply/delete")
    suspend fun deleteCommunityReply(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<Map<String, Any>>

    @POST("api/community/reply/update")
    suspend fun updateCommunityReply(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityReply>

    @POST("api/community/reply/like")
    suspend fun likeCommunityReply(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityReplyLikeResult>

    @POST("api/community/follow")
    suspend fun followCommunityUser(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityFollowResult>

    @POST("api/community/group/join")
    suspend fun toggleCommunityGroupJoin(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityGroupJoinResult>

    @GET("api/community/group/members")
    suspend fun getCommunityGroupMembers(
        @Query("groupId") groupId: String,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): ApiResponse<PageData<CommunityUserSummary>>

    @GET("api/community/created")
    suspend fun getCommunityCreatedContent(): ApiResponse<CommunityCreatedContent>

    @POST("api/community/group/create")
    suspend fun createCommunityGroup(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityGroupCreateResult>

    @POST("api/community/group/update")
    suspend fun updateCommunityGroup(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityGroupCreateResult>

    @POST("api/community/topic/create")
    suspend fun createCommunityTopic(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityTopicCreateResult>

    @POST("api/community/topic/update")
    suspend fun updateCommunityTopic(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CommunityTopicCreateResult>

    @POST("api/community/group/delete")
    suspend fun deleteCommunityGroup(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<Map<String, Any>>

    @POST("api/community/topic/delete")
    suspend fun deleteCommunityTopic(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<Map<String, Any>>

    @Multipart
    @POST("api/community/image")
    suspend fun uploadCommunityImage(@Part image: MultipartBody.Part): ApiResponse<CommunityImageUploadResult>

    @GET("api/danmaku/list")
    suspend fun getDanmakuList(
        @Query("dramaId") dramaId: String,
        @Query("seriesId") seriesId: String,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 300
    ): ApiResponse<PageData<DanmakuItem>>

    @POST("api/danmaku/add")
    suspend fun addDanmaku(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<DanmakuItem>

    @POST("api/subtitle/request")
    suspend fun requestSubtitle(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<SubtitleRequestResult>

    @GET("api/user/messages")
    suspend fun getUserMessages(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 50,
        @Query("type") type: String? = null
    ): ApiResponse<PageData<UserMessage>>

    @GET("api/user/messages/detail")
    suspend fun getUserMessageDetail(
        @Query("messageId") messageId: String? = null,
        @Query("messageKey") messageKey: String? = null
    ): ApiResponse<UserMessage>

    @GET("api/user/messages/unread-count")
    suspend fun getUserMessageUnreadCount(): ApiResponse<UserMessageUnread>

    @POST("api/user/messages/read")
    suspend fun markUserMessagesRead(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<UserMessageUnread>

    @GET("api/user/devices")
    suspend fun getUserDevices(): ApiResponse<UserDevicePayload>

    @POST("api/user/devices/kick")
    suspend fun kickUserDevice(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<UserDevicePayload>


    // ============ 小说 ============

    @GET("api/book/list")
    suspend fun getBookList(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 50,
        @Query("bookName") bookName: String? = null,
        @Query("categoryId") categoryId: String? = null,
        @Query("categoryName") categoryName: String? = null,
        @Query("classId") classId: String? = null,
        @Query("classesname") classesname: String? = null
    ): ApiResponse<PageData<BookItem>>

    @GET("api/book/detail/{bookId}")
    suspend fun getBookDetail(
        @Path("bookId") bookId: String
    ): ApiResponse<BookItem>

    @GET("api/book/getIndex/{id}")
    suspend fun getBookIndexRaw(
        @Path("id") id: String,
        @Query("pageNum") pageNum: Int? = null,
        @Query("pageSize") pageSize: Int? = null
    ): ApiResponse<JsonElement>

    @GET("api/book/chapter/{id}")
    suspend fun getBookChapterRaw(
        @Path("id") id: String
    ): ApiResponse<JsonElement>


    @GET("api/user/book-favorites")
    suspend fun getBookFavorites(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): ApiResponse<PageData<BookItem>>

    @GET("api/user/book-favorites/check")
    suspend fun checkBookFavorite(@Query("bookId") bookId: String): ApiResponse<CloudFavoriteCheckResult>

    @POST("api/user/book-favorites/toggle")
    suspend fun toggleBookFavorite(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<CloudFavoriteToggleResult>

    @GET("api/user/book-read/list")
    suspend fun getBookReadHistory(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): ApiResponse<PageData<BookReadRecord>>

    @POST("api/user/book-read/save")
    suspend fun saveBookReadProgress(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<BookReadRecord>

    @POST("api/user/book-read/delete")
    suspend fun deleteBookReadHistory(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<Map<String, Any>>

    @GET("api/user/comic-read/list")
    suspend fun getComicReadHistory(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): ApiResponse<PageData<ComicReadRecord>>

    @POST("api/user/comic-read/save")
    suspend fun saveComicReadProgress(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<ComicReadRecord>

    @POST("api/user/comic-read/delete")
    suspend fun deleteComicReadHistory(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiResponse<Map<String, Any>>

    @GET("api/book/social")
    suspend fun getBookSocial(@Query("bookId") bookId: String): ApiResponse<BookSocialState>

    @POST("api/book/like")
    suspend fun likeBook(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<BookSocialState>

    @POST("api/book/tip")
    suspend fun tipBook(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiResponse<Map<String, Any>>

    @GET("api/book/categoryList")
    suspend fun getBookCategoryList(): ApiResponse<JsonElement>

}
