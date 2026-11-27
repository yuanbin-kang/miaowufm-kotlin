package com.miaowufm.player.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.miaowufm.player.data.model.DramaComment
import com.miaowufm.player.data.model.DramaDetail
import com.miaowufm.player.data.model.DramaSeries
import com.miaowufm.player.data.model.DramaSocialState
import com.miaowufm.player.download.DownloadStatus
import com.miaowufm.player.download.DownloadTask
import com.miaowufm.player.ui.common.AppMediaCover
import com.miaowufm.player.ui.common.AppMediaTitle
import com.miaowufm.player.ui.common.AppPlainIconButton
import com.miaowufm.player.ui.common.AppPrimaryTextTabs
import com.miaowufm.player.ui.common.AppRecommendationItem
import com.miaowufm.player.ui.common.AppRecommendationSection
import com.miaowufm.player.ui.common.AppTextButton
import com.miaowufm.player.ui.common.DirectoryBottomSheet
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuLoadingIndicator
import com.miaowufm.player.ui.common.MiaoWuTopBarNavigationIconSize
import com.miaowufm.player.ui.common.TipCoinDialog
import com.miaowufm.player.ui.common.appSilentClickable

@Composable
internal fun DramaDetailEditorialPage(
    detail: DramaDetail,
    seriesList: List<DramaSeries>,
    seriesTotal: Int,
    currentSeriesId: String?,
    isPlaying: Boolean,
    episodeProgressMs: Map<String, Long>,
    loadingSeriesId: String?,
    isFavorite: Boolean,
    social: DramaSocialState,
    coinBalance: Int,
    comments: List<DramaComment>,
    commentTotal: Long,
    commentsLoading: Boolean,
    selectedTab: Int,
    isOffline: Boolean,
    isSeriesRefreshing: Boolean,
    isSeriesLoadingMore: Boolean,
    canLoadMoreSeries: Boolean,
    seriesError: String?,
    downloadTasks: List<DownloadTask>,
    recommendations: List<AppRecommendationItem>,
    listState: LazyListState,
    topBarTitleAlpha: Float,
    statusBarHeight: Dp,
    topBarHeight: Dp,
    focusCommentId: String?,
    focusReplyId: String?,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onTagClick: (String) -> Unit,
    onFavorite: () -> Unit,
    onPlayAll: () -> Unit,
    onPlaySeries: (Int) -> Unit,
    onDownload: () -> Unit,
    onTip: (Int) -> Unit,
    onTabSelected: (Int) -> Unit,
    onLoadMoreSeries: () -> Unit,
    onRecommendationClick: (String) -> Unit,
    onFocusConsumed: () -> Unit,
    onSubmitComment: (String) -> Unit,
    onBeginReply: (String, String?, String) -> Unit,
    onDeleteComment: (String, String?) -> Unit,
    onLikeComment: (String, String?) -> Unit
) {
    var synopsisExpanded by remember(detail.dramaId) { mutableStateOf(false) }
    var showTipDialog by remember(detail.dramaId) { mutableStateOf(false) }
    var showDirectory by remember(detail.dramaId) { mutableStateOf(false) }
    val episodeStripListState = rememberLazyListState()
    var didInitialEpisodeCenter by remember(detail.dramaId) { mutableStateOf(false) }
    val downloadedSeriesIds = remember(downloadTasks, detail.dramaId) {
        downloadTasks.asSequence()
            .filter { it.dramaId == detail.dramaId && it.status == DownloadStatus.COMPLETED }
            .map { it.seriesId }
            .toSet()
    }
    val downloadingSeriesIds = remember(downloadTasks, detail.dramaId) {
        downloadTasks.asSequence()
            .filter {
                it.dramaId == detail.dramaId &&
                    it.status in setOf(DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED)
            }
            .map { it.seriesId }
            .toSet()
    }

    LaunchedEffect(selectedTab, detail.dramaId) {
        if (selectedTab == 1) listState.animateScrollToItem(3)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp)
        ) {
            item {
                EditorialHero(
                    detail = detail,
                    favoriteCount = social.favoriteCount,
                    isFavorite = isFavorite,
                    isOffline = isOffline,
                    onFavorite = onFavorite,
                    onTagClick = onTagClick
                )
            }
            item {
                EditorialDescription(
                    detail = detail,
                    expanded = synopsisExpanded,
                    onToggle = { synopsisExpanded = !synopsisExpanded },
                    onTagClick = onTagClick
                )
            }
            item {
                EditorialQuickActions(
                    isOffline = isOffline,
                    onDownload = onDownload,
                    onComments = { onTabSelected(1) },
                    onTip = { showTipDialog = true },
                    onShare = onShare
                )
            }
            item {
                EditorialSectionHeader(
                    selectedTab = selectedTab,
                    commentTotal = commentTotal,
                    onTabSelected = onTabSelected,
                    onOpenDirectory = { showDirectory = true }
                )
            }
            if (selectedTab == 0) {
                item {
                    EditorialEpisodeStrip(
                        seriesList = seriesList,
                        seriesTotal = seriesTotal,
                        listState = episodeStripListState,
                        autoCenterPending = !didInitialEpisodeCenter,
                        onAutoCentered = { didInitialEpisodeCenter = true },
                        currentSeriesId = currentSeriesId,
                        isPlaying = isPlaying,
                        episodeProgressMs = episodeProgressMs,
                        loadingSeriesId = loadingSeriesId,
                        downloadedSeriesIds = downloadedSeriesIds,
                        downloadingSeriesIds = downloadingSeriesIds,
                        isRefreshing = isSeriesRefreshing,
                        isLoadingMore = isSeriesLoadingMore,
                        canLoadMore = canLoadMoreSeries,
                        error = seriesError,
                        onPlaySeries = onPlaySeries,
                        onOpenDirectory = { showDirectory = true },
                        onLoadMore = onLoadMoreSeries
                    )
                }
                if (!isOffline) {
                    item {
                        EditorialCommentEntry(
                            commentTotal = commentTotal,
                            comments = comments,
                            onClick = { onTabSelected(1) }
                        )
                    }
                }
                if (recommendations.isNotEmpty()) {
                    item {
                        AppRecommendationSection(
                            items = recommendations,
                            onItemClick = onRecommendationClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(top = 8.dp, bottom = 14.dp),
                            title = "猜你喜欢",
                            portraitCovers = false
                        )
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
                            comments = comments,
                            commentTotal = commentTotal,
                            isLoading = commentsLoading,
                            focusCommentId = focusCommentId,
                            focusReplyId = focusReplyId,
                            onFocusConsumed = onFocusConsumed,
                            onSubmit = onSubmitComment,
                            onBeginReply = onBeginReply,
                            onDelete = onDeleteComment,
                            onLike = onLikeComment
                        )
                    }
                }
            }
        }

        EditorialTopBar(
            title = detail.name,
            titleAlpha = topBarTitleAlpha,
            statusBarHeight = statusBarHeight,
            topBarHeight = topBarHeight,
            onBack = onBack,
            onShare = onShare,
            modifier = Modifier.align(Alignment.TopCenter).zIndex(3f)
        )
    }

    if (showTipDialog && !isOffline) {
        TipCoinDialog(
            title = detail.name.ifBlank { "广播剧" },
            coinBalance = coinBalance,
            onDismiss = { showTipDialog = false },
            onTip = { amount ->
                showTipDialog = false
                onTip(amount)
            }
        )
    }

    EditorialDirectorySheet(
        visible = showDirectory,
        title = detail.name.ifBlank { "选集" },
        seriesList = seriesList,
        currentSeriesId = currentSeriesId,
        downloadedSeriesIds = downloadedSeriesIds,
        downloadingSeriesIds = downloadingSeriesIds,
        downloadEnabled = !isOffline,
        onDismiss = { showDirectory = false },
        onDownload = {
            showDirectory = false
            onDownload()
        },
        onSelect = { index ->
            showDirectory = false
            onPlaySeries(index)
        }
    )
}

