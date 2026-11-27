package com.miaowufm.player

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.Manifest
import android.app.Activity
import android.graphics.Color as AndroidColor
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.miaowufm.player.data.auth.CloudAccountStore
import com.miaowufm.player.data.auth.AppControlStore
import com.miaowufm.player.data.repo.MiaoWuRepository
import com.miaowufm.player.data.cache.StartupSplashCacheStore
import com.miaowufm.player.config.AppFeatureVisibility
import com.miaowufm.player.download.AudioDownloadManager
import com.miaowufm.player.download.OfflineContentManager
import com.miaowufm.player.download.OfflineContentType
import com.miaowufm.player.download.DownloadStatus
import com.miaowufm.player.download.OfflineContentTask
import com.miaowufm.player.ui.AppControlUiState
import com.miaowufm.player.ui.BackendUiState
import com.miaowufm.player.data.model.NetworkDialogConfig
import com.miaowufm.player.data.model.MaintenanceConfig
import com.miaowufm.player.data.model.SplashConfig
import com.miaowufm.player.data.model.SplashItem
import com.miaowufm.player.data.model.isVideoSplash
import com.miaowufm.player.data.model.ResourcePasswordConfig
import com.miaowufm.player.data.model.DramaItem
import com.miaowufm.player.data.model.HomeContentChannel
import com.miaowufm.player.data.model.LibraryContentKind
import com.miaowufm.player.data.model.homeContentChannel
import com.miaowufm.player.data.model.libraryContentKind
import com.miaowufm.player.data.model.BookItem
import com.miaowufm.player.player.AudioPlayerManager
import com.miaowufm.player.notification.PlaybackNotificationService
import com.miaowufm.player.ui.MiaoWuFMTheme
import com.miaowufm.player.ui.miaowuUsesDarkTheme
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import com.miaowufm.player.ui.LocalGlobalSnackbarHost
import com.miaowufm.player.ui.GlobalLoadingOverlayState
import com.miaowufm.player.ui.LocalGlobalLoadingOverlay
import com.miaowufm.player.ui.MainViewModel
import com.miaowufm.player.ui.SearchTarget
import com.miaowufm.player.ui.detail.DramaDetailScreen
import com.miaowufm.player.ui.download.DownloadListScreen
import com.miaowufm.player.ui.book.BookListScreen
import com.miaowufm.player.ui.book.BookReaderScreen
import com.miaowufm.player.ui.book.BookDetailScreen
import com.miaowufm.player.ui.comic.ComicListScreen
import com.miaowufm.player.ui.comic.ComicDetailScreen
import com.miaowufm.player.ui.comic.ComicReaderScreen
import com.miaowufm.player.ui.comic.ComicSourceSettingsPage
import com.miaowufm.player.ui.comic.ThirdPartyComicHubPage
import com.miaowufm.player.data.comic.ComicSourceManager
import com.miaowufm.player.ui.list.DramaListScreen
import com.miaowufm.player.ui.list.FoxHubScreen
import com.miaowufm.player.ui.list.CommunityUserPage
import com.miaowufm.player.ui.list.HomeScreen
import com.miaowufm.player.ui.list.SearchScreen
import com.miaowufm.player.ui.player.FullPlayerScreen
import com.miaowufm.player.ui.player.MiniPlayerBar
import com.miaowufm.player.ui.profile.ProfileScreen
import com.miaowufm.player.ui.dialog.UpdateCatStyleDialog
import com.miaowufm.player.ui.profile.ResourceAuthorizationPage
import com.miaowufm.player.ui.profile.CloudLoginPage
import com.miaowufm.player.ui.profile.CloudRegisterPage
import com.miaowufm.player.ui.profile.NetworkFailurePage
import com.miaowufm.player.ui.profile.NetworkDiagnosticsPage
import com.miaowufm.player.ui.profile.EnvironmentDiagnosticsPage
import com.miaowufm.player.ui.profile.ContactPage
import com.miaowufm.player.ui.profile.SettingsPage
import com.miaowufm.player.ui.profile.LanWebSettingsPage
import com.miaowufm.player.ui.profile.CoinShopPage
import com.miaowufm.player.ui.profile.UpdateLogsPage
import com.miaowufm.player.ui.profile.MyDevicesPage
import com.miaowufm.player.ui.profile.MessageCenterPage
import com.miaowufm.player.ui.profile.MessageDetailPage
import com.miaowufm.player.ui.profile.VipCenterPage
import com.miaowufm.player.ui.reader.ReaderVolumeKeyPageTurnDispatcher
import com.miaowufm.player.ui.profile.ChasingPage
import com.miaowufm.player.ui.profile.LocalNovelReaderRoute
import com.miaowufm.player.ui.profile.FavoriteListPage
import com.miaowufm.player.ui.profile.InvitePage
import com.miaowufm.player.ui.profile.CertificationPage
import com.miaowufm.player.ui.profile.PlaybackHistoryPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import com.miaowufm.player.ui.tab.PlaceholderScreen
import com.miaowufm.player.ui.appDialogContainerColor
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppAlertDialog
import com.miaowufm.player.ui.common.AppDialogTextAction
import com.miaowufm.player.ui.common.AppDialogButtonRow
import com.miaowufm.player.ui.common.AppTextButton
import com.miaowufm.player.ui.common.AppDialogPrimaryButton
import com.miaowufm.player.ui.common.AppDialogSecondaryButton
import com.miaowufm.player.ui.common.AppDialogScrollableText
import com.miaowufm.player.ui.common.AppDownloadProgressBar
import com.miaowufm.player.ui.common.AppSingleLineActionButton
import com.miaowufm.player.ui.common.AppTextField
import com.miaowufm.player.ui.common.AppPasswordTextField
import com.miaowufm.player.ui.common.AppPlainIconButton
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuLoadingIndicator
import com.miaowufm.player.ui.common.FanjiaoGlobalLoadingHost
import com.miaowufm.player.ui.common.FanjiaoLoadingOverlay
import com.miaowufm.player.ui.common.MiaoWuLoadingPageMessage
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieClipSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.value.LottieFrameInfo
import androidx.compose.ui.graphics.toArgb
import com.miaowufm.player.ui.common.MiaoWuPageLoadingSize
import com.miaowufm.player.ui.common.AppLoadingPage
import com.miaowufm.player.ui.common.MiaoWuMotion
import com.miaowufm.player.ui.common.appStandardPageEnterTransition
import com.miaowufm.player.ui.common.appStandardPageExitTransition
import com.miaowufm.player.ui.common.AppRecommendationItem
import com.miaowufm.player.ui.common.appSilentClickable
import com.miaowufm.player.update.AppUpdateDownloader
import com.miaowufm.player.update.UpdateDownloadStatus
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.miaowufm.player.ui.common.AppGlobalDialog
import com.miaowufm.player.ui.common.AppGlobalDialogHost
import com.miaowufm.player.ui.common.AppPageCoverHost

private fun DramaItem.isComicContent(): Boolean =
    ComicSourceManager.isExternalContent(dramaId) || libraryContentKind() == LibraryContentKind.COMIC

private fun DramaItem.isDramaContent(): Boolean =
    !ComicSourceManager.isExternalContent(dramaId) && libraryContentKind() == LibraryContentKind.DRAMA

private fun recommendDramaItems(
    currentId: String,
    currentLabels: List<String>,
    favorites: List<DramaItem>,
    historyIds: List<String>,
    candidates: List<DramaItem>,
    comic: Boolean
): List<AppRecommendationItem> {
    val favoriteItems = favorites.filter { if (comic) it.isComicContent() else it.isDramaContent() }
    val favoriteIds = favoriteItems.map { it.dramaId }.filter { it.isNotBlank() }.toSet()
    val historyIdSet = historyIds.filter { it.isNotBlank() }.toSet()
    val rotationBucket = System.currentTimeMillis() / (6L * 60L * 60L * 1000L)
    val historyWeights = historyIds.filter { it.isNotBlank() }.distinct().withIndex()
        .associate { it.value to (historyIds.size - it.index).coerceAtLeast(1) }
    val labelWeights = linkedMapOf<String, Int>()
    currentLabels.map { it.trim() }.filter { it.isNotBlank() }.forEach { labelWeights[it] = (labelWeights[it] ?: 0) + 12 }
    favoriteItems.forEachIndexed { index, item ->
        item.dramaLabelNameList.orEmpty().map { it.trim() }.filter { it.isNotBlank() }.forEach { label ->
            labelWeights[label] = (labelWeights[label] ?: 0) + (8 - index.coerceAtMost(6))
        }
    }
    // Candidates are normalized by their authoritative Home endpoint before this
    // function is called. Do not reclassify them from partial item metadata: old
    // comic rows often have neither dramaType nor a comic label.
    val pool = (candidates + favoriteItems).asSequence()
        .filter { it.dramaId.isNotBlank() && it.dramaId != currentId }
        .distinctBy { it.dramaId }
        .map { item ->
            val labelScore = item.dramaLabelNameList.orEmpty().sumOf { labelWeights[it.trim()] ?: 0 }
            val consumedPenalty = (if (item.dramaId in favoriteIds) 22 else 0) + (if (item.dramaId in historyIdSet) 14 else 0)
            val behaviorScore = (historyWeights[item.dramaId] ?: 0).coerceAtMost(8) - consumedPenalty
            val rotationScore = ((item.dramaId.hashCode().toLong() xor rotationBucket) and 0x7fffffffL).rem(19L).toInt()
            val qualityScore = (item.collectNum.coerceAtLeast(0L).toDouble().let { kotlin.math.ln1p(it) } * 3.0).toInt() +
                (item.playNum.coerceAtLeast(0L).toDouble().let { kotlin.math.ln1p(it) } * 2.0).toInt()
            item to (labelScore * 4 + behaviorScore + qualityScore + rotationScore)
        }
        .sortedByDescending { it.second }
        .toList()
    val topPool = pool.take(24).toMutableList()
    val selected = mutableListOf<DramaItem>()
    val usedPrimaryLabels = mutableMapOf<String, Int>()
    while (selected.size < 12 && topPool.isNotEmpty()) {
        val nextIndex = topPool.indices.maxByOrNull { index ->
            val item = topPool[index].first
            val primary = item.dramaLabelNameList.orEmpty().firstOrNull().orEmpty()
            topPool[index].second - (usedPrimaryLabels[primary] ?: 0) * 18
        } ?: 0
        val item = topPool.removeAt(nextIndex).first
        selected += item
        val primary = item.dramaLabelNameList.orEmpty().firstOrNull().orEmpty()
        usedPrimaryLabels[primary] = (usedPrimaryLabels[primary] ?: 0) + 1
    }
    return selected.map {
        AppRecommendationItem(
            id = it.dramaId,
            title = it.name,
            coverUrl = it.displayCoverUrl,
            meta = listOfNotNull(
                it.stateFlag?.takeIf(String::isNotBlank),
                it.dramaSeriesTotal.takeIf { count -> count > 0 }?.let { count -> "$count${if (comic) "话" else "集"}" }
            ).joinToString(" · ")
        )
    }
}

private fun recommendBookItems(
    currentId: String,
    currentCategory: String,
    favorites: List<BookItem>,
    historyIds: List<String>,
    candidates: List<BookItem>
): List<AppRecommendationItem> {
    // Gson 在上游字段显式返回 null 时，仍可能把 Kotlin 非空 String 属性写成 null。
    // 推荐流全程先 orEmpty，避免 categoryName/bookId/bookName 的 trim/isNotBlank 直接崩溃。
    val favoriteIds = favorites.map { it.bookId.orEmpty() }.filter { it.isNotBlank() }.toSet()
    val historyIdSet = historyIds.filter { it.isNotBlank() }.toSet()
    val rotationBucket = System.currentTimeMillis() / (6L * 60L * 60L * 1000L)
    val historyWeights = historyIds.filter { it.isNotBlank() }.distinct().withIndex()
        .associate { it.value to (historyIds.size - it.index).coerceAtLeast(1) }
    val categoryWeights = linkedMapOf<String, Int>()
    currentCategory.orEmpty().trim().takeIf { it.isNotBlank() }?.let { categoryWeights[it] = 12 }
    favorites.forEachIndexed { index, item ->
        item.categoryName.orEmpty().trim().takeIf { it.isNotBlank() }?.let { category ->
            categoryWeights[category] = (categoryWeights[category] ?: 0) + (8 - index.coerceAtMost(6))
        }
    }
    return (favorites + candidates).asSequence()
        .filter { item ->
            val bookId = item.bookId.orEmpty()
            bookId.isNotBlank() && bookId != currentId
        }
        .distinctBy { it.bookId.orEmpty() }
        .map { item ->
            val bookId = item.bookId.orEmpty()
            val categoryName = item.categoryName.orEmpty().trim()
            val score = (categoryWeights[categoryName] ?: 0) * 5 +
                (historyWeights[bookId] ?: 0).coerceAtMost(8) -
                (if (bookId in favoriteIds) 22 else 0) -
                (if (bookId in historyIdSet) 14 else 0) +
                (((bookId.hashCode().toLong() xor rotationBucket) and 0x7fffffffL).rem(19L).toInt()) +
                (kotlin.math.ln1p(item.visitCount.coerceAtLeast(0L).toDouble()) * 3.0).toInt()
            item to score
        }
        .sortedByDescending { it.second }
        .map { it.first }
        .take(12)
        .map {
            val categoryName = it.categoryName.orEmpty().trim()
            AppRecommendationItem(
                id = it.bookId.orEmpty(),
                title = it.bookName.orEmpty(),
                coverUrl = it.displayCoverUrl,
                meta = listOf(
                    categoryName,
                    it.indexTotal.takeIf { count -> count > 0 }?.let { count -> "${count}章" }.orEmpty()
                ).filter(String::isNotBlank).joinToString(" · ")
            )
        }
        .toList()
}

private fun shareMiaoWuContent(context: android.content.Context, title: String, contentType: String) {
    val text = "我正在喵呜FM查看$contentType《${title.ifBlank { "精彩内容" }}》"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "分享$contentType"))
}

private const val ENABLE_QQ_WX_AUTH_CALLBACKS = false

sealed class BottomTab(
    val route: String,
    val title: String,
    val pngKey: String
) {
    data object Home : BottomTab("home", "首页", "home")
    data object Dramas : BottomTab("dramas", "发现", "discover")
    data object Play : BottomTab("play", "播放", "")
    data object Comics : BottomTab("comics", "社区", "community")
    data object Books : BottomTab("books", "小说", "")
    data object Chase : BottomTab("chase", "追剧", "chase")
    data object Downloads : BottomTab("downloads", "下载", "")
    data object Profile : BottomTab("profile", "我的", "profile")
}

val bottomTabs = listOfNotNull(
    BottomTab.Home,
    BottomTab.Dramas,
    BottomTab.Chase,
    BottomTab.Comics.takeIf { AppFeatureVisibility.COMMUNITY_ENABLED },
    BottomTab.Profile
)

private object AppRoute {
    const val ProfileLogin = "profile/login"
    const val ProfileRegister = "profile/register"
    const val ProfileVip = "profile/vip"
    const val ProfileResourceAuthorization = "profile/resource-authorization"
    const val ProfileMessages = "profile/messages"
    const val ProfileMessageDetail = "profile/messages/{messageId}"
    const val CommunityUser = "community/user/{userId}"
    const val ProfileDevices = "profile/devices"
    const val ProfileUpdateLogs = "profile/update-logs"

    fun profileMessageDetail(messageId: String): String =
        "profile/messages/${Uri.encode(messageId)}"

    fun communityUser(userId: String): String =
        "community/user/${Uri.encode(userId)}"
}

private val primaryTabRoutes = bottomTabs.map { it.route }.toSet()

private val tabChromeRoutes = primaryTabRoutes + setOf(
    "profile/favorites",
    "profile/history",
    "profile/book-favorites",
    "profile/book-history"
)

private fun isDirectTabSwitch(fromRoute: String?, toRoute: String?): Boolean =
    fromRoute in tabChromeRoutes && toRoute in tabChromeRoutes



private fun completedOfflineChapterIndexes(
    tasks: List<OfflineContentTask>,
    type: OfflineContentType,
    contentId: String
): Set<Int> {
    return tasks
        .filter { it.type == type && it.contentId == contentId }
        .groupBy { it.chapterIndex }
        .filter { (_, chapterTasks) ->
            val expectedPageCount = chapterTasks
                .map { it.pageTotal }
                .filter { it > 0 }
                .maxOrNull()
                ?: chapterTasks.size
            chapterTasks.isNotEmpty() &&
                chapterTasks.size >= expectedPageCount &&
                chapterTasks.all { it.status == DownloadStatus.COMPLETED }
        }
        .keys
}

private fun activeOfflineChapterIndexes(
    tasks: List<OfflineContentTask>,
    type: OfflineContentType,
    contentId: String
): Set<Int> {
    val completed = completedOfflineChapterIndexes(tasks, type, contentId)
    return tasks
        .filter { it.type == type && it.contentId == contentId && it.chapterIndex !in completed }
        .map { it.chapterIndex }
        .toSet()
}

