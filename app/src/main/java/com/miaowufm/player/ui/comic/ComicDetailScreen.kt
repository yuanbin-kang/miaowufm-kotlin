package com.miaowufm.player.ui.comic

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.miaowufm.player.ui.common.appSilentClickable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.miaowufm.player.data.model.DramaDetail
import com.miaowufm.player.data.model.DramaComment
import com.miaowufm.player.data.model.DramaSeries
import com.miaowufm.player.data.model.DramaSocialState
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppSecondaryButton
import com.miaowufm.player.ui.common.AppTextButton
import com.miaowufm.player.ui.common.AppAlertDialog
import com.miaowufm.player.ui.common.AppDialogThreeActionColumn
import com.miaowufm.player.ui.common.DirectoryBottomSheet
import com.miaowufm.player.ui.common.DownloadSelectionBottomSheet
import com.miaowufm.player.ui.common.ExpandableDescriptionCard
import com.miaowufm.player.ui.common.TipCoinDialog
import com.miaowufm.player.ui.common.CommentBottomSheet
import com.miaowufm.player.ui.common.AppSearchEmptyState
import com.miaowufm.player.ui.common.MiaoWuVisualScene
import com.miaowufm.player.ui.common.MiaoWuDetailHeader
import com.miaowufm.player.ui.common.MiaoWuDetailAction
import com.miaowufm.player.ui.common.MiaoWuScreenBackground
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuTopBarNavigationIconSize
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.AppPlainIconButton
import com.miaowufm.player.ui.common.AppRecommendationItem
import com.miaowufm.player.ui.common.AppRecommendationSection

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ComicDetailScreen(
    detail: DramaDetail?,
    seriesList: List<DramaSeries>,
    currentIndex: Int = 0,
    isLoading: Boolean,
    error: String?,
    isFavorite: Boolean = false,
    isVip: Boolean = false,
    coinBalance: Int = 0,
    social: DramaSocialState = DramaSocialState(),
    downloadedPageCount: Int = 0,
    totalDownloadTaskCount: Int = 0,
    downloadedChapterIndexes: Set<Int> = emptySet(),
    downloadingChapterIndexes: Set<Int> = emptySet(),
    hasReadHistory: Boolean = false,
    comments: List<DramaComment> = emptyList(),
    commentsLoading: Boolean = false,
    commentTotal: Long = 0,
    focusCommentId: String? = null,
    focusReplyId: String? = null,
    onCommentFocusConsumed: () -> Unit = {},
    onBack: () -> Unit,
    onStartRead: () -> Unit,
    onSelectChapter: (Int) -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    onTipComic: (Int) -> Unit = {},
    onOpenComments: () -> Unit = {},
    onRefreshComments: () -> Unit = {},
    onSubmitComment: (String, List<com.miaowufm.player.ui.CommunityUploadInput>) -> Unit = { _, _ -> },
    onAddCommentReply: (commentId: String, replyId: String?, content: String, uploads: List<com.miaowufm.player.ui.CommunityUploadInput>) -> Unit = { _, _, _, _ -> },
    onDeleteComment: (commentId: String, replyId: String?) -> Unit = { _, _ -> },
    onLikeComment: (commentId: String, replyId: String?) -> Unit = { _, _ -> },
    onDownloadComic: (List<Int>) -> Unit = {},
    onBuyComicDownloadAccess: (List<Int>) -> Unit = onDownloadComic,
    onOpenVip: () -> Unit = {},
    recommendations: List<AppRecommendationItem> = emptyList(),
    onRecommendationClick: (String) -> Unit = {},
    onMetadataSearch: (String) -> Unit = {},
    onOpenSource: () -> Unit = {},
    showSourceLoginPrompt: Boolean = false,
    onOpenSourceLogin: () -> Unit = {},
    onShare: () -> Unit = {},
    bottomContentPadding: Dp = 0.dp
) {
    var showChapterSheet by remember { mutableStateOf(false) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showTipDialog by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var pendingDownloadIndexes by remember { mutableStateOf<List<Int>?>(null) }
    var showAllMetadataTags by remember(detail?.dramaId) { mutableStateOf(false) }
    val detailListState = rememberSaveable(
        detail?.dramaId.orEmpty(),
        saver = LazyListState.Saver
    ) { LazyListState() }

    MiaoWuScreenBackground {
        Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("漫画详情") },
                navigationIcon = { AppPlainIconButton(icon = MiaoWuIcons.Back, contentDescription = "返回", onClick = onBack, iconSize = MiaoWuTopBarNavigationIconSize, tint = MaterialTheme.colorScheme.onSurface) },
                actions = {
                    AppPlainIconButton(icon = MiaoWuIcons.Share, contentDescription = "分享", onClick = onShare, iconSize = 20.dp, tint = MaterialTheme.colorScheme.onSurface)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = androidx.compose.ui.graphics.Color.Transparent
    ) { padding ->
        when {
            isLoading && (detail == null || seriesList.isEmpty()) -> ComicLoadingIndicator(
                modifier = Modifier.fillMaxSize().padding(padding)
            )
            !error.isNullOrBlank() && detail == null -> Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        if (showSourceLoginPrompt) "请先登录漫画源" else error,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (showSourceLoginPrompt) {
                        AppPrimaryButton(text = "去登录", onClick = onOpenSourceLogin)
                    }
                    AppPrimaryButton(text = "重新加载", onClick = onRetry)
                }
            }
            detail == null -> AppSearchEmptyState(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 24.dp),
                title = "暂无漫画详情",
                subtitle = "漫画详情暂时不可用，稍后再试试"
            )
            else -> {
                val title = detail.name.ifBlank { "漫画" }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    state = detailListState,
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp + bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        MiaoWuDetailHeader(
                            scene = MiaoWuVisualScene.Comic,
                            title = title,
                            subtitle = detail.stateFlag?.takeIf { it.isNotBlank() } ?: "跟随分镜进入奇想世界",
                            coverUrl = detail.displayCoverUrl,
                            metrics = listOf(
                                "${seriesList.size.coerceAtLeast(detail.dramaSeriesTotal)}话",
                                if (hasReadHistory) "继续观看" else "高清阅读",
                                "漫画"
                            ),
                            footer = "累计投币 ${social.tipCoinTotal} 喵币",
                            actions = {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MiaoWuDetailAction(
                                        iconRes = if (isFavorite) MiaoWuIcons.Favorite else MiaoWuIcons.FavoriteBorder,
                                        label = "收藏",
                                        selected = isFavorite,
                                        onClick = onToggleFavorite
                                    )
                                    MiaoWuDetailAction(
                                        iconRes = MiaoWuIcons.Paid,
                                        label = "投币",
                                        onClick = { showTipDialog = true }
                                    )
                                    MiaoWuDetailAction(
                                        iconRes = MiaoWuIcons.Comment,
                                        label = "评论",
                                        onClick = {
                                            showCommentsSheet = true
                                            onRefreshComments()
                                        }
                                    )
                                }
                            }
                        )
                    }

                    if (!detail.synopsis.isNullOrBlank()) {
                        item {
                            ExpandableDescriptionCard(
                                text = detail.synopsis,
                                collapsedMaxLines = 3,
                                collapsedHeight = null,
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        }
                    }

                    val sourceName = detail.dramaLabelNameList.orEmpty()
                        .firstOrNull { it == "Manwa" }
                    val sourceLabels = detail.dramaLabelNameList.orEmpty()
                        .filter { it.isNotBlank() && it != "漫画" && it != "喵呜漫画" && it != sourceName }
                        .distinct()
                    if (!detail.authorName.isNullOrBlank() ||
                        !detail.stateFlag.isNullOrBlank() ||
                        sourceLabels.isNotEmpty() ||
                        sourceName != null
                    ) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.extraLarge,
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 0.dp
                            ) {
                                Column(
                                    Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        "作品信息",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    detail.authorName?.takeIf { it.isNotBlank() }?.let {
                                        ComicMetadataRow(
                                            label = "作者",
                                            value = it,
                                            iconRes = MiaoWuIcons.Person,
                                            onClick = { onMetadataSearch("author:$it") }
                                        )
                                    }
                                    detail.stateFlag?.takeIf { it.isNotBlank() }?.let {
                                        ComicMetadataRow(
                                            label = "更新状态",
                                            value = it,
                                            onClick = { onMetadataSearch("status:$it") }
                                        )
                                    }
                                    if (sourceLabels.isNotEmpty() && showAllMetadataTags) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                iconRes = MiaoWuIcons.Comic,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp).padding(top = 6.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                "标签",
                                                modifier = Modifier.width(48.dp).padding(top = 6.dp),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    sourceLabels.forEach { label ->
                                                        Surface(
                                                            shape = MaterialTheme.shapes.large,
                                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                            modifier = Modifier.appSilentClickable { onMetadataSearch("tag:$label") }
                                                        ) {
                                                            Text(label, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
                                                        }
                                                    }
                                                }
                                                Icon(
                                                    iconRes = MiaoWuIcons.ExpandLess,
                                                    contentDescription = "收起全部标签",
                                                    modifier = Modifier.align(Alignment.End).size(24.dp).appSilentClickable { showAllMetadataTags = false },
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    if (sourceLabels.isNotEmpty() && !showAllMetadataTags) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                iconRes = MiaoWuIcons.Comic,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                "标签",
                                                modifier = Modifier.width(48.dp),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            LazyRow(
                                                modifier = Modifier.weight(1f),
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                items(
                                                    sourceLabels,
                                                    key = { it }
                                                ) { label ->
                                                    Surface(
                                                        shape = MaterialTheme.shapes.large,
                                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        modifier = Modifier.appSilentClickable {
                                                            onMetadataSearch("tag:$label")
                                                        }
                                                    ) {
                                                        Text(
                                                            label,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }
                                            }
                                            if (sourceLabels.size > 1) {
                                                Icon(
                                                    iconRes = if (showAllMetadataTags) MiaoWuIcons.ExpandLess else MiaoWuIcons.ExpandMore,
                                                    contentDescription = if (showAllMetadataTags) "收起全部标签" else "展开全部标签",
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .appSilentClickable { showAllMetadataTags = !showAllMetadataTags },
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    if (sourceName != null) {
                                        ComicMetadataRow(
                                            label = "来源",
                                            value = sourceName,
                                            iconRes = MiaoWuIcons.Website,
                                            onClick = onOpenSource
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 0.dp
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("阅读", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    if (seriesList.isNotEmpty()) {
                                        if (hasReadHistory) "已检测到阅读记录，可继续上次观看进度" else "共 ${seriesList.size} 话，选择话数开始阅读"
                                    } else "目录加载中或暂无目录",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    AppPrimaryButton(
                                        text = if (hasReadHistory) "继续阅读" else "开始阅读",
                                        onClick = onStartRead,
                                        enabled = seriesList.isNotEmpty(),
                                        icon = MiaoWuIcons.Play,
                                        modifier = Modifier.weight(1f)
                                    )
                                    AppSecondaryButton(
                                        text = "目录",
                                        onClick = { showChapterSheet = true },
                                        enabled = seriesList.isNotEmpty(),
                                        icon = MiaoWuIcons.MenuBook,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                AppSecondaryButton(
                                    text = when {
                                        totalDownloadTaskCount > 0 && downloadedPageCount >= totalDownloadTaskCount -> "已下载 $downloadedPageCount/$totalDownloadTaskCount 页"
                                        totalDownloadTaskCount > 0 -> "选择话数下载 · 已完成 $downloadedPageCount/$totalDownloadTaskCount 页"
                                        else -> "选择话数下载"
                                    },
                                    onClick = { showDownloadSheet = true },
                                    enabled = seriesList.isNotEmpty(),
                                    icon = MiaoWuIcons.Download,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    if (recommendations.isNotEmpty()) {
                        item {
                            AppRecommendationSection(
                                items = recommendations,
                                onItemClick = onRecommendationClick,
                                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                                portraitCovers = true
                            )
                        }
                    }
                }
            }
        }
    }
    }

    DownloadSelectionBottomSheet(
        visible = showDownloadSheet,
        title = "选择漫画话数下载",
        items = seriesList.mapIndexed { index, series -> series.name.ifBlank { "第 ${index + 1} 话" } },
        itemSuffix = "话",
        downloadedIndexes = downloadedChapterIndexes,
        downloadingIndexes = downloadingChapterIndexes,
        emptyText = "暂无可下载话数",
        onDismiss = { showDownloadSheet = false },
        onConfirm = { selected ->
            if (isVip) onDownloadComic(selected) else pendingDownloadIndexes = selected
        }
    )

    pendingDownloadIndexes?.let { selected ->
        ComicDownloadAccessDialog(
            selectedCount = selected.size,
            coinBalance = coinBalance,
            onDismiss = { pendingDownloadIndexes = null },
            onOpenVip = { pendingDownloadIndexes = null; onOpenVip() },
            onUseCoin = {
                pendingDownloadIndexes = null
                onBuyComicDownloadAccess(selected)
            }
        )
    }

    DirectoryBottomSheet(
        visible = showChapterSheet,
        title = "目录",
        items = seriesList.mapIndexed { index, series -> series.name.ifBlank { "第 ${index + 1} 话" } },
        currentIndex = if (hasReadHistory) currentIndex.coerceIn(0, (seriesList.size - 1).coerceAtLeast(0)) else -1,
        itemSuffix = "话",
        currentText = "当前阅读",
        downloadedIndexes = downloadedChapterIndexes,
        downloadingIndexes = downloadingChapterIndexes,
        emptyText = "暂无章节",
        onDismiss = { showChapterSheet = false },
        onSelect = { index ->
            showChapterSheet = false
            onSelectChapter(index)
        }
    )

    CommentBottomSheet(
        visible = showCommentsSheet,
        title = "漫画评论",
        comments = comments,
        isLoading = commentsLoading,
        total = commentTotal,
        focusCommentId = focusCommentId,
        focusReplyId = focusReplyId,
        onFocusConsumed = onCommentFocusConsumed,
        onDismiss = { showCommentsSheet = false },
        onRefresh = onRefreshComments,
        onSubmit = onSubmitComment,
        onReply = onAddCommentReply,
        onDelete = onDeleteComment,
        onLike = onLikeComment
    )
    if (showTipDialog) {
        TipCoinDialog(
            title = detail?.name?.takeIf { it.isNotBlank() } ?: "漫画",
            coinBalance = coinBalance,
            onDismiss = { showTipDialog = false },
            onTip = { amount ->
                showTipDialog = false
                onTipComic(amount)
            }
        )
    }
}

@Composable
private fun ComicMetadataRow(
    label: String,
    value: String,
    iconRes: Int = MiaoWuIcons.Detail,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (onClick != null) Modifier.appSilentClickable(onClick = onClick) else Modifier)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            iconRes = iconRes,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            label,
            modifier = Modifier.width(48.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (onClick != null) {
            Icon(
                iconRes = MiaoWuIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun ComicDownloadAccessDialog(
    selectedCount: Int,
    coinBalance: Int,
    onDismiss: () -> Unit,
    onOpenVip: () -> Unit,
    onUseCoin: () -> Unit
) {
    val cost = selectedCount.coerceAtLeast(1)
    AppAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("下载权限") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("本次 $selectedCount 话 · 需要 $cost 喵币")
                Text("余额：$coinBalance 喵币", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
