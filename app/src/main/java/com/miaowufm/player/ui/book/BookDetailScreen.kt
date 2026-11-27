package com.miaowufm.player.ui.book

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import com.miaowufm.player.ui.common.appSilentClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.miaowufm.player.data.model.BookIndex
import com.miaowufm.player.data.model.BookItem
import com.miaowufm.player.data.model.BookSocialState
import com.miaowufm.player.data.model.DramaComment
import com.miaowufm.player.ui.common.DirectoryBottomSheet
import com.miaowufm.player.ui.common.DownloadSelectionBottomSheet
import com.miaowufm.player.ui.common.ExpandableDescriptionCard
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppSecondaryButton
import com.miaowufm.player.ui.common.AppAlertDialog
import com.miaowufm.player.ui.common.AppDialogThreeActionColumn
import com.miaowufm.player.ui.common.AppDialogButtonRow
import com.miaowufm.player.ui.common.TipCoinDialog
import com.miaowufm.player.ui.common.CommentBottomSheet
import com.miaowufm.player.ui.common.AppLoadingPage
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(
    book: BookItem?,
    bookTitle: String,
    indexes: List<BookIndex>,
    currentIdx: Int,
    isLoading: Boolean,
    error: String?,
    isCloudLoggedIn: Boolean,
    isVip: Boolean,
    isFavorite: Boolean,
    hasReadHistory: Boolean = false,
    bookSocial: BookSocialState,
    coinBalance: Int,
    downloadedChapterCount: Int = 0,
    totalDownloadTaskCount: Int = 0,
    downloadedChapterIndexes: Set<Int> = emptySet(),
    downloadingChapterIndexes: Set<Int> = emptySet(),
    comments: List<DramaComment> = emptyList(),
    commentsLoading: Boolean = false,
    commentTotal: Long = 0,
    focusCommentId: String? = null,
    focusReplyId: String? = null,
    onCommentFocusConsumed: () -> Unit = {},
    onBack: () -> Unit,
    onStartReading: () -> Unit,
    onSelectChapter: (Int) -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: () -> Unit,
    onLikeBook: () -> Unit,
    onTipBook: (Int) -> Unit,
    onOpenComments: () -> Unit = {},
    onRefreshComments: () -> Unit = {},
    onSubmitComment: (String, List<com.miaowufm.player.ui.CommunityUploadInput>) -> Unit = { _, _ -> },
    onAddCommentReply: (commentId: String, replyId: String?, content: String, uploads: List<com.miaowufm.player.ui.CommunityUploadInput>) -> Unit = { _, _, _, _ -> },
    onDeleteComment: (commentId: String, replyId: String?) -> Unit = { _, _ -> },
    onLikeComment: (commentId: String, replyId: String?) -> Unit = { _, _ -> },
    onDownloadBook: (List<Int>) -> Unit = {},
    onBuyBookDownloadAccess: (List<Int>) -> Unit = onDownloadBook,
    onOpenVip: () -> Unit = {},
    recommendations: List<AppRecommendationItem> = emptyList(),
    onRecommendationClick: (String) -> Unit = {},
    onShare: () -> Unit = {},
    bottomContentPadding: androidx.compose.ui.unit.Dp = 0.dp
) {
    val detailListState = rememberSaveable(
        book?.bookId.orEmpty(),
        saver = LazyListState.Saver
    ) { LazyListState() }
    var showTipDialog by remember { mutableStateOf(false) }
    var showChapterDialog by remember { mutableStateOf(false) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var pendingDownloadIndexes by remember { mutableStateOf<List<Int>?>(null) }
    MiaoWuScreenBackground {
        Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("小说详情") },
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
            isLoading -> {
                AppLoadingPage(
                    modifier = Modifier.fillMaxSize().padding(padding)
                )
            }
            !error.isNullOrBlank() && book == null -> {
                Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(error, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AppPrimaryButton(text = "重新加载", onClick = onRetry)
                    }
                }
            }
            else -> {
                val title = book?.bookName?.takeIf { it.isNotBlank() } ?: bookTitle.ifBlank { "小说" }
                val desc = book?.bookDesc.orEmpty()
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    state = detailListState,
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp + bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        MiaoWuDetailHeader(
                            scene = MiaoWuVisualScene.Book,
                            title = title,
                            subtitle = book?.authorName?.takeIf { it.isNotBlank() } ?: "在文字里遇见新的世界",
                            coverUrl = book?.displayCoverUrl,
                            metrics = buildList {
                                if ((book?.indexTotal ?: indexes.size) > 0) add("${book?.indexTotal ?: indexes.size}章")
                                if ((book?.wordCount ?: 0L) > 0L) add("${(book?.wordCount ?: 0L) / 10000}万字")
                                add(if (hasReadHistory) "继续阅读" else "沉浸阅读")
                            },
                            footer = "累计投币 ${bookSocial.tipCoinTotal} 喵币",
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

                    item {
                        ExpandableDescriptionCard(
                            text = desc,
                            collapsedMaxLines = 4,
                            collapsedHeight = 92.dp,
                            containerColor = MaterialTheme.colorScheme.surface
                        )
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
                                    if (indexes.isNotEmpty()) {
                                        if (hasReadHistory) {
                                            "已检测到阅读记录，可继续上次阅读进度 · 第${currentIdx + 1}/${indexes.size}章 · ${indexes.getOrNull(currentIdx)?.displayTitle.orEmpty()}"
                                        } else {
                                            "共 ${indexes.size} 章，选择章节开始阅读"
                                        }
                                    } else "目录加载中或暂无目录",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    AppPrimaryButton(
                                        text = if (hasReadHistory) "继续阅读" else "开始阅读",
                                        onClick = onStartReading,
                                        modifier = Modifier.weight(1f),
                                        enabled = !isLoading && indexes.isNotEmpty(),
                                        icon = MiaoWuIcons.Play
                                    )
                                    AppSecondaryButton(
                                        text = "目录",
                                        onClick = { showChapterDialog = true },
                                        modifier = Modifier.weight(1f),
                                        enabled = indexes.isNotEmpty(),
                                        icon = MiaoWuIcons.MenuBook
                                    )
                                }
                                AppSecondaryButton(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { showDownloadDialog = true },
                                    enabled = indexes.isNotEmpty(),
                                    icon = MiaoWuIcons.Download,
                                    text = when {
                                        totalDownloadTaskCount > 0 && downloadedChapterCount >= totalDownloadTaskCount -> "已下载 $downloadedChapterCount/${totalDownloadTaskCount}章"
                                        totalDownloadTaskCount > 0 -> "选择章节下载 · 已完成 $downloadedChapterCount/${totalDownloadTaskCount}章"
                                        else -> "选择章节下载"
                                    }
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
        visible = showDownloadDialog,
        title = "选择小说章节下载",
        items = indexes.mapIndexed { idx, item -> item.displayTitle.ifBlank { "第${idx + 1}章" } },
        itemSuffix = "章",
        downloadedIndexes = downloadedChapterIndexes,
        downloadingIndexes = downloadingChapterIndexes,
        emptyText = "暂无可下载章节",
        onDismiss = { showDownloadDialog = false },
        onConfirm = { selected ->
            if (isVip) {
                onDownloadBook(selected)
            } else {
                pendingDownloadIndexes = selected
            }
        }
    )

    pendingDownloadIndexes?.let { selected ->
        BookDownloadAccessDialog(
            selectedCount = selected.size,
            coinBalance = coinBalance,
            onDismiss = { pendingDownloadIndexes = null },
            onOpenVip = { pendingDownloadIndexes = null; onOpenVip() },
            onUseCoin = {
                pendingDownloadIndexes = null
                onBuyBookDownloadAccess(selected)
            }
        )
    }

    DirectoryBottomSheet(
        visible = showChapterDialog,
        title = "目录",
        items = indexes.mapIndexed { idx, item -> item.displayTitle.ifBlank { "第${idx + 1}章" } },
        currentIndex = currentIdx,
        itemSuffix = "章",
        currentText = "当前阅读",
        downloadedIndexes = downloadedChapterIndexes,
        downloadingIndexes = downloadingChapterIndexes,
        emptyText = "暂无目录",
        onDismiss = { showChapterDialog = false },
        onSelect = { idx -> showChapterDialog = false; onSelectChapter(idx) }
    )

    CommentBottomSheet(
        visible = showCommentsSheet,
        title = "小说评论",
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
            title = book?.bookName?.takeIf { it.isNotBlank() } ?: bookTitle.ifBlank { "小说" },
            coinBalance = coinBalance,
            onDismiss = { showTipDialog = false },
            onTip = { amount -> showTipDialog = false; onTipBook(amount) }
        )
    }
}


@Composable
private fun BookDownloadAccessDialog(
    selectedCount: Int,
    coinBalance: Int,
    onDismiss: () -> Unit,
    onOpenVip: () -> Unit,
    onUseCoin: () -> Unit
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("下载权限") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("本书下载需要 1 喵币")
                Text("余额：${coinBalance} 喵币", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            AppDialogThreeActionColumn(
                primaryText = "使用1喵币下载",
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
private fun BookTipDialog(coinBalance: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var amount by remember { mutableIntStateOf(1) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("选择投币数量") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("当前喵币：$coinBalance", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = amount.toFloat(),
                    onValueChange = { amount = it.toInt().coerceIn(1, 20) },
                    valueRange = 1f..20f,
                    steps = 18
                )
                Text("投币数量：${amount}枚", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            AppDialogButtonRow(
                confirmText = "投 ${amount} 喵币",
                onConfirm = { onConfirm(amount) },
                dismissText = "取消",
                onDismiss = onDismiss
            )
        },
        dismissButton = {}
    )
}