@Composable
private fun ComicDetailRouteContent(
    comicId: String,
    viewModel: MainViewModel,
    offlineContentTasks: List<OfflineContentTask>,
    isVip: Boolean,
    onBack: () -> Unit,
    onOpenReader: (String) -> Unit,
    onOpenVip: () -> Unit,
    onRecommendationClick: (String) -> Unit,
    onMetadataSearch: (String) -> Unit,
    onOpenSourceLogin: () -> Unit,
    onOpenSource: () -> Unit
) {
    val context = LocalContext.current
    val comicDetailState by viewModel.comicDetailState.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val homeUiState by viewModel.homeState.collectAsStateWithLifecycle()
    val comicListUiState by viewModel.comicListState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val comicFavoriteDramaIds by viewModel.cloudFavoriteDramaIds.collectAsStateWithLifecycle()
    val comicRouteReady = comicDetailState.comicId == comicId
    val comicRecommendations = remember(
        comicId,
        comicRouteReady,
        comicDetailState.detail,
        profileState.favorites,
        homeUiState.columns,
        comicListUiState.items
    ) {
        recommendDramaItems(
            currentId = comicId,
            currentLabels = comicDetailState.detail
                ?.takeIf { comicRouteReady }
                ?.dramaLabelNameList
                .orEmpty(),
            favorites = profileState.favorites,
            historyIds = profileState.comicReadHistory.map { it.comicId },
            candidates = homeUiState.columns
                .filter { it.homeContentChannel() == HomeContentChannel.COMIC }
                .flatMap { it.data.orEmpty() },
            comic = true
        )
    }

    LaunchedEffect(comicId, comicRouteReady) {
        if (comicListUiState.items.isEmpty()) {
            viewModel.loadComicList(refresh = false)
        }
        if (comicId.isNotBlank() && !comicRouteReady) {
            viewModel.loadComicDetail(comicId)
            viewModel.loadDramaSocial(comicId)
        }
    }

    val comicDownloadedChapterIndexes = completedOfflineChapterIndexes(
        offlineContentTasks,
        OfflineContentType.COMIC,
        comicId
    )
    val comicDownloadingChapterIndexes = activeOfflineChapterIndexes(
        offlineContentTasks,
        OfflineContentType.COMIC,
        comicId
    )
    val comicReadRecord = profileState.comicReadHistory.firstOrNull { it.comicId == comicId }

    ComicDetailScreen(
        detail = comicDetailState.detail.takeIf { comicRouteReady },
        seriesList = comicDetailState.seriesList.takeIf { comicRouteReady }.orEmpty(),
        currentIndex = if (comicRouteReady) comicReadRecord?.chapterIndex ?: comicDetailState.currentIndex else 0,
        isLoading = !comicRouteReady || comicDetailState.isLoading,
        error = comicDetailState.error.takeIf { comicRouteReady },
        isFavorite = comicId in comicFavoriteDramaIds,
        isVip = isVip,
        coinBalance = profileState.coinWallet.balance,
        social = detailState.dramaSocial.takeIf { it.dramaId == comicId }
            ?: com.miaowufm.player.data.model.DramaSocialState(),
        downloadedPageCount = offlineContentTasks.count {
            it.type == OfflineContentType.COMIC && it.contentId == comicId && it.status == DownloadStatus.COMPLETED
        },
        totalDownloadTaskCount = offlineContentTasks.count {
            it.type == OfflineContentType.COMIC && it.contentId == comicId
        },
        downloadedChapterIndexes = comicDownloadedChapterIndexes,
        downloadingChapterIndexes = comicDownloadingChapterIndexes,
        hasReadHistory = comicReadRecord != null,
        comments = detailState.comments,
        commentsLoading = detailState.commentsLoading,
        commentTotal = detailState.commentTotal,
        focusCommentId = detailState.postedCommentId,
        focusReplyId = detailState.postedReplyId,
        onCommentFocusConsumed = { viewModel.consumePostedCommentAnchor() },
        onBack = onBack,
        onStartRead = {
            if (comicReadRecord != null) {
                viewModel.prepareComicReaderFromHistory(comicReadRecord)
            } else {
                viewModel.selectComicChapter(0, 0)
            }
            onOpenReader(comicId)
        },
        onSelectChapter = { idx ->
            viewModel.selectComicChapter(idx)
            onOpenReader(comicId)
        },
        onRetry = { if (comicId.isNotBlank()) viewModel.loadComicDetail(comicId, force = true) },
        onToggleFavorite = { viewModel.toggleComicFavorite(comicDetailState.detail.takeIf { comicRouteReady }) },
        onTipComic = { amount -> viewModel.tipDrama(comicId, amount) },
        onOpenComments = {},
        onRefreshComments = { viewModel.loadDramaComments("comic:$comicId") },
        onSubmitComment = { content, uploads -> viewModel.addDramaComment("comic:$comicId", content, uploads) },
        onAddCommentReply = { commentId, replyId, content, uploads -> viewModel.addCommentReply(commentId, content, replyId, uploads) },
        onDeleteComment = { commentId, replyId -> viewModel.deleteDramaComment(commentId, replyId) },
        onLikeComment = { commentId, replyId -> viewModel.likeDramaComment(commentId, replyId) },
        onDownloadComic = { selectedIndexes -> viewModel.downloadComicChapters(selectedIndexes) },
        onBuyComicDownloadAccess = { selectedIndexes ->
            val detail = comicDetailState.detail.takeIf { comicRouteReady }
            val chapters = comicDetailState.seriesList.takeIf { comicRouteReady }.orEmpty()
                .let { series -> selectedIndexes.mapNotNull { index -> series.getOrNull(index) } }
            viewModel.buyComicDownloadTickets(
                comicId = detail?.dramaId.orEmpty(),
                comicName = detail?.name.orEmpty(),
                chapters = chapters
            ) { ok -> if (ok) viewModel.downloadComicChapters(selectedIndexes, coinTicketGranted = true) }
        },
        onOpenVip = onOpenVip,
        recommendations = comicRecommendations,
        onRecommendationClick = onRecommendationClick,
        onMetadataSearch = onMetadataSearch,
        showSourceLoginPrompt = ComicSourceManager.sourceForContent(comicId)
            ?.let { it.supportsWebLogin && !ComicSourceManager.hasToken(it.id) } == true,
        onOpenSourceLogin = onOpenSourceLogin,
        onOpenSource = onOpenSource,
        onShare = {
            shareMiaoWuContent(
                context,
                comicDetailState.detail?.takeIf { comicRouteReady }?.name.orEmpty(),
                "漫画"
            )
        },
        bottomContentPadding = 28.dp
    )
}

private fun lottieResourceForBottomTab(tab: BottomTab): Int = when (tab) {
    BottomTab.Home -> R.raw.main_tab_home
    BottomTab.Dramas -> R.raw.main_tab_discovery
    BottomTab.Chase -> R.raw.main_tab_im
    BottomTab.Comics -> R.raw.main_tab_mall
    BottomTab.Profile -> R.raw.main_tab_me
    else -> R.raw.main_tab_home
}

private fun mapBottomTabLottieColor(color: Int, primary: Int, onSurface: Int, onSurfaceVariant: Int): Int =
    when (color) {
        AndroidColor.rgb(199, 184, 255) -> primary
        AndroidColor.rgb(217, 210, 255) -> primary
        AndroidColor.rgb(43, 38, 59) -> onSurface
        AndroidColor.rgb(186, 181, 196) -> onSurfaceVariant
        else -> color
    }

private fun lerpBottomTabLottieColor(start: Int, end: Int, progress: Float): Int {
    val t = progress.coerceIn(0f, 1f)
    fun lerp(a: Int, b: Int) = (a + (b - a) * t).toInt()
    return AndroidColor.argb(
        lerp(AndroidColor.alpha(start), AndroidColor.alpha(end)),
        lerp(AndroidColor.red(start), AndroidColor.red(end)),
        lerp(AndroidColor.green(start), AndroidColor.green(end)),
        lerp(AndroidColor.blue(start), AndroidColor.blue(end))
    )
}

private fun themedBottomTabLottieColor(
    frameInfo: LottieFrameInfo<Int>,
    primary: Int,
    onSurface: Int,
    onSurfaceVariant: Int
): Int {
    val start = mapBottomTabLottieColor(frameInfo.startValue, primary, onSurface, onSurfaceVariant)
    val end = mapBottomTabLottieColor(frameInfo.endValue, primary, onSurface, onSurfaceVariant)
    return lerpBottomTabLottieColor(start, end, frameInfo.interpolatedKeyframeProgress)
}

