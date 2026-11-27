package com.miaowufm.player.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miaowufm.player.BuildConfig
import com.miaowufm.player.data.api.AuthInterceptor
import com.miaowufm.player.data.api.AvatarUrlResolver
import com.miaowufm.player.data.api.NetworkAvailability
import com.miaowufm.player.data.api.RetrofitClient
import com.miaowufm.player.data.api.NetworkEnvironment
import com.miaowufm.player.data.book.NovelReaderEngine
import com.miaowufm.player.data.media.DramaDetailResourceEngine
import com.miaowufm.player.data.media.SeriesResourceEngine
import com.miaowufm.player.data.auth.CloudAccountStore
import com.miaowufm.player.data.auth.AppControlStore
import com.miaowufm.player.data.auth.DeviceIdFeatureStore
import com.miaowufm.player.data.cache.LocalLibrarySyncStore
import com.miaowufm.player.data.cache.CloudLibraryDeleteStore
import com.miaowufm.player.data.cache.LocalBookLibraryStore
import com.miaowufm.player.data.cache.LocalDramaLibraryStore
import com.miaowufm.player.data.cache.AvatarPreloader
import com.miaowufm.player.data.cache.ComicHistoryStore
import com.miaowufm.player.data.cache.ComicChapterCacheStore
import com.miaowufm.player.data.comic.ComicSourceManager
import com.miaowufm.player.data.model.*
import com.miaowufm.player.data.repo.MiaoWuRepository
import com.miaowufm.player.data.repo.CloudLoginExpiredException
import com.miaowufm.player.download.OfflineContentManager
import com.miaowufm.player.download.OfflineContentType
import com.miaowufm.player.player.PlayerState
import com.miaowufm.player.player.TrackInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.security.MessageDigest

data class BackendUiState(
    val isChecking: Boolean = true,
    val installationRequired: Boolean = false,
    val installUrl: String = "",
    val message: String = "",
    val health: BackendHealthData? = null,
    val offlineCacheMode: Boolean = false,
    val clientSessionError: String = "",
    val adminSettingsUrl: String = ""
)

data class HomeUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val columns: List<IndexColumn> = emptyList(),
    val memberInfo: MemberInfo? = null,
    val banners: List<HomeBanner> = emptyList(),
    val notices: List<String> = emptyList(),
    val noticeItemsByChannel: Map<String, List<String>> = emptyMap(),
    val noticeMarquee: Boolean = true,
    val noticeSpeed: Int = 1,
    val showBannerJsonPage: Boolean = false,
    val bannerJsonTitle: String = "相关列表",
    val bannerJsonItems: List<DramaItem> = emptyList(),
    val bannerJsonLoading: Boolean = false,
    val bannerJsonError: String? = null,
    val showHomeMessagePage: Boolean = false,
    val homeMessage: UserMessage? = null,
    val homeMessageLoading: Boolean = false,
    val homeMessageError: String? = null,
    val pendingColumnTarget: String? = null
)

data class DramaListUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val items: List<DramaItem> = emptyList(),
    val total: Long = 0,
    val currentPage: Int = 1,
    val isLoadingMore: Boolean = false,
    val keyword: String = "",
    val classId: String = "",
    val classesname: String = "",
    val labelId: String = "",
    val tag: String = ""
)


data class DramaClassUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val classes: List<DramaClassItem> = emptyList(),
    val selectedClassId: String = "",
    val selectedClassName: String = "全部"
)

enum class SeriesContentType(val key: String, val title: String) {
    Drama("drama", "广播剧"),
    Comic("comic", "漫画"),
    Book("book", "小说")
}

data class SeriesClassUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val groupsByType: Map<String, List<SeriesClassGroup>> = emptyMap()
)

data class CommunityUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isSubmitting: Boolean = false,
    val topics: List<CommunityTopic> = emptyList(),
    val posts: List<CommunityPost> = emptyList(),
    val total: Long = 0,
    val currentPage: Int = 1,
    val scope: String = "recommend",
    val selectedTopic: String = "recommend",
    val keyword: String = "",
    val config: CommunityConfigData = CommunityConfigData(),
    val configLoading: Boolean = false,
    val configError: String? = null,
    val groupSort: String = "latest",
    val selectedTag: String = "",
    val selectedGroupTab: String = "posts",
    val error: String? = null,
    val selectedPost: CommunityPost? = null,
    val detailLoading: Boolean = false,
    val selectedUser: CommunityUserProfile? = null,
    val selectedUserPosts: List<CommunityPost> = emptyList(),
    val userProfileLoading: Boolean = false,
    val userProfileError: String? = null,
    val searchKeyword: String = "",
    val searchPosts: List<CommunityPost> = emptyList(),
    val searchUsers: List<CommunityUserSummary> = emptyList(),
    val searchLoading: Boolean = false,
    val searchError: String? = null,
    val relationUsers: List<CommunityUserSummary> = emptyList(),
    val relationLoading: Boolean = false,
    val relationError: String? = null,
    val relationMode: String = "",
    val groupMembers: List<CommunityUserSummary> = emptyList(),
    val groupMembersTotal: Long = 0,
    val groupMembersPage: Int = 0,
    val groupMembersGroupId: String = "",
    val groupMembersLoading: Boolean = false,
    val groupMembersLoadingMore: Boolean = false,
    val groupMembersHasMore: Boolean = false,
    val groupMembersLoadMoreError: String? = null,
    val groupMembersError: String? = null,
    val createdContent: CommunityCreatedContent = CommunityCreatedContent(),
    val createdContentLoading: Boolean = false,
    val createdContentError: String? = null
)

data class CommunityUploadInput(val bytes: ByteArray, val fileName: String, val mimeType: String)

data class ComicListUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val items: List<DramaItem> = emptyList(),
    val total: Long = 0,
    val currentPage: Int = 1,
    val keyword: String = "",
    val classId: String = "",
    val classesname: String = "",
    val labelId: String = ""
)

data class ComicDetailUiState(
    val comicId: String = "",
    val isLoading: Boolean = true,
    val error: String? = null,
    val detail: DramaDetail? = null,
    val seriesList: List<DramaSeries> = emptyList(),
    val currentIndex: Int = 0,
    val seriesDetail: DramaSeriesDetail? = null,
    val adjacentSeriesDetails: Map<Int, DramaSeriesDetail> = emptyMap(),
    val initialPageIndex: Int = 0,
    val isSeriesLoading: Boolean = false,
    val seriesError: String? = null
)

data class BookListUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val items: List<BookItem> = emptyList(),
    val total: Long = 0,
    val currentPage: Int = 1,
    val keyword: String = "",
    val categoryId: String = "",
    val categoryName: String = ""
)

data class BookReaderUiState(
    val bookId: String = "",
    val bookTitle: String = "小说",
    val bookItem: BookItem? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val indexes: List<BookIndex> = emptyList(),
    val currentIndex: BookIndex? = null,
    val content: BookIndexContent? = null,
    val adjacentContents: Map<Int, BookIndexContent> = emptyMap(),
    val loadingChapterIndexes: Set<Int> = emptySet(),
    val chapterLoadErrors: Map<Int, String> = emptyMap(),
    val currentIdx: Int = 0,
    val initialPageIndex: Int = 0,
    val initialPageTotal: Int = 0
)

data class DramaDetailUiState(
    val dramaId: String = "",
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val detail: DramaDetail? = null,
    val comments: List<DramaComment> = emptyList(),
    val commentTotal: Long = 0,
    val commentsLoading: Boolean = false,
    val postedCommentId: String? = null,
    val postedReplyId: String? = null,
    val dramaSocial: DramaSocialState = DramaSocialState(),
    val seriesList: List<DramaSeries> = emptyList(),
    val seriesTotal: Int = 0,
    val seriesPage: Int = 0,
    val isSeriesRefreshing: Boolean = false,
    val isSeriesLoadingMore: Boolean = false,
    val canLoadMoreSeries: Boolean = false,
    val seriesListError: String? = null,
    val seriesDetail: Map<String, DramaSeriesDetail> = emptyMap()
)

enum class SearchTarget(val label: String) {
    Drama("广播剧"),
    Comic("漫画"),
    Book("小说")
}

data class SearchUiState(
    val hasSearched: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val keyword: String = "",
    val target: SearchTarget = SearchTarget.Drama,
    val items: List<DramaItem> = emptyList(),
    val comicItems: List<DramaItem> = emptyList(),
    val bookItems: List<BookItem> = emptyList(),
    val total: Long = 0,
    val hotKeywords: List<String> = emptyList(),
    val isHotSearchLoading: Boolean = false,
    val isHotSearchLoaded: Boolean = false
)


data class ProfileUiState(
    val isCloudLoggedIn: Boolean = false,
    val user: CloudUser? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val favorites: List<DramaItem> = emptyList(),
    val playbackRecords: List<CloudPlaybackRecord> = emptyList(),
    val bookFavorites: List<BookItem> = emptyList(),
    val bookReadHistory: List<BookReadRecord> = emptyList(),
    val comicReadHistory: List<ComicReadRecord> = emptyList(),
    val favoriteTotal: Long = 0,
    val playbackTotal: Long = 0,
    val bookFavoriteTotal: Long = 0,
    val bookReadHistoryTotal: Long = 0,
    val comicReadHistoryTotal: Long = 0,
    val vipStatus: VipStatus = VipStatus(),
    val vipPlans: VipPlansData? = null,
    val isLoadingVipPlans: Boolean = false,
    val lastVipOrder: VipOrderResult? = null,
    // A QR dialog is an explicit result of the user's latest create-order action.
    // Polling and app resume may update an order, but must never reopen it.
    val visibleVipPaymentOrderNo: String? = null,
    val isOpeningVipPaymentDialog: Boolean = false,
    val messages: List<UserMessage> = emptyList(),
    val unreadMessageCount: Int = 0,
    val isLoadingMessages: Boolean = false,
    val messagesLoadCompleted: Boolean = false,
    val messagesError: String? = null,
    val coinWallet: CoinWallet = CoinWallet(),
    val coinLedger: List<CoinLedgerItem> = emptyList(),
    val isSigningInCoin: Boolean = false,
    val avatarVersion: Long = 0L,
    val isAvatarUploading: Boolean = false,
    val isSyncingPlayback: Boolean = false,
    val libraryStorageMode: String = "local",
    val libraryStorageStatusText: String = "本地记录",
    val cloudLibrarySyncActive: Boolean = false,
    val localLibraryPendingSync: Boolean = false,
    val devicePayload: UserDevicePayload = UserDevicePayload(),
    val isLoadingDevices: Boolean = false,
    val showEmailBindGuide: Boolean = false,
    val emailBindGuideMessage: String = "",
    val showDeviceLoginAccountPicker: Boolean = false,
    val deviceLoginAccounts: List<DeviceLoginAccount> = emptyList(),
    val inviteSummary: InviteSummaryData? = null,
    val isLoadingInviteSummary: Boolean = false,
    val certification: CertificationPayload? = null,
    val isLoadingCertification: Boolean = false,
    val isSubmittingBanAppeal: Boolean = false,
    val showAccountNormalizeGuide: Boolean = false,
    val accountNormalizeGuideMessage: String = "",
    val showDeleteAccountDialog: Boolean = false
)


data class AppControlUiState(
    val isLoading: Boolean = false,
    val config: AppControlConfig? = null,
    val hasAuthoritativeConfig: Boolean = false,
    val pendingAnnouncements: List<NetworkDialogConfig> = emptyList(),
    val pendingAnnouncement: NetworkDialogConfig? = null,
    val pendingMaintenance: com.miaowufm.player.data.model.MaintenanceConfig? = null,
    val pendingUpdate: NetworkDialogConfig? = null,
    val pendingResourcePassword: ResourcePasswordConfig? = null,
    val isVerifyingResourcePassword: Boolean = false
)

data class CoinShopUiState(
    val isLoading: Boolean = false,
    val isPurchasing: Boolean = false,
    val data: CoinShopData? = null,
    val error: String? = null
)

class MainViewModel : ViewModel() {
    private val repository = MiaoWuRepository()
    private val novelReaderEngine = NovelReaderEngine(repository)
    private val dramaDetailResourceEngine = DramaDetailResourceEngine(repository)
    private val seriesResourceEngine = SeriesResourceEngine(repository)
    private var avatarUploadInFlight = false
    private var lastAvatarUploadFingerprint: String? = null
    private var lastAvatarUploadAt: Long = 0L
    private var pendingEmailBindRefreshJob: Job? = null
    private var pendingEmailBindAddress: String = ""
    private var certificationLoadGeneration: Long = 0L

    private fun avatarFingerprint(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { b -> "%02x".format(b) }
    }

    private fun normalizeAvatarUrl(raw: String?): String? = AvatarUrlResolver.resolve(raw)

    private fun normalizeCloudUserAvatar(user: CloudUser?): CloudUser? {
        if (user == null) {
            return null
        }
        // 优先使用 rawAvatarUrl；部分旧服务端的代理头像地址可能不可用，
        // rawAvatarUrl 才是真实可加载头像地址。保留 avatarUrl/avatar 作为旧版服务端兼容。
        val normalizedRaw = normalizeAvatarUrl(user.rawAvatarUrl)
        val normalizedDisplay = normalizeAvatarUrl(user.avatarUrl ?: user.avatar)
        val normalized = normalizedRaw ?: normalizedDisplay
        if (!normalized.isNullOrBlank()) {
            return user.copy(avatarUrl = normalized, avatar = normalized, rawAvatarUrl = normalizedRaw ?: user.rawAvatarUrl)
        }

        // 兼容服务端旧版本或字段名异常：如果这次 /api/user/profile 没带头像，不能把已缓存头像覆盖成空。
        val cached = normalizeAvatarUrl(CloudAccountStore.currentUser?.rawAvatarUrl ?: CloudAccountStore.currentUser?.avatarUrl ?: CloudAccountStore.currentUser?.avatar)
        if (!cached.isNullOrBlank()) {
            return user.copy(avatarUrl = cached, avatar = cached)
        }

        return user
    }


    private fun qqNumberFromEmail(email: String): String? {
        val value = email.trim().lowercase()
        val local = value.substringBefore('@')
        val domain = value.substringAfter('@', missingDelimiterValue = "")
        return local.takeIf { domain == "qq.com" && it.matches(Regex("\\d{5,12}")) }
    }

    private fun qqNicknameLooksBad(value: String): Boolean {
        val v = value.trim()
        return v.isBlank() ||
            v.all { it.isDigit() } ||
            v.startsWith("http", ignoreCase = true) ||
            v.contains('�') ||
            v.contains("\uFFFD") ||
            v.any { it.code in 0..31 }
    }

    private fun hasUserCustomNickname(user: CloudUser): Boolean {
        val nicknameValue = user.nickname.trim()
        return nicknameValue.isNotBlank() &&
            !qqNicknameLooksBad(nicknameValue) &&
            nicknameValue != user.account &&
            nicknameValue != user.userId &&
            !nicknameValue.matches(Regex("(?:用户\\d+|QQ用户\\d{4})"))
    }

    private fun hasCloudAvatar(user: CloudUser): Boolean {
        val rawAvatar = (user.avatarUrl ?: user.avatar ?: user.rawAvatarUrl).orEmpty().trim()
        return rawAvatar.isNotBlank() &&
            !rawAvatar.startsWith("content://", ignoreCase = true) &&
            !rawAvatar.startsWith("file://", ignoreCase = true)
    }

    private suspend fun applyQqEmailFallback(user: CloudUser?): CloudUser? {
        user ?: return null
        val qq = qqNumberFromEmail(user.email) ?: return user
        val needsNickname = !hasUserCustomNickname(user)
        val needsAvatar = !hasCloudAvatar(user)
        if (!needsNickname && !needsAvatar) return user

        val qqProfile = repository.getQqProfile(qq).getOrNull()
        val qqAvatar = qqProfile?.avatarUrl.orEmpty()
        val qqNickname = qqProfile?.nickname.orEmpty()
        val localFallback = user.copy(
            nickname = if (needsNickname && qqNickname.isNotBlank()) qqNickname else user.nickname,
            avatarUrl = if (needsAvatar && qqAvatar.isNotBlank()) qqAvatar else user.avatarUrl,
            avatar = if (needsAvatar && qqAvatar.isNotBlank()) qqAvatar else user.avatar
        )

        // 这里不只做 UI 兜底：QQ 邮箱默认头像/昵称需要写进服务端 cloud_users，保证换设备后也能同步。
        return repository.updateCloudProfile(
            nickname = if (needsNickname) qqNickname else "",
            avatarUrl = if (needsAvatar) qqAvatar else ""
        ).getOrNull() ?: localFallback
    }

    fun syncQqProfileInfo() {
        val user = _profileState.value.user ?: run {
            showGlobalMessage("请先登录")
            return
        }
        val qq = qqNumberFromEmail(user.email)
        if (qq == null) {
            showGlobalMessage("当前账号未绑定 QQ 邮箱，无法同步 QQ 信息")
            return
        }
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null, message = null)
            val qqProfile = repository.getQqProfile(qq).getOrElse { error ->
                val msg = error.message ?: "无法获取真实QQ昵称"
                _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                showGlobalMessage(msg)
                return@launch
            }
            val nickname = qqProfile.nickname
            val avatar = qqProfile.avatarUrl
            repository.updateCloudProfile(nickname = nickname, avatarUrl = avatar).fold(
                onSuccess = { updated ->
                    val normalized = normalizeCloudUserAvatar(updated)
                    normalized?.let { CloudAccountStore.updateUser(it) }
                    avatar.takeIf { it.isNotBlank() }?.let { AvatarPreloader.prefetch(it) }
                    _profileState.value = _profileState.value.copy(
                        user = normalized ?: updated,
                        avatarVersion = System.currentTimeMillis(),
                        isLoading = false,
                        message = "QQ 信息已同步"
                    )
                    refreshProfileCloudData(silent = true)
                    showGlobalMessage("QQ 信息已同步")
                },
                onFailure = { e ->
                    val msg = e.message ?: "QQ 信息同步失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    private val _backendState = MutableStateFlow(BackendUiState())
    val backendState: StateFlow<BackendUiState> = _backendState.asStateFlow()

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _listState = MutableStateFlow(DramaListUiState())
    val listState: StateFlow<DramaListUiState> = _listState.asStateFlow()

    private val _dramaClassState = MutableStateFlow(DramaClassUiState())
    val dramaClassState: StateFlow<DramaClassUiState> = _dramaClassState.asStateFlow()

    private val _seriesClassState = MutableStateFlow(SeriesClassUiState())
    val seriesClassState: StateFlow<SeriesClassUiState> = _seriesClassState.asStateFlow()

    private val _comicListState = MutableStateFlow(ComicListUiState())
    val comicListState: StateFlow<ComicListUiState> = _comicListState.asStateFlow()

    private val _communityState = MutableStateFlow(CommunityUiState())
    val communityState: StateFlow<CommunityUiState> = _communityState.asStateFlow()

    private val _comicDetailState = MutableStateFlow(ComicDetailUiState())
    val comicDetailState: StateFlow<ComicDetailUiState> = _comicDetailState.asStateFlow()

    private val _detailState = MutableStateFlow(DramaDetailUiState())
    val detailState: StateFlow<DramaDetailUiState> = _detailState.asStateFlow()

    private val comicDetailSnapshots = LinkedHashMap<String, ComicDetailUiState>()
    private val dramaDetailSnapshots = LinkedHashMap<String, DramaDetailUiState>()
    private val bookReaderSnapshots = LinkedHashMap<String, BookReaderUiState>()

    private fun <T> LinkedHashMap<String, T>.putBounded(key: String, value: T) {
        if (key.isBlank()) return
        remove(key)
        put(key, value)
        while (size > 6) remove(keys.first())
    }

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _bookListState = MutableStateFlow(BookListUiState())
    val bookListState: StateFlow<BookListUiState> = _bookListState.asStateFlow()

    private val _bookReaderState = MutableStateFlow(BookReaderUiState())
    val bookReaderState: StateFlow<BookReaderUiState> = _bookReaderState.asStateFlow()

    private val _profileState = MutableStateFlow(
        ProfileUiState(
            isCloudLoggedIn = CloudAccountStore.isLoggedIn(),
            user = normalizeCloudUserAvatar(CloudAccountStore.currentUser)
        )
    )
    val profileState: StateFlow<ProfileUiState> = _profileState.asStateFlow()

    private val _coinShopState = MutableStateFlow(CoinShopUiState())
    val coinShopState: StateFlow<CoinShopUiState> = _coinShopState.asStateFlow()

    // Keep the second-layer splash in place until the initial control request resolves.
    private val _appControlState = MutableStateFlow(AppControlUiState(isLoading = true))
    val appControlState: StateFlow<AppControlUiState> = _appControlState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _cloudFavoriteDramaIds = MutableStateFlow<Set<String>>(emptySet())
    val cloudFavoriteDramaIds: StateFlow<Set<String>> = _cloudFavoriteDramaIds.asStateFlow()

    private val _cloudFavoriteBookIds = MutableStateFlow<Set<String>>(emptySet())
    val cloudFavoriteBookIds: StateFlow<Set<String>> = _cloudFavoriteBookIds.asStateFlow()

    private val _bookSocialState = MutableStateFlow(BookSocialState())
    val bookSocialState: StateFlow<BookSocialState> = _bookSocialState.asStateFlow()

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn = _isLoggedIn.asStateFlow()

    private var listLoadJob: Job? = null
    private var listRequestKey: String? = null
    private var homeLoadJob: Job? = null
    private var homeAutoRetryJob: Job? = null
    private var appControlJob: Job? = null
    private var homeLoadStartedAt: Long = 0L
    private var homeLastPopulatedAt: Long = 0L
    private var homeAutoRetryAttempt: Int = 0
    private var lastNetworkAvailable: Boolean = NetworkAvailability.hasUsableNetwork()
    private val discoveryAutoRetryAttempts = mutableMapOf<SeriesContentType, Int>()
    private val discoveryAutoRetryJobs = mutableMapOf<SeriesContentType, Job>()
    private val homeLoadStaleAfterMs: Long = 3_000L
    private val homeRefreshFreshnessMs: Long = 60_000L
    private val homeAutoRetryDelaysMs = longArrayOf(1_500L, 3_000L, 6_000L)
    private val discoveryAutoRetryDelaysMs = longArrayOf(1_800L, 3_500L, 7_000L)
    private var dramaDetailJob: Job? = null
    private var dramaDetailAuxJob: Job? = null
    private var dramaRefreshJob: Job? = null
    private var seriesListJob: Job? = null
    private var currentSeriesDramaId: String? = null
    private var comicLoadJob: Job? = null
    private var comicDetailJob: Job? = null
    private var comicSeriesJob: Job? = null
    private var comicSeriesWarmupJob: Job? = null
    private var comicNeighborPrefetchJob: Job? = null
    private var comicSeriesRequestSeq: Long = 0L
    private val comicPrefetchSemaphore = Semaphore(1)
    private val comicSeriesDetailCache = mutableMapOf<String, DramaSeriesDetail>()
    private val comicSeriesPrefetching = mutableSetOf<String>()
    private var bookLoadJob: Job? = null
    private var bookCatalogJob: Job? = null
    private var bookReaderJob: Job? = null
    private val bookChapterLoadJobs = mutableMapOf<String, Job>()
    private var bookReaderGeneration: Long = 0L
    private var requestedBookChapterIndex: Int? = null
    private var requestedBookPageIndex: Int? = null
    private var requestedBookPageTotal: Int? = null
    private var requestedComicChapterIndex: Int? = null
    private var requestedComicPageIndex: Int? = null
    private var requestedComicChapterSeriesId: String? = null

    private val dramaListPageSize = 50
    private val dramaSeriesPageSize = 200
    private var lastCloudPlaybackSaveAt = 0L
    private var lastCloudPlaybackSaveKey: String? = null
    private var profileRefreshJob: Job? = null
    private var socialLoginJob: Job? = null
    private val _socialBindings = MutableStateFlow(SocialBindingsData())
    val socialBindings: StateFlow<SocialBindingsData> = _socialBindings.asStateFlow()
    private var lastProfileRefreshCompletedAt: Long = 0L
    private val profileRefreshFreshnessMs = 30_000L
    private var vipStatusFastRefreshJob: Job? = null
    private var vipResourceAccessJob: Job? = null
    private var vipPlansLoadJob: Job? = null
    private var vipOrderCreateJob: Job? = null
    private var searchJob: Job? = null
    private var hotSearchJob: Job? = null
    private val recentSearches = object : LinkedHashMap<String, SearchUiState>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SearchUiState>?): Boolean = size > 16
    }

    /**
     * Cancelling a job may run its finally block immediately on Main.immediate. Some of those
     * blocks remove themselves from the same map, so never cancel while iterating map.values.
     */
    private fun <K> cancelAndClearJobs(jobs: MutableMap<K, Job>) {
        val pending = jobs.values.toList()
        jobs.clear()
        pending.forEach { it.cancel() }
    }
    private var appIsForeground: Boolean = false
    private val vipOrderPollDelaysMs = longArrayOf(3_000L, 5_000L, 8_000L, 13_000L, 21_000L, 30_000L)

    private fun showGlobalMessage(message: String?) {
        val text = message?.takeIf { it.isNotBlank() } ?: return
        _snackbarMessages.tryEmit(text)
    }

    private fun isCloudLoginExpiredError(error: Throwable?): Boolean = error is CloudLoginExpiredException

    private fun applyCloudLoggedOutState(message: String? = null, showMessage: Boolean = false) {
        val wasVipActive = currentVipActive()
        CloudAccountStore.clear()
        vipStatusFastRefreshJob?.cancel()
        vipStatusFastRefreshJob = null
        _cloudFavoriteDramaIds.value = emptySet()
        _cloudFavoriteBookIds.value = emptySet()
        val keepVipPlans = _profileState.value.vipPlans
        _profileState.value = ProfileUiState(
            isCloudLoggedIn = false,
            vipPlans = keepVipPlans,
            message = message
        )
        applyLocalLibraryState(message = message)
        // 只有从 VIP/管理员态真正掉到普通态时才清掉 VIP 免密令牌并立即恢复资源密码闸门；
        // 普通用户已经手动验证过的资源密码令牌不会因为云账号退出而被误清。
        if (wasVipActive) openResourcePasswordGateImmediatelyAfterVipLoss()
        if (showMessage && !message.isNullOrBlank()) showGlobalMessage(message)
    }

    private fun openResourcePasswordGateImmediatelyAfterVipLoss() {
        if (currentVipActive()) return
        AppControlStore.clearResourceAccess()

        val cached = _appControlState.value.config?.resourcePassword
        if (cached?.enabled == true) {
            _appControlState.value = _appControlState.value.copy(
                isLoading = false,
                pendingResourcePassword = cached.copy(enabled = true),
                isVerifyingResourcePassword = false
            )
            return
        }

        // 极少数情况下控制配置尚未缓存，只请求独立轻量接口；不再串行等待完整控制配置和首页资源。
        viewModelScope.launch(Dispatchers.IO) {
            repository.getResourcePasswordStatus().onSuccess { remote ->
                if (!remote.enabled || currentVipActive()) return@onSuccess
                withContext(Dispatchers.Main.immediate) {
                    if (currentVipActive()) return@withContext
                    _appControlState.value = _appControlState.value.copy(
                        isLoading = false,
                        pendingResourcePassword = remote.copy(enabled = true),
                        isVerifyingResourcePassword = false
                    )
                }
            }
        }
    }

    private fun userToVipStatus(user: CloudUser?): VipStatus {
        if (user == null) return VipStatus()
        val active = user.isAdmin || user.vipPermanent || user.vipExpireAt > (System.currentTimeMillis() / 1000L) || user.isVip
        return VipStatus(
            isVip = active,
            vipExpireAt = if (user.isAdmin) 0 else user.vipExpireAt,
            vipPermanent = user.isAdmin || user.vipPermanent,
            vipLevel = if (user.isAdmin) "ADMIN" else user.vipLevel,
            vipSource = if (user.isAdmin) "admin-group" else user.vipSource,
            vipName = if (user.isAdmin) user.adminBadge.ifBlank { "管理员" } else if (active) "VIP会员" else "普通用户",
            userGroup = user.userGroup,
            groupName = user.groupName,
            role = user.role,
            isAdmin = user.isAdmin,
            adminBadge = user.adminBadge
        )
    }

    private fun currentVipActive(): Boolean {
        val status = _profileState.value.vipStatus
        val now = System.currentTimeMillis() / 1000
        val statusActive = status.isAdmin || status.vipPermanent || status.vipExpireAt > now
        return statusActive || userToVipStatus(_profileState.value.user).isVip
    }

    private fun localFavoriteItems(): List<DramaItem> = LocalDramaLibraryStore.favorites()
    private fun localPlaybackRecords(): List<CloudPlaybackRecord> = LocalDramaLibraryStore.playbackRecords()
    private fun localBookFavorites(): List<BookItem> = LocalBookLibraryStore.favorites()
    private fun localBookReadHistory(): List<BookReadRecord> = LocalBookLibraryStore.readHistory()

    /**
     * A client update must not make a resumable local history entry look empty merely because an
     * older cloud payload omits its millisecond fields. Cloud remains authoritative whenever it
     * supplies a complete progress pair; the local snapshot only fills missing values.
     */
    private fun mergePlaybackProgress(
        cloudRecords: List<CloudPlaybackRecord>,
        localRecords: List<CloudPlaybackRecord> = localPlaybackRecords()
    ): List<CloudPlaybackRecord> {
        val localBySeries = localRecords.associateBy { it.dramaId to it.seriesId }
        return cloudRecords.map { cloud ->
            val local = localBySeries[cloud.dramaId to cloud.seriesId] ?: return@map cloud
            val position = cloud.positionMs.takeIf { it > 0L } ?: local.positionMs
            val duration = cloud.durationMs.takeIf { it > 0L } ?: local.durationMs
            val percent = cloud.progressPercent.takeIf { it > 0 } ?: when {
                duration > 0L -> ((position * 100L) / duration).toInt().coerceIn(0, 100)
                else -> local.progressPercent
            }
            cloud.copy(
                positionMs = position.coerceAtLeast(0L),
                durationMs = duration.coerceAtLeast(0L),
                progressPercent = percent
            )
        }
    }

    private fun cloudLibraryUserKey(user: CloudUser? = CloudAccountStore.currentUser): String {
        return user?.userId?.takeIf { it.isNotBlank() } ?: user?.account?.takeIf { it.isNotBlank() } ?: "default"
    }

    private fun markCloudLibraryDeleted(kind: String, id: String, user: CloudUser? = CloudAccountStore.currentUser) {
        CloudLibraryDeleteStore.mark(cloudLibraryUserKey(user), kind, id)
    }

    private fun unmarkCloudLibraryDeleted(kind: String, id: String, user: CloudUser? = CloudAccountStore.currentUser) {
        CloudLibraryDeleteStore.unmark(cloudLibraryUserKey(user), kind, id)
    }

    private fun cloudDeletedIds(kind: String, user: CloudUser? = CloudAccountStore.currentUser): Set<String> {
        return CloudLibraryDeleteStore.ids(cloudLibraryUserKey(user), kind)
    }

    private fun isComicLike(item: DramaItem): Boolean =
        ComicSourceManager.isExternalContent(item.dramaId) ||
            item.libraryContentKind() == LibraryContentKind.COMIC

    private fun asComicFavorite(item: DramaItem): DramaItem {
        return item.copy(
            dramaType = 1,
            contentType = "comic",
            dramaLabelNameList = (item.dramaLabelNameList.orEmpty() + "漫画").distinct(),
            comicsCover = item.comicsCover ?: item.displayCoverUrl
        )
    }

    private fun knownComicContentIds(extra: Collection<String> = emptyList()): Set<String> = buildSet {
        addAll(extra.filter { it.isNotBlank() })
        addAll(ComicHistoryStore.favoriteIds())
        addAll(ComicHistoryStore.list().map { it.comicId }.filter { it.isNotBlank() })
        addAll(_comicListState.value.items.map { it.dramaId }.filter { it.isNotBlank() })
        addAll(
            _homeState.value.columns
                .asSequence()
                .filter { it.homeContentChannel() == HomeContentChannel.COMIC }
                .flatMap { it.data.orEmpty().asSequence() }
                .map { it.dramaId }
                .filter { it.isNotBlank() }
                .toList()
        )
    }

    private fun normalizeFavoriteContentKinds(items: List<DramaItem>, knownComicIds: Set<String>): List<DramaItem> =
        items.map { item ->
            if (item.dramaId in knownComicIds || isComicLike(item)) asComicFavorite(item) else item
        }

    private fun localLibraryFingerprint(): String {
        val material = buildString {
            localFavoriteItems().forEach { append("f:").append(it.dramaId).append('|') }
            localPlaybackRecords().forEach { append("p:").append(it.dramaId).append(':').append(it.seriesId).append(':').append(it.updatedAt).append('|') }
            localBookFavorites().forEach { append("bf:").append(it.bookId).append('|') }
            localBookReadHistory().forEach { append("br:").append(it.bookId).append(':').append(it.indexId).append(':').append(it.updatedAt).append('|') }
            ComicHistoryStore.list().forEach { append("cr:").append(it.comicId).append(':').append(it.seriesId).append(':').append(it.updatedAt).append('|') }
        }
        if (material.isBlank()) return ""
        val bytes = MessageDigest.getInstance("SHA-256").digest(material.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun applyLocalLibraryState(message: String? = null) {
        val favorites = normalizeFavoriteContentKinds(localFavoriteItems(), knownComicContentIds())
        val playback = localPlaybackRecords()
        val bookFavorites = localBookFavorites()
        val bookRead = localBookReadHistory()
        val comicRead = ComicHistoryStore.list()
        _cloudFavoriteDramaIds.value = favorites.map { it.dramaId }.toSet() + ComicHistoryStore.favoriteIds()
        _cloudFavoriteBookIds.value = bookFavorites.map { it.bookId }.toSet()
        _profileState.value = _profileState.value.copy(
            favorites = favorites,
            playbackRecords = playback,
            bookFavorites = bookFavorites,
            bookReadHistory = bookRead,
            comicReadHistory = comicRead,
            favoriteTotal = favorites.size.toLong(),
            playbackTotal = playback.size.toLong(),
            bookFavoriteTotal = bookFavorites.size.toLong(),
            bookReadHistoryTotal = bookRead.size.toLong(),
            comicReadHistoryTotal = comicRead.size.toLong(),
            libraryStorageMode = "local",
            libraryStorageStatusText = if (CloudAccountStore.isLoggedIn()) "本地记录（未开通 VIP 或 VIP 已到期，已停止云端同步）" else "本地记录（未登录云账号）",
            cloudLibrarySyncActive = false,
            localLibraryPendingSync = localLibraryFingerprint().isNotBlank(),
            isSyncingPlayback = false,
            isLoading = false,
            message = message ?: _profileState.value.message
        )
    }

    private suspend fun syncLocalLibraryToCloudIfNeeded(user: CloudUser?, vipStatus: VipStatus) {
        if (user == null || !vipStatus.isVip) return
        val userKey = user.userId.ifBlank { user.account }
        val fingerprint = localLibraryFingerprint()
        if (fingerprint.isBlank() || LocalLibrarySyncStore.isSynced(userKey, fingerprint)) return
        val deletedDramaFavorites = CloudLibraryDeleteStore.ids(userKey, CloudLibraryDeleteStore.DRAMA_FAVORITE)
        val deletedDramaPlayback = CloudLibraryDeleteStore.ids(userKey, CloudLibraryDeleteStore.DRAMA_PLAYBACK)
        val deletedBookFavorites = CloudLibraryDeleteStore.ids(userKey, CloudLibraryDeleteStore.BOOK_FAVORITE)
        val deletedBookRead = CloudLibraryDeleteStore.ids(userKey, CloudLibraryDeleteStore.BOOK_READ)
        localFavoriteItems()
            .filterNot { it.dramaId in deletedDramaFavorites }
            .forEach { item -> repository.toggleCloudFavoriteItem(item, favorite = true, isComic = isComicLike(item)) }
        localPlaybackRecords()
            .filterNot { it.dramaId in deletedDramaPlayback }
            .forEach { record ->
            repository.saveCloudPlayback(
                dramaId = record.dramaId,
                dramaName = record.name,
                coverImgUrl = record.coverImgUrl,
                seriesId = record.seriesId,
                seriesName = record.seriesName,
                positionMs = record.positionMs,
                durationMs = record.durationMs
            )
        }
        localBookFavorites().filterNot { it.bookId in deletedBookFavorites }.forEach { book -> repository.toggleBookFavorite(book, favorite = true) }
        localBookReadHistory().filterNot { it.bookId in deletedBookRead }.forEach { record ->
            repository.saveBookReadProgress(
                book = BookItem(bookId = record.bookId, bookName = record.bookName.ifBlank { record.name }, coverImgUrl = record.coverImgUrl),
                bookId = record.bookId,
                bookName = record.bookName.ifBlank { record.name },
                coverImgUrl = record.coverImgUrl,
                indexId = record.indexId,
                indexName = record.indexName,
                chapterIndex = record.chapterIndex,
                chapterTotal = record.chapterTotal,
                pageIndex = record.pageIndex,
                pageTotal = record.pageTotal,
                progressPercent = record.progressPercent
            )
        }
        LocalLibrarySyncStore.markSynced(userKey, fingerprint)
    }

    private fun closeResourcePasswordGateForVip(loadHomeIfWaiting: Boolean = true) {
        if (!currentVipActive()) return
        val hadGate = _appControlState.value.pendingResourcePassword != null ||
            _homeState.value.error?.contains("资源") == true
        val config = currentResourcePasswordConfig()
        if (config?.enabled == true && !AppControlStore.hasValidResourceAccess(resourcePasswordKey(config))) {
            if (vipResourceAccessJob?.isActive == true) return
            _appControlState.value = _appControlState.value.copy(isVerifyingResourcePassword = true)
            vipResourceAccessJob = viewModelScope.launch {
                try {
                    if (ensureVipResourceAccess(config)) {
                        closeResourcePasswordGateForVip(loadHomeIfWaiting || hadGate)
                    } else {
                        _appControlState.value = _appControlState.value.copy(isVerifyingResourcePassword = false)
                    }
                } finally {
                    vipResourceAccessJob = null
                }
            }
            return
        }
        _appControlState.value = _appControlState.value.copy(
            pendingResourcePassword = null,
            isVerifyingResourcePassword = false
        )
        if (loadHomeIfWaiting && hadGate) {
            loadHome()
        }
    }

    /** VIP 免密码仍需先向服务端领取资源令牌，不能只隐藏本地弹窗。 */
    private suspend fun ensureVipResourceAccess(config: ResourcePasswordConfig? = currentResourcePasswordConfig()): Boolean {
        if (!currentVipActive() || config?.enabled != true) return true
        if (!com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("resource_password")) return true
        val key = resourcePasswordKey(config)
        if (AppControlStore.hasValidResourceAccess(key)) {
            AppControlStore.setResourceAccessRequired(false)
            return true
        }
        return repository.requestVipResourceAccess()
            .onSuccess { AppControlStore.setResourceAccessRequired(false) }
            .isSuccess
    }

    fun requireVip(feature: String = "该功能") {
        showGlobalMessage("开通 VIP 后可使用$feature")
    }

    fun showMessage(message: String) {
        showGlobalMessage(message)
    }

    init {
        // 未登录时也先装载本地收藏/历史，追剧页无需依赖云账号才能使用。
        if (!CloudAccountStore.isLoggedIn()) applyLocalLibraryState()
        // 本地漫画历史可能包含较大的 JSON，启动时在 IO 线程解析，避免首帧卡顿。
        viewModelScope.launch(Dispatchers.IO) {
            val records = ComicHistoryStore.list()
            withContext(Dispatchers.Main.immediate) {
                _profileState.value = _profileState.value.copy(
                    comicReadHistory = records,
                    comicReadHistoryTotal = records.size.toLong()
                )
            }
        }
        viewModelScope.launch {
            CloudAccountStore.loginState.collect { loggedIn ->
                if (!loggedIn && _profileState.value.isCloudLoggedIn) {
                    applyCloudLoggedOutState()
                }
            }
        }
        viewModelScope.launch {
            NetworkAvailability.availability.collect { available ->
                val recovered = available && !lastNetworkAvailable
                lastNetworkAvailable = available
                if (!recovered) return@collect
                // 网络可能恰好在启动健康检查期间恢复；等待启动检查落定后再补拉，
                // 避免一次恢复事件因为 isChecking=true 被永久丢掉。
                repeat(20) {
                    if (!_backendState.value.isChecking) {
                        if (_backendState.value.offlineCacheMode || !_isLoggedIn.value) {
                            retryBackendConnection()
                        } else {
                            loadAppControl()
                            refreshEmptyContentAfterNetworkRecovery()
                        }
                        return@collect
                    }
                    delay(500L)
                }
            }
        }
        viewModelScope.launch {
            if (!NetworkAvailability.hasUsableNetwork()) {
                enterOfflineCacheMode("设备当前没有可用网络")
                return@launch
            }

            val backendReady = checkBackendBeforeStartup()
            if (!backendReady) return@launch

            _isLoggedIn.value = withContext(Dispatchers.IO) { RetrofitClient.loginSync() }
            if (!_isLoggedIn.value) {
                val error = AuthInterceptor.lastLoginError
                    ?.takeIf { it.isNotBlank() }
                    ?: "客户端引导密钥不匹配或后端会话创建失败"
                if (AuthInterceptor.lastLoginNetworkFailure) {
                    enterOfflineCacheMode(error)
                    return@launch
                }

                val adminUrl = RetrofitClient.baseUrl.trimEnd('/') + "/admin/settings"
                _backendState.value = _backendState.value.copy(
                    isChecking = false,
                    offlineCacheMode = false,
                    clientSessionError = "$error。请检查后台 CLIENT_BOOTSTRAP_KEY 是否和客户端 build.gradle.kts 中的 MIAOWU_CLIENT_BOOTSTRAP_KEY 一致。",
                    adminSettingsUrl = adminUrl
                )
                _homeState.value = HomeUiState(isLoading = false, error = "客户端会话创建失败，暂时停止加载接口，避免连续 401。")
                _listState.value = DramaListUiState(isLoading = false, error = "客户端会话创建失败，请先同步 CLIENT_BOOTSTRAP_KEY。")
                showGlobalMessage("客户端会话创建失败，请同步 CLIENT_BOOTSTRAP_KEY")
                return@launch
            }

            // 首页取数是这条启动链上最慢的一段，而它只依赖"会话已建立"。与下面的控制面请求并发发出，
            // 清数据后的首次启动因此提前一个完整往返才能看到内容。
            // 强制更新闸门没有被绕过：pendingUpdate 只可能在 loadAppControlBlocking 返回后才非空；
            // 且服务端对旧版本本身就回 426（实测 /api/manwa/home 缺 X-App-Version-Code 时），
            // 早发的请求即使发出去也拿不到受保护内容。
            val homeJob = launch { loadHome() }

            // 资源密码是普通用户入口闸门；已登录 VIP/管理员可免弹。
            // 先拉状态，避免普通用户直接进入资源；随后刷新 VIP，若确认是 VIP 则立即关闭闸门并加载首页。
            loadAppControlBlocking()

            updateResourceBlockedMessage()?.let { message ->
                // 闸门命中要撤掉已经飞出去的首页请求，再落错误态。
                // 必须撤 homeLoadJob 本身：loadHome 把网络协程挂在 viewModelScope 上，不是 homeJob 的子任务，
                // 只 cancel homeJob 会留下它在之后把错误态覆盖成内容。
                homeLoadJob?.cancel()
                homeJob.cancel()
                _homeState.value = HomeUiState(isLoading = false, error = message)
                _listState.value = DramaListUiState(isLoading = false, error = message)
                return@launch
            }

            var vipResourceReady = true
            if (CloudAccountStore.isLoggedIn()) {
                repository.getVipStatus().getOrNull()?.let { vip ->
                    _profileState.value = _profileState.value.copy(vipStatus = vip)
                    if (vip.isVip) {
                        vipResourceReady = ensureVipResourceAccess()
                        if (vipResourceReady) closeResourcePasswordGateForVip(loadHomeIfWaiting = false)
                    }
                }
            } else {
                loadVipPlans()
            }

            // 普通用户也可以正常浏览首页、分类、列表和详情；真正请求正文/媒体时，
            // 服务端才会返回资源闸门，届时再显示资源密码弹窗。
            if (currentVipActive() && vipResourceReady) {
                closeResourcePasswordGateForVip(loadHomeIfWaiting = false)
            }
            loadHome()
        }
    }

    private suspend fun checkBackendBeforeStartup(): Boolean {
        _backendState.value = BackendUiState(isChecking = true)
        return repository.getBackendHealth().fold(
            onSuccess = { health ->
                if (health.installationRequired) {
                    val installUrl = buildInstallUrl(health.installUrl)
                    val message = health.message ?: "后端尚未完成安装，请先完成数据库安装引导"
                    _backendState.value = BackendUiState(
                        isChecking = false,
                        installationRequired = true,
                        installUrl = installUrl,
                        message = message,
                        health = health
                    )
                    _homeState.value = HomeUiState(isLoading = false, error = "$message：$installUrl")
                    false
                } else {
                    _backendState.value = BackendUiState(isChecking = false, health = health)
                    true
                }
            },
            onFailure = { error ->
                enterOfflineCacheMode(error.message ?: "网络不可用或后端连接失败")
                false
            }
        )
    }

    private fun enterOfflineCacheMode(reason: String) {
        val message = reason.takeIf { it.isNotBlank() } ?: "网络不可用或后端连接失败"
        _backendState.value = BackendUiState(
            isChecking = false,
            offlineCacheMode = true,
            message = message
        )
        _homeState.value = HomeUiState(isLoading = false, error = "网络加载失败")
        _listState.value = DramaListUiState(isLoading = false, error = "网络加载失败")
        _appControlState.value = AppControlUiState(isLoading = false)
    }


    fun retryBackendConnection(onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            if (!NetworkAvailability.hasUsableNetwork()) {
                enterOfflineCacheMode("设备当前没有可用网络")
                onResult(false)
                return@launch
            }
            val backendReady = checkBackendBeforeStartup()
            if (!backendReady) {
                onResult(false)
                return@launch
            }
            val loggedIn = withContext(Dispatchers.IO) { RetrofitClient.loginSync() }
            if (!loggedIn) {
                enterOfflineCacheMode(
                    AuthInterceptor.lastLoginError?.takeIf { it.isNotBlank() }
                        ?: "后端会话创建失败"
                )
                onResult(false)
                return@launch
            }
            _isLoggedIn.value = true
            _backendState.value = _backendState.value.copy(
                isChecking = false,
                offlineCacheMode = false,
                message = "",
                clientSessionError = ""
            )
            loadAppControlBlocking()
            // 资源广告/密码只保护正文、列表页请求的媒体字节；首页、列表、详情必须照常浏览。
            closeResourcePasswordGateForVip(loadHomeIfWaiting = false)
            refreshEmptyContentAfterNetworkRecovery()
            onResult(true)
        }
    }

    private fun buildInstallUrl(path: String?): String {
        val base = RetrofitClient.baseUrl.trimEnd('/')
        val installPath = path?.takeIf { it.isNotBlank() } ?: "/install"
        return if (installPath.startsWith("http://") || installPath.startsWith("https://")) {
            installPath
        } else {
            base + "/" + installPath.trimStart('/')
        }
    }

    // 控制配置一次冷启动会被两处同时要求（onResume 与启动协程），用它压掉重复网络请求。
    private var appControlLastStartedAt: Long = 0L
    private val appControlFreshMs: Long = 4_000L

    fun loadAppControl(force: Boolean = false) {
        // 不让后台已关闭的旧资源密码状态在网络请求完成前继续挡住真实资源。
        // 服务端仍是最终鉴权方：若后台实际开启，资源请求返回 423/460 时会重新拉起闸门。
        AppControlStore.setResourceAccessRequired(false)
        _appControlState.value = _appControlState.value.copy(
            pendingResourcePassword = null,
            isVerifyingResourcePassword = false
        )
        // 冷启动时 MainActivity.onResume 与启动协程会同时要求控制配置，重复拉取拿不到任何新信息，
        // 只会让 /api/app/control 与 /api/app/resource-password/status 各多打一遍。
        // 闸门本地状态已经在上面立即清掉，所以这里跳过网络是安全的。
        // 但 force=true 是用户在界面上按了「刷新」：新鲜度窗口是给去重用的，不是用来吞掉主动刷新的。
        val inFlightOrFresh = !force && (appControlJob?.isActive == true ||
            (appControlLastStartedAt > 0L &&
                System.currentTimeMillis() - appControlLastStartedAt < appControlFreshMs))
        if (inFlightOrFresh) return
        appControlJob?.cancel()
        appControlJob = viewModelScope.launch { loadAppControlBlocking(force = force) }
    }

    fun checkForAppUpdate(onResult: (updateAvailable: Boolean, message: String) -> Unit = { _, _ -> }) {
        appControlJob?.cancel()
        appControlJob = viewModelScope.launch {
            _appControlState.value = _appControlState.value.copy(isLoading = true)
            try {
                checkForAppUpdateBody(onResult)
            } finally {
                // 与 loadAppControlBlocking 同一件事：被 cancel 或抛异常时不能把 isLoading 留在 true，
                // 否则授权中心那个按钮会一直「正在刷新…」点不动。
                if (appControlJob?.isActive != true && _appControlState.value.isLoading) {
                    _appControlState.value = _appControlState.value.copy(isLoading = false)
                }
            }
        }
    }

    private suspend fun checkForAppUpdateBody(
        onResult: (updateAvailable: Boolean, message: String) -> Unit
    ) {
        val result = repository.getAppControl()
        val config = result.getOrNull()
        if (config == null) {
            onResult(false, "检查更新失败，请检查网络后重试")
            return
        }

        NetworkEnvironment.configureSecurity(config.environmentSecurity)
        val update = config.update?.takeIf {
            it.enabled && isUpdateAvailable(it)
        }?.copy(force = true)

        AppControlStore.setUpdateRequired(update != null)
        _appControlState.value = _appControlState.value.copy(
            isLoading = false,
            config = config,
            hasAuthoritativeConfig = true,
            pendingUpdate = update
        )

        if (update != null) {
            onResult(true, "")
        } else {
            onResult(false, "当前已是最新版本")
        }
    }

    /**
     * 资源密码是入口闸门，不能因为启动阶段一次瞬时请求失败就按“未开启”处理。
     * debug/release 共用 main 源集和同一生产接口，因此这里统一做轻量重试，
     * 不使用 BuildConfig.DEBUG 绕过或强制显示。
     */
    private suspend fun loadResourcePasswordStatusWithRetry(): ResourcePasswordConfig? {
        repeat(3) { attempt ->
            repository.getResourcePasswordStatus().getOrNull()?.let { return it }
            if (attempt < 2) delay(180L * (attempt + 1L))
        }
        return null
    }

    private suspend fun loadAppControlBlocking(force: Boolean = false) {
        // 守卫必须放在这里：启动协程是直接调本函数的，只守 loadAppControl() 挡不住它，
        // 结果 onResume 与启动协程各拉一次，/api/app/control 与 resource-password/status 都翻倍。
        if (!force && appControlLastStartedAt > 0L &&
            System.currentTimeMillis() - appControlLastStartedAt < appControlFreshMs
        ) return
        appControlLastStartedAt = System.currentTimeMillis()
        _appControlState.value = _appControlState.value.copy(isLoading = true)
        try {
            loadAppControlBody()
        } finally {
            // 本协程可能在 await 处被 checkForAppUpdate / 下一次刷新 cancel 掉，那样"清加载中"
            // 那行永远跑不到，授权中心按钮就停在「正在刷新…」再也点不动 —— 用户说的"要很久才能再点"。
            // 收尾放 finally：取消时非挂起的赋值照样执行。只在没有更新的任务在飞时才清，
            // 免得把接棒任务刚置上的 loading 又抹掉。
            if (appControlJob?.isActive != true && _appControlState.value.isLoading) {
                _appControlState.value = _appControlState.value.copy(isLoading = false)
            }
        }
    }

    private suspend fun loadAppControlBody() {
        // 两个接口互不依赖，串行等于冷启动白等一个完整往返，还要再叠上资源密码重试的 180/360ms 退避。
        // 并发发出、一起收：拼装顺序与判空语义与原来完全一致。
        val appControlDeferred = viewModelScope.async(Dispatchers.IO) { repository.getAppControl() }
        val resourceDeferred = viewModelScope.async(Dispatchers.IO) { loadResourcePasswordStatusWithRetry() }

        // 资源密码使用独立轻量接口兜底：即使 /api/app/control 因旧配置字段、更新日志、公告等字段解析失败，
        // 只要服务端后台开启资源密码，客户端仍然能拿到密码闸门状态并弹出验证框。
        val appControlResult = appControlDeferred.await()
        val appControlConfig = appControlResult.getOrNull()
        // 控制面一回来就结束「加载中」：资源密码状态接口失败时会重试 3 次并叠 180/360ms 退避，
        // 让 isLoading 等它，授权中心那个按钮就会被按下去之后好几秒才能再点。
        _appControlState.value = _appControlState.value.copy(isLoading = false)
        val resourceStatus = resourceDeferred.await()

        val config = when {
            appControlConfig != null && resourceStatus != null -> appControlConfig.copy(resourcePassword = resourceStatus)
            appControlConfig != null -> appControlConfig
            resourceStatus != null -> AppControlConfig(
                resourcePassword = resourceStatus,
                splash = SplashConfig()
            )
            else -> null
        }

        NetworkEnvironment.configureSecurity(config?.environmentSecurity)

        if (config == null) {
            // 不能把上一次开启的资源密码弹窗永久留在内存里；服务端配置已不可确认时，
            // 资源接口仍由服务端鉴权，客户端只清理过期的提示状态。
            AppControlStore.setResourceAccessRequired(false)
            _appControlState.value = _appControlState.value.copy(
                isLoading = false,
                pendingResourcePassword = null,
                isVerifyingResourcePassword = false
            )
            return
        }

        // 只有完整控制接口成功时才更新启动页缓存，避免轻量资源密码兜底配置覆盖已有发布页地址。
        val maintenance = config.maintenance.takeIf { it.enabled }
        val announcementCandidates = config.announcements.ifEmpty {
            listOfNotNull(config.announcement)
        }
        val announcements = announcementCandidates.filter { dialog ->
            val key = networkDialogKey(dialog)
            dialog.enabled && if (dialog.shouldAlwaysShow()) {
                !AppControlStore.wasShownThisLaunch("announcement", key)
            } else {
                !AppControlStore.isDismissed("announcement", key)
            }
        }
        val resourcePasswordKey = resourcePasswordKey(config.resourcePassword)
        val update = config.update?.takeIf {
            it.enabled && isUpdateAvailable(it)
        }?.copy(force = true)
        val resourcePassword = config.resourcePassword
        val vipExempt = currentVipActive()
        AppControlStore.setUpdateRequired(update != null)
        // 后台关掉「资源密码」开关后不再弹闸门，也不为空跑的 VIP 令牌请求打网络。
        val resourceGateEnabled = resourcePassword?.enabled == true &&
            com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("resource_password")
        if (vipExempt && resourceGateEnabled && !ensureVipResourceAccess(resourcePassword)) {
            AppControlStore.setResourceAccessRequired(true)
        }
        var password: ResourcePasswordConfig? = null
        if (resourceGateEnabled && !vipExempt && !AppControlStore.hasValidResourceAccess(resourcePasswordKey)) {
            AppControlStore.clearResourceAccess()
            password = resourcePassword?.copy(enabled = true)
        }
        AppControlStore.setResourceAccessRequired(password != null)

        _appControlState.value = AppControlUiState(
            isLoading = false,
            config = config,
            hasAuthoritativeConfig = appControlConfig != null,
            pendingMaintenance = if (update != null) null else maintenance,
            pendingAnnouncements = if (update != null || maintenance != null) emptyList() else announcements,
            pendingAnnouncement = if (update != null || maintenance != null) null else announcements.firstOrNull(),
            pendingUpdate = update,
            pendingResourcePassword = if (update != null) null else password
        )
    }

    private fun networkDialogKey(dialog: NetworkDialogConfig?): String? {
        if (dialog == null || !dialog.enabled) return null
        val raw = listOf(
            dialog.id,
            dialog.versionKey,
            dialog.version,
            dialog.versionName,
            dialog.versionCode.toString(),
            dialog.title,
            dialog.content,
            dialog.buttonText,
            dialog.cancelText,
            dialog.url.orEmpty(),
            dialog.directUrls.joinToString("|"),
            dialog.browserUrl.orEmpty(),
            dialog.force.toString(),
            dialog.openButtonText
        ).joinToString("\u001F")
        return raw.hashCode().toUInt().toString(16)
    }

    private fun NetworkDialogConfig.shouldAlwaysShow(): Boolean {
        return alwaysShow || displayMode.trim().equals("always", ignoreCase = true)
    }

    private fun isUpdateAvailable(dialog: NetworkDialogConfig): Boolean {
        if (!dialog.enabled) return false
        val remoteCode = dialog.versionCode
        if (remoteCode > 0) return remoteCode > BuildConfig.VERSION_CODE.toLong()

        val remoteName = dialog.versionName.ifBlank { dialog.version }
        if (remoteName.isBlank()) return false
        return compareVersionName(remoteName, BuildConfig.VERSION_NAME) > 0
    }

    private fun compareVersionName(remote: String, local: String): Int {
        val remoteParts = remote.extractVersionParts()
        val localParts = local.extractVersionParts()
        val max = maxOf(remoteParts.size, localParts.size)
        for (index in 0 until max) {
            val r = remoteParts.getOrNull(index) ?: 0
            val l = localParts.getOrNull(index) ?: 0
            if (r != l) return r.compareTo(l)
        }
        return remote.compareTo(local, ignoreCase = true)
    }

    private fun String.extractVersionParts(): List<Int> {
        return split('.', '-', '_')
            .mapNotNull { part -> part.takeWhile { it.isDigit() }.takeIf { it.isNotBlank() }?.toIntOrNull() }
    }

    private fun resourcePasswordKey(config: ResourcePasswordConfig?): String? {
        if (config == null || !config.enabled) return null
        return config.passwordFingerprint
            .ifBlank { config.version }
            .ifBlank {
                listOf(config.title, config.content, config.hint, config.buttonText, config.helpButtonText, config.vipButtonText, config.trialButtonText, config.trialDescription, config.helpUrl.orEmpty())
                    .joinToString("\u001F")
                    .hashCode()
                    .toUInt()
                    .toString(16)
            }
    }

    fun dismissAnnouncementDialog() {
        val state = _appControlState.value
        val dialog = state.pendingAnnouncement
        val key = networkDialogKey(dialog)
        if (dialog?.shouldAlwaysShow() == true) {
            AppControlStore.markShownThisLaunch("announcement", key)
        } else {
            AppControlStore.markDismissed("announcement", key)
        }
        val remaining = state.pendingAnnouncements.drop(1)
        _appControlState.value = state.copy(
            pendingAnnouncements = remaining,
            pendingAnnouncement = remaining.firstOrNull()
        )
    }

    fun dismissUpdateDialog() {
        val dialog = _appControlState.value.pendingUpdate
        if (dialog?.force != true) {
            AppControlStore.markDismissed("update", networkDialogKey(dialog))
            _appControlState.value = _appControlState.value.copy(pendingUpdate = null)
        }
    }

    private fun currentResourcePasswordConfig(): ResourcePasswordConfig? {
        val state = _appControlState.value
        return state.pendingResourcePassword ?: state.config?.resourcePassword
    }

    fun verifyResourcePassword(password: String) {
        val p = password.trim()
        val config = currentResourcePasswordConfig()
        if (p.isBlank()) {
            showGlobalMessage(config?.emptyPasswordText?.takeIf { it.isNotBlank() } ?: "请输入资源密码")
            return
        }
        viewModelScope.launch {
            _appControlState.value = _appControlState.value.copy(isVerifyingResourcePassword = true)
            repository.verifyResourcePassword(p).fold(
                onSuccess = {
                    AppControlStore.setResourceAccessRequired(false)
                    _appControlState.value = _appControlState.value.copy(
                        isVerifyingResourcePassword = false,
                        pendingResourcePassword = null
                    )
                    loadHome()
                },
                onFailure = { e ->
                    val fallback = currentResourcePasswordConfig()?.verifyFailedText.orEmpty()
                    _appControlState.value = _appControlState.value.copy(isVerifyingResourcePassword = false)
                    // 资源密码错误只通过全局 Toast 告知，不再改变输入框边框、颜色或弹窗几何。
                    showGlobalMessage(e.message?.takeIf { it.isNotBlank() } ?: fallback.ifBlank { "密码验证失败" })
                }
            )
        }
    }

    fun requestResourcePasswordTrial() {
        viewModelScope.launch {
            _appControlState.value = _appControlState.value.copy(isVerifyingResourcePassword = true)
            repository.requestResourcePasswordTrial().fold(
                onSuccess = { data ->
                    AppControlStore.setResourceAccessRequired(false)
                    val successTemplate = currentResourcePasswordConfig()?.trialSuccessText.orEmpty()
                    _appControlState.value = _appControlState.value.copy(
                        isVerifyingResourcePassword = false,
                        pendingResourcePassword = null
                    )
                    val minutes = (data.expiresIn / 60).coerceAtLeast(1)
                    val successMessage = successTemplate.replace("{minutes}", minutes.toString())
                    if (successMessage.isNotBlank()) showGlobalMessage(successMessage)
                    loadHome()
                },
                onFailure = { e ->
                    val fallback = currentResourcePasswordConfig()?.trialFailedText.orEmpty()
                    _appControlState.value = _appControlState.value.copy(isVerifyingResourcePassword = false)
                    // 包括“试用次数已用完”在内的试用错误全部走 Toast，不占弹窗布局空间。
                    showGlobalMessage(e.message?.takeIf { it.isNotBlank() } ?: fallback.ifBlank { "试用失败" })
                }
            )
        }
    }

    private fun handleResourcePasswordRequired(error: Throwable?, fallbackMessage: String? = null): Boolean {
        val gate = error as? ResourcePasswordRequiredException ?: return false
        if (currentVipActive()) {
            closeResourcePasswordGateForVip(loadHomeIfWaiting = true)
            return true
        }
        AppControlStore.clearResourceAccess()
        AppControlStore.setResourceAccessRequired(true)
        val config = gate.config.copy(enabled = true)
        _appControlState.value = _appControlState.value.copy(
            isLoading = false,
            pendingResourcePassword = config,
            isVerifyingResourcePassword = false
        )
        fallbackMessage?.takeIf { it.isNotBlank() }?.let(::showGlobalMessage)
        return true
    }

    private suspend fun refreshResourcePasswordGateFromControl(): Boolean {
        // 验证/试用之后必须拿到权威闸门状态，不能被新鲜度窗口跳过。
        loadAppControlBlocking(force = true)
        return _appControlState.value.pendingResourcePassword != null
    }

    private fun updateResourceBlockedMessage(): String? {
        val update = _appControlState.value.pendingUpdate ?: return null
        if (!update.enabled || !isUpdateAvailable(update)) return null
        val title = update.title.ifBlank { "发现新版本" }
        val content = update.content.ifBlank { "请更新到最新版本后继续使用。" }
        return if (content.contains("更新")) content else "$title：$content"
    }

    private fun IndexColumn.hasLoadedItems(): Boolean =
        !data.isNullOrEmpty() || !bookData.isNullOrEmpty()

    private fun IndexColumn.homeMergeKey(): String =
        "${homeContentChannel().wireName}:${columnId.orEmpty().trim()}"

    private fun List<IndexColumn>.hasLoadedItems(): Boolean = any { it.hasLoadedItems() }

    private fun List<IndexColumn>.hasLoadedItemsForChannel(channelKey: String): Boolean {
        val normalized = channelKey.trim().lowercase()
        return any { it.homeContentChannel().wireName == normalized && it.hasLoadedItems() }
    }

    private fun IndexColumn.isConfiguredHomeColumn(): Boolean =
        managedByServer ||
            source.orEmpty().contains("server", ignoreCase = true) ||
            !layout.isNullOrBlank()

    private fun List<IndexColumn>.configuredHomeColumns(): List<IndexColumn> {
        val explicit = filter { !it.columnId.isNullOrBlank() && it.isConfiguredHomeColumn() }
        return explicit.ifEmpty { filter { !it.columnId.isNullOrBlank() } }
    }

    private fun List<IndexColumn>.missingConfiguredHomeColumnKeys(
        expectedColumns: List<IndexColumn> = this
    ): Set<String> {
        val expectedKeys = expectedColumns.configuredHomeColumns()
            .mapTo(linkedSetOf<String>()) { it.homeMergeKey() }
        if (expectedKeys.isEmpty()) return emptySet()
        val loadedKeys = asSequence()
            .filter { it.hasLoadedItems() && !it.columnId.isNullOrBlank() }
            .map { it.homeMergeKey() }
            .toSet()
        return expectedKeys.filterNotTo(linkedSetOf<String>()) { it in loadedKeys }
    }

    private fun List<IndexColumn>.missingConfiguredHomeChannels(): Set<String> =
        missingConfiguredHomeColumnKeys()
            .mapTo(linkedSetOf<String>()) { key -> key.substringBefore(':') }
            // 漫画/小说由 ensureHomeChannelLoaded 按需拉取，不属于首屏"缺数据"。
            // 不排掉的话，自动重试会为了用户根本没打开的频道反复整页强刷（实测冷启动同一批端点各打 3 遍，
            // 光 bootstrap 就多传约 672KB），并且每次强刷还会清掉懒加载缓存。
            .filterNot { wire ->
                wire == HomeContentChannel.COMIC.wireName || wire == HomeContentChannel.BOOK.wireName
            }.toSet()

    private fun mergeHomeColumnData(
        freshColumns: List<IndexColumn>,
        fallbackColumns: List<IndexColumn>
    ): List<IndexColumn> {
        if (freshColumns.isEmpty()) return fallbackColumns
        val fallbackById = fallbackColumns
            .filter { !it.columnId.isNullOrBlank() }
            .associateBy { it.homeMergeKey() }
        return freshColumns.map { fresh ->
            val fallback = fallbackById[fresh.homeMergeKey()]
            fresh.copy(
                data = fresh.data?.takeIf { it.isNotEmpty() } ?: fallback?.data,
                bookData = fresh.bookData?.takeIf { it.isNotEmpty() } ?: fallback?.bookData
            )
        }
    }

    // 首页一次只渲染一个频道，漫画/小说的实时栏目由 ensureHomeChannelLoaded 按需拉取后缓存在这里，
    // 切回已看过的频道不再重复请求。广播剧频道每次 loadHome 都会覆盖它自己的条目。
    private val liveHomeColumns = mutableMapOf<HomeContentChannel, List<IndexColumn>>()
    private val loadingHomeChannels = mutableSetOf<HomeContentChannel>()

    fun ensureHomeChannelLoaded(channel: HomeContentChannel, attempt: Int = 0) {
        if (channel == HomeContentChannel.DRAMA) return
        if (liveHomeColumns[channel]?.isNotEmpty() == true) return
        if (!loadingHomeChannels.add(channel)) return
        viewModelScope.launch(Dispatchers.IO) {
            var retry = false
            try {
                val result = when (channel) {
                    HomeContentChannel.COMIC -> repository.getHomeComicColumns()
                    HomeContentChannel.BOOK -> repository.getHomeBookColumns()
                    HomeContentChannel.DRAMA -> repository.getIndexData()
                }
                result.exceptionOrNull()?.let { error ->
                    if (error is ResourcePasswordRequiredException) {
                        withContext(Dispatchers.Main.immediate) { handleResourcePasswordRequired(error) }
                    } else {
                        retry = attempt < 1
                    }
                    return@launch
                }
                val fresh = result.getOrNull().orEmpty()
                    .filter { column -> column.homeContentChannel() == channel }
                if (fresh.isEmpty()) {
                    retry = attempt < 1
                    return@launch
                }
                liveHomeColumns[channel] = fresh
                withContext(Dispatchers.Main.immediate) {
                    val existing = _homeState.value.columns
                    val serverColumnsOfChannel = existing.filter { it.homeContentChannel() == channel }
                    val mergedOfChannel = (mergeHomeColumnData(serverColumnsOfChannel, fresh) + fresh)
                        .filter { column -> !column.columnId.isNullOrBlank() }
                        .distinctBy { column -> column.homeMergeKey() }
                    _homeState.value = _homeState.value.copy(
                        columns = existing.filterNot { it.homeContentChannel() == channel } + mergedOfChannel
                    )
                }
            } finally {
                loadingHomeChannels.remove(channel)
                if (retry) {
                    // 该频道已从"首屏缺数据"的判定里排除，全局自动重试不再为它兜底，所以这里自带一次重投。
                    delay(2_000L)
                    ensureHomeChannelLoaded(channel, attempt + 1)
                }
            }
        }
    }

    fun refreshHomeIfNeeded(force: Boolean = false) {
        if (_backendState.value.isChecking || _backendState.value.offlineCacheMode) return
        if (!NetworkAvailability.hasUsableNetwork()) return
        if (_appControlState.value.pendingResourcePassword != null && !currentVipActive()) return
        val state = _homeState.value
        val hasLoadedItems = state.columns.hasLoadedItems()
        val hasMissingChannelData = state.columns.missingConfiguredHomeChannels().isNotEmpty()
        val freshEnough = homeLastPopulatedAt > 0L &&
            System.currentTimeMillis() - homeLastPopulatedAt < homeRefreshFreshnessMs
        if (!force && hasLoadedItems && !hasMissingChannelData && freshEnough && state.error.isNullOrBlank()) return
        loadHome(forceRefresh = force || !hasLoadedItems || hasMissingChannelData || !state.error.isNullOrBlank())
    }

    fun retryHomeIfIncomplete() {
        val state = _homeState.value
        if (state.isLoading) return
        val needsRetry = state.columns.isEmpty() || state.columns.missingConfiguredHomeChannels().isNotEmpty()
        if (!needsRetry) return
        scheduleHomeAutoRetry()
    }

    fun retryHomeChannelIfIncomplete(channelKey: String) {
        val state = _homeState.value
        if (state.isLoading || state.columns.hasLoadedItemsForChannel(channelKey)) return
        scheduleHomeAutoRetry()
    }

    private fun scheduleHomeAutoRetry() {
        if (_backendState.value.isChecking || _backendState.value.offlineCacheMode) return
        if (!NetworkAvailability.hasUsableNetwork()) return
        if (_appControlState.value.pendingResourcePassword != null && !currentVipActive()) return
        val currentColumns = _homeState.value.columns
        val needsRetry = currentColumns.isEmpty() || currentColumns.missingConfiguredHomeChannels().isNotEmpty()
        if (!needsRetry) {
            homeAutoRetryAttempt = 0
            homeAutoRetryJob?.cancel()
            homeAutoRetryJob = null
            return
        }
        if (homeAutoRetryAttempt >= homeAutoRetryDelaysMs.size) return
        if (homeAutoRetryJob?.isActive == true) return
        val delayMs = homeAutoRetryDelaysMs[homeAutoRetryAttempt]
        homeAutoRetryAttempt++
        homeAutoRetryJob = viewModelScope.launch {
            delay(delayMs)
            val latestColumns = _homeState.value.columns
            val stillIncomplete = latestColumns.isEmpty() || latestColumns.missingConfiguredHomeChannels().isNotEmpty()
            if (!_homeState.value.isLoading && stillIncomplete) {
                loadHome(forceRefresh = true)
            }
        }
    }

    fun retryDiscoveryIfIncomplete(type: SeriesContentType) {
        scheduleDiscoveryAutoRetry(type, requireEmpty = true)
    }

    private fun scheduleDiscoveryRefreshRetry(type: SeriesContentType) {
        scheduleDiscoveryAutoRetry(type, requireEmpty = false)
    }

    private fun scheduleDiscoveryAutoRetry(type: SeriesContentType, requireEmpty: Boolean) {
        fun isIncomplete(): Boolean = when (type) {
            SeriesContentType.Drama -> !_listState.value.isLoading && _listState.value.items.isEmpty()
            SeriesContentType.Comic -> !_comicListState.value.isLoading && _comicListState.value.items.isEmpty()
            SeriesContentType.Book -> !_bookListState.value.isLoading && _bookListState.value.items.isEmpty()
        }
        if ((requireEmpty && !isIncomplete()) || !NetworkAvailability.hasUsableNetwork()) return
        val attempt = discoveryAutoRetryAttempts[type] ?: 0
        if (attempt >= discoveryAutoRetryDelaysMs.size) return
        if (discoveryAutoRetryJobs[type]?.isActive == true) return
        discoveryAutoRetryAttempts[type] = attempt + 1
        discoveryAutoRetryJobs[type] = viewModelScope.launch {
            try {
                delay(discoveryAutoRetryDelaysMs[attempt])
                if (requireEmpty && !isIncomplete()) return@launch
                loadSeriesClasses(type, refresh = true)
                when (type) {
                    SeriesContentType.Drama -> loadDramaList(refresh = true)
                    SeriesContentType.Comic -> loadComicList(refresh = true)
                    SeriesContentType.Book -> loadBookList(refresh = true)
                }
            } finally {
                discoveryAutoRetryJobs.remove(type)
            }
        }
    }

    private fun refreshEmptyContentAfterNetworkRecovery() {
        refreshHomeIfNeeded(force = true)
        if (_listState.value.items.isEmpty()) retryDiscoveryIfIncomplete(SeriesContentType.Drama)
        if (_comicListState.value.items.isEmpty()) retryDiscoveryIfIncomplete(SeriesContentType.Comic)
        if (_bookListState.value.items.isEmpty()) retryDiscoveryIfIncomplete(SeriesContentType.Book)
    }

    fun loadHome(forceRefresh: Boolean = false) {
        updateResourceBlockedMessage()?.let { message ->
            _homeState.value = HomeUiState(isLoading = false, error = message)
            _listState.value = DramaListUiState(isLoading = false, error = message)
            return
        }
        val activeJob = homeLoadJob
        val sinceLastStart = if (homeLoadStartedAt > 0L) System.currentTimeMillis() - homeLoadStartedAt else Long.MAX_VALUE
        if (activeJob?.isActive == true) {
            // 正在飞的那一波就是这次触发的答案，不能 cancel 再全量重发：冷启动有三处在 0.3 秒内同时触发
            // （MainActivity.onResume、启动协程、loadAppControl 回调），
            // 每个首页端点因此各被打 3 遍，约 1.38MB 里 2/3 是纯重复。
            if (sinceLastStart < homeLoadStaleAfterMs) return
            if (!forceRefresh) return
            activeJob.cancel()
        } else if (sinceLastStart < homeLoadStaleAfterMs) {
            // 上一波刚结束（job 已置 null）时的重复触发也要挡掉：以前这里把 homeLoadStartedAt 清零，
            // 导致去重窗口在一波结束的瞬间失明，紧随其后的触发照样再开一波。
            return
        }
        val thisLoadStartedAt = System.currentTimeMillis()
        homeLoadStartedAt = thisLoadStartedAt
        val previousHome = _homeState.value
        val hadExistingHome = previousHome.columns.hasLoadedItems()
        if (forceRefresh) {
            // 下拉刷新要让按需缓存的频道重新过期，否则切回漫画/小说看到的还是旧条目。
            liveHomeColumns.remove(HomeContentChannel.COMIC)
            liveHomeColumns.remove(HomeContentChannel.BOOK)
        }
        _homeState.value = _homeState.value.copy(isLoading = true, error = null)

        homeLoadJob = viewModelScope.launch {
            try {
                // 首次进入直接并发请求真实频道数据；bootstrap 只提供配置及网络失败兜底，
                // 不再先显示磁盘/服务端旧快照来伪装真实接口已经完成。
                // bootstrap 与 index/data 装的是同一批首页栏目（见下方 indexResult 的实测依据），
                // 所以首屏只发 bootstrap；index/data 仅在 bootstrap 不可用时作为回落。
                val memberDeferred = async(Dispatchers.IO) { repository.getMemberInfo() }
                val bootstrapDeferred = async(Dispatchers.IO) { repository.getHomeBootstrap() }
                // 首页一次只展示一个频道（HomeScreen 的 selectedChannel），所以首屏只请求广播剧栏目；
                // 漫画/小说栏目由 ensureHomeChannelLoaded 在用户切频道时按需拉取。
                val bannerDeferred = async(Dispatchers.IO) { repository.getHomeBanners() }
                val noticeDeferred = async(Dispatchers.IO) { repository.getHomeNotice() }

                // Banner 是首页首屏内容，不应被三个频道的慢接口和重试链路阻塞。
                // 实时接口或 bootstrap 快照任一先返回就立即发布，让 Compose 开始下载图片；
                // 实时结果随后仍可覆盖快照，栏目、会员信息和公告继续在后台完成。
                launch {
                    bootstrapDeferred.await().getOrNull()
                        ?.takeIf { !it.source.equals("fallback", ignoreCase = true) }
                        ?.banners
                        ?.takeIf { it.isNotEmpty() && _homeState.value.banners.isEmpty() }
                        ?.let { snapshotBanners ->
                            _homeState.value = _homeState.value.copy(banners = snapshotBanners)
                        }
                }
                launch {
                    bannerDeferred.await().getOrNull()?.let { freshBanners ->
                        _homeState.value = _homeState.value.copy(banners = freshBanners)
                    }
                }

                val memberResult = memberDeferred.await()
                val bootstrapResult = bootstrapDeferred.await()
                val bootstrap = bootstrapResult.getOrNull()
                    ?.takeIf { !it.source.equals("fallback", ignoreCase = true) }
                // 实测依据：bootstrap 与 index/data 返回同一批 17 个首页栏目，其中 15 个条目
                // 完全一致（0 个只是顺序不同），只有 2 个小说栏目内容不同 —— 而那 2 个由按需加载的
                // index/bookData 覆盖。所以 bootstrap 可用时再请求 index/data 就是约 217KB 的重复。
                val indexResult: Result<List<IndexColumn>> =
                    if (bootstrap?.columns.orEmpty().hasLoadedItems()) {
                        Result.success(emptyList())
                    } else {
                        withContext(Dispatchers.IO) { repository.getIndexData() }
                    }
                val bannerResult = bannerDeferred.await()
                val noticeResult = noticeDeferred.await()
                val notice = noticeResult.getOrNull()

                val resourceGateFailure = listOf(memberResult, indexResult, bootstrapResult, bannerResult, noticeResult)
                    .firstOrNull { it.isFailure && it.exceptionOrNull() is ResourcePasswordRequiredException }
                if (resourceGateFailure != null && handleResourcePasswordRequired(resourceGateFailure.exceptionOrNull())) {
                    _homeState.value = _homeState.value.copy(isLoading = false, error = "请输入资源访问密码后继续加载")
                    return@launch
                }

                val selectedComicSourceId = ""
                val externalComicSourceSelected = false
                val refreshedServerColumns = bootstrap?.columns.orEmpty()
                    .filter { column -> column.managedByServer || column.source.orEmpty().contains("server", ignoreCase = true) || !column.layout.isNullOrBlank() }
                    .filterNot { column -> externalComicSourceSelected && column.homeContentChannel() == HomeContentChannel.COMIC }
                val cachedServerColumns = previousHome.columns
                    .filter { column -> column.managedByServer || column.source.orEmpty().contains("server", ignoreCase = true) || !column.layout.isNullOrBlank() }
                    .filterNot { column -> externalComicSourceSelected && column.homeContentChannel() == HomeContentChannel.COMIC }
                val serverConfiguredColumns = refreshedServerColumns.ifEmpty { cachedServerColumns }
                val dramaColumns = indexResult.getOrNull().orEmpty()
                    .filter { column -> column.homeContentChannel() == HomeContentChannel.DRAMA }
                liveHomeColumns[HomeContentChannel.DRAMA] = dramaColumns
                // 漫画/小说频道只在用户切过去时拉一次，之后复用；没拉过时只有 bootstrap 的服务端栏目。
                val allLiveColumns = dramaColumns +
                    liveHomeColumns[HomeContentChannel.COMIC].orEmpty() +
                    liveHomeColumns[HomeContentChannel.BOOK].orEmpty()
                val fallbackColumns = previousHome.columns
                    .filter { column -> !column.columnId.isNullOrBlank() }
                    .distinctBy { column -> column.homeMergeKey() }
                // 服务端配置栏目通常带布局，三个频道的实时接口负责按“频道 + columnId”补齐条目。
                // 不能只按 columnId 去重，否则不同频道同名 ID 或暂时空响应会把有效数据覆盖掉。
                val serverColumnsWithLiveData = mergeHomeColumnData(serverConfiguredColumns, allLiveColumns)
                // Include every live channel. Previously only dramaColumns were appended,
                // so an external comic source whose columnId was absent from the server
                // layout was silently dropped and the native comic snapshot stayed visible.
                val freshColumns = (serverColumnsWithLiveData + allLiveColumns)
                    .filter { column -> !column.columnId.isNullOrBlank() }
                    .distinctBy { column -> column.homeMergeKey() }
                // 轻量 bootstrap 有时只返回栏目配置，慢接口稍后才补齐条目。
                // 不允许空栏目覆盖上一轮已有内容，否则页面会显示“暂无条目”直到手动刷新。
                val mergedColumns = mergeHomeColumnData(freshColumns, fallbackColumns)
                    .ifEmpty { fallbackColumns }
                val nextColumns = if (externalComicSourceSelected) {
                    // A selected external source is exclusive: never allow bootstrap/server
                    // or fallback columns from the native 喵呜 FM comic source back in.
                    mergedColumns.filterNot { column ->
                        column.homeContentChannel() == HomeContentChannel.COMIC &&
                            column.source.orEmpty() != selectedComicSourceId
                    }
                } else {
                    mergedColumns
                }
                val nextBanners = bannerResult.getOrNull()
                    ?: bootstrap?.banners?.takeIf { it.isNotEmpty() }
                    ?: previousHome.banners
                val bootstrapNotice = bootstrap?.notice?.takeIf { it.enabled }
                val nextNotices = notice?.items
                    ?: bootstrapNotice?.items
                    ?: previousHome.notices
                val nextNoticeItemsByChannel = notice?.itemsByChannel
                    ?: bootstrapNotice?.itemsByChannel
                    ?: previousHome.noticeItemsByChannel
                val nextMemberInfo = memberResult.getOrNull() ?: previousHome.memberInfo
                val nextNoticeMarquee = notice?.marquee ?: bootstrapNotice?.marquee ?: previousHome.noticeMarquee
                val nextNoticeSpeed = notice?.speed ?: bootstrapNotice?.speed ?: previousHome.noticeSpeed

                // 首屏只关心广播剧频道；漫画/小说要等用户切过去才请求，其失败由 ensureHomeChannelLoaded 处理。
                val firstColumnFailure = indexResult.exceptionOrNull()
                // Channels are independent. A temporarily unavailable external comic
                // source must not turn a valid drama/book home response into a full-page
                // failure. Missing configured channels continue retrying in background.
                val initialColumnsReady = nextColumns.hasLoadedItems()
                if (!hadExistingHome && !initialColumnsReady) {
                    _homeState.value = _homeState.value.copy(
                        isLoading = false,
                        error = firstColumnFailure?.message ?: "首页栏目数据暂时未完整返回，正在重新获取",
                        columns = emptyList(),
                        banners = nextBanners,
                        notices = nextNotices,
                        noticeItemsByChannel = nextNoticeItemsByChannel,
                        noticeMarquee = nextNoticeMarquee,
                        noticeSpeed = nextNoticeSpeed
                    )
                    scheduleHomeAutoRetry()
                    return@launch
                }

                _homeState.value = _homeState.value.copy(
                    isLoading = false,
                    error = null,
                    memberInfo = nextMemberInfo,
                    columns = nextColumns,
                    banners = nextBanners,
                    notices = nextNotices,
                    noticeItemsByChannel = nextNoticeItemsByChannel,
                    noticeMarquee = nextNoticeMarquee,
                    noticeSpeed = nextNoticeSpeed
                )
                val hasPopulatedColumns = nextColumns.hasLoadedItems()
                val missingChannels = nextColumns.missingConfiguredHomeChannels()
                if (hasPopulatedColumns) {
                    homeLastPopulatedAt = System.currentTimeMillis()
                }
                if (missingChannels.isEmpty()) {
                    homeAutoRetryAttempt = 0
                    homeAutoRetryJob?.cancel()
                    homeAutoRetryJob = null
                } else {
                    scheduleHomeAutoRetry()
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (handleResourcePasswordRequired(e)) {
                    _homeState.value = _homeState.value.copy(isLoading = false, error = "请输入资源访问密码后继续加载")
                    return@launch
                }
                _homeState.value = _homeState.value.copy(
                    isLoading = false,
                    error = if (hadExistingHome) null else e.message ?: "加载失败"
                )
                scheduleHomeAutoRetry()
            }
        }
    }

    fun loadDramaList(
        keyword: String = "",
        refresh: Boolean = false,
        classId: String = _listState.value.classId,
        classesname: String = _listState.value.classesname,
        labelId: String = _listState.value.labelId,
        tag: String = _listState.value.tag
    ) {
        val normalizedKeyword = keyword.trim()
        val normalizedClassId = classId.trim()
        val normalizedClassName = classesname.trim()
        val normalizedLabelId = labelId.trim()
        val normalizedTag = tag.trim()
        val state = _listState.value
        val page = if (refresh) 1 else state.currentPage.coerceAtLeast(1)
        val requestKey = "$normalizedKeyword:$normalizedClassId:$normalizedClassName:$normalizedLabelId:$normalizedTag:$page:$refresh"

        if (listLoadJob?.isActive == true) {
            if (!refresh) return
            listLoadJob?.cancel()
        }
        if (!refresh && (state.isLoading || state.isLoadingMore)) return
        if (!refresh && state.total > 0 && state.items.size >= state.total) return

        listRequestKey = requestKey
        listLoadJob = viewModelScope.launch {
            val beforeRequestState = _listState.value
            if (refresh) {
                _listState.value = beforeRequestState.copy(
                    isLoading = true,
                    isLoadingMore = false,
                    error = null,
                    keyword = normalizedKeyword,
                    classId = normalizedClassId,
                    classesname = normalizedClassName,
                    labelId = normalizedLabelId,
                    tag = normalizedTag,
                    currentPage = 1
                )
            } else if (page > 1) {
                _listState.value = beforeRequestState.copy(isLoadingMore = true, error = null)
            }

            try {
                val request = async(Dispatchers.IO) {
                    if (normalizedTag.isNotBlank()) {
                        repository.getDramaListByTag(tag = normalizedTag, page = page, pageSize = dramaListPageSize)
                    } else {
                        repository.getDramaList(
                            page = page,
                            pageSize = dramaListPageSize,
                            keyword = normalizedKeyword.ifBlank { null },
                            classId = normalizedClassId.ifBlank { null },
                            classesname = normalizedClassName.ifBlank { null },
                            labelId = normalizedLabelId.ifBlank { null }
                        )
                    }
                }
                val result = request.await()
                result.fold(
                    onSuccess = { data ->
                        val latestState = _listState.value
                        val mergedItems = if (refresh) {
                            data.rows
                        } else {
                            (latestState.items + data.rows).distinctBy { it.dramaId }
                        }
                        if (mergedItems.isNotEmpty()) discoveryAutoRetryAttempts[SeriesContentType.Drama] = 0
                        _listState.value = latestState.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            items = mergedItems,
                            total = data.total,
                            keyword = normalizedKeyword,
                            classId = normalizedClassId,
                            classesname = normalizedClassName,
                            labelId = normalizedLabelId,
                            tag = normalizedTag,
                            currentPage = page + 1,
                            error = null
                        )
                    },
                    onFailure = { e ->
                        if (handleResourcePasswordRequired(e)) {
                            _listState.value = _listState.value.copy(
                                isLoading = false,
                                isLoadingMore = false,
                                error = "请输入资源访问密码后继续加载"
                            )
                        } else {
                            _listState.value = _listState.value.copy(
                                isLoading = false,
                                isLoadingMore = false,
                                error = e.message ?: "加载失败"
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                if (handleResourcePasswordRequired(e)) {
                    _listState.value = _listState.value.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        error = "请输入资源访问密码后继续加载"
                    )
                } else {
                    _listState.value = _listState.value.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        error = e.message ?: "加载失败"
                    )
                }
            } finally {
                if (listRequestKey == requestKey) listRequestKey = null
            }
        }
    }

    fun loadDramaClasses(refresh: Boolean = false) {
        val current = _dramaClassState.value
        if (!refresh && (current.isLoading || current.classes.isNotEmpty())) return
        viewModelScope.launch {
            _dramaClassState.value = current.copy(isLoading = true, error = null)
            repository.getDramaClasses().fold(
                onSuccess = { rows ->
                    val classes = listOf(DramaClassItem(classId = "", classesname = "全部")) + rows
                    val selectedId = _listState.value.classId
                    val selected = classes.firstOrNull { it.classId == selectedId } ?: classes.first()
                    _dramaClassState.value = DramaClassUiState(
                        isLoading = false,
                        classes = classes,
                        selectedClassId = selected.classId,
                        selectedClassName = selected.classesname
                    )
                    if (_listState.value.items.isEmpty()) {
                        loadDramaList(refresh = true, classId = selected.classId, classesname = selected.classesname.takeIf { selected.classId.isNotBlank() }.orEmpty(), labelId = "", tag = "")
                    }
                },
                onFailure = { e ->
                    _dramaClassState.value = current.copy(isLoading = false, error = e.message ?: "分类加载失败")
                    if (_listState.value.items.isEmpty()) loadDramaList(refresh = true)
                }
            )
        }
    }


    fun loadSeriesClasses(type: SeriesContentType, refresh: Boolean = false) {
        val key = type.key
        val current = _seriesClassState.value
        val cachedGroups = current.groupsByType[key].orEmpty()
        // 旧版本可能把“只有 class、没有标签”的空结果缓存住，导致服务端已同步到标签后客户端仍只显示“全部”。
        // 只有缓存里确实已经有标签时才跳过刷新。
        if (!refresh && (current.isLoading || cachedGroups.any { it.labelInfoList.isNotEmpty() })) return
        viewModelScope.launch {
            _seriesClassState.value = current.copy(isLoading = true, error = null)
            withContext(Dispatchers.IO) { repository.getContentClasses(key) }.fold(
                onSuccess = { groups ->
                    val latest = _seriesClassState.value
                    _seriesClassState.value = latest.copy(
                        isLoading = false,
                        error = null,
                        groupsByType = latest.groupsByType + (key to groups)
                    )
                },
                onFailure = { e ->
                    _seriesClassState.value = _seriesClassState.value.copy(
                        isLoading = false,
                        error = e.message ?: "分类加载失败"
                    )
                }
            )
        }
    }

    fun selectDramaClass(item: DramaClassItem) {
        _dramaClassState.value = _dramaClassState.value.copy(
            selectedClassId = item.classId,
            selectedClassName = item.classesname
        )
        loadDramaList(refresh = true, classId = item.classId, classesname = item.classesname.takeIf { item.classId.isNotBlank() }.orEmpty(), labelId = "", tag = "")
    }

    fun selectDramaFilter(label: SeriesClassLabel?) {
        if (label == null || label.labelId.isBlank()) {
            _dramaClassState.value = _dramaClassState.value.copy(selectedClassId = "", selectedClassName = "全部")
            loadDramaList(refresh = true, classId = "", classesname = "", labelId = "", tag = "")
            return
        }
        val filterType = label.filterType.orEmpty().trim().lowercase()
        val displayName = label.labelName.ifBlank { label.labelId }
        if (filterType == "class") {
            val classId = label.classId.orEmpty().ifBlank { label.labelId.removePrefix("class:") }
            _dramaClassState.value = _dramaClassState.value.copy(selectedClassId = classId, selectedClassName = displayName)
            loadDramaList(refresh = true, classId = classId, classesname = displayName, labelId = "", tag = "")
        } else {
            val realLabelId = label.labelId.removePrefix("label:")
            _dramaClassState.value = _dramaClassState.value.copy(selectedClassId = "", selectedClassName = "标签：$displayName")
            // 与脚本保持一致：具体标签只通过 labelIds 请求；不再同时混传 className / tagId 等别名参数。
            loadDramaList(refresh = true, classId = "", classesname = "", labelId = realLabelId, tag = "")
        }
    }

    fun openDramaTagList(tag: String) {
        val normalized = tag.trim()
        if (normalized.isBlank()) return
        _dramaClassState.value = _dramaClassState.value.copy(selectedClassId = "", selectedClassName = "标签：$normalized")
        listLoadJob?.cancel()

        val cachedGroups = _seriesClassState.value.groupsByType[SeriesContentType.Drama.key].orEmpty()
        val cachedLabel = findDramaLabelByName(normalized, cachedGroups)
        if (cachedLabel != null) {
            selectDramaFilter(cachedLabel)
            return
        }

        // 详情页只有标签名称，没有 labelId。标签列表由服务端按 classId 同步，上游列表筛选需要 labelId。
        // 所以进入“同标签广播剧”页时先拉取广播剧标签分组，再把标签名解析成真实 labelId 后请求列表。
        viewModelScope.launch {
            _listState.value = _listState.value.copy(
                isLoading = true,
                isLoadingMore = false,
                error = null,
                keyword = "",
                classId = "",
                classesname = normalized,
                labelId = "",
                tag = "",
                currentPage = 1
            )

            repository.getContentClasses(SeriesContentType.Drama.key).fold(
                onSuccess = { groups ->
                    val latest = _seriesClassState.value
                    _seriesClassState.value = latest.copy(
                        isLoading = false,
                        error = null,
                        groupsByType = latest.groupsByType + (SeriesContentType.Drama.key to groups)
                    )
                    val label = findDramaLabelByName(normalized, groups)
                    if (label != null) {
                        selectDramaFilter(label)
                    } else {
                        // 兜底：服务端会按标签名重新解析真实 labelId，再请求上游。
                        loadDramaList(refresh = true, keyword = "", classId = "", classesname = normalized, labelId = "", tag = normalized)
                    }
                },
                onFailure = { e ->
                    _seriesClassState.value = _seriesClassState.value.copy(
                        isLoading = false,
                        error = e.message ?: "标签加载失败"
                    )
                    loadDramaList(refresh = true, keyword = "", classId = "", classesname = normalized, labelId = "", tag = normalized)
                }
            )
        }
    }

    private fun findDramaLabelByName(tag: String, groups: List<SeriesClassGroup>): SeriesClassLabel? {
        val normalized = normalizeLabelForMatch(tag)
        if (normalized.isBlank()) return null
        val labels = groups.flatMap { it.labelInfoList }
            .sortedBy { label ->
                when (label.filterType.orEmpty().trim().lowercase()) {
                    "label" -> 0
                    "category" -> 1
                    "class" -> 2
                    else -> 1
                }
            }
        return labels.firstOrNull { normalizeLabelForMatch(it.labelName) == normalized }
            ?: labels.firstOrNull { normalizeLabelForMatch(it.labelId.removePrefix("label:").removePrefix("class:")) == normalized }
            ?: labels.firstOrNull { label ->
                val name = normalizeLabelForMatch(label.labelName)
                name.isNotBlank() && (name.contains(normalized) || normalized.contains(name))
            }
    }

    private fun normalizeLabelForMatch(value: String?): String {
        return value.orEmpty()
            .trim()
            .replace("　", "")
            .replace(" ", "")
            .lowercase()
    }


    fun loadComicList(
        keyword: String = "",
        refresh: Boolean = false,
        classId: String = _comicListState.value.classId,
        classesname: String = _comicListState.value.classesname,
        labelId: String = _comicListState.value.labelId
    ) {
        val normalizedKeyword = keyword.trim()
        val normalizedClassId = classId.trim()
        val normalizedClassName = classesname.trim()
        val normalizedLabelId = labelId.trim()
        val state = _comicListState.value
        val page = if (refresh) 1 else state.currentPage.coerceAtLeast(1)

        if (comicLoadJob?.isActive == true) {
            if (!refresh) return
            comicLoadJob?.cancel()
        }
        if (!refresh && state.total > 0 && state.items.size >= state.total) return

        comicLoadJob = viewModelScope.launch {
            if (refresh) {
                _comicListState.value = state.copy(
                    isLoading = true,
                    error = null,
                    keyword = normalizedKeyword,
                    classId = normalizedClassId,
                    classesname = normalizedClassName,
                    labelId = normalizedLabelId,
                    currentPage = 1
                )
            } else if (page > 1) {
                _comicListState.value = state.copy(isLoading = true, error = null)
            }

            val request = async(Dispatchers.IO) {
                repository.getComicList(
                    page = page,
                    pageSize = dramaListPageSize,
                    keyword = normalizedKeyword.ifBlank { null },
                    classId = normalizedClassId.ifBlank { null },
                    classesname = normalizedClassName.ifBlank { null },
                    labelId = normalizedLabelId.ifBlank { null }
                )
            }
            request.await().fold(
                onSuccess = { data ->
                    val latest = _comicListState.value
                    val incomingRows = data.rows
                    val transientEmptyRefresh = refresh && incomingRows.isEmpty()
                    val merged = when {
                        transientEmptyRefresh && latest.items.isNotEmpty() -> latest.items
                        refresh -> incomingRows
                        else -> (latest.items + incomingRows).distinctBy { it.dramaId }
                    }
                    if (incomingRows.isNotEmpty()) discoveryAutoRetryAttempts[SeriesContentType.Comic] = 0
                    _comicListState.value = latest.copy(
                        isLoading = false,
                        error = null,
                        items = merged,
                        total = if (transientEmptyRefresh && latest.total > 0) latest.total else data.total,
                        currentPage = if (transientEmptyRefresh) 1 else page + 1,
                        keyword = normalizedKeyword,
                        classId = normalizedClassId,
                        classesname = normalizedClassName,
                        labelId = normalizedLabelId
                    )
                    if (transientEmptyRefresh) scheduleDiscoveryRefreshRetry(SeriesContentType.Comic)
                },
                onFailure = { e ->
                    _comicListState.value = _comicListState.value.copy(
                        isLoading = false,
                        error = e.message ?: "漫画加载失败"
                    )
                    scheduleDiscoveryRefreshRetry(SeriesContentType.Comic)
                }
            )
        }
    }

    fun selectComicClass(label: SeriesClassLabel?) {
        if (label == null || label.labelId.isBlank()) {
            loadComicList(refresh = true, classId = "", classesname = "", labelId = "")
            return
        }
        val filterType = label.filterType.orEmpty().trim().lowercase()
        when (filterType) {
            "class" -> {
                val classId = label.classId.orEmpty().ifBlank { label.labelId.removePrefix("class:") }
                loadComicList(refresh = true, classId = classId, classesname = label.labelName, labelId = "")
            }
            "subject" -> {
                val subjectId = label.labelId.removePrefix("subject:")
                loadComicList(refresh = true, classId = "", classesname = "", labelId = "subject:$subjectId")
            }
            else -> {
                // 具体标签走 dramaList + dramaType=1 + labelIds。
                loadComicList(refresh = true, classId = "", classesname = "", labelId = label.labelId.removePrefix("label:"))
            }
        }
    }

    fun loadComicDetail(comicId: String, force: Boolean = false) {
        if (comicId.isBlank()) return
        val current = _comicDetailState.value
        if (current.comicId == comicId && current.detail != null && !force) return
        if (current.comicId.isNotBlank() && current.detail != null) {
            comicDetailSnapshots.putBounded(current.comicId, current.copy(isLoading = false))
        }
        if (!force) {
            comicDetailSnapshots[comicId]?.let { cached ->
                _comicDetailState.value = cached.copy(isLoading = false, error = null)
                return
            }
        }
        // 下载过部分漫画后，本地离线目录可能只有已下载话数。
        // 这里不再因为已有 state 就直接返回，避免再次进入详情页时只显示本地已下载目录。
        comicDetailJob?.cancel()
        comicDetailJob = viewModelScope.launch {
            val pendingChapterIndex = requestedComicChapterIndex
            val pendingPageIndex = requestedComicPageIndex
            val pendingSeriesId = requestedComicChapterSeriesId
            requestedComicChapterIndex = null
            requestedComicPageIndex = null
            requestedComicChapterSeriesId = null

            _comicDetailState.value = ComicDetailUiState(comicId = comicId, isLoading = true)
            // 离线目录只作为网络失败时的兜底，不能优先覆盖在线完整目录。
            val request = async(Dispatchers.IO) { dramaDetailResourceEngine.load(comicId, contentType = "comic") }
            request.await().fold(
                onSuccess = { detail ->
                    val resolvedDetail = detail.withComicListCoverFallback()
                    val fallbackSeries = mergeSeries(detail.dramaSeriesList.orEmpty())
                    val targetIndex = fallbackSeries.resolveComicChapterIndex(
                        requestedSeriesId = pendingSeriesId,
                        requestedChapter = null,
                        fallbackIndex = pendingChapterIndex ?: 0
                    )
                    val targetPage = pendingPageIndex?.coerceAtLeast(0) ?: 0
                    _comicDetailState.value = ComicDetailUiState(
                        comicId = comicId,
                        isLoading = false,
                        detail = resolvedDetail,
                        seriesList = fallbackSeries,
                        currentIndex = targetIndex,
                        initialPageIndex = targetPage
                    )
                    checkCloudFavorite(comicId)
                    val shouldAutoLoadChapter = pendingChapterIndex != null || pendingPageIndex != null || !pendingSeriesId.isNullOrBlank()
                    if (fallbackSeries.isNotEmpty() && shouldAutoLoadChapter) {
                        // 旧版可可FM漫画详情页不在打开详情时立即拉取当前话图片，只有从阅读记录/指定章节进入时才预取。
                        // 普通进入详情页时不抢 dramaSeriesDetail，避免详情页被章节图片接口拖成 timeout。
                        viewModelScope.launch {
                            if (_comicDetailState.value.detail?.dramaId == comicId) {
                                selectComicChapter(targetIndex, targetPage)
                            }
                        }
                    }
                    // 旧版可可FM优先使用 dramaDetail 内嵌目录；只有详情里没有目录时才补拉目录接口。
                    if (fallbackSeries.isEmpty()) viewModelScope.launch seriesRefresh@{
                        if (_comicDetailState.value.detail?.dramaId != comicId) return@seriesRefresh
                        repository.getDramaSeriesList(dramaId = comicId, page = 1, pageSize = 500).onSuccess { page ->
                            val latest = _comicDetailState.value
                            if (latest.detail?.dramaId != comicId) return@onSuccess
                            val selectedBeforeMerge = latest.seriesList.getOrNull(latest.currentIndex)
                            val merged = mergeSeries(if (page.rows.isNotEmpty()) page.rows else fallbackSeries)
                            val targetAfterMerge = merged.resolveComicChapterIndex(
                                requestedSeriesId = pendingSeriesId,
                                requestedChapter = selectedBeforeMerge,
                                fallbackIndex = latest.currentIndex
                            )
                            val selectedAfterMergeId = merged.getOrNull(targetAfterMerge)?.dramaSeriesId.orEmpty()
                            val selectedDetail = latest.seriesDetail
                                ?.takeIf { it.dramaSeriesId == selectedAfterMergeId }
                                ?: latest.adjacentSeriesDetails[targetAfterMerge]
                                ?: comicSeriesDetailCache[selectedAfterMergeId]
                            _comicDetailState.value = latest.copy(
                                seriesList = merged,
                                currentIndex = targetAfterMerge,
                                initialPageIndex = latest.initialPageIndex,
                                seriesDetail = selectedDetail,
                                isSeriesLoading = if (selectedDetail != null) false else latest.isSeriesLoading,
                                seriesError = if (selectedDetail != null) null else latest.seriesError
                            )
                            if (merged.isNotEmpty()) {
                                val center = targetAfterMerge.coerceIn(0, merged.lastIndex)
                                prefetchComicChapterAround(center)
                            }
                        }
                    }
                },
                onFailure = { e ->
                    if (_comicDetailState.value.detail?.dramaId == comicId) {
                        _comicDetailState.value = _comicDetailState.value.copy(isLoading = false)
                        return@fold
                    }
                    val offlineFallbackDetail = OfflineContentManager.offlineComicDetail(comicId)
                    val offlineFallbackSeries = OfflineContentManager.offlineComicSeriesList(comicId)
                    if (offlineFallbackDetail != null && offlineFallbackSeries.isNotEmpty()) {
                        val targetIndex = offlineFallbackSeries.resolveComicChapterIndex(
                            requestedSeriesId = pendingSeriesId,
                            requestedChapter = null,
                            fallbackIndex = pendingChapterIndex ?: 0
                        )
                        val targetPage = pendingPageIndex?.coerceAtLeast(0) ?: 0
                        _comicDetailState.value = ComicDetailUiState(
                            comicId = comicId,
                            isLoading = false,
                            detail = offlineFallbackDetail,
                            seriesList = offlineFallbackSeries,
                            currentIndex = targetIndex,
                            initialPageIndex = targetPage,
                            error = null
                        )
                    } else {
                        _comicDetailState.value = ComicDetailUiState(comicId = comicId, isLoading = false, error = e.message ?: "漫画详情加载失败")
                    }
                }
            )
        }
    }

    private fun List<DramaSeries>.resolveComicChapterIndex(
        requestedSeriesId: String?,
        requestedChapter: DramaSeries?,
        fallbackIndex: Int
    ): Int {
        if (isEmpty()) return 0
        val byRequestedId = requestedSeriesId
            ?.takeIf { it.isNotBlank() }
            ?.let { id -> indexOfFirst { it.dramaSeriesId == id }.takeIf { index -> index >= 0 } }
        if (byRequestedId != null) return byRequestedId

        val byChapterId = requestedChapter?.dramaSeriesId
            ?.takeIf { it.isNotBlank() }
            ?.let { id -> indexOfFirst { it.dramaSeriesId == id }.takeIf { index -> index >= 0 } }
        if (byChapterId != null) return byChapterId

        val byResourceId = requestedChapter?.resourceId
            ?.takeIf { it.isNotBlank() }
            ?.let { id -> indexOfFirst { it.resourceId == id }.takeIf { index -> index >= 0 } }
        if (byResourceId != null) return byResourceId

        val byOriginalName = requestedChapter?.originalName
            ?.takeIf { it.isNotBlank() }
            ?.let { name -> indexOfFirst { it.originalName == name }.takeIf { index -> index >= 0 } }
        if (byOriginalName != null) return byOriginalName

        val byFileName = requestedChapter?.fileName
            ?.takeIf { it.isNotBlank() }
            ?.let { name -> indexOfFirst { it.fileName == name }.takeIf { index -> index >= 0 } }
        if (byFileName != null) return byFileName

        return fallbackIndex.coerceIn(0, lastIndex)
    }

    private fun resolveComicInitialPageIndex(requestedPageIndex: Int): Int {
        // Int.MAX_VALUE 是“进入上一话末尾”的语义标记，不能在 ViewModel 提前换算成具体页码。
        // 具体最后一页必须等阅读器拿到真实页面并完成布局后再锚定；否则章节顶部的上一话加载占位会抢占滚动锚点。
        return if (requestedPageIndex == Int.MAX_VALUE) Int.MAX_VALUE else requestedPageIndex.coerceAtLeast(0)
    }

    private fun DramaDetail.withComicListCoverFallback(): DramaDetail {
        if (!displayCoverUrl.isNullOrBlank()) return this
        val fallback = (_comicListState.value.items + _searchState.value.comicItems)
            .firstOrNull { it.dramaId == dramaId }
            ?.displayCoverUrl
        if (!fallback.isNullOrBlank()) updateDramaProfileCover(dramaId, fallback)
        return if (fallback.isNullOrBlank()) this else copy(coverImgUrl = fallback)
    }

    fun selectComicChapter(index: Int, initialPageIndex: Int = 0) {
        val state = _comicDetailState.value
        val chapter = state.seriesList.getOrNull(index) ?: return
        val requestSeq = ++comicSeriesRequestSeq
        // 章节很多时，旧的批量预热会和当前章节抢网络；用户点击章节时优先保证目标章节秒开。
        comicSeriesWarmupJob?.cancel()
        val offlineDetail = state.detail?.dramaId?.let { OfflineContentManager.offlineComicSeriesDetail(it, chapter.dramaSeriesId) }
        if (offlineDetail != null) {
            comicSeriesJob?.cancel()
            comicSeriesDetailCache[chapter.dramaSeriesId] = offlineDetail
            _comicDetailState.value = state.copy(
                currentIndex = index,
                initialPageIndex = resolveComicInitialPageIndex(initialPageIndex),
                isSeriesLoading = false,
                seriesError = null,
                seriesDetail = offlineDetail,
                adjacentSeriesDetails = rememberCurrentComicChapterAsAdjacent(state) + (index to offlineDetail)
            )
            prefetchComicChapterAround(index)
            warmupComicChapterDetails(index)
            return
        }
        val cached = state.adjacentSeriesDetails[index]
            ?: comicSeriesDetailCache[chapter.dramaSeriesId]
            ?: ComicChapterCacheStore.get(chapter.dramaSeriesId)?.also { comicSeriesDetailCache[chapter.dramaSeriesId] = it }
        comicSeriesJob?.cancel()
        if (cached != null) {
            fillComicCoverFromFirstPageIfNeeded(index, cached)
            _comicDetailState.value = _comicDetailState.value.copy(
                currentIndex = index,
                initialPageIndex = resolveComicInitialPageIndex(initialPageIndex),
                isSeriesLoading = false,
                seriesError = null,
                seriesDetail = cached,
                adjacentSeriesDetails = rememberCurrentComicChapterAsAdjacent(_comicDetailState.value) + (index to cached)
            )
            prefetchComicChapterAround(index)
            warmupComicChapterDetails(index)
            return
        }
        val adjacentWithCurrent = rememberCurrentComicChapterAsAdjacent(state)
        _comicDetailState.value = state.copy(
            currentIndex = index,
            initialPageIndex = initialPageIndex,
            isSeriesLoading = true,
            seriesError = null,
            seriesDetail = null,
            adjacentSeriesDetails = adjacentWithCurrent
        )
        comicSeriesJob = viewModelScope.launch {
            val result = seriesResourceEngine.load(chapter.dramaSeriesId)
            if (requestSeq != comicSeriesRequestSeq) return@launch
            result.fold(
                onSuccess = { detail ->
                    val latest = _comicDetailState.value
                    if (latest.currentIndex != index || latest.seriesList.getOrNull(index)?.dramaSeriesId != chapter.dramaSeriesId) return@fold
                    comicSeriesDetailCache[chapter.dramaSeriesId] = detail
                    ComicChapterCacheStore.put(chapter.dramaSeriesId, detail)
                    fillComicCoverFromFirstPageIfNeeded(index, detail)
                    val refreshed = _comicDetailState.value
                    if (requestSeq != comicSeriesRequestSeq || refreshed.currentIndex != index) return@fold
                    _comicDetailState.value = refreshed.copy(
                        currentIndex = index,
                        initialPageIndex = resolveComicInitialPageIndex(initialPageIndex),
                        isSeriesLoading = false,
                        seriesError = null,
                        seriesDetail = detail,
                        adjacentSeriesDetails = refreshed.adjacentSeriesDetails + (index to detail)
                    )
                    prefetchComicChapterAround(index)
                    warmupComicChapterDetails(index)
                    // 阅读记录只在漫画阅读器实际可见页面后同步，详情页预加载/选章不产生历史。
                },
                onFailure = { e ->
                    val latest = _comicDetailState.value
                    if (requestSeq != comicSeriesRequestSeq || latest.currentIndex != index) return@fold
                    val gateRequired = handleResourcePasswordRequired(e)
                    _comicDetailState.value = latest.copy(
                        currentIndex = index,
                        initialPageIndex = initialPageIndex,
                        isSeriesLoading = false,
                    seriesError = if (gateRequired) "请验证资源访问密码" else e.message ?: "漫画章节加载失败"
                    )
                }
            )
        }
    }

    fun ensureComicChapterLoaded(index: Int) {
        val state = _comicDetailState.value
        val chapter = state.seriesList.getOrNull(index) ?: return
        val id = chapter.dramaSeriesId.takeIf { it.isNotBlank() } ?: return
        if (comicSeriesPrefetching.contains(id)) return
        if (index == state.currentIndex && state.seriesDetail?.dramaSeriesId == id) return
        if (state.adjacentSeriesDetails[index]?.dramaSeriesId == id) return
        val cached = comicSeriesDetailCache[id] ?: ComicChapterCacheStore.get(id)?.also { comicSeriesDetailCache[id] = it }
        if (cached != null) {
            _comicDetailState.value = state.copy(
                seriesDetail = if (index == state.currentIndex) cached else state.seriesDetail,
                isSeriesLoading = if (index == state.currentIndex) false else state.isSeriesLoading,
                seriesError = if (index == state.currentIndex) null else state.seriesError,
                adjacentSeriesDetails = state.adjacentSeriesDetails + (index to cached)
            )
            return
        }
        val offlineDetail = state.detail?.dramaId?.let { OfflineContentManager.offlineComicSeriesDetail(it, id) }
        if (offlineDetail != null) {
            comicSeriesDetailCache[id] = offlineDetail
            _comicDetailState.value = state.copy(
                seriesDetail = if (index == state.currentIndex) offlineDetail else state.seriesDetail,
                isSeriesLoading = if (index == state.currentIndex) false else state.isSeriesLoading,
                seriesError = if (index == state.currentIndex) null else state.seriesError,
                adjacentSeriesDetails = state.adjacentSeriesDetails + (index to offlineDetail)
            )
            return
        }
        comicSeriesPrefetching += id
        val seq = comicSeriesRequestSeq
        viewModelScope.launch {
            try {
                comicPrefetchSemaphore.withPermit {
                    if (seq != comicSeriesRequestSeq) return@withPermit
                    seriesResourceEngine.load(id).onSuccess { detail ->
                        if (seq != comicSeriesRequestSeq) return@onSuccess
                        comicSeriesDetailCache[id] = detail
                        ComicChapterCacheStore.put(id, detail)
                        fillComicCoverFromFirstPageIfNeeded(index, detail)
                        val latest = _comicDetailState.value
                        _comicDetailState.value = latest.copy(
                            seriesDetail = if (latest.currentIndex == index) detail else latest.seriesDetail,
                            isSeriesLoading = if (latest.currentIndex == index) false else latest.isSeriesLoading,
                            seriesError = if (latest.currentIndex == index) null else latest.seriesError,
                            adjacentSeriesDetails = latest.adjacentSeriesDetails + (index to detail)
                        )
                    }
                }
            } finally {
                comicSeriesPrefetching -= id
            }
        }
    }

    private fun rememberCurrentComicChapterAsAdjacent(state: ComicDetailUiState): Map<Int, DramaSeriesDetail> {
        val detail = state.seriesDetail ?: return state.adjacentSeriesDetails
        return state.adjacentSeriesDetails + (state.currentIndex to detail)
    }

    private fun prefetchComicChapterAround(centerIndex: Int) {
        val series = _comicDetailState.value.seriesList
        if (series.isEmpty()) return
        // 只保留当前章节前后一话的轻量预取，并串行/低并发执行。
        // 旧逻辑会在漫画页触发多个并发章节解析和大量图片请求，退出后仍占用全局 OkHttp/Coil 队列，导致 App 其他内容也变慢。
        comicNeighborPrefetchJob?.cancel()
        val seq = comicSeriesRequestSeq
        val orderedIndexes = listOf(centerIndex + 1, centerIndex - 1).filter { it in series.indices }
        comicNeighborPrefetchJob = viewModelScope.launch {
            for (idx in orderedIndexes) {
                if (seq != comicSeriesRequestSeq) return@launch
                val chapter = _comicDetailState.value.seriesList.getOrNull(idx) ?: continue
                val id = chapter.dramaSeriesId
                if (id.isBlank() || comicSeriesDetailCache.containsKey(id) || comicSeriesPrefetching.contains(id)) continue
                val disk = ComicChapterCacheStore.get(id)
                if (disk != null) {
                    comicSeriesDetailCache[id] = disk
                    _comicDetailState.value = _comicDetailState.value.copy(
                        adjacentSeriesDetails = _comicDetailState.value.adjacentSeriesDetails + (idx to disk)
                    )
                    continue
                }
                comicSeriesPrefetching += id
                try {
                    comicPrefetchSemaphore.withPermit {
                        if (seq != comicSeriesRequestSeq) return@withPermit
                        seriesResourceEngine.load(id).onSuccess { detail ->
                            if (seq != comicSeriesRequestSeq) return@onSuccess
                            comicSeriesDetailCache[id] = detail
                            ComicChapterCacheStore.put(id, detail)
                            fillComicCoverFromFirstPageIfNeeded(idx, detail)
                            _comicDetailState.value = _comicDetailState.value.copy(
                                adjacentSeriesDetails = _comicDetailState.value.adjacentSeriesDetails + (idx to detail)
                            )
                        }
                    }
                } finally {
                    comicSeriesPrefetching -= id
                }
            }
        }
    }

    private fun warmupComicChapterDetails(centerIndex: Int, maxCount: Int = 0) {
        val series = _comicDetailState.value.seriesList
        if (series.isEmpty() || maxCount <= 0) return
        comicSeriesWarmupJob?.cancel()
        val safeCenter = centerIndex.coerceIn(0, series.lastIndex)
        val orderedIndexes = series.indices
            .sortedWith(compareBy<Int> { kotlin.math.abs(it - safeCenter) }.thenBy { it })
            .take(maxCount.coerceAtLeast(1))
        comicSeriesWarmupJob = viewModelScope.launch {
            for (idx in orderedIndexes) {
                val latest = _comicDetailState.value
                val chapter = latest.seriesList.getOrNull(idx) ?: continue
                val id = chapter.dramaSeriesId.takeIf { it.isNotBlank() } ?: continue
                if (comicSeriesDetailCache.containsKey(id) || comicSeriesPrefetching.contains(id)) continue

                val offlineDetail = latest.detail?.dramaId?.let { OfflineContentManager.offlineComicSeriesDetail(it, id) }
                if (offlineDetail != null) {
                    comicSeriesDetailCache[id] = offlineDetail
                    _comicDetailState.value = _comicDetailState.value.copy(
                        adjacentSeriesDetails = _comicDetailState.value.adjacentSeriesDetails + (idx to offlineDetail)
                    )
                    continue
                }

                comicSeriesPrefetching += id
                try {
                    seriesResourceEngine.load(id).onSuccess { detail ->
                        comicSeriesDetailCache[id] = detail
                        ComicChapterCacheStore.put(id, detail)
                        fillComicCoverFromFirstPageIfNeeded(idx, detail)
                        _comicDetailState.value = _comicDetailState.value.copy(
                            seriesDetail = if (_comicDetailState.value.currentIndex == idx) detail else _comicDetailState.value.seriesDetail,
                            isSeriesLoading = if (_comicDetailState.value.currentIndex == idx) false else _comicDetailState.value.isSeriesLoading,
                            seriesError = if (_comicDetailState.value.currentIndex == idx) null else _comicDetailState.value.seriesError,
                            adjacentSeriesDetails = _comicDetailState.value.adjacentSeriesDetails + (idx to detail)
                        )
                    }
                } finally {
                    comicSeriesPrefetching -= id
                }
                delay(28)
            }
        }
    }

    private fun fillComicCoverFromFirstPageIfNeeded(index: Int, detail: DramaSeriesDetail) {
        if (index != 0) return
        val currentDetail = _comicDetailState.value.detail ?: return
        if (!currentDetail.displayCoverUrl.isNullOrBlank()) return
        val firstImage = detail.dramaSeriesImgVos.orEmpty()
            .sortedWith(compareBy<ComicImage> { image -> image.sort.takeIf { order -> order > 0 } ?: Int.MAX_VALUE })
            .firstOrNull { image -> image.imageUrl.isNotBlank() }
            ?.imageUrl
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return
        _comicDetailState.value = _comicDetailState.value.copy(detail = currentDetail.copy(coverImgUrl = firstImage))
        updateDramaProfileCover(currentDetail.dramaId, firstImage)
    }

    private fun refreshLocalComicHistory() {
        val records = ComicHistoryStore.list()
        _profileState.value = _profileState.value.copy(
            comicReadHistory = records,
            comicReadHistoryTotal = records.size.toLong()
        )
    }

    fun syncComicReadProgress(silent: Boolean = false) {
        syncComicReadProgressAt(_comicDetailState.value.currentIndex, pageIndex = 0, pageTotal = 0, silent = silent)
    }

    fun syncComicReadProgressAt(chapterIndex: Int, pageIndex: Int = 0, pageTotal: Int = 0, silent: Boolean = false) {
        val state = _comicDetailState.value
        val detail = state.detail ?: return
        if (detail.dramaId.isBlank() || state.seriesList.isEmpty()) return
        val safeIndex = chapterIndex.coerceIn(0, state.seriesList.lastIndex)
        val safePageTotal = pageTotal.coerceAtLeast(0)
        val safePageIndex = if (safePageTotal > 0) pageIndex.coerceIn(0, safePageTotal - 1) else pageIndex.coerceAtLeast(0)
        val progress = calculateReaderProgressPercent(safeIndex, state.seriesList.size, safePageIndex, safePageTotal)
        val chapter = state.seriesList.getOrNull(safeIndex)
        val localRecord = ComicReadRecord(
            comicId = detail.dramaId,
            name = detail.name.ifBlank { "漫画" },
            coverImgUrl = detail.displayCoverUrl,
            seriesId = chapter?.dramaSeriesId.orEmpty(),
            seriesName = chapter?.name?.ifBlank { "第${safeIndex + 1}话" } ?: "第${safeIndex + 1}话",
            chapterIndex = safeIndex,
            chapterTotal = state.seriesList.size,
            pageIndex = safePageIndex,
            pageTotal = safePageTotal,
            progressPercent = progress,
            updatedAt = System.currentTimeMillis()
        )
        unmarkCloudLibraryDeleted(CloudLibraryDeleteStore.COMIC_READ, detail.dramaId)
        fun merge(record: ComicReadRecord) {
            val normalized = record.copy(
                comicId = record.comicId.ifBlank { detail.dramaId },
                name = record.name.ifBlank { detail.name.ifBlank { "漫画" } },
                coverImgUrl = record.coverImgUrl ?: detail.displayCoverUrl,
                seriesId = record.seriesId.ifBlank { chapter?.dramaSeriesId.orEmpty() },
                seriesName = record.seriesName.ifBlank { chapter?.name?.ifBlank { "第${safeIndex + 1}话" } ?: "第${safeIndex + 1}话" },
                chapterIndex = record.chapterIndex.coerceAtLeast(0),
                chapterTotal = if (record.chapterTotal > 0) record.chapterTotal else state.seriesList.size,
                pageIndex = record.pageIndex.coerceAtLeast(0),
                pageTotal = record.pageTotal.coerceAtLeast(0),
                progressPercent = record.progressPercent.coerceIn(0, 100)
            )
            val records = ComicHistoryStore.upsert(normalized)
            _profileState.value = _profileState.value.copy(
                comicReadHistory = records,
                comicReadHistoryTotal = records.size.toLong()
            )
        }
        if (!CloudAccountStore.isLoggedIn() || !currentVipActive()) {
            merge(localRecord)
            if (!silent) showGlobalMessage("漫画阅读记录已保存到本地")
            return
        }
        viewModelScope.launch {
            repository.saveComicReadProgress(
                comicId = localRecord.comicId,
                name = localRecord.name,
                coverImgUrl = localRecord.coverImgUrl,
                seriesId = localRecord.seriesId,
                seriesName = localRecord.seriesName,
                chapterIndex = localRecord.chapterIndex,
                chapterTotal = localRecord.chapterTotal,
                pageIndex = localRecord.pageIndex,
                pageTotal = localRecord.pageTotal,
                progressPercent = localRecord.progressPercent
            ).fold(
                onSuccess = { record ->
                    merge(record)
                    if (!silent) showGlobalMessage("漫画阅读进度已同步")
                },
                onFailure = {
                    merge(localRecord)
                    if (!silent) showGlobalMessage("云端同步失败，已先保存到本地")
                }
            )
        }
    }

    private fun calculateReaderProgressPercent(chapterIndex: Int, chapterTotal: Int, pageIndex: Int, pageTotal: Int): Int {
        if (chapterTotal <= 0) return 0
        val safeChapter = chapterIndex.coerceIn(0, chapterTotal - 1)
        val pagePart = if (pageTotal > 0) ((pageIndex.coerceIn(0, pageTotal - 1) + 1).toFloat() / pageTotal.toFloat()) else 1f
        return (((safeChapter + pagePart) * 100f) / chapterTotal.toFloat()).toInt().coerceIn(0, 100)
    }

    fun deleteComicReadHistory(comicId: String) {
        val id = comicId.trim()
        if (id.isBlank()) return
        markCloudLibraryDeleted(CloudLibraryDeleteStore.COMIC_READ, id)
        val records = ComicHistoryStore.delete(id).filterNot { it.comicId == id }
        _profileState.value = _profileState.value.copy(
            comicReadHistory = records,
            comicReadHistoryTotal = records.size.toLong()
        )
        if (CloudAccountStore.isLoggedIn() && currentVipActive()) {
            viewModelScope.launch { repository.deleteComicReadHistory(id) }
        }
    }

    fun deleteComicReadHistories(comicIds: Set<String>) {
        val ids = comicIds.filter { it.isNotBlank() }.toSet()
        if (ids.isEmpty()) return
        ids.forEach { id ->
            markCloudLibraryDeleted(CloudLibraryDeleteStore.COMIC_READ, id)
            ComicHistoryStore.delete(id)
        }
        val records = ComicHistoryStore.list().filterNot { it.comicId in ids }
        _profileState.value = _profileState.value.copy(
            comicReadHistory = records,
            comicReadHistoryTotal = records.size.toLong()
        )
        if (CloudAccountStore.isLoggedIn() && currentVipActive()) {
            viewModelScope.launch { ids.forEach { id -> repository.deleteComicReadHistory(id) } }
        }
    }

    fun clearComicReadHistory() {
        val records = ComicHistoryStore.clear()
        _profileState.value = _profileState.value.copy(
            comicReadHistory = records,
            comicReadHistoryTotal = 0
        )
        showGlobalMessage("漫画阅读记录已清空")
    }

    fun toggleComicFavorite(detail: DramaDetail?) {
        val targetDetail = detail ?: _comicDetailState.value.detail ?: return showGlobalMessage("当前漫画暂不能收藏")
        if (targetDetail.dramaId.isBlank()) { showGlobalMessage("当前漫画暂不能收藏"); return }
        val target = targetDetail.dramaId !in _cloudFavoriteDramaIds.value
        if (!CloudAccountStore.isLoggedIn() || !currentVipActive()) {
            val comicItem = DramaItem(
                dramaId = targetDetail.dramaId,
                name = targetDetail.name,
                dramaType = 1,
                synopsis = targetDetail.synopsis,
                coverImgUrl = targetDetail.displayCoverUrl,
                stateFlag = targetDetail.stateFlag,
                dramaSeriesTotal = targetDetail.dramaSeriesTotal,
                playNum = targetDetail.playNum,
                dramaLabelNameList = listOf("漫画"),
                collectNum = targetDetail.collectNum
            )
            LocalDramaLibraryStore.setFavoriteByItem(comicItem, target)
            ComicHistoryStore.setFavorite(targetDetail.dramaId, target)
            if (target) unmarkCloudLibraryDeleted(CloudLibraryDeleteStore.DRAMA_FAVORITE, targetDetail.dramaId)
            else markCloudLibraryDeleted(CloudLibraryDeleteStore.DRAMA_FAVORITE, targetDetail.dramaId)
            applyLocalLibraryState(message = if (target) "本地收藏成功" else "已取消本地收藏")
            showGlobalMessage(if (target) "本地收藏成功" else "已取消本地收藏")
            return
        }
        viewModelScope.launch {
            repository.toggleCloudFavorite(targetDetail, favorite = target, isComic = true).fold(
                onSuccess = { result ->
                    val next = _cloudFavoriteDramaIds.value.toMutableSet()
                    if (result.favorite) {
                        next.add(targetDetail.dramaId)
                        unmarkCloudLibraryDeleted(CloudLibraryDeleteStore.DRAMA_FAVORITE, targetDetail.dramaId)
                    } else {
                        next.remove(targetDetail.dramaId)
                        markCloudLibraryDeleted(CloudLibraryDeleteStore.DRAMA_FAVORITE, targetDetail.dramaId)
                    }
                    _cloudFavoriteDramaIds.value = next
                    ComicHistoryStore.setFavorite(targetDetail.dramaId, result.favorite)
                    val msg = if (result.favorite) "云端收藏成功" else "已取消云端收藏"
                    _profileState.value = _profileState.value.copy(message = msg, error = null)
                    showGlobalMessage(msg)
                    refreshProfileCloudData(silent = true)
                },
                onFailure = { e -> showGlobalMessage(e.message ?: "漫画收藏操作失败") }
            )
        }
    }

    fun selectPrevComicChapter() {
        val idx = (_comicDetailState.value.currentIndex - 1).coerceAtLeast(0)
        if (idx != _comicDetailState.value.currentIndex) selectComicChapter(idx, Int.MAX_VALUE)
    }

    fun selectNextComicChapter() {
        val state = _comicDetailState.value
        val idx = (state.currentIndex + 1).coerceAtMost((state.seriesList.size - 1).coerceAtLeast(0))
        if (idx != state.currentIndex) selectComicChapter(idx, 0)
    }

    fun clearComicDetail() {
        comicDetailJob?.cancel()
        comicSeriesJob?.cancel()
        comicSeriesWarmupJob?.cancel()
        comicNeighborPrefetchJob?.cancel()
        comicSeriesRequestSeq++
        comicSeriesDetailCache.clear()
        comicSeriesPrefetching.clear()
        _comicDetailState.value = ComicDetailUiState()
    }


    fun loadBookList(
        keyword: String = "",
        refresh: Boolean = false,
        categoryId: String = _bookListState.value.categoryId,
        categoryName: String = _bookListState.value.categoryName
    ) {
        val normalizedKeyword = keyword.trim()
        val normalizedCategoryId = categoryId.trim()
        val normalizedCategoryName = categoryName.trim()
        val state = _bookListState.value
        val page = if (refresh) 1 else state.currentPage.coerceAtLeast(1)

        if (bookLoadJob?.isActive == true) {
            if (!refresh) return
            bookLoadJob?.cancel()
        }
        if (!refresh && state.total > 0 && state.items.size >= state.total) return

        bookLoadJob = viewModelScope.launch {
            if (refresh) {
                _bookListState.value = state.copy(
                    isLoading = true,
                    error = null,
                    keyword = normalizedKeyword,
                    categoryId = normalizedCategoryId,
                    categoryName = normalizedCategoryName,
                    currentPage = 1
                )
            } else if (page > 1) {
                _bookListState.value = state.copy(isLoading = true, error = null)
            }

            val request = async(Dispatchers.IO) {
                repository.getBookList(
                    page = page,
                    pageSize = dramaListPageSize,
                    keyword = normalizedKeyword.ifBlank { null },
                    categoryId = normalizedCategoryId.ifBlank { null },
                    categoryName = normalizedCategoryName.ifBlank { null }
                )
            }
            request.await().fold(
                onSuccess = { data ->
                    val latestState = _bookListState.value
                    val incomingRows = data.rows
                    val transientEmptyRefresh = refresh && incomingRows.isEmpty()
                    val mergedItems = when {
                        transientEmptyRefresh && latestState.items.isNotEmpty() -> latestState.items
                        refresh -> incomingRows
                        else -> (latestState.items + incomingRows).distinctBy { it.bookId }
                    }
                    if (incomingRows.isNotEmpty()) discoveryAutoRetryAttempts[SeriesContentType.Book] = 0
                    _bookListState.value = latestState.copy(
                        isLoading = false,
                        error = null,
                        items = mergedItems,
                        total = if (transientEmptyRefresh && latestState.total > 0) latestState.total else data.total,
                        currentPage = if (transientEmptyRefresh) 1 else page + 1,
                        keyword = normalizedKeyword,
                        categoryId = normalizedCategoryId,
                        categoryName = normalizedCategoryName
                    )
                    if (transientEmptyRefresh) scheduleDiscoveryRefreshRetry(SeriesContentType.Book)
                },
                onFailure = { e ->
                    _bookListState.value = _bookListState.value.copy(
                        isLoading = false,
                        error = e.message ?: "小说加载失败"
                    )
                    scheduleDiscoveryRefreshRetry(SeriesContentType.Book)
                }
            )
        }
    }

    fun selectBookClass(label: SeriesClassLabel?) {
        if (label == null || label.labelId.isBlank()) {
            loadBookList(refresh = true, categoryId = "", categoryName = "")
        } else {
            loadBookList(refresh = true, categoryId = label.labelId, categoryName = label.labelName)
        }
    }

    fun loadBookReader(bookId: String, loadContent: Boolean = false, force: Boolean = false) {
        val current = _bookReaderState.value
        if (current.bookId.isNotBlank() && (current.bookItem != null || current.indexes.isNotEmpty())) {
            bookReaderSnapshots.putBounded(current.bookId, current.copy(isLoading = false))
        }
        if (!force) {
            bookReaderSnapshots[bookId]?.let { cached ->
                if (!loadContent || cached.content != null) {
                    _bookReaderState.value = cached.copy(isLoading = false, error = null)
                    return
                }
            }
        }
        // 不能只因为已有本地目录就直接返回：部分下载后本地目录可能只有已下载章节。
        // 每次进入详情/阅读优先刷新在线完整目录，离线目录只在网络失败或在线目录为空时兜底。
        bookCatalogJob?.cancel()
        bookReaderJob?.cancel()
        bookReaderGeneration += 1L
        cancelAndClearJobs(bookChapterLoadJobs)
        if (current.bookId != bookId) {
            novelReaderEngine.clearMemoryExcept(bookId)
        }
        bookCatalogJob = viewModelScope.launch {
            val immediateBook = currentBookItem(bookId)
            val reusableState = current.takeIf { it.bookId == bookId }
            _bookReaderState.value = BookReaderUiState(
                bookId = bookId,
                bookTitle = immediateBook?.bookName ?: reusableState?.bookTitle ?: "小说",
                bookItem = immediateBook ?: reusableState?.bookItem,
                indexes = reusableState?.indexes.orEmpty(),
                currentIdx = reusableState?.currentIdx ?: 0,
                currentIndex = reusableState?.currentIndex,
                content = reusableState?.content,
                adjacentContents = reusableState?.adjacentContents.orEmpty(),
                initialPageIndex = reusableState?.initialPageIndex ?: 0,
                initialPageTotal = reusableState?.initialPageTotal ?: 0,
                // 详情页必须明确表现本次实时详情/目录请求；已有列表数据只用于填充标题，不能冒充请求已完成。
                isLoading = if (loadContent) immediateBook == null && reusableState == null else true,
                error = null
            )
            // 详情与目录互不依赖，并行请求，避免两个慢上游请求串行叠加等待。
            val detailDeferred = async(Dispatchers.IO) { repository.getBookDetail(bookId) }
            val indexesDeferred = async(Dispatchers.IO) { repository.getBookIndexes(bookId) }
            val cachedDetailDeferred = async(Dispatchers.IO) { novelReaderEngine.cachedBook(bookId) }
            val cachedIndexesDeferred = async(Dispatchers.IO) { novelReaderEngine.cachedIndexes(bookId) }
            val cachedDetail = cachedDetailDeferred.await()
            val cachedIndexPage = cachedIndexesDeferred.await()
            if (cachedIndexPage?.rows?.isNotEmpty() == true && _bookReaderState.value.indexes.isEmpty()) {
                val cachedIndexes = cachedIndexPage.rows
                val savedRecord = latestBookReadRecord(bookId)
                val requestedIdx = requestedBookChapterIndex?.coerceIn(0, cachedIndexes.lastIndex)
                val targetIdx = requestedIdx ?: savedRecord?.chapterIndex?.coerceIn(0, cachedIndexes.lastIndex) ?: 0
                val targetPage = if (requestedIdx != null) {
                    requestedBookPageIndex?.coerceAtLeast(0) ?: 0
                } else {
                    savedRecord?.pageIndex?.coerceAtLeast(0) ?: 0
                }
                _bookReaderState.value = _bookReaderState.value.copy(
                    bookTitle = cachedDetail?.bookName?.takeIf { it.isNotBlank() } ?: _bookReaderState.value.bookTitle,
                    bookItem = cachedDetail ?: _bookReaderState.value.bookItem,
                    indexes = cachedIndexes,
                    currentIdx = targetIdx,
                    currentIndex = cachedIndexes[targetIdx],
                    initialPageIndex = targetPage,
                    initialPageTotal = savedRecord?.pageTotal?.coerceAtLeast(0) ?: 0,
                    // 磁盘目录可先用于定位章节，但实时完整目录仍在请求中。
                    isLoading = true,
                    error = null
                )
                if (loadContent) loadBookChapterContent(targetIdx, cancelPrevious = false)
            }
            // 直接进入阅读器时让目录和正文先走，详情请求不能挡在正文前面。
            val detailResult = if (loadContent) null else detailDeferred.await()
            val fallbackBook = currentBookItem(bookId)
            val fallbackCover = fallbackBook?.displayCoverUrl?.takeIf { it.isNotBlank() }
            val rawDetail = detailResult?.getOrNull()
            val detail = when {
                rawDetail != null && rawDetail.displayCoverUrl.isNullOrBlank() && fallbackCover != null -> {
                    rawDetail.copy(coverImgUrl = fallbackCover)
                }
                rawDetail != null -> rawDetail
                else -> cachedDetail ?: fallbackBook
            }
            if (detail != null && detail.bookId.isNotBlank()) launch(Dispatchers.IO) {
                novelReaderEngine.storeBook(detail)
            }
            updateBookProfileCover(bookId, detail?.displayCoverUrl ?: fallbackCover)
            val bookTitle = detail?.bookName?.takeIf { it.isNotBlank() }
                ?: fallbackBook?.bookName?.takeIf { it.isNotBlank() }
                ?: latestBookReadRecord(bookId)?.bookName?.takeIf { it.isNotBlank() }
                ?: _bookListState.value.items.firstOrNull { it.bookId == bookId }?.bookName
                ?: "小说"
            _bookSocialState.value = BookSocialState(bookId = bookId)
            loadBookCloudState(bookId)
            if (!loadContent && detail != null) {
                val latest = _bookReaderState.value
                _bookReaderState.value = latest.copy(
                    bookId = bookId,
                    bookTitle = bookTitle,
                    bookItem = detail,
                    // 等实时目录请求结束后再关闭详情页加载态，避免先显示旧目录再无提示替换。
                    isLoading = true,
                    error = null
                )
            }

            indexesDeferred.await().fold(
                onSuccess = { page ->
                    val indexes = page.rows
                    if (indexes.isNotEmpty()) launch(Dispatchers.IO) { novelReaderEngine.storeIndexes(bookId, page) }
                    if (indexes.isEmpty()) {
                        val offlineIndexes = OfflineContentManager.offlineBookIndexes(bookId)
                        if (offlineIndexes.isNotEmpty()) {
                            val offlineTitle = OfflineContentManager.offlineBookItem(bookId)?.bookName?.takeIf { it.isNotBlank() } ?: bookTitle
                            val savedRecord = latestBookReadRecord(bookId)
                            val savedIdx = savedRecord?.chapterIndex?.coerceIn(0, offlineIndexes.lastIndex) ?: 0
                            val requestedIdx = requestedBookChapterIndex?.coerceIn(0, offlineIndexes.lastIndex)
                            val targetIdx = requestedIdx ?: savedIdx
                            val targetPageIndex = if (requestedIdx != null) {
                                requestedBookPageIndex?.coerceAtLeast(0) ?: 0
                            } else {
                                savedRecord?.pageIndex?.coerceAtLeast(0) ?: 0
                            }
                            val targetPageTotal = if (requestedIdx != null) {
                                requestedBookPageTotal?.coerceAtLeast(0) ?: 0
                            } else {
                                savedRecord?.pageTotal?.coerceAtLeast(0) ?: 0
                            }
                            requestedBookChapterIndex = null
                            requestedBookPageIndex = null
                            requestedBookPageTotal = null
                            _bookReaderState.value = BookReaderUiState(
                                bookId = bookId,
                                bookTitle = offlineTitle,
                                bookItem = OfflineContentManager.offlineBookItem(bookId) ?: detail,
                                isLoading = loadContent,
                                indexes = offlineIndexes,
                                currentIdx = targetIdx,
                                currentIndex = offlineIndexes.getOrNull(targetIdx),
                                initialPageIndex = targetPageIndex,
                                initialPageTotal = targetPageTotal
                            )
                            if (loadContent) {
                                loadBookChapterContent(targetIdx, cancelPrevious = false)
                            }
                        } else {
                            val fullTextUrl = detail?.fullTextUrl.orEmpty()
                            if (fullTextUrl.isNotBlank()) {
                            val pseudo = BookIndex(indexId = bookId, indexName = bookTitle, content = fullTextUrl)
                            val savedRecord = latestBookReadRecord(bookId)
                            val targetPageIndex = requestedBookPageIndex?.coerceAtLeast(0) ?: savedRecord?.pageIndex?.coerceAtLeast(0) ?: 0
                            val targetPageTotal = requestedBookPageTotal?.coerceAtLeast(0) ?: savedRecord?.pageTotal?.coerceAtLeast(0) ?: 0
                            requestedBookChapterIndex = null
                            requestedBookPageIndex = null
                            requestedBookPageTotal = null
                            _bookReaderState.value = BookReaderUiState(
                                bookId = bookId,
                                bookTitle = bookTitle,
                                bookItem = detail,
                                isLoading = loadContent,
                                indexes = listOf(pseudo),
                                currentIdx = 0,
                                currentIndex = pseudo,
                                initialPageIndex = targetPageIndex,
                                initialPageTotal = targetPageTotal
                            )
                            if (loadContent) {
                                loadBookChapterContent(0, cancelPrevious = false)
                            }
                            } else {
                                _bookReaderState.value = BookReaderUiState(
                                    bookId = bookId,
                                    bookTitle = bookTitle,
                                    isLoading = false,
                                    error = "暂无目录"
                                )
                            }
                        }
                    } else {
                        val savedRecord = latestBookReadRecord(bookId)
                        val savedIdx = savedRecord
                            ?.chapterIndex
                            ?.coerceIn(0, (indexes.size - 1).coerceAtLeast(0))
                            ?: 0
                        val requestedIdx = requestedBookChapterIndex?.coerceIn(0, indexes.lastIndex)
                        val targetIdx = requestedIdx ?: savedIdx
                        val targetPageIndex = if (requestedIdx != null) {
                            requestedBookPageIndex?.coerceAtLeast(0) ?: 0
                        } else {
                            savedRecord?.pageIndex?.coerceAtLeast(0) ?: 0
                        }
                        val targetPageTotal = if (requestedIdx != null) {
                            requestedBookPageTotal?.coerceAtLeast(0) ?: 0
                        } else {
                            savedRecord?.pageTotal?.coerceAtLeast(0) ?: 0
                        }
                        requestedBookChapterIndex = null
                        requestedBookPageIndex = null
                        requestedBookPageTotal = null
                        val beforeCatalogRefresh = _bookReaderState.value
                        val targetChapter = indexes.getOrNull(targetIdx)
                        val keepLoadedChapter = beforeCatalogRefresh.currentIndex?.indexId?.isNotBlank() == true &&
                            beforeCatalogRefresh.currentIndex?.indexId == targetChapter?.indexId
                        _bookReaderState.value = BookReaderUiState(
                            bookId = bookId,
                            bookTitle = bookTitle,
                            bookItem = detail,
                            isLoading = loadContent && (!keepLoadedChapter || beforeCatalogRefresh.content == null),
                            indexes = indexes,
                            currentIdx = targetIdx,
                            currentIndex = targetChapter,
                            content = beforeCatalogRefresh.content.takeIf { keepLoadedChapter },
                            adjacentContents = trimBookChapterContents(beforeCatalogRefresh.adjacentContents, targetIdx),
                            loadingChapterIndexes = beforeCatalogRefresh.loadingChapterIndexes,
                            chapterLoadErrors = beforeCatalogRefresh.chapterLoadErrors,
                            initialPageIndex = targetPageIndex,
                            initialPageTotal = targetPageTotal
                        )
                        if (loadContent && (!keepLoadedChapter || beforeCatalogRefresh.content == null)) {
                            loadBookChapterContent(targetIdx, cancelPrevious = false)
                        }
                    }
                },
                onFailure = { e ->
                    val cachedReader = _bookReaderState.value
                    if (cachedReader.bookId == bookId && cachedReader.indexes.isNotEmpty()) {
                        _bookReaderState.value = cachedReader.copy(
                            isLoading = loadContent && cachedReader.content == null,
                            error = null
                        )
                        return@fold
                    }
                    val offlineIndexes = OfflineContentManager.offlineBookIndexes(bookId)
                    if (offlineIndexes.isNotEmpty()) {
                        val offlineTitle = OfflineContentManager.offlineBookItem(bookId)?.bookName?.takeIf { it.isNotBlank() } ?: bookTitle
                        val savedRecord = latestBookReadRecord(bookId)
                        val savedIdx = savedRecord?.chapterIndex?.coerceIn(0, offlineIndexes.lastIndex) ?: 0
                        val requestedIdx = requestedBookChapterIndex?.coerceIn(0, offlineIndexes.lastIndex)
                        val targetIdx = requestedIdx ?: savedIdx
                        val targetPageIndex = if (requestedIdx != null) {
                            requestedBookPageIndex?.coerceAtLeast(0) ?: 0
                        } else {
                            savedRecord?.pageIndex?.coerceAtLeast(0) ?: 0
                        }
                        val targetPageTotal = if (requestedIdx != null) {
                            requestedBookPageTotal?.coerceAtLeast(0) ?: 0
                        } else {
                            savedRecord?.pageTotal?.coerceAtLeast(0) ?: 0
                        }
                        requestedBookChapterIndex = null
                        requestedBookPageIndex = null
                        requestedBookPageTotal = null
                        _bookReaderState.value = BookReaderUiState(
                            bookId = bookId,
                            bookTitle = offlineTitle,
                            bookItem = OfflineContentManager.offlineBookItem(bookId) ?: detail,
                            isLoading = loadContent,
                            indexes = offlineIndexes,
                            currentIdx = targetIdx,
                            currentIndex = offlineIndexes.getOrNull(targetIdx),
                            initialPageIndex = targetPageIndex,
                            initialPageTotal = targetPageTotal
                        )
                        if (loadContent) {
                            loadBookChapterContent(targetIdx, cancelPrevious = false)
                        }
                    } else {
                        _bookReaderState.value = BookReaderUiState(
                            bookId = bookId,
                            bookTitle = bookTitle,
                            isLoading = false,
                            error = e.message ?: detailResult?.exceptionOrNull()?.message ?: "小说目录加载失败"
                        )
                    }
                }
            )
            if (loadContent) {
                detailDeferred.await().getOrNull()?.let { freshDetail ->
                    val latest = _bookReaderState.value
                    if (latest.bookId != bookId) return@let
                    val mergedDetail = if (freshDetail.displayCoverUrl.isNullOrBlank() && fallbackCover != null) {
                        freshDetail.copy(coverImgUrl = fallbackCover)
                    } else {
                        freshDetail
                    }
                    updateBookProfileCover(bookId, mergedDetail.displayCoverUrl ?: fallbackCover)
                    launch(Dispatchers.IO) { novelReaderEngine.storeBook(mergedDetail) }
                    _bookReaderState.value = latest.copy(
                        bookTitle = mergedDetail.bookName.takeIf { it.isNotBlank() } ?: latest.bookTitle,
                        bookItem = mergedDetail
                    )
                }
            }
        }
    }

    fun selectBookChapter(index: Int, initialPageIndex: Int = 0) {
        val safePageIndex = initialPageIndex.coerceAtLeast(0)
        requestedBookChapterIndex = index
        requestedBookPageIndex = safePageIndex
        requestedBookPageTotal = null
        loadBookChapterContent(index, initialPageIndex = safePageIndex)
    }

    private fun latestBookReadRecord(bookId: String): BookReadRecord? {
        val normalizedBookId = bookId.trim()
        if (normalizedBookId.isBlank()) return null
        val cloudRecord = _profileState.value.bookReadHistory.firstOrNull { it.bookId == normalizedBookId }
        val localRecord = LocalBookLibraryStore.readHistory().firstOrNull { it.bookId == normalizedBookId }
        return listOfNotNull(cloudRecord, localRecord).maxByOrNull { it.updatedAt }
    }

    private fun currentBookItem(bookId: String = _bookReaderState.value.bookId): BookItem? {
        val readerBook = _bookReaderState.value.bookItem?.takeIf { it.bookId == bookId }
        if (readerBook != null && !readerBook.displayCoverUrl.isNullOrBlank()) return readerBook
        val listBook = _bookListState.value.items.firstOrNull { it.bookId == bookId }
            ?: _searchState.value.bookItems.firstOrNull { it.bookId == bookId }
            ?: _profileState.value.bookFavorites.firstOrNull { it.bookId == bookId }
            ?: OfflineContentManager.offlineBookItem(bookId)
        val homeBook = _homeState.value.columns
            .asSequence()
            .flatMap { it.bookData.orEmpty().asSequence() }
            .firstOrNull { it.bookId == bookId }
        return when {
            listBook != null && !listBook.displayCoverUrl.isNullOrBlank() -> listBook
            homeBook != null && !homeBook.displayCoverUrl.isNullOrBlank() -> homeBook
            else -> listBook ?: homeBook
        }
    }

    private fun updateDramaProfileCover(dramaId: String, coverUrl: String?) {
        val cover = coverUrl?.takeIf { it.isNotBlank() } ?: return
        if (dramaId.isBlank()) return
        val state = _profileState.value
        _profileState.value = state.copy(
            favorites = state.favorites.map { item ->
                if (item.dramaId == dramaId && item.displayCoverUrl.isNullOrBlank()) item.copy(coverImgUrl = cover) else item
            },
            playbackRecords = state.playbackRecords.map { record ->
                if (record.dramaId == dramaId && record.coverImgUrl.isNullOrBlank()) record.copy(coverImgUrl = cover) else record
            },
            comicReadHistory = state.comicReadHistory.map { record ->
                if (record.comicId == dramaId && record.coverImgUrl.isNullOrBlank()) record.copy(coverImgUrl = cover) else record
            }
        )
    }

    private fun updateBookProfileCover(bookId: String, coverUrl: String?) {
        val cover = coverUrl?.takeIf { it.isNotBlank() } ?: return
        if (bookId.isBlank()) return
        val state = _profileState.value
        _profileState.value = state.copy(
            bookFavorites = state.bookFavorites.map { book ->
                if (book.bookId == bookId && book.displayCoverUrl.isNullOrBlank()) book.copy(coverImgUrl = cover) else book
            },
            bookReadHistory = state.bookReadHistory.map { record ->
                if (record.bookId == bookId && record.coverImgUrl.isNullOrBlank()) record.copy(coverImgUrl = cover) else record
            }
        )
    }

    fun loadBookCloudState(bookId: String = _bookReaderState.value.bookId) {
        if (bookId.isBlank()) return
        viewModelScope.launch {
            val socialDeferred = async(Dispatchers.IO) { repository.getBookSocial(bookId) }
            val favoriteDeferred = if (CloudAccountStore.isLoggedIn()) {
                async(Dispatchers.IO) { repository.checkBookFavorite(bookId) }
            } else null
            socialDeferred.await().onSuccess { social -> _bookSocialState.value = social }
            if (CloudAccountStore.isLoggedIn()) {
                favoriteDeferred?.await()?.onSuccess { favorite ->
                    val next = _cloudFavoriteBookIds.value.toMutableSet()
                    if (favorite) next.add(bookId) else next.remove(bookId)
                    _cloudFavoriteBookIds.value = next
                }
            }
        }
    }

    fun toggleBookFavorite(book: BookItem? = currentBookItem()) {
        val state = _bookReaderState.value
        val bookId = book?.bookId?.takeIf { it.isNotBlank() } ?: state.bookId
        if (bookId.isBlank()) { showGlobalMessage("当前小说暂不能收藏"); return }
        val targetBook = book ?: BookItem(bookId = bookId, bookName = state.bookTitle)
        val target = bookId !in _cloudFavoriteBookIds.value
        if (!CloudAccountStore.isLoggedIn() || !currentVipActive()) {
            LocalBookLibraryStore.setFavorite(targetBook, target)
            if (target) unmarkCloudLibraryDeleted(CloudLibraryDeleteStore.BOOK_FAVORITE, bookId)
            else markCloudLibraryDeleted(CloudLibraryDeleteStore.BOOK_FAVORITE, bookId)
            applyLocalLibraryState(message = if (target) "本地收藏成功" else "已取消本地收藏")
            showGlobalMessage(if (target) "本地收藏成功" else "已取消本地收藏")
            return
        }
        viewModelScope.launch {
            repository.toggleBookFavorite(targetBook, favorite = target).fold(
                onSuccess = { result ->
                    val next = _cloudFavoriteBookIds.value.toMutableSet()
                    if (result.favorite) { next.add(bookId); unmarkCloudLibraryDeleted(CloudLibraryDeleteStore.BOOK_FAVORITE, bookId) } else { next.remove(bookId); markCloudLibraryDeleted(CloudLibraryDeleteStore.BOOK_FAVORITE, bookId) }
                    _cloudFavoriteBookIds.value = next
                    val msg = if (result.favorite) "云端收藏成功" else "已取消云端收藏"
                    showGlobalMessage(msg)
                    refreshProfileCloudData(silent = true)
                },
                onFailure = { e -> showGlobalMessage(e.message ?: "小说收藏操作失败") }
            )
        }
    }

    fun likeBook(bookId: String = _bookReaderState.value.bookId) {
        if (bookId.isBlank()) return
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后再点赞小说"); return }
        viewModelScope.launch {
            repository.likeBook(bookId).fold(
                onSuccess = { social -> _bookSocialState.value = social },
                onFailure = { e -> showGlobalMessage(e.message ?: "小说点赞失败") }
            )
        }
    }

    fun tipBook(bookId: String = _bookReaderState.value.bookId, amount: Int = 1) {
        val coinAmount = amount.coerceIn(1, 999)
        if (bookId.isBlank()) return
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后再给小说投币"); return }
        viewModelScope.launch {
            repository.tipBook(bookId, coinAmount).fold(
                onSuccess = { social ->
                    _bookSocialState.value = social
                    refreshCoinWallet(silent = true)
                    showGlobalMessage("投币成功，已投${coinAmount}喵币")
                },
                onFailure = { e -> showGlobalMessage(e.message ?: "投币失败，喵币可能不足") }
            )
        }
    }


    fun prepareBookReaderFromLastHistory(bookId: String) {
        val bid = bookId.trim()
        if (bid.isBlank()) return
        val record = _profileState.value.bookReadHistory.firstOrNull { it.bookId == bid }
            ?: LocalBookLibraryStore.readHistory().firstOrNull { it.bookId == bid }
            ?: return
        prepareBookReaderFromHistory(record)
    }

    fun prepareBookReaderFromHistory(record: BookReadRecord) {
        requestedBookChapterIndex = record.chapterIndex.coerceAtLeast(0)
        requestedBookPageIndex = record.pageIndex.coerceAtLeast(0)
        requestedBookPageTotal = record.pageTotal.coerceAtLeast(0)
        if (_bookReaderState.value.bookId == record.bookId) {
            _bookReaderState.value = _bookReaderState.value.copy(
                currentIdx = record.chapterIndex.coerceAtLeast(0),
                initialPageIndex = record.pageIndex.coerceAtLeast(0),
                initialPageTotal = record.pageTotal.coerceAtLeast(0)
            )
        }
    }

    fun prepareComicReaderFromLastHistory(comicId: String) {
        val record = ComicHistoryStore.list().firstOrNull { it.comicId == comicId }
        if (record != null) {
            prepareComicReaderFromHistory(record)
        } else {
            selectComicChapter(0, 0)
        }
    }

    fun prepareComicReaderFromHistory(record: ComicReadRecord) {
        requestedComicChapterIndex = record.chapterIndex.coerceAtLeast(0)
        requestedComicPageIndex = record.pageIndex.coerceAtLeast(0)
        requestedComicChapterSeriesId = record.seriesId.takeIf { it.isNotBlank() }
        if (_comicDetailState.value.detail?.dramaId == record.comicId) {
            val state = _comicDetailState.value
            val targetIndex = state.seriesList.resolveComicChapterIndex(
                requestedSeriesId = record.seriesId.takeIf { it.isNotBlank() },
                requestedChapter = null,
                fallbackIndex = record.chapterIndex.coerceAtLeast(0)
            )
            _comicDetailState.value = state.copy(
                currentIndex = targetIndex,
                initialPageIndex = record.pageIndex.coerceAtLeast(0)
            )
        }
    }

    fun syncBookReadProgress(
        chapterIndex: Int? = null,
        pageIndex: Int = 0,
        pageTotal: Int = 0,
        progressPercent: Int? = null,
        silent: Boolean = false
    ) {
        val state = _bookReaderState.value
        if (state.bookId.isBlank() || state.indexes.isEmpty()) return
        val targetIdx = (chapterIndex ?: state.currentIdx).coerceIn(0, state.indexes.lastIndex)
        val chapter = state.indexes.getOrNull(targetIdx) ?: state.currentIndex ?: return
        val safePageTotal = pageTotal.coerceAtLeast(0)
        val safePageIndex = if (safePageTotal > 0) pageIndex.coerceIn(0, safePageTotal - 1) else pageIndex.coerceAtLeast(0)
        // 进度保存不能回写阅读器的“初始定位”或 currentIdx。
        // 否则滚动时每 600ms 都会重建 LazyListState；跨章节时还会把旧 content 映射到新章节。
        // 真正的章节切换只允许由 selectBookChapter/loadBookChapterContent 驱动。
        if (!CloudAccountStore.isLoggedIn() || !currentVipActive()) {
            val records = LocalBookLibraryStore.upsertReadProgress(
                book = currentBookItem(state.bookId),
                bookId = state.bookId,
                bookName = state.bookTitle,
                coverImgUrl = currentBookItem(state.bookId)?.displayCoverUrl,
                chapter = chapter,
                chapterIndex = targetIdx,
                chapterTotal = state.indexes.size,
                pageIndex = safePageIndex,
                pageTotal = safePageTotal
            )
            _profileState.value = _profileState.value.copy(
                bookReadHistory = records,
                bookReadHistoryTotal = records.size.toLong(),
                libraryStorageMode = "local",
                libraryStorageStatusText = "本地记录（未开通 VIP 或 VIP 已到期，已停止云端同步）",
                cloudLibrarySyncActive = false
            )
            if (!silent) showGlobalMessage("小说阅读进度已保存到本地")
            return
        }
        viewModelScope.launch {
            repository.saveBookReadProgress(
                book = currentBookItem(state.bookId),
                bookId = state.bookId,
                bookName = state.bookTitle,
                coverImgUrl = currentBookItem(state.bookId)?.displayCoverUrl,
                indexId = chapter.indexId,
                indexName = chapter.displayTitle,
                chapterIndex = targetIdx,
                chapterTotal = state.indexes.size,
                pageIndex = safePageIndex,
                pageTotal = safePageTotal,
                progressPercent = progressPercent
            ).fold(
                onSuccess = { record ->
                    val targetBookId = record.bookId.ifBlank { state.bookId }
                    unmarkCloudLibraryDeleted(CloudLibraryDeleteStore.BOOK_READ, targetBookId)
                    val nextRecord = record.copy(
                        bookId = targetBookId,
                        bookName = record.bookName.ifBlank { state.bookTitle },
                        name = record.name.ifBlank { state.bookTitle },
                        indexId = record.indexId.ifBlank { chapter.indexId },
                        indexName = record.indexName.ifBlank { chapter.displayTitle },
                        chapterIndex = record.chapterIndex.coerceAtLeast(0),
                        chapterTotal = if (record.chapterTotal > 0) record.chapterTotal else state.indexes.size,
                        pageIndex = record.pageIndex.coerceAtLeast(0),
                        pageTotal = record.pageTotal.coerceAtLeast(0),
                        progressPercent = record.progressPercent.coerceIn(0, 100)
                    )
                    val profile = _profileState.value
                    val merged = buildList {
                        add(nextRecord)
                        addAll(profile.bookReadHistory.filterNot { it.bookId == targetBookId })
                    }
                    _profileState.value = profile.copy(
                        bookReadHistory = merged,
                        bookReadHistoryTotal = profile.bookReadHistoryTotal.coerceAtLeast(merged.size.toLong())
                    )
                    if (!silent) showGlobalMessage("小说阅读进度已同步")
                },
                onFailure = { e -> if (!silent) showGlobalMessage(e.message ?: "小说阅读进度同步失败") }
            )
        }
    }

    private fun loadBookChapterContent(
        index: Int,
        cancelPrevious: Boolean = true,
        initialPageIndex: Int? = null
    ) {
        val state = _bookReaderState.value
        val chapter = state.indexes.getOrNull(index) ?: return
        val generation = bookReaderGeneration
        val bookId = state.bookId
        val preloadedContent = state.adjacentContents[index] ?: novelReaderEngine.peek(state.bookId, chapter, index)
        val nextInitialPageIndex = initialPageIndex?.coerceAtLeast(0)
            ?: if (state.currentIdx == index) state.initialPageIndex.coerceAtLeast(0) else 0
        val nextInitialPageTotal = if (state.currentIdx == index && initialPageIndex == null) {
            state.initialPageTotal.coerceAtLeast(0)
        } else {
            0
        }
        if (cancelPrevious) bookReaderJob?.cancel()

        // 先同步切换阅读状态，再异步加载正文。
        // 这样从目录点击某一章进入滑动阅读时，不会先显示旧章节/全屏 loading 再跳到目标章。
        _bookReaderState.value = state.copy(
            isLoading = preloadedContent == null,
            error = null,
            currentIdx = index,
            currentIndex = chapter,
            content = preloadedContent,
            adjacentContents = trimBookChapterContents(state.adjacentContents, index),
            loadingChapterIndexes = if (preloadedContent == null) state.loadingChapterIndexes + index else state.loadingChapterIndexes - index,
            chapterLoadErrors = state.chapterLoadErrors - index,
            initialPageIndex = nextInitialPageIndex,
            initialPageTotal = nextInitialPageTotal
        )

        bookReaderJob = viewModelScope.launch {
            try {
                val loaded = preloadedContent
                    ?: novelReaderEngine.loadChapter(bookId, chapter, index).getOrElse { throw it }
                if (!isBookReaderRequestCurrent(generation, bookId)) return@launch

                val latest = _bookReaderState.value
                if (latest.currentIdx != index) return@launch
                _bookReaderState.value = latest.copy(
                    isLoading = false,
                    error = null,
                    currentIndex = chapter,
                    content = loaded,
                    adjacentContents = trimBookChapterContents(latest.adjacentContents + (index to loaded), index),
                    loadingChapterIndexes = latest.loadingChapterIndexes - index,
                    chapterLoadErrors = latest.chapterLoadErrors - index,
                    initialPageIndex = nextInitialPageIndex,
                    initialPageTotal = nextInitialPageTotal
                )
                // 阅读记录只在小说阅读器实际显示正文后由 onSyncProgress 同步，详情页加载目录/正文不产生历史。
                prefetchBookChapterAround(index)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (!isBookReaderRequestCurrent(generation, bookId)) return@launch
                val latest = _bookReaderState.value
                if (latest.currentIdx != index) return@launch
                val gateRequired = handleResourcePasswordRequired(e)
            val message = if (gateRequired) "请验证资源访问密码" else e.message?.takeIf { it.isNotBlank() } ?: "章节内容加载失败"
                _bookReaderState.value = latest.copy(
                    isLoading = false,
                    error = message,
                    loadingChapterIndexes = latest.loadingChapterIndexes - index,
                    chapterLoadErrors = latest.chapterLoadErrors + (index to message)
                )
            } finally {
                if (isBookReaderRequestCurrent(generation, bookId)) {
                    val latest = _bookReaderState.value
                    if (index in latest.loadingChapterIndexes) {
                        _bookReaderState.value = latest.copy(loadingChapterIndexes = latest.loadingChapterIndexes - index)
                    }
                }
            }
        }
        // Start the reading window as soon as the selected chapter request has been queued. The
        // selected chapter remains first in the HTTP queue, while its two neighbours on each side
        // are fetched in parallel instead of waiting for the selected chapter to finish.
        prefetchBookChapterAround(index)
    }

    fun ensureBookChapterLoaded(index: Int) {
        requestBookChapter(index, forceRetry = false)
    }

    fun retryBookChapter(index: Int) {
        requestBookChapter(index, forceRetry = true)
    }

    private fun requestBookChapter(index: Int, forceRetry: Boolean) {
        val state = _bookReaderState.value
        val bookId = state.bookId
        val chapter = state.indexes.getOrNull(index) ?: return
        if (bookId.isBlank()) return
        val generation = bookReaderGeneration
        val cacheKey = bookChapterCacheKey(bookId, chapter, index)
        if (state.currentIdx == index && state.content != null) return
        if (state.adjacentContents.containsKey(index)) return
        novelReaderEngine.peek(bookId, chapter, index)?.let { memoryContent ->
            // Engine 内存命中也必须发布回 UI 状态。旧代码直接 return，导致正文实际已缓存，
            // 但分页层看不到它，只能继续显示“章节内容加载中”占位页。
            val isCurrentChapter = state.currentIdx == index
            _bookReaderState.value = state.copy(
                isLoading = if (isCurrentChapter) false else state.isLoading,
                error = if (isCurrentChapter) null else state.error,
                currentIndex = if (isCurrentChapter) chapter else state.currentIndex,
                content = if (isCurrentChapter) memoryContent else state.content,
                adjacentContents = trimBookChapterContents(
                    state.adjacentContents + (index to memoryContent),
                    state.currentIdx
                ),
                loadingChapterIndexes = state.loadingChapterIndexes - index,
                chapterLoadErrors = state.chapterLoadErrors - index
            )
            return
        }
        if (!forceRetry && state.chapterLoadErrors.containsKey(index)) return
        if (bookChapterLoadJobs[cacheKey]?.isActive == true) {
            if (!forceRetry) return
            bookChapterLoadJobs.remove(cacheKey)?.cancel()
        }
        _bookReaderState.value = state.copy(
            isLoading = if (state.currentIdx == index && state.content == null) true else state.isLoading,
            error = if (state.currentIdx == index) null else state.error,
            loadingChapterIndexes = state.loadingChapterIndexes + index,
            chapterLoadErrors = state.chapterLoadErrors - index
        )
        lateinit var job: Job
        job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val chapterResult = novelReaderEngine.loadChapter(
                    bookId = bookId,
                    chapter = chapter,
                    index = index,
                    forceNetwork = forceRetry
                )
                val loaded = chapterResult.getOrNull()
                val lastError = chapterResult.exceptionOrNull()
                val content = loaded ?: throw (lastError ?: IllegalStateException("章节内容加载失败"))
                if (!isBookReaderRequestCurrent(generation, bookId)) return@launch
                val latest = _bookReaderState.value
                val isCurrentChapter = latest.currentIdx == index
                _bookReaderState.value = latest.copy(
                    isLoading = if (isCurrentChapter) false else latest.isLoading,
                    error = if (isCurrentChapter) null else latest.error,
                    currentIndex = if (isCurrentChapter) chapter else latest.currentIndex,
                    content = if (isCurrentChapter) content else latest.content,
                    adjacentContents = trimBookChapterContents(
                        latest.adjacentContents + (index to content),
                        latest.currentIdx
                    ),
                    loadingChapterIndexes = latest.loadingChapterIndexes - index,
                    chapterLoadErrors = latest.chapterLoadErrors - index
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (!isBookReaderRequestCurrent(generation, bookId)) return@launch
                val latest = _bookReaderState.value
                val isCurrentChapter = latest.currentIdx == index && latest.content == null
                val gateRequired = isCurrentChapter && handleResourcePasswordRequired(e)
            val message = if (gateRequired) "请验证资源访问密码" else e.message?.takeIf { it.isNotBlank() } ?: "章节内容加载失败"
                _bookReaderState.value = latest.copy(
                    isLoading = if (isCurrentChapter) false else latest.isLoading,
                    error = if (isCurrentChapter) message else latest.error,
                    loadingChapterIndexes = latest.loadingChapterIndexes - index,
                    chapterLoadErrors = latest.chapterLoadErrors + (index to message)
                )
            } finally {
                // A force retry may already have installed a newer job under the same key.
                // The old job must not remove that replacement when its cancellation completes.
                if (bookChapterLoadJobs[cacheKey] === job) {
                    bookChapterLoadJobs.remove(cacheKey)
                }
                if (isBookReaderRequestCurrent(generation, bookId)) {
                    val latest = _bookReaderState.value
                    if (index in latest.loadingChapterIndexes) {
                        _bookReaderState.value = latest.copy(loadingChapterIndexes = latest.loadingChapterIndexes - index)
                    }
                }
            }
        }
        bookChapterLoadJobs[cacheKey] = job
        job.start()
    }

    private fun prefetchBookChapterAround(centerIndex: Int) {
        listOf(centerIndex + 1, centerIndex - 1, centerIndex + 2, centerIndex - 2).forEach { index ->
            ensureBookChapterLoaded(index)
        }
    }

    private fun trimBookChapterContents(
        contents: Map<Int, BookIndexContent>,
        centerIndex: Int
    ): Map<Int, BookIndexContent> {
        val first = (centerIndex - 3).coerceAtLeast(0)
        val last = centerIndex + 3
        return contents.filterKeys { it in first..last }
    }

    private fun bookChapterCacheKey(bookId: String, chapter: BookIndex, index: Int): String {
        return "$bookId:${chapter.indexId.ifBlank { "chapter_${index + 1}" }}"
    }

    private fun isBookReaderRequestCurrent(generation: Long, bookId: String): Boolean {
        return generation == bookReaderGeneration && _bookReaderState.value.bookId == bookId
    }


    fun downloadBook(book: BookItem? = currentBookItem()) {
        val indexes = _bookReaderState.value.indexes
        downloadBookChapters(book, indexes.indices.toList())
    }

    fun downloadBookChapters(book: BookItem? = currentBookItem(), selectedChapterIndexes: List<Int>, coinTicketGranted: Boolean = false) {
        if (!_profileState.value.vipStatus.isVip && !coinTicketGranted) {
            showGlobalMessage("下载需要 VIP 或喵币")
            return
        }
        val state = _bookReaderState.value
        val bookId = book?.bookId?.takeIf { it.isNotBlank() } ?: state.bookId
        val bookTitle = book?.bookName?.takeIf { it.isNotBlank() } ?: state.bookTitle
        val indexes = state.indexes
        val selected = selectedChapterIndexes.distinct().sorted().filter { it in indexes.indices }
        if (bookId.isBlank()) { showGlobalMessage("当前小说暂不能下载"); return }
        if (indexes.isEmpty()) { showGlobalMessage("目录还没有加载完成"); return }
        if (selected.isEmpty()) { showGlobalMessage("请选择要下载的章节"); return }
        viewModelScope.launch {
            val selectedChapters = selected.map { it to indexes[it] }
            val verifiedLinks = repository.getVerifiedBookDownloadLinks(bookId, selectedChapters).getOrElse { e ->
                showGlobalMessage(e.message ?: "服务器下载验证失败")
                return@launch
            }
            showGlobalMessage("加入下载成功（小说）")
            var success = 0
            var failed = 0
            selected.forEach { index ->
                val rawChapter = indexes[index]
                val chapterKey = rawChapter.indexId.ifBlank { "index:$index" }
                val verified = verifiedLinks[chapterKey] ?: verifiedLinks["index:$index"]
                val verifiedContent = verified?.bookContentOrUrl.orEmpty()
                val chapter = if (verifiedContent.isNotBlank()) rawChapter.copy(content = verifiedContent) else rawChapter
                if (verified == null || verifiedContent.isBlank()) {
                    failed += 1
                    OfflineContentManager.markBookChapterFailed(
                        book, bookId, bookTitle, rawChapter, index, indexes.size, "服务器未下发该章节下载链接"
                    )
                    return@forEach
                }
                OfflineContentManager.markBookChapterDownloading(book, bookId, bookTitle, chapter, index, indexes.size)
                repository.getBookContent(chapter).fold(
                    onSuccess = { content ->
                        OfflineContentManager.saveBookChapter(book, bookId, bookTitle, chapter, index, indexes.size, content)
                        success += 1
                    },
                    onFailure = { e ->
                        failed += 1
                        OfflineContentManager.markBookChapterFailed(
                            book,
                            bookId,
                            bookTitle,
                            chapter,
                            index,
                            indexes.size,
                            e.message ?: "章节下载失败"
                        )
                    }
                )
            }
            if (failed > 0) showGlobalMessage("小说部分章节下载失败：$failed 章")
        }
    }

    fun downloadCurrentComic() {
        val series = _comicDetailState.value.seriesList
        downloadComicChapters(series.indices.toList())
    }

    fun downloadComicChapters(selectedChapterIndexes: List<Int>, coinTicketGranted: Boolean = false) {
        if (!_profileState.value.vipStatus.isVip && !coinTicketGranted) {
            showGlobalMessage("下载需要 VIP 或喵币")
            return
        }
        val state = _comicDetailState.value
        val detail = state.detail
        val series = state.seriesList
        val selected = selectedChapterIndexes.distinct().sorted().filter { it in series.indices }
        if (detail == null || detail.dramaId.isBlank()) { showGlobalMessage("当前漫画暂不能下载"); return }
        if (series.isEmpty()) { showGlobalMessage("目录还没有加载完成"); return }
        if (selected.isEmpty()) { showGlobalMessage("请选择要下载的话数"); return }
        viewModelScope.launch {
            val selectedChapters = selected.map { series[it] }
            val verifiedLinks = repository.getVerifiedComicDownloadLinks(detail.dramaId, selectedChapters).getOrElse { e ->
                showGlobalMessage(e.message ?: "服务器下载验证失败")
                return@launch
            }
            var queued = 0
            var chapterFailed = 0
            selected.forEach { index ->
                val chapter = series[index]
                val verified = verifiedLinks[chapter.dramaSeriesId]
                val images = verified?.images.orEmpty().filter { it.url.isNotBlank() }
                if (verified == null || images.isEmpty()) {
                    chapterFailed += 1
                    return@forEach
                }
                val seriesDetail = DramaSeriesDetail(
                    dramaSeriesId = chapter.dramaSeriesId,
                    name = verified.chapterTitle.ifBlank { chapter.name },
                    orderNum = chapter.orderNum,
                    dramaId = detail.dramaId,
                    dramaSeriesImgVos = images.mapIndexed { pageIndex, image ->
                        ComicImage(imgName = image.url, sort = image.sort.takeIf { it > 0 } ?: (pageIndex + 1))
                    }
                )
                comicSeriesDetailCache[chapter.dramaSeriesId] = seriesDetail
                val tasks = OfflineContentManager.createComicImageTasks(detail, chapter, seriesDetail, index, series.size)
                queued += OfflineContentManager.enqueueComicImageTasks(tasks)
            }
            showGlobalMessage(
                when {
                    queued > 0 && chapterFailed == 0 -> "加入下载成功（漫画）"
                    queued > 0 -> "加入下载成功（漫画），$chapterFailed 话无法下载"
                    else -> "未获取到可下载的漫画图片"
                }
            )
        }
    }


    fun loadPlaybackQueueForRecord(
        record: CloudPlaybackRecord,
        onReady: (List<TrackInfo>, Int, Long) -> Unit,
        onHydrated: (List<TrackInfo>, Int) -> Unit,
        onFallback: () -> Unit
    ) {
        val dramaId = record.dramaId.trim()
        val seriesId = record.seriesId.trim()
        if (dramaId.isBlank() || seriesId.isBlank()) {
            onFallback()
            return
        }
        viewModelScope.launch {
            // 在线时历史记录必须先恢复完整剧集目录，不能因为当前集能直连就退化成单集播放列表。
            if (NetworkAvailability.hasUsableNetwork()) {
                resolveCompleteDramaPlaybackQueue(
                    dramaId = dramaId,
                    currentSeriesId = seriesId,
                    fallbackDramaName = record.name,
                    fallbackCoverUrl = record.coverImgUrl
                )?.let { (tracks, currentIndex) ->
                    onReady(tracks, currentIndex, record.positionMs.coerceAtLeast(0L))
                    return@launch
                }
            }

            val episode = withContext(Dispatchers.IO) { seriesResourceEngine.load(seriesId).getOrNull() }
            val directUrl = episode?.playableUrl?.takeIf { it.isNotBlank() }
            if (directUrl == null) {
                onFallback()
                return@launch
            }
            onReady(
                listOf(
                    TrackInfo(
                        seriesId = seriesId,
                        title = record.seriesName.ifBlank { episode.name.ifBlank { "继续播放" } },
                        audioUrl = directUrl,
                        subtitleUrl = episode.subtitleFileUrl,
                        coverUrl = record.coverImgUrl,
                        dramaId = dramaId,
                        dramaName = record.name,
                        backupAudioUrl = episode.backupPlayableUrl
                    )
                ),
                0,
                record.positionMs.coerceAtLeast(0L)
            )

            // 只有离线/完整目录请求暂时失败时才会先用当前集恢复播放。
            // 网络可用后重试补齐目录；只替换 playlist，不重启当前音频，也不改变当前进度。
            viewModelScope.launch {
                if (!NetworkAvailability.hasUsableNetwork()) {
                    NetworkAvailability.availability.first { it }
                }
                repeat(3) { attempt ->
                    resolveCompleteDramaPlaybackQueue(
                        dramaId = dramaId,
                        currentSeriesId = seriesId,
                        fallbackDramaName = record.name,
                        fallbackCoverUrl = record.coverImgUrl
                    )?.let { (tracks, currentIndex) ->
                        onHydrated(tracks, currentIndex)
                        return@launch
                    }
                    if (attempt < 2) delay(1_500L)
                }
            }
        }
    }

    private suspend fun resolveCompleteDramaPlaybackQueue(
        dramaId: String,
        currentSeriesId: String,
        fallbackDramaName: String,
        fallbackCoverUrl: String?
    ): Pair<List<TrackInfo>, Int>? = coroutineScope {
        val detailDeferred = async(Dispatchers.IO) { dramaDetailResourceEngine.load(dramaId).getOrNull() }
        val firstPageDeferred = async(Dispatchers.IO) {
            repository.getDramaSeriesList(
                dramaId = dramaId,
                page = 1,
                pageSize = dramaSeriesPageSize
            ).getOrNull()
        }
        val detail = detailDeferred.await()
        val firstPage = firstPageDeferred.await()
        var onlineSeries = mergeSeries(firstPage?.rows.orEmpty())
        var declaredTotal = maxOf(
            detail?.dramaSeriesTotal ?: 0,
            firstPage?.total?.toInt()?.coerceAtLeast(0) ?: 0,
            onlineSeries.size
        )

        var page = 2
        while (onlineSeries.size < declaredTotal && page <= 100) {
            val nextPage = withContext(Dispatchers.IO) {
                repository.getDramaSeriesList(
                    dramaId = dramaId,
                    page = page,
                    pageSize = dramaSeriesPageSize
                ).getOrNull()
            } ?: break
            if (nextPage.rows.isEmpty()) break

            val beforeSize = onlineSeries.size
            onlineSeries = mergeSeries(onlineSeries + nextPage.rows)
            declaredTotal = maxOf(
                declaredTotal,
                nextPage.total.toInt().coerceAtLeast(0),
                onlineSeries.size
            )
            if (onlineSeries.size == beforeSize) break
            page += 1
        }

        val detailSeries = detail?.dramaSeriesList.orEmpty()
        // 以分页剧集接口的完整顺序为准，详情里的剧集只补字段，不能把历史当前集顶到目录首位。
        val seriesList = mergeSeries(onlineSeries + detailSeries)
        declaredTotal = maxOf(declaredTotal, detail?.dramaSeriesTotal ?: 0, seriesList.size)
        if (seriesList.isEmpty() || seriesList.size < declaredTotal) return@coroutineScope null

        val currentIndex = seriesList.indexOfFirst { it.dramaSeriesId == currentSeriesId }
        if (currentIndex < 0) return@coroutineScope null

        val tracks = seriesList.map { series ->
            val fallbackAudioUrl = series.playableUrl.orEmpty()
            val remoteAudioUrl = series.dramaSeriesId
                .takeIf { it.isNotBlank() }
                ?.let { "remote://series/$it" }
                ?: fallbackAudioUrl
            TrackInfo(
                seriesId = series.dramaSeriesId,
                title = series.name.ifBlank { if (series.orderNum > 0) "第${series.orderNum}集" else "当前剧集" },
                audioUrl = remoteAudioUrl,
                subtitleUrl = series.subtitleFileUrl,
                coverUrl = detail?.displayCoverUrl?.takeIf { it.isNotBlank() } ?: fallbackCoverUrl,
                dramaId = detail?.dramaId?.takeIf { it.isNotBlank() } ?: dramaId,
                dramaName = detail?.name?.takeIf { it.isNotBlank() } ?: fallbackDramaName,
                backupAudioUrl = fallbackAudioUrl
            )
        }
        tracks to currentIndex
    }

    fun loadDramaDetail(dramaId: String, force: Boolean = false) {
        val normalizedDramaId = dramaId.trim()
        if (normalizedDramaId.isBlank()) {
            _detailState.value = DramaDetailUiState(dramaId = normalizedDramaId, isLoading = false, error = "剧目 ID 无效")
            return
        }

        val current = _detailState.value
        if (!force && current.dramaId == normalizedDramaId && current.isLoading && dramaDetailJob?.isActive == true) return
        if (current.dramaId == normalizedDramaId && current.detail != null && !force) return
        if (current.dramaId.isNotBlank() && current.detail != null) {
            dramaDetailSnapshots.putBounded(current.dramaId, current.copy(isLoading = false))
        }
        if (!force) {
            dramaDetailSnapshots[normalizedDramaId]?.let { cached ->
                currentSeriesDramaId = normalizedDramaId
                _detailState.value = cached.copy(isLoading = false, error = null)
                return
            }
        }

        currentSeriesDramaId = normalizedDramaId
        dramaDetailJob?.cancel()
        dramaDetailAuxJob?.cancel()
        seriesListJob?.cancel()
        _detailState.value = DramaDetailUiState(dramaId = normalizedDramaId, isLoading = true)
        dramaDetailJob = viewModelScope.launch {
            try {
                val request = async(Dispatchers.IO) { dramaDetailResourceEngine.load(normalizedDramaId) }
                val result = request.await()
                if (currentSeriesDramaId != normalizedDramaId) return@launch
                result.fold(
                    onSuccess = { detail ->
                        if (currentSeriesDramaId != normalizedDramaId) return@fold
                        val fallbackSeries = mergeSeries(detail.dramaSeriesList.orEmpty())
                        val fallbackTotal = maxOf(detail.dramaSeriesTotal, fallbackSeries.size)
                        val needSeriesRefresh = fallbackSeries.isEmpty() || fallbackSeries.size < fallbackTotal
                        _detailState.value = DramaDetailUiState(
                            dramaId = normalizedDramaId,
                            isLoading = false,
                            detail = detail,
                            seriesList = fallbackSeries,
                            seriesTotal = fallbackTotal,
                            canLoadMoreSeries = needSeriesRefresh
                        )
                        dramaDetailAuxJob = viewModelScope.launch dramaAux@{
                            if (currentSeriesDramaId != normalizedDramaId || _detailState.value.detail?.dramaId != normalizedDramaId) return@dramaAux
                            checkCloudFavorite(normalizedDramaId)
                            loadDramaComments(normalizedDramaId)
                            loadDramaSocial(normalizedDramaId)
                        }
                    },
                    onFailure = { error ->
                        if (currentSeriesDramaId != normalizedDramaId) return@fold
                        if (_detailState.value.detail?.dramaId == normalizedDramaId) {
                            _detailState.value = _detailState.value.copy(isLoading = false)
                            return@fold
                        }
                        _detailState.value = if (handleResourcePasswordRequired(error)) {
                            DramaDetailUiState(dramaId = normalizedDramaId, isLoading = false, error = "请输入资源访问密码后继续加载")
                        } else {
                            DramaDetailUiState(
                                dramaId = normalizedDramaId,
                                isLoading = false,
                                error = error.message?.takeIf { it.isNotBlank() } ?: "剧目详情加载失败"
                            )
                        }
                    }
                )
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                if (currentSeriesDramaId != normalizedDramaId) return@launch
                _detailState.value = if (handleResourcePasswordRequired(error)) {
                    DramaDetailUiState(dramaId = normalizedDramaId, isLoading = false, error = "请输入资源访问密码后继续加载")
                } else {
                    DramaDetailUiState(
                        dramaId = normalizedDramaId,
                        isLoading = false,
                        error = error.message?.takeIf { it.isNotBlank() } ?: "剧目详情加载失败"
                    )
                }
            }
        }
    }

    fun refreshDramaDetailResources(dramaId: String) {
        val normalizedDramaId = dramaId.trim()
        val current = _detailState.value
        if (normalizedDramaId.isBlank() || current.dramaId != normalizedDramaId || current.detail == null) {
            loadDramaDetail(normalizedDramaId, force = true)
            return
        }
        if (current.isRefreshing || dramaRefreshJob?.isActive == true) return

        dramaDetailAuxJob?.cancel()
        seriesListJob?.cancel()
        dramaRefreshJob = viewModelScope.launch {
            _detailState.value = _detailState.value.copy(
                isRefreshing = true,
                isSeriesRefreshing = true,
                commentsLoading = true,
                seriesListError = null
            )
            try {
                val detailDeferred = async(Dispatchers.IO) { dramaDetailResourceEngine.load(normalizedDramaId) }
                val seriesDeferred = async(Dispatchers.IO) {
                    repository.getDramaSeriesList(normalizedDramaId, page = 1, pageSize = dramaSeriesPageSize)
                }
                val commentsDeferred = async(Dispatchers.IO) { repository.getDramaComments(normalizedDramaId) }
                val socialDeferred = async(Dispatchers.IO) { repository.getDramaSocial(normalizedDramaId) }

                val detailResult = detailDeferred.await()
                val seriesResult = seriesDeferred.await()
                val commentsResult = commentsDeferred.await()
                val socialResult = socialDeferred.await()
                if (currentSeriesDramaId != normalizedDramaId || _detailState.value.dramaId != normalizedDramaId) return@launch

                var latest = _detailState.value
                val freshDetail = detailResult.getOrNull()
                if (freshDetail != null) {
                    latest = latest.copy(detail = freshDetail, error = null)
                }

                seriesResult.onSuccess { data ->
                    val seed = freshDetail?.dramaSeriesList.orEmpty().ifEmpty { latest.detail?.dramaSeriesList.orEmpty() }
                    val merged = mergeSeries(seed + data.rows)
                    val upstreamTotal = data.total.toInt().coerceAtLeast(0)
                    val declaredTotal = freshDetail?.dramaSeriesTotal ?: latest.detail?.dramaSeriesTotal ?: 0
                    val total = maxOf(upstreamTotal, declaredTotal, merged.size)
                    latest = latest.copy(
                        seriesList = merged,
                        seriesTotal = total,
                        seriesPage = 1,
                        canLoadMoreSeries = data.rows.isNotEmpty() && merged.size < total,
                        seriesListError = null
                    )
                }

                commentsResult.onSuccess { page ->
                    AvatarPreloader.prefetch(page.rows.flatMap { comment ->
                        listOf(comment.avatarUrl) + comment.replies.map { it.avatarUrl }
                    })
                    latest = latest.copy(comments = page.rows, commentTotal = page.total)
                }

                socialResult.onSuccess { social -> latest = latest.copy(dramaSocial = social) }

                latest = latest.copy(
                    isLoading = false,
                    isRefreshing = false,
                    isSeriesRefreshing = false,
                    isSeriesLoadingMore = false,
                    commentsLoading = false
                )
                _detailState.value = latest
                dramaDetailSnapshots.putBounded(normalizedDramaId, latest)
                checkCloudFavorite(normalizedDramaId)
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                if (_detailState.value.dramaId == normalizedDramaId) {
                    _detailState.value = _detailState.value.copy(
                        isRefreshing = false,
                        isSeriesRefreshing = false,
                        isSeriesLoadingMore = false,
                        commentsLoading = false
                    )
                }
            } finally {
                if (_detailState.value.dramaId == normalizedDramaId && _detailState.value.isRefreshing) {
                    _detailState.value = _detailState.value.copy(
                        isRefreshing = false,
                        isSeriesRefreshing = false,
                        isSeriesLoadingMore = false,
                        commentsLoading = false
                    )
                }
            }
        }
    }

    fun refreshDramaSeriesList(dramaId: String) {
        loadDramaSeriesList(dramaId = dramaId, refresh = true)
    }

    fun loadMoreDramaSeriesList(dramaId: String) {
        loadDramaSeriesList(dramaId = dramaId, refresh = false)
    }

    private fun loadDramaSeriesList(dramaId: String, refresh: Boolean) {
        if (dramaId != currentSeriesDramaId) return
        val current = _detailState.value
        if (current.isLoading) return
        if (seriesListJob?.isActive == true) return
        if (!refresh && !current.canLoadMoreSeries) return
        if (!refresh && (current.isSeriesLoadingMore || current.isSeriesRefreshing)) return

        val page = if (refresh) 1 else current.seriesPage + 1
        val fallbackSeries = current.detail?.dramaSeriesList.orEmpty()

        seriesListJob = viewModelScope.launch {
            val before = _detailState.value
            _detailState.value = before.copy(
                isSeriesRefreshing = refresh,
                isSeriesLoadingMore = !refresh,
                seriesListError = null
            )

            repository.getDramaSeriesList(
                dramaId = dramaId,
                page = page,
                pageSize = dramaSeriesPageSize
            ).fold(
                onSuccess = { data ->
                    val latest = _detailState.value
                    val merged = if (refresh) {
                        mergeSeries(fallbackSeries + data.rows)
                    } else {
                        mergeSeries(latest.seriesList + data.rows)
                    }
                    val upstreamTotal = data.total.toInt().coerceAtLeast(0)
                    val declaredTotal = latest.detail?.dramaSeriesTotal ?: 0
                    val total = maxOf(upstreamTotal, declaredTotal, merged.size)
                    val hasMore = data.rows.isNotEmpty() && merged.size < total

                    _detailState.value = latest.copy(
                        seriesList = merged,
                        seriesTotal = total,
                        seriesPage = page,
                        isSeriesRefreshing = false,
                        isSeriesLoadingMore = false,
                        canLoadMoreSeries = hasMore,
                        seriesListError = null
                    )
                },
                onFailure = { e ->
                    val latest = _detailState.value
                    val fallbackMerged = if (latest.seriesList.isEmpty()) mergeSeries(fallbackSeries) else latest.seriesList
                    _detailState.value = latest.copy(
                        seriesList = fallbackMerged,
                        seriesTotal = maxOf(latest.seriesTotal, latest.detail?.dramaSeriesTotal ?: 0, fallbackMerged.size),
                        isSeriesRefreshing = false,
                        isSeriesLoadingMore = false,
                        canLoadMoreSeries = false,
                        seriesListError = if (fallbackMerged.isEmpty()) (e.message ?: "剧集列表加载失败") else null
                    )
                }
            )
        }
    }

    private fun mergeSeries(series: List<DramaSeries>): List<DramaSeries> {
        // 广播剧目录必须沿用接口返回顺序。旧版就是直接按 dramaDetail.dramaSeriesList 的顺序展示。
        // 不要按 orderNum / 文件名前缀重新排序，否则会把“000预告、001...”和“000. 序幕、001...”两套目录交叉混排。
        val result = LinkedHashMap<String, DramaSeries>()
        series.filter { it.dramaSeriesId.isNotBlank() }.forEach { item ->
            val old = result[item.dramaSeriesId]
            result[item.dramaSeriesId] = if (old == null) item else old.mergePlayableFields(item)
        }
        return result.values.toList()
    }

    private fun DramaSeries.mergePlayableFields(other: DramaSeries): DramaSeries {
        fun pick(current: String?, newer: String?): String? = current?.takeIf { it.isNotBlank() } ?: newer?.takeIf { it.isNotBlank() }
        return copy(
            url = pick(url, other.url),
            spareUrl = pick(spareUrl, other.spareUrl),
            m3u8 = pick(m3u8, other.m3u8),
            subtitleFileUrl = pick(subtitleFileUrl, other.subtitleFileUrl),
            resourceId = pick(resourceId, other.resourceId),
            originalName = pick(originalName, other.originalName),
            fileName = pick(fileName, other.fileName),
            coverImgUrl = pick(coverImgUrl, other.coverImgUrl),
            coverUrl = pick(coverUrl, other.coverUrl),
            cover = pick(cover, other.cover),
            imgUrl = pick(imgUrl, other.imgUrl),
            picUrl = pick(picUrl, other.picUrl),
            isAllowPlay = isAllowPlay || other.isAllowPlay,
            listenPermission = if (listenPermission == 0) other.listenPermission else listenPermission,
            isM3u8 = if (isM3u8 != 0) isM3u8 else other.isM3u8
        )
    }

    fun loadSeriesDetail(seriesId: String, onLoaded: ((DramaSeriesDetail?) -> Unit)? = null) {
        val cached = _detailState.value.seriesDetail[seriesId]
        if (cached != null) {
            onLoaded?.invoke(cached)
            return
        }
        viewModelScope.launch {
            try {
                val result = seriesResourceEngine.load(seriesId)
                result.fold(
                    onSuccess = { detail ->
                        val updated = _detailState.value.seriesDetail.toMutableMap()
                        updated[seriesId] = detail
                        _detailState.value = _detailState.value.copy(seriesDetail = updated)
                        onLoaded?.invoke(detail)
                    },
                    onFailure = { onLoaded?.invoke(null) }
                )
            } catch (_: Exception) {
                onLoaded?.invoke(null)
            }
        }
    }


    suspend fun getOrLoadSeriesDetailForPlayer(seriesId: String): DramaSeriesDetail? {
        return try {
            seriesResourceEngine.load(seriesId).getOrNull()?.also { detail ->
                val updated = _detailState.value.seriesDetail.toMutableMap()
                updated[seriesId] = detail
                _detailState.value = _detailState.value.copy(seriesDetail = updated)
            }
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            null
        }
    }

    fun getCurrentDramaSeriesForPlayer(seriesId: String): DramaSeries? {
        if (seriesId.isBlank()) return null
        val state = _detailState.value
        return state.seriesList.firstOrNull { it.dramaSeriesId == seriesId }
            ?: state.detail?.dramaSeriesList.orEmpty().firstOrNull { it.dramaSeriesId == seriesId }
    }

    suspend fun resolveRemoteDramaSubtitleForPlayer(track: TrackInfo): Result<String?> {
        val targetSeriesId = track.seriesId.trim()
            .removePrefix("remote://series/")
            .removePrefix("remote://")
        if (targetSeriesId.isBlank()) {
            return Result.failure(IllegalArgumentException("剧集 ID 为空"))
        }
        return try {
            seriesResourceEngine.load(targetSeriesId).fold(
                onSuccess = { detail ->
                    if (detail.dramaSeriesId.trim() != targetSeriesId) {
                        Result.failure(IllegalStateException("字幕剧集不匹配"))
                    } else {
                        // 只返回这次实时单集详情里的字幕；不读目录、不读旧 TrackInfo、不做任何客户端兜底。
                        Result.success(detail.subtitleFileUrl?.trim()?.takeIf { it.isNotBlank() })
                    }
                },
                onFailure = { error -> Result.failure(error) }
            )
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            Result.failure(error)
        }
    }

    suspend fun resolveRemoteDramaTrackForPlayer(track: TrackInfo): TrackInfo? {
        val normalizedSeriesId = track.seriesId.trim()
            .removePrefix("remote://series/")
            .removePrefix("remote://")
        val targetTrack = if (normalizedSeriesId.isNotBlank() && normalizedSeriesId != track.seriesId) {
            track.copy(seriesId = normalizedSeriesId)
        } else {
            track
        }
        val targetSeriesId = targetTrack.seriesId.trim()
        if (targetSeriesId.isBlank()) return null
        val requireLiveRefresh = targetTrack.audioUrl.equals("remote://refresh", ignoreCase = true)

        fun sameSeriesId(value: String?): Boolean {
            return value?.trim()?.takeIf { it.isNotBlank() } == targetSeriesId
        }

        fun directUrl(value: String?): String? {
            val v = value?.trim()?.takeIf { it.isNotBlank() } ?: return null
            if (v.equals("null", ignoreCase = true)) return null
            if (v.startsWith("remote://", ignoreCase = true)) return null
            return v
        }

        fun hasExpiringSignature(value: String): Boolean {
            val query = value.substringAfter('?', "").substringBefore('#').lowercase()
            if (query.isBlank()) return false
            return listOf(
                "expires=", "expire=", "expiry=", "exp=", "signature=", "sign=",
                "token=", "auth_key=", "x-amz-signature=", "x-amz-expires=",
                "x-oss-signature=", "x-oss-expires="
            ).any(query::contains)
        }

        fun exactSeriesFrom(list: List<DramaSeries>): DramaSeries? {
            return list.firstOrNull { sameSeriesId(it.dramaSeriesId) }
        }

        fun subtitleToSameSeriesMp3Url(value: String?): String? {
            val subtitleUrl = directUrl(value) ?: return null
            if (!subtitleUrl.contains("static.haiwangxing.top", ignoreCase = true)) return null
            val cleanUrl = subtitleUrl.substringBefore('?').substringBefore('#')
            val lower = cleanUrl.lowercase()
            val subtitleExt = when {
                lower.endsWith(".srt") -> ".srt"
                lower.endsWith(".vtt") -> ".vtt"
                lower.endsWith(".lrc") -> ".lrc"
                else -> return null
            }
            val audioUrl = cleanUrl.dropLast(subtitleExt.length) + ".mp3"
            return audioUrl.replace(
                Regex("^https?://static\\.haiwangxing\\.top", RegexOption.IGNORE_CASE),
                "https://live.nameixingqiu.com"
            )
        }

        fun derivedSameSeriesAudioUrl(series: DramaSeries?, detail: DramaSeriesDetail?): String? {
            return firstPlayableMediaUrl(
                subtitleToSameSeriesMp3Url(detail?.subtitleFileUrl),
                subtitleToSameSeriesMp3Url(series?.subtitleFileUrl)
            )
        }

        val isRemotePlaceholder = targetTrack.audioUrl.startsWith("remote://", ignoreCase = true)

        fun buildResolvedTrack(
            series: DramaSeries?,
            detail: DramaSeriesDetail?,
            allowListFallback: Boolean
        ): TrackInfo? {
            val exactSeries = series?.takeIf { sameSeriesId(it.dramaSeriesId) }
            val exactDetail = detail?.takeIf { sameSeriesId(it.dramaSeriesId) }
            val derivedAudioUrl = derivedSameSeriesAudioUrl(exactSeries, exactDetail)
            val audioUrl = firstPlayableMediaUrl(
                exactDetail?.playableUrl,
                // 部分上游数据 url 为空，但 subtitleFileUrl 是准确的：
                // static.haiwangxing.top/xxx.srt -> live.nameixingqiu.com/xxx.mp3
                derivedAudioUrl,
                if (allowListFallback) exactSeries?.playableUrl else null,
                if (allowListFallback) directUrl(targetTrack.backupAudioUrl) else null,
                if (!isRemotePlaceholder || allowListFallback) directUrl(targetTrack.audioUrl) else null
            ) ?: return null
            val backupUrl = firstPlayableMediaUrl(
                exactDetail?.backupPlayableUrl,
                if (allowListFallback) exactSeries?.backupPlayableUrl else null,
                if (allowListFallback) targetTrack.backupAudioUrl else null
            )?.takeIf { it != audioUrl }
            return targetTrack.copy(
                seriesId = targetSeriesId,
                title = exactDetail?.name?.takeIf { it.isNotBlank() }
                    ?: exactSeries?.name?.takeIf { it.isNotBlank() }
                    ?: targetTrack.title,
                audioUrl = audioUrl,
                subtitleUrl = exactDetail?.subtitleFileUrl ?: exactSeries?.subtitleFileUrl ?: targetTrack.subtitleUrl,
                coverUrl = exactSeries?.displayCoverUrl ?: exactDetail?.coverImgUrl ?: targetTrack.coverUrl,
                dramaId = exactDetail?.dramaId?.takeIf { it.isNotBlank() }
                    ?: exactSeries?.dramaId?.takeIf { it.isNotBlank() }
                    ?: targetTrack.dramaId,
                backupAudioUrl = backupUrl
            )
        }

        val currentSeries = getCurrentDramaSeriesForPlayer(targetSeriesId)
            ?.takeIf { series ->
                sameSeriesId(series.dramaSeriesId) && (
                    targetTrack.dramaId.isNullOrBlank() ||
                        series.dramaId.isNullOrBlank() ||
                        series.dramaId == targetTrack.dramaId
                    )
            }

        // 当前详情页刚取得的目录已经包含稳定直链时，直接开始缓冲，不再额外等待一次
        // 1~4 秒的单集详情请求。带过期签名的地址不走此路径，仍实时解析。
        if (!requireLiveRefresh) {
            buildResolvedTrack(currentSeries, null, allowListFallback = true)
                ?.takeIf { resolved -> !hasExpiringSignature(resolved.audioUrl) }
                ?.let { return it }
        }

        // 当前目录没有稳定直链，或地址包含时效签名时，实时请求单集详情。
        val loadedDetail = getOrLoadSeriesDetailForPlayer(targetSeriesId)
            ?.takeIf { sameSeriesId(it.dramaSeriesId) }
        buildResolvedTrack(currentSeries, loadedDetail, allowListFallback = false)?.let { return it }

        val dramaId = targetTrack.dramaId?.trim().orEmpty()
            .ifBlank { currentSeries?.dramaId?.trim().orEmpty() }
            .ifBlank { loadedDetail?.dramaId?.trim().orEmpty() }
        if (dramaId.isNotBlank()) {
            dramaDetailResourceEngine.load(dramaId).getOrNull()?.let { detail ->
                val detailSeries = detail.dramaSeriesList.orEmpty()
                val exactSeries = exactSeriesFrom(detailSeries)
                val resolved = buildResolvedTrack(exactSeries, loadedDetail, allowListFallback = true)
                    ?.takeIf { loadedDetail != null || !hasExpiringSignature(it.audioUrl) }
                if (resolved != null) {
                    val latest = _detailState.value
                    val shouldMergeIntoCurrent = latest.detail?.dramaId == dramaId ||
                        latest.detail == null ||
                        latest.seriesList.any { sameSeriesId(it.dramaSeriesId) }
                    if (shouldMergeIntoCurrent && detailSeries.isNotEmpty()) {
                        val merged = mergeSeries(latest.seriesList + detailSeries)
                        _detailState.value = latest.copy(
                            detail = latest.detail ?: detail,
                            seriesList = merged,
                            seriesTotal = maxOf(latest.seriesTotal, detail.dramaSeriesTotal, merged.size),
                            canLoadMoreSeries = false,
                            seriesListError = null
                        )
                    }
                    return resolved
                }
            }
        }

        return null
    }

    fun loadSeriesDetails(seriesIds: List<String>, onLoaded: (Map<String, DramaSeriesDetail>) -> Unit) {
        viewModelScope.launch {
            val current = _detailState.value.seriesDetail.toMutableMap()
            val loadedDetails = mutableMapOf<String, DramaSeriesDetail>()
            val distinctIds = seriesIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()

            // 下载和批量播放必须拿本次请求的实时地址，不能跳过网络复用旧的单集详情。
            // 限制为 6 路并发，既缩短总耗时，
            // 又避免一次选择大量剧集时把服务端和手机连接池瞬间打满。
            val semaphore = Semaphore(6)
            val loadedFromNetwork = distinctIds
                .map { seriesId ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            seriesId to runCatching { seriesResourceEngine.load(seriesId).getOrNull() }.getOrNull()
                        }
                    }
                }
                .mapNotNull { request ->
                    val (seriesId, detail) = request.await()
                    detail?.let { seriesId to it }
                }
            loadedFromNetwork.forEach { (seriesId, detail) ->
                current[seriesId] = detail
                loadedDetails[seriesId] = detail
            }

            _detailState.value = _detailState.value.copy(seriesDetail = current)
            onLoaded(loadedDetails)
        }
    }

    fun loadFullDramaSeriesDirectory(
        dramaId: String,
        seedSeries: List<DramaSeries>,
        declaredTotal: Int,
        onReady: (List<DramaSeries>) -> Unit
    ) {
        viewModelScope.launch {
            var merged = mergeSeries(seedSeries)
            var total = maxOf(declaredTotal, merged.size)
            var page = 1
            var keepLoading = true
            var stagnantPages = 0
            while (keepLoading && page <= 100) {
                val beforeSize = merged.size
                val result = repository.getDramaSeriesList(
                    dramaId = dramaId,
                    page = page,
                    pageSize = dramaSeriesPageSize
                )
                result.fold(
                    onSuccess = { data ->
                        merged = mergeSeries(merged + data.rows)
                        total = maxOf(total, data.total.toInt().coerceAtLeast(0), merged.size)
                        stagnantPages = if (merged.size == beforeSize) stagnantPages + 1 else 0
                        // seedSeries 往往已经包含第一页；第一页没有新增项时仍要继续请求第二页。
                        // 连续两页都没有任何新增项时才判定上游分页失效，避免无限请求同一页。
                        keepLoading = data.rows.isNotEmpty() && merged.size < total && stagnantPages < 2
                    },
                    onFailure = { keepLoading = false }
                )
                page += 1
            }
            onReady(merged)
        }
    }

    fun ensureFullDramaSeriesList(dramaId: String) {
        val current = _detailState.value
        if (current.detail?.dramaId != dramaId) return
        val seed = current.seriesList.ifEmpty { current.detail.dramaSeriesList.orEmpty() }
        val declaredTotal = maxOf(current.seriesTotal, current.detail.dramaSeriesTotal)
        if (seed.isNotEmpty() && declaredTotal > 0 && seed.size >= declaredTotal) return
        loadFullDramaSeriesDirectory(dramaId, seed, declaredTotal) { full ->
            val latest = _detailState.value
            if (latest.detail?.dramaId != dramaId || full.isEmpty()) return@loadFullDramaSeriesDirectory
            _detailState.value = latest.copy(
                seriesList = full,
                seriesTotal = maxOf(declaredTotal, full.size),
                canLoadMoreSeries = false,
                isSeriesLoadingMore = false,
                isSeriesRefreshing = false,
                seriesListError = null
            )
        }
    }

    fun loadVerifiedSeriesDownloadDetails(dramaId: String, seriesList: List<DramaSeries>, onLoaded: (Map<String, DramaSeriesDetail>) -> Unit) {
        val pairs = seriesList.map { dramaId to it.dramaSeriesId }
        viewModelScope.launch {
            repository.getVerifiedDramaDownloadLinks(pairs).fold(
                onSuccess = { links ->
                    val details = seriesList.mapNotNull { series ->
                        val link = links[series.dramaSeriesId] ?: return@mapNotNull null
                        val audioUrl = link.primaryUrl
                        if (audioUrl.isBlank()) return@mapNotNull null
                        series.dramaSeriesId to DramaSeriesDetail(
                            dramaSeriesId = series.dramaSeriesId,
                            name = link.chapterTitle.ifBlank { series.name },
                            orderNum = series.orderNum,
                            dramaId = dramaId,
                            url = audioUrl,
                            spareUrl = link.spareUrl,
                            subtitleFileUrl = link.subtitleUrl
                                ?.trim()
                                ?.takeIf { it.isNotBlank() }
                                ?: series.subtitleFileUrl
                        )
                    }.toMap()
                    onLoaded(details)
                },
                onFailure = { e ->
                    showGlobalMessage(e.message ?: "服务器下载验证失败")
                    onLoaded(emptyMap())
                }
            )
        }
    }

    private suspend fun applyBannedLoginUser(user: CloudUser) {
        val normalized = normalizeCloudUserAvatar(applyQqEmailFallback(user)) ?: user
        CloudAccountStore.clear()
        _profileState.value = _profileState.value.copy(
            isCloudLoggedIn = false,
            user = normalized,
            vipStatus = userToVipStatus(normalized),
            isLoading = false,
            error = "账号已被封禁",
            message = null
        )
        showGlobalMessage("账号已被封禁，可在封禁申诉页提交误封申诉")
    }

    fun submitBanAppeal(reason: String) {
        val content = reason.trim()
        val user = _profileState.value.user
        if (user == null || (!user.isBanned && user.accountStatus != "banned")) {
            showGlobalMessage("当前账号未处于封禁状态")
            return
        }
        if (content.isBlank()) {
            showGlobalMessage("请填写误封申诉内容")
            _profileState.value = _profileState.value.copy(error = "请填写误封申诉内容")
            return
        }
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isSubmittingBanAppeal = true, error = null, message = null)
            repository.submitBanAppeal(user.account, user.userId, content).fold(
                onSuccess = {
                    _profileState.value = _profileState.value.copy(isSubmittingBanAppeal = false, message = "申诉已提交", error = null)
                    showGlobalMessage("申诉已提交，等待管理员处理")
                },
                onFailure = { e ->
                    val msg = e.message ?: "申诉提交失败"
                    _profileState.value = _profileState.value.copy(isSubmittingBanAppeal = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    fun cloudLogin(account: String, password: String, loginType: String = "account") {
        val a = account.trim()
        val p = password.trim()
        val type = if (loginType == "email") "email" else "account"
        val name = if (type == "email") "邮箱" else "账号"
        if (a.isBlank() || p.isBlank()) {
            showGlobalMessage("${name}和密码不能为空")
            _profileState.value = _profileState.value.copy(error = "${name}和密码不能为空", message = null)
            return
        }
        if (type == "email" && !android.util.Patterns.EMAIL_ADDRESS.matcher(a).matches()) {
            showGlobalMessage("请输入正确的邮箱地址")
            _profileState.value = _profileState.value.copy(error = "请输入正确的邮箱地址", message = null)
            return
        }
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null, message = null)
            repository.loginCloudUser(a, p, type).fold(
                onSuccess = { data ->
                    if (data.user.isBanned || data.user.accountStatus == "banned") {
                        applyBannedLoginUser(data.user)
                        return@fold
                    }
                    val normalizedUser = normalizeCloudUserAvatar(applyQqEmailFallback(data.user)) ?: data.user
                    val needsAccountNormalizeGuide = accountNeedsNormalizeGuide(normalizedUser.account)
                    CloudAccountStore.save(data.userToken, normalizedUser)
                    _profileState.value = _profileState.value.copy(
                        isCloudLoggedIn = true,
                        user = normalizedUser,
                        vipStatus = userToVipStatus(normalizedUser),
                        isLoading = false,
                        message = "登录成功",
                        error = null,
                        showAccountNormalizeGuide = needsAccountNormalizeGuide,
                        accountNormalizeGuideMessage = if (needsAccountNormalizeGuide) accountNormalizeGuideMessage() else ""
                    )
                    showGlobalMessage("登录成功")
                    refreshProfileCloudData(silent = true, force = true)
                },
                onFailure = { e ->
                    val msg = e.message ?: "登录失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    fun cloudSocialLogin(type: String, onOpenUrl: (String) -> Unit) {
        val provider = if (type.lowercase() == "wx") "wx" else "qq"
        socialLoginJob?.cancel()
        socialLoginJob = viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null, message = null)
            repository.startSocialLogin(provider).fold(
                onSuccess = { start ->
                    if (start.authUrl.isBlank() || start.state.length != 48) {
                        val msg = "第三方登录地址无效"
                        _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                        showGlobalMessage(msg)
                        return@fold
                    }
                    runCatching { onOpenUrl(start.authUrl) }.onFailure {
                        val msg = "无法打开授权页面"
                        _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                        showGlobalMessage(msg)
                        return@fold
                    }
                    pollCloudSocialLogin(start.state)
                },
                onFailure = { error ->
                    val msg = error.message ?: "无法发起第三方登录"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    fun loadSocialBindings(silent: Boolean = true) {
        if (!CloudAccountStore.isLoggedIn()) return
        viewModelScope.launch {
            repository.getSocialBindings().fold(
                onSuccess = { _socialBindings.value = it },
                onFailure = { if (!silent) showGlobalMessage(it.message ?: "绑定状态加载失败") }
            )
        }
    }

    fun cloudSocialBind(type: String, onOpenUrl: (String) -> Unit) {
        val provider = if (type.lowercase() == "wx") "wx" else "qq"
        socialLoginJob?.cancel()
        socialLoginJob = viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null)
            repository.startSocialBinding(provider).fold(
                onSuccess = { start ->
                    if (start.authUrl.isBlank() || start.state.length != 48) {
                        _profileState.value = _profileState.value.copy(isLoading = false, error = "绑定授权地址无效")
                        showGlobalMessage("绑定授权地址无效")
                        return@fold
                    }
                    runCatching { onOpenUrl(start.authUrl) }.onFailure {
                        _profileState.value = _profileState.value.copy(isLoading = false, error = "无法打开绑定页面")
                        showGlobalMessage("无法打开绑定页面")
                        return@fold
                    }
                    pollCloudSocialLogin(start.state)
                },
                onFailure = {
                    val msg = it.message ?: "无法发起绑定"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    fun unbindCloudSocial(type: String) {
        viewModelScope.launch {
            repository.unbindSocial(type).fold(
                onSuccess = {
                    _socialBindings.value = it
                    showGlobalMessage(if (type == "wx") "微信已解绑" else "QQ 已解绑")
                },
                onFailure = { showGlobalMessage(it.message ?: "解绑失败") }
            )
        }
    }

    fun continueCloudSocialLogin(state: String) {
        if (state.length != 48) return
        socialLoginJob?.cancel()
        socialLoginJob = viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null)
            pollCloudSocialLogin(state)
        }
    }

    private suspend fun pollCloudSocialLogin(state: String) {
        repeat(200) {
            repository.getSocialLoginStatus(state).fold(
                onSuccess = { status ->
                    if (status.status == "complete" && status.purpose == "bind" && status.binding != null) {
                        _socialBindings.value = status.binding
                        _profileState.value = _profileState.value.copy(isLoading = false, message = "绑定成功", error = null)
                        showGlobalMessage("绑定成功")
                        return
                    }
                    val data = status.login
                    if (status.status == "complete" && data != null) {
                        if (data.user.isBanned || data.user.accountStatus == "banned") {
                            applyBannedLoginUser(data.user)
                            return
                        }
                        val normalizedUser = normalizeCloudUserAvatar(applyQqEmailFallback(data.user)) ?: data.user
                        CloudAccountStore.save(data.userToken, normalizedUser)
                        _profileState.value = _profileState.value.copy(
                            isCloudLoggedIn = true,
                            user = normalizedUser,
                            vipStatus = userToVipStatus(normalizedUser),
                            isLoading = false,
                            message = "登录成功",
                            error = null,
                            showEmailBindGuide = normalizedUser.email.isBlank(),
                            emailBindGuideMessage = if (normalizedUser.email.isBlank()) "请尽快绑定邮箱，方便找回账号。" else ""
                        )
                        showGlobalMessage("登录成功")
                        refreshProfileCloudData(silent = true)
                        return
                    }
                },
                onFailure = { error ->
                    val msg = error.message ?: "第三方登录失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                    return
                }
            )
            delay(1500)
        }
        val msg = "第三方登录已超时，请重试"
        _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
        showGlobalMessage(msg)
    }

    fun cloudDeviceLogin(account: String = "") {
        val a = account.trim()
        if (!ensureOldDeviceLoginAvailable()) return
        if (a.isNotBlank()) {
            performCloudDeviceLogin(a)
            return
        }
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(
                isLoading = true,
                error = null,
                message = null,
                showDeviceLoginAccountPicker = false,
                deviceLoginAccounts = emptyList()
            )
            repository.getDeviceLoginAccounts().fold(
                onSuccess = { payload ->
                    val accounts = payload.accounts
                        .filter { it.account.isNotBlank() }
                        .distinctBy { it.account }
                    when (accounts.size) {
                        0 -> {
                            val msg = "当前设备没有可恢复的云账号登录记录"
                            _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                            showGlobalMessage(msg)
                        }
                        1 -> performCloudDeviceLogin(accounts.first().account)
                        else -> {
                            _profileState.value = _profileState.value.copy(
                                isLoading = false,
                                error = null,
                                showDeviceLoginAccountPicker = true,
                                deviceLoginAccounts = accounts
                            )
                        }
                    }
                },
                onFailure = { e ->
                    val msg = e.message ?: "免密登录账号列表加载失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }


    private fun ensureOldDeviceLoginAvailable(): Boolean {
        if (!DeviceIdFeatureStore.isOldDeviceLoginEnabled()) {
            val reason = DeviceIdFeatureStore.state.value.disabledReason
            val msg = reason.takeIf { it.isNotBlank() } ?: "免密登录已关闭，可在设置页面开启"
            _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
            showGlobalMessage(msg)
            return false
        }
        if (DeviceIdFeatureStore.requireDeviceIdForOldDeviceLogin().isNullOrBlank()) {
            val reason = DeviceIdFeatureStore.state.value.disabledReason
            val msg = reason.takeIf { it.isNotBlank() } ?: "当前设备无法生成稳定设备 ID，免密登录已自动关闭"
            _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
            showGlobalMessage(msg)
            return false
        }
        return true
    }

    fun selectDeviceLoginAccount(account: String) {
        dismissDeviceLoginAccountPicker()
        performCloudDeviceLogin(account)
    }

    fun dismissDeviceLoginAccountPicker() {
        _profileState.value = _profileState.value.copy(
            showDeviceLoginAccountPicker = false,
            deviceLoginAccounts = emptyList()
        )
    }

    private fun performCloudDeviceLogin(account: String) {
        val a = account.trim()
        if (!ensureOldDeviceLoginAvailable()) return
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null, message = null)
            repository.deviceLoginCloudUser(a).fold(
                onSuccess = { data ->
                    if (data.user.isBanned || data.user.accountStatus == "banned") {
                        applyBannedLoginUser(data.user)
                        return@fold
                    }
                    val normalizedUser = normalizeCloudUserAvatar(applyQqEmailFallback(data.user)) ?: data.user
                    val needsEmailBindGuide = normalizedUser.email.isBlank()
                    val needsAccountNormalizeGuide = accountNeedsNormalizeGuide(normalizedUser.account)
                    CloudAccountStore.save(data.userToken, normalizedUser)
                    _profileState.value = _profileState.value.copy(
                        isCloudLoggedIn = true,
                        user = normalizedUser,
                        vipStatus = userToVipStatus(normalizedUser),
                        isLoading = false,
                        message = "登录成功",
                        error = null,
                        showDeviceLoginAccountPicker = false,
                        deviceLoginAccounts = emptyList(),
                        showEmailBindGuide = needsEmailBindGuide,
                        emailBindGuideMessage = if (needsEmailBindGuide) "登录成功。为防止以后忘记密码或设备丢失后无法找回账号，请尽快绑定邮箱。不要把账号借给别人。" else "",
                        showAccountNormalizeGuide = needsAccountNormalizeGuide,
                        accountNormalizeGuideMessage = if (needsAccountNormalizeGuide) accountNormalizeGuideMessage() else ""
                    )
                    showGlobalMessage("登录成功")
                    refreshProfileCloudData(silent = true)
                },
                onFailure = { e ->
                    val msg = e.message ?: "免密登录失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    fun dismissEmailBindGuide() {
        _profileState.value = _profileState.value.copy(showEmailBindGuide = false, emailBindGuideMessage = "")
    }

    fun dismissAccountNormalizeGuide() {
        _profileState.value = _profileState.value.copy(showAccountNormalizeGuide = false, accountNormalizeGuideMessage = "")
    }

    private fun accountNeedsNormalizeGuide(account: String): Boolean {
        val rule = _appControlState.value.config?.accountRule ?: return false
        if (!rule.enabled) return false
        val pattern = rule.pattern.takeIf { it.isNotBlank() } ?: "^[a-zA-Z0-9]{3,32}$"
        return !runCatching { Regex(pattern).matches(account.trim()) }.getOrDefault(Regex("^[a-zA-Z0-9]{3,32}$").matches(account.trim()))
    }

    private fun accountNormalizeGuideMessage(): String {
        val rule = _appControlState.value.config?.accountRule
        return rule?.guideMessage?.takeIf { it.isNotBlank() }
            ?: "当前账号名不符合新的账号规范，请修改为 3-32 位数字和字母，修改后登录和找回账号会更稳定。"
    }

    fun cloudRegister(account: String, password: String, nickname: String, inviteCode: String = "") {
        val a = account.trim()
        val p = password.trim()
        val n = nickname.trim().ifBlank { a }
        val invite = inviteCode.trim()
        val accountRule = _appControlState.value.config?.accountRule
        if (accountRule?.enabled == true) {
            val pattern = accountRule.pattern.takeIf { it.isNotBlank() } ?: "^[a-zA-Z0-9]{3,32}$"
            val valid = runCatching { Regex(pattern).matches(a) }.getOrDefault(Regex("^[a-zA-Z0-9]{3,32}$").matches(a))
            if (!valid) {
                val msg = accountRule.message.takeIf { it.isNotBlank() } ?: "账号只能使用 3-32 位数字和字母"
                showGlobalMessage(msg)
                _profileState.value = _profileState.value.copy(error = msg, message = null)
                return
            }
        }
        if (p.length < 6) {
            showGlobalMessage("密码至少 6 位")
            _profileState.value = _profileState.value.copy(error = "密码至少 6 位", message = null)
            return
        }
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null, message = null)
            repository.registerCloudUser(a, p, n, invite).fold(
                onSuccess = { data ->
                    val normalizedUser = normalizeCloudUserAvatar(applyQqEmailFallback(data.user)) ?: data.user
                    val needsEmailBindGuide = normalizedUser.email.isBlank()
                    CloudAccountStore.save(data.userToken, normalizedUser)
                    _profileState.value = _profileState.value.copy(
                        isCloudLoggedIn = true,
                        user = normalizedUser,
                        vipStatus = userToVipStatus(normalizedUser),
                        isLoading = false,
                        message = if (invite.isNotBlank()) "注册成功，请绑定邮箱领取邀请奖励" else "注册成功，云端同步已开启",
                        error = null,
                        showEmailBindGuide = needsEmailBindGuide,
                        emailBindGuideMessage = if (needsEmailBindGuide) "注册成功。请尽快绑定邮箱，方便找回账号并领取相关邀请奖励。" else ""
                    )
                    CloudAccountStore.clearPendingInviteCode()
                    showGlobalMessage(if (invite.isNotBlank()) "注册成功，请绑定邮箱领取邀请奖励" else "注册成功，云端同步已开启")
                    refreshProfileCloudData(silent = true)
                },
                onFailure = { e ->
                    val msg = e.message ?: "注册失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    fun cloudLogout() {
        // 先捕获令牌，再同步完成本地退出与资源闸门切换；服务端注销放到后台，不阻塞弹窗响应。
        val logoutToken = CloudAccountStore.userToken
        // A refresh started for the previous account must never suppress the first refresh for
        // the next login, nor write its late result into the newly logged-in profile state.
        profileRefreshJob?.cancel()
        profileRefreshJob = null
        lastProfileRefreshCompletedAt = 0L
        applyCloudLoggedOutState(
            message = "已退出云账号，已切换到本地记录",
            showMessage = true
        )
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.logoutCloudUser(logoutToken) }
        }
    }

    fun requestDeleteCloudAccount() {
        if (!CloudAccountStore.isLoggedIn()) return
        _profileState.value = _profileState.value.copy(showDeleteAccountDialog = true)
    }

    fun dismissDeleteCloudAccountDialog() {
        _profileState.value = _profileState.value.copy(showDeleteAccountDialog = false)
    }

    fun confirmDeleteCloudAccount(password: String, confirmation: String) {
        if (!_profileState.value.showDeleteAccountDialog || !CloudAccountStore.isLoggedIn()) return
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(
                showDeleteAccountDialog = false,
                isLoading = true,
                error = null,
                message = null
            )
            repository.deleteCloudAccount(password, confirmation).fold(
                onSuccess = {
                    applyCloudLoggedOutState(
                        message = "账号已注销，云端个人数据已删除",
                        showMessage = true
                    )
                },
                onFailure = { error ->
                    val message = error.message ?: "账号注销失败，请稍后重试"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = message)
                    showGlobalMessage(message)
                }
            )
        }
    }


    fun loadVipPlans() {
        if (vipPlansLoadJob?.isActive == true) return
        vipPlansLoadJob = viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoadingVipPlans = true, error = null)
            repository.getVipPlans().fold(
                onSuccess = { plans ->
                    _profileState.value = _profileState.value.copy(
                        isLoadingVipPlans = false,
                        vipPlans = plans
                    )
                },
                onFailure = { error ->
                    val message = error.message ?: "支付配置加载失败"
                    _profileState.value = _profileState.value.copy(
                        isLoadingVipPlans = false,
                        error = message
                    )
                    showGlobalMessage(message)
                }
            )
        }.also { job ->
            job.invokeOnCompletion {
                if (vipPlansLoadJob === job) vipPlansLoadJob = null
            }
        }
    }

    fun redeemVipCard(cardCode: String) {
        val code = cardCode.trim()
        if (!CloudAccountStore.isLoggedIn()) {
            showGlobalMessage("请先登录后再兑换 VIP")
            return
        }
        if (_profileState.value.vipStatus.vipPermanent) {
            showGlobalMessage("永久 VIP 已生效，无需继续充值")
            return
        }
        if (code.isBlank()) {
            showGlobalMessage("请输入卡密")
            return
        }
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null, message = null)
            repository.redeemVipCard(code).fold(
                onSuccess = { result ->
                    val user = result.user ?: _profileState.value.user
                    val vip = result.vip
                    _profileState.value = _profileState.value.copy(
                        isLoading = false,
                        user = user,
                        vipStatus = vip,
                        message = "VIP 已开通"
                    )
                    showGlobalMessage("VIP 已开通")
                    refreshProfileCloudData(silent = true)
                },
                onFailure = { e ->
                    val msg = e.message ?: "卡密兑换失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    fun createVipOrder(planId: String, payMode: String) {
        if (!CloudAccountStore.isLoggedIn()) {
            showGlobalMessage("请先登录后再开通 VIP")
            return
        }
        if (_profileState.value.vipStatus.vipPermanent) {
            showGlobalMessage("永久 VIP 已生效，无需继续充值")
            return
        }
        if (planId.isBlank()) {
            showGlobalMessage("请选择 VIP 套餐")
            return
        }
        // A newer create request invalidates the old QR and its polling result.
        vipOrderCreateJob?.cancel()
        vipStatusFastRefreshJob?.cancel()
        vipStatusFastRefreshJob = null
        vipOrderCreateJob = viewModelScope.launch {
            _profileState.value = _profileState.value.copy(
                isLoading = true,
                error = null,
                message = null,
                lastVipOrder = null,
                visibleVipPaymentOrderNo = null,
                isOpeningVipPaymentDialog = false
            )
            repository.createVipOrder(planId, payMode).fold(
                onSuccess = { result ->
                    val isPaid = result.isPaid
                    val hasPaymentQr = result.hasPaymentQr
                    val msg = when {
                        isPaid -> result.message.ifBlank { "VIP 已开通" }
                        hasPaymentQr -> "订单已创建，请在 App 内扫码完成付款"
                        result.orderNo.isNotBlank() -> result.message.ifBlank { "订单已提交但未收到支付二维码，请重新创建订单" }
                        else -> result.message.ifBlank { "订单创建失败" }
                    }
                    _profileState.value = _profileState.value.copy(
                        isLoading = hasPaymentQr && !isPaid,
                        vipStatus = result.vip,
                        lastVipOrder = result,
                        visibleVipPaymentOrderNo = result.takeIf {
                            !it.isPaid && it.hasPaymentQr && it.orderNo.isNotBlank()
                        }?.orderNo,
                        isOpeningVipPaymentDialog = hasPaymentQr && !isPaid && result.orderNo.isNotBlank(),
                        message = msg
                    )
                    showGlobalMessage(msg)
                    if (isPaid) {
                        refreshProfileCloudData(silent = true)
                    } else if (hasPaymentQr && result.orderNo.isNotBlank()) {
                        startVipStatusFastRefresh()
                    }
                },
                onFailure = { e ->
                    val msg = e.message ?: "创建订单失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }.also { job ->
            job.invokeOnCompletion {
                if (vipOrderCreateJob === job) vipOrderCreateJob = null
            }
        }
    }

    fun dismissVipPaymentDialog(orderNo: String) {
        if (_profileState.value.visibleVipPaymentOrderNo == orderNo) {
            _profileState.value = _profileState.value.copy(visibleVipPaymentOrderNo = null, isOpeningVipPaymentDialog = false, isLoading = false)
        }
    }

    fun showVipPaymentDialog(orderNo: String) {
        val order = _profileState.value.lastVipOrder
        if (order?.orderNo == orderNo && !order.isPaid && order.hasPaymentQr) {
            _profileState.value = _profileState.value.copy(visibleVipPaymentOrderNo = orderNo)
        }
    }

    fun onVipPaymentDialogPresented(orderNo: String) {
        val state = _profileState.value
        if (state.visibleVipPaymentOrderNo == orderNo && state.isOpeningVipPaymentDialog) {
            _profileState.value = state.copy(isOpeningVipPaymentDialog = false, isLoading = false)
        }
    }


    fun refreshVipOrderStatus(orderNo: String? = null) {
        val targetOrderNo = orderNo?.takeIf { it.isNotBlank() } ?: _profileState.value.lastVipOrder?.orderNo.orEmpty()
        if (targetOrderNo.isBlank()) {
            showGlobalMessage("暂无可刷新的订单")
            return
        }
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null, message = null)
            repository.getVipOrderStatus(targetOrderNo, sync = true).fold(
                onSuccess = { result ->
                    // A response for an invalidated order must not replace the newest order.
                    if (_profileState.value.lastVipOrder?.orderNo != targetOrderNo) return@fold
                    val msg = if (result.isPaid) {
                        result.message.ifBlank { "支付成功，VIP 已开通" }
                    } else {
                        result.message.ifBlank { "订单还未支付，请完成支付后再刷新" }
                    }
                    _profileState.value = _profileState.value.copy(
                        isLoading = false,
                        vipStatus = result.vip,
                        lastVipOrder = result,
                        message = msg
                    )
                    showGlobalMessage(msg)
                    if (result.isPaid) refreshProfileCloudData(silent = true)
                },
                onFailure = { e ->
                    val msg = e.message ?: "订单状态刷新失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    fun loadInviteSummary(silent: Boolean = false) {
        if (!CloudAccountStore.isLoggedIn()) {
            _profileState.value = _profileState.value.copy(inviteSummary = null, isLoadingInviteSummary = false)
            return
        }
        viewModelScope.launch {
            if (!silent) _profileState.value = _profileState.value.copy(isLoadingInviteSummary = true, error = null)
            repository.getInviteSummary().fold(
                onSuccess = { summary ->
                    _profileState.value = _profileState.value.copy(inviteSummary = summary, isLoadingInviteSummary = false)
                },
                onFailure = { e ->
                    _profileState.value = _profileState.value.copy(isLoadingInviteSummary = false, error = e.message ?: "邀请信息加载失败")
                }
            )
        }
    }

    fun refreshProfileCloudData(silent: Boolean = false, force: Boolean = false) {
        if (!CloudAccountStore.isLoggedIn()) {
            applyCloudLoggedOutState(message = if (silent) _profileState.value.message else "已切换到本地记录")
            return
        }
        if (force) {
            profileRefreshJob?.cancel()
            profileRefreshJob = null
            lastProfileRefreshCompletedAt = 0L
        }
        if (profileRefreshJob?.isActive == true) return
        if (!force && silent && lastProfileRefreshCompletedAt > 0L &&
            System.currentTimeMillis() - lastProfileRefreshCompletedAt < profileRefreshFreshnessMs
        ) return
        profileRefreshJob = viewModelScope.launch {
          try {
            val wasVipActive = currentVipActive()
            if (!silent) _profileState.value = _profileState.value.copy(isLoading = true, error = null, message = null)
            val profileDeferred = async(Dispatchers.IO) { repository.getCloudProfile() }
            // Profile is the authoritative cloud-session probe. Auxiliary widgets
            // may be unavailable during the short handoff back from an external
            // ad/authorization page; they must not erase a valid local login.
            val unreadDeferred = async(Dispatchers.IO) {
                repository.getUserMessageUnreadCount(clearCloudAccountOnUnauthorized = false)
            }
            val coinWalletDeferred = async(Dispatchers.IO) {
                repository.getCoinWallet(clearCloudAccountOnUnauthorized = false)
            }
            val profileResult = profileDeferred.await()
            if (isCloudLoginExpiredError(profileResult.exceptionOrNull()) || !CloudAccountStore.isLoggedIn()) {
                applyCloudLoggedOutState()
                return@launch
            }
            if (profileResult.isFailure && !silent) {
                val msg = profileResult.exceptionOrNull()?.message ?: "云端资料加载失败"
                _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                showGlobalMessage(msg)
                return@launch
            }
            val user = normalizeCloudUserAvatar(applyQqEmailFallback(profileResult.getOrNull() ?: CloudAccountStore.currentUser))
            user?.let {
                CloudAccountStore.updateUser(it)
                AvatarPreloader.prefetch(it.avatarUrl ?: it.avatar)
            }
            // profile 已包含最新 VIP 字段；套餐、完整消息、流水和认证题只在对应页面加载。
            val vipStatus = userToVipStatus(user)
            val messages = _profileState.value.messages
            val unreadResult = unreadDeferred.await()
            val coinWalletResult = coinWalletDeferred.await()

            if (!vipStatus.isVip) {
                _profileState.value = _profileState.value.copy(
                    isCloudLoggedIn = true,
                    user = user,
                    vipStatus = vipStatus,
                    vipPlans = _profileState.value.vipPlans,
                    messages = messages,
                    unreadMessageCount = unreadResult.getOrNull()?.unread ?: (messages.count { it.unread }),
                    coinWallet = coinWalletResult.getOrNull() ?: _profileState.value.coinWallet,
                    isLoading = false,
                    error = null,
                    showEmailBindGuide = _profileState.value.showEmailBindGuide && user?.email.orEmpty().isBlank(),
                    emailBindGuideMessage = if (user?.email.orEmpty().isBlank()) _profileState.value.emailBindGuideMessage else "",
                    message = if (silent) _profileState.value.message else "已切换到本地记录"
                )
                applyLocalLibraryState(message = if (silent) _profileState.value.message else "本地记录已刷新")
                if (wasVipActive) openResourcePasswordGateImmediatelyAfterVipLoss()
                if (!silent) showGlobalMessage("当前使用本地记录，开通 VIP 后会自动同步到云端")
                return@launch
            }

            syncLocalLibraryToCloudIfNeeded(user, vipStatus)
            val favoritesDeferred = async(Dispatchers.IO) {
                repository.getCloudFavorites(page = 1, pageSize = 50, clearCloudAccountOnUnauthorized = false)
            }
            val playbackDeferred = async(Dispatchers.IO) {
                repository.getCloudPlaybackList(page = 1, pageSize = 50, clearCloudAccountOnUnauthorized = false)
            }
            val bookFavoritesDeferred = async(Dispatchers.IO) {
                repository.getBookFavorites(page = 1, pageSize = 50, clearCloudAccountOnUnauthorized = false)
            }
            val bookReadDeferred = async(Dispatchers.IO) {
                repository.getBookReadHistory(page = 1, pageSize = 50, clearCloudAccountOnUnauthorized = false)
            }
            val comicReadDeferred = async(Dispatchers.IO) {
                repository.getComicReadHistory(pageNum = 1, pageSize = 50, clearCloudAccountOnUnauthorized = false)
            }
            val homeComicDeferred = async(Dispatchers.IO) { repository.getHomeComicColumns() }
            val comicCatalogDeferred = async(Dispatchers.IO) { repository.getComicList(page = 1, pageSize = 500) }
            val favoritesResult = favoritesDeferred.await()
            val playbackResult = playbackDeferred.await()
            val bookFavoritesResult = bookFavoritesDeferred.await()
            val bookReadResult = bookReadDeferred.await()
            val comicReadResult = comicReadDeferred.await()
            val homeComicResult = homeComicDeferred.await()
            val comicCatalogResult = comicCatalogDeferred.await()
            val userKey = cloudLibraryUserKey(user)
            val deletedDramaFavorites = CloudLibraryDeleteStore.ids(userKey, CloudLibraryDeleteStore.DRAMA_FAVORITE)
            val deletedDramaPlayback = CloudLibraryDeleteStore.ids(userKey, CloudLibraryDeleteStore.DRAMA_PLAYBACK)
            val deletedBookFavorites = CloudLibraryDeleteStore.ids(userKey, CloudLibraryDeleteStore.BOOK_FAVORITE)
            val deletedBookRead = CloudLibraryDeleteStore.ids(userKey, CloudLibraryDeleteStore.BOOK_READ)
            val deletedComicRead = CloudLibraryDeleteStore.ids(userKey, CloudLibraryDeleteStore.COMIC_READ)
            val knownComicFavoriteIds = knownComicContentIds(
                homeComicResult.getOrNull().orEmpty().flatMap { it.data.orEmpty() }.map { it.dramaId } +
                    comicCatalogResult.getOrNull()?.rows.orEmpty().map { it.dramaId }
            )
            val favorites = (favoritesResult.getOrNull()?.rows ?: _profileState.value.favorites)
                .filter { it.dramaId.isNotBlank() && it.dramaId !in deletedDramaFavorites }
                .distinctBy { it.dramaId }
                .let { items -> normalizeFavoriteContentKinds(items, knownComicFavoriteIds) }
            val playback = mergePlaybackProgress(
                playbackResult.getOrNull()?.rows ?: _profileState.value.playbackRecords
            )
                .filter { it.dramaId.isNotBlank() && it.dramaId !in deletedDramaPlayback }
                .sortedByDescending { it.updatedAt }
                .distinctBy { it.dramaId to it.seriesId }
            val bookFavorites = (bookFavoritesResult.getOrNull()?.rows ?: _profileState.value.bookFavorites)
                .filter { it.bookId.isNotBlank() && it.bookId !in deletedBookFavorites }
                .distinctBy { it.bookId }
            val bookReadHistory = (bookReadResult.getOrNull()?.rows ?: _profileState.value.bookReadHistory)
                .filter { it.bookId.isNotBlank() && it.bookId !in deletedBookRead }
                .sortedByDescending { it.updatedAt }
                .distinctBy { it.bookId }
            val comicReadHistory = (comicReadResult.getOrNull()?.rows ?: ComicHistoryStore.list())
                .filter { it.comicId.isNotBlank() && it.comicId !in deletedComicRead }
                .sortedByDescending { it.updatedAt }
                .distinctBy { it.comicId }
            ComicHistoryStore.replaceAll(comicReadHistory)
            _cloudFavoriteDramaIds.value = favorites.map { it.dramaId }.toSet()
            _cloudFavoriteBookIds.value = bookFavorites.map { it.bookId }.toSet()
            _profileState.value = _profileState.value.copy(
                isCloudLoggedIn = CloudAccountStore.isLoggedIn(),
                user = user,
                vipStatus = vipStatus,
                vipPlans = _profileState.value.vipPlans,
                favorites = favorites,
                playbackRecords = playback,
                bookFavorites = bookFavorites,
                bookReadHistory = bookReadHistory,
                comicReadHistory = comicReadHistory,
                favoriteTotal = favoritesResult.getOrNull()?.total ?: favorites.size.toLong(),
                playbackTotal = playback.size.toLong(),
                bookFavoriteTotal = bookFavoritesResult.getOrNull()?.total ?: bookFavorites.size.toLong(),
                bookReadHistoryTotal = bookReadResult.getOrNull()?.total ?: bookReadHistory.size.toLong(),
                comicReadHistoryTotal = comicReadResult.getOrNull()?.total ?: comicReadHistory.size.toLong(),
                messages = messages,
                unreadMessageCount = unreadResult.getOrNull()?.unread ?: (messages.count { it.unread }),
                coinWallet = coinWalletResult.getOrNull() ?: _profileState.value.coinWallet,
                libraryStorageMode = "cloud",
                libraryStorageStatusText = "云端记录同步中（VIP 已启用）",
                cloudLibrarySyncActive = true,
                localLibraryPendingSync = localLibraryFingerprint().isNotBlank(),
                isLoading = false,
                error = null,
                showEmailBindGuide = _profileState.value.showEmailBindGuide && user?.email.orEmpty().isBlank(),
                emailBindGuideMessage = if (user?.email.orEmpty().isBlank()) _profileState.value.emailBindGuideMessage else "",
                message = if (silent) _profileState.value.message else "云端数据已刷新"
            )
            closeResourcePasswordGateForVip(loadHomeIfWaiting = true)
            if (!silent) showGlobalMessage("云端数据已刷新")
          } finally {
            lastProfileRefreshCompletedAt = System.currentTimeMillis()
            if (profileRefreshJob === coroutineContext[Job]) {
                profileRefreshJob = null
            }
          }
        }
    }

    fun updateCloudNickname(nickname: String) {
        val n = nickname.trim()
        if (n.isBlank()) {
            showGlobalMessage("昵称不能为空")
            _profileState.value = _profileState.value.copy(error = "昵称不能为空", message = null)
            return
        }
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null, message = null)
            repository.updateCloudProfile(nickname = n).fold(
                onSuccess = { user ->
                    _profileState.value = _profileState.value.copy(user = user, isLoading = false, message = "昵称已更新")
                    showGlobalMessage("昵称已更新")
                },
                onFailure = { e ->
                    val msg = e.message ?: "保存失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    fun updateCloudAccount(account: String) {
        val next = account.trim().lowercase()
        if (!Regex("^[a-z0-9]{3,32}$").matches(next)) {
            val msg = "账号名只能使用 3-32 位数字和字母"
            showGlobalMessage(msg)
            _profileState.value = _profileState.value.copy(error = msg, message = null)
            return
        }
        val current = _profileState.value.user?.account.orEmpty().lowercase()
        if (next == current) {
            showGlobalMessage("账号名没有变化")
            return
        }
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null, message = null)
            repository.changeCloudAccount(next).fold(
                onSuccess = { data ->
                    val normalizedUser = normalizeCloudUserAvatar(applyQqEmailFallback(data.user)) ?: data.user
                    CloudAccountStore.save(data.userToken, normalizedUser)
                    _profileState.value = _profileState.value.copy(
                        user = normalizedUser,
                        isCloudLoggedIn = true,
                        vipStatus = userToVipStatus(normalizedUser),
                        isLoading = false,
                        message = "账号名已修改",
                        error = null,
                        showAccountNormalizeGuide = false,
                        accountNormalizeGuideMessage = ""
                    )
                    showGlobalMessage("账号名已修改")
                    refreshProfileCloudData(silent = true)
                },
                onFailure = { e ->
                    val msg = e.message ?: "账号名修改失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    fun changeCloudPassword(oldPassword: String, newPassword: String, confirmPassword: String) {
        val old = oldPassword.trim()
        val newP = newPassword.trim()
        val confirm = confirmPassword.trim()
        if (old.isBlank() || newP.length < 6) {
            showGlobalMessage("原密码不能为空，新密码至少 6 位")
            _profileState.value = _profileState.value.copy(error = "原密码不能为空，新密码至少 6 位", message = null)
            return
        }
        if (newP != confirm) {
            showGlobalMessage("两次输入的新密码不一致")
            _profileState.value = _profileState.value.copy(error = "两次输入的新密码不一致", message = null)
            return
        }
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null, message = null)
            repository.changeCloudPassword(old, newP).fold(
                onSuccess = {
                    _profileState.value = _profileState.value.copy(isLoading = false, message = "密码已修改，请牢记新密码")
                    showGlobalMessage("密码已修改，请牢记新密码")
                },
                onFailure = { e ->
                    val msg = e.message ?: "密码修改失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    private suspend fun fetchAndApplyCloudProfile(): CloudUser? {
        val wasVipActive = currentVipActive()
        val profileResult = repository.getCloudProfile()
        if (isCloudLoginExpiredError(profileResult.exceptionOrNull()) || !CloudAccountStore.isLoggedIn()) {
            applyCloudLoggedOutState()
            return null
        }
        val user = profileResult.getOrNull() ?: return null
        val normalized = normalizeCloudUserAvatar(applyQqEmailFallback(user))
        normalized?.let {
            CloudAccountStore.updateUser(it)
            AvatarPreloader.prefetch(it.rawAvatarUrl ?: it.avatarUrl ?: it.avatar)
        }
        val vipStatus = repository.getVipStatus().getOrNull() ?: userToVipStatus(normalized)
        val messagesPage = repository.getUserMessages(page = 1, pageSize = 50).getOrNull()
        val unread = repository.getUserMessageUnreadCount().getOrNull()?.unread ?: messagesPage?.rows.orEmpty().count { it.unread }
        messagesPage?.rows?.let { rows -> AvatarPreloader.prefetch(rows.map { it.fromAvatarUrl }) }
        _profileState.value = _profileState.value.copy(
            user = normalized,
            isCloudLoggedIn = normalized != null,
            vipStatus = vipStatus,
            messages = messagesPage?.rows ?: _profileState.value.messages,
            unreadMessageCount = unread
        )
        if (currentVipActive()) {
            closeResourcePasswordGateForVip(loadHomeIfWaiting = true)
        } else if (wasVipActive) {
            openResourcePasswordGateImmediatelyAfterVipLoss()
        }
        return normalized
    }

    private fun startPendingEmailBindRefresh(email: String) {
        val targetEmail = email.trim()
        if (targetEmail.isBlank()) return
        pendingEmailBindAddress = targetEmail
        pendingEmailBindRefreshJob?.cancel()
        pendingEmailBindRefreshJob = viewModelScope.launch {
            repeat(24) {
                delay(5_000)
                val user = fetchAndApplyCloudProfile()
                val boundEmail = user?.email.orEmpty()
                if (boundEmail.equals(targetEmail, ignoreCase = true) && user?.emailVerified == true) {
                    pendingEmailBindAddress = ""
                    pendingEmailBindRefreshJob = null
                    refreshProfileCloudData(silent = true)
                    loadUserMessages(silent = true)
                    showGlobalMessage("邮箱已绑定，VIP状态已刷新")
                    return@launch
                }
            }
            pendingEmailBindAddress = ""
            pendingEmailBindRefreshJob = null
        }
    }

    fun refreshCloudProfileAfterEmailConfirm() {
        // 只在刚发送过绑定确认邮件、处于待确认状态时刷新；
        // 不再每次回到“我的”页面都刷新。
        val targetEmail = pendingEmailBindAddress
        if (targetEmail.isBlank()) return
        viewModelScope.launch {
            val user = fetchAndApplyCloudProfile()
            if (user?.email.orEmpty().equals(targetEmail, ignoreCase = true) && user?.emailVerified == true) {
                pendingEmailBindAddress = ""
                pendingEmailBindRefreshJob?.cancel()
                pendingEmailBindRefreshJob = null
                refreshProfileCloudData(silent = true)
                loadUserMessages(silent = true)
                showGlobalMessage("邮箱已绑定，VIP状态已刷新")
            }
        }
    }

    fun bindCloudEmail(email: String) {
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true)
            repository.bindCloudEmail(email).fold(
                onSuccess = {
                    _profileState.value = _profileState.value.copy(isLoading = false)
                    showGlobalMessage("确认邮件已发送，请打开邮箱点击确认绑定链接后生效")
                    startPendingEmailBindRefresh(email)
                },
                onFailure = { e ->
                    _profileState.value = _profileState.value.copy(isLoading = false)
                    showGlobalMessage(e.message ?: "绑定邮箱失败")
                }
            )
        }
    }

    fun requestCloudPasswordReset(email: String) {
        val e = email.trim()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
            showGlobalMessage("请输入正确的邮箱地址")
            return
        }
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null, message = null)
            repository.requestCloudPasswordReset(e).fold(
                onSuccess = {
                    _profileState.value = _profileState.value.copy(isLoading = false, message = "找回密码验证码已发送，请查看邮箱")
                    showGlobalMessage("找回密码验证码已发送，请查看邮箱")
                },
                onFailure = { err ->
                    val msg = err.message ?: "验证码发送失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    fun resetCloudPasswordByEmail(email: String, code: String, newPassword: String, confirmPassword: String) {
        val e = email.trim()
        val c = code.trim()
        val p = newPassword.trim()
        val confirm = confirmPassword.trim()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches() || c.isBlank() || p.length < 6) {
            showGlobalMessage("邮箱、验证码不能为空，新密码至少 6 位")
            return
        }
        if (p != confirm) {
            showGlobalMessage("两次输入的新密码不一致")
            return
        }
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoading = true, error = null, message = null)
            repository.resetCloudPasswordByEmail(e, c, p).fold(
                onSuccess = {
                    _profileState.value = _profileState.value.copy(isLoading = false, message = "账号和密码已找回，请使用邮箱中的账号和新密码登录")
                    showGlobalMessage("账号和密码已找回，请使用邮箱中的账号和新密码登录")
                },
                onFailure = { err ->
                    val msg = err.message ?: "找回密码失败"
                    _profileState.value = _profileState.value.copy(isLoading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    fun checkCloudFavorite(dramaId: String) {
        if (!CloudAccountStore.isLoggedIn() || dramaId.isBlank()) return
        viewModelScope.launch {
            repository.checkCloudFavorite(dramaId).onSuccess { favorite ->
                val current = _cloudFavoriteDramaIds.value.toMutableSet()
                if (favorite) current.add(dramaId) else current.remove(dramaId)
                _cloudFavoriteDramaIds.value = current
            }
        }
    }

    fun toggleCloudFavorite(detail: DramaDetail) {
        val target = detail.dramaId !in _cloudFavoriteDramaIds.value
        if (!CloudAccountStore.isLoggedIn() || !currentVipActive()) {
            LocalDramaLibraryStore.setFavorite(detail, target)
            if (target) unmarkCloudLibraryDeleted(CloudLibraryDeleteStore.DRAMA_FAVORITE, detail.dramaId)
            else markCloudLibraryDeleted(CloudLibraryDeleteStore.DRAMA_FAVORITE, detail.dramaId)
            applyLocalLibraryState(message = if (target) "本地收藏成功" else "已取消本地收藏")
            showGlobalMessage(if (target) "本地收藏成功" else "已取消本地收藏")
            return
        }
        viewModelScope.launch {
            repository.toggleCloudFavorite(detail, favorite = target).fold(
                onSuccess = { result ->
                    val next = _cloudFavoriteDramaIds.value.toMutableSet()
                    if (result.favorite) {
                        next.add(detail.dramaId)
                        unmarkCloudLibraryDeleted(CloudLibraryDeleteStore.DRAMA_FAVORITE, detail.dramaId)
                    } else {
                        next.remove(detail.dramaId)
                        markCloudLibraryDeleted(CloudLibraryDeleteStore.DRAMA_FAVORITE, detail.dramaId)
                    }
                    _cloudFavoriteDramaIds.value = next
                    if (_detailState.value.dramaId == detail.dramaId) {
                        _detailState.value = _detailState.value.copy(
                            dramaSocial = _detailState.value.dramaSocial.copy(
                                dramaId = detail.dramaId,
                                favoriteCount = result.favoriteCount.toLong()
                            )
                        )
                    }
                    val msg = if (result.favorite) "云端收藏成功" else "已取消云端收藏"
                    _profileState.value = _profileState.value.copy(message = msg, error = null)
                    showGlobalMessage(msg)
                    refreshProfileCloudData(silent = true)
                },
                onFailure = { e ->
                    val msg = e.message ?: "收藏操作失败"
                    _profileState.value = _profileState.value.copy(error = msg, message = null)
                    showGlobalMessage(msg)
                }
            )
        }
    }

    fun toggleCloudFavoriteByDramaId(dramaId: String) {
        if (dramaId.isBlank()) {
            showGlobalMessage("当前剧集暂不能收藏")
            return
        }
        viewModelScope.launch {
            dramaDetailResourceEngine.load(dramaId).fold(
                onSuccess = { detail -> toggleCloudFavorite(detail) },
                onFailure = { e -> showGlobalMessage(e.message ?: "加载剧集详情失败，无法收藏") }
            )
        }
    }

    fun syncPlaybackToCloud(playerState: PlayerState, force: Boolean = false) {
        val track = playerState.playlist.getOrNull(playerState.currentIndex) ?: return
        val dramaId = track.dramaId?.takeIf { it.isNotBlank() } ?: return
        val seriesId = track.seriesId.takeIf { it.isNotBlank() } ?: return
        val position = playerState.currentPosition.coerceAtLeast(0L)
        val duration = playerState.duration.coerceAtLeast(0L)
        if (!force && position < 3_000L) return
        val now = System.currentTimeMillis()
        val bucket = position / 15_000L
        val key = "$dramaId:$seriesId:$bucket"
        if (!force && key == lastCloudPlaybackSaveKey && now - lastCloudPlaybackSaveAt < 15_000L) return
        lastCloudPlaybackSaveKey = key
        lastCloudPlaybackSaveAt = now
        if (!CloudAccountStore.isLoggedIn() || !currentVipActive()) {
            unmarkCloudLibraryDeleted(CloudLibraryDeleteStore.DRAMA_PLAYBACK, dramaId)
            val records = LocalDramaLibraryStore.upsertPlayback(track, position, duration)
            _profileState.value = _profileState.value.copy(
                playbackRecords = records,
                playbackTotal = records.size.toLong(),
                libraryStorageMode = "local",
                libraryStorageStatusText = "本地记录（未开通 VIP 或 VIP 已到期，已停止云端同步）",
                cloudLibrarySyncActive = false
            )
            return
        }
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isSyncingPlayback = true)
            repository.saveCloudPlayback(
                dramaId = dramaId,
                dramaName = track.dramaName ?: "未知剧目",
                coverImgUrl = track.coverUrl,
                seriesId = seriesId,
                seriesName = track.title,
                positionMs = position,
                durationMs = duration
            ).fold(
                onSuccess = { record ->
                    unmarkCloudLibraryDeleted(CloudLibraryDeleteStore.DRAMA_PLAYBACK, record.dramaId)
                    val old = _profileState.value.playbackRecords.filterNot {
                        it.dramaId == record.dramaId && it.seriesId == record.seriesId
                    }
                    val next = (listOf(record) + old).sortedByDescending { it.updatedAt }.distinctBy { it.dramaId to it.seriesId }
                    _profileState.value = _profileState.value.copy(
                        playbackRecords = next,
                        playbackTotal = next.size.toLong(),
                        isSyncingPlayback = false
                    )
                },
                onFailure = {
                    _profileState.value = _profileState.value.copy(isSyncingPlayback = false)
                }
            )
        }
    }

    fun deleteCloudPlayback(dramaId: String) {
        val id = dramaId.trim()
        if (id.isBlank()) return
        markCloudLibraryDeleted(CloudLibraryDeleteStore.DRAMA_PLAYBACK, id)
        LocalDramaLibraryStore.deletePlayback(setOf(id))
        val next = _profileState.value.playbackRecords.filterNot { it.dramaId == id }
        _profileState.value = _profileState.value.copy(playbackRecords = next, playbackTotal = next.size.toLong(), message = "播放记录已删除")
        showGlobalMessage("播放记录已删除")
        if (CloudAccountStore.isLoggedIn() && currentVipActive()) {
            viewModelScope.launch {
                repository.deleteCloudPlayback(id).onFailure { e ->
                    showGlobalMessage(e.message ?: "云端历史删除失败，已保留本地删除状态")
                }
            }
        }
    }

    fun deleteCloudPlaybacks(dramaIds: Set<String>) {
        val ids = dramaIds.filter { it.isNotBlank() }.toSet()
        if (ids.isEmpty()) return
        ids.forEach { markCloudLibraryDeleted(CloudLibraryDeleteStore.DRAMA_PLAYBACK, it) }
        LocalDramaLibraryStore.deletePlayback(ids)
        val next = _profileState.value.playbackRecords.filterNot { it.dramaId in ids }
        _profileState.value = _profileState.value.copy(playbackRecords = next, playbackTotal = next.size.toLong())
        showGlobalMessage("已删除选中的历史")
        if (CloudAccountStore.isLoggedIn() && currentVipActive()) {
            viewModelScope.launch { ids.forEach { id -> repository.deleteCloudPlayback(id) } }
        }
    }

    fun deleteBookReadHistories(bookIds: Set<String>) {
        val ids = bookIds.filter { it.isNotBlank() }.toSet()
        if (ids.isEmpty()) return
        ids.forEach { markCloudLibraryDeleted(CloudLibraryDeleteStore.BOOK_READ, it) }
        LocalBookLibraryStore.deleteReadHistory(ids)
        val next = _profileState.value.bookReadHistory.filterNot { it.bookId in ids }
        _profileState.value = _profileState.value.copy(bookReadHistory = next, bookReadHistoryTotal = next.size.toLong())
        showGlobalMessage("已删除选中的历史")
        if (CloudAccountStore.isLoggedIn() && currentVipActive()) {
            viewModelScope.launch { ids.forEach { id -> repository.deleteBookReadHistory(id) } }
        }
    }

    fun removeDramaFavorites(dramaIds: Set<String>) {
        val ids = dramaIds.filter { it.isNotBlank() }.toSet()
        if (ids.isEmpty()) return
        ids.forEach { id ->
            markCloudLibraryDeleted(CloudLibraryDeleteStore.DRAMA_FAVORITE, id)
            ComicHistoryStore.setFavorite(id, false)
        }
        val localNext = LocalDramaLibraryStore.deleteFavorites(ids)
        if (!CloudAccountStore.isLoggedIn() || !currentVipActive()) {
            _cloudFavoriteDramaIds.value = localNext.map { it.dramaId }.toSet()
            _profileState.value = _profileState.value.copy(favorites = localNext, favoriteTotal = localNext.size.toLong())
            showGlobalMessage("已取消选中的本地收藏")
            return
        }
        val removingItems = _profileState.value.favorites.filter { it.dramaId in ids }
        _cloudFavoriteDramaIds.value = _cloudFavoriteDramaIds.value - ids
        val next = _profileState.value.favorites.filterNot { it.dramaId in ids }
        _profileState.value = _profileState.value.copy(favorites = next, favoriteTotal = next.size.toLong())
        showGlobalMessage("已取消选中的收藏")
        viewModelScope.launch {
            removingItems.ifEmpty { ids.map { DramaItem(dramaId = it) } }.forEach { item ->
                repository.toggleCloudFavoriteItem(item, favorite = false, isComic = isComicLike(item))
            }
        }
    }

    fun removeBookFavorites(bookIds: Set<String>) {
        val ids = bookIds.filter { it.isNotBlank() }.toSet()
        if (ids.isEmpty()) return
        ids.forEach { markCloudLibraryDeleted(CloudLibraryDeleteStore.BOOK_FAVORITE, it) }
        val localNext = LocalBookLibraryStore.deleteFavorites(ids)
        if (!CloudAccountStore.isLoggedIn() || !currentVipActive()) {
            _cloudFavoriteBookIds.value = localNext.map { it.bookId }.toSet()
            _profileState.value = _profileState.value.copy(bookFavorites = localNext, bookFavoriteTotal = localNext.size.toLong())
            showGlobalMessage("已取消选中的本地收藏")
            return
        }
        val removingBooks = _profileState.value.bookFavorites.filter { it.bookId in ids }.ifEmpty { ids.map { BookItem(bookId = it) } }
        _cloudFavoriteBookIds.value = _cloudFavoriteBookIds.value - ids
        val next = _profileState.value.bookFavorites.filterNot { it.bookId in ids }
        _profileState.value = _profileState.value.copy(bookFavorites = next, bookFavoriteTotal = next.size.toLong())
        showGlobalMessage("已取消选中的收藏")
        viewModelScope.launch {
            removingBooks.forEach { book -> repository.toggleBookFavorite(book, favorite = false) }
        }
    }

    fun clearCloudPlayback() {
        if (!CloudAccountStore.isLoggedIn() || !currentVipActive()) {
            LocalDramaLibraryStore.clearPlayback()
            _profileState.value = _profileState.value.copy(playbackRecords = emptyList(), playbackTotal = 0, message = "播放记录已清空")
            showGlobalMessage("播放记录已清空")
            return
        }
        viewModelScope.launch {
            repository.clearCloudPlayback().onSuccess {
                _profileState.value = _profileState.value.copy(playbackRecords = emptyList(), playbackTotal = 0, message = "播放记录已清空")
                showGlobalMessage("播放记录已清空")
            }
        }
    }


    fun loadHotSearch(forceRefresh: Boolean = false) {
        val current = _searchState.value
        if (current.isHotSearchLoading || (current.isHotSearchLoaded && !forceRefresh)) return
        _searchState.value = current.copy(isHotSearchLoading = true)
        hotSearchJob?.cancel()
        hotSearchJob = viewModelScope.launch {
            repository.getHotSearch().fold(
                onSuccess = { data ->
                    _searchState.value = _searchState.value.copy(
                        hotKeywords = data.keywords.filter { it.isNotBlank() },
                        isHotSearchLoading = false,
                        isHotSearchLoaded = true
                    )
                },
                onFailure = {
                    // 热门搜索失败也结束整页加载，搜索输入与本地历史仍可正常使用。
                    _searchState.value = _searchState.value.copy(
                        isHotSearchLoading = false,
                        isHotSearchLoaded = true
                    )
                }
            )
        }
    }


    fun openBannerJsonList(jsonUrl: String?) {
        val url = jsonUrl?.trim().orEmpty()
        if (url.isBlank()) {
            showGlobalMessage("banner 未配置 JSON 列表链接")
            return
        }
        _homeState.value = _homeState.value.copy(
            showBannerJsonPage = true,
            bannerJsonLoading = true,
            bannerJsonError = null,
            bannerJsonTitle = "相关列表",
            bannerJsonItems = emptyList()
        )
        viewModelScope.launch {
            repository.getHomeJsonList(url).fold(
                onSuccess = { data ->
                    _homeState.value = _homeState.value.copy(
                        bannerJsonLoading = false,
                        bannerJsonTitle = data.title.ifBlank { "相关列表" },
                        bannerJsonItems = data.rows,
                        bannerJsonError = null
                    )
                },
                onFailure = { e ->
                    _homeState.value = _homeState.value.copy(
                        bannerJsonLoading = false,
                        bannerJsonError = e.message ?: "JSON 列表加载失败"
                    )
                }
            )
        }
    }

    fun closeBannerJsonList() {
        _homeState.value = _homeState.value.copy(showBannerJsonPage = false)
    }

    fun openHomeColumn(columnTarget: String?) {
        val target = columnTarget?.trim().orEmpty()
        if (target.isNotBlank()) _homeState.value = _homeState.value.copy(pendingColumnTarget = target)
    }

    fun consumeHomeColumnTarget() {
        _homeState.value = _homeState.value.copy(pendingColumnTarget = null)
    }

    fun openHomeMessage(messageId: String? = null, messageKey: String? = null) {
        if (!CloudAccountStore.isLoggedIn()) {
            showGlobalMessage("请先登录后查看系统消息")
            return
        }
        if (messageId.isNullOrBlank() && messageKey.isNullOrBlank()) {
            showGlobalMessage("banner 未配置消息 ID 或 messageKey")
            return
        }
        _homeState.value = _homeState.value.copy(
            showHomeMessagePage = true,
            homeMessageLoading = true,
            homeMessageError = null,
            homeMessage = null
        )
        viewModelScope.launch {
            repository.getUserMessageDetail(messageId = messageId?.takeIf { it.isNotBlank() }, messageKey = messageKey?.takeIf { it.isNotBlank() }).fold(
                onSuccess = { message ->
                    _homeState.value = _homeState.value.copy(homeMessageLoading = false, homeMessage = message)
                    markMessageRead(message.id)
                },
                onFailure = { e ->
                    _homeState.value = _homeState.value.copy(homeMessageLoading = false, homeMessageError = e.message ?: "消息加载失败")
                }
            )
        }
    }

    fun closeHomeMessage() {
        _homeState.value = _homeState.value.copy(showHomeMessagePage = false)
    }

    fun loadDramaSocial(dramaId: String) {
        if (dramaId.isBlank()) return
        viewModelScope.launch {
            repository.getDramaSocial(dramaId).onSuccess { social ->
                if (_detailState.value.dramaId == dramaId) {
                    _detailState.value = _detailState.value.copy(dramaSocial = social)
                }
            }
        }
    }

    fun toggleDramaLike(dramaId: String) {
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后再点赞"); return }
        viewModelScope.launch {
            repository.likeDrama(dramaId).fold(
                onSuccess = { social ->
                    if (_detailState.value.dramaId == dramaId) {
                        _detailState.value = _detailState.value.copy(dramaSocial = social)
                    }
                },
                onFailure = { e -> showGlobalMessage(e.message ?: "点赞失败") }
            )
        }
    }

    fun tipDrama(dramaId: String, amount: Int = 1) {
        val coinAmount = amount.coerceIn(1, 999)
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后再投币"); return }
        viewModelScope.launch {
            repository.tipDrama(dramaId, coinAmount).fold(
                onSuccess = { social ->
                    if (_detailState.value.dramaId == dramaId) {
                        _detailState.value = _detailState.value.copy(dramaSocial = social)
                    }
                    refreshCoinWallet(silent = true)
                    showGlobalMessage("投币成功，已投${coinAmount}喵币")
                },
                onFailure = { e -> showGlobalMessage(e.message ?: "投币失败，喵币可能不足") }
            )
        }
    }

    fun refreshCoinWallet(silent: Boolean = false) {
        if (!CloudAccountStore.isLoggedIn()) return
        viewModelScope.launch {
            val walletDeferred = async(Dispatchers.IO) { repository.getCoinWallet() }
            val ledgerDeferred = async(Dispatchers.IO) { repository.getCoinLedger(page = 1, pageSize = 100) }
            walletDeferred.await().fold(
                onSuccess = { wallet -> _profileState.value = _profileState.value.copy(coinWallet = wallet) },
                onFailure = { e -> if (!silent) showGlobalMessage(e.message ?: "喵币刷新失败") }
            )
            ledgerDeferred.await().onSuccess { page ->
                _profileState.value = _profileState.value.copy(coinLedger = page.rows)
            }
        }
    }

    fun signInCoin() {
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后再签到"); return }
        if (_profileState.value.isSigningInCoin) return
        _profileState.value = _profileState.value.copy(isSigningInCoin = true)
        viewModelScope.launch {
            repository.signInCoin().fold(
                onSuccess = { result ->
                    _profileState.value = _profileState.value.copy(
                        coinWallet = result.wallet,
                        isSigningInCoin = false
                    )
                    val extra = if (result.vipExtra > 0) "，VIP额外+${result.vipExtra}" else ""
                    showGlobalMessage(if (result.rewarded) "签到成功，获得${result.amount}喵币$extra" else "今天已经签到过了")
                    refreshCoinWallet(silent = true)
                },
                onFailure = { e ->
                    _profileState.value = _profileState.value.copy(isSigningInCoin = false)
                    showGlobalMessage(e.message ?: "签到失败")
                }
            )
        }
    }

    fun loadCoinShop() {
        if (!CloudAccountStore.isLoggedIn()) {
            _coinShopState.value = CoinShopUiState(error = "请先登录后再使用喵币商城")
            return
        }
        if (_coinShopState.value.isLoading) return
        _coinShopState.value = _coinShopState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            repository.getCoinShop().fold(
                onSuccess = { data ->
                    _coinShopState.value = CoinShopUiState(data = data)
                    _profileState.value = _profileState.value.copy(coinWallet = data.wallet)
                },
                onFailure = { e ->
                    _coinShopState.value = _coinShopState.value.copy(
                        isLoading = false,
                        error = e.message ?: "喵币商城加载失败"
                    )
                }
            )
        }
    }

    fun purchaseCoinShopProduct(productKey: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        if (!CloudAccountStore.isLoggedIn()) {
            onResult(false, "请先登录后再购买配额")
            return
        }
        if (_coinShopState.value.isPurchasing) return
        _coinShopState.value = _coinShopState.value.copy(isPurchasing = true, error = null)
        viewModelScope.launch {
            repository.purchaseCoinShopProduct(productKey).fold(
                onSuccess = { data ->
                    _coinShopState.value = CoinShopUiState(data = data)
                    _profileState.value = _profileState.value.copy(coinWallet = data.wallet)
                    val added = data.purchase?.quotaAdded ?: 0
                    onResult(true, if (added > 0) "购买成功，已增加${added}次配额" else "购买成功")
                    refreshCoinWallet(silent = true)
                },
                onFailure = { e ->
                    val message = e.message ?: "购买失败，请稍后重试"
                    _coinShopState.value = _coinShopState.value.copy(isPurchasing = false, error = message)
                    onResult(false, message)
                }
            )
        }
    }

    fun buyDownloadTickets(dramaId: String, seriesIds: List<String>, onResult: (Boolean) -> Unit) {
        val distinctSeriesIds = seriesIds.distinct().filter { it.isNotBlank() }
        if (distinctSeriesIds.isEmpty()) { onResult(true); return }
        if (_profileState.value.vipStatus.isVip) { onResult(true); return }
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录，或开通VIP免喵币下载"); onResult(false); return }
        viewModelScope.launch {
            var ok = true
            var failed = ""
            for (seriesId in distinctSeriesIds) {
                repository.buyDownloadTicket(dramaId, seriesId).onFailure { e -> ok = false; failed = e.message ?: "购买下载资格失败" }
                if (!ok) break
            }
            refreshCoinWallet(silent = true)
            if (ok) showGlobalMessage("已获得${distinctSeriesIds.size}集下载资格") else showGlobalMessage(failed)
            onResult(ok)
        }
    }

    fun buyDownloadTicketPairs(pairs: List<Pair<String, String>>, onResult: (Boolean) -> Unit) {
        val distinctPairs = pairs.map { it.first.trim() to it.second.trim() }
            .filter { it.first.isNotBlank() && it.second.isNotBlank() }
            .distinct()
        if (distinctPairs.isEmpty()) { showGlobalMessage("当前内容暂不能下载"); onResult(false); return }
        if (_profileState.value.vipStatus.isVip) { onResult(true); return }
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录，或开通VIP免喵币下载"); onResult(false); return }
        viewModelScope.launch {
            var ok = true
            var failed = ""
            for ((dramaId, seriesId) in distinctPairs) {
                repository.buyDownloadTicket(dramaId, seriesId).onFailure { e ->
                    ok = false
                    failed = e.message ?: "购买下载资格失败"
                }
                if (!ok) break
            }
            refreshCoinWallet(silent = true)
            if (ok) showGlobalMessage("已获得${distinctPairs.size}集下载资格") else showGlobalMessage(failed)
            onResult(ok)
        }
    }

    fun resolveDramaDownloadLinks(pairs: List<Pair<String, String>>, onResult: (Map<String, VerifiedDownloadLink>) -> Unit) {
        val distinctPairs = pairs.map { it.first.trim() to it.second.trim() }
            .filter { it.first.isNotBlank() && it.second.isNotBlank() }
            .distinct()
        if (distinctPairs.isEmpty()) { onResult(emptyMap()); return }
        if (!CloudAccountStore.isLoggedIn()) {
            showGlobalMessage("请先登录后下载")
            onResult(emptyMap())
            return
        }
        viewModelScope.launch {
            repository.getVerifiedDramaDownloadLinks(distinctPairs).fold(
                onSuccess = { links -> onResult(links) },
                onFailure = { e ->
                    showGlobalMessage(e.message ?: "服务器下载验证失败")
                    onResult(emptyMap())
                }
            )
        }
    }

    fun buyBookDownloadTicket(bookId: String, bookName: String, onResult: (Boolean) -> Unit) {
        val id = bookId.trim()
        if (id.isBlank()) { showGlobalMessage("当前小说暂不能下载"); onResult(false); return }
        if (_profileState.value.vipStatus.isVip) { onResult(true); return }
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录，或开通VIP免喵币下载"); onResult(false); return }
        viewModelScope.launch {
            repository.buyBookDownloadTicket(id, bookName).fold(
                onSuccess = { result ->
                    _profileState.value = _profileState.value.copy(coinWallet = result.wallet)
                    refreshCoinWallet(silent = true)
                    showGlobalMessage("已获得本书下载资格")
                    onResult(true)
                },
                onFailure = { e ->
                    refreshCoinWallet(silent = true)
                    showGlobalMessage(e.message ?: "购买小说下载资格失败，喵币可能不足")
                    onResult(false)
                }
            )
        }
    }

    fun buyComicDownloadTickets(comicId: String, comicName: String, chapters: List<DramaSeries>, onResult: (Boolean) -> Unit) {
        val id = comicId.trim()
        val distinctChapters = chapters.distinctBy { it.dramaSeriesId }.filter { it.dramaSeriesId.isNotBlank() }
        if (id.isBlank()) { showGlobalMessage("当前漫画暂不能下载"); onResult(false); return }
        if (distinctChapters.isEmpty()) { onResult(true); return }
        if (_profileState.value.vipStatus.isVip) { onResult(true); return }
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录，或开通VIP免喵币下载"); onResult(false); return }
        viewModelScope.launch {
            var ok = true
            var failed = ""
            for (chapter in distinctChapters) {
                repository.buyComicDownloadTicket(id, chapter.dramaSeriesId, comicName, chapter.name).onFailure { e ->
                    ok = false
                    failed = e.message ?: "购买漫画下载资格失败"
                }
                if (!ok) break
            }
            refreshCoinWallet(silent = true)
            if (ok) showGlobalMessage("已获得${distinctChapters.size}话下载资格") else showGlobalMessage(failed)
            onResult(ok)
        }
    }

    fun loadDramaComments(dramaId: String) {
        if (dramaId.isBlank()) return
        viewModelScope.launch {
            if (_detailState.value.dramaId != dramaId) return@launch
            _detailState.value = _detailState.value.copy(commentsLoading = true)
            repository.getDramaComments(dramaId).fold(
                onSuccess = { page ->
                    if (_detailState.value.dramaId != dramaId) return@fold
                    val rows = page.rows
                    AvatarPreloader.prefetch(rows.flatMap { comment ->
                        listOf(comment.avatarUrl) + comment.replies.map { it.avatarUrl }
                    })
                    _detailState.value = _detailState.value.copy(
                        commentsLoading = false,
                        comments = rows,
                        commentTotal = page.total
                    )
                },
                onFailure = {
                    if (_detailState.value.dramaId == dramaId) {
                        _detailState.value = _detailState.value.copy(commentsLoading = false)
                    }
                }
            )
        }
    }

    fun addDramaComment(dramaId: String, content: String, uploads: List<CommunityUploadInput> = emptyList()) {
        val text = content.trim()
        val media = uploads.take(4)
        if (!CloudAccountStore.isLoggedIn()) {
            showGlobalMessage("请先登录后再评论")
            return
        }
        if (text.length < 2 && media.isEmpty()) {
            showGlobalMessage("请输入评论内容或选择图片")
            return
        }
        val invalid = media.firstOrNull { it.bytes.isEmpty() || it.bytes.size > 20 * 1024 * 1024 || !it.mimeType.startsWith("image/") }
        if (invalid != null) {
            showGlobalMessage("评论图片仅支持图片格式且单张不能超过20MB")
            return
        }
        viewModelScope.launch {
            val imageUrls = mutableListOf<String>()
            for (upload in media) {
                val result = repository.uploadCommunityImage(upload.bytes, upload.fileName, upload.mimeType)
                if (result.isFailure) {
                    showGlobalMessage(result.exceptionOrNull()?.message ?: "评论图片上传失败")
                    return@launch
                }
                imageUrls += result.getOrThrow()
            }
            repository.addDramaComment(dramaId, text, imageUrls = imageUrls).fold(
                onSuccess = { comment ->
                    AvatarPreloader.prefetch(comment.avatarUrl)
                    _detailState.value = _detailState.value.copy(
                        comments = listOf(comment) + _detailState.value.comments,
                        commentTotal = _detailState.value.commentTotal + 1,
                        postedCommentId = comment.id,
                        postedReplyId = null
                    )
                    refreshCoinWallet(silent = true)
                    val reward = comment.coinReward
                    if (reward?.rewarded == true && reward.amount > 0) {
                        val extra = if (reward.vipExtra > 0) "，VIP额外+${reward.vipExtra}" else ""
                        showGlobalMessage("评论成功，获得${reward.amount}喵币$extra")
                    } else {
                        showGlobalMessage("评论成功")
                    }
                },
                onFailure = { e -> showGlobalMessage(e.message ?: "评论发布失败") }
            )
        }
    }


    fun consumePostedCommentAnchor() {
        _detailState.value = _detailState.value.copy(
            postedCommentId = null,
            postedReplyId = null
        )
    }

    fun deleteDramaComment(commentId: String, replyId: String? = null) {
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录"); return }
        viewModelScope.launch {
            repository.deleteDramaComment(commentId, replyId).fold(
                onSuccess = {
                    if (replyId.isNullOrBlank()) {
                        val next = _detailState.value.comments.filterNot { it.id == commentId }
                        _detailState.value = _detailState.value.copy(
                            comments = next,
                            commentTotal = (_detailState.value.commentTotal - 1).coerceAtLeast(0)
                        )
                        showGlobalMessage("评论已删除")
                    } else {
                        val next = _detailState.value.comments.map { comment ->
                            if (comment.id == commentId) {
                                comment.copy(
                                    replyCount = (comment.replyCount - 1).coerceAtLeast(0),
                                    replies = comment.replies.filterNot { it.id == replyId }
                                )
                            } else comment
                        }
                        _detailState.value = _detailState.value.copy(comments = next)
                        showGlobalMessage("回复已删除")
                    }
                },
                onFailure = { e -> showGlobalMessage(e.message ?: "删除失败") }
            )
        }
    }

    fun likeDramaComment(commentId: String, replyId: String? = null) {
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后再点赞"); return }
        viewModelScope.launch {
            repository.likeDramaComment(commentId, replyId).fold(
                onSuccess = { result ->
                    val targetReplyId = result.replyId.ifBlank { replyId.orEmpty() }
                    val next = _detailState.value.comments.map { c ->
                        when {
                            targetReplyId.isNotBlank() && c.id == result.commentId -> c.copy(
                                replies = c.replies.map { reply ->
                                    if (reply.id == targetReplyId) reply.copy(liked = result.liked, likeCount = result.likeCount) else reply
                                }
                            )
                            targetReplyId.isBlank() && c.id == result.commentId -> c.copy(liked = result.liked, likeCount = result.likeCount)
                            else -> c
                        }
                    }
                    _detailState.value = _detailState.value.copy(comments = next)
                },
                onFailure = { e -> showGlobalMessage(e.message ?: "点赞失败") }
            )
        }
    }

    fun addCommentReply(commentId: String, content: String, replyId: String? = null, uploads: List<CommunityUploadInput> = emptyList()) {
        val text = content.trim()
        if (!CloudAccountStore.isLoggedIn()) {
            showGlobalMessage("请先登录后再回复")
            return
        }
        val media = uploads.take(4)
        if (text.length < 2 && media.isEmpty()) {
            showGlobalMessage("请输入回复内容或选择图片")
            return
        }
        val invalid = media.firstOrNull { it.bytes.isEmpty() || it.bytes.size > 20 * 1024 * 1024 || !it.mimeType.startsWith("image/") }
        if (invalid != null) {
            showGlobalMessage("回复图片仅支持图片格式且单张不能超过20MB")
            return
        }
        viewModelScope.launch {
            val imageUrls = mutableListOf<String>()
            for (upload in media) {
                val result = repository.uploadCommunityImage(upload.bytes, upload.fileName, upload.mimeType)
                if (result.isFailure) {
                    showGlobalMessage(result.exceptionOrNull()?.message ?: "回复图片上传失败")
                    return@launch
                }
                imageUrls += result.getOrThrow()
            }
            repository.addCommentReply(commentId, text, replyId, imageUrls).fold(
                onSuccess = { reply ->
                    AvatarPreloader.prefetch(reply.avatarUrl)
                    val updated = _detailState.value.comments.map { comment ->
                        if (comment.id == commentId) {
                            comment.copy(
                                replyCount = comment.replyCount + 1,
                                replies = listOf(reply) + comment.replies
                            )
                        } else comment
                    }
                    _detailState.value = _detailState.value.copy(
                        comments = updated,
                        postedCommentId = commentId,
                        postedReplyId = reply.id
                    )
                    showGlobalMessage("回复成功")
                    loadUserMessages(silent = true)
                },
                onFailure = { e -> showGlobalMessage(e.message ?: "回复发布失败") }
            )
        }
    }

    fun loadCommunityConfig(force: Boolean = false) {
        val current = _communityState.value
        if (current.configLoading || (!force && current.config.version.isNotBlank())) return
        viewModelScope.launch {
            _communityState.value = _communityState.value.copy(configLoading = true, configError = null)
            repository.getCommunityConfig().fold(
                onSuccess = { config -> _communityState.value = _communityState.value.copy(config = config, topics = if (_communityState.value.topics.isEmpty()) config.groups else _communityState.value.topics, configLoading = false, configError = null) },
                onFailure = { error -> _communityState.value = _communityState.value.copy(configLoading = false, configError = error.message ?: "社区配置加载失败") }
            )
        }
    }

    fun loadCommunity(
        refresh: Boolean = true,
        scope: String = _communityState.value.scope,
        topic: String = _communityState.value.selectedTopic,
        keyword: String = _communityState.value.keyword,
        sort: String = _communityState.value.groupSort,
        featured: Boolean = false,
        tag: String? = _communityState.value.selectedTag.takeIf { it.isNotBlank() }
    ) {
        val normalizedScope = when (scope) {
            "following", "bookmarks", "mine" -> scope
            else -> "recommend"
        }
        val normalizedTopic = topic.ifBlank { "recommend" }
        val normalizedKeyword = keyword.trim()
        val current = _communityState.value
        val contextChanged = normalizedScope != current.scope ||
            normalizedTopic != current.selectedTopic ||
            normalizedKeyword != current.keyword ||
            sort != current.groupSort ||
            tag.orEmpty() != current.selectedTag
        if (!refresh && (current.isLoadingMore || current.posts.size.toLong() >= current.total)) return
        if (refresh && current.isLoading) return
        viewModelScope.launch {
            val page = if (refresh) 1 else current.currentPage + 1
            _communityState.value = current.copy(
                isLoading = refresh && (current.posts.isEmpty() || contextChanged),
                isRefreshing = refresh && current.posts.isNotEmpty() && !contextChanged,
                isLoadingMore = !refresh,
                posts = if (refresh && contextChanged) emptyList() else current.posts,
                total = if (refresh && contextChanged) 0 else current.total,
                scope = normalizedScope,
                selectedTopic = normalizedTopic,
                keyword = normalizedKeyword,
                groupSort = sort,
                selectedTag = tag.orEmpty(),
                error = null
            )
            if (refresh && current.topics.isEmpty()) {
                repository.getCommunityTopics().onSuccess { topics ->
                    _communityState.value = _communityState.value.copy(topics = topics)
                }
            }
            repository.getCommunityFeed(
                scope = normalizedScope,
                topic = normalizedTopic.takeUnless { it == "recommend" },
                keyword = normalizedKeyword.takeIf { it.isNotBlank() },
                page = page,
                sort = sort,
                featured = featured,
                tag = tag
            ).fold(
                onSuccess = { result ->
                    AvatarPreloader.prefetch(result.rows.map { it.avatarUrl })
                    val latest = _communityState.value
                    _communityState.value = latest.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        posts = if (refresh) result.rows else (latest.posts + result.rows).distinctBy { it.id },
                        total = result.total,
                        currentPage = page,
                        scope = normalizedScope,
                        selectedTopic = normalizedTopic,
                        keyword = normalizedKeyword,
                        groupSort = sort,
                        selectedTag = tag.orEmpty(),
                        error = null
                    )
                },
                onFailure = { error ->
                    _communityState.value = _communityState.value.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        error = error.message ?: "社区加载失败"
                    )
                }
            )
        }
    }

    fun loadCommunityPost(postId: String) {
        if (postId.isBlank()) return
        viewModelScope.launch {
            _communityState.value = _communityState.value.copy(detailLoading = true)
            repository.getCommunityPost(postId).fold(
                onSuccess = { post ->
                    AvatarPreloader.prefetch(listOf(post.avatarUrl) + post.replies.map { it.avatarUrl })
                    _communityState.value = _communityState.value.copy(
                        detailLoading = false,
                        selectedPost = post,
                        posts = _communityState.value.posts.map { if (it.id == post.id) post.copy(replies = emptyList()) else it }
                    )
                },
                onFailure = { error ->
                    _communityState.value = _communityState.value.copy(detailLoading = false)
                    showGlobalMessage(error.message ?: "帖子加载失败")
                }
            )
        }
    }

    fun searchCommunity(keyword: String) {
        val query = keyword.trim()
        if (query.isBlank()) {
            _communityState.value = _communityState.value.copy(
                searchKeyword = "",
                searchPosts = emptyList(),
                searchUsers = emptyList(),
                searchLoading = false,
                searchError = null
            )
            return
        }
        viewModelScope.launch {
            _communityState.value = _communityState.value.copy(
                searchKeyword = query,
                searchLoading = true,
                searchError = null
            )
            val postsRequest = async(Dispatchers.IO) {
                repository.getCommunityFeed(keyword = query, page = 1, pageSize = 50)
            }
            val usersRequest = async(Dispatchers.IO) {
                repository.getCommunityUsers(keyword = query, page = 1, pageSize = 50)
            }
            val postsResult = postsRequest.await()
            val usersResult = usersRequest.await()
            val posts = postsResult.getOrNull()?.rows.orEmpty()
            val users = usersResult.getOrNull()?.rows.orEmpty()
            AvatarPreloader.prefetch(posts.map { it.avatarUrl } + users.map { it.avatarUrl })
            _communityState.value = _communityState.value.copy(
                searchPosts = posts,
                searchUsers = users,
                searchLoading = false,
                searchError = when {
                    postsResult.isFailure && usersResult.isFailure -> postsResult.exceptionOrNull()?.message ?: "搜索失败"
                    else -> null
                }
            )
        }
    }

    fun clearCommunitySearch() {
        _communityState.value = _communityState.value.copy(
            searchKeyword = "",
            searchPosts = emptyList(),
            searchUsers = emptyList(),
            searchLoading = false,
            searchError = null
        )
    }

    fun loadCommunityCreatedContent() {
        if (!CloudAccountStore.isLoggedIn()) {
            _communityState.value = _communityState.value.copy(createdContent = CommunityCreatedContent(), createdContentLoading = false, createdContentError = null)
            return
        }
        viewModelScope.launch {
            _communityState.value = _communityState.value.copy(createdContentLoading = true, createdContentError = null)
            repository.getCommunityCreatedContent().fold(
                onSuccess = { content ->
                    AvatarPreloader.prefetch(content.groups.mapNotNull { it.coverUrl })
                    _communityState.value = _communityState.value.copy(createdContent = content, createdContentLoading = false, createdContentError = null)
                },
                onFailure = { error ->
                    val message = if (error.message?.contains("404") == true) "服务端社区模块尚未更新，请部署最新服务端后再使用创建功能" else (error.message ?: "我的社区内容加载失败")
                    _communityState.value = _communityState.value.copy(createdContentLoading = false, createdContentError = message)
                }
            )
        }
    }

    fun createCommunityGroup(name: String, description: String, coverUrl: String = "", announcement: String = "", intro: String = "", rules: String = "", done: (Boolean) -> Unit = {}) {
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后创建圈子"); done(false); return }
        viewModelScope.launch {
            _communityState.value = _communityState.value.copy(createdContentLoading = true)
            repository.createCommunityGroup(name.trim(), description.trim(), announcement = announcement.trim(), coverUrl = coverUrl.trim(), intro = intro.trim(), rules = rules.trim()).fold(
                onSuccess = { group ->
                    val current = _communityState.value
                    val nextGroups = (current.config.groups + group).distinctBy { it.id }
                    _communityState.value = current.copy(
                        config = current.config.copy(groups = nextGroups),
                        topics = (current.topics + group).distinctBy { it.id },
                        createdContent = current.createdContent.copy(groups = (current.createdContent.groups + group).distinctBy { it.id }),
                        createdContentLoading = false,
                        createdContentError = null
                    )
                    showGlobalMessage("圈子创建成功")
                    done(true)
                },
                onFailure = { error ->
                    val message = if (error.message?.contains("404") == true) "服务端社区模块尚未更新，请部署最新服务端后再试" else (error.message ?: "圈子创建失败")
                    _communityState.value = _communityState.value.copy(createdContentLoading = false, createdContentError = message)
                    showGlobalMessage(message)
                    done(false)
                }
            )
        }
    }

    fun updateCommunityGroup(groupId: String, name: String, description: String, coverUrl: String = "", announcement: String = "", intro: String = "", rules: String = "", done: (Boolean) -> Unit = {}) {
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后编辑圈子"); done(false); return }
        viewModelScope.launch {
            _communityState.value = _communityState.value.copy(createdContentLoading = true)
            repository.updateCommunityGroup(groupId, name.trim(), description.trim(), coverUrl.trim(), announcement.trim(), intro.trim(), rules.trim()).fold(
                onSuccess = { group ->
                    val current = _communityState.value
                    val old = current.config.groups.firstOrNull { it.id == groupId }
                    val merged = old?.let { group.copy(tags = it.tags, tabs = it.tabs, joined = it.joined) } ?: group
                    merged.coverUrl?.let { AvatarPreloader.prefetch(it) }
                    _communityState.value = current.copy(
                        config = current.config.copy(groups = current.config.groups.map { if (it.id == groupId) merged else it }),
                        topics = current.topics.map { if (it.id == groupId) merged else it },
                        createdContent = current.createdContent.copy(groups = current.createdContent.groups.map { if (it.id == groupId) merged else it }),
                        createdContentLoading = false,
                        createdContentError = null
                    )
                    showGlobalMessage("圈子资料已更新")
                    done(true)
                },
                onFailure = { error ->
                    val message = if (error.message?.contains("404") == true) "服务端社区模块尚未更新，请部署最新服务端后再试" else (error.message ?: "圈子更新失败")
                    _communityState.value = _communityState.value.copy(createdContentLoading = false, createdContentError = message)
                    showGlobalMessage(message)
                    done(false)
                }
            )
        }
    }

    fun uploadCommunityImage(bytes: ByteArray, fileName: String, mimeType: String, done: (String?) -> Unit = {}) {
        if (!CloudAccountStore.isLoggedIn()) {
            showGlobalMessage("请先登录后上传图片")
            done(null)
            return
        }
        viewModelScope.launch {
            repository.uploadCommunityImage(bytes, fileName, mimeType).fold(
                onSuccess = { url ->
                    AvatarPreloader.prefetch(url)
                    done(url)
                },
                onFailure = { error ->
                    showGlobalMessage(error.message ?: "图片上传失败")
                    done(null)
                }
            )
        }
    }

    /** Updates the community-facing identity and refreshes the public profile card. */
    fun updateCommunityNickname(userId: String, nickname: String, done: (Boolean) -> Unit = {}) {
        updateCommunityProfile(userId, nickname, null, done)
    }

    fun updateCommunityProfile(userId: String, nickname: String, signature: String?, done: (Boolean) -> Unit = {}) {
        val cleanNickname = nickname.trim()
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后编辑资料"); done(false); return }
        if (cleanNickname.length !in 1..24) { showGlobalMessage("昵称长度需为 1-24 个字"); done(false); return }
        val cleanSignature = signature?.trim()?.take(80)
        viewModelScope.launch {
            repository.updateCloudProfile(nickname = cleanNickname, signature = cleanSignature).fold(
                onSuccess = {
                    loadCommunityUserProfile(userId)
                    showGlobalMessage("资料已更新")
                    done(true)
                },
                onFailure = { error ->
                    showGlobalMessage(error.message ?: "资料更新失败")
                    done(false)
                }
            )
        }
    }

    fun createCommunityTopic(name: String, groupId: String, description: String, done: (Boolean) -> Unit = {}) {
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后创建话题"); done(false); return }
        viewModelScope.launch {
            _communityState.value = _communityState.value.copy(createdContentLoading = true)
            repository.createCommunityTopic(name.trim(), groupId, description.trim()).fold(
                onSuccess = { topic ->
                    val current = _communityState.value
                    val tag = CommunityTag(id = topic.id, name = topic.name, color = "red")
                    val nextGroups = current.config.groups.map { group -> if (group.id == groupId) group.copy(tags = (group.tags + tag).distinctBy { it.id }) else group }
                    val nextTopics = current.topics.map { group -> if (group.id == groupId) group.copy(tags = (group.tags + tag).distinctBy { it.id }) else group }
                    _communityState.value = current.copy(
                        config = current.config.copy(groups = nextGroups, userTopics = (current.config.userTopics + topic).distinctBy { it.id }),
                        topics = nextTopics,
                        createdContent = current.createdContent.copy(topics = (current.createdContent.topics + topic).distinctBy { it.id }),
                        createdContentLoading = false,
                        createdContentError = null
                    )
                    showGlobalMessage("话题创建成功")
                    done(true)
                },
                onFailure = { error ->
                    val message = if (error.message?.contains("404") == true) "服务端社区模块尚未更新，请部署最新服务端后再试" else (error.message ?: "话题创建失败")
                    _communityState.value = _communityState.value.copy(createdContentLoading = false, createdContentError = message)
                    showGlobalMessage(message)
                    done(false)
                }
            )
        }
    }

    fun updateCommunityTopic(topicId: String, name: String, groupId: String, description: String, done: (Boolean) -> Unit = {}) {
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后编辑话题"); done(false); return }
        viewModelScope.launch {
            _communityState.value = _communityState.value.copy(createdContentLoading = true)
            repository.updateCommunityTopic(topicId, name.trim(), groupId, description.trim()).fold(
                onSuccess = { topic ->
                    val current = _communityState.value
                    val old = current.config.userTopics.firstOrNull { it.id == topicId } ?: current.createdContent.topics.firstOrNull { it.id == topicId }
                    val merged = topic.copy(postCount = topic.postCount.takeIf { it > 0 } ?: old?.postCount ?: 0)
                    val tag = CommunityTag(id = merged.id, name = merged.name, color = "red")
                    fun updateGroups(groups: List<CommunityTopic>): List<CommunityTopic> = groups.map { group ->
                        val without = group.copy(tags = group.tags.filterNot { it.id == topicId })
                        if (group.id == merged.groupId) without.copy(tags = (without.tags + tag).distinctBy { it.id }) else without
                    }
                    _communityState.value = current.copy(
                        config = current.config.copy(groups = updateGroups(current.config.groups), userTopics = current.config.userTopics.map { if (it.id == topicId) merged else it }),
                        topics = updateGroups(current.topics),
                        createdContent = current.createdContent.copy(topics = current.createdContent.topics.map { if (it.id == topicId) merged else it }),
                        createdContentLoading = false,
                        createdContentError = null
                    )
                    showGlobalMessage("话题资料已更新")
                    done(true)
                },
                onFailure = { error ->
                    val message = if (error.message?.contains("404") == true) "服务端社区模块尚未更新，请部署最新服务端后再试" else (error.message ?: "话题更新失败")
                    _communityState.value = _communityState.value.copy(createdContentLoading = false, createdContentError = message)
                    showGlobalMessage(message)
                    done(false)
                }
            )
        }
    }

    fun deleteCommunityGroup(groupId: String, done: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCommunityGroup(groupId).fold(
                onSuccess = {
                    val current = _communityState.value
                    val deletedTopicIds = current.config.userTopics.filter { it.groupId == groupId }.map { it.id }.toSet()
                    _communityState.value = current.copy(
                        config = current.config.copy(
                            groups = current.config.groups.filterNot { it.id == groupId },
                            userTopics = current.config.userTopics.filterNot { it.groupId == groupId }
                        ),
                        topics = current.topics.filterNot { it.id == groupId }.map { group -> group.copy(tags = group.tags.filterNot { it.id in deletedTopicIds }) },
                        createdContent = current.createdContent.copy(
                            groups = current.createdContent.groups.filterNot { it.id == groupId },
                            topics = current.createdContent.topics.filterNot { it.groupId == groupId }
                        )
                    )
                    showGlobalMessage("圈子已删除")
                    done(true)
                },
                onFailure = { error -> showGlobalMessage(if (error.message?.contains("404") == true) "服务端社区模块尚未更新，请部署最新服务端后再试" else (error.message ?: "圈子删除失败")); done(false) }
            )
        }
    }

    fun deleteCommunityTopic(topicId: String, done: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCommunityTopic(topicId).fold(
                onSuccess = {
                    val current = _communityState.value
                    val groups = current.config.groups.map { group -> group.copy(tags = group.tags.filterNot { it.id == topicId }) }
                    val topics = current.topics.map { group -> group.copy(tags = group.tags.filterNot { it.id == topicId }) }
                    _communityState.value = current.copy(
                        config = current.config.copy(groups = groups, userTopics = current.config.userTopics.filterNot { it.id == topicId }),
                        topics = topics,
                        createdContent = current.createdContent.copy(topics = current.createdContent.topics.filterNot { it.id == topicId })
                    )
                    showGlobalMessage("话题已删除")
                    done(true)
                },
                onFailure = { error -> showGlobalMessage(if (error.message?.contains("404") == true) "服务端社区模块尚未更新，请部署最新服务端后再试" else (error.message ?: "话题删除失败")); done(false) }
            )
        }
    }

    fun loadCommunityRelations(userId: String, relation: String) {
        if (userId.isBlank() || relation !in setOf("followers", "following")) return
        viewModelScope.launch {
            _communityState.value = _communityState.value.copy(
                relationUsers = emptyList(),
                relationLoading = true,
                relationError = null,
                relationMode = relation
            )
            repository.getCommunityUsers(relation = relation, userId = userId, page = 1, pageSize = 100).fold(
                onSuccess = { result ->
                    AvatarPreloader.prefetch(result.rows.map { it.avatarUrl })
                    _communityState.value = _communityState.value.copy(
                        relationUsers = result.rows,
                        relationLoading = false,
                        relationError = null
                    )
                },
                onFailure = { error ->
                    _communityState.value = _communityState.value.copy(
                        relationLoading = false,
                        relationError = error.message ?: "用户列表加载失败"
                    )
                }
            )
        }
    }

    fun clearCommunityRelations() {
        _communityState.value = _communityState.value.copy(
            relationUsers = emptyList(),
            relationLoading = false,
            relationError = null,
            relationMode = ""
        )
    }

    fun loadCommunityGroupMembers(groupId: String) {
        val id = groupId.trim()
        if (id.isBlank()) return
        viewModelScope.launch {
            _communityState.value = _communityState.value.copy(
                groupMembers = emptyList(),
                groupMembersTotal = 0,
                groupMembersPage = 0,
                groupMembersGroupId = id,
                groupMembersLoading = true,
                groupMembersLoadingMore = false,
                groupMembersHasMore = false,
                groupMembersLoadMoreError = null,
                groupMembersError = null
            )
            repository.getCommunityGroupMembers(id, page = 1, pageSize = 100).fold(
                onSuccess = { result ->
                    AvatarPreloader.prefetch(result.rows.map { it.avatarUrl })
                    _communityState.value = _communityState.value.copy(
                        groupMembers = result.rows,
                        groupMembersTotal = result.total,
                        groupMembersPage = 1,
                        groupMembersLoading = false,
                        groupMembersLoadingMore = false,
                        groupMembersHasMore = result.rows.size.toLong() < result.total,
                        groupMembersLoadMoreError = null,
                        groupMembersError = null
                    )
                },
                onFailure = { error ->
                    val message = if (error.message?.contains("404") == true) {
                        "服务端社区模块尚未更新，请部署最新版服务端后再查看成员"
                    } else {
                        error.message ?: "成员列表加载失败"
                    }
                    _communityState.value = _communityState.value.copy(
                        groupMembersLoading = false,
                        groupMembersLoadingMore = false,
                        groupMembersHasMore = false,
                        groupMembersLoadMoreError = null,
                        groupMembersError = message
                    )
                }
            )
        }
    }

    fun loadMoreCommunityGroupMembers(groupId: String) {
        val id = groupId.trim()
        val current = _communityState.value
        if (id.isBlank() || current.groupMembersGroupId != id || current.groupMembersLoading || current.groupMembersLoadingMore || !current.groupMembersHasMore) return
        viewModelScope.launch {
            val page = current.groupMembersPage + 1
            _communityState.value = _communityState.value.copy(groupMembersLoadingMore = true, groupMembersLoadMoreError = null)
            repository.getCommunityGroupMembers(id, page = page, pageSize = 100).fold(
                onSuccess = { result ->
                    AvatarPreloader.prefetch(result.rows.map { it.avatarUrl })
                    val latest = _communityState.value
                    val merged = (latest.groupMembers + result.rows).distinctBy { it.userId }
                    _communityState.value = latest.copy(
                        groupMembers = merged,
                        groupMembersTotal = result.total,
                        groupMembersPage = page,
                        groupMembersLoadingMore = false,
                        groupMembersHasMore = merged.size.toLong() < result.total,
                        groupMembersLoadMoreError = null,
                        groupMembersError = null
                    )
                },
                onFailure = { error ->
                    _communityState.value = _communityState.value.copy(
                        groupMembersLoadingMore = false,
                        groupMembersLoadMoreError = error.message ?: "更多成员加载失败"
                    )
                }
            )
        }
    }

    fun clearCommunityGroupMembers() {
        _communityState.value = _communityState.value.copy(
            groupMembers = emptyList(),
            groupMembersTotal = 0,
            groupMembersPage = 0,
            groupMembersGroupId = "",
            groupMembersLoading = false,
            groupMembersLoadingMore = false,
            groupMembersHasMore = false,
            groupMembersLoadMoreError = null,
            groupMembersError = null
        )
    }

    fun closeCommunityPost() {
        _communityState.value = _communityState.value.copy(selectedPost = null, detailLoading = false)
    }

    fun loadCommunityUserProfile(userId: String) {
        if (userId.isBlank()) return
        viewModelScope.launch {
            _communityState.value = _communityState.value.copy(
                selectedUser = null,
                selectedUserPosts = emptyList(),
                userProfileLoading = true,
                userProfileError = null
            )
            val profileRequest = async(Dispatchers.IO) { repository.getCommunityUserProfile(userId) }
            val postsRequest = async(Dispatchers.IO) {
                repository.getCommunityFeed(userId = userId, page = 1, pageSize = 50)
            }
            val profileResult = profileRequest.await()
            val postsResult = postsRequest.await()
            profileResult.fold(
                onSuccess = { profile ->
                    val posts = postsResult.getOrNull()?.rows.orEmpty()
                    AvatarPreloader.prefetch(listOf(profile.avatarUrl) + posts.map { it.avatarUrl })
                    _communityState.value = _communityState.value.copy(
                        selectedUser = profile,
                        selectedUserPosts = posts,
                        userProfileLoading = false,
                        userProfileError = null
                    )
                },
                onFailure = { error ->
                    _communityState.value = _communityState.value.copy(
                        userProfileLoading = false,
                        userProfileError = error.message ?: "用户主页加载失败"
                    )
                }
            )
        }
    }

    fun closeCommunityUserProfile() {
        _communityState.value = _communityState.value.copy(
            selectedUser = null,
            selectedUserPosts = emptyList(),
            userProfileLoading = false,
            userProfileError = null
        )
    }

    fun publishCommunityPost(
        content: String,
        topic: String,
        imageBytes: ByteArray? = null,
        imageFileName: String = "fox-image.jpg",
        imageMimeType: String = "image/jpeg",
        onComplete: (Boolean) -> Unit = {}
    ) {
        val text = content.trim()
        if (!CloudAccountStore.isLoggedIn()) {
            showGlobalMessage("请先登录后发布帖子")
            onComplete(false)
            return
        }
        if (text.length < 2) {
            showGlobalMessage("帖子内容至少需要2个字")
            onComplete(false)
            return
        }
        if (_communityState.value.isSubmitting) return
        viewModelScope.launch {
            _communityState.value = _communityState.value.copy(isSubmitting = true)
            val imageUrlResult = if (imageBytes != null && imageBytes.isNotEmpty()) {
                repository.uploadCommunityImage(imageBytes, imageFileName, imageMimeType)
            } else Result.success(null)
            imageUrlResult.fold(
                onSuccess = { imageUrl ->
                    repository.createCommunityPost(text, topic, imageUrl = imageUrl).fold(
                        onSuccess = { post ->
                            _communityState.value = _communityState.value.copy(
                                isSubmitting = false,
                                posts = listOf(post) + _communityState.value.posts.filterNot { it.id == post.id },
                                total = _communityState.value.total + 1
                            )
                            showGlobalMessage("帖子发布成功")
                            onComplete(true)
                        },
                        onFailure = { error ->
                            _communityState.value = _communityState.value.copy(isSubmitting = false)
                            showGlobalMessage(error.message ?: "帖子发布失败")
                            onComplete(false)
                        }
                    )
                },
                onFailure = { error ->
                    _communityState.value = _communityState.value.copy(isSubmitting = false)
                    showGlobalMessage(error.message ?: "配图上传失败")
                    onComplete(false)
                }
            )
        }
    }

    fun publishCommunityPostV2(
        title: String, content: String, topic: String, uploads: List<CommunityUploadInput>, tagIds: List<String>, declarationId: String,
        linkedType: String?, linkedId: String?, linkedTitle: String?, linkedCoverUrl: String?, done: (Boolean) -> Unit
    ) {
        val state = _communityState.value
        val config = state.config.composer
        val cleanTitle = title.trim(); val cleanContent = content.trim(); val cleanTopic = topic.trim()
        fun fail(message: String) { _communityState.value = _communityState.value.copy(error = message); showGlobalMessage(message); done(false) }
        if (!CloudAccountStore.isLoggedIn()) return fail("请先登录后发布帖子")
        if (cleanContent.length < 2) return fail("帖子内容至少需要2个字")
        if (config.requireGroup && cleanTopic.isBlank()) return fail("请选择发布小组")
        if (cleanTitle.length > config.titleMax) return fail("标题不能超过${config.titleMax}字")
        if (cleanContent.length > config.contentMax) return fail("内容不能超过${config.contentMax}字")
        if (uploads.size > config.maxMediaCount) return fail("最多上传${config.maxMediaCount}个媒体文件")
        val invalid = uploads.firstOrNull { it.bytes.isEmpty() || it.bytes.size.toLong() > config.maxMediaBytes || !it.mimeType.startsWith("image/") }
        if (invalid != null) return fail("媒体仅支持图片且单个不能超过${config.maxMediaBytes / 1024 / 1024}MB")
        if (state.isSubmitting) return
        viewModelScope.launch {
            _communityState.value = _communityState.value.copy(isSubmitting = true, error = null)
            val urls = mutableListOf<String>()
            for (upload in uploads) {
                val result = repository.uploadCommunityImage(upload.bytes, upload.fileName, upload.mimeType)
                if (result.isFailure) {
                    _communityState.value = _communityState.value.copy(isSubmitting = false, error = result.exceptionOrNull()?.message ?: "媒体上传失败")
                    showGlobalMessage(_communityState.value.error ?: "媒体上传失败"); done(false); return@launch
                }
                urls += result.getOrThrow()
            }
            repository.createCommunityPost(cleanContent, cleanTopic, title = cleanTitle, mediaUrls = urls, tagIds = tagIds, declarationId = declarationId, linkedType = linkedType, linkedId = linkedId, linkedTitle = linkedTitle, linkedCoverUrl = linkedCoverUrl).fold(
                onSuccess = { post ->
                    _communityState.value = _communityState.value.copy(isSubmitting = false, posts = listOf(post) + _communityState.value.posts.filterNot { it.id == post.id }, total = _communityState.value.total + 1)
                    showGlobalMessage("帖子发布成功"); done(true)
                },
                onFailure = { error -> _communityState.value = _communityState.value.copy(isSubmitting = false, error = error.message ?: "帖子发布失败"); showGlobalMessage(_communityState.value.error ?: "帖子发布失败"); done(false) }
            )
        }
    }

    fun toggleCommunityLike(postId: String) {
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后点赞"); return }
        viewModelScope.launch {
            repository.likeCommunityPost(postId).fold(
                onSuccess = { result ->
                    fun update(post: CommunityPost): CommunityPost = if (post.id == result.postId) {
                        post.copy(liked = result.liked, likeCount = result.likeCount)
                    } else post
                    _communityState.value = _communityState.value.copy(
                        posts = _communityState.value.posts.map(::update),
                        searchPosts = _communityState.value.searchPosts.map(::update),
                        selectedPost = _communityState.value.selectedPost?.let(::update),
                        selectedUserPosts = _communityState.value.selectedUserPosts.map(::update)
                    )
                },
                onFailure = { showGlobalMessage(it.message ?: "点赞失败") }
            )
        }
    }

    fun toggleCommunityReplyLike(replyId: String) {
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后点赞"); return }
        viewModelScope.launch {
            repository.likeCommunityReply(replyId).fold(
                onSuccess = { result ->
                    fun update(post: CommunityPost): CommunityPost = post.copy(
                        replies = post.replies.map { reply ->
                            if (reply.id == result.replyId) reply.copy(liked = result.liked, likeCount = result.likeCount) else reply
                        }
                    )
                    val current = _communityState.value
                    _communityState.value = current.copy(
                        posts = current.posts.map(::update),
                        searchPosts = current.searchPosts.map(::update),
                        selectedUserPosts = current.selectedUserPosts.map(::update),
                        selectedPost = current.selectedPost?.let(::update)
                    )
                },
                onFailure = { showGlobalMessage(it.message ?: "回复点赞失败") }
            )
        }
    }

    fun toggleCommunityBookmark(postId: String) {
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后收藏"); return }
        viewModelScope.launch { repository.bookmarkCommunityPost(postId).fold(
            onSuccess = { result ->
                fun update(post: CommunityPost) = if (post.id == result.postId) post.copy(collected = result.collected, collectCount = result.collectCount) else post
                _communityState.value = _communityState.value.copy(posts = _communityState.value.posts.map(::update), searchPosts = _communityState.value.searchPosts.map(::update), selectedPost = _communityState.value.selectedPost?.let(::update), selectedUserPosts = _communityState.value.selectedUserPosts.map(::update))
            }, onFailure = { showGlobalMessage(it.message ?: "收藏操作失败") }) }
    }

    fun shareCommunityPost(postId: String) {
        viewModelScope.launch { repository.shareCommunityPost(postId).fold(
            onSuccess = { result ->
                fun update(post: CommunityPost) = if (post.id == result.postId) post.copy(shareCount = result.shareCount) else post
                _communityState.value = _communityState.value.copy(posts = _communityState.value.posts.map(::update), searchPosts = _communityState.value.searchPosts.map(::update), selectedPost = _communityState.value.selectedPost?.let(::update), selectedUserPosts = _communityState.value.selectedUserPosts.map(::update))
            }, onFailure = { showGlobalMessage(it.message ?: "分享记录失败") }) }
    }

    fun reportCommunityContent(targetType: String, targetId: String, reason: String, detail: String? = null, done: (Boolean) -> Unit = {}) {
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后举报"); done(false); return }
        if (targetType.isBlank() || targetId.isBlank() || reason.isBlank()) { showGlobalMessage("请填写举报原因"); done(false); return }
        viewModelScope.launch { repository.reportCommunityContent(targetType, targetId, reason, detail).fold(
            onSuccess = { showGlobalMessage("举报已提交"); done(true) }, onFailure = { showGlobalMessage(it.message ?: "举报提交失败"); done(false) }) }
    }

    fun toggleCommunityFollow(userId: String) {
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后关注"); return }
        viewModelScope.launch {
            repository.followCommunityUser(userId).fold(
                onSuccess = { result ->
                    fun update(post: CommunityPost): CommunityPost = if (post.userId == result.userId) {
                        post.copy(followed = result.followed)
                    } else post
                    fun updateUser(user: CommunityUserSummary): CommunityUserSummary = if (user.userId == result.userId) {
                        user.copy(
                            followed = result.followed,
                            followerCount = (user.followerCount + if (result.followed) 1 else -1).coerceAtLeast(0)
                        )
                    } else user
                    _communityState.value = _communityState.value.copy(
                        posts = _communityState.value.posts.map(::update),
                        searchPosts = _communityState.value.searchPosts.map(::update),
                        searchUsers = _communityState.value.searchUsers.map(::updateUser),
                        relationUsers = _communityState.value.relationUsers.map(::updateUser),
                        groupMembers = _communityState.value.groupMembers.map(::updateUser),
                        selectedPost = _communityState.value.selectedPost?.let(::update),
                        selectedUser = _communityState.value.selectedUser?.let { profile ->
                            if (profile.userId == result.userId) profile.copy(
                                followed = result.followed,
                                followerCount = (profile.followerCount + if (result.followed) 1 else -1).coerceAtLeast(0)
                            ) else profile
                        },
                        selectedUserPosts = _communityState.value.selectedUserPosts.map(::update)
                    )
                    showGlobalMessage(if (result.followed) "已关注" else "已取消关注")
                },
                onFailure = { showGlobalMessage(it.message ?: "关注操作失败") }
            )
        }
    }

    fun toggleCommunityGroupJoin(topicId: String, onComplete: (CommunityGroupJoinResult?) -> Unit = {}) {
        if (!CloudAccountStore.isLoggedIn()) {
            showGlobalMessage("请先登录后加入小组")
            onComplete(null)
            return
        }
        viewModelScope.launch {
            repository.toggleCommunityGroupJoin(topicId).fold(
                onSuccess = { result ->
                    fun updateGroup(topic: CommunityTopic): CommunityTopic =
                        if (topic.id == result.topicId) topic.copy(joined = result.joined, memberCount = result.memberCount) else topic
                    _communityState.value = _communityState.value.copy(
                        config = _communityState.value.config.copy(groups = _communityState.value.config.groups.map(::updateGroup)),
                        topics = _communityState.value.topics.map(::updateGroup)
                    )
                    showGlobalMessage(if (result.joined) "已加入小组" else "已退出小组")
                    onComplete(result)
                },
                onFailure = { error ->
                    showGlobalMessage(error.message ?: "小组操作失败")
                    onComplete(null)
                }
            )
        }
    }

    fun replyCommunityPost(postId: String, content: String, parentReplyId: String? = null, replyToUserId: String? = null, replyToNickname: String? = null, onComplete: (Boolean) -> Unit) {
        val text = content.trim()
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后回复"); onComplete(false); return }
        if (text.length < 2) { showGlobalMessage("回复内容至少需要2个字"); onComplete(false); return }
        viewModelScope.launch {
            repository.replyCommunityPost(postId, text, parentReplyId, replyToUserId, replyToNickname).fold(
                onSuccess = { reply ->
                    fun update(post: CommunityPost): CommunityPost = if (post.id == postId) {
                        post.copy(replyCount = post.replyCount + 1, replies = post.replies + reply)
                    } else post
                    _communityState.value = _communityState.value.copy(
                        posts = _communityState.value.posts.map(::update),
                        selectedPost = _communityState.value.selectedPost?.let(::update),
                        searchPosts = _communityState.value.searchPosts.map(::update),
                        selectedUserPosts = _communityState.value.selectedUserPosts.map(::update)
                    )
                    showGlobalMessage("回复成功")
                    onComplete(true)
                },
                onFailure = { error -> showGlobalMessage(error.message ?: "回复失败"); onComplete(false) }
            )
        }
    }

    fun replyCommunityPost(postId: String, content: String, onComplete: (Boolean) -> Unit = {}) =
        replyCommunityPost(postId, content, null, null, null, onComplete)

    fun deleteCommunityPost(postId: String) {
        viewModelScope.launch {
            repository.deleteCommunityPost(postId).fold(
                onSuccess = {
                    _communityState.value = _communityState.value.copy(
                        posts = _communityState.value.posts.filterNot { it.id == postId },
                        total = (_communityState.value.total - 1).coerceAtLeast(0),
                        selectedPost = _communityState.value.selectedPost?.takeUnless { it.id == postId }
                    )
                    showGlobalMessage("帖子已删除")
                },
                onFailure = { showGlobalMessage(it.message ?: "删除失败") }
            )
        }
    }

    fun updateCommunityPost(post: CommunityPost, title: String, content: String, onComplete: (Boolean) -> Unit = {}) {
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后编辑"); onComplete(false); return }
        if (cleanContent.length < 2) { showGlobalMessage("帖子内容至少需要2个字"); onComplete(false); return }
        viewModelScope.launch {
            repository.updateCommunityPost(
                postId = post.id,
                title = cleanTitle,
                content = cleanContent,
                topic = post.topic,
                mediaUrls = post.mediaUrls,
                tagIds = post.tagIds,
                declarationId = post.declarationId,
                linkedType = post.linkedType,
                linkedId = post.linkedId,
                linkedTitle = post.linkedTitle,
                linkedCoverUrl = post.linkedCoverUrl.orEmpty()
            ).fold(
                onSuccess = { updated ->
                    fun update(item: CommunityPost): CommunityPost = if (item.id == updated.id) updated else item
                    _communityState.value = _communityState.value.copy(
                        posts = _communityState.value.posts.map(::update),
                        searchPosts = _communityState.value.searchPosts.map(::update),
                        selectedUserPosts = _communityState.value.selectedUserPosts.map(::update),
                        selectedPost = _communityState.value.selectedPost?.let(::update)
                    )
                    showGlobalMessage("帖子已更新")
                    onComplete(true)
                },
                onFailure = { error -> showGlobalMessage(error.message ?: "帖子更新失败"); onComplete(false) }
            )
        }
    }

    fun deleteCommunityReply(replyId: String) {
        viewModelScope.launch {
            repository.deleteCommunityReply(replyId).fold(
                onSuccess = {
                    val selected = _communityState.value.selectedPost ?: return@fold
                    val updated = selected.copy(
                        replies = selected.replies.filterNot { it.id == replyId },
                        replyCount = (selected.replyCount - 1).coerceAtLeast(0)
                    )
                    _communityState.value = _communityState.value.copy(
                        selectedPost = updated,
                        posts = _communityState.value.posts.map { post ->
                            if (post.id == updated.id) post.copy(replyCount = updated.replyCount) else post
                        }
                    )
                    showGlobalMessage("回复已删除")
                },
                onFailure = { showGlobalMessage(it.message ?: "删除失败") }
            )
        }
    }

    fun updateCommunityReply(reply: CommunityReply, content: String, onComplete: (Boolean) -> Unit = {}) {
        val text = content.trim()
        if (!CloudAccountStore.isLoggedIn()) { showGlobalMessage("请先登录后编辑"); onComplete(false); return }
        if (text.length < 2) { showGlobalMessage("回复内容至少需要2个字"); onComplete(false); return }
        viewModelScope.launch {
            repository.updateCommunityReply(reply.id, text).fold(
                onSuccess = { updatedReply ->
                    val current = _communityState.value
                    val selected = current.selectedPost?.let { post ->
                        post.copy(replies = post.replies.map { if (it.id == updatedReply.id) updatedReply else it })
                    }
                    _communityState.value = current.copy(
                        selectedPost = selected,
                        posts = current.posts.map { post ->
                            if (post.id == updatedReply.postId) post.copy(replies = post.replies.map { if (it.id == updatedReply.id) updatedReply else it }) else post
                        }
                    )
                    showGlobalMessage("回复已更新")
                    onComplete(true)
                },
                onFailure = { error -> showGlobalMessage(error.message ?: "回复更新失败"); onComplete(false) }
            )
        }
    }

    fun loadUserDevices(silent: Boolean = false) {
        if (!_profileState.value.isCloudLoggedIn) return
        viewModelScope.launch {
            if (!silent) _profileState.value = _profileState.value.copy(isLoadingDevices = true, error = null)
            repository.getUserDevices().fold(
                onSuccess = { payload ->
                    _profileState.value = _profileState.value.copy(devicePayload = payload, isLoadingDevices = false)
                },
                onFailure = { e ->
                    _profileState.value = _profileState.value.copy(isLoadingDevices = false, error = e.message ?: "设备列表加载失败")
                }
            )
        }
    }

    fun removeUserDevice(deviceId: String) {
        val id = deviceId.trim()
        if (id.isBlank()) return
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoadingDevices = true, error = null, message = null)
            repository.kickUserDevice(id).fold(
                onSuccess = { payload ->
                    _profileState.value = _profileState.value.copy(devicePayload = payload, isLoadingDevices = false, message = "设备已移除")
                },
                onFailure = { e ->
                    _profileState.value = _profileState.value.copy(isLoadingDevices = false, error = e.message ?: "设备移除失败")
                }
            )
        }
    }

    fun loadUserMessages(silent: Boolean = false) {
        if (!CloudAccountStore.isLoggedIn()) {
            _profileState.value = _profileState.value.copy(
                isLoadingMessages = false,
                messagesLoadCompleted = true,
                messagesError = "请先登录"
            )
            return
        }
        if (_profileState.value.isLoadingMessages) return
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isLoadingMessages = true, messagesError = null)
            val unreadRequest = async(Dispatchers.IO) { repository.getUserMessageUnreadCount() }
            val messagesRequest = async(Dispatchers.IO) { repository.getUserMessages(page = 1, pageSize = 50) }
            val unreadResult = unreadRequest.await()
            messagesRequest.await().fold(
                onSuccess = { page ->
                    AvatarPreloader.prefetch(page.rows.map { it.fromAvatarUrl })
                    val unread = unreadResult.getOrNull()?.unread ?: page.rows.count { it.unread }
                    _profileState.value = _profileState.value.copy(
                        messages = page.rows,
                        unreadMessageCount = unread,
                        isLoadingMessages = false,
                        messagesLoadCompleted = true,
                        messagesError = null
                    )
                    if (!silent) showGlobalMessage("消息已刷新")
                },
                onFailure = { e ->
                    val message = e.message ?: "消息加载失败"
                    _profileState.value = _profileState.value.copy(
                        isLoadingMessages = false,
                        messagesLoadCompleted = true,
                        messagesError = message
                    )
                    if (!silent) showGlobalMessage(message)
                }
            )
        }
    }

    fun markMessageRead(messageId: String? = null, all: Boolean = false) {
        if (!CloudAccountStore.isLoggedIn()) return
        viewModelScope.launch {
            repository.markUserMessagesRead(messageId = messageId, all = all).onSuccess { result ->
                val updated = if (all) {
                    _profileState.value.messages.map { it.copy(readAt = System.currentTimeMillis() / 1000L) }
                } else {
                    _profileState.value.messages.map { message ->
                        if (message.id == messageId) message.copy(readAt = System.currentTimeMillis() / 1000L) else message
                    }
                }
                _profileState.value = _profileState.value.copy(messages = updated, unreadMessageCount = result.unread)
            }
        }
    }


    /**
     * Activity 生命周期入口。后台不允许继续执行首页补偿请求或订单轮询；回到前台时，
     * 只有确实存在待支付订单才恢复短时轮询，普通登录用户不会产生周期请求。
     */
    fun setAppForeground(isForeground: Boolean) {
        if (appIsForeground == isForeground) return
        appIsForeground = isForeground
        if (!isForeground) {
            homeAutoRetryJob?.cancel()
            homeAutoRetryJob = null
            cancelAndClearJobs(discoveryAutoRetryJobs)
            vipStatusFastRefreshJob?.cancel()
            vipStatusFastRefreshJob = null
            return
        }

        val order = _profileState.value.lastVipOrder
        if (CloudAccountStore.isLoggedIn() && order?.isPending == true && order.orderNo.isNotBlank()) {
            startVipStatusFastRefresh()
        }
    }

    /**
     * 仅同步当前待支付订单。最多六次、递增间隔、每次一个请求；支付完成或进入后台即停止。
     */
    private fun startVipStatusFastRefresh() {
        val orderNo = _profileState.value.lastVipOrder?.orderNo.orEmpty().trim()
        if (!appIsForeground || orderNo.isBlank() || !CloudAccountStore.isLoggedIn()) return
        if (vipStatusFastRefreshJob?.isActive == true) return
        vipStatusFastRefreshJob = viewModelScope.launch {
            try {
                for (delayMs in vipOrderPollDelaysMs) {
                    delay(delayMs)
                    if (!appIsForeground || !CloudAccountStore.isLoggedIn()) return@launch
                    val result = repository.getVipOrderStatus(orderNo, sync = true).getOrNull() ?: continue
                    // A later order has superseded this poll. Its result is intentionally discarded.
                    if (_profileState.value.lastVipOrder?.orderNo != orderNo) return@launch
                    _profileState.value = _profileState.value.copy(
                        vipStatus = result.vip,
                        lastVipOrder = result,
                    )
                    if (result.isPaid) {
                        showGlobalMessage(result.message.ifBlank { "支付成功，VIP 已开通" })
                        refreshProfileCloudData(silent = true)
                        if (result.vip.isVip) closeResourcePasswordGateForVip(loadHomeIfWaiting = true)
                        return@launch
                    }
                    if (!result.isPending) return@launch
                }
            } finally {
                if (vipStatusFastRefreshJob === coroutineContext[Job]) {
                    vipStatusFastRefreshJob = null
                }
            }
        }
    }

    fun resetCertificationQuestionsForNewPage() {
        certificationLoadGeneration += 1L
        _profileState.value = _profileState.value.copy(
            certification = null,
            isLoadingCertification = true,
            error = null
        )
    }

    fun loadCertificationQuestions(silent: Boolean = false, forceRefresh: Boolean = false) {
        if (!CloudAccountStore.isLoggedIn()) return
        val generation = certificationLoadGeneration + 1L
        certificationLoadGeneration = generation
        if (forceRefresh) {
            _profileState.value = _profileState.value.copy(
                certification = null,
                isLoadingCertification = true,
                error = null
            )
        } else if (!silent) {
            _profileState.value = _profileState.value.copy(isLoadingCertification = true, error = null)
        }
        viewModelScope.launch {
            repository.getCertificationQuestions().fold(
                onSuccess = { payload ->
                    if (generation == certificationLoadGeneration) {
                        _profileState.value = _profileState.value.copy(certification = payload, isLoadingCertification = false)
                    }
                },
                onFailure = { e ->
                    if (generation == certificationLoadGeneration) {
                        _profileState.value = _profileState.value.copy(
                            certification = if (forceRefresh) null else _profileState.value.certification,
                            isLoadingCertification = false,
                            error = e.message ?: "认证题目加载失败"
                        )
                        if (!silent) showGlobalMessage(e.message ?: "认证题目加载失败")
                    }
                }
            )
        }
    }


    fun submitCertificationAnswers(
        answers: Map<String, String>,
        showMessage: Boolean = true,
        onResult: ((CertificationSubmitResult?) -> Unit)? = null
    ) {
        if (!CloudAccountStore.isLoggedIn()) {
            showGlobalMessage("请先登录后再答题认证")
            onResult?.invoke(null)
            return
        }
        viewModelScope.launch {
            // 认证题目提交只是在校验当前答案，不能复用题目加载态。
            // 如果这里把 isLoadingCertification 置为 true，答完第一题后页面会切到“正在重新抽取题目”，
            // 造成第一题后重新加载/残留刷新；提交期间保持当前题目列表不变。
            _profileState.value = _profileState.value.copy(error = null)
            repository.submitCertificationAnswers(answers).fold(
                onSuccess = { result ->
                    result.user?.let { user ->
                        val normalized = normalizeCloudUserAvatar(applyQqEmailFallback(user))
                        normalized?.let { CloudAccountStore.updateUser(it) }
                        _profileState.value = _profileState.value.copy(user = normalized ?: user)
                    }
                    if (result.passed && result.user == null) {
                        val certifiedAt = System.currentTimeMillis() / 1000L
                        val certifiedUser = _profileState.value.user?.copy(
                            isCertified = true,
                            certifiedAt = certifiedAt,
                            certificationLabel = _profileState.value.certification?.label ?: "认证用户"
                        )
                        certifiedUser?.let {
                            CloudAccountStore.updateUser(it)
                            _profileState.value = _profileState.value.copy(user = it)
                        }
                    }
                    val currentCertification = _profileState.value.certification
                    val nextCertification = if (result.passed && currentCertification != null) {
                        currentCertification.copy(
                            isCertified = true,
                            certifiedAt = result.user?.certifiedAt ?: System.currentTimeMillis() / 1000L,
                            questions = emptyList()
                        )
                    } else currentCertification
                    _profileState.value = _profileState.value.copy(
                        isLoadingCertification = false,
                        certification = nextCertification
                    )
                    if (showMessage) showGlobalMessage(if (result.passed) "认证成功，已获得认证用户标签" else "当前已答对 ${result.score}/${result.passScore}")
                    onResult?.invoke(result)
                },
                onFailure = { e ->
                    _profileState.value = _profileState.value.copy(isLoadingCertification = false, error = e.message ?: "提交认证失败")
                    if (showMessage) showGlobalMessage(e.message ?: "提交认证失败")
                    onResult?.invoke(null)
                }
            )
        }
    }

    fun uploadAvatar(fileName: String, mimeType: String, bytes: ByteArray) {
        if (!CloudAccountStore.isLoggedIn()) {
            showGlobalMessage("请先登录后再修改头像")
            return
        }
        val fingerprint = avatarFingerprint(bytes)
        val now = System.currentTimeMillis()
        if (avatarUploadInFlight) {
            showGlobalMessage("头像正在上传，请稍候")
            return
        }
        if (fingerprint == lastAvatarUploadFingerprint && now - lastAvatarUploadAt < 30_000L) {
            // Android 的相册/文件选择器在页面重建或快速返回时可能重放同一次选择结果。
            // 同一张图片 30 秒内重复回调不再重新上传，避免服务端反复生成新头像 URL、客户端缓存连续失效。
            showGlobalMessage("头像已更新")
            return
        }
        avatarUploadInFlight = true
        viewModelScope.launch {
            _profileState.value = _profileState.value.copy(isAvatarUploading = true, error = null, message = null)
            repository.uploadAvatar(fileName, mimeType, bytes).fold(
                onSuccess = { result ->
                    lastAvatarUploadFingerprint = fingerprint
                    lastAvatarUploadAt = System.currentTimeMillis()
                    val remoteAvatarUrl = normalizeAvatarUrl(result.avatarUrl)
                    val rawAvatarUrl = normalizeAvatarUrl(result.rawAvatarUrl)
                    val avatarUrl = rawAvatarUrl ?: remoteAvatarUrl
                    AvatarPreloader.prefetch(avatarUrl)
                    val baseUser = normalizeCloudUserAvatar(result.user ?: _profileState.value.user)
                    val existingRawAvatarUrl = baseUser?.rawAvatarUrl
                    val user = when {
                        !avatarUrl.isNullOrBlank() -> baseUser?.copy(avatarUrl = avatarUrl, avatar = avatarUrl, rawAvatarUrl = rawAvatarUrl ?: existingRawAvatarUrl)
                        !remoteAvatarUrl.isNullOrBlank() -> baseUser?.copy(avatarUrl = remoteAvatarUrl, avatar = remoteAvatarUrl, rawAvatarUrl = rawAvatarUrl ?: existingRawAvatarUrl)
                        result.user != null -> baseUser
                        else -> normalizeCloudUserAvatar(_profileState.value.user)
                    }
                    user?.let { CloudAccountStore.updateUser(it) }
                    _profileState.value = _profileState.value.copy(
                        user = user,
                        avatarVersion = System.currentTimeMillis(),
                        isAvatarUploading = false,
                        message = "头像已更新"
                    )
                    refreshProfileCloudData(silent = true)
                    showGlobalMessage("头像已更新")
                },
                onFailure = { e ->
                    val msg = e.message ?: "头像上传失败"
                    _profileState.value = _profileState.value.copy(isAvatarUploading = false, error = msg)
                    showGlobalMessage(msg)
                }
            )
            avatarUploadInFlight = false
        }
    }


    private fun normalizeSearchText(value: String): String =
        value.lowercase()
            .replace(Regex("[\\s\\p{P}\\p{S}]+"), "")
            .trim()

    private fun searchTerms(keyword: String): List<String> =
        keyword.lowercase()
            .split(Regex("[\\s\\p{P}\\p{S}]+"))
            .map(::normalizeSearchText)
            .filter { it.isNotBlank() }
            .distinct()

    private fun relevanceScore(
        keyword: String,
        title: String,
        author: String = "",
        labels: List<String> = emptyList(),
        description: String = "",
        popularity: Long = 0
    ): Long {
        val key = normalizeSearchText(keyword)
        if (key.isBlank()) return 0
        val normalizedTitle = normalizeSearchText(title)
        val normalizedAuthor = normalizeSearchText(author)
        val normalizedLabels = labels.map(::normalizeSearchText)
        val normalizedDescription = normalizeSearchText(description)
        val titleMatchIndex = normalizedTitle.indexOf(key)
        val authorMatchIndex = normalizedAuthor.indexOf(key)
        val labelMatchIndex = normalizedLabels.map { it.indexOf(key) }.filter { it >= 0 }.minOrNull() ?: -1
        val descriptionMatchIndex = normalizedDescription.indexOf(key)

        var score = when {
            normalizedTitle == key -> 1_000_000L
            normalizedTitle.startsWith(key) -> 850_000L
            titleMatchIndex >= 0 -> 700_000L - titleMatchIndex.coerceAtMost(10_000)
            key.length >= 2 && key.contains(normalizedTitle) && normalizedTitle.isNotBlank() -> 620_000L
            normalizedAuthor == key -> 560_000L
            normalizedAuthor.startsWith(key) -> 500_000L
            authorMatchIndex >= 0 -> 440_000L - authorMatchIndex.coerceAtMost(10_000)
            normalizedLabels.any { it == key } -> 400_000L
            labelMatchIndex >= 0 -> 340_000L - labelMatchIndex.coerceAtMost(10_000)
            descriptionMatchIndex >= 0 -> 180_000L - descriptionMatchIndex.coerceAtMost(10_000)
            else -> 0L
        }
        val terms = searchTerms(keyword)
        if (terms.size > 1) {
            val searchable = normalizedTitle + normalizedAuthor + normalizedLabels.joinToString("") + normalizedDescription
            score += terms.count(searchable::contains) * 20_000L
            score += terms.count(normalizedTitle::contains) * 30_000L
        }
        // Popularity only breaks ties between similarly relevant items; it can never outrank a better text match.
        return score + kotlin.math.log10(popularity.coerceAtLeast(0).toDouble() + 1.0).times(1_000).toLong()
    }

    private fun rankDramaResults(items: List<DramaItem>, keyword: String): List<DramaItem> =
        items.withIndex().sortedWith(
            compareByDescending<IndexedValue<DramaItem>> {
                relevanceScore(
                    keyword = keyword,
                    title = it.value.name,
                    author = it.value.authorName.orEmpty(),
                    labels = it.value.dramaLabelNameList.orEmpty(),
                    description = it.value.synopsis.orEmpty(),
                    popularity = it.value.playNum + it.value.collectNum
                )
            }.thenBy { it.index }
        ).map { it.value }

    private fun rankBookResults(items: List<BookItem>, keyword: String): List<BookItem> =
        items.withIndex().sortedWith(
            compareByDescending<IndexedValue<BookItem>> {
                relevanceScore(
                    keyword = keyword,
                    title = it.value.bookName,
                    author = it.value.authorName,
                    labels = listOf(it.value.categoryName),
                    description = it.value.bookDesc,
                    popularity = it.value.visitCount
                )
            }.thenBy { it.index }
        ).map { it.value }

    private fun BookItem.matchesBookKeyword(keyword: String): Boolean {
        val key = normalizeSearchText(keyword)
        if (key.isBlank()) return true
        val name = normalizeSearchText(bookName)
        val haystack = normalizeSearchText(
            listOf(bookName, authorName, bookDesc, categoryName).joinToString(" ")
        )
        return haystack.contains(key) || (name.isNotBlank() && key.contains(name))
    }

    fun search(keyword: String, target: SearchTarget = _searchState.value.target) {
        val trimmed = keyword.trim()
        if (trimmed.isBlank()) {
            clearSearch(target)
            return
        }
        val searchKey = "${target.name}:${trimmed.lowercase()}"
        recentSearches[searchKey]?.let { cached ->
            val current = _searchState.value
            _searchState.value = cached.copy(
                items = if (target == SearchTarget.Drama) rankDramaResults(cached.items, trimmed) else cached.items,
                comicItems = if (target == SearchTarget.Comic) rankDramaResults(cached.comicItems, trimmed) else cached.comicItems,
                bookItems = if (target == SearchTarget.Book) rankBookResults(cached.bookItems, trimmed) else cached.bookItems,
                hotKeywords = current.hotKeywords,
                isHotSearchLoading = current.isHotSearchLoading,
                isHotSearchLoaded = current.isHotSearchLoaded
            )
            viewModelScope.launch(Dispatchers.IO) { repository.trackSearch(trimmed) }
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val currentSearchState = _searchState.value
            _searchState.value = SearchUiState(
                hasSearched = true,
                isLoading = true,
                keyword = trimmed,
                target = target,
                hotKeywords = currentSearchState.hotKeywords,
                isHotSearchLoading = currentSearchState.isHotSearchLoading,
                isHotSearchLoaded = currentSearchState.isHotSearchLoaded
            )
            try {
                launch(Dispatchers.IO) { repository.trackSearch(trimmed) }
                loadHotSearch()
                when (target) {
                    SearchTarget.Drama -> repository.searchDrama(trimmed, page = 1).fold(
                        onSuccess = { data ->
                            _searchState.value = SearchUiState(
                                hasSearched = true,
                                isLoading = false,
                                keyword = trimmed,
                                target = target,
                                items = rankDramaResults(data.rows, trimmed),
                                total = data.total,
                                hotKeywords = _searchState.value.hotKeywords,
                                isHotSearchLoading = _searchState.value.isHotSearchLoading,
                                isHotSearchLoaded = _searchState.value.isHotSearchLoaded
                            )
                        },
                        onFailure = { e ->
                            _searchState.value = SearchUiState(
                                hasSearched = true,
                                isLoading = false,
                                keyword = trimmed,
                                target = target,
                                error = e.message ?: "搜索失败",
                                hotKeywords = _searchState.value.hotKeywords,
                                isHotSearchLoading = _searchState.value.isHotSearchLoading,
                                isHotSearchLoaded = _searchState.value.isHotSearchLoaded
                            )
                        }
                    )
                    SearchTarget.Comic -> repository.getComicList(page = 1, pageSize = 100, keyword = trimmed).fold(
                        onSuccess = { data ->
                            val comics = data.rows.filter { item ->
                                item.name.contains(trimmed, ignoreCase = true) || item.synopsis.orEmpty().contains(trimmed, ignoreCase = true)
                            }.ifEmpty { data.rows }.let { rankDramaResults(it, trimmed) }
                            _searchState.value = SearchUiState(
                                hasSearched = true,
                                isLoading = false,
                                keyword = trimmed,
                                target = target,
                                comicItems = comics,
                                total = comics.size.toLong(),
                                hotKeywords = _searchState.value.hotKeywords,
                                isHotSearchLoading = _searchState.value.isHotSearchLoading,
                                isHotSearchLoaded = _searchState.value.isHotSearchLoaded
                            )
                        },
                        onFailure = { e ->
                            _searchState.value = SearchUiState(
                                hasSearched = true,
                                isLoading = false,
                                keyword = trimmed,
                                target = target,
                                error = e.message ?: "搜索失败",
                                hotKeywords = _searchState.value.hotKeywords,
                                isHotSearchLoading = _searchState.value.isHotSearchLoading,
                                isHotSearchLoaded = _searchState.value.isHotSearchLoaded
                            )
                        }
                    )
                    SearchTarget.Book -> {
                        repository.getBookList(page = 1, pageSize = 100, keyword = trimmed).fold(
                            onSuccess = { data ->
                                val books = data.rows.filter { it.matchesBookKeyword(trimmed) }.ifEmpty { data.rows }
                                // If the server has not deployed keyword filtering yet, reuse the already visible
                                // discovery page instead of downloading the entire catalog page by page.
                                val resolved = books.ifEmpty {
                                    _bookListState.value.items.filter { it.matchesBookKeyword(trimmed) }
                                }.let { rankBookResults(it, trimmed) }
                            _searchState.value = SearchUiState(
                                hasSearched = true,
                                isLoading = false,
                                keyword = trimmed,
                                target = target,
                                    bookItems = resolved,
                                    total = resolved.size.toLong(),
                                hotKeywords = _searchState.value.hotKeywords,
                                isHotSearchLoading = _searchState.value.isHotSearchLoading,
                                isHotSearchLoaded = _searchState.value.isHotSearchLoaded
                            )
                            },
                            onFailure = { e ->
                                val localMatches = rankBookResults(
                                    _bookListState.value.items.filter { it.matchesBookKeyword(trimmed) },
                                    trimmed
                                )
                            _searchState.value = SearchUiState(
                                hasSearched = true,
                                isLoading = false,
                                keyword = trimmed,
                                target = target,
                                    bookItems = localMatches,
                                    total = localMatches.size.toLong(),
                                    error = e.message?.takeIf { localMatches.isEmpty() },
                                hotKeywords = _searchState.value.hotKeywords,
                                isHotSearchLoading = _searchState.value.isHotSearchLoading,
                                isHotSearchLoaded = _searchState.value.isHotSearchLoaded
                            )
                            }
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _searchState.value = SearchUiState(
                    hasSearched = true,
                    isLoading = false,
                    keyword = trimmed,
                    target = target,
                    error = e.message ?: "搜索失败",
                    hotKeywords = _searchState.value.hotKeywords,
                    isHotSearchLoading = _searchState.value.isHotSearchLoading,
                    isHotSearchLoaded = _searchState.value.isHotSearchLoaded
                )
            } finally {
                val completed = _searchState.value
                if (completed.keyword == trimmed && completed.target == target && !completed.isLoading && completed.error == null) {
                    recentSearches[searchKey] = completed
                }
            }
        }
    }

    fun clearSearch(target: SearchTarget = _searchState.value.target) {
        val current = _searchState.value
        _searchState.value = SearchUiState(
            target = target,
            hotKeywords = current.hotKeywords,
            isHotSearchLoading = current.isHotSearchLoading,
            isHotSearchLoaded = current.isHotSearchLoaded
        )
    }

    /** Drops every source-dependent comic snapshot before loading the newly selected source. */
    fun onComicSourceChanged() {
        comicDetailJob?.cancel()
        comicSeriesJob?.cancel()
        comicSeriesWarmupJob?.cancel()
        recentSearches.clear()
        comicSeriesDetailCache.clear()
        comicSeriesPrefetching.clear()
        _comicDetailState.value = ComicDetailUiState()
    }

    fun refreshList() {
        val state = _listState.value
        loadDramaList(keyword = state.keyword, refresh = true, classId = state.classId, classesname = state.classesname, labelId = state.labelId, tag = state.tag)
    }

    fun loadMore() {
        if (!_listState.value.isLoadingMore && !_listState.value.isLoading) {
            val state = _listState.value
            loadDramaList(keyword = state.keyword, classId = state.classId, classesname = state.classesname, labelId = state.labelId, tag = state.tag)
        }
    }

    fun loadMoreComic() {
        val state = _comicListState.value
        if (!state.isLoading && (state.total <= 0 || state.items.size < state.total)) {
            loadComicList(keyword = state.keyword, classId = state.classId, classesname = state.classesname, labelId = state.labelId)
        }
    }

    fun loadMoreBook() {
        val state = _bookListState.value
        if (!state.isLoading && (state.total <= 0 || state.items.size < state.total)) {
            loadBookList(keyword = state.keyword, categoryId = state.categoryId, categoryName = state.categoryName)
        }
    }
}