@Composable
private fun EditorialHero(
    detail: DramaDetail,
    favoriteCount: Long,
    isFavorite: Boolean,
    isOffline: Boolean,
    onFavorite: () -> Unit,
    onTagClick: (String) -> Unit
) {
    val labels = detail.dramaLabelNameList.orEmpty().filter { it.isNotBlank() }.distinct()
    var labelsExpanded by remember(detail.dramaId) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(282.dp)
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(154.dp)
        ) {
            AppMediaCover(
                model = detail.displayCoverUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(0.dp),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.24f))
            )
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
                .offset(y = 118.dp),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {}
        Surface(
            modifier = Modifier
                .offset(x = 12.dp, y = 98.dp)
                .size(width = 120.dp, height = 162.dp),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
            shadowElevation = 3.dp,
            tonalElevation = 0.dp
        ) {
            AppMediaCover(
                model = detail.displayCoverUrl,
                contentDescription = detail.name,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(10.dp),
                contentScale = ContentScale.Crop
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 147.dp, top = 130.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            AppMediaTitle(
                text = detail.name.ifBlank { "未命名广播剧" },
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 24.sp)
            )
            Row(modifier = Modifier.fillMaxWidth().height(24.dp), verticalAlignment = Alignment.CenterVertically) {
                LazyRow(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    detail.stateFlag?.takeIf { it.isNotBlank() }?.let { state ->
                        item { EditorialTag(state, onClick = null) }
                    }
                    items(if (labelsExpanded) labels else labels.take(4)) { label ->
                        EditorialTag(label, onClick = { onTagClick(label) })
                    }
                }
                if (labels.size > 4) {
                    Icon(
                        iconRes = if (labelsExpanded) MiaoWuIcons.ExpandLess else MiaoWuIcons.ExpandMore,
                        contentDescription = if (labelsExpanded) "收起全部标签" else "展开全部标签",
                        modifier = Modifier.size(24.dp).appSilentClickable { labelsExpanded = !labelsExpanded },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(editorialCompactCount(detail.playNum), fontSize = 16.sp, fontWeight = FontWeight.Black)
                Text("总播放", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                Text(editorialCompactCount(favoriteCount), fontSize = 16.sp, fontWeight = FontWeight.Black)
                Text("人追剧", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .appSilentClickable(enabled = !isOffline, onClick = onFavorite),
                    color = if (isFavorite) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(17.dp),
                    border = if (isFavorite) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)) else null
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(
                            iconRes = if (isFavorite) MiaoWuIcons.Favorite else MiaoWuIcons.FavoriteBorder,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isOffline) "离线剧目" else if (isFavorite) "已追剧" else "追剧",
                            color = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

            }
        }
    }
}

