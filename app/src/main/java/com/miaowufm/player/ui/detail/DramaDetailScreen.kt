package com.miaowufm.player.ui.detail

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.miaowufm.player.ui.common.appSilentClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.miaowufm.player.data.model.DramaDetail
import com.miaowufm.player.data.model.DramaSeries
import com.miaowufm.player.data.model.DramaSeriesDetail
import com.miaowufm.player.data.model.DramaComment
import com.miaowufm.player.R
import com.miaowufm.player.download.AudioDownloadManager
import com.miaowufm.player.download.DownloadStatus
import com.miaowufm.player.download.DownloadTask
import com.miaowufm.player.download.DownloadDirectoryEntry
import com.miaowufm.player.download.DownloadDramaDirectory
import com.miaowufm.player.player.AudioPlayerManager
import com.miaowufm.player.player.TrackInfo
import com.miaowufm.player.ui.MainViewModel
import com.miaowufm.player.ui.CommunityUploadInput
import com.miaowufm.player.ui.LocalGlobalSnackbarHost
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import com.miaowufm.player.ui.appDialogContainerColor
import com.miaowufm.player.ui.common.ExpandableDescriptionCard
import com.miaowufm.player.ui.common.DownloadSelectionBottomSheet
import com.miaowufm.player.ui.common.DirectoryBottomSheet
import com.miaowufm.player.ui.common.AppTabCard
import com.miaowufm.player.ui.common.AppAlertDialog
import com.miaowufm.player.ui.common.AppContinuePlayCard
import com.miaowufm.player.ui.common.AppSecondaryButton
import com.miaowufm.player.ui.common.AppTextButton
import com.miaowufm.player.ui.common.TipCoinDialog
import com.miaowufm.player.ui.common.AppTextField
import com.miaowufm.player.ui.common.AppDialogThreeActionColumn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.miaowufm.player.ui.common.MiaoWuLoadingIndicator
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppPullRefreshBox
import com.miaowufm.player.ui.common.AppContentSkeleton
import com.miaowufm.player.ui.common.AppLoadingPage
import com.miaowufm.player.ui.common.MiaoWuVisualScene
import com.miaowufm.player.ui.common.MiaoWuDetailHero
import com.miaowufm.player.ui.common.AppMediaCover
import com.miaowufm.player.ui.common.AppMediaTitle
import com.miaowufm.player.ui.common.MiaoWuScreenBackground
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuCommentImageStrip
import com.miaowufm.player.ui.common.MiaoWuCommentComposer
import com.miaowufm.player.ui.common.MiaoWuPendingCommentImageStrip
import com.miaowufm.player.ui.common.catgirlEmoteUploadFromAssetUri
import com.miaowufm.player.ui.common.MiaoWuTopBarNavigationIconSize
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.AppPlainIconButton
import com.miaowufm.player.ui.common.AppStatusPill
import com.miaowufm.player.ui.common.AppRecommendationItem
import com.miaowufm.player.ui.common.AppRecommendationSection
import com.miaowufm.player.ui.common.AppTabPageContent
import com.miaowufm.player.ui.common.AppPrimarySwipeTabPages
import com.miaowufm.player.ui.common.AppPrimaryTabProgressState
import com.miaowufm.player.ui.common.AppPrimaryTextTabs
import com.miaowufm.player.ui.common.rememberAppPrimaryTabProgressState

private const val DramaDownloadActionLabel = "下载"

private data class DetailPlayerSnapshot(
    val currentTrack: TrackInfo?,
    val isPlaying: Boolean,
    val isLoading: Boolean,
    val error: String?
)