@Composable
private fun MiaoWuLottieTabIcon(
    tab: BottomTab,
    selected: Boolean,
    animationNonce: Int,
    modifier: Modifier,
    selectedTint: Int = MaterialTheme.colorScheme.primary.toArgb()
) {
    // Community is a bitmap semantic icon rather than the legacy mall Lottie.
    // It keeps the tab meaningful now that this entry opens the community surface.
    if (tab == BottomTab.Comics) {
        Image(
            painter = painterResource(if (selected) R.drawable.miaowu_bottom_tab_community_selected else R.drawable.miaowu_bottom_tab_community_unselected),
            contentDescription = null,
            modifier = modifier
        )
        return
    }
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(lottieResourceForBottomTab(tab))
    )
    val primaryColor = selectedTint
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val lottieDynamicProperties = rememberLottieDynamicProperties(
        rememberLottieDynamicProperty(
            property = LottieProperty.COLOR,
            keyPath = arrayOf("**")
        ) { frameInfo ->
            themedBottomTabLottieColor(
                frameInfo,
                primary = primaryColor,
                onSurface = onSurfaceColor,
                onSurfaceVariant = onSurfaceVariantColor
            )
        },
        rememberLottieDynamicProperty(
            property = LottieProperty.STROKE_COLOR,
            keyPath = arrayOf("**")
        ) { frameInfo ->
            themedBottomTabLottieColor(
                frameInfo,
                primary = primaryColor,
                onSurface = onSurfaceColor,
                onSurfaceVariant = onSurfaceVariantColor
            )
        }
    )
    val loadedComposition = composition
    if (loadedComposition != null) {
        // The reference tab animation reaches its selected state at frame 25;
        // frames after that are the return-to-normal tail of the effect. Stop
        // at that selected frame and reuse it for the selected idle state. This
        // keeps the "我的" icon identical before and after the animation.
        val lastValidFrame = loadedComposition.endFrame.toInt() - 1
        val selectedFrame = (loadedComposition.startFrame + 25f)
            .coerceAtMost(lastValidFrame.toFloat())
        // Keep every unselected tab on the composition's frame 0.
        val unselectedFrame = loadedComposition.startFrame
        val idleFrame = if (selected) selectedFrame else unselectedFrame
        val idleProgress = (
            (idleFrame - loadedComposition.startFrame) /
                (loadedComposition.endFrame - loadedComposition.startFrame)
            ).coerceIn(0f, 1f)
        val clipSpec = remember(loadedComposition) {
            LottieClipSpec.Frame(
                min = loadedComposition.startFrame.toInt(),
                max = selectedFrame.toInt(),
                maxInclusive = true
            )
        }
        key(animationNonce) {
            val animatedProgress by animateLottieCompositionAsState(
                composition = loadedComposition,
                isPlaying = animationNonce > 0,
                restartOnPlay = true,
                iterations = 1,
                clipSpec = clipSpec
            )
            LottieAnimation(
                composition = loadedComposition,
                progress = { if (selected && animationNonce > 0) animatedProgress else idleProgress },
                dynamicProperties = lottieDynamicProperties,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun MiaoWuBottomBar(
    tabs: List<BottomTab>,
    currentRoute: String?,
    onTabClick: (BottomTab) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // 先绘制底栏背景，再应用系统导航栏安全区。这样安全区本身也属于底栏，
            // 不会在部分大屏/高导航栏机型上形成透明缝隙并透出页面底部控件。
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().height(64.dp),
            shape = RoundedCornerShape(0.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            border = null
        ) {
            Box(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        var animationNonce by remember(tab.route) { mutableIntStateOf(0) }
                        LaunchedEffect(animationNonce) {
                            if (animationNonce == 0) return@LaunchedEffect
                            delay(2_050L)
                            animationNonce = 0
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(8.dp))
                                .appSilentClickable {
                                    animationNonce++
                                    onTabClick(tab)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
                            ) {
                                Box(
                                    modifier = Modifier.size(30.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                MiaoWuLottieTabIcon(
                                    tab = tab,
                                    selected = selected,
                                    animationNonce = animationNonce,
                                    modifier = Modifier.size(30.dp),
                                    selectedTint = MaterialTheme.colorScheme.primary.toArgb()
                                )
                                }
                                Text(
                                    tab.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .align(Alignment.TopCenter)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }
    }
}

@Composable
private fun MiaoWuNavigationRail(
    tabs: List<BottomTab>,
    currentRoute: String?,
    onTabClick: (BottomTab) -> Unit
) {
    val visuals = LocalMiaoWuBrandVisuals.current
    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .width(104.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 12.dp, top = 14.dp, bottom = 14.dp),
        shape = RoundedCornerShape(topEnd = 30.dp, bottomEnd = 30.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = androidx.compose.foundation.BorderStroke(1.dp, visuals.seed.copy(alpha = 0.16f))
            ) {
                Image(
                    painter = painterResource(R.drawable.logo_miaowu),
                    contentDescription = "喵呜FM 图片 Logo",
                    modifier = Modifier.fillMaxSize().padding(5.dp),
                    contentScale = ContentScale.Crop
                )
            }
            Text(
                text = "喵呜FM",
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(26.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                tabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    var animationNonce by remember(tab.route) { mutableIntStateOf(0) }
                    LaunchedEffect(animationNonce) {
                        if (animationNonce == 0) return@LaunchedEffect
                        delay(2_050L)
                        animationNonce = 0
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .appSilentClickable {
                                animationNonce++
                                onTabClick(tab)
                            },
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                        contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        border = if (selected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                        MiaoWuLottieTabIcon(
                            tab = tab,
                            selected = selected,
                            animationNonce = animationNonce,
                            modifier = Modifier.size(32.dp)
                        )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                tab.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Box(
                Modifier
                    .width(34.dp)
                    .height(4.dp)
                    .background(
                        Brush.horizontalGradient(listOf(visuals.seed, visuals.accent)),
                        RoundedCornerShape(99.dp)
                    )
            )
        }
    }
}

@Composable
private fun GlobalToastOverlay(
    snackbarHostState: SnackbarHostState,
    loadingActive: Boolean
) {
    val currentSnackbarData = snackbarHostState.currentSnackbarData

    // 加载层和 Toast 同属最高瞬态层；加载存在时暂停 Toast 计时和显示，
    // 等加载窗口真正销毁后再开始展示，避免两个居中控件争抢同一视觉位置。
    LaunchedEffect(currentSnackbarData, loadingActive) {
        val data = currentSnackbarData ?: return@LaunchedEffect
        if (loadingActive) return@LaunchedEffect
        delay(1_800L)
        if (!loadingActive && snackbarHostState.currentSnackbarData === data) {
            data.dismiss()
        }
    }

    if (currentSnackbarData == null || loadingActive) return

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.apply {
                WindowCompat.setDecorFitsSystemWindows(this, false)
                setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                setDimAmount(0f)
                clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                addFlags(
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                )
                attributes = attributes.apply {
                    width = WindowManager.LayoutParams.WRAP_CONTENT
                    height = WindowManager.LayoutParams.WRAP_CONTENT
                    gravity = Gravity.CENTER
                    x = 0
                    y = 0
                }
                setLayout(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT
                )
                decorView.setPadding(0, 0, 0, 0)
            }
        }

        // 漫播 base_toast_text_background_layout 的背景为 #B3000000（0xB3/255 ≈ 70.2%），
        // 主文字为 #CDFFFFFF（0xCD/255 ≈ 80.4%）。保留这组透明度，同时用 inverse 色阶适配深色模式。
        val toastContainerColor = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 179f / 255f)
        val toastContentColor = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 205f / 255f)

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .padding(2.dp)
                .widthIn(min = 164.dp, max = 260.dp)
        ) { data ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = toastContainerColor,
                    contentColor = toastContentColor,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = data.visuals.message,
                            color = toastContentColor,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center
                        )
                        data.visuals.actionLabel?.let { label ->
                            Text(
                                text = label,
                                modifier = Modifier
                                    .padding(top = 10.dp)
                                    .appSilentClickable { data.performAction() },
                                color = toastContentColor,
                                fontSize = 15.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }

private fun extractInviteCodeFromIntent(intent: Intent?): String {
    if (intent == null) return ""
    val extraCode = intent.getStringExtra("inviteCode")
        ?: intent.getStringExtra("invite")
        ?: intent.getStringExtra("code")
    if (!extraCode.isNullOrBlank()) {
        return extraCode.filter { it.isLetterOrDigit() }.take(8).uppercase()
    }
    val data: Uri = intent.data ?: return ""
    val normalizedPath = data.path.orEmpty().trimEnd('/')
    val pathCode = data.lastPathSegment.orEmpty().takeIf {
        normalizedPath.startsWith("/invite/", ignoreCase = true) ||
            normalizedPath.startsWith("/i/", ignoreCase = true)
    }
    val raw = data.getQueryParameter("inviteCode")
        ?: data.getQueryParameter("invite")
        ?: data.getQueryParameter("code")
        ?: data.getQueryParameter("ref")
        ?: pathCode
        ?: ""
    return raw.filter { it.isLetterOrDigit() }.take(8).uppercase()
}

private fun extractSocialLoginState(intent: Intent?): String {
    val data = intent?.data ?: return ""
    if (!data.scheme.equals("miaowufm", true) || !data.host.equals("social-login", true)) return ""
    return data.getQueryParameter("state").orEmpty().lowercase().filter { it in 'a'..'f' || it.isDigit() }.take(48)
}


private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private data class PlaybackChromeState(
    val hasTrack: Boolean,
    val isPlaying: Boolean
)

private data class PlayerPageReadiness(
    val loadSessionId: Long = 0L,
    val hasUrl: Boolean = false,
    val hasTitle: Boolean = false,
    val isLoading: Boolean = false,
    val duration: Long = 0L,
    val hasError: Boolean = false
)

@Composable
private fun MiniPlayerStateHost(
    playerManager: AudioPlayerManager,
    onExpand: () -> Unit
) {
    val playerState by playerManager.state.collectAsStateWithLifecycle()
    MiniPlayerBar(
        playerManager = playerManager,
        playerState = playerState,
        onExpand = onExpand
    )
}


class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels()
    private lateinit var playerManager: AudioPlayerManager
    private lateinit var downloadManager: AudioDownloadManager
    private var mainContentAttached = false
    private var startupSplashSelection: StartupSplashCacheStore.LaunchSelection? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkLaunchWindow = miaowuUsesDarkTheme(this)
        window.setBackgroundDrawableResource(
            if (darkLaunchWindow) R.drawable.launch_window_first_layer_dark
            else R.drawable.launch_window_first_layer_light
        )
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !darkLaunchWindow
            isAppearanceLightNavigationBars = !darkLaunchWindow
        }
        extractInviteCodeFromIntent(intent).takeIf { it.isNotBlank() }?.let { CloudAccountStore.savePendingInviteCode(it) }
        if (ENABLE_QQ_WX_AUTH_CALLBACKS) {
            extractSocialLoginState(intent).takeIf { it.length == 48 }?.let { mainViewModel.continueCloudSocialLogin(it) }
        }
        enableEdgeToEdge(
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        syncSystemDisplayMode()

        val app = application as MiaoWuFMApp
        playerManager = app.playerManager
        downloadManager = app.downloadManager
        // 首次进入 App 时也必须在任何播放点击发生前准备好远程剧集解析器。
        // 不能等 Compose 的 LaunchedEffect 再注册，否则首次点击可能先落到空 resolver，
        // 对没有列表兜底 URL 的剧集就会表现为第一次无法播放、第二次才恢复。
        playerManager.setRemoteTrackResolver { track ->
            mainViewModel.resolveRemoteDramaTrackForPlayer(track)
        }
        playerManager.setRemoteSubtitleResolver { track ->
            mainViewModel.resolveRemoteDramaSubtitleForPlayer(track)
        }

        // 冷启动关键路径只读取已经完整落盘的本地启动图，不等待任何网络配置或远程图片。
        // 首次安装时本地选择会被 StartupSplashCacheStore 主动抑制，因此直接进入 App。
        startupSplashSelection = StartupSplashCacheStore.loadSelectionForLaunch(this)
        attachMainContent()

        // 启动图配置和下一张图片只在首帧挂载后后台渐进预热；失败不会影响本次启动。
        // 必须在主线程先解析 mainViewModel：ViewModelLazy 首次解析发生在 IO 线程时会落到另一个
        // ViewModelStore，凭空造出第二个 MainViewModel，第二个实例再跑一遍自己的启动请求
        // （实测冷启动 control / bootstrap / index/data 各被多打一遍）。
        val startupViewModel = mainViewModel
        lifecycleScope.launch(Dispatchers.IO) {
            warmupNextStartupSplash(startupSplashSelection?.item, startupViewModel)
        }
    }

    private fun attachMainContent() {
        if (mainContentAttached) return
        mainContentAttached = true
        setContent {
            MiaoWuFMTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MiaoWuFMNavigation(
                        playerManager = playerManager,
                        downloadManager = downloadManager,
                        viewModel = mainViewModel,
                        startupSplashSelection = startupSplashSelection
                    )
                }
            }
        }
        // 通知权限弹窗延后到首屏稳定后再请求，避免首次组合和系统弹窗抢占同一帧。
        window.decorView.postDelayed({
            if (!isFinishing && !isDestroyed) requestNotificationPermissionIfNeeded()
        }, 800L)
    }

    private suspend fun warmupNextStartupSplash(
        displayedItem: SplashItem?,
        viewModel: MainViewModel
    ) {
        val state = viewModel.appControlState.first { !it.isLoading && it.hasAuthoritativeConfig }
        val splash = state.config?.splash ?: return
        val appContext = applicationContext
        StartupSplashCacheStore.saveConfig(appContext, splash, protectedItem = displayedItem)
        val target = StartupSplashCacheStore.warmupTarget(appContext, splash, displayedItem) ?: return
        // 所有启动素材都保存到 filesDir 持久化文件。一次 App 会话后台连续推进多个 Range 分片；
        // 进程中断时 .part 保留，下一次从已有字节继续，不会重新从远程链接播放或从头下载。
        repeat(64) {
            if (StartupSplashCacheStore.isReady(appContext, target)) {
                StartupSplashCacheStore.markReadyForNextLaunch(appContext, target)
                return
            }
            val partial = StartupSplashCacheStore.partialFile(appContext, target)
            val beforeBytes = partial.takeIf { it.isFile }?.length() ?: 0L
            if (StartupSplashCacheStore.warmupMediaChunk(appContext, target)) {
                StartupSplashCacheStore.markReadyForNextLaunch(appContext, target)
                return
            }
            val afterBytes = partial.takeIf { it.isFile }?.length() ?: 0L
            if (afterBytes <= beforeBytes) return
        }
    }

    private fun syncSystemDisplayMode() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            this.display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        } ?: return

        val systemMode = display.mode
        val attributes = window.attributes
        if (
            attributes.preferredDisplayModeId == systemMode.modeId &&
            attributes.preferredRefreshRate == systemMode.refreshRate
        ) return

        attributes.preferredDisplayModeId = systemMode.modeId
        attributes.preferredRefreshRate = systemMode.refreshRate
        window.attributes = attributes
    }

    override fun onResume() {
        super.onResume()
        mainViewModel.setAppForeground(true)
        syncSystemDisplayMode()
        // 后台关闭资源密码后，回到 App 立即拉取权威配置并清掉旧的本地弹窗状态。
        mainViewModel.loadAppControl()
        mainViewModel.refreshHomeIfNeeded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractInviteCodeFromIntent(intent).takeIf { it.isNotBlank() }?.let { CloudAccountStore.savePendingInviteCode(it) }
        if (ENABLE_QQ_WX_AUTH_CALLBACKS) {
            extractSocialLoginState(intent).takeIf { it.length == 48 }?.let { mainViewModel.continueCloudSocialLogin(it) }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (ReaderVolumeKeyPageTurnDispatcher.dispatch(event)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (ReaderVolumeKeyPageTurnDispatcher.dispatch(event)) return true
        return super.onKeyUp(keyCode, event)
    }

    override fun onStop() {
        mainViewModel.setAppForeground(false)
        playerManager.savePlaybackSnapshot()
        super.onStop()
    }


    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

}

@Composable
private fun AntiCloneBlockedScreen(reason: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("当前环境不可用", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = reason.ifBlank { "检测到应用多开或虚拟化环境，请使用系统桌面的原始喵呜FM。" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BackendInstallRequiredDialog(state: BackendUiState) {
    if (!state.installationRequired) return
    val context = LocalContext.current
    AppAlertDialog(
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = { },
        title = { Text("后端尚未完成安装") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(state.message.ifBlank { "请先完成后端数据库安装引导，然后重新打开客户端。" })
                Text(
                    text = state.installUrl.ifBlank { "请访问后端 /install" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "安装完成后，请确认客户端源码里的公网地址和 CLIENT_BOOTSTRAP_KEY 与后台配置一致。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            AppDialogButtonRow(
                confirmText = "打开安装引导",
                onConfirm = {
                    state.installUrl.takeIf { it.isNotBlank() }?.let { url ->
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    }
                }
            )
        }
    )
}


@Composable
private fun BackendClientSessionErrorDialog(state: BackendUiState) {
    if (state.clientSessionError.isBlank()) return
    val context = LocalContext.current
    AppAlertDialog(
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = { },
        title = { Text("客户端会话失败") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(state.clientSessionError)
                Text(
                    text = "处理方法：进入后台系统配置，复制 CLIENT_BOOTSTRAP_KEY，然后同步到客户端 app/build.gradle.kts 的 MIAOWU_CLIENT_BOOTSTRAP_KEY 后重新打包。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = state.adminSettingsUrl.ifBlank { "后台地址：/admin/settings" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            AppDialogButtonRow(
                confirmText = "打开后台配置",
                onConfirm = {
                    state.adminSettingsUrl.takeIf { it.isNotBlank() }?.let { url ->
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    }
                }
            )
        }
    )
}

@Composable
private fun DeleteAccountConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    AppAlertDialog(
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = onDismiss,
        title = { Text("确认注销账号") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("注销后，云端账号资料和个人数据将被永久删除，所有设备会立即退出，且无法恢复。")
                AppPasswordTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        validationError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = "当前密码"
                )
                AppTextField(
                    value = confirmation,
                    onValueChange = {
                        confirmation = it
                        validationError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = "请输入“注销账号”",
                    singleLine = true
                )
                validationError?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            AppDialogButtonRow(
                dismissText = "取消",
                onDismiss = onDismiss,
                confirmText = "确认注销",
                onConfirm = {
                    validationError = when {
                        password.isBlank() -> "请输入当前密码"
                        confirmation.trim() != "注销账号" -> "请输入“注销账号”以确认"
                        else -> null
                    }
                    if (validationError == null) onConfirm(password, confirmation)
                }
            )
        },
        dismissButton = { }
    )
}


internal fun resourcePasswordDialogKey(config: ResourcePasswordConfig?): String? {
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

private fun shouldShowResourcePasswordFromConfig(config: ResourcePasswordConfig?, vipExempt: Boolean): Boolean {
    // 新设备/IP/账号仍在服务端体验期时，不显示授权弹窗；到期后由服务端重新下发状态。
    if (config == null || !config.enabled || config.newUserTrialActive || vipExempt) return false
    if (!com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("resource_password")) return false
    return !AppControlStore.hasValidResourceAccess(resourcePasswordDialogKey(config))
}

@Composable
private fun AppNetworkDialogs(
    state: AppControlUiState,
    suppressResourcePassword: Boolean,
    vipExempt: Boolean,
    showAnnouncement: Boolean,
    onDismissAnnouncement: () -> Unit,
    onDismissUpdate: () -> Unit,
    onOpenResourceAuthorization: () -> Unit,
    onDismissResourcePassword: () -> Unit,
    onResourcePasswordTrial: () -> Unit,
) {
    val context = LocalContext.current
    val configuredResourcePassword = state.config?.resourcePassword
    // 资源密码是普通用户资源闸门：非 VIP 未验证时弹出；VIP/管理员免弹。
    // “我的”、登录/注册和开通 VIP 页面统一让路；离开后按访问状态自动恢复闸门。
    val pendingResourcePassword = if (suppressResourcePassword || vipExempt) {
        null
    } else {
        state.pendingResourcePassword
          ?.takeIf {
              it.enabled &&
                  !it.newUserTrialActive &&
                  !AppControlStore.hasValidResourceAccess(resourcePasswordDialogKey(it))
            }
            ?: configuredResourcePassword
                ?.takeIf { shouldShowResourcePasswordFromConfig(it, vipExempt) }
                ?.copy(enabled = true)
    }
    val pendingMaintenance = state.pendingMaintenance
    val pendingUpdate = state.pendingUpdate
    val pendingAnnouncement = state.pendingAnnouncement
    val officialWebsiteUrl = state.config?.siteInfo?.let { siteInfo ->
        siteInfo.officialWebsite.trim().takeIf { it.isNotBlank() }
            ?: siteInfo.domain.trim().takeIf { it.isNotBlank() }
    } ?: BuildConfig.MIAOWU_API_BASE_URL.trim().trimEnd('/').takeIf { it.isNotBlank() }.orEmpty()
    when {
        pendingUpdate != null -> UpdateInfoDialog(
            config = pendingUpdate,
            officialWebsiteUrl = officialWebsiteUrl,
            onDismiss = onDismissUpdate
        )
        pendingMaintenance != null -> MaintenanceDialog(config = pendingMaintenance)
        pendingResourcePassword != null -> ResourcePasswordDialog(
            config = pendingResourcePassword,
            onOpenAuthorizationCenter = onOpenResourceAuthorization,
            onDismiss = onDismissResourcePassword,
            onTrial = onResourcePasswordTrial,
            isTrialPending = state.isVerifyingResourcePassword,
        )
        pendingAnnouncement != null && showAnnouncement -> NetworkInfoDialog(
            config = pendingAnnouncement,
            showLaterButton = true,
            onDismiss = onDismissAnnouncement,
            onOpenUrl = { url ->
                openExternalUrl(context, url)
            }
        )
    }
}

@Composable
internal fun MaintenanceDialog(config: MaintenanceConfig) {
    val context = LocalContext.current
    AppAlertDialog(
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = { },
        title = { Text(config.title.ifBlank { "系统维护中" }) },
        text = { Text(config.content.ifBlank { "服务正在维护，请稍后再试。" }) },
        confirmButton = {
            AppDialogButtonRow(
                confirmText = config.buttonText.ifBlank { "退出APP" },
                onConfirm = {
                    (context as? Activity)?.finishAndRemoveTask() ?: (context as? Activity)?.finish()
                },
                // 维护弹窗是阻断式的：onDismissRequest 是空实现，行里默认那个「取消」点下去
                // 什么都不会发生 —— 一个按不动的按钮摆在"必须确认"的弹窗上只会让人以为能关。
                showDismiss = false
            )
        },
        dismissButton = { }
    )
}

private fun openExternalUrl(context: android.content.Context, url: String) {
    val value = url.trim()
    if (value.isBlank()) return
    val normalizedUrl = when {
        Regex("^[A-Za-z][A-Za-z0-9+.-]*:").containsMatchIn(value) -> value
        value.startsWith("//") -> "https:$value"
        else -> "https://$value"
    }
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalizedUrl))
    if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) return
    runCatching { context.startActivity(Intent.createChooser(intent, "打开链接")) }
        .onFailure { AppGlobalDialog.show("无法打开链接") }
}

private fun NetworkDialogConfig.directUpdateUrls(): List<String> {
    return (directUrls + listOfNotNull(url))
        .map { it.trim() }
        .filter { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
        .distinct()
}

private fun formatUpdateBytes(bytes: Long): String {
    if (bytes <= 0L) return "0KB"
    val kb = bytes / 1024f
    return if (kb < 1024f) {
        "${kb.toInt()}KB"
    } else {
        "${String.format("%.1f", kb / 1024f)}MB"
    }
}

@Composable
private fun UpdateInfoDialog(
    config: NetworkDialogConfig,
    officialWebsiteUrl: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val downloadState by AppUpdateDownloader.state.collectAsStateWithLifecycle()
    var isOpening by remember(config.versionCode, config.versionName, config.version, config.url, config.directUrls) { mutableStateOf(false) }
    val directUrls = remember(config.directUrls, config.url) { config.directUpdateUrls() }
    val browserUrl = remember(officialWebsiteUrl) { officialWebsiteUrl.trim().takeIf { it.isNotBlank() } }
    var hasLocalInstaller by remember(directUrls) { mutableStateOf(false) }
    LaunchedEffect(directUrls, downloadState.status) {
        hasLocalInstaller = directUrls.any { url ->
            AppUpdateDownloader.hasUsableDownloadedApk(context, url)
        }
    }
    val downloadPercent = (downloadState.progress.coerceIn(0f, 1f) * 100).toInt()
    val primaryButtonText = when (downloadState.status) {
        UpdateDownloadStatus.CONNECTING -> "正在连接线路"
        UpdateDownloadStatus.DOWNLOADING -> if (downloadState.totalBytes > 0L) "正在下载 $downloadPercent%" else "正在下载"
        UpdateDownloadStatus.INSTALLING -> "正在打开安装"
        else -> if (isOpening) "正在检测线路" else if (hasLocalInstaller) "安装更新" else config.buttonText.ifBlank { "立即更新" }
    }

    AppAlertDialog(
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = {
            if (!config.force && !downloadState.isActive) onDismiss()
        },
        title = { Text(config.title.ifBlank { "发现新版本" }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(config.content.ifBlank { "请更新到最新版本后继续使用。" })
                if (downloadState.status != UpdateDownloadStatus.IDLE) {
                    val statusText = when (downloadState.status) {
                        UpdateDownloadStatus.CONNECTING -> downloadState.message.ifBlank { "正在连接下载线路" }
                        UpdateDownloadStatus.DOWNLOADING -> {
                            if (downloadState.totalBytes > 0L) {
                                "正在下载 $downloadPercent%（${formatUpdateBytes(downloadState.downloadedBytes)} / ${formatUpdateBytes(downloadState.totalBytes)}）"
                            } else {
                                "正在下载（已下载 ${formatUpdateBytes(downloadState.downloadedBytes)}）"
                            }
                        }
                        UpdateDownloadStatus.INSTALLING -> downloadState.message.ifBlank { "下载完成，正在打开安装界面" }
                        UpdateDownloadStatus.COMPLETED -> downloadState.message.ifBlank { "下载完成，请按系统提示安装" }
                        UpdateDownloadStatus.FAILED -> downloadState.error ?: "下载失败，请尝试浏览器更新"
                        UpdateDownloadStatus.IDLE -> ""
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (downloadState.status == UpdateDownloadStatus.FAILED) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    if (downloadState.status == UpdateDownloadStatus.CONNECTING || downloadState.status == UpdateDownloadStatus.DOWNLOADING) {
                        if (downloadState.totalBytes > 0L) {
                            AppDownloadProgressBar(
                                progress = downloadState.progress.coerceIn(0f, 1f),
                                modifier = Modifier.fillMaxWidth(),
                                height = 8.dp
                            )
                        } else {
                            MiaoWuLoadingIndicator(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                compact = true,
                                size = 28.dp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppDialogPrimaryButton(
                    text = primaryButtonText,
                    onClick = primaryUpdate@{
                        if (isOpening || downloadState.isActive) return@primaryUpdate
                        scope.launch {
                            val localTarget = directUrls.firstOrNull { AppUpdateDownloader.hasUsableDownloadedApk(context, it) }
                            if (!localTarget.isNullOrBlank()) {
                                AppUpdateDownloader.start(context, listOf(localTarget))
                                return@launch
                            }
                            isOpening = true
                            val started = AppUpdateDownloader.start(
                                context = context,
                                rawUrls = directUrls,
                                onAllRoutesFailed = {
                                    AppGlobalDialog.show("所有直链线路均不可用，正在尝试浏览器更新")
                                    browserUrl?.let { openExternalUrl(context, it) }
                                }
                            )
                            isOpening = false
                            if (!started) {
                                AppGlobalDialog.show("直链线路暂不可用，正在尝试浏览器更新")
                                browserUrl?.let { openExternalUrl(context, it) }
                            }
                        }
                    },
                    enabled = !isOpening && !downloadState.isActive && (directUrls.isNotEmpty() || !browserUrl.isNullOrBlank()),
                    modifier = Modifier.fillMaxWidth()
                )
                AppDialogSecondaryButton(
                    text = "浏览器更新",
                    onClick = { browserUrl?.let { openExternalUrl(context, it) } },
                    enabled = !downloadState.isActive && !browserUrl.isNullOrBlank(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!config.force) {
                    AppDialogTextAction(
                        text = config.cancelText.ifBlank { "稍后" },
                        onClick = onDismiss,
                        enabled = !downloadState.isActive,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        dismissButton = { }
    )
}

@Composable
private fun NetworkInfoDialog(
    config: NetworkDialogConfig,
    showLaterButton: Boolean,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val hasUrl = !config.url.isNullOrBlank()
    AppAlertDialog(
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = { },
        title = { Text(config.title.ifBlank { "喵呜FM" }) },
        text = { Text(config.content) },
        confirmButton = {
            AppDialogButtonRow(
                dismissText = if (showLaterButton) config.cancelText.ifBlank { "稍后" } else null,
                onDismiss = if (showLaterButton) onDismiss else null,
                confirmText = config.buttonText.ifBlank { if (config.force && hasUrl) "立即前往" else "知道了" },
                onConfirm = {
                    if (config.force && hasUrl) {
                        config.url?.let(onOpenUrl)
                    } else if (!config.force && hasUrl) {
                        config.url?.let(onOpenUrl)
                    } else {
                        onDismiss()
                    }
                }
            )
        },
        dismissButton = { }
    )
}

@Composable
private fun ResourcePasswordDialog(
    config: ResourcePasswordConfig,
    onOpenAuthorizationCenter: () -> Unit,
    onDismiss: () -> Unit,
    onTrial: (() -> Unit)?,
    isTrialPending: Boolean,
) {
    val configuredContent = config.content.trim()
    val contentText = configuredContent
        .takeIf { it.isNotBlank() && !it.contains("密码") }
        ?: "当前资源需要完成授权后才能访问，请前往授权中心完成授权。"
    val maxDescriptionHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.24f)
        .coerceIn(96.dp, 190.dp)
    // 判据与服务端 resource_password_trial_config 逐字对齐：试用开启 且 次数>0 且 时长>0 才给入口，
    // 少一条都不许显示（服务端此时必回"试用功能未开启"，界面提前收口才不会让用户点了挨一句错）。
    val trialAvailable = onTrial != null &&
        config.trialEnabled && config.trialMaxCount > 0 && config.trialDurationMinutes > 0
    val trialLabel = config.trialButtonText.trim().takeIf { it.isNotBlank() }
        ?: "免费试用 ${config.trialDurationMinutes} 分钟"

    AppAlertDialog(
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = { },
        title = { Text("需要授权") },
        autoScrollText = false,
        text = {
            AppDialogScrollableText(
                text = contentText,
                maxHeight = maxDescriptionHeight
            )
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (trialAvailable) {
                    AppTextButton(
                        text = trialLabel,
                        onClick = onTrial!!,
                        enabled = !isTrialPending
                    )
                }
                AppDialogButtonRow(
                    dismissText = "暂不",
                    onDismiss = onDismiss,
                    confirmText = "授权",
                    onConfirm = onOpenAuthorizationCenter,
                )
            }
        },
        dismissButton = { }
    )
}
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MiaoWuFMNavigation(
    playerManager: AudioPlayerManager,
    downloadManager: AudioDownloadManager,
    viewModel: MainViewModel,
    startupSplashSelection: StartupSplashCacheStore.LaunchSelection? = null
) {
    val navController = rememberNavController()
    val playbackChromeState by remember(playerManager) {
        playerManager.state
            .map { state -> PlaybackChromeState(state.currentUrl != null, state.isPlaying) }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(
        initialValue = PlaybackChromeState(
            hasTrack = false,
            isPlaying = false
        )
    )
    val playerPageReadiness by remember(playerManager) {
        playerManager.state
            .map { state ->
                PlayerPageReadiness(
                    loadSessionId = state.loadSessionId,
                    hasUrl = !state.currentUrl.isNullOrBlank(),
                    hasTitle = state.currentTitle.isNotBlank(),
                    isLoading = state.isLoading,
                    duration = state.duration,
                    hasError = state.error != null
                )
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = PlayerPageReadiness())
    val offlineContentTasks by OfflineContentManager.tasks.collectAsStateWithLifecycle()
    val appControlState by viewModel.appControlState.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val backendState by viewModel.backendState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val favoriteDramaIds by viewModel.cloudFavoriteDramaIds.collectAsStateWithLifecycle()
    val pendingInviteOpenRequest by CloudAccountStore.pendingInviteOpenRequestFlow.collectAsStateWithLifecycle()
    val globalSnackbarHostState = remember { SnackbarHostState() }
    val globalLoadingOverlayState = remember { GlobalLoadingOverlayState() }
    val context = LocalContext.current
    var requestedDownloadTab by rememberSaveable { mutableIntStateOf(0) }
    var splashVisible by rememberSaveable {
        mutableStateOf(startupSplashSelection != null && !CloudAccountStore.shouldSkipSplashForVip())
    }
    var appControlStartupRetryAttempted by rememberSaveable { mutableStateOf(false) }
    var announcementHomeReadyLatched by rememberSaveable { mutableStateOf(false) }
    var pendingSplashAction by remember { mutableStateOf<SplashItem?>(null) }
    var splashActionDispatching by remember { mutableStateOf(false) }
    var pendingCommunityGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    val rootView = LocalView.current
    val splashConfig = startupSplashSelection?.config
    val selectedSplashItem = startupSplashSelection?.item
    val selectedSplashMediaFile = startupSplashSelection?.mediaFile
    val localSplashActive = splashVisible && splashConfig != null && selectedSplashItem != null && selectedSplashMediaFile?.let { it.isFile && it.length() > 0L } == true
    val isSplashActive = localSplashActive
    val startupSequenceActive = isSplashActive
    val updateHardBlocking = appControlState.pendingUpdate != null

    LaunchedEffect(appControlState.pendingResourcePassword, appControlState.pendingUpdate) {
        if (appControlState.pendingResourcePassword != null || appControlState.pendingUpdate != null) {
            playerManager.pause()
        }
    }

    // 启动图动作必须在启动图仍覆盖页面时完成分发；目标页面真正成为当前路由后再撤掉启动图。
    // 这样后台下发广播剧/漫画/小说/消息/栏目/浏览器等任一动作时，都不会先露出首页一帧。
    LaunchedEffect(pendingSplashAction, backendState.isChecking) {
        val item = pendingSplashAction ?: return@LaunchedEffect
        if (backendState.isChecking) return@LaunchedEffect

        val actionType = item.actionType.trim().lowercase()
        val actionValue = item.actionValue.ifBlank { item.targetUrl }.trim()
        val internalTarget = when (actionType) {
            "drama" -> actionValue.takeIf { it.isNotBlank() }?.let {
                "detail/$it" to "detail/{dramaId}?commentId={commentId}&replyId={replyId}&offline={offline}"
            }
            "comic" -> actionValue.takeIf { it.isNotBlank() }?.let {
                "comic/detail/$it" to "comic/detail/{comicId}"
            }
            "book" -> actionValue.takeIf { it.isNotBlank() }?.let {
                "book/detail/$it" to "book/detail/{bookId}"
            }
            "message" -> AppRoute.ProfileMessages to AppRoute.ProfileMessages
            "column" -> BottomTab.Dramas.route to BottomTab.Dramas.route
            else -> null
        }

        when {
            actionType == "url" || actionType == "json" -> {
                val normalizedUrl = normalizeSplashPublishUrl(actionValue)
                val opened = normalizedUrl.isNotBlank() && runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalizedUrl)))
                    true
                }.getOrDefault(false)

                // 外部页面先接管窗口，再撤掉启动图；否则 Activity 切换动画期间仍可能露出首页。
                if (opened) {
                    repeat(45) {
                        if (!rootView.hasWindowFocus()) return@repeat
                        delay(16)
                    }
                }
            }
            internalTarget != null -> {
                val (navigateRoute, destinationRoute) = internalTarget
                val navigated = runCatching {
                    navController.navigate(navigateRoute) { launchSingleTop = true }
                    true
                }.getOrDefault(false)
                if (navigated) {
                    // 导航发生在同一帧内，但目标内容至少完成一帧组合后才允许移除启动图。
                    repeat(4) {
                        if (navController.currentDestination?.route == destinationRoute) return@repeat
                        withFrameNanos { }
                    }
                    withFrameNanos { }
                }
            }
        }

        pendingSplashAction = null
        splashVisible = false
        splashActionDispatching = false
    }
    LaunchedEffect(viewModel, globalSnackbarHostState, startupSequenceActive) {
        viewModel.snackbarMessages.collect { message ->
            if (startupSequenceActive) return@collect
            globalSnackbarHostState.currentSnackbarData?.dismiss()
            val downloadQueued = message.startsWith("加入下载成功") || message.startsWith("已加入下载")
            val result = globalSnackbarHostState.showSnackbar(
                message = message,
                actionLabel = if (downloadQueued) "查看" else null,
                duration = SnackbarDuration.Short
            )
            if (downloadQueued && result == SnackbarResult.ActionPerformed) {
                requestedDownloadTab = when {
                    message.contains("漫画") -> 1
                    message.contains("小说") -> 2
                    else -> 0
                }
                navController.navigate(BottomTab.Downloads.route) {
                    launchSingleTop = true
                }
            }
        }
    }
    var showFullPlayer by remember { mutableStateOf(false) }
    // 第三方漫画详情使用根级标准覆盖页，不推进 NavHost；这样漫画源页始终保留在组合树中，返回不重新加载。
    var thirdPartyComicDetailId by rememberSaveable { mutableStateOf<String?>(null) }
    // 阅读器是详情覆盖页之上的真正路由。保留详情 ID，使阅读器退出后恢复原详情，
    // 而不是重新进入漫画源首页并触发一次新的网络加载。
    var thirdPartyComicReaderId by rememberSaveable { mutableStateOf<String?>(null) }
    val isThirdPartyComicDetailVisible =
        thirdPartyComicDetailId != null && thirdPartyComicReaderId == null
    var pendingFullPlayerOpen by remember { mutableStateOf(false) }
    var playerOverlayEntrySessionId by remember { mutableLongStateOf(playerManager.state.value.loadSessionId) }
    var chaseEditing by rememberSaveable { mutableStateOf(false) }
    val openFullPlayer: () -> Unit = {
        val state = playerManager.state.value
        playerOverlayEntrySessionId = state.loadSessionId
        // 播放页本身就是加载/缓冲状态的承载页面。只要已经拿到真实音频 URL 就应立即打开，
        // 不能等待 MP3 时长解析完成或首段缓冲结束，否则部分可播放音频会一直卡在详情页。
        val ready = state.error != null || !state.currentUrl.isNullOrBlank()
        if (ready) {
            pendingFullPlayerOpen = false
            showFullPlayer = true
        } else {
            pendingFullPlayerOpen = true
        }
    }
    LaunchedEffect(pendingFullPlayerOpen, playerPageReadiness) {
        if (!pendingFullPlayerOpen) return@LaunchedEffect
        if (playerPageReadiness.loadSessionId < playerOverlayEntrySessionId) return@LaunchedEffect
        // URL 一旦解析完成就进入完整播放页；标题、时长和缓冲状态随后在页面内继续更新。
        val ready = playerPageReadiness.hasError || playerPageReadiness.hasUrl
        if (ready) {
            playerOverlayEntrySessionId = playerPageReadiness.loadSessionId
            pendingFullPlayerOpen = false
            showFullPlayer = true
        }
    }
    var chasingInitialSection by rememberSaveable { mutableIntStateOf(0) }
    var chaseOpenedFromProfile by rememberSaveable { mutableStateOf(false) }
    var handledInviteOpenRequest by rememberSaveable { mutableStateOf(0L) }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    LaunchedEffect(playbackChromeState.hasTrack, playbackChromeState.isPlaying) {
        if (playbackChromeState.hasTrack && playbackChromeState.isPlaying) {
            PlaybackNotificationService.show(context)
        }
    }

    // 播放进度以 500ms 更新，根导航只按秒同步云端，避免滚动和页面动画期间整棵页面树反复重组。
    LaunchedEffect(playerManager, viewModel) {
        playerManager.state
            .distinctUntilChangedBy { state ->
                Triple(state.currentUrl, state.currentIndex, state.currentPosition / 1_000L)
            }
            .collect { state -> viewModel.syncPlaybackToCloud(state) }
    }

    val navigateHome: () -> Unit = {
        showFullPlayer = false
        val poppedToHome = navController.popBackStack(BottomTab.Home.route, inclusive = false)
        if (!poppedToHome || navController.currentDestination?.route != BottomTab.Home.route) {
            navController.navigate(BottomTab.Home.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                launchSingleTop = true
                restoreState = false
            }
        }
    }

    val navigateBackOrHome: () -> Unit = {
        if (!navController.popBackStack()) {
            navigateHome()
        }
    }
    LaunchedEffect(pendingInviteOpenRequest, isSplashActive, currentDestination?.route) {
        if (
            pendingInviteOpenRequest > handledInviteOpenRequest &&
            !isSplashActive &&
            currentDestination != null
        ) {
            handledInviteOpenRequest = pendingInviteOpenRequest
            showFullPlayer = false
            navController.navigate(BottomTab.Profile.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    var lastHomeBackAt by remember { mutableStateOf(0L) }

    BackHandler(enabled = currentDestination != null && !showFullPlayer && !isThirdPartyComicDetailVisible && thirdPartyComicReaderId == null) {
        val route = currentDestination?.route
        when {
            route == BottomTab.Home.route -> {
                val now = System.currentTimeMillis()
                if (now - lastHomeBackAt < 1800L) {
                    (context as? Activity)?.finish()
                } else {
                    lastHomeBackAt = now
                    viewModel.showMessage("再按一次退出应用")
                }
            }
            else -> navigateBackOrHome()
        }
    }

    // 判断当前是否在主页 tab 内（不显示底部tab的页面如detail/search）
    val currentRoute = currentDestination?.route
    fun navigateToDramaDetailFast(dramaId: String) {
        val normalizedDramaId = dramaId.trim()
        if (normalizedDramaId.isBlank()) return
        viewModel.loadDramaDetail(normalizedDramaId)
        navController.navigate("detail/$normalizedDramaId")
    }

    fun openCurrentDramaDetailFromPlayer(dramaId: String) {
        showFullPlayer = false
        val currentEntry = navController.currentBackStackEntry
        val currentDetailId = currentEntry?.arguments?.getString("dramaId")
        val currentRoutePattern = currentEntry?.destination?.route.orEmpty()
        // 播放器若本来就是从同一广播剧详情页覆盖打开，只关闭播放器并露出底层详情页；
        // 禁止再次 push 同一详情，否则返回栈会出现两层完全相同的详情页。
        if (currentRoutePattern.startsWith("detail/") && currentDetailId == dramaId) return
        viewModel.loadDramaDetail(dramaId)
        navController.navigate("detail/$dramaId") { launchSingleTop = true }
    }
    val appIsDark = LocalMiaoWuBrandVisuals.current.isDark
    val statusBarHasDarkBackground = appIsDark ||
        showFullPlayer ||
        thirdPartyComicDetailId != null ||
        currentRoute == BottomTab.Play.route ||
        currentRoute == BottomTab.Profile.route ||
        currentRoute?.startsWith("detail/") == true ||
        currentRoute?.startsWith("comic/detail/") == true ||
        currentRoute?.startsWith("book/detail/") == true
    val navigationBarHasDarkBackground = appIsDark || showFullPlayer
    val isAuthRoute = currentRoute == AppRoute.ProfileLogin || currentRoute == AppRoute.ProfileRegister
    val isXiaomiDevice = Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)
    val windowBackgroundColor = MaterialTheme.colorScheme.background.toArgb()
    SideEffect {
        rootView.context.findActivity()?.window?.let { window ->
            window.decorView.setBackgroundColor(windowBackgroundColor)
            window.findViewById<android.view.View>(android.R.id.content)
                ?.setBackgroundColor(windowBackgroundColor)

            val isXiaomiAuthRoute = isXiaomiDevice && isAuthRoute
            window.navigationBarColor = if (isXiaomiAuthRoute) {
                AndroidColor.TRANSPARENT
            } else if (isAuthRoute) {
                windowBackgroundColor
            } else {
                AndroidColor.TRANSPARENT
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }

            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.isAppearanceLightStatusBars = !statusBarHasDarkBackground
            insetsController.isAppearanceLightNavigationBars = !navigationBarHasDarkBackground

            if (isXiaomiDevice) {
                val decor = window.decorView
                if (isAuthRoute) {
                    // MIUI's gesture backdrop is separate from the navigation inset; let app content
                    // paint behind it using Xiaomi's documented immersive-navigation setup.
                    window.addFlags(
                        WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
                            WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
                    )
                    val immersiveNavigationLayout =
                        android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                            android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                            android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    decor.systemUiVisibility = decor.systemUiVisibility or immersiveNavigationLayout
                    insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                    insetsController.show(WindowInsetsCompat.Type.navigationBars())
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION)
                    insetsController.show(WindowInsetsCompat.Type.navigationBars())
                }
            }
        }
    }
    val isExpandedNavigation = LocalConfiguration.current.screenWidthDp >= 840
    val navigationRailWidth = if (isExpandedNavigation) 104.dp else 0.dp
    val libraryRoutes = tabChromeRoutes - primaryTabRoutes
    val isMainTab = currentRoute in tabChromeRoutes
    val homeContentReady = !homeState.isLoading && (homeState.columns.isNotEmpty() || homeState.error != null)
    // 公告首次等到首页稳定完成后，锁住本次 Activity 的显示资格。
    // 后续首页自动重试或刷新即使临时把 isLoading 重新置为 true，也不能卸载正在显示的公告，
    // 避免出现“先闪现 -> 消失 -> 请求结束后再次显示”的双弹现象。
    LaunchedEffect(homeContentReady) {
        if (homeContentReady) announcementHomeReadyLatched = true
    }
    val shouldShowAnnouncement = currentRoute in primaryTabRoutes && announcementHomeReadyLatched
    val chromeCurrentRoute = when (currentRoute) {
        in libraryRoutes -> BottomTab.Chase.route
        else -> currentRoute
    }
    val chromeVisibleOnCurrentPage = isMainTab && thirdPartyComicDetailId == null
    LaunchedEffect(isMainTab, currentRoute) {
        if (!chromeVisibleOnCurrentPage) showFullPlayer = false
    }
    LaunchedEffect(currentRoute) {
        if (currentRoute != BottomTab.Chase.route) chaseEditing = false
    }
    // 参考应用会让迷你播放器跨搜索、设置、消息和普通详情页持续存在；
    // 只有沉浸式阅读器与完整播放器需要独占屏幕。
    val miniPlayerBlockedOnRoute = currentRoute == BottomTab.Play.route ||
        currentRoute == AppRoute.ProfileLogin ||
        currentRoute == AppRoute.ProfileRegister ||
        currentRoute?.startsWith("detail/") == true ||
        currentRoute?.startsWith("comic/detail/") == true ||
        currentRoute?.startsWith("book/detail/") == true ||
        currentRoute?.contains("/reader") == true ||
        currentRoute?.contains("novel/reader") == true
    val showMiniPlayer = playbackChromeState.hasTrack &&
        !showFullPlayer &&
        thirdPartyComicDetailId == null &&
        !chaseEditing &&
        !miniPlayerBlockedOnRoute
    val mainTabBottomContentPadding = when {
        isExpandedNavigation && showMiniPlayer -> 96.dp
        isExpandedNavigation -> 24.dp
        showMiniPlayer -> 164.dp
        else -> 92.dp
    }
    val secondaryPageBottomContentPadding = if (showMiniPlayer) 104.dp else 24.dp
    val profilePageBottomContentPadding = mainTabBottomContentPadding
    val isVip = profileState.vipStatus.isVip
    val vipSkipSplashActive = remember(profileState.vipStatus, profileState.user) {
        val now = System.currentTimeMillis() / 1000L
        val status = profileState.vipStatus
        val user = profileState.user
        status.isAdmin || status.vipPermanent || status.vipExpireAt > now ||
            user?.isAdmin == true || user?.vipPermanent == true || (user?.vipExpireAt ?: 0L) > now
    }
    LaunchedEffect(vipSkipSplashActive, profileState.user?.userId, profileState.user?.account, profileState.vipStatus.vipExpireAt, profileState.vipStatus.vipPermanent) {
        CloudAccountStore.reconcileVipSplashSkip(vipSkipSplashActive)
        if (CloudAccountStore.shouldSkipSplashForVip()) splashVisible = false
    }
    val requireDownloadVip = {
        showFullPlayer = false
        if (profileState.isCloudLoggedIn) {
            navController.navigate(AppRoute.ProfileVip) { launchSingleTop = true }
        } else {
            navController.navigate(BottomTab.Profile.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    // 资源闸门只允许出现在真正请求资源的页面：广播剧全屏播放器、小说正文、漫画阅读器。
    // 列表、详情和普通浏览不被资源密码弹窗遮挡；首页仅在“没有任何内容可渲染”的错误态例外（见下方第三个条件）。
    val resourceActionRoute = showFullPlayer ||
        currentRoute?.startsWith("book/reader/") == true ||
        currentRoute?.startsWith("comic/reader/") == true ||
        // 首页没有任何内容可渲染时（新装 + 服务端 460），错误页就是用户唯一看得见的界面；
        // 此时必须允许闸门弹窗，否则既输不了密码也点不到试用，资源密码一开就是死屏。
        (currentRoute == BottomTab.Home.route && homeState.error != null &&
            homeState.columns.isEmpty() && homeState.banners.isEmpty())
    val suppressResourcePasswordDialog = !resourceActionRoute ||
        currentRoute == BottomTab.Profile.route ||
        currentRoute == BottomTab.Downloads.route ||
        (currentRoute == BottomTab.Chase.route && chaseOpenedFromProfile) ||
        currentRoute?.startsWith("profile/") == true ||
        currentRoute == "network_diagnostics" ||
        currentRoute == "environment_diagnostics"

    // 启动页结束后加载一次全局控制配置。页面切换时不再重复发起网络请求和重组导航树。
    LaunchedEffect(isSplashActive, appControlState.isLoading, appControlState.hasAuthoritativeConfig) {
        if (
            !isSplashActive &&
            !appControlState.isLoading &&
            !appControlState.hasAuthoritativeConfig &&
            !appControlStartupRetryAttempted
        ) {
            appControlStartupRetryAttempted = true
            viewModel.loadAppControl()
        }
    }

    CompositionLocalProvider(
        LocalGlobalSnackbarHost provides globalSnackbarHostState,
        LocalGlobalLoadingOverlay provides globalLoadingOverlayState,
        LocalOverscrollConfiguration provides null
    ) {
    Box(Modifier.fillMaxSize()) {
        // 后端状态确认前不挂载业务 NavHost，避免断网启动时先创建/显示首页再跳离线页。
        // 检查完成后离线模式直接以 network_failure 作为首个目的地；在线模式才进入首页。
        if (backendState.isChecking) {
            AppLoadingPage(modifier = Modifier.fillMaxSize().padding(start = navigationRailWidth))
        } else {
        NavHost(
            navController = navController,
            startDestination = if (backendState.offlineCacheMode) "network_failure" else BottomTab.Home.route,
            modifier = Modifier.fillMaxSize().padding(start = navigationRailWidth),
            enterTransition = {
                if (splashActionDispatching || isDirectTabSwitch(initialState.destination.route, targetState.destination.route)) {
                    EnterTransition.None
                } else {
                    appStandardPageEnterTransition()
                }
            },
            // 覆盖进入时底层页面保持静止，只移动新页面；启动图动作分发期间禁用页面动画，避免撤罩时露出首页过渡帧。
            exitTransition = { ExitTransition.None },
            // 返回时先直接露出已保留的底层页面，只让当前覆盖页退出。
            popEnterTransition = { EnterTransition.None },
            popExitTransition = {
                if (splashActionDispatching || isDirectTabSwitch(initialState.destination.route, targetState.destination.route)) {
                    ExitTransition.None
                } else {
                    appStandardPageExitTransition()
                }
            }
        ) {
            composable(BottomTab.Home.route) {
                HomeScreen(
                    viewModel = viewModel,
                    onNavigateToDramaList = {
                        navController.navigate(BottomTab.Dramas.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToComicList = {
                        showFullPlayer = false
                        val targetRoute = if (AppFeatureVisibility.COMMUNITY_ENABLED) {
                            BottomTab.Comics.route
                        } else {
                            BottomTab.Dramas.route
                        }
                        navController.navigate(targetRoute) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToBookList = {
                        showFullPlayer = false
                        navController.navigate(BottomTab.Books.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToDetail = { dramaId ->
                        navigateToDramaDetailFast(dramaId)
                    },
                    onNavigateToComicDetail = { comicId ->
                        showFullPlayer = false
                        navController.navigate("comic/detail/$comicId")
                    },
                    onNavigateToBookDetail = { bookId ->
                        showFullPlayer = false
                        navController.navigate("book/detail/$bookId")
                    },
                    onNavigateToSearch = {
                        navController.navigate("search")
                    },
                    onNavigateToMessages = {
                        navController.navigate(AppRoute.ProfileMessages)
                    },
                    onNavigateToDownloads = {
                        navController.navigate(BottomTab.Downloads.route)
                    },
                    onNavigateToHistory = {
                        navController.navigate("profile/history")
                    },
                    bottomContentPadding = mainTabBottomContentPadding
                )
            }

            composable(BottomTab.Dramas.route) {
                DramaListScreen(
                    viewModel = viewModel,
                    onNavigateToDetail = { dramaId ->
                        navigateToDramaDetailFast(dramaId)
                    },
                    onNavigateToComicDetail = { comicId ->
                        showFullPlayer = false
                        navController.navigate("comic/detail/$comicId")
                    },
                    onNavigateToBookDetail = { bookId ->
                        showFullPlayer = false
                        navController.navigate("book/detail/$bookId")
                    },
                    onNavigateToSearch = { navController.navigate("search") },
                    bottomContentPadding = mainTabBottomContentPadding
                )
            }

            composable(BottomTab.Play.route) {
                val routePlayerState by playerManager.state.collectAsStateWithLifecycle()
                // 远程分集解析期间 currentUrl 仍为空，但播放任务已经存在；此时应显示
                // 播放器自己的统一加载页，不能误报“还没有正在播放的内容”。
                if (routePlayerState.currentUrl != null || routePlayerState.isLoading || routePlayerState.playlist.isNotEmpty()) {
                    FullPlayerScreen(
                        playerManager = playerManager,
                        playerState = routePlayerState,
                        downloadManager = downloadManager,
                        isVip = isVip,
                        vipPermanent = profileState.vipStatus.vipPermanent,
                        vipLevel = profileState.vipStatus.vipLevel,
                        isCloudLoggedIn = profileState.isCloudLoggedIn,
                        onRequireVip = requireDownloadVip,
                        onBuyDownloadTickets = { pairs, callback -> viewModel.buyDownloadTicketPairs(pairs, callback) },
                        onResolveDownloadLinks = { pairs, callback -> viewModel.resolveDramaDownloadLinks(pairs, callback) },
                        onOpenDownloads = {
                            navController.navigate(BottomTab.Downloads.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        coinBalance = profileState.coinWallet.balance,
                        onOpenCurrentDetail = ::openCurrentDramaDetailFromPlayer,
                        onLikeDrama = { dramaId -> viewModel.toggleDramaLike(dramaId) },
                        onToggleFavorite = { dramaId -> viewModel.toggleCloudFavoriteByDramaId(dramaId) },
                        favoriteDramaIds = favoriteDramaIds,
                        onTipDrama = { dramaId, amount -> viewModel.tipDrama(dramaId, amount) },
                        onBack = { navigateBackOrHome() }
                    )
                } else {
                    PlaceholderScreen(title = "播放", message = "还没有正在播放的内容")
                }
            }


            composable(BottomTab.Comics.route) {
                if (AppFeatureVisibility.COMMUNITY_ENABLED) {
                    FoxHubScreen(
                        viewModel = viewModel,
                        onMessages = { navController.navigate(AppRoute.ProfileMessages) },
                        onRequireLogin = { navController.navigate(AppRoute.ProfileLogin) },
                        onOpenMine = {
                            val currentUserId = viewModel.profileState.value.user?.userId.orEmpty()
                            if (currentUserId.isBlank()) {
                                navController.navigate(AppRoute.ProfileLogin)
                            } else {
                                navController.navigate(AppRoute.communityUser(currentUserId))
                            }
                        },
                        onOpenUser = { userId -> navController.navigate(AppRoute.communityUser(userId)) },
                        onOpenLinkedContent = { type, id ->
                            when (type) {
                                "comic" -> navController.navigate("comic/detail/$id")
                                "book" -> navController.navigate("book/detail/$id")
                                else -> navigateToDramaDetailFast(id)
                            }
                        },
                        initialGroupId = pendingCommunityGroupId,
                        onInitialGroupHandled = { pendingCommunityGroupId = null },
                        bottomContentPadding = mainTabBottomContentPadding
                    )
                } else {
                    LaunchedEffect(Unit) { navigateHome() }
                }
            }

            composable(
                route = AppRoute.CommunityUser,
                arguments = listOf(navArgument("userId") { type = NavType.StringType })
            ) { backStackEntry ->
                val userId = Uri.decode(backStackEntry.arguments?.getString("userId").orEmpty())
                if (AppFeatureVisibility.COMMUNITY_ENABLED) {
                    CommunityUserPage(
                        viewModel = viewModel,
                        userId = userId,
                        onBack = { navigateBackOrHome() },
                        onOpenUser = { targetUserId ->
                            if (targetUserId != userId) navController.navigate(AppRoute.communityUser(targetUserId))
                        },
                        onOpenLinkedContent = { type, id ->
                            when (type) {
                                "drama" -> navigateToDramaDetailFast(id)
                                "comic" -> navController.navigate("comic/detail/$id")
                                "book" -> navController.navigate("book/detail/$id")
                            }
                        },
                        bottomContentPadding = secondaryPageBottomContentPadding
                    )
                } else {
                    LaunchedEffect(Unit) { navigateHome() }
                }
            }


            composable(BottomTab.Books.route) {
                val bookListState by viewModel.bookListState.collectAsStateWithLifecycle()
                LaunchedEffect(Unit) {
                    if (bookListState.items.isEmpty() && bookListState.error == null) {
                        viewModel.loadBookList(refresh = true)
                    }
                }
                BookListScreen(
                    books = bookListState.items,
                    isLoading = bookListState.isLoading,
                    error = bookListState.error,
                    onBack = { navigateBackOrHome() },
                    onNavigateToDetail = { bookId ->
                        navController.navigate("book/detail/$bookId")
                    },
                    onNavigateToReader = { bookId ->
                        viewModel.prepareBookReaderFromLastHistory(bookId)
                        navController.navigate("book/reader/$bookId")
                    },
                    onRetry = { viewModel.loadBookList(refresh = true) },
                    bottomContentPadding = 28.dp
                )
            }

            composable(BottomTab.Chase.route) {
                ChasingPage(
                    viewModel = viewModel,
                    initialSection = chasingInitialSection,
                    playerManager = playerManager,
                    bottomContentPadding = mainTabBottomContentPadding,
                    onNavigateToDetail = { dramaId -> navigateToDramaDetailFast(dramaId) },
                    onOpenPlayer = openFullPlayer,
                    onNavigateToBookReader = { bookId ->
                        showFullPlayer = false
                        viewModel.prepareBookReaderFromLastHistory(bookId)
                        navController.navigate("book/reader/$bookId")
                    },
                    onNavigateToBookDetail = { bookId ->
                        showFullPlayer = false
                        navController.navigate("book/detail/$bookId")
                    },
                    onNavigateToComicDetail = { comicId ->
                        showFullPlayer = false
                        navController.navigate("comic/detail/$comicId")
                    },
                    onNavigateToComicReader = { comicId ->
                        showFullPlayer = false
                        navController.navigate("comic/reader/$comicId")
                    },
                    onOpenLocalNovel = {
                        showFullPlayer = false
                        navController.navigate("local/novel/reader")
                    },
                    onOpenDownloads = { navController.navigate(BottomTab.Downloads.route) },
                    onEditingChanged = { chaseEditing = it }
                )
            }

            composable("local/novel/reader") {
                LocalNovelReaderRoute(onBack = { navigateBackOrHome() })
            }

            composable("network_failure") {
                NetworkFailurePage(
                    reason = backendState.message,
                    onRetry = {
                        viewModel.retryBackendConnection { success ->
                            if (success) navigateHome()
                        }
                    },
                    onNetworkDiagnostics = { navController.navigate("network_diagnostics") },
                    onEnvironmentDiagnostics = { navController.navigate("environment_diagnostics") },
                    onDownloads = { navController.navigate(BottomTab.Downloads.route) },
                    onExit = { (context as? Activity)?.finishAffinity() }
                )
            }

            composable("network_diagnostics") {
                NetworkDiagnosticsPage(
                    onBack = { navController.popBackStack() },
                    bottomContentPadding = secondaryPageBottomContentPadding
                )
            }

            composable("environment_diagnostics") {
                EnvironmentDiagnosticsPage(
                    onBack = { navController.popBackStack() },
                    bottomContentPadding = secondaryPageBottomContentPadding
                )
            }

            composable(BottomTab.Downloads.route) {
                DownloadListScreen(
                    viewModel = viewModel,
                    downloadManager = downloadManager,
                    playerManager = playerManager,
                    offlineContentManager = OfflineContentManager,
                    requestedTab = requestedDownloadTab,
                    onBack = { navController.popBackStack() },
                    onOpenPlayer = openFullPlayer,
                    onOpenDrama = { dramaId ->
                        showFullPlayer = false
                        navController.navigate("detail/$dramaId?offline=true")
                    },
                    onOpenBook = { bookId ->
                        showFullPlayer = false
                        navController.navigate("book/detail/$bookId")
                    },
                    onOpenComic = { comicId ->
                        showFullPlayer = false
                        navController.navigate("comic/detail/$comicId")
                    },
                    bottomContentPadding = secondaryPageBottomContentPadding
                )
            }

            composable(BottomTab.Profile.route) {
                ProfileScreen(
                    viewModel = viewModel,
                    playerManager = playerManager,
                    onNavigateToDetail = { dramaId -> navigateToDramaDetailFast(dramaId) },
                    onOpenPlayer = openFullPlayer,
                    onOpenFavorites = {
                        chasingInitialSection = 0
                        chaseOpenedFromProfile = true
                        navController.navigate(BottomTab.Chase.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = false
                        }
                    },
                    onOpenHistory = {
                        chasingInitialSection = 1
                        chaseOpenedFromProfile = true
                        navController.navigate(BottomTab.Chase.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = false
                        }
                    },
                    onSignInCoin = { viewModel.signInCoin() },
                    onOpenDownloads = { navController.navigate(BottomTab.Downloads.route) },
                    onOpenInvite = { navController.navigate("profile/invite") },
                    onOpenVipCenter = { navController.navigate(AppRoute.ProfileVip) },
                    onOpenCoinShop = { navController.navigate("profile/coin_shop") },
                    onOpenComicSources = { navController.navigate("profile/comic_sources") },
                    onOpenResourceAuthorization = { navController.navigate(AppRoute.ProfileResourceAuthorization) },
                    onOpenMessages = { navController.navigate(AppRoute.ProfileMessages) },
                    onOpenDevices = { navController.navigate(AppRoute.ProfileDevices) },
                    onOpenUpdateLogs = { navController.navigate(AppRoute.ProfileUpdateLogs) },
                    onOpenCertificationPage = { showFullPlayer = false; navController.navigate("profile/certification") },
                    onOpenLogin = { navController.navigate(AppRoute.ProfileLogin) },
                    onOpenSettings = { navController.navigate("profile/settings") },
                    onOpenContactPage = {
                        showFullPlayer = false
                        navController.navigate("profile/contact")
                    },
                    bottomContentPadding = profilePageBottomContentPadding
                )
            }

            composable(AppRoute.ProfileLogin) {
                CloudLoginPage(
                    viewModel = viewModel,
                    onBack = { navigateBackOrHome() },
                    onOpenRegister = {
                        navController.navigate(AppRoute.ProfileRegister) {
                            launchSingleTop = true
                        }
                    },
                    onLoginSuccess = navigateHome
                )
            }

            composable(AppRoute.ProfileRegister) {
                CloudRegisterPage(
                    viewModel = viewModel,
                    onBackToLogin = {
                        if (!navController.popBackStack()) {
                            navController.navigate(AppRoute.ProfileLogin) {
                                launchSingleTop = true
                            }
                        }
                    },
                    onRegisterSuccess = navigateHome
                )
            }

            composable(AppRoute.ProfileVip) {
            // 后台「支付入口」关闭后 VIP 页不可达。
            if (!com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("payment")) {
                LaunchedEffect(Unit) { navigateBackOrHome() }
                return@composable
            }
                LaunchedEffect(Unit) { viewModel.loadVipPlans() }
                VipCenterPage(
                    vipStatus = profileState.vipStatus,
                    vipPlans = profileState.vipPlans,
                    lastOrder = profileState.lastVipOrder,
                    isLoading = profileState.isLoading,
                    visiblePaymentOrderNo = profileState.visibleVipPaymentOrderNo,
                    isOpeningPaymentDialog = profileState.isOpeningVipPaymentDialog,
                    bottomContentPadding = secondaryPageBottomContentPadding,
                    onBack = { navigateBackOrHome() },
                    onRedeemCard = { viewModel.redeemVipCard(it) },
                    onCreateOrder = { planId, payMode -> viewModel.createVipOrder(planId, payMode) },
                    onRefreshOrder = { viewModel.refreshVipOrderStatus() },
                    onPaymentDialogPresented = { viewModel.onVipPaymentDialogPresented(it) },
                    onDismissPaymentDialog = { viewModel.dismissVipPaymentDialog(it) },
                    onShowPaymentDialog = { viewModel.showVipPaymentDialog(it) }
                )
            }

            composable(AppRoute.ProfileResourceAuthorization) {
                ResourceAuthorizationPage(
                    viewModel = viewModel,
                    bottomContentPadding = secondaryPageBottomContentPadding,
                    onBack = { navigateBackOrHome() }
                )
            }

            composable(AppRoute.ProfileMessages) {
                LaunchedEffect(Unit) { viewModel.loadUserMessages(silent = true) }
                val visibleMessages = profileState.messages
                MessageCenterPage(
                    messages = visibleMessages,
                    bottomContentPadding = secondaryPageBottomContentPadding,
                    onBack = { navigateBackOrHome() },
                    onRefresh = { viewModel.loadUserMessages() },
                    onMarkAllRead = { viewModel.markMessageRead(all = true) },
                    onMessageClick = { message -> viewModel.markMessageRead(message.id) },
                    onOpenMessage = { message ->
                        when (message.actionType.lowercase()) {
                            "user_profile", "follow" -> if (AppFeatureVisibility.COMMUNITY_ENABLED) {
                                message.actionValue.takeIf { it.isNotBlank() }?.let { userId ->
                                    navController.navigate(AppRoute.communityUser(userId))
                                }
                            } else {
                                val index = profileState.messages.indexOf(message).coerceAtLeast(0)
                                val messageKey = message.id.takeIf { it.isNotBlank() } ?: "index_$index"
                                navController.navigate(AppRoute.profileMessageDetail(messageKey))
                            }
                             "community_post", "community_reply", "community_like", "post" -> if (AppFeatureVisibility.COMMUNITY_ENABLED) {
                                 message.actionValue.takeIf { it.isNotBlank() }?.let { postId ->
                                     viewModel.loadCommunityPost(postId)
                                     navController.navigate(BottomTab.Comics.route)
                                 }
                             } else {
                                val index = profileState.messages.indexOf(message).coerceAtLeast(0)
                                val messageKey = message.id.takeIf { it.isNotBlank() } ?: "index_$index"
                                 navController.navigate(AppRoute.profileMessageDetail(messageKey))
                             }
                             "community_group", "community_group_join", "community_topic", "group", "topic" -> if (AppFeatureVisibility.COMMUNITY_ENABLED) {
                                 message.actionValue.takeIf { it.isNotBlank() }?.let { groupId ->
                                     pendingCommunityGroupId = groupId
                                     navController.navigate(BottomTab.Comics.route)
                                 }
                             } else {
                                 val index = profileState.messages.indexOf(message).coerceAtLeast(0)
                                 val messageKey = message.id.takeIf { it.isNotBlank() } ?: "index_$index"
                                 navController.navigate(AppRoute.profileMessageDetail(messageKey))
                             }
                            "drama" -> message.actionValue.takeIf { it.isNotBlank() }?.let { dramaId ->
                                val commentPart = message.commentId?.takeIf { it.isNotBlank() }?.let { "?commentId=$it" }.orEmpty()
                                val replyPart = message.replyId?.takeIf { it.isNotBlank() }?.let {
                                    if (commentPart.isBlank()) "?replyId=$it" else "&replyId=$it"
                                }.orEmpty()
                                viewModel.loadDramaDetail(dramaId)
                                navController.navigate("detail/$dramaId$commentPart$replyPart")
                            }
                            else -> {
                                val index = profileState.messages.indexOf(message).coerceAtLeast(0)
                                val messageKey = message.id.takeIf { it.isNotBlank() } ?: "index_$index"
                                navController.navigate(AppRoute.profileMessageDetail(messageKey))
                            }
                        }
                    },
                    onOpenUser = { userId ->
                        if (AppFeatureVisibility.COMMUNITY_ENABLED) {
                            navController.navigate(AppRoute.communityUser(userId))
                        }
                    }
                )
            }

            composable(
                route = AppRoute.ProfileMessageDetail,
                arguments = listOf(navArgument("messageId") { type = NavType.StringType })
            ) { backStackEntry ->
                val messageKey = Uri.decode(backStackEntry.arguments?.getString("messageId").orEmpty())
                val detailMessages = profileState.messages
                val selectedMessage = remember(messageKey, detailMessages) {
                    if (messageKey.startsWith("index_")) {
                        messageKey.removePrefix("index_").toIntOrNull()?.let { index ->
                            detailMessages.getOrNull(index)
                        }
                    } else {
                        detailMessages.firstOrNull { it.id == messageKey }
                    }
                }
                LaunchedEffect(messageKey, selectedMessage) {
                    if (selectedMessage == null) viewModel.loadUserMessages(silent = true)
                }
                if (selectedMessage == null && (!profileState.messagesLoadCompleted || profileState.isLoadingMessages)) {
                    AppLoadingPage(modifier = Modifier.fillMaxSize())
                } else if (selectedMessage == null) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = profileState.messagesError ?: "这条消息不存在或已被删除",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AppPrimaryButton(text = "返回", onClick = { navigateBackOrHome() })
                            AppPrimaryButton(text = "重新加载", onClick = { viewModel.loadUserMessages() })
                        }
                    }
                } else {
                    MessageDetailPage(
                        message = selectedMessage,
                        bottomContentPadding = secondaryPageBottomContentPadding,
                        onBack = { navigateBackOrHome() },
                        onAction = { message ->
                            when (message.actionType.lowercase()) {
                                "url" -> message.actionValue.takeIf { it.isNotBlank() }?.let { url ->
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                }
                                 "user_profile", "follow" -> if (AppFeatureVisibility.COMMUNITY_ENABLED) {
                                    message.actionValue.takeIf { it.isNotBlank() }?.let { userId ->
                                        navController.navigate(AppRoute.communityUser(userId))
                                    }
                                }
                                 "community_post", "community_reply", "community_like", "post" -> if (AppFeatureVisibility.COMMUNITY_ENABLED) {
                                     message.actionValue.takeIf { it.isNotBlank() }?.let { postId ->
                                         viewModel.loadCommunityPost(postId)
                                         navController.navigate(BottomTab.Comics.route)
                                     }
                                 }
                                 "community_group", "community_group_join", "community_topic", "group", "topic" -> if (AppFeatureVisibility.COMMUNITY_ENABLED) {
                                     message.actionValue.takeIf { it.isNotBlank() }?.let { groupId ->
                                         pendingCommunityGroupId = groupId
                                         navController.navigate(BottomTab.Comics.route)
                                     }
                                 }
                                else -> {
                                    val dramaId = when (message.actionType.lowercase()) {
                                        "drama" -> message.actionValue.takeIf { it.isNotBlank() }
                                        else -> message.dramaId?.takeIf { it.isNotBlank() }
                                    }
                                    dramaId?.let { targetId ->
                                        val commentPart = message.commentId?.takeIf { it.isNotBlank() }?.let { "?commentId=$it" }.orEmpty()
                                        val replyPart = message.replyId?.takeIf { it.isNotBlank() }?.let {
                                            if (commentPart.isBlank()) "?replyId=$it" else "&replyId=$it"
                                        }.orEmpty()
                                        viewModel.loadDramaDetail(targetId)
                                        navController.navigate("detail/$targetId$commentPart$replyPart")
                                    }
                                }
                            }
                        }
                    )
                }
            }

            composable(AppRoute.ProfileDevices) {
                LaunchedEffect(Unit) { viewModel.loadUserDevices(silent = true) }
                MyDevicesPage(
                    payload = profileState.devicePayload,
                    isLoading = profileState.isLoadingDevices,
                    bottomContentPadding = secondaryPageBottomContentPadding,
                    onBack = { navigateBackOrHome() },
                    onRefresh = { viewModel.loadUserDevices() },
                    onRemove = { deviceId -> viewModel.removeUserDevice(deviceId) }
                )
            }

            composable(AppRoute.ProfileUpdateLogs) {
                UpdateLogsPage(
                    updateLogs = appControlState.config?.updateLogs ?: com.miaowufm.player.data.model.UpdateLogData(),
                    bottomContentPadding = secondaryPageBottomContentPadding,
                    onBack = { navigateBackOrHome() }
                )
            }

            composable("profile/favorites") {
                FavoriteListPage(
                    viewModel = viewModel,
                    bottomContentPadding = mainTabBottomContentPadding,
                    onBack = { navigateBackOrHome() },
                    onNavigateToDetail = { dramaId -> navigateToDramaDetailFast(dramaId) },
                    onNavigateToBookReader = { bookId ->
                        showFullPlayer = false
                        navController.navigate("book/detail/$bookId")
                    },
                    onNavigateToComicDetail = { comicId ->
                        showFullPlayer = false
                        navController.navigate("comic/detail/$comicId")
                    }
                )
            }

            composable("profile/history") {
                PlaybackHistoryPage(
                    viewModel = viewModel,
                    playerManager = playerManager,
                    bottomContentPadding = mainTabBottomContentPadding,
                    onBack = { navigateBackOrHome() },
                    onNavigateToDetail = { dramaId -> navigateToDramaDetailFast(dramaId) },
                    onOpenPlayer = openFullPlayer,
                    onNavigateToBookReader = { bookId ->
                        showFullPlayer = false
                        viewModel.prepareBookReaderFromLastHistory(bookId)
                        navController.navigate("book/reader/$bookId")
                    },
                    onNavigateToBookDetail = { bookId ->
                        showFullPlayer = false
                        navController.navigate("book/detail/$bookId")
                    },
                    onNavigateToComicDetail = { comicId ->
                        showFullPlayer = false
                        navController.navigate("comic/detail/$comicId")
                    },
                    onNavigateToComicReader = { comicId ->
                        showFullPlayer = false
                        navController.navigate("comic/reader/$comicId")
                    }
                )
            }

            composable("profile/book-favorites") {
                FavoriteListPage(
                    viewModel = viewModel,
                    bottomContentPadding = mainTabBottomContentPadding,
                    onBack = { navigateBackOrHome() },
                    onNavigateToDetail = { dramaId -> navigateToDramaDetailFast(dramaId) },
                    onNavigateToBookReader = { bookId ->
                        showFullPlayer = false
                        navController.navigate("book/detail/$bookId")
                    },
                    onNavigateToComicDetail = { comicId ->
                        showFullPlayer = false
                        navController.navigate("comic/detail/$comicId")
                    },
                    initialTab = 1
                )
            }

            composable("profile/book-history") {
                PlaybackHistoryPage(
                    viewModel = viewModel,
                    playerManager = playerManager,
                    bottomContentPadding = mainTabBottomContentPadding,
                    onBack = { navigateBackOrHome() },
                    onNavigateToDetail = { dramaId -> navigateToDramaDetailFast(dramaId) },
                    onOpenPlayer = openFullPlayer,
                    onNavigateToBookReader = { bookId ->
                        showFullPlayer = false
                        viewModel.prepareBookReaderFromLastHistory(bookId)
                        navController.navigate("book/reader/$bookId")
                    },
                    onNavigateToBookDetail = { bookId ->
                        showFullPlayer = false
                        navController.navigate("book/detail/$bookId")
                    },
                    onNavigateToComicDetail = { comicId ->
                        showFullPlayer = false
                        navController.navigate("comic/detail/$comicId")
                    },
                    onNavigateToComicReader = { comicId ->
                        showFullPlayer = false
                        navController.navigate("comic/reader/$comicId")
                    },
                    initialTab = 1
                )
            }

            composable("profile/invite") {
                InvitePage(
                    viewModel = viewModel,
                    siteInfo = appControlState.config?.siteInfo ?: com.miaowufm.player.data.model.SiteInfoConfig(),
                    bottomContentPadding = secondaryPageBottomContentPadding,
                    onBack = { navigateBackOrHome() }
                )
            }

            composable("profile/certification") {
                // 独立路由进入答题认证时也要创建新的页面会话，并在第一帧屏蔽旧题目，避免上次第一题残留。
                val certificationPageSession = rememberSaveable { System.currentTimeMillis() }
                var certificationPageRequested by remember(certificationPageSession) { mutableStateOf(false) }
                LaunchedEffect(certificationPageSession) {
                    viewModel.resetCertificationQuestionsForNewPage()
                    certificationPageRequested = true
                    viewModel.loadCertificationQuestions(silent = true, forceRefresh = true)
                }
                CertificationPage(
                    certification = if (certificationPageRequested) profileState.certification else null,
                    isLoading = !certificationPageRequested || profileState.isLoadingCertification,
                    pageSession = certificationPageSession,
                    bottomContentPadding = secondaryPageBottomContentPadding,
                    onBack = { navigateBackOrHome() },
                    onRefresh = { viewModel.loadCertificationQuestions(silent = true, forceRefresh = true) },
                    onSubmit = { answers, callback -> viewModel.submitCertificationAnswers(answers, showMessage = false, onResult = callback) }
                )
            }

            composable("profile/settings") {
                SettingsPage(
                    viewModel = viewModel,
                    playerManager = playerManager,
                    bottomContentPadding = secondaryPageBottomContentPadding,
                    onBack = { navigateBackOrHome() },
                    onOpenNetworkDiagnostics = { navController.navigate("network_diagnostics") },
                    onOpenEnvironmentDiagnostics = { navController.navigate("environment_diagnostics") },
                    onOpenVip = { navController.navigate(AppRoute.ProfileVip) },
                    onOpenLanWeb = { navController.navigate("profile/lan-web") }
                )
            }

            composable("profile/lan-web") {
                LanWebSettingsPage(
                    bottomContentPadding = secondaryPageBottomContentPadding,
                    onBack = { navigateBackOrHome() }
                )
            }

            composable("profile/coin_shop") {
                CoinShopPage(
                    viewModel = viewModel,
                    bottomContentPadding = secondaryPageBottomContentPadding,
                    onBack = { navigateBackOrHome() }
                )
            }

            composable("profile/comic_sources") {
                ComicSourceSettingsPage(
                    onBack = { navController.popBackStack() },
                    onSourceChanged = { viewModel.onComicSourceChanged() },
                    onOpenSourceHome = {
                        // 先退出设置页，再进入漫画源主页；返回键回到“我的”页而不是设置页。
                        navController.popBackStack()
                        navController.navigate("comic/sources") { launchSingleTop = true }
                    }
                )
            }

            composable(
                route = "comic/sources?query={query}",
                arguments = listOf(navArgument("query") {
                    type = NavType.StringType
                    defaultValue = ""
                })
            ) { backStackEntry ->
                ThirdPartyComicHubPage(
                    initialQuery = backStackEntry.arguments?.getString("query").orEmpty(),
                    onBack = { navigateBackOrHome() },
                    onOpenVip = { navController.navigate(AppRoute.ProfileVip) },
                    onOpenDetail = { comicId ->
                        showFullPlayer = false
                        thirdPartyComicDetailId = comicId
                    }
                )
            }


            composable("profile/contact") {
                val appConfig = appControlState.config
                ContactPage(
                    contact = appConfig?.contact ?: com.miaowufm.player.data.model.ContactConfig(),
                    siteInfo = appConfig?.siteInfo ?: com.miaowufm.player.data.model.SiteInfoConfig(),
                    bottomContentPadding = 28.dp,
                    onBack = { navigateBackOrHome() }
                )
            }

            composable(
                route = "tag/{tag}",
                arguments = listOf(navArgument("tag") { type = NavType.StringType })
            ) { backStackEntry ->
                val tag = backStackEntry.arguments?.getString("tag").orEmpty()
                DramaListScreen(
                    viewModel = viewModel,
                    onBack = { navigateBackOrHome() },
                    onNavigateToDetail = { dramaId -> navigateToDramaDetailFast(dramaId) },
                    onNavigateToComicDetail = { comicId ->
                        showFullPlayer = false
                        navController.navigate("comic/detail/$comicId")
                    },
                    onNavigateToBookDetail = { bookId ->
                        showFullPlayer = false
                        navController.navigate("book/detail/$bookId")
                    },
                    initialTag = tag,
                    bottomContentPadding = secondaryPageBottomContentPadding
                )
            }

            composable(
                route = "detail/{dramaId}?commentId={commentId}&replyId={replyId}&offline={offline}",
                arguments = listOf(
                    navArgument("dramaId") { type = NavType.StringType },
                    navArgument("commentId") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("replyId") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("offline") { type = NavType.BoolType; defaultValue = false }
                )
            ) { backStackEntry ->
                val dramaId = backStackEntry.arguments?.getString("dramaId").orEmpty()
                val commentId = backStackEntry.arguments?.getString("commentId")
                val replyId = backStackEntry.arguments?.getString("replyId")
                val preferOffline = backStackEntry.arguments?.getBoolean("offline") ?: false
                val detailUiState by viewModel.detailState.collectAsStateWithLifecycle()
                val homeUiState by viewModel.homeState.collectAsStateWithLifecycle()
                val dramaListUiState by viewModel.listState.collectAsStateWithLifecycle()
                val dramaRouteReady = detailUiState.dramaId == dramaId
                val dramaRecommendations = remember(
                    dramaId,
                    dramaRouteReady,
                    detailUiState.detail,
                    profileState.favorites,
                    homeUiState.columns,
                    dramaListUiState.items
                ) {
                    recommendDramaItems(
                        currentId = dramaId,
                        currentLabels = detailUiState.detail
                            ?.takeIf { dramaRouteReady }
                            ?.dramaLabelNameList
                            .orEmpty(),
                        favorites = profileState.favorites,
                        historyIds = profileState.playbackRecords.map { it.dramaId },
                        candidates = homeUiState.columns
                            .filter { it.homeContentChannel() == HomeContentChannel.DRAMA }
                            .flatMap { it.data.orEmpty() },
                        comic = false
                    )
                }
                DramaDetailScreen(
                    dramaId = dramaId,
                    viewModel = viewModel,
                    playerManager = playerManager,
                    downloadManager = downloadManager,
                    isVip = isVip,
                    highlightCommentId = commentId,
                    highlightReplyId = replyId,
                    preferOffline = preferOffline,
                    onRequireVip = requireDownloadVip,
                    onOpenDownloads = {
                        navController.navigate(BottomTab.Downloads.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenPlayer = openFullPlayer,
                    onTagSearch = { label ->
                        val tag = label.trim()
                        if (tag.isNotBlank()) {
                            viewModel.openDramaTagList(tag)
                            navController.navigate("tag/${Uri.encode(tag)}")
                        }
                    },
                    recommendations = dramaRecommendations,
                    onRecommendationClick = { targetId -> navigateToDramaDetailFast(targetId) },
                    onShare = {
                        shareMiaoWuContent(
                            context,
                            detailUiState.detail?.takeIf { dramaRouteReady }?.name.orEmpty(),
                            "广播剧"
                        )
                    },
                    onBack = { navigateBackOrHome() }
                )
            }


            composable(
                route = "comic/detail/{comicId}",
                arguments = listOf(navArgument("comicId") { type = NavType.StringType })
            ) { backStackEntry ->
                val comicId = backStackEntry.arguments?.getString("comicId").orEmpty()
                ComicDetailRouteContent(
                    comicId = comicId,
                    viewModel = viewModel,
                    offlineContentTasks = offlineContentTasks,
                    isVip = isVip,
                    onBack = { navigateBackOrHome() },
                    onOpenReader = { targetId -> navController.navigate("comic/reader/$targetId") },
                    onOpenVip = requireDownloadVip,
                    onRecommendationClick = { targetId -> navController.navigate("comic/detail/$targetId") },
                    onMetadataSearch = { query ->
                        if (ComicSourceManager.isExternalContent(comicId)) {
                            navController.navigate("comic/sources?query=${Uri.encode(query)}")
                        } else {
                            viewModel.loadComicList(keyword = query, refresh = true)
                            navController.navigate(
                                if (AppFeatureVisibility.COMMUNITY_ENABLED) BottomTab.Comics.route
                                else BottomTab.Dramas.route
                            )
                        }
                    },
                    onOpenSourceLogin = { navController.navigate("profile/comic_sources") },
                    onOpenSource = { navController.navigate("comic/sources") }
                )
            }

            composable(
                route = "comic/reader/{comicId}",
                arguments = listOf(navArgument("comicId") { type = NavType.StringType })
            ) { backStackEntry ->
                val comicId = backStackEntry.arguments?.getString("comicId").orEmpty()
                val comicDetailState by viewModel.comicDetailState.collectAsStateWithLifecycle()
                val comicReaderRouteReady = comicDetailState.comicId == comicId
                LaunchedEffect(comicId) {
                    if (comicId.isNotBlank() && comicDetailState.detail?.dramaId != comicId) {
                        viewModel.loadComicDetail(comicId)
                    }
                }
                LaunchedEffect(comicDetailState.seriesList.size, comicDetailState.seriesDetail, comicDetailState.currentIndex) {
                    if (comicDetailState.seriesDetail == null && comicDetailState.seriesList.isNotEmpty() && !comicDetailState.isSeriesLoading) {
                        viewModel.selectComicChapter(comicDetailState.currentIndex)
                    }
                }
                ComicReaderScreen(
                    title = comicDetailState.detail?.name?.takeIf { comicReaderRouteReady } ?: "漫画",
                    seriesList = comicDetailState.seriesList.takeIf { comicReaderRouteReady }.orEmpty(),
                    currentIndex = if (comicReaderRouteReady) comicDetailState.currentIndex else 0,
                    seriesDetail = comicDetailState.seriesDetail.takeIf { comicReaderRouteReady },
                    adjacentSeriesDetails = comicDetailState.adjacentSeriesDetails.takeIf { comicReaderRouteReady }.orEmpty(),
                    initialPageIndex = if (comicReaderRouteReady) comicDetailState.initialPageIndex else 0,
                    downloadedChapterIndexes = offlineContentTasks
                        .filter { it.type == OfflineContentType.COMIC && it.contentId == comicId && it.status == DownloadStatus.COMPLETED }
                        .map { it.chapterIndex }
                        .toSet(),
                    downloadingChapterIndexes = offlineContentTasks
                        .filter { it.type == OfflineContentType.COMIC && it.contentId == comicId && it.status != DownloadStatus.COMPLETED }
                        .map { it.chapterIndex }
                        .toSet(),
                    // 只有漫画详情/目录完全没拿到时才整屏 loading。
                    // 切换到其它话时不要整屏挡住，先立即定位到目标章节占位页，等图片地址回来再替换。
                    isLoading = !comicReaderRouteReady || (comicDetailState.isLoading && comicDetailState.seriesList.isEmpty()),
                    error = (comicDetailState.seriesError ?: comicDetailState.error).takeIf { comicReaderRouteReady },
                    onBack = {
                        if (thirdPartyComicReaderId == comicId) {
                            thirdPartyComicReaderId = null
                            navController.popBackStack()
                        } else {
                            navigateBackOrHome()
                        }
                    },
                    onSelectChapter = { index, pageIndex -> viewModel.selectComicChapter(index, pageIndex) },
                    onPrevChapter = { viewModel.selectPrevComicChapter() },
                    onNextChapter = { viewModel.selectNextComicChapter() },
                    onOpenDetail = {
                        if (thirdPartyComicReaderId == comicId) {
                            thirdPartyComicReaderId = null
                            navController.popBackStack()
                        } else if (!navController.popBackStack("comic/detail/$comicId", inclusive = false)) {
                            navController.navigate("comic/detail/$comicId") { launchSingleTop = true }
                        }
                    },
                    onRetry = { viewModel.selectComicChapter(comicDetailState.currentIndex, comicDetailState.initialPageIndex) },
                    onEnsureChapterLoaded = { viewModel.ensureComicChapterLoaded(it) },
                    onSyncProgress = { chapterIndex, pageIndex, pageTotal ->
                        viewModel.syncComicReadProgressAt(chapterIndex, pageIndex = pageIndex, pageTotal = pageTotal, silent = true)
                    }
                )
            }


            composable(
                route = "book/detail/{bookId}",
                arguments = listOf(navArgument("bookId") { type = NavType.StringType })
            ) { backStackEntry ->
                val bookId = backStackEntry.arguments?.getString("bookId").orEmpty()
                val homeState by viewModel.homeState.collectAsStateWithLifecycle()
                val bookListState by viewModel.bookListState.collectAsStateWithLifecycle()
                val searchState by viewModel.searchState.collectAsStateWithLifecycle()
                val bookReaderState by viewModel.bookReaderState.collectAsStateWithLifecycle()
                val favoriteBookIds by viewModel.cloudFavoriteBookIds.collectAsStateWithLifecycle()
                val bookSocial by viewModel.bookSocialState.collectAsStateWithLifecycle()
                val detailState by viewModel.detailState.collectAsStateWithLifecycle()
                val homeBook = homeState.columns
                    .asSequence()
                    .flatMap { it.bookData.orEmpty().asSequence() }
                    .firstOrNull { it.bookId == bookId }
                val listBook = bookListState.items.firstOrNull { it.bookId == bookId }
                    ?: searchState.bookItems.firstOrNull { it.bookId == bookId }
                    ?: OfflineContentManager.offlineBookItem(bookId)
                // NavHost 会先组合目标页面，LaunchedEffect 随后才发起详情请求。
                // 必须按路由 bookId 隔离状态，否则第一帧会短暂显示上一部小说，之后才跳成加载动画。
                val bookRouteReady = bookReaderState.bookId == bookId
                val readerBook = bookReaderState.bookItem?.takeIf { bookRouteReady && it.bookId == bookId }
                val book = when {
                    readerBook != null && !readerBook.displayCoverUrl.isNullOrBlank() -> readerBook
                    listBook != null && !listBook.displayCoverUrl.isNullOrBlank() -> listBook
                    homeBook != null && !homeBook.displayCoverUrl.isNullOrBlank() -> homeBook
                    else -> readerBook ?: listBook ?: homeBook
                }
                val bookRecommendations = remember(
                    bookId,
                    book,
                    profileState.bookFavorites,
                    homeState.columns,
                    bookListState.items,
                    searchState.bookItems
                ) {
                    recommendBookItems(
                        currentId = bookId,
                        currentCategory = book?.categoryName.orEmpty(),
                        favorites = profileState.bookFavorites,
                        historyIds = profileState.bookReadHistory.map { it.bookId },
                        candidates = homeState.columns.flatMap { it.bookData.orEmpty() } + bookListState.items + searchState.bookItems
                    )
                }
                LaunchedEffect(bookId, bookRouteReady) {
                    if (bookId.isNotBlank() && !bookRouteReady) {
                        viewModel.loadBookReader(bookId, loadContent = false)
                    }
                }
                val bookDownloadedChapterIndexes = completedOfflineChapterIndexes(
                    offlineContentTasks,
                    OfflineContentType.BOOK,
                    bookId
                )
                val bookDownloadingChapterIndexes = activeOfflineChapterIndexes(
                    offlineContentTasks,
                    OfflineContentType.BOOK,
                    bookId
                )
                val bookReadRecord = profileState.bookReadHistory.firstOrNull { it.bookId == bookId }
                val hasBookReadHistory = bookReadRecord != null
                BookDetailScreen(
                    book = book,
                    bookTitle = if (bookRouteReady) bookReaderState.bookTitle else book?.bookName.orEmpty(),
                    indexes = if (bookRouteReady) bookReaderState.indexes else emptyList(),
                    currentIdx = if (bookRouteReady) bookReaderState.currentIdx else 0,
                    isLoading = !bookRouteReady || bookReaderState.isLoading,
                    error = bookReaderState.error.takeIf { bookRouteReady },
                    isCloudLoggedIn = profileState.isCloudLoggedIn,
                    isVip = isVip,
                    isFavorite = bookId in favoriteBookIds,
                    hasReadHistory = hasBookReadHistory,
                    bookSocial = bookSocial,
                    coinBalance = profileState.coinWallet.balance,
                    downloadedChapterCount = offlineContentTasks.count { it.type == OfflineContentType.BOOK && it.contentId == bookId && it.status == DownloadStatus.COMPLETED },
                    totalDownloadTaskCount = offlineContentTasks.count { it.type == OfflineContentType.BOOK && it.contentId == bookId },
                    downloadedChapterIndexes = bookDownloadedChapterIndexes,
                    downloadingChapterIndexes = bookDownloadingChapterIndexes,
                    comments = detailState.comments,
                    commentsLoading = detailState.commentsLoading,
                    commentTotal = detailState.commentTotal,
                    focusCommentId = detailState.postedCommentId,
                    focusReplyId = detailState.postedReplyId,
                    onCommentFocusConsumed = { viewModel.consumePostedCommentAnchor() },
                    onBack = { navigateBackOrHome() },
                    onStartReading = {
                        bookReadRecord?.let { viewModel.prepareBookReaderFromHistory(it) }
                        navController.navigate("book/reader/$bookId")
                    },
                    onSelectChapter = { idx ->
                        viewModel.selectBookChapter(idx)
                        navController.navigate("book/reader/$bookId")
                    },
                    onRetry = { if (bookId.isNotBlank()) viewModel.loadBookReader(bookId, loadContent = false, force = true) },
                    onToggleFavorite = { viewModel.toggleBookFavorite(book) },
                    onLikeBook = { viewModel.likeBook(bookId) },
                    onTipBook = { amount -> viewModel.tipBook(bookId = bookId, amount = amount) },
                    onOpenComments = {},
                    onRefreshComments = { viewModel.loadDramaComments("book:$bookId") },
                    onSubmitComment = { content, uploads -> viewModel.addDramaComment("book:$bookId", content, uploads) },
                    onAddCommentReply = { commentId, replyId, content, uploads -> viewModel.addCommentReply(commentId, content, replyId, uploads) },
                    onDeleteComment = { commentId, replyId -> viewModel.deleteDramaComment(commentId, replyId) },
                    onLikeComment = { commentId, replyId -> viewModel.likeDramaComment(commentId, replyId) },
                    onDownloadBook = { selectedIndexes -> viewModel.downloadBookChapters(book, selectedIndexes) },
                    onBuyBookDownloadAccess = { selectedIndexes ->
                        val resolvedTitle = book?.bookName?.takeIf { it.isNotBlank() }
                            ?: bookReaderState.bookTitle.takeIf { bookRouteReady }.orEmpty()
                        viewModel.buyBookDownloadTicket(bookId, resolvedTitle) { ok ->
                            if (ok) viewModel.downloadBookChapters(book, selectedIndexes, coinTicketGranted = true)
                        }
                    },
                    onOpenVip = requireDownloadVip,
                    recommendations = bookRecommendations,
                    onRecommendationClick = { targetId -> navController.navigate("book/detail/$targetId") },
                    onShare = {
                        shareMiaoWuContent(
                            context,
                            book?.bookName ?: bookReaderState.bookTitle.takeIf { bookRouteReady }.orEmpty(),
                            "小说"
                        )
                    },
                    bottomContentPadding = 28.dp
                )
            }

            composable(
                route = "book/reader/{bookId}",
                arguments = listOf(navArgument("bookId") { type = NavType.StringType })
            ) { backStackEntry ->
                val bookId = backStackEntry.arguments?.getString("bookId").orEmpty()
                val bookReaderState by viewModel.bookReaderState.collectAsStateWithLifecycle()
                val favoriteBookIds by viewModel.cloudFavoriteBookIds.collectAsStateWithLifecycle()
                val bookSocial by viewModel.bookSocialState.collectAsStateWithLifecycle()
                val bookReaderRouteReady = bookReaderState.bookId == bookId
                LaunchedEffect(bookId, bookReaderState.bookId, bookReaderState.indexes.size, bookReaderState.currentIdx, bookReaderState.content, bookReaderState.isLoading) {
                    // 详情页只加载目录，不加载正文也不上传阅读记录。
                    // 真正进入阅读器后才加载正文，并在内容加载成功后同步阅读记录。
                    if (bookId.isNotBlank() && (bookReaderState.bookId != bookId || bookReaderState.indexes.isEmpty())) {
                        viewModel.loadBookReader(bookId, loadContent = true)
                    } else if (bookId.isNotBlank() && bookReaderState.content == null && !bookReaderState.isLoading && bookReaderState.indexes.isNotEmpty()) {
                        viewModel.selectBookChapter(
                            index = bookReaderState.currentIdx.coerceIn(0, bookReaderState.indexes.lastIndex),
                            initialPageIndex = bookReaderState.initialPageIndex
                        )
                    }
                }
                BookReaderScreen(
                    bookTitle = if (bookReaderRouteReady) bookReaderState.bookTitle else "小说",
                    currentIndex = bookReaderState.currentIndex.takeIf { bookReaderRouteReady },
                    content = bookReaderState.content.takeIf { bookReaderRouteReady },
                    adjacentContents = bookReaderState.adjacentContents.takeIf { bookReaderRouteReady }.orEmpty(),
                    loadingChapterIndexes = bookReaderState.loadingChapterIndexes.takeIf { bookReaderRouteReady }.orEmpty(),
                    chapterLoadErrors = bookReaderState.chapterLoadErrors.takeIf { bookReaderRouteReady }.orEmpty(),
                    indexes = bookReaderState.indexes.takeIf { bookReaderRouteReady }.orEmpty(),
                    currentIdx = if (bookReaderRouteReady) bookReaderState.currentIdx else 0,
                    isLoading = !bookReaderRouteReady || bookReaderState.isLoading,
                    error = bookReaderState.error.takeIf { bookReaderRouteReady },
                    isCloudLoggedIn = profileState.isCloudLoggedIn,
                    isVip = isVip,
                    isFavorite = bookReaderState.bookId in favoriteBookIds,
                    bookSocial = bookSocial,
                    coinBalance = profileState.coinWallet.balance,
                    onBack = { navigateBackOrHome() },
                    onSelectChapter = { chapterIndex, pageIndex ->
                        viewModel.selectBookChapter(chapterIndex, pageIndex)
                    },
                    onRetry = { if (bookId.isNotBlank()) viewModel.loadBookReader(bookId, loadContent = true, force = true) },
                    onToggleFavorite = { viewModel.toggleBookFavorite() },
                    onLikeBook = { viewModel.likeBook() },
                    onTipBook = { amount -> viewModel.tipBook(amount = amount) },
                    initialPageIndex = bookReaderState.initialPageIndex,
                    initialPageTotal = bookReaderState.initialPageTotal,
                    downloadedChapterIndexes = offlineContentTasks
                        .filter { it.type == OfflineContentType.BOOK && it.contentId == bookId && it.status == DownloadStatus.COMPLETED }
                        .map { it.chapterIndex }
                        .toSet(),
                    downloadingChapterIndexes = offlineContentTasks
                        .filter { it.type == OfflineContentType.BOOK && it.contentId == bookId && it.status != DownloadStatus.COMPLETED }
                        .map { it.chapterIndex }
                        .toSet(),
                    onEnsureChapterLoaded = { viewModel.ensureBookChapterLoaded(it) },
                    onRetryChapter = { viewModel.retryBookChapter(it) },
                    onSyncProgress = { chapterIndex, pageIndex, pageTotal, progressPercent ->
                        viewModel.syncBookReadProgress(
                            chapterIndex = chapterIndex,
                            pageIndex = pageIndex,
                            pageTotal = pageTotal,
                            progressPercent = progressPercent,
                            silent = true
                        )
                    },
                    onOpenBookDetail = { navController.navigate("book/detail/$bookId") },
                    bottomContentPadding = 0.dp
                )
            }

            composable("search") {
                SearchScreen(
                    viewModel = viewModel,
                    onBack = { navigateBackOrHome() },
                    onNavigateToDetail = { dramaId ->
                        navigateToDramaDetailFast(dramaId)
                    },
                    onNavigateToComicDetail = { comicId ->
                        showFullPlayer = false
                        navController.navigate("comic/detail/$comicId")
                    },
                    onNavigateToBookReader = { bookId ->
                        showFullPlayer = false
                        navController.navigate("book/detail/$bookId")
                    }
                )
            }
        }
        }

        // 第三方漫画源详情必须复用标准覆盖页：源列表留在底层组合树中，返回时不重新请求/重建上层页面。
        AppPageCoverHost(
            target = thirdPartyComicDetailId,
            modifier = Modifier
                .padding(start = navigationRailWidth)
                .zIndex(55f),
            onBack = { thirdPartyComicDetailId = null }
        ) { comicId ->
            // This is composed inside the visible detail cover, after the host handler. It gives
            // Android's physical Back action an unambiguous path to the still-composed source home.
            BackHandler(enabled = thirdPartyComicReaderId == null && !showFullPlayer) {
                thirdPartyComicDetailId = null
            }
            ComicDetailRouteContent(
                comicId = comicId,
                viewModel = viewModel,
                offlineContentTasks = offlineContentTasks,
                isVip = isVip,
                onBack = { thirdPartyComicDetailId = null },
                onOpenReader = { targetId ->
                    thirdPartyComicReaderId = targetId
                },
                onOpenVip = {
                    thirdPartyComicDetailId = null
                    requireDownloadVip()
                },
                onRecommendationClick = { targetId -> thirdPartyComicDetailId = targetId },
                onMetadataSearch = { query ->
                    if (ComicSourceManager.isExternalContent(comicId)) {
                        thirdPartyComicDetailId = null
                        navController.navigate("comic/sources?query=${Uri.encode(query)}")
                    } else {
                        viewModel.loadComicList(keyword = query, refresh = true)
                        navController.navigate(
                            if (AppFeatureVisibility.COMMUNITY_ENABLED) BottomTab.Comics.route
                            else BottomTab.Dramas.route
                        )
                    }
                },
                onOpenSourceLogin = {
                    thirdPartyComicDetailId = null
                    navController.navigate("profile/comic_sources")
                },
                onOpenSource = { thirdPartyComicDetailId = null }
            )
        }

        AppPageCoverHost(
            target = thirdPartyComicReaderId,
            modifier = Modifier.padding(start = navigationRailWidth).zIndex(60f),
            onBack = { thirdPartyComicReaderId = null }
        ) { comicId ->
            val comicDetailState by viewModel.comicDetailState.collectAsStateWithLifecycle()
            val ready = comicDetailState.comicId == comicId
            LaunchedEffect(comicId) {
                if (comicId.isNotBlank() && comicDetailState.detail?.dramaId != comicId) viewModel.loadComicDetail(comicId)
            }
            LaunchedEffect(comicDetailState.seriesList.size, comicDetailState.seriesDetail, comicDetailState.currentIndex) {
                if (comicDetailState.seriesDetail == null && comicDetailState.seriesList.isNotEmpty() && !comicDetailState.isSeriesLoading) {
                    viewModel.selectComicChapter(comicDetailState.currentIndex)
                }
            }
            ComicReaderScreen(
                title = comicDetailState.detail?.name?.takeIf { ready } ?: "漫画",
                seriesList = comicDetailState.seriesList.takeIf { ready }.orEmpty(),
                currentIndex = if (ready) comicDetailState.currentIndex else 0,
                seriesDetail = comicDetailState.seriesDetail.takeIf { ready },
                adjacentSeriesDetails = comicDetailState.adjacentSeriesDetails.takeIf { ready }.orEmpty(),
                initialPageIndex = if (ready) comicDetailState.initialPageIndex else 0,
                downloadedChapterIndexes = offlineContentTasks.filter { it.type == OfflineContentType.COMIC && it.contentId == comicId && it.status == DownloadStatus.COMPLETED }.map { it.chapterIndex }.toSet(),
                downloadingChapterIndexes = offlineContentTasks.filter { it.type == OfflineContentType.COMIC && it.contentId == comicId && it.status != DownloadStatus.COMPLETED }.map { it.chapterIndex }.toSet(),
                isLoading = !ready || (comicDetailState.isLoading && comicDetailState.seriesList.isEmpty()),
                error = (comicDetailState.seriesError ?: comicDetailState.error).takeIf { ready },
                onBack = { thirdPartyComicReaderId = null },
                onSelectChapter = { index, pageIndex -> viewModel.selectComicChapter(index, pageIndex) },
                onPrevChapter = { viewModel.selectPrevComicChapter() },
                onNextChapter = { viewModel.selectNextComicChapter() },
                onOpenDetail = { thirdPartyComicReaderId = null },
                onRetry = { viewModel.selectComicChapter(comicDetailState.currentIndex, comicDetailState.initialPageIndex) },
                onEnsureChapterLoaded = { viewModel.ensureComicChapterLoaded(it) },
                onSyncProgress = { chapterIndex, pageIndex, pageTotal -> viewModel.syncComicReadProgressAt(chapterIndex, pageIndex, pageTotal, silent = true) }
            )
        }

        if (!isSplashActive) {
        val bannedUser = profileState.user
        if (bannedUser?.isBanned == true) {
            AccountBannedOverlay(
                account = bannedUser.account,
                reason = bannedUser.banReason,
                banUntil = bannedUser.banUntil,
                banUntilText = bannedUser.banUntilText,
                banMode = bannedUser.banMode,
                banDays = bannedUser.banDays,
                banStartAt = bannedUser.banStartAt,
                isSubmittingAppeal = profileState.isSubmittingBanAppeal,
                appealMessage = profileState.message,
                appealError = profileState.error,
                onSubmitAppeal = { viewModel.submitBanAppeal(it) },
                onLogout = { viewModel.cloudLogout() }
            )
        }

        if (showMiniPlayer) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = navigationRailWidth, bottom = if (isExpandedNavigation) 18.dp else if (isMainTab) 67.dp else 12.dp),
                contentAlignment = Alignment.Center
            ) {
                MiniPlayerStateHost(
                    playerManager = playerManager,
                    onExpand = openFullPlayer
                )
            }
        }

        val onMainTabClick: (BottomTab) -> Unit = { tab ->
            if (tab.route == BottomTab.Chase.route) chaseOpenedFromProfile = false
            if (tab.route == BottomTab.Play.route && playbackChromeState.hasTrack) {
                openFullPlayer()
            } else if (tab.route == BottomTab.Home.route) {
                navigateHome()
            } else {
                if (tab.route == BottomTab.Books.route || tab.route == BottomTab.Comics.route || tab.route == BottomTab.Chase.route || tab.route == BottomTab.Profile.route) {
                    showFullPlayer = false
                }
                navController.navigate(tab.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = currentDestination?.route != tab.route
                }
            }
        }

        if (chromeVisibleOnCurrentPage && isExpandedNavigation) {
            Box(modifier = Modifier.align(Alignment.CenterStart)) {
                MiaoWuNavigationRail(
                    tabs = bottomTabs,
                    currentRoute = chromeCurrentRoute,
                    onTabClick = onMainTabClick
                )
            }
        }

        if (chromeVisibleOnCurrentPage && !isExpandedNavigation) {
            Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                MiaoWuBottomBar(
                    tabs = bottomTabs,
                    currentRoute = chromeCurrentRoute,
                    onTabClick = onMainTabClick
                )
            }
        }

        AnimatedVisibility(
            visible = showFullPlayer,
            modifier = Modifier.fillMaxSize().zIndex(60f),
            enter = slideInVertically(
                animationSpec = tween(
                    durationMillis = 250,
                    easing = MiaoWuMotion.EmphasizedDecelerate
                ),
                initialOffsetY = { it }
            ),
            exit = slideOutVertically(
                animationSpec = tween(
                    durationMillis = 250,
                    easing = MiaoWuMotion.EmphasizedAccelerate
                ),
                targetOffsetY = { it }
            )
        ) {
            BackHandler(enabled = true) { showFullPlayer = false }
            Box(modifier = Modifier.fillMaxSize()) {
                val overlayPlayerState by playerManager.state.collectAsStateWithLifecycle()
                FullPlayerScreen(
                    playerManager = playerManager,
                    playerState = overlayPlayerState,
                    downloadManager = downloadManager,
                    isVip = isVip,
                    vipPermanent = profileState.vipStatus.vipPermanent,
                    vipLevel = profileState.vipStatus.vipLevel,
                    isCloudLoggedIn = profileState.isCloudLoggedIn,
                    onRequireVip = requireDownloadVip,
                    onBuyDownloadTickets = { pairs, callback -> viewModel.buyDownloadTicketPairs(pairs, callback) },
                    onResolveDownloadLinks = { pairs, callback -> viewModel.resolveDramaDownloadLinks(pairs, callback) },
                    onOpenDownloads = {
                        showFullPlayer = false
                        navController.navigate(BottomTab.Downloads.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    coinBalance = profileState.coinWallet.balance,
                    onOpenCurrentDetail = ::openCurrentDramaDetailFromPlayer,
                    onLikeDrama = { dramaId -> viewModel.toggleDramaLike(dramaId) },
                    onToggleFavorite = { dramaId -> viewModel.toggleCloudFavoriteByDramaId(dramaId) },
                    favoriteDramaIds = favoriteDramaIds,
                    onTipDrama = { dramaId, amount -> viewModel.tipDrama(dramaId, amount) },
                    entrySessionId = playerOverlayEntrySessionId,
                    onBack = { showFullPlayer = false }
                )
            }
        }
    }

    if (appControlState.pendingMaintenance != null && !isSplashActive && !updateHardBlocking) {
        BackHandler(enabled = true) { }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .zIndex(999f)
        )
    }

    if (!startupSequenceActive || updateHardBlocking) {
        when {
            updateHardBlocking -> AppNetworkDialogs(
                state = appControlState,
                suppressResourcePassword = true,
                vipExempt = vipSkipSplashActive,
                showAnnouncement = false,
                onDismissAnnouncement = { },
                onDismissUpdate = { viewModel.dismissUpdateDialog() },
                onOpenResourceAuthorization = { },
                onDismissResourcePassword = { },
                onResourcePasswordTrial = { },
            )
            backendState.installationRequired -> BackendInstallRequiredDialog(backendState)
            backendState.clientSessionError.isNotBlank() && !backendState.offlineCacheMode -> BackendClientSessionErrorDialog(backendState)
            profileState.showDeleteAccountDialog -> DeleteAccountConfirmDialog(
                onDismiss = { viewModel.dismissDeleteCloudAccountDialog() },
                onConfirm = { password, confirmation ->
                    viewModel.confirmDeleteCloudAccount(password, confirmation)
                }
            )
            else -> AppNetworkDialogs(
                state = appControlState,
                suppressResourcePassword = suppressResourcePasswordDialog,
                vipExempt = vipSkipSplashActive,
                showAnnouncement = shouldShowAnnouncement,
                onDismissAnnouncement = { viewModel.dismissAnnouncementDialog() },
                onDismissUpdate = { viewModel.dismissUpdateDialog() },
                onOpenResourceAuthorization = {
                    showFullPlayer = false
                    navController.navigate(AppRoute.ProfileResourceAuthorization) {
                        launchSingleTop = true
                    }
                },
                onDismissResourcePassword = {
                    if (showFullPlayer) {
                        showFullPlayer = false
                    } else {
                        navController.popBackStack()
                    }
                },
                onResourcePasswordTrial = { viewModel.requestResourcePasswordTrial() },
            )
        }
        FanjiaoGlobalLoadingHost(globalLoadingOverlayState)
        GlobalToastOverlay(
            snackbarHostState = globalSnackbarHostState,
            loadingActive = globalLoadingOverlayState.isVisible
        )
        AppGlobalDialogHost()
    }
        }

    if (isSplashActive && !updateHardBlocking) {
        SplashLaunchOverlay(
            config = splashConfig,
            item = selectedSplashItem,
            mediaFile = selectedSplashMediaFile,
            onAction = { item ->
                if (item.actionType.trim().lowercase() != "none" && !splashActionDispatching) {
                    splashActionDispatching = true
                    pendingSplashAction = item
                }
            },
            onSkip = {
                // The artwork and skip control overlap in the Compose hit path.
                // A skip must win even if the artwork also receives that tap.
                pendingSplashAction = null
                splashActionDispatching = false
                splashVisible = false
            },
            onFinish = {
                // 动作正在分发时倒计时/跳过都不能先撤启动图，否则会再次露出首页。
                if (!splashActionDispatching) splashVisible = false
            }
        )
    }

    }
}

@Composable
private fun AccountBannedOverlay(
    account: String,
    reason: String,
    banUntil: Long,
    banUntilText: String,
    banMode: String,
    banDays: Int,
    banStartAt: Long,
    isSubmittingAppeal: Boolean,
    appealMessage: String?,
    appealError: String?,
    onSubmitAppeal: (String) -> Unit,
    onLogout: () -> Unit
) {
    var appealText by rememberSaveable(account, banUntil, reason) { mutableStateOf("") }
    val computedBanUntil = when {
        banUntil > 0 -> banUntil
        banMode == "days" && banDays > 0 -> {
            val startSeconds = if (banStartAt > 0) banStartAt else System.currentTimeMillis() / 1000L
            startSeconds + banDays * 86400L
        }
        else -> 0L
    }
    val untilText = when {
        banUntilText.isNotBlank() && !banUntilText.contains("永久") -> banUntilText
        computedBanUntil > 0 -> java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(computedBanUntil * 1000L))
        else -> "永久封禁"
    }
    val banTimeText = when {
        banMode == "days" && banDays > 0 -> "封禁 $banDays 天，解封时间：$untilText"
        computedBanUntil > 0 -> "解封时间：$untilText"
        else -> "封禁时间：永久封禁"
    }
    Surface(
        modifier = Modifier.fillMaxSize().zIndex(500f),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("解封申诉", style = MaterialTheme.typography.headlineSmall)
                    Text("账号已被封禁，暂时无法使用喵呜FM", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("账号：$account", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(banTimeText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("封禁原因：${reason.ifBlank { "账号已被封禁" }}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    AppTextField(
                        value = appealText,
                        onValueChange = { appealText = it },
                        label = "误封申诉",
                        placeholder = "请说明为什么可能是误封，管理员会在后台查看",
                        singleLine = false
                    )
                    val feedbackText = appealError?.takeIf { it.isNotBlank() } ?: appealMessage?.takeIf { it.isNotBlank() }
                    if (!feedbackText.isNullOrBlank()) {
                        Text(
                            text = feedbackText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!appealError.isNullOrBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    AppSingleLineActionButton(
                        text = if (isSubmittingAppeal) "正在提交申诉..." else "提交误封申诉",
                        onClick = { onSubmitAppeal(appealText) },
                        enabled = !isSubmittingAppeal && appealText.trim().isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    AppPrimaryButton(text = "退出账号", onClick = onLogout, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}


private class SplashAspectFillVideoView(context: android.content.Context) :
    android.view.TextureView(context),
    android.view.TextureView.SurfaceTextureListener {

    private var mediaPlayer: android.media.MediaPlayer? = null
    private var videoPath: String = ""
    private var videoWidth: Int = 0
    private var videoHeight: Int = 0
    private var preparedListener: android.media.MediaPlayer.OnPreparedListener? = null
    private var errorListener: android.media.MediaPlayer.OnErrorListener? = null

    init {
        surfaceTextureListener = this
    }

    val isPlaying: Boolean
        get() = runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false)

    fun setOnPreparedListener(listener: android.media.MediaPlayer.OnPreparedListener?) {
        preparedListener = listener
    }

    fun setOnErrorListener(listener: android.media.MediaPlayer.OnErrorListener?) {
        errorListener = listener
    }

    fun setVideoPath(path: String) {
        videoPath = path
        if (isAvailable) openVideo()
    }

    fun start() {
        runCatching { mediaPlayer?.start() }
    }

    fun stopPlayback() {
        releasePlayer()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        applyCenterCrop()
    }

    override fun onSurfaceTextureAvailable(
        surface: android.graphics.SurfaceTexture,
        width: Int,
        height: Int
    ) {
        openVideo()
    }

    override fun onSurfaceTextureSizeChanged(
        surface: android.graphics.SurfaceTexture,
        width: Int,
        height: Int
    ) {
        applyCenterCrop()
    }

    override fun onSurfaceTextureDestroyed(surface: android.graphics.SurfaceTexture): Boolean {
        releasePlayer()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: android.graphics.SurfaceTexture) = Unit

    private fun openVideo() {
        val path = videoPath.takeIf { it.isNotBlank() } ?: return
        val texture = surfaceTexture ?: return
        releasePlayer()

        val surface = android.view.Surface(texture)
        val player = android.media.MediaPlayer()
        mediaPlayer = player
        try {
            player.setDataSource(path)
            player.setSurface(surface)
            surface.release()
            player.setOnVideoSizeChangedListener { _, width, height ->
                videoWidth = width
                videoHeight = height
                applyCenterCrop()
            }
            player.setOnPreparedListener { prepared ->
                videoWidth = prepared.videoWidth
                videoHeight = prepared.videoHeight
                applyCenterCrop()
                preparedListener?.onPrepared(prepared)
            }
            player.setOnErrorListener { failedPlayer, what, extra ->
                errorListener?.onError(failedPlayer, what, extra) ?: false
            }
            player.prepareAsync()
        } catch (_: Throwable) {
            surface.release()
            releasePlayer()
            errorListener?.onError(
                player,
                android.media.MediaPlayer.MEDIA_ERROR_UNKNOWN,
                0
            )
        }
    }

    private fun applyCenterCrop() {
        if (width <= 0 || height <= 0 || videoWidth <= 0 || videoHeight <= 0) return

        val sourceRatio = videoWidth.toFloat() / videoHeight.toFloat()
        val viewRatio = width.toFloat() / height.toFloat()
        val scaleX: Float
        val scaleY: Float
        if (sourceRatio > viewRatio) {
            // 视频更宽：等比放大到高度铺满，左右超出的部分裁掉。
            scaleX = sourceRatio / viewRatio
            scaleY = 1f
        } else {
            // 视频更高：等比放大到宽度铺满，上下超出的部分裁掉。
            scaleX = 1f
            scaleY = viewRatio / sourceRatio
        }

        setTransform(
            android.graphics.Matrix().apply {
                setScale(scaleX, scaleY, width / 2f, height / 2f)
            }
        )
    }

    private fun releasePlayer() {
        mediaPlayer?.let { player ->
            runCatching { player.reset() }
            runCatching { player.release() }
        }
        mediaPlayer = null
    }
}


@Composable
private fun SplashLaunchOverlay(
    config: SplashConfig?,
    item: SplashItem?,
    mediaFile: java.io.File?,
    onAction: (SplashItem) -> Unit,
    onSkip: () -> Unit,
    onFinish: () -> Unit
) {
    if (config == null || item == null) return
    val isVideo = item.isVideoSplash()
    val localMediaFile = mediaFile?.takeIf { it.isFile && it.length() > 0L } ?: return
    val effective = config.copy(items = listOf(item))
    val totalSeconds = effective.skipSeconds.coerceIn(1, 15)
    var remaining by rememberSaveable(totalSeconds) { mutableIntStateOf(totalSeconds) }
    var finished by remember { mutableStateOf(false) }
    var splashMediaReady by remember(item.imageUrl, localMediaFile.absolutePath, localMediaFile.lastModified(), isVideo) { mutableStateOf(false) }
    var splashVideoView by remember(localMediaFile.absolutePath) { mutableStateOf<SplashAspectFillVideoView?>(null) }
    val context = LocalContext.current
    val splashRequest = remember(localMediaFile.absolutePath, localMediaFile.lastModified()) {
        ImageRequest.Builder(context)
            .data(localMediaFile)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.DISABLED)
            .networkCachePolicy(CachePolicy.DISABLED)
            .build()
    }
    DisposableEffect(localMediaFile.absolutePath, isVideo) {
        onDispose { splashVideoView?.stopPlayback() }
    }
    val splashIsDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val splashLoadingBackground = if (splashIsDark) {
        Color.Black
    } else {
        Color.White
    }
    val splashOnSurface = if (splashIsDark) Color(0xFFF6F4FF) else Color(0xFF181725)
    val splashActionContentColor = if (splashIsDark) Color(0xFF181725) else Color(0xFFF6F4FF)
    val splashSurface = if (splashIsDark) Color.White.copy(alpha = 0.46f) else Color(0xFF111114).copy(alpha = 0.46f)
    val splashSurfaceVariant = if (splashIsDark) Color.White.copy(alpha = 0.40f) else Color(0xFF17171B).copy(alpha = 0.40f)
    val splashBottomScrim = if (splashIsDark) Color.Black else Color.White
    val publishUrl = remember(item.actionValue, item.targetUrl) {
        normalizeSplashPublishUrl(item.targetUrl.ifBlank { item.actionValue })
    }
    val publishDomain = remember(publishUrl) {
        splashPublishDomain(publishUrl)
    }
    val finishSplash = {
        if (!finished) {
            finished = true
            onFinish()
        }
    }
    val openSplashAction = {
        if (!finished) onAction(item)
    }
    val skipSplash = {
        if (!finished) {
            finished = true
            onSkip()
        }
    }

    LaunchedEffect(totalSeconds, splashMediaReady) {
        if (!splashMediaReady) return@LaunchedEffect
        remaining = totalSeconds
        while (remaining > 0 && !finished) {
            delay(1000)
            remaining -= 1
        }
        finishSplash()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(300f),
        color = splashLoadingBackground
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            if (isVideo) {
                AndroidView(
                    factory = { viewContext ->
                        SplashAspectFillVideoView(viewContext).apply {
                            splashVideoView = this
                            setOnPreparedListener { mediaPlayer ->
                                mediaPlayer.isLooping = true
                                mediaPlayer.setVolume(0f, 0f)
                                splashMediaReady = true
                                start()
                            }
                            setOnErrorListener { _, _, _ ->
                                StartupSplashCacheStore.invalidateMedia(context, item)
                                finishSplash()
                                true
                            }
                            // 启动关键路径只播放已经完整下载到 filesDir 的本地视频，绝不重新请求远程 URL。
                            setVideoPath(localMediaFile.absolutePath)
                            requestFocus()
                        }
                    },
                    update = { videoView ->
                        if (!videoView.isPlaying && splashMediaReady && !finished) videoView.start()
                    },
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier.fillMaxSize().appSilentClickable(onClick = openSplashAction)
                )
            } else {
                AsyncImage(
                    model = splashRequest,
                    contentDescription = "喵呜FM 启动素材",
                    modifier = Modifier.fillMaxSize().appSilentClickable(onClick = openSplashAction),
                    contentScale = ContentScale.Crop,
                    onSuccess = { splashMediaReady = true },
                    onError = {
                        StartupSplashCacheStore.invalidateMedia(context, item)
                        finishSplash()
                    }
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to splashBottomScrim.copy(alpha = 0.12f),
                            0.52f to Color.Transparent,
                            0.70f to splashBottomScrim.copy(alpha = 0.26f),
                            1.0f to splashBottomScrim.copy(alpha = 0.78f)
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(start = 24.dp, top = 20.dp, end = 24.dp, bottom = 42.dp),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.Start
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = item.title.ifBlank { "声绘万物，漫听宇宙" },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
                            color = splashOnSurface,
                        maxLines = 2
                    )
                    Text(
                        text = item.subtitle.ifBlank { "好故事，正在发生" },
                        style = MaterialTheme.typography.bodyMedium,
                            color = splashOnSurface.copy(alpha = 0.82f),
                        maxLines = 2
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Surface(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .fillMaxWidth(0.72f)
                        .heightIn(min = 56.dp)
                        .appSilentClickable(onClick = openSplashAction),
                    shape = RoundedCornerShape(99.dp),
                    color = splashSurface,
                    contentColor = splashActionContentColor,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (publishDomain.isNotBlank()) "查看详情" else "开启聆听",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                        )
                        Spacer(Modifier.width(8.dp))
                        androidx.compose.material3.Icon(
                            painter = painterResource(MiaoWuIcons.ChevronRight),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = splashActionContentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(48.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(R.drawable.logo_miaowu),
                        contentDescription = "喵呜FM 应用图标",
                        modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = "喵呜FM",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
                        color = splashOnSurface
                    )
                    Spacer(Modifier.weight(1f))
                    Surface(
                        modifier = Modifier.then(
                            if (effective.showSkip) Modifier.appSilentClickable(onClick = skipSplash) else Modifier
                        ),
                        shape = RoundedCornerShape(99.dp),
                        color = splashSurfaceVariant,
                        contentColor = splashActionContentColor,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp
                    ) {
                        Text(
                            text = if (effective.showSkip) "跳过 ${remaining.coerceAtLeast(0)}" else remaining.coerceAtLeast(0).toString(),
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

private fun normalizeSplashPublishUrl(raw: String): String {
    val value = raw.trim()
    if (value.isBlank()) return ""
    return if (
        value.startsWith("http://", ignoreCase = true) ||
        value.startsWith("https://", ignoreCase = true)
    ) {
        value
    } else {
        "https://$value"
    }
}

private fun splashPublishDomain(url: String): String {
    if (url.isBlank()) return ""
    val host = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("")
        .removePrefix("www.")
        .trim()
    if (host.isNotBlank()) return host
    return url
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore('/')
        .removePrefix("www.")
        .trim()
}