@Composable
private fun EditorialTag(text: String, onClick: (() -> Unit)?) {
    Surface(
        modifier = Modifier
            .height(23.dp)
            .then(if (onClick != null) Modifier.appSilentClickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                modifier = Modifier.padding(horizontal = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EditorialTopBar(
    title: String,
    titleAlpha: Float,
    statusBarHeight: Dp,
    topBarHeight: Dp,
    onBack: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val collapsed = titleAlpha >= 0.55f
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(topBarHeight)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = titleAlpha.coerceIn(0f, 1f)))
    ) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(statusBarHeight))
            Row(Modifier.fillMaxWidth().height(50.dp), verticalAlignment = Alignment.CenterVertically) {
                AppPlainIconButton(
                    icon = MiaoWuIcons.Back,
                    contentDescription = "返回",
                    onClick = onBack,
                    iconSize = MiaoWuTopBarNavigationIconSize,
                    tint = if (collapsed) MaterialTheme.colorScheme.onSurface else Color.White
                )
                Text(
                    text = title,
                    modifier = Modifier.weight(1f).graphicsLayer { alpha = titleAlpha },
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AppPlainIconButton(
                    icon = MiaoWuIcons.Share,
                    contentDescription = "分享",
                    onClick = onShare,
                    iconSize = 20.dp,
                    tint = if (collapsed) MaterialTheme.colorScheme.onSurface else Color.White
                )
            }
        }
    }
}