@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun DramaDetailScreen(
    dramaId: String,
    viewModel: MainViewModel,
    playerManager: AudioPlayerManager,
    downloadManager: AudioDownloadManager,
    isVip: Boolean = false,
    highlightCommentId: String? = null,
    highlightReplyId: String? = null,
    preferOffline: Boolean = false,
    onRequireVip: () -> Unit = {},
    onOpenDownloads: () -> Unit,
    onOpenPlayer: () -> Unit = {},
    onTagSearch: (String) -> Unit = {},
    recommendations: List<AppRecommendationItem> = emptyList(),
    onRecommendationClick: (String) -> Unit = {},
    onShare: () -> Unit = {},
    onBack: () -> Unit
) {
    val state by viewModel.detailState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val playerSnapshotFlow = remember(playerManager) {
        playerManager.state
            .map { state ->
                DetailPlayerSnapshot(
                    currentTrack = state.playlist.getOrNull(state.currentIndex),
                    isPlaying = state.isPlaying,
                    isLoading = state.isLoading,
                    error = state.error
                )
            }
            .distinctUntilChanged()
    }
    val playerSnapshot by playerSnapshotFlow.collectAsStateWithLifecycle(
        initialValue = DetailPlayerSnapshot(
            currentTrack = null,
            isPlaying = false,
            isLoading = false,
            error = null
        )
    )
    val downloadTasks by downloadManager.tasks.collectAsStateWithLifecycle()
    val downloadDirectories by downloadManager.directories.collectAsStateWithLifecycle()
    val completedOfflineTasks = remember(downloadTasks, dramaId) {
        downloadTasks
            .filter { it.dramaId == dramaId && it.status == DownloadStatus.COMPLETED }
            .sortedWith(compareBy<DownloadTask> { it.seriesName }.thenBy { it.seriesId })
    }
    val directorySnapshot = remember(downloadDirectories, dramaId) {
        downloadDirectories.firstOrNull { it.dramaId == dramaId }
    }
    val completedTaskBySeriesId = remember(completedOfflineTasks) {
        completedOfflineTasks.associateBy { it.seriesId }
    }
    val offlineSeriesList = remember(directorySnapshot, completedOfflineTasks) {
        val snapshotEntries = directorySnapshot?.entries.orEmpty()
        if (snapshotEntries.isNotEmpty()) {
            snapshotEntries.sortedBy { it.orderNum }.mapIndexed { index, entry ->
                val task = completedTaskBySeriesId[entry.seriesId]
                DramaSeries(
                    dramaSeriesId = entry.seriesId,
                    name = entry.title.ifBlank { task?.seriesName ?: "第${index + 1}集" },
                    orderNum = entry.orderNum,
                    isRelease = 1,
                    url = task?.let { "download://${it.id}" } ?: "remote://series/${entry.seriesId}",
                    subtitleFileUrl = task?.subtitleUrl ?: entry.subtitleUrl,
                    coverImgUrl = task?.coverUrl ?: entry.coverUrl,
                    dramaId = dramaId
                )
            }
        } else {
            completedOfflineTasks.mapIndexed { index, task ->
                DramaSeries(
                    dramaSeriesId = task.seriesId,
                    name = task.seriesName.ifBlank { task.title.ifBlank { "第${index + 1}集" } },
                    orderNum = index,
                    isRelease = 1,
                    url = "download://${task.id}",
                    subtitleFileUrl = task.subtitleUrl,
                    coverImgUrl = task.coverUrl,
                    dramaId = dramaId
                )
            }
        }
    }
    val offlineDetail = remember(directorySnapshot, completedOfflineTasks, offlineSeriesList, dramaId) {
        completedOfflineTasks.firstOrNull()?.let { firstTask ->
            DramaDetail(
                dramaId = dramaId,
                name = directorySnapshot?.dramaName?.takeIf { it.isNotBlank() }
                    ?: firstTask.dramaName.ifBlank { "本地广播剧" },
                synopsis = "",
                coverImgUrl = directorySnapshot?.coverUrl ?: firstTask.coverUrl,
                stateFlag = "已下载",
                dramaSeriesTotal = offlineSeriesList.size,
                dramaSeriesList = offlineSeriesList,
                playNum = completedOfflineTasks.size.toLong(),
                isRelease = 1
            )
        }
    }
    val onlineRouteReady = state.dramaId == dramaId
    val onlineDetailForRoute = state.detail?.takeIf { onlineRouteReady && it.dramaId == dramaId }
    val useOfflineDetail = offlineDetail != null && (
        (onlineRouteReady && state.error != null) ||
            (preferOffline && onlineDetailForRoute == null) ||
            (preferOffline && state.isLoading)
    )
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val globalSnackbarHostState = LocalGlobalSnackbarHost.current
    val localSnackbarHostState = remember { SnackbarHostState() }
    val snackbarHostState = globalSnackbarHostState ?: localSnackbarHostState
    var showDramaDirectory by remember(dramaId) { mutableStateOf(false) }
    var showDownloadSelection by remember(dramaId) { mutableStateOf(false) }
    var isPreparingDownload by remember(dramaId) { mutableStateOf(false) }
    var pendingPlaySeriesId by remember(dramaId) { mutableStateOf<String?>(null) }
    var pendingCoinDownload by remember(dramaId) { mutableStateOf<Pair<DramaDetail, List<DramaSeries>>?>(null) }
    var selectedDetailTab by rememberSaveable(dramaId) { mutableStateOf(0) }
    var detailCommentText by remember(dramaId) { mutableStateOf("") }
    var detailCommentImageUris by remember(dramaId) { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    val detailCommentImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        detailCommentImageUris = (detailCommentImageUris + uris).distinct().take(4)
    }
    var replyTargetCommentId by remember(dramaId) { mutableStateOf<String?>(null) }
    var replyTargetReplyId by remember(dramaId) { mutableStateOf<String?>(null) }
    var replyTargetName by remember(dramaId) { mutableStateOf<String?>(null) }
    val commentInputFocusRequester = remember { FocusRequester() }
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val episodeListState = rememberSaveable(dramaId, "episodes", saver = LazyListState.Saver) { LazyListState() }
    val commentListState = rememberSaveable(dramaId, "comments", saver = LazyListState.Saver) { LazyListState() }
    val detailInfoListState = rememberSaveable(dramaId, "info", saver = LazyListState.Saver) { LazyListState() }
    val topBarCollapseThresholdPx = with(density) { 72.dp.roundToPx() }
    LaunchedEffect(playerSnapshot.currentTrack?.seriesId, playerSnapshot.isLoading, playerSnapshot.error, pendingPlaySeriesId) {
        val pending = pendingPlaySeriesId ?: return@LaunchedEffect
        if (playerSnapshot.error != null || (playerSnapshot.currentTrack?.seriesId == pending && !playerSnapshot.isLoading)) {
            pendingPlaySeriesId = null
        }
    }

    val detailInfoScrollPx by remember {
        derivedStateOf {
            if (detailInfoListState.firstVisibleItemIndex > 0) topBarCollapseThresholdPx
            else detailInfoListState.firstVisibleItemScrollOffset
        }
    }
    val detailTopBarTitleAlpha by remember(topBarCollapseThresholdPx) {
        derivedStateOf {
            (detailInfoScrollPx.toFloat() / topBarCollapseThresholdPx).coerceIn(0f, 1f)
        }
    }
    val detailHeroAvailable = if (useOfflineDetail) {
        offlineDetail != null
    } else {
        onlineRouteReady && !state.isLoading && state.error == null && onlineDetailForRoute != null
    }
    val detailStatusBarHeight = WindowInsets.statusBars
        .asPaddingValues()
        .calculateTopPadding()
    val detailTopBarHeight = detailStatusBarHeight + 50.dp

    fun cancelReplyMode(hideKeyboard: Boolean = false) {
        replyTargetCommentId = null
        replyTargetReplyId = null
        replyTargetName = null
        if (hideKeyboard) {
            keyboardController?.hide()
        }
    }

    BackHandler(enabled = selectedDetailTab == 1 && replyTargetCommentId != null) {
        cancelReplyMode(hideKeyboard = true)
    }

    LaunchedEffect(isImeVisible) {
        if (!isImeVisible && selectedDetailTab == 1 && replyTargetCommentId != null) {
            cancelReplyMode()
        }
    }

    LaunchedEffect(dramaId, onlineRouteReady) {
        if (!onlineRouteReady) viewModel.loadDramaDetail(dramaId)
    }

    val detail = onlineDetailForRoute
    val cloudFavoriteIds by viewModel.cloudFavoriteDramaIds.collectAsStateWithLifecycle()

    LaunchedEffect(preferOffline, detail?.dramaId) {
        if (preferOffline && detail?.dramaId == dramaId) {
            viewModel.ensureFullDramaSeriesList(dramaId)
        }
    }

    LaunchedEffect(detail, state.seriesList) {
        val currentDetail = detail ?: return@LaunchedEffect
        val currentSeries = state.seriesList.ifEmpty { currentDetail.dramaSeriesList.orEmpty() }
        if (currentSeries.isNotEmpty()) {
            downloadManager.saveDramaDirectory(
                DownloadDramaDirectory(
                    dramaId = currentDetail.dramaId,
                    dramaName = currentDetail.name,
                    coverUrl = currentDetail.displayCoverUrl,
                    entries = currentSeries.mapIndexed { index, series ->
                        DownloadDirectoryEntry(
                            seriesId = series.dramaSeriesId,
                            title = series.name.ifBlank { "第${index + 1}集" },
                            orderNum = series.orderNum.takeIf { it != 0 } ?: index,
                            subtitleUrl = series.subtitleFileUrl,
                            coverUrl = series.coverImgUrl ?: series.coverUrl
                        )
                    }
                )
            )
        }
    }

    fun enqueueSeriesDownloads(dramaDetail: DramaDetail, seriesToDownload: List<DramaSeries>, coinTicketGranted: Boolean = false) {
        if (seriesToDownload.isEmpty()) return
        if (!isVip && !coinTicketGranted) {
            pendingCoinDownload = dramaDetail to seriesToDownload
            return
        }
        isPreparingDownload = true
        val seedSeries = state.seriesList.ifEmpty { dramaDetail.dramaSeriesList.orEmpty() }
        viewModel.loadFullDramaSeriesDirectory(
            dramaId = dramaDetail.dramaId,
            seedSeries = seedSeries,
            declaredTotal = maxOf(state.seriesTotal, dramaDetail.dramaSeriesTotal)
        ) { fullDirectory ->
            val directory = fullDirectory.ifEmpty { seedSeries }
            if (directory.isNotEmpty()) {
                downloadManager.saveDramaDirectory(
                    DownloadDramaDirectory(
                        dramaId = dramaDetail.dramaId,
                        dramaName = dramaDetail.name,
                        coverUrl = dramaDetail.displayCoverUrl,
                        entries = directory.mapIndexed { index, series ->
                            DownloadDirectoryEntry(
                                seriesId = series.dramaSeriesId,
                                title = series.name.ifBlank { "第${index + 1}集" },
                                orderNum = series.orderNum.takeIf { it != 0 } ?: index,
                                subtitleUrl = series.subtitleFileUrl,
                                coverUrl = series.coverImgUrl ?: series.coverUrl
                            )
                        }
                    )
                )
            }
            val fullById = directory.associateBy { it.dramaSeriesId }
            val selectedFromFullDirectory = seriesToDownload.map { fullById[it.dramaSeriesId] ?: it }
            viewModel.loadVerifiedSeriesDownloadDetails(dramaDetail.dramaId, selectedFromFullDirectory) { loadedDetails ->
                val tasks = createDownloadTasks(dramaDetail, selectedFromFullDirectory, loadedDetails)
                val addedCount = downloadManager.enqueue(tasks)
                isPreparingDownload = false
                scope.launch {
                    when {
                        tasks.isEmpty() -> snackbarHostState.showSnackbar("没有找到可下载的音频地址")
                        addedCount == 0 -> snackbarHostState.showSnackbar("已在下载列表中，无需重复添加")
                        else -> {
                            val result = snackbarHostState.showSnackbar(
                                message = "已加入下载列表：${addedCount} 集",
                                actionLabel = "查看"
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                onOpenDownloads()
                            }
                        }
                    }
                }
            }
        }
    }

    pendingCoinDownload?.let { request ->
        NonVipDownloadDialog(
            count = request.second.size,
            coinBalance = profileState.coinWallet.balance,
            onDismiss = { pendingCoinDownload = null },
            onOpenVip = { pendingCoinDownload = null; onRequireVip() },
            onUseCoin = {
                val current = pendingCoinDownload ?: return@NonVipDownloadDialog
                pendingCoinDownload = null
                viewModel.buyDownloadTickets(current.first.dramaId, current.second.map { it.dramaSeriesId }) { ok ->
                    if (ok) enqueueSeriesDownloads(current.first, current.second, coinTicketGranted = true)
                }
            }
        )
    }

    LaunchedEffect(highlightCommentId, highlightReplyId, state.postedCommentId, state.postedReplyId) {
        if (!highlightCommentId.isNullOrBlank() || !state.postedCommentId.isNullOrBlank()) selectedDetailTab = 1
    }

    LaunchedEffect(state.comments, highlightCommentId, highlightReplyId, state.postedCommentId, state.postedReplyId, state.seriesList.size) {
        val targetComment = state.postedCommentId?.takeIf { it.isNotBlank() }
            ?: highlightCommentId?.takeIf { it.isNotBlank() }
        val targetReply = state.postedReplyId?.takeIf { it.isNotBlank() }
            ?: highlightReplyId?.takeIf { it.isNotBlank() }
        if (targetComment == null && targetReply == null) return@LaunchedEffect
        if (state.comments.isEmpty() || state.commentsLoading) return@LaunchedEffect
        val index = state.comments.indexOfFirst { comment ->
            comment.id == targetComment || (targetReply != null && comment.replies.any { it.id == targetReply })
        }
        val commentSectionIndex = 4 + (state.seriesList.ifEmpty { state.detail?.dramaSeriesList.orEmpty() }).size
        if (index >= 0) {
            selectedDetailTab = 1
            commentListState.animateScrollToItem(commentSectionIndex.coerceAtMost(6))
            if (!state.postedCommentId.isNullOrBlank()) {
                delay(1200L)
                viewModel.consumePostedCommentAnchor()
            }
        } else if (targetComment == highlightCommentId) {
            snackbarHostState.showSnackbar("该评论已删除或不可见")
        }
    }

    MiaoWuScreenBackground {
        Scaffold(
        snackbarHost = { },
        topBar = {},
        bottomBar = {
            if (!useOfflineDetail && onlineRouteReady && !state.isLoading && state.error == null && selectedDetailTab == 1) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding(),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 0.dp
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        CommentInputBar(
                            text = detailCommentText,
                            onTextChange = { detailCommentText = it },
                            imageUris = detailCommentImageUris,
                            onPickImage = { detailCommentImagePicker.launch("image/*") },
                            onPickEmote = { uri ->
                                scope.launch {
                                    val upload = catgirlEmoteUploadFromAssetUri(context, uri) ?: return@launch
                                    val targetCommentId = replyTargetCommentId
                                    val targetReplyId = replyTargetReplyId
                                    if (targetCommentId != null) {
                                        viewModel.addCommentReply(targetCommentId, "", targetReplyId, listOf(upload))
                                        cancelReplyMode()
                                    } else {
                                        viewModel.addDramaComment(dramaId, "", listOf(upload))
                                    }
                                }
                            },
                            onRemoveImage = { uri -> detailCommentImageUris = detailCommentImageUris.filterNot { it == uri } },
                            placeholder = replyTargetName?.let { "回复 $it" } ?: "有什么想法，展开说说",
                            focusRequester = commentInputFocusRequester,
                            onSubmit = {
                                val c = detailCommentText.trim()
                                val selectedUris = detailCommentImageUris
                                if (c.isNotBlank() || selectedUris.isNotEmpty()) {
                                    val targetCommentId = replyTargetCommentId
                                    val targetReplyId = replyTargetReplyId
                                    scope.launch {
                                        val uploads = withContext(Dispatchers.IO) {
                                            selectedUris.mapIndexedNotNull { index, uri ->
                                                context.contentResolver.openInputStream(uri)?.use { stream ->
                                                    val bytes = stream.readBytes()
                                                    if (bytes.isEmpty() || bytes.size > 20 * 1024 * 1024) null else {
                                                        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                                                        val ext = when (mime) { "image/png" -> "png"; "image/webp" -> "webp"; "image/gif" -> "gif"; else -> "jpg" }
                                                        CommunityUploadInput(bytes, "comment-${System.currentTimeMillis()}-$index.$ext", mime)
                                                    }
                                                }
                                            }
                                        }
                                        if (targetCommentId != null) {
                                            viewModel.addCommentReply(targetCommentId, c, targetReplyId, uploads)
                                            replyTargetCommentId = null
                                            replyTargetReplyId = null
                                            replyTargetName = null
                                        } else {
                                            viewModel.addDramaComment(dramaId, c, uploads)
                                        }
                                        detailCommentText = ""
                                        detailCommentImageUris = emptyList()
                                    }
                                }
                            },
                            modifier = Modifier
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if ((!onlineRouteReady || state.isLoading) && !useOfflineDetail) {
            AppLoadingPage(modifier = Modifier.fillMaxSize().padding(padding))
        } else if (state.error != null && onlineRouteReady && !useOfflineDetail) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(state.error!!, color = MaterialTheme.colorScheme.error)
                    AppPrimaryButton(text = "重新加载", onClick = { viewModel.loadDramaDetail(dramaId, force = true) })
                }
            }
        } else {
            val d = if (useOfflineDetail) offlineDetail else onlineDetailForRoute
            if (d == null) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "详情数据暂不可用",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AppPrimaryButton(text = "重新加载", onClick = { viewModel.loadDramaDetail(dramaId, force = true) })
                    }
                }
            } else {
            val onlineSeriesList = state.seriesList.ifEmpty { d.dramaSeriesList ?: emptyList() }
            val mergedOnlineDirectory = remember(onlineSeriesList, offlineSeriesList) {
                val onlineById = onlineSeriesList.associateBy { it.dramaSeriesId }
                (onlineSeriesList + offlineSeriesList.filter { it.dramaSeriesId !in onlineById })
                    .distinctBy { it.dramaSeriesId }
            }
            // 从下载缓存进入时先显示本地保存的完整目录；恢复网络后用在线数据覆盖同集元数据，
            // 同时保留缓存中尚未被当前分页返回的目录项，直到完整在线目录加载完成。
            val seriesList = if (useOfflineDetail) offlineSeriesList else mergedOnlineDirectory
            val seriesTotal = if (useOfflineDetail) seriesList.size else maxOf(state.seriesTotal, d.dramaSeriesTotal, seriesList.size)
            val currentTrack = playerSnapshot.currentTrack
            val currentSeriesId = currentTrack?.seriesId
            val dramaPlaybackHistory = remember(profileState.playbackRecords, d.dramaId) {
                profileState.playbackRecords
                    .filter { it.dramaId == d.dramaId && it.seriesId.isNotBlank() }
                    .sortedByDescending { it.updatedAt }
            }
            val cloudCurrentSeriesId = dramaPlaybackHistory.firstOrNull()?.seriesId
            val displayedCurrentSeriesId = if (currentTrack?.dramaId == d.dramaId) currentSeriesId else cloudCurrentSeriesId
            val episodeProgressMs = remember(dramaPlaybackHistory) {
                dramaPlaybackHistory.distinctBy { it.seriesId }.associate { it.seriesId to it.positionMs.coerceAtLeast(0L) }
            }
            val isCloudFavorite = !useOfflineDetail && d.dramaId in cloudFavoriteIds

            fun isCurrentDramaSeries(targetSeriesId: String): Boolean {
                return currentTrack?.dramaId == d.dramaId && currentSeriesId == targetSeriesId
            }

            fun playSeriesAt(targetIndex: Int, startPositionMs: Long = 0L) {
                if (seriesList.isEmpty()) return
                val safeTargetIndex = targetIndex.coerceIn(0, (seriesList.size - 1).coerceAtLeast(0))
                val targetSeries = seriesList.getOrNull(safeTargetIndex) ?: return

                // 如果点的是正在播放/已选中的同一集，不重新 setPlaylist / reload 音频。
                // 但必须后台刷新服务端最新字幕，避免后台替换自定义字幕后仍沿用旧 TrackInfo。
                if (isCurrentDramaSeries(targetSeries.dramaSeriesId)) {
                    playerManager.refreshCurrentRemoteSubtitle()
                    if (!playerSnapshot.isPlaying) playerManager.togglePlayPause()
                    onOpenPlayer()
                    return
                }

                pendingPlaySeriesId = targetSeries.dramaSeriesId
                val historyStartPosition = if (startPositionMs > 0L) {
                    startPositionMs.coerceAtLeast(0L)
                } else {
                    profileState.playbackRecords
                        .firstOrNull { it.dramaId == d.dramaId && it.seriesId == targetSeries.dramaSeriesId }
                        ?.positionMs
                        ?.coerceAtLeast(0L)
                        ?: 0L
                }

                if (useOfflineDetail) {
                    val startTask = completedTaskBySeriesId[targetSeries.dramaSeriesId]
                    if (startTask == null) {
                        scope.launch { snackbarHostState.showSnackbar("该集尚未下载，联网后可播放或下载") }
                        return
                    }
                    scope.launch {
                        val result = downloadManager.prepareDramaPlayback(d.dramaId, startTask.id)
                        result.fold(
                            onSuccess = { queue ->
                                playerManager.setPlaylist(queue.tracks, queue.startIndex, historyStartPosition)
                                onOpenPlayer()
                            },
                            onFailure = { error ->
                                pendingPlaySeriesId = null
                                snackbarHostState.showSnackbar(error.message ?: "本地播放失败")
                            }
                        )
                    }
                    return
                }
                val tracks = seriesList.map { item ->
                    seriesToPlayableTrack(
                        series = item,
                        detail = state.seriesDetail[item.dramaSeriesId],
                        dramaDetail = d
                    )
                }
                playerManager.setPlaylist(tracks, safeTargetIndex.coerceIn(0, tracks.lastIndex.coerceAtLeast(0)), historyStartPosition)
                onOpenPlayer()
            }

            fun playAllSeries() {
                if (seriesList.isEmpty()) return
                val currentIndex = seriesList.indexOfFirst { it.dramaSeriesId == currentSeriesId && currentTrack.dramaId == d.dramaId }
                if (currentIndex >= 0) {
                    playSeriesAt(currentIndex)
                    return
                }
                val history = profileState.playbackRecords.firstOrNull { it.dramaId == d.dramaId && it.seriesId.isNotBlank() }
                val historyIndex = history?.seriesId?.let { sid -> seriesList.indexOfFirst { it.dramaSeriesId == sid } } ?: -1
                playSeriesAt(if (historyIndex >= 0) historyIndex else 0, history?.positionMs ?: 0L)
            }

            val firstSeries = seriesList.firstOrNull()
            LaunchedEffect(d.dramaId, firstSeries?.dramaSeriesId, state.seriesDetail[firstSeries?.dramaSeriesId]?.playableUrl) {
                val series = firstSeries ?: return@LaunchedEffect
                playerManager.prewarmTrack(seriesToPlayableTrack(series, state.seriesDetail[series.dramaSeriesId], d))
            }

            fun selectDetailTab(tab: Int) {
                val safeTab = tab.coerceIn(0, if (useOfflineDetail) 0 else 1)
                if (safeTab == 0) {
                    replyTargetCommentId = null
                    replyTargetReplyId = null
                    replyTargetName = null
                }
                selectedDetailTab = safeTab
            }

            AppPullRefreshBox(
                refreshing = state.isRefreshing,
                onRefresh = { viewModel.refreshDramaDetailResources(dramaId) },
                modifier = Modifier.fillMaxSize(),
                enabled = !useOfflineDetail
            ) {
            if (detailHeroAvailable) {
                DramaDetailEditorialPage(
                    detail = d,
                    seriesList = seriesList,
                    seriesTotal = seriesTotal,
                    currentSeriesId = displayedCurrentSeriesId,
                    isPlaying = currentTrack?.dramaId == d.dramaId && playerSnapshot.isPlaying,
                    episodeProgressMs = episodeProgressMs,
                    loadingSeriesId = pendingPlaySeriesId,
                    isFavorite = isCloudFavorite,
                    social = state.dramaSocial,
                    coinBalance = profileState.coinWallet.balance,
                    comments = state.comments,
                    commentTotal = state.commentTotal,
                    commentsLoading = state.commentsLoading,
                    selectedTab = selectedDetailTab,
                    isOffline = useOfflineDetail,
                    isSeriesRefreshing = state.isSeriesRefreshing,
                    isSeriesLoadingMore = state.isSeriesLoadingMore,
                    canLoadMoreSeries = state.canLoadMoreSeries,
                    seriesError = state.seriesListError,
                    downloadTasks = downloadTasks,
                    recommendations = recommendations,
                    listState = detailInfoListState,
                    topBarTitleAlpha = detailTopBarTitleAlpha,
                    statusBarHeight = detailStatusBarHeight,
                    topBarHeight = detailTopBarHeight,
                    focusCommentId = state.postedCommentId ?: highlightCommentId,
                    focusReplyId = state.postedReplyId ?: highlightReplyId,
                    onBack = onBack,
                    onShare = onShare,
                    onTagClick = onTagSearch,
                    onFavorite = { if (!useOfflineDetail) viewModel.toggleCloudFavorite(d) },
                    onPlayAll = { playAllSeries() },
                    onPlaySeries = { playSeriesAt(it) },
                    onDownload = { if (!useOfflineDetail) showDownloadSelection = true },
                    onTip = { amount -> if (!useOfflineDetail) viewModel.tipDrama(dramaId, amount) },
                    onTabSelected = ::selectDetailTab,
                    onLoadMoreSeries = { viewModel.loadMoreDramaSeriesList(dramaId) },
                    onRecommendationClick = onRecommendationClick,
                    onFocusConsumed = { viewModel.consumePostedCommentAnchor() },
                    onSubmitComment = { content -> viewModel.addDramaComment(dramaId, content) },
                    onBeginReply = { commentId, replyId, targetName ->
                        replyTargetCommentId = commentId
                        replyTargetReplyId = replyId
                        replyTargetName = targetName.ifBlank { "喵友" }
                        detailCommentText = ""
                        scope.launch {
                            delay(80L)
                            commentInputFocusRequester.requestFocus()
                            keyboardController?.show()
                        }
                    },
                    onDeleteComment = { commentId, replyId -> viewModel.deleteDramaComment(commentId, replyId) },
                    onLikeComment = { commentId, replyId -> viewModel.likeDramaComment(commentId, replyId) }
                )
            } else AppTabPageContent(
                selectedIndex = selectedDetailTab,
                pageCount = if (useOfflineDetail) 1 else 2,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = padding.calculateBottomPadding())
            ) { page ->
                Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = if (page == 0) episodeListState else commentListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = if (page == 1) 82.dp else 0.dp)
                ) {
                item { DetailHeader(detail = d) }

                item {
                    ExpandableDescriptionCard(
                        text = d.synopsis,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        collapsedMaxLines = 4,
                        collapsedHeight = 92.dp,
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                }

                item {
                    d.dramaLabelNameList?.let { labels ->
                        if (labels.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(end = 8.dp)
                            ) {
                                items(labels.distinct()) { label ->
                                    DramaLabelChip(
                                        text = label,
                                        onClick = { onTagSearch(label) }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    val hasPlaybackHistory = profileState.playbackRecords.any { it.dramaId == d.dramaId && it.seriesId.isNotBlank() }
                    val isContinue = (currentTrack?.dramaId == d.dramaId && currentSeriesId != null) || hasPlaybackHistory
                    val isPlayingNow = currentTrack?.dramaId == d.dramaId && playerSnapshot.isPlaying
                    AppContinuePlayCard(
                        isContinue = isContinue,
                        isPlayingNow = isPlayingNow,
                        onClick = { playAllSeries() }
                    )
                }

                if (!useOfflineDetail) {
                    item {
                        DramaSocialCard(
                            title = d.name.ifBlank { "广播剧" },
                            social = state.dramaSocial,
                            coinBalance = profileState.coinWallet.balance,
                            isFavorite = isCloudFavorite,
                            onFavorite = { viewModel.toggleCloudFavorite(d) },
                            onDownload = { showDownloadSelection = true },
                            onTip = { amount -> viewModel.tipDrama(dramaId, amount) }
                        )
                    }

                    item {
                        DetailContentTabs(
                            selectedTab = page,
                            seriesCount = seriesList.size,
                            seriesTotal = seriesTotal,
                            commentTotal = state.commentTotal,
                            onTabSelected = ::selectDetailTab
                        )
                    }
                }

                if (useOfflineDetail || page == 0) {
                    item {
                        DramaEpisodeHorizontalSection(
                            seriesList = seriesList,
                            seriesTotal = seriesTotal,
                            currentSeriesId = displayedCurrentSeriesId,
                            isPlayingNow = currentTrack?.dramaId == d.dramaId && playerSnapshot.isPlaying,
                            episodeProgressMs = episodeProgressMs,
                            loadingSeriesId = pendingPlaySeriesId,
                            isSeriesRefreshing = state.isSeriesRefreshing,
                            seriesListError = state.seriesListError,
                            onOpenDirectory = { showDramaDirectory = true },
                            onPlaySeries = { index -> playSeriesAt(index) }
                        )
                    }

                    if (!useOfflineDetail && recommendations.isNotEmpty()) {
                        item {
                            AppRecommendationSection(
                                items = recommendations,
                                onItemClick = onRecommendationClick,
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(top = 6.dp)
                            )
                        }
                    }

                    if (!useOfflineDetail && (state.isSeriesLoadingMore || state.canLoadMoreSeries)) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (state.isSeriesLoadingMore) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        MiaoWuLoadingIndicator(compact = true, size = 18.dp, strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("正在加载更多剧集...")
                                    }
                                } else {
                                    AppTextButton(
                                        text = "加载更多剧集",
                                        onClick = { viewModel.loadMoreDramaSeriesList(dramaId) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                        ) {
                            CommentSection(
                                comments = state.comments,
                                commentTotal = state.commentTotal,
                                isLoading = state.commentsLoading,
                                focusCommentId = state.postedCommentId ?: highlightCommentId,
                                focusReplyId = state.postedReplyId ?: highlightReplyId,
                                onFocusConsumed = { viewModel.consumePostedCommentAnchor() },
                                onSubmit = { content -> viewModel.addDramaComment(dramaId, content) },
                                onBeginReply = { commentId, replyId, targetName ->
                                    replyTargetCommentId = commentId
                                    replyTargetReplyId = replyId
                                    replyTargetName = targetName.ifBlank { "喵友" }
                                    detailCommentText = ""
                                    scope.launch {
                                        delay(80L)
                                        commentInputFocusRequester.requestFocus()
                                        keyboardController?.show()
                                    }
                                },
                                onDelete = { commentId, replyId -> viewModel.deleteDramaComment(commentId, replyId) },
                                onLike = { commentId, replyId -> viewModel.likeDramaComment(commentId, replyId) }
                            )
                        }
                    }
                }
                }
                }
            }
            }
            val downloadedSeriesIndexes = remember(seriesList, downloadTasks) {
                seriesList.mapIndexedNotNull { index, series ->
                    if (downloadTasks.any { it.seriesId == series.dramaSeriesId && it.status == DownloadStatus.COMPLETED }) index else null
                }.toSet()
            }
            val downloadingSeriesIndexes = remember(seriesList, downloadTasks) {
                seriesList.mapIndexedNotNull { index, series ->
                    if (downloadTasks.any { it.seriesId == series.dramaSeriesId && it.status in setOf(DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED) }) index else null
                }.toSet()
            }
            val currentSeriesIndex = remember(seriesList, displayedCurrentSeriesId) {
                seriesList.indexOfFirst { it.dramaSeriesId == displayedCurrentSeriesId }.takeIf { it >= 0 } ?: 0
            }

            DownloadSelectionBottomSheet(
                visible = showDownloadSelection && !useOfflineDetail,
                title = "选择广播剧剧集下载",
                items = seriesList.mapIndexed { index, series -> series.name.ifBlank { "第${index + 1}集" } },
                itemSuffix = "集",
                        downloadedIndexes = downloadedSeriesIndexes,
                downloadingIndexes = downloadingSeriesIndexes,
                emptyText = "暂无可下载剧集",
                onDismiss = { showDownloadSelection = false },
                onConfirm = { selected ->
                    val selectedSeries = selected.mapNotNull { seriesList.getOrNull(it) }
                    enqueueSeriesDownloads(d, selectedSeries)
                }
            )

            DirectoryBottomSheet(
                visible = showDramaDirectory,
                title = d.name.ifBlank { "剧集目录" },
                items = seriesList.mapIndexed { index, series ->
                    series.name.ifBlank { "第${index + 1}集" }
                },
                currentIndex = currentSeriesIndex,
                itemSuffix = "集",
                currentText = "正在播放",
                downloadedIndexes = downloadedSeriesIndexes,
                downloadingIndexes = downloadingSeriesIndexes,
                emptyText = "暂无目录",
                onDismiss = { showDramaDirectory = false },
                onSelect = { index ->
                    showDramaDirectory = false
                    playSeriesAt(index)
                }
            )
            }
        }
    }
}
}




