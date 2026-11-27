package com.miaowufm.player.ui.player

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.miaowufm.player.ui.common.appSilentClickable
import com.miaowufm.player.ui.common.AppPlainIconButton
import com.miaowufm.player.ui.common.AppAlertDialog
import com.miaowufm.player.ui.common.AppDialogButtonRow
import com.miaowufm.player.ui.common.AppDialogTextAction
import com.miaowufm.player.ui.common.AppDialogThreeActionColumn
import com.miaowufm.player.ui.common.AppSecondaryButton
import com.miaowufm.player.ui.common.AppTextField
import com.miaowufm.player.ui.common.AppTextButton
import com.miaowufm.player.ui.common.AppScaffold
import com.miaowufm.player.ui.common.AppLoadingPage
import com.miaowufm.player.ui.common.DirectoryBottomSheet
import com.miaowufm.player.ui.common.AppDirectorySheet
import com.miaowufm.player.ui.common.TipCoinDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.miaowufm.player.R
import com.google.gson.reflect.TypeToken
import com.miaowufm.player.data.auth.CloudAccountStore
import com.miaowufm.player.data.cache.ContentSnapshotStore
import com.miaowufm.player.data.model.DanmakuItem
import com.miaowufm.player.data.model.VerifiedDownloadLink
import com.miaowufm.player.data.repo.MiaoWuRepository
import com.miaowufm.player.download.AudioDownloadManager
import com.miaowufm.player.download.DownloadStatus
import com.miaowufm.player.download.DownloadTask
import com.miaowufm.player.notification.PlaybackNotificationService
import com.miaowufm.player.notification.DesktopSubtitleStateStore
import com.miaowufm.player.player.AudioPlayerManager
import com.miaowufm.player.player.PlayerEngineType
import com.miaowufm.player.player.PlayerState
import com.miaowufm.player.player.RepeatMode
import com.miaowufm.player.player.TrackInfo
import com.miaowufm.player.ui.LocalGlobalSnackbarHost
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import com.miaowufm.player.ui.appDialogContainerColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuTopBarNavigationIconSize
import com.miaowufm.player.ui.common.MiaoWuAudioPulse
import com.miaowufm.player.ui.common.MiaoWuLoadingIndicator
import com.miaowufm.player.ui.common.FanjiaoLoadingOverlay
import com.miaowufm.player.ui.common.AppMediaCover
import com.miaowufm.player.ui.common.AppPlaybackProgressBar
import com.miaowufm.player.ui.common.AppValueSlider
import com.miaowufm.player.ui.common.AppRadioButton
import com.miaowufm.player.ui.common.AppShapes
import com.miaowufm.player.ui.common.AppSwitch
import com.miaowufm.player.ui.common.DownloadSelectionBottomSheet
import com.miaowufm.player.ui.common.Icon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerScreen(
    playerManager: AudioPlayerManager,
    playerState: PlayerState,
    downloadManager: AudioDownloadManager? = null,
    isVip: Boolean = false,
    vipPermanent: Boolean = false,
    vipLevel: String = "VIP",
    isCloudLoggedIn: Boolean = false,
    onRequireVip: () -> Unit = {},
    onOpenDownloads: (() -> Unit)? = null,
    onBuyDownloadTickets: (List<Pair<String, String>>, (Boolean) -> Unit) -> Unit = { _, callback -> callback(false) },
    onResolveDownloadLinks: (List<Pair<String, String>>, (Map<String, VerifiedDownloadLink>) -> Unit) -> Unit = { _, callback -> callback(emptyMap()) },
    coinBalance: Int = 0,
    onOpenCurrentDetail: (String) -> Unit = {},
    onLikeDrama: (String) -> Unit = {},
    onToggleFavorite: (String) -> Unit = {},
    favoriteDramaIds: Set<String> = emptySet(),
    onTipDrama: (String, Int) -> Unit = { _, _ -> },
    entrySessionId: Long = playerState.loadSessionId,
    onBack: () -> Unit
) {
    val visuals = LocalMiaoWuBrandVisuals.current
    val playerPageBackground = if (visuals.isDark) MaterialTheme.colorScheme.background else Color(0xFF545960)
    val playerBackdropBrush = if (visuals.isDark) {
        Brush.verticalGradient(
            0f to Color(0xE817181B),
            0.48f to Color(0xDC1D1D21),
            1f to Color(0xF20B0B0D)
        )
    } else {
        Brush.verticalGradient(
            0f to Color(0xCC4E535A),
            0.48f to Color(0xB85C6168),
            1f to Color(0xE7A99E91)
        )
    }
    val playerContentKey = remember(
        entrySessionId,
        playerState.loadSessionId,
        playerState.currentUrl,
        playerState.currentIndex
    ) {
        "$entrySessionId:${playerState.loadSessionId}:${playerState.currentIndex}:${playerState.currentUrl.orEmpty()}"
    }
    var playerUiReady by remember(playerContentKey) { mutableStateOf(false) }
    var playerSurfaceMeasured by remember(playerContentKey) { mutableStateOf(false) }
    // 已拿到有效时长，或播放器已确认开始播放时才显示整页。
    // 部分直链不提供可解析时长；它们开始播放后也必须退出加载层。
    // 字幕继续独立加载，不阻塞播放器；解析失败则立即露出错误状态，避免永久停在加载层。
    val playerControlsDataReady = playerState.error != null || (
        playerState.loadSessionId >= entrySessionId &&
            !playerState.currentUrl.isNullOrBlank() &&
            playerState.currentTitle.isNotBlank() &&
            (playerState.duration > 0L || playerState.isPlaying)
        )

    // 播放页始终先在加载层后完成组合、测量和绘制；所有核心控件就绪后再一次性显示。
    LaunchedEffect(playerContentKey, playerControlsDataReady, playerSurfaceMeasured) {
        if (playerUiReady || !playerControlsDataReady || !playerSurfaceMeasured) return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        playerUiReady = true
    }
    var showTrackList by remember { mutableStateOf(false) }
    var showDownloadSelection by remember { mutableStateOf(false) }
    var showTimerSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSubtitleTimingSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var subtitleRequestSubmitting by remember { mutableStateOf(false) }
    var showPlayerEngineDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val globalSnackbarHostState = LocalGlobalSnackbarHost.current
    val localSnackbarHostState = remember { SnackbarHostState() }
    val snackbarHostState = globalSnackbarHostState ?: localSnackbarHostState
    val downloadTasks = if (downloadManager != null) downloadManager.tasks.collectAsStateWithLifecycle().value else emptyList()
    val currentTrack = currentPlaybackTrack(playerState)
    val hasDesktopSubtitle = remember(
        currentTrack?.subtitleUrl,
        playerState.hasSubtitle,
        playerState.isSubtitleLoading,
        playerState.currentSubtitleText,
        playerState.subtitleError
    ) {
        !currentTrack?.subtitleUrl.isNullOrBlank() ||
            playerState.hasSubtitle ||
            playerState.isSubtitleLoading ||
            playerState.currentSubtitleText.isNotBlank()
    }
    var desktopSubtitleEnabledOnPage by remember { mutableStateOf(DesktopSubtitleStateStore.isEnabled(context)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == DesktopSubtitleStateStore.ACTION_STATE_CHANGED) {
                    desktopSubtitleEnabledOnPage = DesktopSubtitleStateStore.isEnabled(context)
                }
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(DesktopSubtitleStateStore.ACTION_STATE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    LaunchedEffect(hasDesktopSubtitle, currentTrack?.dramaId, currentTrack?.seriesId) {
        desktopSubtitleEnabledOnPage = hasDesktopSubtitle && DesktopSubtitleStateStore.isEnabled(context)
    }
    LaunchedEffect(currentTrack?.dramaId, currentTrack?.seriesId, currentTrack?.downloadTaskId) {
        val track = currentTrack ?: return@LaunchedEffect
        if (track.downloadTaskId == null && !track.dramaId.isNullOrBlank() && track.seriesId.isNotBlank()) {
            playerManager.refreshCurrentRemoteSubtitle()
        }
    }
    val downloadedTrackIndexes = remember(playerState.playlist, downloadTasks) {
        playerState.playlist.mapIndexedNotNull { index, track ->
            val status = findDownloadTask(downloadTasks, track)?.status
            index.takeIf { status == DownloadStatus.COMPLETED }
        }.toSet()
    }
    val downloadingTrackIndexes = remember(playerState.playlist, downloadTasks) {
        playerState.playlist.mapIndexedNotNull { index, track ->
            val status = findDownloadTask(downloadTasks, track)?.status
            index.takeIf { status == DownloadStatus.DOWNLOADING || status == DownloadStatus.QUEUED }
        }.toSet()
    }
    val favoritedDramaIds = remember { mutableStateListOf<String>() }
    LaunchedEffect(favoriteDramaIds) {
        favoritedDramaIds.clear()
        favoritedDramaIds.addAll(favoriteDramaIds)
    }
    val currentDramaId = currentTrack?.dramaId.orEmpty()
    val isCurrentFavorite = currentDramaId.isNotBlank() && currentDramaId in favoritedDramaIds
    val repository = remember { MiaoWuRepository() }
    val danmakuAllowed = com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("danmaku")
    var showDanmaku by remember { mutableStateOf(danmakuAllowed) }
    var showDanmakuDialog by remember { mutableStateOf(false) }
    var showDanmakuSettingsSheet by remember { mutableStateOf(false) }
    var showDanmakuList by remember { mutableStateOf(false) }
    var showDanmakuBlockWords by remember { mutableStateOf(false) }
    var showTipDialog by remember { mutableStateOf(false) }
    var pendingCoinDownloadTracks by remember { mutableStateOf<List<TrackInfo>>(emptyList()) }
    var pendingCoinDownloadFinished by remember { mutableStateOf<(() -> Unit)?>(null) }
    var blockedDanmakuWords by remember(context) {
        mutableStateOf(loadBlockedDanmakuWords(context))
    }
    var danmakuItems by remember { mutableStateOf<List<DanmakuItem>>(emptyList()) }
    var danmakuScrollSeconds by remember { mutableStateOf(7f) }
    var danmakuDensity by remember { mutableStateOf(1f) }
    var danmakuOpacity by remember { mutableStateOf(1f) }
    var danmakuTextScale by remember { mutableStateOf(1f) }
    val danmakuListType = remember {
        TypeToken.getParameterized(List::class.java, DanmakuItem::class.java).type
    }

    LaunchedEffect(currentTrack?.dramaId, currentTrack?.seriesId) {
        val dramaId = currentTrack?.dramaId.orEmpty()
        val seriesId = currentTrack?.seriesId.orEmpty()
        if (dramaId.isBlank() || seriesId.isBlank()) {
            danmakuItems = emptyList()
            return@LaunchedEffect
        }
        danmakuItems = emptyList()
        val cacheKey = "player-danmaku:$dramaId:$seriesId"
        val request = async { repository.getDanmakuList(dramaId, seriesId) }
        ContentSnapshotStore.get<List<DanmakuItem>>(
            key = cacheKey,
            type = danmakuListType,
            maxAgeMs = 30L * 60L * 1_000L
        )?.let { cached ->
            danmakuItems = cached.sortedWith(compareBy<DanmakuItem> { it.positionMs }.thenBy { it.createdAt })
        }
        request.await()
            .onSuccess { page ->
                val fresh = page.rows.sortedWith(compareBy<DanmakuItem> { it.positionMs }.thenBy { it.createdAt })
                danmakuItems = fresh
                ContentSnapshotStore.put(cacheKey, fresh, danmakuListType)
            }
            .onFailure {
                // 已显示缓存时保留缓存；没有缓存才保持空列表，弹幕失败不能影响播放。
            }
    }

    val filteredDanmakuItems = remember(danmakuItems, blockedDanmakuWords) {
        val words = blockedDanmakuWords.map { it.trim() }.filter { it.isNotBlank() }
        if (words.isEmpty()) danmakuItems else danmakuItems.filter { item ->
            words.none { word -> item.content.contains(word, ignoreCase = true) }
        }
    }

    BackHandler(enabled = showDownloadSelection) { showDownloadSelection = false }
    BackHandler(enabled = showTimerSheet) { showTimerSheet = false }
    BackHandler(enabled = showSpeedSheet) { showSpeedSheet = false }
    BackHandler(enabled = showSubtitleTimingSheet) { showSubtitleTimingSheet = false }
    BackHandler(enabled = showMoreSheet) { showMoreSheet = false }
    BackHandler(enabled = showPlayerEngineDialog) { showPlayerEngineDialog = false }
    BackHandler(enabled = showDanmakuDialog) { showDanmakuDialog = false }
    BackHandler(enabled = showDanmakuSettingsSheet) { showDanmakuSettingsSheet = false }
    BackHandler(enabled = showDanmakuList) { showDanmakuList = false }
    BackHandler(enabled = showDanmakuBlockWords) { showDanmakuBlockWords = false }
    BackHandler(enabled = showTipDialog) { showTipDialog = false }
    BackHandler(enabled = pendingCoinDownloadTracks.isNotEmpty()) {
        pendingCoinDownloadTracks = emptyList()
        pendingCoinDownloadFinished = null
    }

    if (showTimerSheet) {
        TimerBottomSheet(
            visible = true,
            currentEpisodeRemaining = playerState.timerEpisodeRemaining,
            currentTimerRemainingMs = playerState.timerRemainingMs,
            onDismiss = { showTimerSheet = false },
            onSetTimer = { minutes -> playerManager.setTimer(minutes); showTimerSheet = false },
            onSetEpisodeTimer = { episodes -> playerManager.setEpisodeTimer(episodes); showTimerSheet = false },
            onClearTimer = { playerManager.clearTimer(); showTimerSheet = false }
        )
    }

    if (showSpeedSheet) {
        SpeedBottomSheet(
            visible = true,
            currentSpeed = playerState.playbackSpeed,
            onDismiss = { showSpeedSheet = false },
            onSetSpeed = playerManager::setPlaybackSpeed
        )
    }

    if (showSubtitleTimingSheet) {
        SubtitleTimingBottomSheet(
            visible = true,
            offsetMs = playerState.subtitleOffsetMs,
            onDismiss = { showSubtitleTimingSheet = false },
            onAdjust = playerManager::adjustSubtitleOffset,
            onReset = playerManager::resetSubtitleOffset
        )
    }

    if (showMoreSheet) {
        PlayerMoreBottomSheet(
            visible = true,
            subtitleRequestSubmitting = subtitleRequestSubmitting,
            onDismiss = { showMoreSheet = false },
            onSubtitleTiming = {
                showMoreSheet = false
                if (hasDesktopSubtitle) {
                    showSubtitleTimingSheet = true
                } else {
                    scope.launch { snackbarHostState.showSnackbar("当前剧集没有可微调的字幕") }
                }
            },
            onRequestSubtitle = {
                showMoreSheet = false
                if (!CloudAccountStore.isLoggedIn()) {
                    scope.launch { snackbarHostState.showSnackbar("请先登录后再求字幕") }
                    return@PlayerMoreBottomSheet
                }
                val track = currentTrack
                val dramaId = track?.dramaId.orEmpty().trim()
                val seriesId = track?.seriesId.orEmpty().trim()
                    .removePrefix("remote://series/")
                    .removePrefix("remote://")
                when {
                    track == null || dramaId.isBlank() || seriesId.isBlank() -> {
                        scope.launch { snackbarHostState.showSnackbar("当前剧集暂时无法提交求字幕请求") }
                    }
                    else -> {
                        subtitleRequestSubmitting = true
                        scope.launch {
                            val result = repository.requestSubtitle(
                                dramaId = dramaId,
                                seriesId = seriesId,
                                dramaName = track.dramaName.orEmpty().ifBlank { "未知广播剧" },
                                seriesName = track.title.ifBlank { playerState.currentTitle.ifBlank { "未知剧集" } }
                            )
                            subtitleRequestSubmitting = false
                            val payload = result.getOrNull()
                            if (payload != null) {
                                val message = when {
                                    payload.duplicate -> "该集字幕请求已在处理中，不重复扣除配额"
                                    payload.resubmitted -> "此前被打回的求字幕已重新提交，本次不重复扣除配额"
                                    payload.quotaSource == "purchased" ->
                                        "求字幕已提交，已使用 1 次字幕配额，剩余 ${payload.quota.purchasedRemaining} 次购买配额"
                                    payload.quotaSource == "daily" ->
                                        "求字幕已提交，今日免费次数剩余 ${payload.quota.dailyRemaining} 次"
                                    else -> "求字幕已提交，管理员会在后台看到"
                                }
                                snackbarHostState.showSnackbar(message)
                            } else {
                                val message = result.exceptionOrNull()?.message
                                    ?.takeIf { it.isNotBlank() }
                                    ?.take(80)
                                    ?: "求字幕提交失败，请稍后重试"
                                snackbarHostState.showSnackbar(
                                    if (message.contains("配额") || message.contains("次数")) {
                                        "$message，可前往设置 → 喵币商城购买字幕配额"
                                    } else message
                                )
                            }
                        }
                    }
                }
            }
        )
    }

    if (showPlayerEngineDialog) {
        PlayerEngineDialog(
            playerState = playerState,
            onDismiss = { showPlayerEngineDialog = false },
            onSelect = { engine ->
                if (playerManager.switchPlayerEngine(engine)) {
                    showPlayerEngineDialog = false
                    val engineName = when (engine) {
                        PlayerEngineType.MEDIA3 -> "原生播放器"
                        PlayerEngineType.TENCENT -> "腾讯云播放器"
                    }
                    scope.launch { snackbarHostState.showSnackbar("已切换为$engineName") }
                }
            },
            onUnavailable = {
                scope.launch {
                    snackbarHostState.showSnackbar("未配置当前应用的腾讯播放器 License")
                }
            }
        )
    }

    if (showDanmakuDialog && danmakuAllowed) {
        DanmakuSendDialog(
            onDismiss = { showDanmakuDialog = false },
            onSend = { text ->
                val track = currentPlaybackTrack(playerState)
                val dramaId = track?.dramaId.orEmpty()
                val seriesId = track?.seriesId.orEmpty()
                when {
                    !isCloudLoggedIn -> scope.launch { snackbarHostState.showSnackbar("请先登录后发送弹幕") }
                    dramaId.isBlank() || seriesId.isBlank() -> scope.launch { snackbarHostState.showSnackbar("当前剧集暂不能发送弹幕") }
                    else -> scope.launch {
                        repository.addDanmaku(dramaId, seriesId, text, playerState.currentPosition)
                            .onSuccess { item ->
                                danmakuItems = (danmakuItems + item).distinctBy { it.id.ifBlank { it.content + it.positionMs } }
                                    .sortedWith(compareBy<DanmakuItem> { it.positionMs }.thenBy { it.createdAt })
                                showDanmaku = true
                                showDanmakuDialog = false
                                snackbarHostState.showSnackbar("弹幕已发送")
                            }
                            .onFailure { e -> snackbarHostState.showSnackbar(e.message ?: "弹幕发送失败") }
                    }
                }
            }
        )
    }


    if (showDanmakuSettingsSheet && danmakuAllowed) {
        DanmakuSettingsBottomSheet(
            visible = true,
            showDanmaku = showDanmaku,
            scrollSeconds = danmakuScrollSeconds,
            density = danmakuDensity,
            opacity = danmakuOpacity,
            textScale = danmakuTextScale,
            onShowDanmakuChange = { showDanmaku = it },
            onScrollSecondsChange = { danmakuScrollSeconds = it },
            onDensityChange = { danmakuDensity = it },
            onOpacityChange = { danmakuOpacity = it },
            onTextScaleChange = { danmakuTextScale = it },
            onReset = {
                showDanmaku = true
                danmakuScrollSeconds = 7f
                danmakuDensity = 1f
                danmakuOpacity = 1f
                danmakuTextScale = 1f
            },
            onDismiss = { showDanmakuSettingsSheet = false },
            onOpenList = {
                showDanmakuSettingsSheet = false
                showDanmakuList = true
            },
            onOpenBlockWords = {
                showDanmakuSettingsSheet = false
                showDanmakuBlockWords = true
            }
        )
    }

    if (showDanmakuList) {
        DanmakuListBottomSheet(
            items = filteredDanmakuItems,
            totalCount = danmakuItems.size,
            blockedCount = danmakuItems.size - filteredDanmakuItems.size,
            onDismiss = { showDanmakuList = false }
        )
    }

    if (showTipDialog) {
        TipCoinDialog(
            title = currentTrack?.dramaName?.takeIf { it.isNotBlank() } ?: playerState.currentTitle.ifBlank { "当前剧集" },
            coinBalance = coinBalance,
            onDismiss = { showTipDialog = false },
            onTip = { amount ->
                val dramaId = currentTrack?.dramaId.orEmpty()
                if (dramaId.isBlank()) {
                    scope.launch { snackbarHostState.showSnackbar("当前剧集暂不能投币") }
                } else {
                    onTipDrama(dramaId, amount)
                    showTipDialog = false
                }
            }
        )
    }

    if (pendingCoinDownloadTracks.isNotEmpty()) {
        val ticketPairs = downloadTicketPairsForTracks(pendingCoinDownloadTracks)
        AudioDownloadAccessDialog(
            count = ticketPairs.size,
            coinBalance = coinBalance,
            onDismiss = {
                pendingCoinDownloadTracks = emptyList()
                pendingCoinDownloadFinished = null
            },
            onOpenVip = {
                pendingCoinDownloadTracks = emptyList()
                pendingCoinDownloadFinished = null
                onRequireVip()
            },
            onUseCoin = {
                val tracks = pendingCoinDownloadTracks
                val after = pendingCoinDownloadFinished
                val pairs = downloadTicketPairsForTracks(tracks)
                if (pairs.isEmpty() || downloadManager == null) {
                    pendingCoinDownloadTracks = emptyList()
                    pendingCoinDownloadFinished = null
                    scope.launch { snackbarHostState.showSnackbar("当前剧集暂不能下载") }
                } else {
                    pendingCoinDownloadTracks = emptyList()
                    pendingCoinDownloadFinished = null
                    onBuyDownloadTickets(pairs) { ok ->
                        if (ok) {
                            handleTracksDownload(
                                playerManager = playerManager,
                                downloadManager = downloadManager,
                                tracks = tracks,
                                downloadTasks = downloadTasks,
                                isVip = true,
                                onRequireVip = onRequireVip,
                                onOpenDownloads = onOpenDownloads,
                                onResolveDownloadLinks = onResolveDownloadLinks,
                                scope = scope,
                                snackbarHostState = snackbarHostState,
                                onFinished = after
                            )
                        } else {
                            after?.invoke()
                        }
                    }
                }
            }
        )
    }

    DownloadSelectionBottomSheet(
        visible = showDownloadSelection,
        title = currentTrack?.dramaName?.takeIf { it.isNotBlank() } ?: "选择下载剧集",
        items = playerState.playlist.mapIndexed { index, track ->
            track.title.ifBlank { "第${index + 1}集" }
        },
        itemSuffix = "集",
        downloadedIndexes = downloadedTrackIndexes,
        downloadingIndexes = downloadingTrackIndexes,
        emptyText = "暂无可下载剧集",
        onDismiss = { showDownloadSelection = false },
        onConfirm = { selectedIndexes ->
            val tracks = selectedIndexes.mapNotNull { playerState.playlist.getOrNull(it) }
            showDownloadSelection = false
            if (downloadManager == null || tracks.isEmpty()) return@DownloadSelectionBottomSheet
            downloadManager.saveDramaDirectoryFromTracks(
                dramaId = currentTrack?.dramaId.orEmpty(),
                dramaName = currentTrack?.dramaName.orEmpty(),
                coverUrl = currentTrack?.coverUrl,
                tracks = playerState.playlist
            )
            if (!isVip) {
                pendingCoinDownloadTracks = tracks
                pendingCoinDownloadFinished = null
            } else {
                handleTracksDownload(
                    playerManager = playerManager,
                    downloadManager = downloadManager,
                    tracks = tracks,
                    downloadTasks = downloadTasks,
                    isVip = true,
                    onRequireVip = onRequireVip,
                    onOpenDownloads = onOpenDownloads,
                    onResolveDownloadLinks = onResolveDownloadLinks,
                    scope = scope,
                    snackbarHostState = snackbarHostState
                )
            }
        }
    )

    DirectoryBottomSheet(
        visible = showTrackList,
        title = currentTrack?.dramaName?.takeIf { it.isNotBlank() } ?: "目录",
        items = playerState.playlist.mapIndexed { index, track ->
            track.title.ifBlank { "第${index + 1}集" }
        },
        currentIndex = playerState.currentIndex,
        itemSuffix = "集",
        currentText = "正在播放",
        downloadedIndexes = downloadedTrackIndexes,
        downloadingIndexes = downloadingTrackIndexes,
        emptyText = "暂无目录",
        onDismiss = { showTrackList = false },
        onSelect = { index ->
            showTrackList = false
            playerManager.playTrack(index)
        }
    )

    Box(modifier = Modifier.fillMaxSize().background(playerPageBackground)) {
        AppMediaCover(
            model = playerState.currentCoverUrl,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(0.dp),
            contentScale = ContentScale.Crop,
            iconRes = MiaoWuIcons.MusicNote,
            iconTint = Color.White.copy(alpha = 0.3f),
            backgroundColor = playerPageBackground
        )
        Box(Modifier.fillMaxSize().background(playerBackdropBrush))
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (playerUiReady) 1f else 0f)
                .onGloballyPositioned { coordinates ->
                    if (coordinates.size.width > 0 && coordinates.size.height > 0) {
                        playerSurfaceMeasured = true
                    }
                },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(22.dp)
                    ) {
                        Text(
                            "详情",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 14.sp,
                            modifier = Modifier.appSilentClickable {
                                currentTrack?.dramaId?.takeIf(String::isNotBlank)?.let(onOpenCurrentDetail)
                            }
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("广播剧", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(5.dp))
                            Box(Modifier.width(18.dp).height(2.dp).background(Color.White, CircleShape))
                        }
                    }
                },
                navigationIcon = {
                    AppPlainIconButton(
                        icon = MiaoWuIcons.KeyboardArrowDown,
                        contentDescription = "返回",
                        onClick = onBack,
                        iconSize = MiaoWuTopBarNavigationIconSize,
                        tint = Color.White
                    )
                },
                actions = {
                        AppPlainIconButton(
                            icon = MiaoWuIcons.Share,
                            contentDescription = "分享",
                            onClick = {
                                val title = currentTrack?.title?.ifBlank { playerState.currentTitle } ?: playerState.currentTitle
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "我正在喵呜FM收听《$title》")
                                }
                                context.startActivity(Intent.createChooser(intent, "分享广播剧"))
                            },
                            tint = Color.White
                        )
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                )
            )
        },
        snackbarHost = { },
        containerColor = Color.Transparent
    ) { padding ->

        // 主播放界面：禁止纵向滚动，按可用高度自动收紧间距和控件尺寸，保证全部播放控件同屏显示。
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
                .padding(padding)
        ) {
            val expandedPlayer = maxWidth >= 840.dp
            val mediumPlayer = maxWidth >= 600.dp
            val ultraCompactPlayer = maxHeight < 560.dp
            val compactPlayer = maxHeight < 700.dp
            val densePlayer = maxHeight < 820.dp
            val horizontalPadding = when {
                expandedPlayer -> 32.dp
                ultraCompactPlayer -> 12.dp
                compactPlayer -> 16.dp
                else -> 20.dp
            }
            val verticalPadding = when {
                ultraCompactPlayer -> 2.dp
                compactPlayer -> 5.dp
                densePlayer -> 8.dp
                else -> 10.dp
            }
            val bottomPadding = when {
                ultraCompactPlayer -> 2.dp
                compactPlayer -> 6.dp
                densePlayer -> 12.dp
                else -> 20.dp
            }
            val coverTargetSize = when {
                expandedPlayer -> 300.dp
                mediumPlayer -> 260.dp
                ultraCompactPlayer -> 148.dp
                compactPlayer -> 184.dp
                else -> 220.dp
            }
            val mainPlayButtonSize = when {
                ultraCompactPlayer -> 58.dp
                compactPlayer -> 64.dp
                else -> 72.dp
            }
            val sideControlSize = when {
                ultraCompactPlayer -> 38.dp
                compactPlayer -> 43.dp
                else -> 48.dp
            }
            val edgeControlSize = when {
                ultraCompactPlayer -> 34.dp
                compactPlayer -> 37.dp
                else -> 40.dp
            }
            val mainPlayIconSize = when {
                ultraCompactPlayer -> 29.dp
                compactPlayer -> 32.dp
                else -> 36.dp
            }
            val sideControlIconSize = when {
                ultraCompactPlayer -> 23.dp
                compactPlayer -> 25.dp
                else -> 28.dp
            }
            val edgeControlIconSize = when {
                ultraCompactPlayer -> 20.dp
                compactPlayer -> 22.dp
                else -> 24.dp
            }
            val shouldReserveSubtitleSpace = !currentTrack?.subtitleUrl.isNullOrBlank() ||
                playerState.hasSubtitle ||
                playerState.isSubtitleLoading ||
                playerState.currentSubtitleText.isNotBlank() ||
                playerState.subtitleError != null

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 920.dp)
                    .fillMaxSize()
                    .padding(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = verticalPadding,
                        bottom = bottomPadding
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                val displayDramaName = currentTrack?.dramaName?.takeIf { it.isNotBlank() }
                    ?: playerState.currentTitle.ifBlank { "喵呜FM" }
                val displayEpisodeName = currentTrack?.title?.takeIf {
                    it.isNotBlank() && it != displayDramaName
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = displayDramaName,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = when {
                                ultraCompactPlayer -> 18.sp
                                compactPlayer -> 20.sp
                                else -> 22.sp
                            },
                            lineHeight = when {
                                ultraCompactPlayer -> 22.sp
                                compactPlayer -> 25.sp
                                else -> 28.sp
                            }
                        ),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (displayEpisodeName != null) {
                        Spacer(Modifier.height(if (ultraCompactPlayer) 1.dp else 3.dp))
                        Text(
                            text = displayEpisodeName,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = if (ultraCompactPlayer) 12.sp else if (compactPlayer) 14.sp else 15.sp,
                                lineHeight = if (ultraCompactPlayer) 15.sp else if (compactPlayer) 18.sp else 20.sp
                            ),
                            color = Color.White.copy(alpha = 0.74f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(if (ultraCompactPlayer) 2.dp else if (compactPlayer) 4.dp else 6.dp))
                    PlayerPlaybackStatusChip(
                        playerState = playerState,
                        compact = compactPlayer,
                        ultraCompact = ultraCompactPlayer
                    )
                }

                val subtitleReserve = when {
                    !shouldReserveSubtitleSpace -> 0.dp
                    ultraCompactPlayer -> 48.dp
                    compactPlayer -> 60.dp
                    else -> 78.dp
                }
                val coverStageModifier = Modifier
                    .fillMaxWidth()
                    .height(coverTargetSize + subtitleReserve)
                BoxWithConstraints(modifier = coverStageModifier) {
                    val stageAvailableHeight = maxOf(0.dp, maxHeight - subtitleReserve)
                    val actualCoverSize = minOf(coverTargetSize, maxWidth, stageAvailableHeight)

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = true)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .size(actualCoverSize)
                                    .align(Alignment.Center),
                                shape = CircleShape,
                                color = if (visuals.isDark) MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.94f) else Color(0xDD202124),
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                border = BorderStroke(
                                    1.dp,
                                    Color.White.copy(alpha = if (visuals.isDark) 0.12f else 0.18f)
                                )
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    AppMediaCover(
                                        model = playerState.currentCoverUrl,
                                        contentDescription = displayDramaName,
                                        modifier = Modifier.fillMaxSize().padding(if (ultraCompactPlayer) 12.dp else 18.dp),
                                        shape = CircleShape,
                                        contentScale = ContentScale.Crop,
                                        iconRes = MiaoWuIcons.MusicNote,
                                        iconTint = Color.White.copy(alpha = 0.58f),
                                        backgroundColor = if (visuals.isDark) MaterialTheme.colorScheme.surfaceVariant else Color(0xFF656A70)
                                    )
                                    Box(Modifier.size(if (ultraCompactPlayer) 20.dp else 28.dp).background(Color(0xE51E1F22), CircleShape))
                                    Box(Modifier.size(if (ultraCompactPlayer) 6.dp else 8.dp).background(Color(0xFFD7D7D9), CircleShape))
                                }
                            }

                            DanmakuLayer(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .fillMaxWidth()
                                    .height(actualCoverSize),
                                items = filteredDanmakuItems,
                                currentPosition = playerState.currentPosition,
                                visible = showDanmaku,
                                isPlaying = playerState.isPlaying,
                                playbackSpeed = playerState.playbackSpeed,
                                scrollSeconds = danmakuScrollSeconds,
                                density = danmakuDensity,
                                opacity = danmakuOpacity,
                                textScale = danmakuTextScale
                            )
                        }

                        PlayerSubtitleArea(
                            playerState = playerState,
                            currentTrack = currentTrack,
                            compact = compactPlayer,
                            ultraCompact = ultraCompactPlayer
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (compactPlayer) 5.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerDanmakuInput(
                        modifier = Modifier.widthIn(
                            min = if (ultraCompactPlayer) 112.dp else if (compactPlayer) 126.dp else 142.dp,
                            max = if (ultraCompactPlayer) 138.dp else if (compactPlayer) 154.dp else 176.dp
                        ),
                        showDanmaku = showDanmaku,
                        compact = compactPlayer,
                        ultraCompact = ultraCompactPlayer,
                        onSettingsClick = { showDanmakuSettingsSheet = true },
                        onInputClick = { showDanmakuDialog = true }
                    )
                    Spacer(Modifier.weight(1f))
                    CompactPlayerChip(
                        text = timerChipText(playerState),
                        compact = compactPlayer,
                        ultraCompact = ultraCompactPlayer,
                        onClick = { showTimerSheet = true }
                    )
                    CompactPlayerChip(
                        text = formatSpeed(playerState.playbackSpeed),
                        compact = compactPlayer,
                        ultraCompact = ultraCompactPlayer,
                        onClick = { showSpeedSheet = true }
                    )
                    CompactPlayerChip(
                        text = "",
                        iconRes = MiaoWuIcons.DesktopSubtitle,
                        selected = desktopSubtitleEnabledOnPage,
                        enabled = hasDesktopSubtitle,
                        compact = compactPlayer,
                        ultraCompact = ultraCompactPlayer,
                        onClick = {
                            if (hasDesktopSubtitle) {
                                // 部分系统会延迟应用内广播，先更新页面状态，再由服务广播校准最终值。
                                desktopSubtitleEnabledOnPage = !desktopSubtitleEnabledOnPage
                                toggleDesktopSubtitleFromPlayerPage(context)
                            }
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerActionIcon(
                        iconRes = MiaoWuIcons.Download,
                        contentDescription = "下载",
                        compact = compactPlayer,
                        ultraCompact = ultraCompactPlayer
                    ) {
                        if (downloadManager != null && currentTrack != null && playerState.playlist.isNotEmpty()) {
                            showDownloadSelection = true
                        } else {
                            scope.launch { snackbarHostState.showSnackbar("当前剧集暂不能下载") }
                        }
                    }
                    PlayerActionIcon(
                        iconRes = if (isCurrentFavorite) MiaoWuIcons.Favorite else MiaoWuIcons.FavoriteBorder,
                        contentDescription = "收藏",
                        selected = isCurrentFavorite,
                        compact = compactPlayer,
                        ultraCompact = ultraCompactPlayer
                    ) {
                        val dramaId = currentTrack?.dramaId.orEmpty()
                        if (dramaId.isBlank()) {
                            scope.launch { snackbarHostState.showSnackbar("当前剧集暂不能收藏") }
                        } else {
                            if (dramaId in favoritedDramaIds) {
                                favoritedDramaIds.remove(dramaId)
                            } else {
                                favoritedDramaIds.add(dramaId)
                            }
                            onToggleFavorite(dramaId)
                        }
                    }
                    PlayerActionIcon(
                        iconRes = MiaoWuIcons.Paid,
                        contentDescription = "投币",
                        compact = compactPlayer,
                        ultraCompact = ultraCompactPlayer
                    ) {
                        showTipDialog = true
                    }
                    PlayerActionIcon(
                        iconRes = MiaoWuIcons.PlayerEngine,
                        contentDescription = "播放器",
                        compact = compactPlayer,
                        ultraCompact = ultraCompactPlayer
                    ) {
                        showPlayerEngineDialog = true
                    }
                    PlayerActionIcon(
                        iconRes = MiaoWuIcons.MoreHoriz,
                        contentDescription = "更多",
                        selected = showMoreSheet,
                        compact = compactPlayer,
                        ultraCompact = ultraCompactPlayer
                    ) {
                        showMoreSheet = true
                    }
                }

                PlayerProgressArea(
                    playerState = playerState,
                    playerManager = playerManager,
                    compact = compactPlayer,
                    ultraCompact = ultraCompactPlayer
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppPlainIconButton(
                            icon = when (playerState.repeatMode) {
                                RepeatMode.ONE -> MiaoWuIcons.RepeatOne
                                RepeatMode.ALL -> MiaoWuIcons.Repeat
                                RepeatMode.NONE -> MiaoWuIcons.PlayOrder
                            },
                            contentDescription = repeatModeText(playerState.repeatMode),
                            onClick = {
                                val nextModeText = nextRepeatModeText(playerState.repeatMode)
                                playerManager.toggleRepeatMode()
                                scope.launch { snackbarHostState.showSnackbar("已切换到$nextModeText") }
                            },
                            modifier = Modifier.size(edgeControlSize),
                            iconSize = edgeControlIconSize,
                            tint = Color.White
                        )

                        AppPlainIconButton(
                            icon = MiaoWuIcons.SkipPrevious,
                            contentDescription = "上一集",
                            onClick = { playerManager.prevTrack() },
                            modifier = Modifier.size(sideControlSize),
                            iconSize = sideControlIconSize,
                            tint = Color.White
                        )

                        Surface(
                            modifier = Modifier
                                .size(mainPlayButtonSize)
                                .appSilentClickable(onClick = { playerManager.togglePlayPause() }),
                            shape = CircleShape,
                            color = Color.Transparent,
                            shadowElevation = 0.dp
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (playerState.isPlaying) MiaoWuIcons.Pause else MiaoWuIcons.Play,
                                    contentDescription = if (playerState.isPlaying) "暂停" else "播放",
                                    modifier = Modifier.size(mainPlayIconSize),
                                    tint = Color.White
                                )
                            }
                        }

                        AppPlainIconButton(
                            icon = MiaoWuIcons.SkipNext,
                            contentDescription = "下一集",
                            onClick = { playerManager.nextTrack() },
                            modifier = Modifier.size(sideControlSize),
                            iconSize = sideControlIconSize,
                            tint = Color.White
                        )

                        AppPlainIconButton(
                            icon = MiaoWuIcons.EpisodeList,
                            contentDescription = "打开目录",
                            onClick = { showTrackList = true },
                            modifier = Modifier.size(edgeControlSize),
                            iconSize = edgeControlIconSize,
                            tint = Color.White,
                        )
                    }

                    Spacer(
                        Modifier.height(
                            if (ultraCompactPlayer) 2.dp else if (compactPlayer) 6.dp else 12.dp
                        )
                    )

                    Text(
                        text = "加载速度或字幕匹配异常时，可在设置中切换播放引擎",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = if (ultraCompactPlayer) 10.sp else if (compactPlayer) 11.sp else 12.sp,
                            lineHeight = if (ultraCompactPlayer) 12.sp else if (compactPlayer) 14.sp else 17.sp
                        ),
                        color = Color.White.copy(alpha = 0.58f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                    )
                }
            }
        }

        
    }

        if (!playerUiReady) {
            AppLoadingPage(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(playerContentKey) {
                        awaitEachGesture {
                            val first = awaitFirstDown(requireUnconsumed = false)
                            first.consume()
                            do {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                    },
                containerColor = playerPageBackground
            )
        } else if (playerState.isLoading) {
            FanjiaoLoadingOverlay()
        }
    }

    if (showDanmakuBlockWords) {
        DanmakuBlockWordsPage(
            words = blockedDanmakuWords.toList().sorted(),
            onAddWord = { word ->
                val normalized = word.trim()
                if (normalized.isNotBlank()) {
                    val updated = (blockedDanmakuWords + normalized).toSet()
                    blockedDanmakuWords = updated
                    saveBlockedDanmakuWords(context, updated)
                }
            },
            onRemoveWord = { word ->
                val updated = blockedDanmakuWords - word
                blockedDanmakuWords = updated
                saveBlockedDanmakuWords(context, updated)
            },
            onClear = {
                blockedDanmakuWords = emptySet()
                saveBlockedDanmakuWords(context, emptySet())
            },
            onBack = { showDanmakuBlockWords = false }
        )
    }
}