@Composable
private fun EditorialDescription(
    detail: DramaDetail,
    expanded: Boolean,
    onToggle: () -> Unit,
    onTagClick: (String) -> Unit
) {
    val synopsis = detail.synopsis?.takeIf { it.isNotBlank() } ?: "暂无简介"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .appSilentClickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = synopsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            maxLines = if (expanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Text(if (expanded) "收起" else "展开", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.width(3.dp))
            Icon(
                iconRes = if (expanded) MiaoWuIcons.ExpandLess else MiaoWuIcons.ExpandMore,
                contentDescription = if (expanded) "收起简介" else "展开简介",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        if (expanded) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(detail.dramaLabelNameList.orEmpty().filter { it.isNotBlank() }.distinct()) { label ->
                    EditorialTag(label, onClick = { onTagClick(label) })
                }
            }
        }
    }
}

@Composable
private fun EditorialQuickActions(
    isOffline: Boolean,
    onDownload: () -> Unit,
    onComments: () -> Unit,
    onTip: () -> Unit,
    onShare: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // 后台关掉某个动作时，入口本身要消失（不是点下去再提示不可用）。
        // "分享"没有对应开关，所以始终保留。
        if (com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("download")) {
            EditorialQuickAction("下载", MiaoWuIcons.Download, !isOffline, onDownload, Modifier.weight(1f))
        }
        if (com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("comment")) {
            EditorialQuickAction("评论", MiaoWuIcons.Comment, !isOffline, onComments, Modifier.weight(1f))
        }
        if (com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("tip")) {
            EditorialQuickAction("投喂", MiaoWuIcons.Paid, !isOffline, onTip, Modifier.weight(1f))
        }
        EditorialQuickAction("分享", MiaoWuIcons.Share, true, onShare, Modifier.weight(1f))
    }
}