@Composable
private fun DramaLabelChip(
    text: String,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val isDark = LocalMiaoWuBrandVisuals.current.isDark
    val shape = CircleShape

    Box(
        modifier = Modifier
            .clip(shape)
            .background(accent.copy(alpha = if (isDark) 0.18f else 0.10f))
            .border(
                width = 1.dp,
                color = accent.copy(alpha = if (isDark) 0.42f else 0.24f),
                shape = shape
            )
            .appSilentClickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = accent,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun DramaEpisodeHorizontalSection(
    seriesList: List<DramaSeries>,
    seriesTotal: Int,
    currentSeriesId: String?,
    isPlayingNow: Boolean,
    episodeProgressMs: Map<String, Long>,
    loadingSeriesId: String?,
    isSeriesRefreshing: Boolean,
    seriesListError: String?,
    onOpenDirectory: () -> Unit,
    onPlaySeries: (Int) -> Unit
) {
    val displaySeries = remember(seriesList) { seriesList.mapIndexed { index, series -> index to series } }

    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (seriesTotal > seriesList.size) "剧集 (${seriesList.size}/${seriesTotal})" else "剧集 (${seriesList.size})",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppTextButton(
                    text = "目录",
                    onClick = onOpenDirectory,
                    color = MaterialTheme.colorScheme.onSurface,
                    leadingIcon = MiaoWuIcons.MenuBook,
                    iconSize = 16.dp
                )
            }
        }

        if (isSeriesRefreshing || seriesListError != null) {
            if (seriesListError != null) {
                Text(
                    text = seriesListError,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiaoWuLoadingIndicator(compact = true, size = 18.dp, strokeWidth = 2.dp)
                    Text(
                        text = "正在加载完整剧集列表...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (seriesList.isEmpty()) {
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp).height(96.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("暂无剧集", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(displaySeries, key = { (index, series) -> series.dramaSeriesId.ifBlank { "series_h_$index" } }) { (originalIndex, series) ->
                    DramaEpisodeCard(
                        displayIndex = originalIndex + 1,
                        series = series,
                        isCurrentlyPlaying = currentSeriesId == series.dramaSeriesId,
                        isPlayingNow = isPlayingNow,
                        isLoading = loadingSeriesId == series.dramaSeriesId,
                        playbackPositionMs = episodeProgressMs[series.dramaSeriesId] ?: 0L,
                        onClick = { onPlaySeries(originalIndex) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DramaEpisodeCard(
    displayIndex: Int,
    series: DramaSeries,
    isCurrentlyPlaying: Boolean,
    isPlayingNow: Boolean,
    isLoading: Boolean,
    playbackPositionMs: Long,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.width(164.dp).heightIn(min = 52.dp).appSilentClickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentlyPlaying) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.secondaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        MiaoWuLoadingIndicator(compact = true, size = 16.dp, strokeWidth = 2.dp)
                    } else if (isCurrentlyPlaying) {
                        Icon(
                            iconRes = if (isPlayingNow) MiaoWuIcons.Pause else MiaoWuIcons.Play,
                            contentDescription = if (isPlayingNow) "正在播放" else "已暂停",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            "$displayIndex",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    AutoMarqueeSingleLineText(
                        text = series.name.ifBlank { "第${displayIndex}集" },
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (isCurrentlyPlaying) FontWeight.Bold else FontWeight.SemiBold
                    )
                    if (isLoading || playbackPositionMs > 0L) {
                        Text(
                            text = if (isLoading) "加载中" else "听至 ${formatEpisodePlaybackPosition(playbackPositionMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun formatEpisodePlaybackPosition(positionMs: Long): String {
    val totalSeconds = positionMs.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds) else "%02d:%02d".format(minutes, seconds)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AutoMarqueeSingleLineText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontWeight: FontWeight? = null
) {
    Text(
        text = text,
        modifier = modifier
            .height(22.dp)
            .basicMarquee(iterations = 3),
        style = style,
        color = color,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        textAlign = TextAlign.Start
    )
}






@Composable
private fun DetailContentTabs(
    selectedTab: Int,
    seriesCount: Int,
    seriesTotal: Int,
    commentTotal: Long,
    onTabSelected: (Int) -> Unit
) {
    val tabs = listOf(
        "剧集 ${if (seriesTotal > seriesCount) "$seriesCount/$seriesTotal" else seriesCount.toString()}",
        "评论 ${if (commentTotal > 0) commentTotal.toString() else ""}"
    )
    AppPrimaryTextTabs(
        tabs = tabs.map { it.trim() },
        selectedIndex = selectedTab,
        onSelected = onTabSelected,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun DramaSocialCard(
    title: String,
    social: com.miaowufm.player.data.model.DramaSocialState,
    coinBalance: Int,
    isFavorite: Boolean,
    onFavorite: () -> Unit,
    onDownload: () -> Unit,
    onTip: (Int) -> Unit
) {
    var showTipDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DramaSocialAction(
                    label = if (isFavorite) "已收藏" else "收藏",
                    icon = if (isFavorite) MiaoWuIcons.Favorite else MiaoWuIcons.FavoriteBorder,
                    selected = isFavorite,
                    onClick = onFavorite,
                    modifier = Modifier.weight(1f)
                )
                DramaSocialAction(
                    label = DramaDownloadActionLabel,
                    icon = MiaoWuIcons.Download,
                    onClick = onDownload,
                    modifier = Modifier.weight(1f)
                )
                DramaSocialAction(
                    label = "投币",
                    icon = MiaoWuIcons.Paid,
                    onClick = { showTipDialog = true },
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                "已投 ${social.tipCoinTotal} 喵币 · 余额 ${coinBalance} 喵币",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (showTipDialog) {
        TipCoinDialog(
            title = title,
            coinBalance = coinBalance,
            onDismiss = { showTipDialog = false },
            onTip = { amount ->
                showTipDialog = false
                onTip(amount)
            }
        )
    }
}


@Composable
private fun DramaSocialAction(
    label: String,
    icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false
) {
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(MaterialTheme.shapes.large)
            .appSilentClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                iconRes = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = contentColor
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                color = contentColor,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}


@Composable
internal fun CommentSection(
    comments: List<DramaComment>,
    commentTotal: Long,
    isLoading: Boolean,
    focusCommentId: String? = null,
    focusReplyId: String? = null,
    onFocusConsumed: () -> Unit = {},
    onSubmit: (String) -> Unit,
    onBeginReply: (commentId: String, replyId: String?, targetName: String) -> Unit,
    onDelete: (String, String?) -> Unit,
    onLike: (String, String?) -> Unit
) {
    var sortMode by remember { mutableStateOf("热度") }
    LaunchedEffect(focusCommentId, focusReplyId, comments) {
        if (!focusCommentId.isNullOrBlank() || !focusReplyId.isNullOrBlank()) {
            sortMode = "时间"
            delay(1200L)
            onFocusConsumed()
        }
    }
    val shownComments = remember(comments, sortMode) {
        if (sortMode == "时间") comments.sortedByDescending { it.createdAt } else comments.sortedByDescending { it.likeCount }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("热门评论", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            CommentSortButton("热度", selected = sortMode == "热度") { sortMode = "热度" }
            Text("  |  ", color = MaterialTheme.colorScheme.outlineVariant, fontSize = 16.sp)
            CommentSortButton("时间", selected = sortMode == "时间") { sortMode = "时间" }
        }

        if (isLoading && shownComments.isNotEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().height(32.dp),
                contentAlignment = Alignment.Center
            ) {
                MiaoWuLoadingIndicator(compact = true, size = 22.dp, strokeWidth = 2.dp)
            }
        }

        if (isLoading && shownComments.isEmpty()) {
            AppContentSkeleton(
                modifier = Modifier.fillMaxWidth(),
                rows = 3,
                showHero = false,
                message = null,
                expandToMaxHeight = false
            )
        } else if (shownComments.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(vertical = 26.dp), contentAlignment = Alignment.Center) {
                Text("暂无评论，发条友善的评论再走嘛~", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            shownComments.forEachIndexed { index, comment ->
                CommentCard(
                    comment = comment,
                    highlighted = comment.id == focusCommentId || comment.replies.any { it.id == focusReplyId },
                    highlightReplyId = focusReplyId,
                    onBeginReply = onBeginReply,
                    onDelete = onDelete,
                    onLike = onLike
                )
                if (index != shownComments.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
                }
            }
        }
        }
    }
}

@Composable
private fun CommentSortButton(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        modifier = Modifier.appSilentClickable(onClick = onClick).padding(horizontal = 2.dp, vertical = 4.dp),
        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        style = MaterialTheme.typography.labelLarge
    )
}

@Composable
private fun CommentInputBar(
    text: String,
    onTextChange: (String) -> Unit,
    imageUris: List<android.net.Uri>,
    onPickImage: () -> Unit,
    onPickEmote: (android.net.Uri) -> Unit,
    onRemoveImage: (android.net.Uri) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "有什么想法，展开说说",
    focusRequester: FocusRequester? = null
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (imageUris.isNotEmpty()) {
            MiaoWuPendingCommentImageStrip(
                imageUris = imageUris,
                onRemoveImage = onRemoveImage,
                imageSize = 52.dp
            )
        }
        MiaoWuCommentComposer(
            value = text,
            onValueChange = onTextChange,
            onPickImage = onPickImage,
            onPickEmote = onPickEmote,
            onSubmit = onSubmit,
            canSubmit = text.trim().isNotEmpty() || imageUris.isNotEmpty(),
            placeholder = placeholder,
            focusRequester = focusRequester
        )
    }
}

@Composable
private fun CommentActionButton(
    icon: Int,
    text: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(MaterialTheme.shapes.medium)
            .appSilentClickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = contentColor)
        if (text.isNotBlank()) {
            Spacer(Modifier.width(3.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, color = contentColor)
        }
    }
}

@Composable
private fun CommentCard(
    comment: DramaComment,
    highlighted: Boolean = false,
    highlightReplyId: String? = null,
    onBeginReply: (commentId: String, replyId: String?, targetName: String) -> Unit,
    onDelete: (String, String?) -> Unit,
    onLike: (String, String?) -> Unit
) {
    var expanded by remember(comment.id, comment.replyCount) { mutableStateOf(comment.replies.isNotEmpty() && comment.replyCount <= 3) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (highlighted) {
                    Modifier
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.56f), MaterialTheme.shapes.large)
                        .padding(horizontal = 8.dp)
                } else Modifier
            )
            .padding(vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            CommentAvatar(comment = comment)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                comment.nickname.ifBlank { "喵友" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (comment.isAdmin) CommentAdminBadge(label = comment.adminBadge.ifBlank { "管理员" })
                            if (comment.isCertified) CommentCertifiedBadge(label = comment.certificationLabel.ifBlank { "认证用户" })
                            if (comment.isVip) CommentVipBadge(permanent = comment.vipPermanent, level = comment.vipLevel)
                        }
                        Text(
                            formatCommentTime(comment.createdAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                }

                if (comment.content.isNotBlank()) {
                    Text(comment.content, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                }
                DramaCommentImageStrip(comment.imageUrls)

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CommentActionButton(
                        icon = if (comment.liked) MiaoWuIcons.Favorite else MiaoWuIcons.FavoriteBorder,
                        text = if (comment.likeCount > 0) comment.likeCount.toString() else "点赞",
                        selected = comment.liked,
                        onClick = { onLike(comment.id, null) }
                    )
                    CommentActionButton(
                        icon = MiaoWuIcons.Reply,
                        text = "回复",
                        onClick = { onBeginReply(comment.id, null, comment.nickname.ifBlank { "喵友" }) }
                    )
                    if (comment.canDelete) {
                        CommentActionButton(
                            icon = MiaoWuIcons.DeleteOutline,
                            text = "删除",
                            onClick = { onDelete(comment.id, null) }
                        )
                    }
                    if (comment.replyCount > 0 || comment.replies.isNotEmpty()) {
                        CommentActionButton(
                            icon = if (expanded) MiaoWuIcons.ExpandLess else MiaoWuIcons.ExpandMore,
                            text = if (expanded) "收起回复" else "查看 ${comment.replyCount.coerceAtLeast(comment.replies.size)} 条回复",
                            onClick = { expanded = !expanded }
                        )
                    }
                }
            }
        }

        if (expanded && comment.replies.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .padding(start = 54.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                comment.replies.forEach { reply ->
                    ReplyRow(
                        reply = reply,
                        onReply = { replyId, targetName ->
                            onBeginReply(comment.id, replyId, targetName)
                        },
                        onDelete = { replyId -> onDelete(comment.id, replyId) },
                        onLike = { replyId -> onLike(comment.id, replyId) }
                    )
                }
                if (comment.replyCount > comment.replies.size) {
                    Text(
                        "还有 ${comment.replyCount - comment.replies.size} 条回复，刷新评论后可查看更多",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun formatCommentTime(ts: Long): String {
    if (ts <= 0L) return "刚刚"
    val millis = if (ts < 10_000_000_000L) ts * 1000L else ts
    val diff = (System.currentTimeMillis() - millis).coerceAtLeast(0L)
    val minute = 60_000L
    val hour = 60 * minute
    val day = 24 * hour
    return when {
        diff < minute -> "刚刚"
        diff < hour -> "${diff / minute}分钟前"
        diff < day -> "${diff / hour}小时前"
        diff < 7 * day -> "${diff / day}天前"
        else -> {
            val date = java.util.Date(millis)
            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(date)
        }
    }
}

@Composable
private fun FastAvatarImage(
    url: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val context = LocalContext.current
    val model = remember(url) {
        ImageRequest.Builder(context)
            .data(url)
            .memoryCacheKey(url)
            .diskCacheKey(url)
            .crossfade(false)
            .allowHardware(false)
            .build()
    }
    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        modifier = modifier.clip(CircleShape),
        contentScale = ContentScale.Crop
    )
}

@Composable
private fun ReplyRow(
    reply: com.miaowufm.player.data.model.DramaCommentReply,
    onReply: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onLike: (String) -> Unit
) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(Modifier.size(28.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surface, border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary)) {
            Box(Modifier.fillMaxSize().padding(1.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
                if (!reply.avatarUrl.isNullOrBlank()) {
                    FastAvatarImage(url = reply.avatarUrl, modifier = Modifier.fillMaxSize())
                } else {
                    Image(
                        painter = painterResource(R.drawable.default_avatar_miaowu),
                        contentDescription = "默认头像",
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(reply.nickname.ifBlank { "喵友" }, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (reply.isAdmin) CommentAdminBadge(label = reply.adminBadge.ifBlank { "管理员" })
                if (reply.isCertified) CommentCertifiedBadge(label = reply.certificationLabel.ifBlank { "认证用户" })
                if (reply.isVip) CommentVipBadge(permanent = reply.vipPermanent, level = reply.vipLevel)
                if (!reply.replyToNickname.isNullOrBlank()) {
                    Text("回复", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(reply.replyToNickname ?: "喵友", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (reply.content.isNotBlank()) Text(reply.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            DramaCommentImageStrip(reply.imageUrls, imageSize = 70.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                CommentActionButton(
                    icon = if (reply.liked) MiaoWuIcons.Favorite else MiaoWuIcons.FavoriteBorder,
                    text = if (reply.likeCount > 0) reply.likeCount.toString() else "点赞",
                    selected = reply.liked,
                    onClick = { onLike(reply.id) }
                )
                CommentActionButton(
                    icon = MiaoWuIcons.Reply,
                    text = "回复",
                    onClick = { onReply(reply.id, reply.nickname.ifBlank { "喵友" }) }
                )
                if (reply.canDelete) {
                    CommentActionButton(
                        icon = MiaoWuIcons.DeleteOutline,
                        text = "删除",
                        onClick = { onDelete(reply.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DramaCommentImageStrip(imageUrls: List<String>, imageSize: Dp = 92.dp) {
    MiaoWuCommentImageStrip(imageUrls = imageUrls, imageSize = imageSize)
}

@Composable
private fun CommentAvatar(comment: DramaComment) {
    val avatarSize = if (comment.isVip) 42.dp else 38.dp
    val avatarPadding = if (comment.isVip) 2.dp else 1.dp
    Surface(
        modifier = Modifier.size(avatarSize),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(avatarPadding)
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (!comment.avatarUrl.isNullOrBlank()) {
                FastAvatarImage(
                    url = comment.avatarUrl,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.default_avatar_miaowu),
                    contentDescription = "默认头像",
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
        }
    }
}


@Composable
private fun CommentAdminBadge(label: String = "管理员") {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val badgeBackground = if (dark) Color(0xFF493716) else Color(0xFFFFF3D6)
    val badgeContent = if (dark) Color(0xFFFFCC6A) else Color(0xFFE0921F)
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = badgeBackground,
        border = BorderStroke(1.dp, Color(0xFFFFC857))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(MiaoWuIcons.VerifiedUser, contentDescription = null, modifier = Modifier.size(12.dp), tint = badgeContent)
            Text(label.ifBlank { "管理员" }, style = MaterialTheme.typography.labelSmall, color = badgeContent, maxLines = 1)
        }
    }
}

@Composable
private fun CommentCertifiedBadge(label: String = "认证用户") {
    var showTooltip by remember { mutableStateOf(false) }
    Box(modifier = Modifier.wrapContentSize(), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier
                .size(18.dp)
                .appSilentClickable { showTooltip = !showTooltip },
            shape = CircleShape,
            color = Color(0xFF6DA8FF),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(MiaoWuIcons.CertifiedBadge, contentDescription = label.ifBlank { "认证用户" }, modifier = Modifier.size(11.dp), tint = Color.White)
            }
        }
        if (showTooltip) {
            CommentBadgeTooltip(
                text = label.ifBlank { "认证用户" },
                onDismiss = { showTooltip = false }
            )
        }
    }
}

@Composable
private fun CommentVipBadge(permanent: Boolean, level: String) {
    val tier = commentVipBadgeTier(permanent, level)
    val colors = commentVipBadgeColors(tier)
    var showTooltip by remember { mutableStateOf(false) }
    Box(modifier = Modifier.wrapContentSize(), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier
                .size(18.dp)
                .appSilentClickable { showTooltip = !showTooltip },
            shape = CircleShape,
            color = colors.background,
            border = BorderStroke(1.dp, colors.border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                val label = commentVipBadgeLabel(tier)
                Text(
                    label,
                    color = colors.text,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        if (showTooltip) {
            CommentBadgeTooltip(
                text = commentVipBadgeTooltip(tier),
                onDismiss = { showTooltip = false }
            )
        }
    }
}

@Composable
private fun PermanentCommentVipBadge(label: String) {
    Box(
        modifier = Modifier
            .clip(MaterialTheme.shapes.extraLarge)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xFFFF5D6C),
                        Color(0xFFFF6E7C),
                        Color(0xFFFF8A96),
                        Color(0xFFFF7987),
                        Color(0xFFFF5D6C)
                    )
                )
            )
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

private enum class CommentVipBadgeTier { MONTH, QUARTER, ANNUAL, PERMANENT }

private data class CommentVipBadgeColors(
    val background: Color,
    val border: Color,
    val text: Color
)

@Composable
private fun commentVipBadgeColors(tier: CommentVipBadgeTier): CommentVipBadgeColors {
    return when (tier) {
        CommentVipBadgeTier.PERMANENT -> CommentVipBadgeColors(
            background = Color(0xFFFF5B6B),
            border = Color(0xFFFFD166),
            text = Color(0xFFFFF6D8)
        )
        CommentVipBadgeTier.ANNUAL -> CommentVipBadgeColors(
            background = Color(0xFFFF6A78),
            border = Color(0xFFFFC4CA),
            text = Color.White
        )
        CommentVipBadgeTier.QUARTER -> CommentVipBadgeColors(
            background = Color(0xFFFFEAF1),
            border = Color(0xFFFF78AE),
            text = Color(0xFFF04384)
        )
        CommentVipBadgeTier.MONTH -> CommentVipBadgeColors(
            background = Color(0xFFFFF1CC),
            border = Color(0xFFFFC84A),
            text = Color(0xFFE18B00)
        )
    }
}

private fun commentVipBadgeTier(permanent: Boolean, level: String): CommentVipBadgeTier {
    val raw = level.trim()
    val upper = raw.uppercase()
    return when {
        permanent || upper.contains("PERMANENT") || upper.contains("FOREVER") || raw.contains("永久") || raw.contains("终身") -> CommentVipBadgeTier.PERMANENT
        upper.contains("ANNUAL") || upper.contains("YEAR") || upper.contains("YEARLY") || raw.contains("年度") || raw.contains("年卡") -> CommentVipBadgeTier.ANNUAL
        upper.contains("QUARTER") || upper.contains("QUARTERLY") || upper.contains("SEASON") || raw.contains("季度") || raw.contains("季卡") -> CommentVipBadgeTier.QUARTER
        upper.contains("MONTH") || upper.contains("MONTHLY") || raw.contains("月度") || raw.contains("月卡") -> CommentVipBadgeTier.MONTH
        else -> CommentVipBadgeTier.MONTH
    }
}

private fun commentVipBadgeLabel(tier: CommentVipBadgeTier): String {
    return when (tier) {
        CommentVipBadgeTier.PERMANENT -> "永"
        CommentVipBadgeTier.ANNUAL -> "年"
        CommentVipBadgeTier.QUARTER -> "季"
        CommentVipBadgeTier.MONTH -> "月"
    }
}

private fun commentVipBadgeTooltip(tier: CommentVipBadgeTier): String {
    return when (tier) {
        CommentVipBadgeTier.PERMANENT -> "永久VIP"
        CommentVipBadgeTier.ANNUAL -> "年度VIP"
        CommentVipBadgeTier.QUARTER -> "季度VIP"
        CommentVipBadgeTier.MONTH -> "月度VIP"
    }
}

@Composable
private fun CommentBadgeTooltip(
    text: String,
    onDismiss: () -> Unit
) {
    Popup(
        alignment = Alignment.TopCenter,
        offset = IntOffset(0, -50),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.Black.copy(alpha = 0.86f)
        ) {
            Text(
                text = text,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun NonVipDownloadDialog(
    count: Int,
    coinBalance: Int,
    onDismiss: () -> Unit,
    onOpenVip: () -> Unit,
    onUseCoin: () -> Unit
) {
    AppAlertDialog(
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = onDismiss,
        title = { Text("下载权限") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("本次 ${count} 集 · 需要 ${count} 喵币")
                Text("余额：${coinBalance} 喵币", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            AppDialogThreeActionColumn(
                primaryText = "使用${count.coerceAtLeast(1)}喵币下载",
                onPrimary = onUseCoin,
                secondaryText = "开通 VIP",
                onSecondary = onOpenVip,
                onCancel = onDismiss
            )
        },
        dismissButton = {}
    )
}

@Composable
private fun DetailHeader(detail: DramaDetail) {
    Box(
        modifier = Modifier.fillMaxWidth().height(370.dp).background(Color(0xFF190D0E))
    ) {
        AppMediaCover(
            model = detail.displayCoverUrl,
            contentDescription = detail.name,
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(0.dp),
            contentScale = ContentScale.Crop
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0x661E1520),
                    0.42f to Color(0x991E1520),
                    1f to Color(0xFF190D0E)
                )
            )
        )
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 18.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppMediaTitle(
                text = detail.name.ifBlank { "未命名广播剧" },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (detail.dramaSeriesTotal > 0) {
                    Text("${detail.dramaSeriesTotal}集", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodyMedium)
                }
                detail.stateFlag?.takeIf { it.isNotBlank() }?.let {
                    Text("·  $it", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private fun seriesToPlayableTrack(
    series: DramaSeries,
    detail: DramaSeriesDetail?,
    dramaDetail: DramaDetail
): TrackInfo {
    val fallbackAudioUrl = detail?.playableUrl ?: series.playableUrl
    val remoteAudioUrl = series.dramaSeriesId
        .takeIf { it.isNotBlank() }
        ?.let { "remote://series/$it" }
        ?: fallbackAudioUrl.orEmpty()
    return TrackInfo(
        seriesId = series.dramaSeriesId,
        title = (detail?.name ?: series.name).ifBlank {
            if (series.orderNum > 0) "第${series.orderNum}集" else "当前剧集"
        },
        // 在线播放永远先走 resolver。列表里的 url 只能作为最后兜底，不能直接播放，
        // 否则 url 为空/串集时会播放到其它集数，字幕却跟着当前集走。
        audioUrl = remoteAudioUrl,
        subtitleUrl = detail?.subtitleFileUrl?.trim()?.takeIf { it.isNotBlank() }
            ?: series.subtitleFileUrl?.trim()?.takeIf { it.isNotBlank() },
        coverUrl = dramaDetail.displayCoverUrl,
        dramaId = dramaDetail.dramaId,
        dramaName = dramaDetail.name,
        backupAudioUrl = fallbackAudioUrl
    )
}

private fun seriesToTrack(
    series: DramaSeries,
    detail: DramaSeriesDetail?,
    dramaDetail: DramaDetail
): TrackInfo? {
    val audioUrl = detail?.playableUrl ?: series.playableUrl ?: return null
    return TrackInfo(
        seriesId = series.dramaSeriesId,
        title = (detail?.name ?: series.name).ifBlank {
            if (series.orderNum > 0) "第${series.orderNum}集" else "当前剧集"
        },
        audioUrl = audioUrl,
        subtitleUrl = detail?.subtitleFileUrl?.trim()?.takeIf { it.isNotBlank() }
            ?: series.subtitleFileUrl?.trim()?.takeIf { it.isNotBlank() },
        coverUrl = dramaDetail.displayCoverUrl,
        dramaId = dramaDetail.dramaId,
        dramaName = dramaDetail.name
    )
}

private fun createDownloadTasks(
    detail: DramaDetail,
    selectedSeries: List<DramaSeries>,
    seriesDetails: Map<String, DramaSeriesDetail>
): List<DownloadTask> {
    return selectedSeries.mapNotNull { series ->
        val seriesDetail = seriesDetails[series.dramaSeriesId]
        val audioUrl = seriesDetail?.playableUrl ?: series.playableUrl ?: return@mapNotNull null
        AudioDownloadManager.createTask(
            dramaId = detail.dramaId,
            seriesId = series.dramaSeriesId,
            dramaName = detail.name,
            seriesName = (seriesDetail?.name ?: series.name).ifBlank {
                if (series.orderNum > 0) "第${series.orderNum}集" else "当前剧集"
            },
            audioUrl = audioUrl,
            spareUrl = seriesDetail?.spareUrl,
            subtitleUrl = seriesDetail?.subtitleFileUrl?.trim()?.takeIf { it.isNotBlank() }
                ?: series.subtitleFileUrl?.trim()?.takeIf { it.isNotBlank() },
            coverUrl = detail.displayCoverUrl
        )
    }
}