@Composable
private fun PlayerPlaybackStatusChip(
    playerState: PlayerState,
    compact: Boolean = false,
    ultraCompact: Boolean = false
) {
    val statusText = when {
        playerState.isLoading -> "正在缓冲"
        playerState.isPlaying -> "沉浸播放中"
        else -> "已暂停"
    }
    val isDark = LocalMiaoWuBrandVisuals.current.isDark
    val color = Color.White.copy(alpha = 0.88f)
    val containerColor = Color.Black.copy(alpha = if (isDark) 0.28f else 0.14f)
    Surface(
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (isDark) 0.16f else 0.22f))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (ultraCompact) 8.dp else if (compact) 9.dp else 11.dp,
                vertical = if (ultraCompact) 3.dp else if (compact) 4.dp else 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(
                if (ultraCompact) 4.dp else if (compact) 5.dp else 7.dp
            )
        ) {
            MiaoWuAudioPulse(
                playing = playerState.isPlaying,
                modifier = Modifier.size(
                    width = if (ultraCompact) 14.dp else if (compact) 16.dp else 18.dp,
                    height = if (ultraCompact) 10.dp else if (compact) 11.dp else 13.dp
                )
            )
            Text(
                statusText,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlayerSubtitleArea(
    playerState: PlayerState,
    currentTrack: TrackInfo?,
    compact: Boolean = false,
    ultraCompact: Boolean = false
) {
    val trackHasSubtitle = !currentTrack?.subtitleUrl.isNullOrBlank()
    val shouldReserveSubtitleSpace = trackHasSubtitle ||
        playerState.hasSubtitle ||
        playerState.isSubtitleLoading ||
        playerState.currentSubtitleText.isNotBlank() ||
        playerState.subtitleError != null
    if (!shouldReserveSubtitleSpace) return

    val subtitleText = when {
        playerState.currentSubtitleText.isNotBlank() -> playerState.currentSubtitleText
        playerState.isSubtitleLoading -> "字幕加载中..."
        playerState.subtitleError != null -> playerState.subtitleError ?: "字幕解析失败"
        else -> ""
    }
    val subtitleHeight = when {
        ultraCompact -> 48.dp
        compact -> 60.dp
        else -> 78.dp
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(subtitleHeight)
            .padding(
                horizontal = if (compact) 10.dp else 18.dp,
                vertical = if (ultraCompact) 1.dp else if (compact) 3.dp else 6.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        if (subtitleText.isNotBlank()) {
            if (playerState.isSubtitleLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiaoWuLoadingIndicator(
                        compact = true,
                        size = if (ultraCompact) 18.dp else 20.dp,
                        strokeWidth = 2.dp,
                        color = Color.White.copy(alpha = 0.86f)
                    )
                    Text(
                        text = subtitleText,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = if (ultraCompact) 12.sp else if (compact) 13.sp else 16.sp,
                            lineHeight = if (ultraCompact) 15.sp else if (compact) 18.sp else 22.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = subtitleText,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = if (ultraCompact) 12.sp else if (compact) 13.sp else 16.sp,
                        lineHeight = if (ultraCompact) 15.sp else if (compact) 18.sp else 22.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PlayerDanmakuInput(
    modifier: Modifier = Modifier,
    showDanmaku: Boolean,
    compact: Boolean = false,
    ultraCompact: Boolean = false,
    onSettingsClick: () -> Unit,
    onInputClick: () -> Unit
) {
    val isDark = LocalMiaoWuBrandVisuals.current.isDark
    val controlHeight = if (ultraCompact) 32.dp else if (compact) 36.dp else 40.dp
    val settingsWidth = if (ultraCompact) 30.dp else if (compact) 34.dp else 38.dp
    Surface(
        modifier = modifier.height(controlHeight),
        shape = MaterialTheme.shapes.extraLarge,
        color = Color.Black.copy(alpha = if (isDark) 0.30f else 0.16f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (isDark) 0.16f else 0.24f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(settingsWidth)
                    .fillMaxHeight()
                    .appSilentClickable(onClick = onSettingsClick),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "弹",
                    style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    iconRes = MiaoWuIcons.Settings,
                    contentDescription = "弹幕设置",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = if (ultraCompact) 4.dp else 6.dp,
                            bottom = if (ultraCompact) 3.dp else 5.dp
                        )
                        .size(if (ultraCompact) 8.dp else 10.dp),
                    tint = Color.White.copy(alpha = 0.72f)
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(if (compact) 15.dp else 18.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f))
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .appSilentClickable(onClick = onInputClick)
                    .padding(horizontal = if (ultraCompact) 5.dp else 7.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = if (showDanmaku) "发条弹幕吧" else "弹幕已关闭",
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = if (ultraCompact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun CompactPlayerChip(
    text: String,
    iconRes: Int? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    compact: Boolean = false,
    ultraCompact: Boolean = false,
    onClick: () -> Unit
) {
    val isDark = LocalMiaoWuBrandVisuals.current.isDark
    val shape = MaterialTheme.shapes.extraLarge
    val backgroundColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.16f)
    } else {
        Color.Black.copy(alpha = if (isDark) 0.28f else 0.14f)
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        Color.White.copy(alpha = 0.82f)
    }
    val clickableModifier = if (enabled) Modifier.appSilentClickable(onClick = onClick) else Modifier

    Box(
        modifier = Modifier
            .widthIn(min = 1.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .clip(shape)
            .background(backgroundColor, shape)
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
                else Color.White.copy(alpha = if (isDark) 0.16f else 0.24f),
                shape = shape
            )
            .then(clickableModifier)
            .padding(
                horizontal = if (ultraCompact) 6.dp else if (compact) 8.dp else 10.dp,
                vertical = if (ultraCompact) 4.dp else if (compact) 5.dp else 7.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        if (iconRes != null) {
            Icon(
                iconRes = iconRes,
                contentDescription = if (selected) "桌面字幕已开启" else "桌面字幕未开启",
                modifier = Modifier.size(if (ultraCompact) 13.dp else if (compact) 15.dp else 16.dp),
                tint = contentColor
            )
        } else {
            Text(
                text = text,
                color = contentColor,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PlayerMoreBottomSheet(
    visible: Boolean,
    subtitleRequestSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubtitleTiming: () -> Unit,
    onRequestSubtitle: () -> Unit
) {
    AppDirectorySheet(
        visible = visible,
        title = "更多",
        onDismiss = onDismiss
    ) { _ ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerMoreActionItem(
                iconRes = MiaoWuIcons.Subtitle,
                text = "字幕微调",
                enabled = true,
                modifier = Modifier.weight(1f),
                onClick = onSubtitleTiming
            )
            PlayerMoreActionItem(
                iconRes = MiaoWuIcons.Campaign,
                text = if (subtitleRequestSubmitting) "提交中…" else "求字幕",
                enabled = !subtitleRequestSubmitting,
                modifier = Modifier.weight(1f),
                onClick = onRequestSubtitle
            )
        }
    }
}

@Composable
private fun PlayerMoreActionItem(
    iconRes: Int,
    text: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = AppShapes.Control
    Column(
        modifier = modifier
            .heightIn(min = 94.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f), shape)
            .then(if (enabled) Modifier.appSilentClickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 15.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            iconRes = iconRes,
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(9.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayerActionIcon(
    iconRes: Int,
    contentDescription: String,
    selected: Boolean = false,
    compact: Boolean = false,
    ultraCompact: Boolean = false,
    onClick: () -> Unit
) {
    val itemMinWidth = if (ultraCompact) 50.dp else if (compact) 56.dp else 64.dp
    val iconContainerSize = if (ultraCompact) 34.dp else if (compact) 39.dp else 44.dp
    val iconSize = if (ultraCompact) 18.dp else if (compact) 20.dp else 22.dp
    Column(
        modifier = Modifier
            .widthIn(min = itemMinWidth)
            .appSilentClickable(onClick = onClick)
            .padding(vertical = if (ultraCompact) 0.dp else if (compact) 2.dp else 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(
            if (ultraCompact) 1.dp else if (compact) 3.dp else 6.dp
        )
    ) {
        Surface(
            modifier = Modifier.size(iconContainerSize),
            shape = MaterialTheme.shapes.medium,
            color = Color.Transparent,
            contentColor = if (selected) MaterialTheme.colorScheme.primary else Color.White,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    iconRes = iconRes,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
        Text(
            text = contentDescription,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = if (ultraCompact) 10.sp else 11.sp
        )
    }
}

@Composable
private fun PlayerActionText(
    text: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .appSilentClickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun PlayerProgressArea(
    playerState: PlayerState,
    playerManager: AudioPlayerManager,
    compact: Boolean = false,
    ultraCompact: Boolean = false
) {
    val safeDuration = playerState.duration.coerceAtLeast(0L)
    val hasDuration = safeDuration > 0L
    val livePosition = if (hasDuration) {
        playerState.currentPosition.coerceIn(0L, safeDuration)
    } else {
        0L
    }
    val seekSessionKey = "${playerState.loadSessionId}:${playerState.currentUrl.orEmpty()}"
    var isUserSeeking by remember(seekSessionKey) { mutableStateOf(false) }
    var seekFraction by remember(seekSessionKey) {
        mutableFloatStateOf(if (hasDuration) livePosition.toFloat() / safeDuration.toFloat() else 0f)
    }
    val playbackFraction = if (hasDuration) {
        (livePosition.toDouble() / safeDuration.toDouble()).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    var pendingSeekPosition by remember(seekSessionKey) { mutableStateOf<Long?>(null) }

    // 点击或拖动完成后，进度条直接停在目标时间；不使用任何平滑过渡动画。
    // 在播放器回传新进度前保留目标位置，避免圆点瞬间跳回旧位置。
    LaunchedEffect(pendingSeekPosition) {
        val target = pendingSeekPosition ?: return@LaunchedEffect
        delay(1_500L)
        if (pendingSeekPosition == target) {
            pendingSeekPosition = null
        }
    }
    LaunchedEffect(livePosition, pendingSeekPosition, isUserSeeking) {
        val target = pendingSeekPosition ?: return@LaunchedEffect
        if (!isUserSeeking && kotlin.math.abs(livePosition - target) <= 1_500L) {
            pendingSeekPosition = null
        }
    }

    val visibleFraction = when {
        isUserSeeking -> seekFraction
        hasDuration && pendingSeekPosition != null -> {
            (pendingSeekPosition!!.toDouble() / safeDuration.toDouble()).toFloat().coerceIn(0f, 1f)
        }
        else -> playbackFraction
    }
    val displayPosition = when {
        !hasDuration -> 0L
        isUserSeeking -> (seekFraction.toDouble() * safeDuration.toDouble())
            .roundToLong()
            .coerceIn(0L, safeDuration)
        pendingSeekPosition != null -> pendingSeekPosition!!.coerceIn(0L, safeDuration)
        else -> livePosition
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)
    ) {
        AppDialogTextAction(
            text = "-15s",
            onClick = { playerManager.seekTo((livePosition - 15_000L).coerceAtLeast(0L)) },
            enabled = hasDuration,
            color = Color.White.copy(alpha = 0.72f)
        )

        Column(modifier = Modifier.weight(1f)) {
            AppPlaybackProgressBar(
                progress = visibleFraction.coerceIn(0f, 1f),
                enabled = hasDuration,
                bufferedProgress = if (playerState.playerEngineType == PlayerEngineType.TENCENT) {
                    maxOf(visibleFraction, playerState.cacheProgress)
                        .coerceIn(0f, 1f)
                        .takeIf { playerState.currentUrl != null }
                } else {
                    null
                },
                bufferedRanges = if (playerState.playerEngineType == PlayerEngineType.MEDIA3) {
                    playerState.cacheRanges.map { range ->
                        range.startFraction.coerceIn(0f, 1f)..range.endFraction.coerceIn(0f, 1f)
                    }
                } else {
                    emptyList()
                },
                onProgressChange = { fraction ->
                    seekFraction = fraction.coerceIn(0f, 1f)
                    isUserSeeking = true
                },
                onProgressChangeFinished = {
                    if (hasDuration) {
                        val target = (seekFraction.toDouble() * safeDuration.toDouble())
                            .roundToLong()
                            .coerceIn(0L, safeDuration)
                        pendingSeekPosition = target
                        playerManager.seekTo(target)
                    }
                    isUserSeeking = false
                },
                modifier = Modifier.fillMaxWidth(),
                height = if (ultraCompact) 32.dp else if (compact) 40.dp else 48.dp,
                trackHeight = if (ultraCompact) 4.dp else if (compact) 5.dp else 6.dp,
                thumbRadius = if (ultraCompact) 5.dp else if (compact) 6.dp else 7.dp,
                trackColorOverride = Color.White.copy(alpha = 0.20f),
                bufferedColorOverride = Color.White.copy(alpha = 0.46f),
                activeColorOverride = Color.White,
                thumbColorOverride = Color.White,
                thumbRingColorOverride = Color.Transparent
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val timeFontSize = if (ultraCompact) 9.sp else if (compact) 10.sp else 12.sp
                Text(
                    text = formatDuration(displayPosition),
                    modifier = Modifier.weight(1f),
                    fontSize = timeFontSize,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Start,
                    maxLines = 1
                )
                Text(
                    text = if (hasDuration) formatDuration(safeDuration) else "--:--",
                    modifier = Modifier.weight(1f),
                    fontSize = timeFontSize,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.End,
                    maxLines = 1
                )
            }
        }

        AppDialogTextAction(
            text = "+15s",
            onClick = { playerManager.seekTo((livePosition + 15_000L).coerceAtMost(safeDuration)) },
            enabled = hasDuration,
            color = Color.White.copy(alpha = 0.72f)
        )
    }
}

@Composable
private fun DanmakuLayer(
    modifier: Modifier = Modifier,
    items: List<DanmakuItem>,
    currentPosition: Long,
    visible: Boolean,
    isPlaying: Boolean,
    playbackSpeed: Float,
    scrollSeconds: Float,
    density: Float,
    opacity: Float,
    textScale: Float
) {
    if (!visible || items.isEmpty()) return

    var smoothPosition by remember { mutableStateOf(currentPosition) }
    LaunchedEffect(currentPosition, visible, isPlaying, playbackSpeed) {
        smoothPosition = currentPosition
        if (!visible || !isPlaying) return@LaunchedEffect

        val startPosition = currentPosition
        val safeSpeed = playbackSpeed.coerceIn(0.5f, 3.0f)
        var startFrameNs = 0L
        withFrameNanos { frameNs -> startFrameNs = frameNs }
        while (true) {
            withFrameNanos { frameNs ->
                val elapsedMs = ((frameNs - startFrameNs) / 1_000_000f * safeSpeed).toLong()
                smoothPosition = startPosition + elapsedMs
            }
        }
    }

    val renderPosition = smoothPosition
    val activeWindowMs = (scrollSeconds.coerceIn(3.5f, 12f) * 1000f).roundToInt().toLong()
    val maxVisibleDanmaku = (12f * density.coerceIn(0.3f, 1.2f)).roundToInt().coerceIn(3, 18)
    val rowCount = (5f * density.coerceIn(0.3f, 1.2f)).roundToInt().coerceIn(2, 6)
    val activeItems = items
        .asSequence()
        .filter { it.content.isNotBlank() }
        .filter { it.positionMs <= renderPosition && renderPosition - it.positionMs <= activeWindowMs }
        .take(maxVisibleDanmaku)
        .toList()
    if (activeItems.isEmpty()) return

    BoxWithConstraints(modifier = modifier.padding(top = 10.dp, start = 6.dp, end = 6.dp)) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val rowHeightPx = with(density) { (30.dp * textScale.coerceIn(0.8f, 1.3f)).roundToPx() }
        activeItems.forEach { item ->
            val itemKey = item.id.ifBlank { "${item.positionMs}_${item.content}" }
            key(itemKey) {
                val elapsed = (renderPosition - item.positionMs).coerceIn(0L, activeWindowMs)
                val progress = elapsed.toFloat() / activeWindowMs.toFloat()
                val row = (itemKey.hashCode() and Int.MAX_VALUE) % rowCount
                val x = (widthPx + 48f - (widthPx + 320f) * progress).roundToInt()
                val y = row * rowHeightPx
                DanmakuBubble(
                    item = item,
                    opacity = opacity,
                    textScale = textScale,
                    modifier = Modifier.offset { IntOffset(x, y) }
                )
            }
        }
    }
}

@Composable
private fun DanmakuBubble(
    item: DanmakuItem,
    opacity: Float,
    textScale: Float,
    modifier: Modifier = Modifier
) {
    val shape = MaterialTheme.shapes.large
    val tier = when {
        item.styleType.equals("permanent", ignoreCase = true) || item.vipPermanent || item.isAdmin -> "permanent"
        item.styleType.equals("vip", ignoreCase = true) || item.isVip -> "vip"
        else -> "normal"
    }
    val baseModifier = modifier
        .heightIn(min = 24.dp, max = 30.dp)
        .widthIn(max = 420.dp)
        .clip(shape)
        .border(
            width = 1.dp,
            color = when (tier) {
                "permanent" -> PlayerDangerRed.copy(alpha = 0.62f)
                "vip" -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.76f)
            },
            shape = shape
        )
    val decorated = when (tier) {
        "permanent" -> baseModifier.background(
            brush = Brush.horizontalGradient(
                listOf(
                    Color(0xFFFF5D6C).copy(alpha = 0.92f),
                    Color(0xFFFF7B89).copy(alpha = 0.90f),
                    PlayerDangerRed.copy(alpha = 0.88f),
                    Color(0xFFFF7B89).copy(alpha = 0.90f),
                    Color(0xFFFF5D6C).copy(alpha = 0.92f)
                )
            ),
            shape = shape
        )
        "vip" -> baseModifier.background(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.90f), shape = shape)
        else -> baseModifier.background(color = MaterialTheme.colorScheme.surface, shape = shape)
    }
    Text(
        text = item.content,
        modifier = decorated.alpha(opacity.coerceIn(0.3f, 1f)).padding(horizontal = 10.dp, vertical = 4.dp),
        color = if (tier == "normal") MaterialTheme.colorScheme.onSurface else Color.White,
        style = MaterialTheme.typography.labelMedium.copy(fontSize = (13f * textScale.coerceIn(0.8f, 1.3f)).sp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun DanmakuSendDialog(
    onDismiss: () -> Unit,
    onSend: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        delay(120)
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    AppAlertDialog(
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp,
        onDismissRequest = onDismiss,
        title = { Text("发送弹幕") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = text,
                    onValueChange = { text = it.take(80) },
                    placeholder = "输入弹幕内容",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                )
            }
        },
        confirmButton = {
            AppDialogButtonRow(
                dismissText = "取消",
                onDismiss = onDismiss,
                confirmText = "发送",
                confirmEnabled = text.trim().isNotBlank(),
                onConfirm = {
                    val value = text.trim()
                    if (value.isNotBlank()) onSend(value)
                }
            )
        },
        dismissButton = {}
    )
}


@Composable
private fun DanmakuListBottomSheet(
    items: List<DanmakuItem>,
    totalCount: Int,
    blockedCount: Int,
    onDismiss: () -> Unit
) {
    AppDirectorySheet(
        visible = true,
        title = "当前弹幕列表",
        onDismiss = onDismiss
    ) { listMaxHeight ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = listMaxHeight)
        ) {
            Text(
                text = if (blockedCount > 0) "共 ${totalCount} 条 · 已屏蔽 ${blockedCount} 条" else "共 ${totalCount} 条",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("暂无可显示弹幕", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    itemsIndexed(items) { _, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatDuration(item.positionMs),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(64.dp)
                            )
                            Text(
                                text = item.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DanmakuBlockWordsPage(
    words: List<String>,
    onAddWord: (String) -> Unit,
    onRemoveWord: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit
) {
    var input by remember { mutableStateOf("") }

    AppScaffold(
        title = "屏蔽关键词",
        onBack = onBack,
        actions = {
            AppTextButton(
                text = "清空",
                enabled = words.isNotEmpty(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onClear
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (words.isEmpty()) {
                Text(
                    text = "暂无屏蔽词",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(horizontal = 18.dp, vertical = 18.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 76.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)
                ) {
                    items(words, key = { it }) { word ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = word,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            AppPlainIconButton(
                                icon = MiaoWuIcons.Close,
                                contentDescription = "删除屏蔽词",
                                onClick = { onRemoveWord(word) },
                                iconSize = 19.dp,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f))
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .imePadding(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppTextField(
                        value = input,
                        onValueChange = { input = it.take(20) },
                        singleLine = true,
                        placeholder = "输入屏蔽词",
                        modifier = Modifier.weight(1f)
                    )
                    AppTextButton(
                        text = "添加",
                        enabled = input.trim().isNotBlank(),
                        onClick = {
                            val value = input.trim()
                            if (value.isNotBlank()) {
                                onAddWord(value)
                                input = ""
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DanmakuSettingsBottomSheet(
    visible: Boolean,
    showDanmaku: Boolean,
    scrollSeconds: Float,
    density: Float,
    opacity: Float,
    textScale: Float,
    onShowDanmakuChange: (Boolean) -> Unit,
    onScrollSecondsChange: (Float) -> Unit,
    onDensityChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onTextScaleChange: (Float) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
    onOpenList: () -> Unit,
    onOpenBlockWords: () -> Unit
) {
    AppDirectorySheet(
        visible = visible,
        title = "弹幕设置",
        onDismiss = onDismiss,
        headerActions = {
            Text(
                text = "重置",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .appSilentClickable(onClick = onReset)
            )
            Spacer(Modifier.width(4.dp))
        }
    ) { contentMaxHeight ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = contentMaxHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("弹幕开关", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                AppSwitch(checked = showDanmaku, onCheckedChange = onShowDanmakuChange)
            }

            DanmakuSettingSlider(
                label = "滚动速度",
                value = scrollSeconds,
                valueRange = 3.5f..12f,
                display = "${"%.1f".format(scrollSeconds)} 秒",
                onValueChange = onScrollSecondsChange
            )
            DanmakuSettingSlider(
                label = "同屏密度",
                value = density,
                valueRange = 0.3f..1.2f,
                display = "${(density * 100).roundToInt()}%",
                onValueChange = onDensityChange
            )
            DanmakuSettingSlider(
                label = "不透明度",
                value = opacity,
                valueRange = 0.3f..1f,
                display = "${(opacity * 100).roundToInt()}%",
                onValueChange = onOpacityChange
            )
            DanmakuSettingSlider(
                label = "字体大小",
                value = textScale,
                valueRange = 0.8f..1.3f,
                display = "${(textScale * 100).roundToInt()}%",
                onValueChange = onTextScaleChange
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppSecondaryButton(
                    text = "查看弹幕列表",
                    onClick = onOpenList,
                    modifier = Modifier.weight(1f)
                )
                AppSecondaryButton(
                    text = "屏蔽词管理",
                    onClick = onOpenBlockWords,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DanmakuSettingSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    display: String,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(display, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AppValueSlider(
            value = value,
            valueRange = valueRange,
            onValueChange = onValueChange
        )
    }
}

private fun currentPlaybackTrack(playerState: PlayerState): TrackInfo? {
    playerState.playlist.getOrNull(playerState.currentIndex)?.let { return it }
    val url = playerState.currentUrl ?: return null
    return TrackInfo(
        seriesId = url,
        title = playerState.currentTitle.ifBlank { "当前播放" },
        audioUrl = url,
        coverUrl = playerState.currentCoverUrl
    )
}

private fun findDownloadTask(tasks: List<DownloadTask>, track: TrackInfo): DownloadTask? {
    return tasks.firstOrNull { task ->
        task.seriesId == track.seriesId ||
                task.url == track.audioUrl ||
                (track.downloadTaskId != null && task.id == track.downloadTaskId)
    }
}

private fun isLocalPlaybackTrack(track: TrackInfo): Boolean {
    return track.audioUrl.startsWith("download://") || track.audioUrl.startsWith("file:")
}

private fun isRemotePlaybackTrack(track: TrackInfo): Boolean {
    return track.audioUrl.isBlank() || track.audioUrl.startsWith("remote://")
}

private fun createDownloadTaskForTrack(track: TrackInfo): DownloadTask {
    return AudioDownloadManager.createTask(
        dramaId = track.dramaId ?: "single_${track.seriesId}",
        seriesId = track.seriesId,
        dramaName = track.dramaName ?: "当前播放",
        seriesName = track.title.ifBlank { "当前剧集" },
        audioUrl = track.audioUrl,
        spareUrl = track.backupAudioUrl,
        subtitleUrl = track.subtitleUrl,
        coverUrl = track.coverUrl
    )
}

private fun handleTracksDownload(
    playerManager: AudioPlayerManager,
    downloadManager: AudioDownloadManager,
    tracks: List<TrackInfo>,
    downloadTasks: List<DownloadTask>,
    isVip: Boolean,
    onRequireVip: () -> Unit,
    onOpenDownloads: (() -> Unit)?,
    onResolveDownloadLinks: (List<Pair<String, String>>, (Map<String, VerifiedDownloadLink>) -> Unit) -> Unit,
    scope: kotlinx.coroutines.CoroutineScope,
    snackbarHostState: SnackbarHostState,
    onFinished: (() -> Unit)? = null
) {
    if (!isVip) {
        onRequireVip()
        onFinished?.invoke()
        return
    }

    scope.launch {
        val resolvedTracks = mutableListOf<TrackInfo>()
        tracks.filterNot { isLocalPlaybackTrack(it) }.forEach { track ->
            val resolved = playerManager.resolveTrackForExternalUse(track)
            if (resolved != null && !isRemotePlaybackTrack(resolved)) {
                resolvedTracks.add(resolved)
            }
        }

        val pairs = downloadTicketPairsForTracks(resolvedTracks)
        if (pairs.isEmpty()) {
            snackbarHostState.showSnackbar("当前剧集暂不能下载")
            onFinished?.invoke()
            return@launch
        }

        onResolveDownloadLinks(pairs) { verifiedLinks ->
            scope.launch downloadQueue@{
                if (verifiedLinks.isEmpty()) {
                    snackbarHostState.showSnackbar("服务器未下发下载链接")
                    onFinished?.invoke()
                    return@downloadQueue
                }

                val newTasks = mutableListOf<DownloadTask>()
                var retryCount = 0

                resolvedTracks.forEach { track ->
                    val link = verifiedLinks[track.seriesId]
                    val downloadUrl = link?.primaryUrl.orEmpty()
                    if (downloadUrl.isBlank()) return@forEach
                    val verifiedTrack = track.copy(
                        audioUrl = downloadUrl,
                        backupAudioUrl = link?.spareUrl?.trim()?.takeIf { it.isNotBlank() }
                            ?: track.backupAudioUrl,
                        subtitleUrl = link?.subtitleUrl?.trim()?.takeIf { it.isNotBlank() }
                            ?: track.subtitleUrl
                    )
                    when (val existing = findDownloadTask(downloadTasks, verifiedTrack)) {
                        null -> newTasks.add(createDownloadTaskForTrack(verifiedTrack))
                        else -> when (existing.status) {
                            DownloadStatus.FAILED -> {
                                downloadManager.retry(existing.id)
                                retryCount += 1
                            }
                            DownloadStatus.COMPLETED, DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED, DownloadStatus.PAUSED -> Unit
                        }
                    }
                }

                val addedCount = if (newTasks.isNotEmpty()) downloadManager.enqueue(newTasks) else 0
                val changedCount = addedCount + retryCount
                if (changedCount > 0) {
                    val result = snackbarHostState.showSnackbar(
                        message = "已加入下载列表：${changedCount} 集",
                        actionLabel = "查看"
                    )
                    if (result == SnackbarResult.ActionPerformed) onOpenDownloads?.invoke()
                } else {
                    snackbarHostState.showSnackbar("已在下载列表中，或服务器未下发可下载音频地址")
                }
                onFinished?.invoke()
            }
        }
    }
}

private fun compactDownloadButtonText(task: DownloadTask?): String {
    return when (task?.status) {
        DownloadStatus.COMPLETED -> "已下载"
        DownloadStatus.DOWNLOADING -> "下载中"
        DownloadStatus.QUEUED -> "等待"
        DownloadStatus.PAUSED -> "暂停"
        DownloadStatus.FAILED -> "重下"
        null -> "下载"
    }
}

private val PlayerDangerRed = Color(0xFFE53935)


private fun downloadTicketPairsForTracks(tracks: List<TrackInfo>): List<Pair<String, String>> {
    return tracks.mapNotNull { track ->
        val dramaId = track.dramaId.orEmpty().trim()
        val seriesId = track.seriesId.trim()
        if (dramaId.isBlank() || seriesId.isBlank()) null else dramaId to seriesId
    }.distinct()
}

@Composable
private fun AudioDownloadAccessDialog(
    count: Int,
    coinBalance: Int,
    onDismiss: () -> Unit,
    onOpenVip: () -> Unit,
    onUseCoin: () -> Unit
) {
    val cost = count.coerceAtLeast(1)
    AppAlertDialog(
        containerColor = appDialogContainerColor(),
        onDismissRequest = onDismiss,
        title = { Text("下载权限") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("本次 ${cost} 集 · 需要 ${cost} 喵币")
                Text("余额：${coinBalance} 喵币", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            AppDialogThreeActionColumn(
                primaryText = "使用${cost}喵币下载",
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
private fun PlayerEngineDialog(
    playerState: PlayerState,
    onDismiss: () -> Unit,
    onSelect: (PlayerEngineType) -> Unit,
    onUnavailable: () -> Unit
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text("选择播放引擎") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    PlayerEngineType.MEDIA3 to ("原生播放器" to "原生播放器，字幕匹配度高但是加载慢"),
                    PlayerEngineType.TENCENT to ("腾讯云播放器" to "腾讯云播放器，加载快但是字幕匹配度低")
                ).forEach { (engine, labels) ->
                    val selected = playerState.playerEngineType == engine
                    val available = engine != PlayerEngineType.TENCENT || playerState.tencentEngineAvailable
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .appSilentClickable {
                                if (available) onSelect(engine) else onUnavailable()
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppRadioButton(selected = selected, onClick = null, enabled = available)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(labels.first, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (available) labels.second else "未配置当前应用的腾讯播放器 License",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogButtonRow(confirmText = "关闭", onConfirm = onDismiss)
        },
        dismissButton = { }
    )
}

@Composable
private fun SubtitleTimingBottomSheet(
    visible: Boolean,
    offsetMs: Long,
    onDismiss: () -> Unit,
    onAdjust: (Long) -> Unit,
    onReset: () -> Unit
) {
    AppDirectorySheet(
        visible = visible,
        title = "字幕微调",
        onDismiss = onDismiss,
        centerTitle = true,
        showCloseAction = false,
        headerLeading = {
            AppPlainIconButton(
                icon = MiaoWuIcons.KeyboardArrowDown,
                contentDescription = "收起",
                onClick = onDismiss,
                iconSize = 20.dp,
                tint = MaterialTheme.colorScheme.onSurface
            )
        },
        headerActions = {
            Text(
                text = "重置",
                style = MaterialTheme.typography.bodyLarge,
                color = if (offsetMs != 0L) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 7.dp)
                    .appSilentClickable(enabled = offsetMs != 0L, onClick = onReset)
            )
        }
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Text(
                text = subtitleOffsetText(offsetMs),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                color = if (offsetMs == 0L) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "字幕比声音慢就提前，字幕比声音快就延后；切换剧集后自动恢复。",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TimerChoiceCard(
                    text = "提前0.5秒",
                    selected = false,
                    onClick = { onAdjust(500L) },
                    modifier = Modifier.weight(1f)
                )
                TimerChoiceCard(
                    text = "延后0.5秒",
                    selected = false,
                    onClick = { onAdjust(-500L) },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TimerChoiceCard(
                    text = "提前0.1秒",
                    selected = false,
                    onClick = { onAdjust(100L) },
                    modifier = Modifier.weight(1f)
                )
                TimerChoiceCard(
                    text = "延后0.1秒",
                    selected = false,
                    onClick = { onAdjust(-100L) },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

private val speedSheetSteps = listOf(0.5f, 1f, 1.5f, 2f, 2.5f, 3f)

@Composable
private fun SpeedBottomSheet(
    visible: Boolean,
    currentSpeed: Float,
    onDismiss: () -> Unit,
    onSetSpeed: (Float) -> Unit
) {
    var sliderValue by remember(visible) { mutableFloatStateOf(currentSpeed.toSpeedTenth()) }

    LaunchedEffect(visible, currentSpeed) {
        if (visible) sliderValue = currentSpeed.toSpeedTenth()
    }

    AppDirectorySheet(
        visible = visible,
        title = "倍速",
        onDismiss = onDismiss,
        headerActions = {
            Text(
                text = "重置",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .appSilentClickable {
                        val reset = 1f
                        sliderValue = reset
                        onSetSpeed(reset)
                    }
            )
            Spacer(Modifier.width(4.dp))
        }
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text(
                text = "语速 ${formatSpeed(sliderValue)}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(20.dp))
            AppValueSlider(
                value = sliderValue,
                valueRange = 0.5f..3f,
                onValueChange = { value ->
                    val snapped = value.toSpeedTenth()
                    if (snapped != sliderValue) {
                        sliderValue = snapped
                        onSetSpeed(snapped)
                    }
                }
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                speedSheetSteps.forEach { step ->
                    Text(
                        text = formatSpeed(step),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (step == sliderValue) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

private fun Float.toSpeedTenth(): Float =
    ((coerceIn(0.5f, 3f) * 10f).roundToInt() / 10f).coerceIn(0.5f, 3f)

@Composable
private fun TimerBottomSheet(
    visible: Boolean,
    currentEpisodeRemaining: Int,
    currentTimerRemainingMs: Long,
    onDismiss: () -> Unit,
    onSetTimer: (Int) -> Unit,
    onSetEpisodeTimer: (Int) -> Unit,
    onClearTimer: () -> Unit
) {
    var showCustomPicker by remember(visible) { mutableStateOf(false) }
    val episodeOptions = remember { listOf(1 to "播完本集", 3 to "播完3集", 5 to "播完5集") }
    val timerOptions = remember { listOf(10, 30, 60, 90) }

    AppDirectorySheet(
        visible = visible,
        title = "定时停止播放",
        onDismiss = onDismiss,
        centerTitle = true,
        showCloseAction = false,
        headerLeading = {
            AppPlainIconButton(
                icon = MiaoWuIcons.KeyboardArrowDown,
                contentDescription = "收起",
                onClick = onDismiss,
                iconSize = 20.dp,
                tint = MaterialTheme.colorScheme.onSurface
            )
        },
        headerActions = {
            Text(
                text = "重置",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 7.dp)
                    .appSilentClickable(onClick = onClearTimer)
            )
        }
    ) { listMaxHeight ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = listMaxHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Text(
                text = "按集数",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                episodeOptions.forEach { (episodes, label) ->
                    TimerChoiceCard(
                        text = label,
                        selected = currentEpisodeRemaining == episodes,
                        onClick = { onSetEpisodeTimer(episodes) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = "按时间",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                timerOptions.forEach { minutes ->
                    TimerChoiceCard(
                        text = "${minutes}分钟",
                        selected = false,
                        onClick = { onSetTimer(minutes) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .appSilentClickable { showCustomPicker = true },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "自定义时长 ›",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    if (showCustomPicker) {
        CustomTimerPickerSheet(
            visible = true,
            currentTimerRemainingMs = currentTimerRemainingMs,
            onDismiss = { showCustomPicker = false },
            onConfirm = { totalMinutes ->
                showCustomPicker = false
                onSetTimer(totalMinutes)
            }
        )
    }
}

@Composable
private fun TimerChoiceCard(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(AppShapes.Control)
            .appSilentClickable(onClick = onClick),
        shape = AppShapes.Control,
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CustomTimerPickerSheet(
    visible: Boolean,
    currentTimerRemainingMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val initialTotalMinutes = remember(visible, currentTimerRemainingMs) {
        if (currentTimerRemainingMs > 0L) {
            ((currentTimerRemainingMs + 59_999L) / 60_000L).toInt().coerceIn(1, 23 * 60 + 59)
        } else {
            5
        }
    }
    var selectedHour by remember(visible, initialTotalMinutes) { mutableIntStateOf(initialTotalMinutes / 60) }
    var selectedMinute by remember(visible, initialTotalMinutes) { mutableIntStateOf(initialTotalMinutes % 60) }

    AppDirectorySheet(
        visible = visible,
        title = "",
        onDismiss = onDismiss,
        centerTitle = true,
        showCloseAction = false,
        headerLeading = {
            Text(
                text = "取消",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 7.dp)
                    .appSilentClickable(onClick = onDismiss)
            )
        },
        headerActions = {
            Text(
                text = "确定",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 7.dp)
                    .appSilentClickable {
                        val totalMinutes = selectedHour * 60 + selectedMinute
                        onConfirm(totalMinutes.coerceAtLeast(1))
                    }
            )
        }
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(264.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TimerWheelPicker(
                    modifier = Modifier.weight(1f),
                    values = 0..23,
                    selectedValue = selectedHour,
                    suffix = "小时",
                    onSelected = { selectedHour = it }
                )
                TimerWheelPicker(
                    modifier = Modifier.weight(1f),
                    values = 0..59,
                    selectedValue = selectedMinute,
                    suffix = "分钟",
                    onSelected = { selectedMinute = it }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimerWheelPicker(
    values: IntRange,
    selectedValue: Int,
    suffix: String,
    modifier: Modifier = Modifier,
    onSelected: (Int) -> Unit
) {
    val wheelValues = remember(values.first, values.last) { values.toList() }
    val itemHeight = 48.dp
    val repeatCount = 200
    val totalItems = wheelValues.size * repeatCount
    val initialValueIndex = remember(wheelValues, selectedValue) {
        wheelValues.indexOf(selectedValue).coerceAtLeast(0)
    }
    val initialCenterItem = remember(wheelValues, initialValueIndex) {
        (repeatCount / 2) * wheelValues.size + initialValueIndex
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (initialCenterItem - 2).coerceAtLeast(0)
    )
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val centerItemIndex by remember(listState, initialCenterItem) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            layoutInfo.visibleItemsInfo
                .minByOrNull { item -> kotlin.math.abs((item.offset + item.size / 2) - viewportCenter) }
                ?.index
                ?: initialCenterItem
        }
    }

    LaunchedEffect(centerItemIndex, wheelValues) {
        val value = wheelValues[centerItemIndex % wheelValues.size]
        if (value != selectedValue) onSelected(value)
    }

    Box(
        modifier = modifier.height(240.dp),
        contentAlignment = Alignment.Center
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            modifier = Modifier.fillMaxSize()
        ) {
            items(totalItems) { listIndex ->
                val value = wheelValues[listIndex % wheelValues.size]
                val centerProximity by remember(listState, listIndex) {
                    derivedStateOf {
                        val layoutInfo = listState.layoutInfo
                        val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == listIndex }
                            ?: return@derivedStateOf 0f
                        val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
                        val itemCenter = itemInfo.offset + itemInfo.size / 2f
                        val distanceInItems = kotlin.math.abs(itemCenter - viewportCenter) / itemInfo.size.coerceAtLeast(1).toFloat()
                        val raw = (1f - distanceInItems / 2f).coerceIn(0f, 1f)
                        raw * raw * (3f - 2f * raw)
                    }
                }
                val scale = 0.68f + 0.32f * centerProximity
                val contentAlpha = 0.38f + 0.62f * centerProximity
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$value$suffix",
                        modifier = Modifier.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = contentAlpha
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}


private fun repeatModeText(mode: RepeatMode): String {
    return when (mode) {
        RepeatMode.NONE -> "顺序播放"
        RepeatMode.ONE -> "单集循环"
        RepeatMode.ALL -> "列表循环"
    }
}

private fun nextRepeatModeText(current: RepeatMode): String {
    val modes = RepeatMode.entries
    return repeatModeText(modes[(current.ordinal + 1) % modes.size])
}

private fun subtitleOffsetText(offsetMs: Long): String {
    if (offsetMs == 0L) return "当前未调整"
    val seconds = kotlin.math.abs(offsetMs) / 1000.0
    return if (offsetMs > 0L) {
        "字幕已提前 %.1f 秒".format(seconds)
    } else {
        "字幕已延后 %.1f 秒".format(seconds)
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0L)
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

private fun timerChipText(playerState: PlayerState): String {
    return when {
        playerState.timerEpisodeRemaining > 0 -> "${playerState.timerEpisodeRemaining}集"
        playerState.timerRemainingMs > 0L -> formatRemaining(playerState.timerRemainingMs)
        else -> "定时"
    }
}

private fun formatRemaining(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}


private fun toggleDesktopSubtitleFromPlayerPage(context: android.content.Context) {
    val intent = Intent(context, PlaybackNotificationService::class.java)
        .setAction(ACTION_TOGGLE_DESKTOP_SUBTITLE_FROM_PLAYER_PAGE)
    runCatching {
        ContextCompat.startForegroundService(context, intent)
    }.recoverCatching {
        context.startService(intent)
    }
}

private const val ACTION_TOGGLE_DESKTOP_SUBTITLE_FROM_PLAYER_PAGE = "com.miaowufm.player.action.TOGGLE_DESKTOP_SUBTITLE"

private const val DANMAKU_BLOCK_WORDS_PREFS = "miaowu_danmaku_settings"
private const val DANMAKU_BLOCK_WORDS_KEY = "blocked_words"

private fun loadBlockedDanmakuWords(context: Context): Set<String> =
    context.applicationContext
        .getSharedPreferences(DANMAKU_BLOCK_WORDS_PREFS, Context.MODE_PRIVATE)
        .getStringSet(DANMAKU_BLOCK_WORDS_KEY, emptySet())
        .orEmpty()
        .mapNotNull { it.trim().takeIf(String::isNotBlank) }
        .toSet()

private fun saveBlockedDanmakuWords(context: Context, words: Set<String>) {
    context.applicationContext
        .getSharedPreferences(DANMAKU_BLOCK_WORDS_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putStringSet(DANMAKU_BLOCK_WORDS_KEY, words.toSet())
        .apply()
}

private fun formatSpeed(speed: Float): String {
    return if (speed % 1.0f == 0f) {
        "${speed.toInt()}x"
    } else {
        "%.2fx".format(speed).replace(".00", "").replace("0x", "x")
    }
}