@Composable
private fun EditorialQuickAction(
    label: String,
    icon: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.height(54.dp).clip(RoundedCornerShape(10.dp)).appSilentClickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            icon,
            label,
            Modifier.size(20.dp),
            if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
        )
        Spacer(Modifier.height(4.dp))
        Text(label, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun EditorialSectionHeader(
    selectedTab: Int,
    commentTotal: Long,
    onTabSelected: (Int) -> Unit,
    onOpenDirectory: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).height(58.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppPrimaryTextTabs(
            tabs = buildList {
                add("选集")
                // 后台关掉评论时，这个 tab 不能只在——留着点进去就是空壳。
                if (com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("comment")) {
                    add("评论${if (commentTotal > 0) " ${editorialCompactCount(commentTotal)}" else ""}")
                }
            },
            selectedIndex = selectedTab.coerceAtMost(if (com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("comment")) 1 else 0),
            onSelected = onTabSelected,
            modifier = Modifier.weight(1f)
        )
        if (selectedTab == 0) {
            Row(
                modifier = Modifier.height(44.dp).appSilentClickable(onClick = onOpenDirectory).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("更多", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                Icon(MiaoWuIcons.ChevronRight, "全部选集", Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EditorialEpisodeStrip(
    seriesList: List<DramaSeries>,
    seriesTotal: Int,
    listState: LazyListState,
    autoCenterPending: Boolean,
    onAutoCentered: () -> Unit,
    currentSeriesId: String?,
    isPlaying: Boolean,
    episodeProgressMs: Map<String, Long>,
    loadingSeriesId: String?,
    downloadedSeriesIds: Set<String>,
    downloadingSeriesIds: Set<String>,
    isRefreshing: Boolean,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    error: String?,
    onPlaySeries: (Int) -> Unit,
    onOpenDirectory: () -> Unit,
    onLoadMore: () -> Unit
) {
    val currentIndex = remember(seriesList, currentSeriesId) {
        seriesList.indexOfFirst { it.dramaSeriesId == currentSeriesId }
    }
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    var lastAutoLoadRequestedSize by remember(currentSeriesId) { mutableIntStateOf(-1) }

    LaunchedEffect(autoCenterPending, isUserDragging) {
        if (autoCenterPending && isUserDragging) {
            onAutoCentered()
        }
    }

    LaunchedEffect(
        autoCenterPending,
        currentSeriesId,
        currentIndex,
        seriesList.size,
        canLoadMore,
        isLoadingMore,
        isRefreshing
    ) {
        if (!autoCenterPending || currentSeriesId.isNullOrBlank() || currentIndex >= 0) {
            return@LaunchedEffect
        }
        if (seriesList.isEmpty() || isRefreshing || isLoadingMore) {
            return@LaunchedEffect
        }
        if (canLoadMore) {
            if (lastAutoLoadRequestedSize != seriesList.size) {
                lastAutoLoadRequestedSize = seriesList.size
                onLoadMore()
            }
        } else {
            onAutoCentered()
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).appSilentClickable(onClick = onOpenDirectory),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            shape = RoundedCornerShape(8.dp),
            tonalElevation = 0.dp
        ) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(MiaoWuIcons.Info, null, Modifier.size(16.dp), MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                // 后台关掉下载时，提示文案里也不能再承诺"下载支持多选剧集"。
                Text(
                    if (com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("download"))
                        "点击“更多”浏览完整目录，下载支持多选剧集"
                    else "点击“更多”浏览完整目录",
                    Modifier.weight(1f), MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        when {
            seriesList.isEmpty() && (isRefreshing || isLoadingMore) -> Box(Modifier.fillMaxWidth().height(92.dp), contentAlignment = Alignment.Center) { MiaoWuLoadingIndicator(compact = true, size = 20.dp, strokeWidth = 2.dp) }
            seriesList.isEmpty() -> Box(Modifier.fillMaxWidth().height(92.dp), contentAlignment = Alignment.Center) { Text(error ?: "暂无可播放剧集", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else -> Box(Modifier.fillMaxWidth()) {
                LaunchedEffect(autoCenterPending, currentIndex, seriesList.size, isUserDragging) {
                    if (!autoCenterPending || currentIndex < 0 || isUserDragging) return@LaunchedEffect
                    listState.scrollToItem(currentIndex)
                    withFrameNanos { }
                    val itemInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == currentIndex }
                    if (itemInfo != null) {
                        val viewportCenter = listState.layoutInfo.viewportSize.width / 2f
                        val itemCenter = itemInfo.offset + itemInfo.size / 2f
                        listState.scrollBy(itemCenter - viewportCenter)
                    }
                    onAutoCentered()
                }
                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(seriesList, key = { index, series -> series.dramaSeriesId.ifBlank { "editorial_series_$index" } }) { index, series ->
                        EditorialEpisodeCard(
                            index = index,
                            series = series,
                            isCurrent = currentSeriesId == series.dramaSeriesId,
                            isPlaying = isPlaying && currentSeriesId == series.dramaSeriesId,
                            isLoading = loadingSeriesId == series.dramaSeriesId,
                            playbackPositionMs = episodeProgressMs[series.dramaSeriesId] ?: 0L,
                            isDownloaded = series.dramaSeriesId in downloadedSeriesIds,
                            isDownloading = series.dramaSeriesId in downloadingSeriesIds,
                            onClick = { onPlaySeries(index) }
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = when {
                    seriesTotal > seriesList.size -> "已加载 ${seriesList.size}/$seriesTotal 集"
                    seriesList.isNotEmpty() -> "共 ${seriesList.size} 集"
                    else -> ""
                },
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            when {
                isLoadingMore -> MiaoWuLoadingIndicator(compact = true, size = 17.dp, strokeWidth = 2.dp)
                canLoadMore -> AppTextButton("加载更多", onClick = onLoadMore)
            }
        }
    }
}

@Composable
private fun EditorialEpisodeCard(
    index: Int,
    series: DramaSeries,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    playbackPositionMs: Long,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    onClick: () -> Unit
) {
    val cardColor = MaterialTheme.colorScheme.secondaryContainer

    val titleColor = if (isCurrent) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val supportingColor = if (isCurrent) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = Modifier.width(108.dp).height(82.dp).appSilentClickable(onClick = onClick),
        color = cardColor,
        shape = RoundedCornerShape(10.dp),
        border = if (isCurrent) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        tonalElevation = 0.dp
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = series.name.ifBlank { "第${index + 1}集" },
                color = titleColor,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.height(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isLoading) {
                    MiaoWuLoadingIndicator(compact = true, size = 14.dp, strokeWidth = 1.8.dp)
                } else {
                    Icon(if (isPlaying) MiaoWuIcons.Pause else MiaoWuIcons.Play, null, Modifier.size(14.dp), supportingColor)
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = when {
                        isLoading -> "加载中"
                        playbackPositionMs > 0L -> "听至 ${editorialPlaybackPosition(playbackPositionMs)}"
                        isDownloaded -> "已下载"
                        isDownloading -> "下载中"
                        else -> "第${index + 1}集"
                    },
                    color = supportingColor,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

private fun editorialPlaybackPosition(positionMs: Long): String {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds) else "%02d:%02d".format(minutes, seconds)
}

@Composable
private fun EditorialCommentEntry(commentTotal: Long, comments: List<DramaComment>, onClick: () -> Unit) {
    // 后台关掉评论时整块消失（含"查看全部"），而不是留一个点不动的壳。
    if (!com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("comment")) return
    Column(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).appSilentClickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("听友评论${if (commentTotal > 0) " (${editorialCompactCount(commentTotal)})" else ""}", Modifier.weight(1f), MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text("查看全部", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            Icon(MiaoWuIcons.ChevronRight, null, Modifier.size(18.dp), MaterialTheme.colorScheme.primary)
        }
        Text(comments.firstOrNull()?.content?.takeIf { it.isNotBlank() } ?: "来聊聊你对这部作品的感受吧", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private fun editorialCompactCount(value: Long): String = when {
    value >= 100_000_000L -> "%.1f亿".format(value / 100_000_000f)
    value >= 10_000L -> "%.1f万".format(value / 10_000f)
    else -> value.toString()
}.replace(".0", "")

@Composable
private fun EditorialDirectorySheet(
    visible: Boolean,
    title: String,
    seriesList: List<DramaSeries>,
    currentSeriesId: String?,
    downloadedSeriesIds: Set<String>,
    downloadingSeriesIds: Set<String>,
    downloadEnabled: Boolean,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onSelect: (Int) -> Unit
) {
    val currentIndex = seriesList.indexOfFirst { it.dramaSeriesId == currentSeriesId }
        .takeIf { it >= 0 } ?: 0
    val downloadedIndexes = seriesList.mapIndexedNotNull { index, series ->
        index.takeIf { series.dramaSeriesId in downloadedSeriesIds }
    }.toSet()
    val downloadingIndexes = seriesList.mapIndexedNotNull { index, series ->
        index.takeIf { series.dramaSeriesId in downloadingSeriesIds }
    }.toSet()

    DirectoryBottomSheet(
        visible = visible,
        title = title,
        items = seriesList.map { it.name.orEmpty() },
        currentIndex = currentIndex,
        itemPrefix = "Episode ",
        itemSuffix = "",
        currentText = "Playing",
        downloadedIndexes = downloadedIndexes,
        downloadingIndexes = downloadingIndexes,
        emptyText = "No episodes available",
        onDismiss = onDismiss,
        onSelect = onSelect
    )
}
