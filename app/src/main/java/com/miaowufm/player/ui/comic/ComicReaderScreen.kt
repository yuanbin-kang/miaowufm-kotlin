package com.miaowufm.player.ui.comic

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.miaowufm.player.ui.common.XiaomiaoIllustration
import com.miaowufm.player.ui.common.appSilentClickable
import com.miaowufm.player.ui.common.MiaoWuMotion
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import coil.imageLoader
import coil.compose.SubcomposeAsyncImage
import coil.request.Disposable
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.miaowufm.player.R
import com.miaowufm.player.data.model.DramaSeries
import com.miaowufm.player.data.model.DramaSeriesDetail
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppTextButton
import com.miaowufm.player.ui.common.DirectoryBottomSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.sqrt
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuTopBarNavigationIconSize
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.AppPlainIconButton
import com.miaowufm.player.ui.common.AppSwitch
import com.miaowufm.player.ui.reader.ReaderVolumeKeyPageTurnDispatcher
import com.miaowufm.player.ui.reader.WindowCutoutCompatApi28
import com.miaowufm.player.ui.reader.ReaderVolumePageTurnDirection

private const val LAST_PAGE_REQUEST = Int.MAX_VALUE
private const val COMIC_SCROLL_WINDOW_RADIUS = 2
private const val READER_PREF = "miaowu_book_reader_settings"

private data class ComicReaderSettings(
    val volumeKeyPageTurn: Boolean = true,
    val imageZoom: Boolean = true
)

private sealed class ComicReaderItem {
    abstract val chapterIndex: Int
    abstract val stableKey: String
}

private data class ComicPageItem(
    override val chapterIndex: Int,
    val chapterName: String,
    val order: Int,
    val originalIndex: Int,
    val url: String?,
    val pageIndex: Int,
    val pageTotal: Int,
    val isPlaceholder: Boolean = false
) : ComicReaderItem() {
    override val stableKey: String = if (isPlaceholder) {
        "comic-placeholder-$chapterIndex"
    } else {
        "comic-page-$chapterIndex-$originalIndex-$order-${url.orEmpty().hashCode()}"
    }
}

private data class ComicBoundaryItem(
    override val chapterIndex: Int,
    val chapterName: String,
    val direction: ChapterBoundaryDirection,
    val isLoaded: Boolean
) : ComicReaderItem() {
    override val stableKey: String = "comic-boundary-${direction.name}-$chapterIndex"
}

private enum class ChapterBoundaryDirection { PREVIOUS, NEXT }

private data class ComicViewportSnapshot(
    val anchorRealChapterIndex: Int?,
    val anchorRealPageIndex: Int,
    val anchorRealStableKey: String,
    val anchorRealScrollOffset: Int,
    val activeRealChapterIndex: Int?,
    val activeRealPageIndex: Int,
    val activeRealStableKey: String,
    val activeRealScrollOffset: Int,
    val firstVisibleListIndex: Int,
    val lastVisibleListIndex: Int,
    val firstVisibleChapterIndex: Int?,
    val firstVisibleIsPlaceholder: Boolean
)

@Composable
fun ComicReaderScreen(
    title: String,
    seriesList: List<DramaSeries>,
    currentIndex: Int,
    seriesDetail: DramaSeriesDetail?,
    adjacentSeriesDetails: Map<Int, DramaSeriesDetail> = emptyMap(),
    initialPageIndex: Int = 0,
    downloadedChapterIndexes: Set<Int> = emptySet(),
    downloadingChapterIndexes: Set<Int> = emptySet(),
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSelectChapter: (Int, Int) -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onOpenDetail: () -> Unit,
    onRetry: () -> Unit,
    onEnsureChapterLoaded: (Int) -> Unit = {},
    onSyncProgress: (chapterIndex: Int, pageIndex: Int, pageTotal: Int) -> Unit = { _, _, _ -> }
) {
    var showControls by remember { androidx.compose.runtime.mutableStateOf(false) }
    var showChapterSheet by remember { androidx.compose.runtime.mutableStateOf(false) }
    var showSettings by remember { androidx.compose.runtime.mutableStateOf(false) }
    var activeChapterIndex by remember { mutableIntStateOf(currentIndex.coerceIn(0, (seriesList.size - 1).coerceAtLeast(0))) }
    var hasAnchoredCurrentChapter by remember { androidx.compose.runtime.mutableStateOf(false) }
    var pendingPlaceholderAnchorChapter by remember { mutableIntStateOf(-1) }
    var pendingPlaceholderAnchorToEnd by remember { androidx.compose.runtime.mutableStateOf(false) }
    var lastSyncedProgressKey by remember { androidx.compose.runtime.mutableStateOf("") }
    val listState = rememberLazyListState()
    val readerItems = remember(currentIndex, seriesDetail, adjacentSeriesDetails, seriesList) {
        buildComicReaderItems(
            currentIndex = currentIndex,
            currentDetail = seriesDetail,
            adjacentDetails = adjacentSeriesDetails,
            seriesList = seriesList
        )
    }
    // 预加载顺序不能简单从整个目录第一张图开始。
    // 否则点击第 N 话时，后台仍在预热第 1 话图片，目标章节会显得很慢。
    val chapterTitle = seriesList.getOrNull(activeChapterIndex)?.name?.takeIf { it.isNotBlank() }
        ?: seriesDetail?.name?.takeIf { it.isNotBlank() }
        ?: title.ifBlank { "漫画" }
    val readerBackground = Color.Black
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val comicImageLoader = remember(context) { context.imageLoader }
    val comicImagePrefetches = remember(currentIndex) { mutableMapOf<String, Disposable>() }
    var settings by remember { androidx.compose.runtime.mutableStateOf(loadComicReaderSettings(context)) }
    val configuration = LocalConfiguration.current
    val placeholderHeight = (configuration.screenHeightDp * 0.82f).dp.coerceAtLeast(520.dp)

    fun prefetchComicPages(startListIndex: Int, count: Int = 6) {
        readerItems.asSequence()
            .drop(startListIndex.coerceAtLeast(0))
            .filterIsInstance<ComicPageItem>()
            .filterNot { it.isPlaceholder }
            .mapNotNull { it.url?.trim()?.takeIf(String::isNotBlank) }
            .distinct()
            .take(count)
            .forEach { url ->
                val cacheKey = stableComicImageCacheKey(url)
                if (!comicImagePrefetches.containsKey(cacheKey)) {
                    comicImagePrefetches[cacheKey] = comicImageLoader.enqueue(buildComicImageRequest(context, url))
                }
            }
    }

    DisposableEffect(comicImageLoader, currentIndex) {
        onDispose {
            comicImagePrefetches.values.forEach(Disposable::dispose)
            comicImagePrefetches.clear()
        }
    }

    LaunchedEffect(readerItems, currentIndex, initialPageIndex) {
        if (readerItems.isEmpty()) return@LaunchedEffect
        val target = resolveInitialComicListIndex(readerItems, currentIndex, initialPageIndex)
        // 当前页也加入独立预取任务：即使快速滚动导致可见项离开组合树，请求仍会完成并落入磁盘缓存。
        prefetchComicPages(target, count = 6)
    }

    LaunchedEffect(readerItems, listState, comicImageLoader) {
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            val first = visible.firstOrNull()?.index ?: listState.firstVisibleItemIndex
            val last = visible.lastOrNull()?.index ?: first
            first to last
        }
            .distinctUntilChanged()
            .collect { (firstVisibleIndex, lastVisibleIndex) ->
                // 保住上一页、全部可见页和后续 5 页，返回查看时直接命中内存/磁盘缓存。
                prefetchComicPages(
                    startListIndex = (firstVisibleIndex - 1).coerceAtLeast(0),
                    count = (lastVisibleIndex - firstVisibleIndex + 7).coerceAtLeast(7)
                )
            }
    }
    LaunchedEffect(currentIndex, seriesList.size) {
        activeChapterIndex = currentIndex.coerceIn(0, (seriesList.size - 1).coerceAtLeast(0))
    }

    LaunchedEffect(currentIndex, seriesDetail?.dramaSeriesId, initialPageIndex) {
        hasAnchoredCurrentChapter = false
        if (readerItems.isEmpty()) {
            hasAnchoredCurrentChapter = true
            return@LaunchedEffect
        }

        val currentPageItems = readerItems.filterIsInstance<ComicPageItem>()
            .filter { it.chapterIndex == currentIndex }
        val hasRealCurrentPages = currentPageItems.any { !it.isPlaceholder && !it.url.isNullOrBlank() }

        if (!hasRealCurrentPages) {
            // 当前章节还没有真实图片时立即请求当前章节，而不是等待滚动监听触发。
            onEnsureChapterLoaded(currentIndex)
            if (initialPageIndex == LAST_PAGE_REQUEST) return@LaunchedEffect
        }

        val target = resolveInitialComicListIndex(
            readerItems = readerItems,
            currentIndex = currentIndex,
            initialPageIndex = initialPageIndex
        )
        val shouldSettleLastPageAnchor = initialPageIndex == LAST_PAGE_REQUEST
        if (shouldSettleLastPageAnchor) {
            listState.scrollToItemSettled(target)
        } else {
            listState.scrollToItem(target, 0)
        }
        activeChapterIndex = currentIndex.coerceIn(0, (seriesList.size - 1).coerceAtLeast(0))
        hasAnchoredCurrentChapter = true
    }

    LaunchedEffect(readerItems, pendingPlaceholderAnchorChapter, pendingPlaceholderAnchorToEnd) {
        val targetChapter = pendingPlaceholderAnchorChapter
        if (targetChapter >= 0) {
            val pageIndexes = readerItems.mapIndexedNotNull { index, item ->
                val page = item as? ComicPageItem ?: return@mapIndexedNotNull null
                if (page.chapterIndex == targetChapter && !page.isPlaceholder && !page.url.isNullOrBlank()) index else null
            }
            if (pageIndexes.isNotEmpty()) {
                val target = if (pendingPlaceholderAnchorToEnd) pageIndexes.last() else pageIndexes.first()
                listState.scrollToItemSettled(target)
                pendingPlaceholderAnchorChapter = -1
                pendingPlaceholderAnchorToEnd = false
            }
        }
    }

    LaunchedEffect(readerItems, listState, hasAnchoredCurrentChapter, seriesList.size) {
        if (readerItems.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            val visible = layout.visibleItemsInfo
            val firstVisibleIndex = visible.firstOrNull()?.index ?: listState.firstVisibleItemIndex
            val lastVisibleIndex = visible.lastOrNull()?.index ?: firstVisibleIndex
            val firstVisibleItem = readerItems.getOrNull(firstVisibleIndex) as? ComicPageItem
            val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            val activeInfo = visible
                .filter { info ->
                    val item = readerItems.getOrNull(info.index) as? ComicPageItem
                    item != null && !item.isPlaceholder && !item.url.isNullOrBlank()
                }
                .minByOrNull { info -> kotlin.math.abs((info.offset + info.size / 2) - viewportCenter) }
            val activeItem = activeInfo?.let { readerItems.getOrNull(it.index) as? ComicPageItem }
            ComicViewportSnapshot(
                anchorRealChapterIndex = activeItem?.chapterIndex,
                anchorRealPageIndex = activeItem?.pageIndex ?: 0,
                anchorRealStableKey = activeItem?.stableKey.orEmpty(),
                anchorRealScrollOffset = activeInfo?.let { (-it.offset).coerceAtLeast(0) } ?: 0,
                activeRealChapterIndex = activeItem?.chapterIndex,
                activeRealPageIndex = activeItem?.pageIndex ?: 0,
                activeRealStableKey = activeItem?.stableKey.orEmpty(),
                activeRealScrollOffset = activeInfo?.let { (-it.offset).coerceAtLeast(0) } ?: 0,
                firstVisibleListIndex = firstVisibleIndex,
                lastVisibleListIndex = lastVisibleIndex,
                firstVisibleChapterIndex = firstVisibleItem?.chapterIndex,
                firstVisibleIsPlaceholder = firstVisibleItem?.isPlaceholder == true
            )
        }
            .distinctUntilChanged()
            .collect { snapshot ->
                if (!hasAnchoredCurrentChapter) return@collect

                val firstIndex = readerItems.getOrNull(snapshot.firstVisibleListIndex)?.chapterIndex ?: activeChapterIndex
                val lastIndex = readerItems.getOrNull(snapshot.lastVisibleListIndex)?.chapterIndex ?: firstIndex
                for (index in (firstIndex - 2)..(lastIndex + 2)) {
                    if (index in seriesList.indices) onEnsureChapterLoaded(index)
                }

                val firstVisibleChapter = snapshot.firstVisibleChapterIndex
                if (snapshot.firstVisibleIsPlaceholder && firstVisibleChapter != null && firstVisibleChapter in seriesList.indices) {
                    onEnsureChapterLoaded(firstVisibleChapter)
                    // 占位章节加载完成后只有“邻近章节”才允许自动回锚。
                    // 如果目标章节在最后几话，初始布局还没完成时 firstVisible 可能短暂落在 0/1 等开头章节，
                    // 不能把这个开头占位当成用户正在阅读的位置，否则开最后几话会被拉回最前几话。
                    if (kotlin.math.abs(firstVisibleChapter - activeChapterIndex) <= COMIC_SCROLL_WINDOW_RADIUS) {
                        pendingPlaceholderAnchorChapter = firstVisibleChapter
                        pendingPlaceholderAnchorToEnd = firstVisibleChapter < activeChapterIndex
                    }
                    return@collect
                }

                val visibleChapter = snapshot.activeRealChapterIndex ?: return@collect
                if (visibleChapter !in seriesList.indices) return@collect
                if (visibleChapter != activeChapterIndex) {
                    activeChapterIndex = visibleChapter
                }
                val progressKey = "$visibleChapter:${snapshot.activeRealPageIndex}"
                if (progressKey != lastSyncedProgressKey) {
                    lastSyncedProgressKey = progressKey
                    val total = readerItems.filterIsInstance<ComicPageItem>()
                        .count { it.chapterIndex == visibleChapter && !it.isPlaceholder && !it.url.isNullOrBlank() }
                        .coerceAtLeast(1)
                    onSyncProgress(visibleChapter, snapshot.activeRealPageIndex.coerceIn(0, total - 1), total)
                }
            }
    }

    HideComicSystemBars(readerBackground)

    BackHandler(enabled = true) {
        when {
            showChapterSheet -> showChapterSheet = false
            showSettings -> showSettings = false
            showControls -> showControls = false
            else -> onBack()
        }
    }

    fun goPrevComicPage(): Boolean {
        val visible = listState.layoutInfo.visibleItemsInfo
        val firstVisible = visible.firstOrNull()
        val canScrollBackward = listState.firstVisibleItemIndex > 0 ||
            listState.firstVisibleItemScrollOffset > 0 ||
            (firstVisible?.offset ?: 0) < listState.layoutInfo.viewportStartOffset - 8
        if (canScrollBackward) {
            val distance = (listState.layoutInfo.viewportSize.height * 0.86f).coerceAtLeast(1f)
            scope.launch { listState.animateScrollBy(-distance) }
        } else if (activeChapterIndex > 0) {
            onSelectChapter(activeChapterIndex - 1, LAST_PAGE_REQUEST)
        }
        return true
    }

    fun goNextComicPage(): Boolean {
        val visible = listState.layoutInfo.visibleItemsInfo
        val lastVisible = visible.lastOrNull()
        val canScrollForward = (lastVisible?.index ?: listState.firstVisibleItemIndex) < readerItems.lastIndex ||
            ((lastVisible?.offset ?: 0) + (lastVisible?.size ?: 0)) > listState.layoutInfo.viewportEndOffset + 8
        if (canScrollForward) {
            val distance = (listState.layoutInfo.viewportSize.height * 0.86f).coerceAtLeast(1f)
            scope.launch { listState.animateScrollBy(distance) }
        } else if (activeChapterIndex < seriesList.lastIndex) {
            onSelectChapter(activeChapterIndex + 1, 0)
        }
        return true
    }

    val volumePageTurnHandler by rememberUpdatedState(newValue = { direction: ReaderVolumePageTurnDirection ->
        when (direction) {
            ReaderVolumePageTurnDirection.PREVIOUS -> goPrevComicPage()
            ReaderVolumePageTurnDirection.NEXT -> goNextComicPage()
        }
    })

    DisposableEffect(settings.volumeKeyPageTurn) {
        val token = Any()
        if (settings.volumeKeyPageTurn) {
            ReaderVolumeKeyPageTurnDispatcher.register(token) { direction -> volumePageTurnHandler(direction) }
        }
        onDispose { ReaderVolumeKeyPageTurnDispatcher.unregister(token) }
    }

    val openMenuModifier = if (!showControls && !showChapterSheet && !showSettings) {
        Modifier
            .semantics {
                contentDescription = "显示阅读菜单"
                onClick {
                    showControls = true
                    true
                }
            }
            .readerCleanTapDetector { showControls = true }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(readerBackground)
            .then(openMenuModifier)
    ) {
        when {
            isLoading -> ComicLoadingIndicator(
                modifier = Modifier.fillMaxSize(),
                size = 34.dp,
                color = Color.White.copy(alpha = 0.82f)
            )

            !error.isNullOrBlank() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(error, color = Color.White.copy(alpha = 0.86f))
                    AppPrimaryButton(text = "重新加载", onClick = onRetry)
                }
            }

            readerItems.isEmpty() -> ComicReaderEmptyState(
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)
            )

            else -> LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(readerBackground),
                contentPadding = PaddingValues(0.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                itemsIndexed(
                    items = readerItems,
                    key = { _, item -> item.stableKey },
                    contentType = { _, item ->
                        when (item) {
                            is ComicPageItem -> if (item.isPlaceholder) "comic-current-placeholder" else "comic-page"
                            is ComicBoundaryItem -> "comic-boundary"
                        }
                    }
                ) { _, item ->
                    when (item) {
                        is ComicPageItem -> ComicReaderImagePage(
                            url = item.url.orEmpty(),
                            chapterName = item.chapterName,
                            page = item.pageIndex + 1,
                            total = item.pageTotal,
                            height = placeholderHeight,
                            background = readerBackground,
                            context = context,
                            isPlaceholder = item.isPlaceholder,
                            imageZoomEnabled = settings.imageZoom
                        )
                        is ComicBoundaryItem -> ComicChapterBoundaryPage(
                            boundary = item,
                            height = placeholderHeight,
                            background = readerBackground
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showControls,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(10f),
            enter = fadeIn(animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard)),
            exit = fadeOut(animationSpec = tween(160, easing = MiaoWuMotion.EmphasizedAccelerate))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.16f))
                    .readerCleanTapDetector {
                        showControls = false
                        showChapterSheet = false
                        showSettings = false
                    }
            )
        }

        AnimatedVisibility(
            visible = showControls,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(20f),
            enter = slideInVertically(animationSpec = tween(MiaoWuMotion.ContentMillis, easing = MiaoWuMotion.EmphasizedDecelerate)) { -it } + fadeIn(animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard)),
            exit = slideOutVertically(animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.EmphasizedAccelerate)) { -it } + fadeOut(animationSpec = tween(160, easing = MiaoWuMotion.EmphasizedAccelerate))
        ) {
            ComicTopMenu(
                title = chapterTitle,
                onBack = onBack,
                onOpenDirectory = { showChapterSheet = true },
                onOpenDetail = onOpenDetail
            )
        }

        AnimatedVisibility(
            visible = showControls,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(20f),
            enter = slideInVertically(animationSpec = tween(MiaoWuMotion.ContentMillis, easing = MiaoWuMotion.EmphasizedDecelerate)) { it } + fadeIn(animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard)),
            exit = slideOutVertically(animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.EmphasizedAccelerate)) { it } + fadeOut(animationSpec = tween(160, easing = MiaoWuMotion.EmphasizedAccelerate))
        ) {
            ComicBottomMenu(
                current = activeChapterIndex + 1,
                total = seriesList.size,
                canPrev = activeChapterIndex > 0,
                canNext = activeChapterIndex < seriesList.lastIndex,
                showSettings = showSettings,
                settings = settings,
                onPrev = {
                    val target = activeChapterIndex - 1
                    if (target in seriesList.indices) onSelectChapter(target, LAST_PAGE_REQUEST) else onPrevChapter()
                },
                onNext = {
                    val target = activeChapterIndex + 1
                    if (target in seriesList.indices) onSelectChapter(target, 0) else onNextChapter()
                },
                onOpenDirectory = { showChapterSheet = true },
                onToggleSettings = { showSettings = !showSettings },
                onOpenDetail = onOpenDetail,
                onSettingsChange = { next -> settings = next; saveComicReaderSettings(context, next) }
            )
        }

        DirectoryBottomSheet(
            visible = showChapterSheet,
            title = "目录",
            items = seriesList.mapIndexed { index, series -> series.name.ifBlank { "第 ${index + 1} 话" } },
            currentIndex = activeChapterIndex,
            itemSuffix = "话",
            currentText = "当前阅读",
            downloadedIndexes = downloadedChapterIndexes,
            downloadingIndexes = downloadingChapterIndexes,
            emptyText = "暂无章节",
            onDismiss = { showChapterSheet = false },
            onSelect = { index ->
                showChapterSheet = false
                showControls = false
                onSelectChapter(index, 0)
            }
        )
    }
}

@Composable
private fun ComicReaderEmptyState(
    modifier: Modifier = Modifier
) {
    val illustrationRes = R.drawable.xiaomiao_search_empty


    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            XiaomiaoIllustration(illustrationRes)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "暂无漫画页面",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.84f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "当前章节暂时没有可显示的图片",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.58f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ComicReaderImagePage(
    url: String,
    chapterName: String,
    page: Int,
    total: Int,
    height: androidx.compose.ui.unit.Dp,
    background: Color,
    context: Context,
    isPlaceholder: Boolean,
    imageZoomEnabled: Boolean
) {
    if (isPlaceholder || url.isBlank()) {
        ComicLazyPagePlaceholder(
            page = page,
            total = total,
            height = height,
            background = background,
            chapterName = chapterName
        )
        return
    }

    var retryToken by remember(url) { mutableIntStateOf(0) }
    val imageRequest = remember(context, url, retryToken) { buildComicImageRequest(context, url) }
    var scale by remember(url) { androidx.compose.runtime.mutableFloatStateOf(1f) }
    var translation by remember(url) { androidx.compose.runtime.mutableStateOf(Offset.Zero) }
    var imageSize by remember(url) { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

    fun resetZoom() {
        scale = 1f
        translation = Offset.Zero
    }
    LaunchedEffect(imageZoomEnabled) {
        if (!imageZoomEnabled) resetZoom()
    }

    val zoomModifier = if (imageZoomEnabled) {
        Modifier.pointerInput(url) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                    var previousCentroid: Offset? = null
                    var previousDistance = 0f
                    var zooming = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size >= 2 || zooming) {
                            val centroid = Offset(
                                pressed.map { it.position.x }.average().toFloat(),
                                pressed.map { it.position.y }.average().toFloat()
                            )
                            val distance: Float = if (pressed.size >= 2) {
                                kotlin.math.sqrt(
                                    pressed.map { change ->
                                        val dx = change.position.x - centroid.x
                                        val dy = change.position.y - centroid.y
                                        dx * dx + dy * dy
                                    }.average()
                                ).toFloat()
                            } else {
                                previousDistance.coerceAtLeast(1f)
                            }
                            val previous = previousCentroid
                            if (previous == null || (pressed.size >= 2 && previousDistance <= 0f)) {
                                previousCentroid = centroid
                                previousDistance = distance
                                zooming = true
                            } else {
                                val zoom = if (pressed.size >= 2) {
                                    (distance / previousDistance.coerceAtLeast(1f)).coerceIn(0.8f, 1.25f)
                                } else {
                                    1f
                                }
                                val pan = centroid - previous
                                val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                val scaleChange = nextScale / scale
                                val viewportCenter = Offset(
                                    imageSize.width / 2f,
                                    imageSize.height / 2f
                                )
                                val nextTranslation = if (nextScale > 1f) {
                                    (translation + pan) * scaleChange +
                                        (centroid - viewportCenter) * (1f - scaleChange)
                                } else {
                                    Offset.Zero
                                }
                                val maxX = imageSize.width * (nextScale - 1f) / 2f
                                val maxY = imageSize.height * (nextScale - 1f) / 2f
                                scale = nextScale
                                translation = Offset(
                                    nextTranslation.x.coerceIn(-maxX, maxX),
                                    nextTranslation.y.coerceIn(-maxY, maxY)
                                )
                                previousCentroid = centroid
                                previousDistance = distance
                                event.changes.forEach { it.consume() }
                            }
                        } else if (pressed.size == 1 && scale > 1f) {
                            // 缩放完成后，单指只平移当前图片；纵向仍交给外层阅读列表滚动。
                            val change = pressed.first()
                            val delta = change.position - change.previousPosition
                            val maxX = imageSize.width * (scale - 1f) / 2f
                            val maxY = imageSize.height * (scale - 1f) / 2f
                            translation = Offset(
                                (translation.x + delta.x).coerceIn(-maxX, maxX),
                                (translation.y + delta.y).coerceIn(-maxY, maxY)
                            )
                            if (kotlin.math.abs(delta.x) > kotlin.math.abs(delta.y)) {
                                change.consume()
                            }
                            previousCentroid = null
                            previousDistance = 0f
                            zooming = false
                        } else {
                            previousCentroid = null
                            previousDistance = 0f
                            zooming = false
                        }
                    }
            }
        }
    } else {
        Modifier
    }

    // 外层只负责当前这一页的视口，缩放/平移只作用于图片子层，避免带动阅读器其它界面。
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .background(background)
            .clipToBounds()
            .then(zoomModifier)
    ) {
        SubcomposeAsyncImage(
            model = imageRequest,
            contentDescription = "漫画第 $page 页",
            loading = {
                ComicLazyPagePlaceholder(
                    page = page,
                    total = total,
                    height = height,
                    background = background,
                    chapterName = chapterName
                )
            },
            error = {
                ComicPageErrorState(
                    page = page,
                    total = total,
                    height = height,
                    background = background,
                    onRetry = { retryToken++ }
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .onSizeChanged { imageSize = it }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = translation.x
                    translationY = translation.y
                },
            contentScale = ContentScale.FillWidth,
            alignment = Alignment.TopStart
        )
    }
}

@Composable
private fun ComicLazyPagePlaceholder(
    page: Int,
    total: Int,
    height: androidx.compose.ui.unit.Dp,
    background: Color,
    chapterName: String? = null
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        ComicLoadingIndicator(
            modifier = Modifier.fillMaxSize(),
            size = 28.dp,
            color = Color.White.copy(alpha = 0.82f)
        )
    }
}

/**
 * 闸门拦下页（HTTP 423 / 业务码 460）或网络失败时走这里。
 * 旧代码把 error 画成和 loading 同一个转圈占位，读者看到的是"永远在加载"，
 * 既不知道要先授权、也没有重试入口。
 */
@Composable
private fun ComicPageErrorState(
    page: Int,
    total: Int,
    height: androidx.compose.ui.unit.Dp,
    background: Color,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "第 $page/$total 页加载失败",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.86f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "可能需要先完成授权，或网络异常",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.58f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "重试",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun ComicChapterBoundaryPage(
    boundary: ComicBoundaryItem,
    height: androidx.compose.ui.unit.Dp,
    background: Color
) {
    val directionText = if (boundary.direction == ChapterBoundaryDirection.PREVIOUS) "上一话" else "下一话"
    val actionText = if (boundary.isLoaded) "正在切换到$directionText" else "正在加载$directionText"
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        ComicLoadingIndicator(
            modifier = Modifier.fillMaxSize(),
            size = 28.dp,
            color = Color.White.copy(alpha = 0.82f)
        )
    }
}

@Composable
private fun ComicTopMenu(
    title: String,
    onBack: () -> Unit,
    onOpenDirectory: () -> Unit,
    onOpenDetail: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppPlainIconButton(
                icon = MiaoWuIcons.Back,
                contentDescription = "返回",
                onClick = onBack,
                iconSize = MiaoWuTopBarNavigationIconSize,
                tint = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            AppPlainIconButton(
                icon = MiaoWuIcons.MenuBook,
                contentDescription = "目录",
                onClick = onOpenDirectory,
                tint = MaterialTheme.colorScheme.onSurface
            )
            AppPlainIconButton(
                icon = MiaoWuIcons.Detail,
                contentDescription = "作品详情",
                onClick = onOpenDetail,
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ComicBottomMenu(
    current: Int,
    total: Int,
    canPrev: Boolean,
    canNext: Boolean,
    showSettings: Boolean,
    settings: ComicReaderSettings,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenDirectory: () -> Unit,
    onToggleSettings: () -> Unit,
    onOpenDetail: () -> Unit,
    onSettingsChange: (ComicReaderSettings) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showSettings) {
                ComicReaderSettingsPanel(settings = settings, onSettingsChange = onSettingsChange)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppTextButton(
                    text = "上一话",
                    onClick = onPrev,
                    enabled = canPrev,
                    color = MaterialTheme.colorScheme.onSurface,
                    leadingIcon = MiaoWuIcons.NavigateBefore,
                    iconSize = 20.dp
                )
                Text(
                    text = "$current/${total.coerceAtLeast(1)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp
                )
                AppTextButton(
                    text = "下一话",
                    onClick = onNext,
                    enabled = canNext,
                    color = MaterialTheme.colorScheme.onSurface,
                    trailingIcon = MiaoWuIcons.NavigateNext,
                    iconSize = 20.dp
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ComicMenuItem(MiaoWuIcons.MenuBook, "目录", onOpenDirectory)
                ComicMenuItem(MiaoWuIcons.Settings, if (showSettings) "收起" else "设置", onToggleSettings)
                ComicMenuItem(MiaoWuIcons.Detail, "详情", onOpenDetail)
            }
        }
    }
}

@Composable
private fun ComicReaderSettingsPanel(
    settings: ComicReaderSettings,
    onSettingsChange: (ComicReaderSettings) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("音量键翻页", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
        AppSwitch(
            checked = settings.volumeKeyPageTurn,
            onCheckedChange = { checked -> onSettingsChange(settings.copy(volumeKeyPageTurn = checked)) }
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("图片缩放", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
        AppSwitch(
            checked = settings.imageZoom,
            onCheckedChange = { checked -> onSettingsChange(settings.copy(imageZoom = checked)) }
        )
    }
}

@Composable
private fun ComicMenuItem(icon: Int, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .appSilentClickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            icon,
            contentDescription = label,
            modifier = Modifier.size(23.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun Modifier.readerCleanTapDetector(onTap: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val start = down.position
        val startTime = down.uptimeMillis
        val maxMove = 12.dp.toPx()
        var maxDistance = 0f
        var upTime = startTime
        var finished = false
        while (!finished) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
            if (change == null) {
                finished = true
            } else if (change.pressed) {
                val dx = change.position.x - start.x
                val dy = change.position.y - start.y
                maxDistance = maxOf(maxDistance, sqrt((dx * dx + dy * dy).toDouble()).toFloat())
                if (maxDistance > maxMove) finished = true
            } else {
                upTime = change.uptimeMillis
                finished = true
                val isCleanTap = maxDistance <= maxMove && (upTime - startTime) in 20L..430L
                if (isCleanTap) {
                    change.consume()
                    onTap()
                }
            }
        }
    }
}


private fun resolveInitialComicListIndex(
    readerItems: List<ComicReaderItem>,
    currentIndex: Int,
    initialPageIndex: Int
): Int {
    if (readerItems.isEmpty()) return 0
    val currentPageItems = readerItems.filterIsInstance<ComicPageItem>()
        .filter { it.chapterIndex == currentIndex }
    val currentStart = readerItems.indexOfFirst { it is ComicPageItem && it.chapterIndex == currentIndex }
        .takeIf { it >= 0 }
        ?: readerItems.indexOfFirst { it.chapterIndex == currentIndex }.coerceAtLeast(0)
    val realPageCount = currentPageItems.count { !it.isPlaceholder && !it.url.isNullOrBlank() }
    val pageTotal = currentPageItems.size.coerceAtLeast(1)
    val targetPage = when {
        initialPageIndex == LAST_PAGE_REQUEST && realPageCount > 0 -> pageTotal - 1
        initialPageIndex == LAST_PAGE_REQUEST -> 0
        else -> initialPageIndex.coerceIn(0, pageTotal - 1)
    }
    return (currentStart + targetPage).coerceIn(0, readerItems.lastIndex)
}


private suspend fun LazyListState.scrollToItemSettled(index: Int) {
    val target = index.coerceAtLeast(0)
    scrollToItem(target, 0)
    delay(32)
    if (firstVisibleItemIndex != target || firstVisibleItemScrollOffset != 0) {
        scrollToItem(target, 0)
    }
    delay(96)
    if (firstVisibleItemIndex != target || firstVisibleItemScrollOffset != 0) {
        scrollToItem(target, 0)
    }
    delay(160)
    if (firstVisibleItemIndex != target || firstVisibleItemScrollOffset != 0) {
        scrollToItem(target, 0)
    }
}

private fun buildComicImageRequest(context: Context, url: String): ImageRequest {
    val cacheKey = stableComicImageCacheKey(url)
    return ImageRequest.Builder(context)
        .data(url)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .networkCachePolicy(CachePolicy.ENABLED)
        .memoryCacheKey(cacheKey)
        .diskCacheKey(cacheKey)
        .precision(Precision.INEXACT)
        .scale(Scale.FILL)
        .allowHardware(true)
        .crossfade(false)
        .build()
}

/**
 * 漫画图床经常刷新签名查询参数，但同一 host/path 仍是同一页图片。
 * 缓存键忽略临时 query/fragment，避免每次进入或翻回上一页重新下载。
 */
private fun stableComicImageCacheKey(url: String): String {
    val parsed = runCatching { Uri.parse(url.trim()) }.getOrNull()
    val host = parsed?.host.orEmpty()
    val path = parsed?.encodedPath.orEmpty()
    val query = parsed?.encodedQuery.orEmpty()
    return if (host.isNotBlank() && path.isNotBlank()) {
        // Backend-distributed pages are distinguished by their signed `t` query.
        // Dropping that query makes Coil reuse page 1 for every page in the chapter.
        if ((path.endsWith("/api/manwa/image") || path.endsWith("/api/miaowu-comic/image")) && query.isNotBlank()) {
            "comic:$host$path?$query"
        } else {
            "comic:$host$path"
        }
    } else {
        "comic:${url.trim().substringBefore('#').substringBefore('?')}"
    }
}

private fun buildComicReaderItems(
    currentIndex: Int,
    currentDetail: DramaSeriesDetail?,
    adjacentDetails: Map<Int, DramaSeriesDetail>,
    seriesList: List<DramaSeries>
): List<ComicReaderItem> {
    if (seriesList.isEmpty() || currentIndex !in seriesList.indices) return emptyList()

    // 旧版可可 FM 的漫画阅读器按当前章节附近加载，不会把完整目录全部塞进一个滚动列表。
    // 新版之前为每个章节都生成一个占位项，章节越多 LazyColumn 和加载监听越重，
    // 并且会误触发开头章节预取，导致目标章节一直转圈、退出后网络队列仍被占用。
    val start = (currentIndex - COMIC_SCROLL_WINDOW_RADIUS).coerceAtLeast(0)
    val end = (currentIndex + COMIC_SCROLL_WINDOW_RADIUS).coerceAtMost(seriesList.lastIndex)
    return (start..end).flatMap { chapterIndex ->
        val chapterName = seriesList.chapterName(chapterIndex)
        val detail = if (chapterIndex == currentIndex) {
            currentDetail ?: adjacentDetails[chapterIndex]
        } else {
            adjacentDetails[chapterIndex]
        }
        detail.toComicPages(chapterIndex = chapterIndex, chapterName = chapterName).ifEmpty {
            listOf(
                ComicPageItem(
                    chapterIndex = chapterIndex,
                    chapterName = chapterName,
                    order = 1,
                    originalIndex = -1,
                    url = null,
                    pageIndex = 0,
                    pageTotal = 1,
                    isPlaceholder = true
                )
            )
        }
    }
}

private fun List<DramaSeries>.chapterName(index: Int): String {
    return getOrNull(index)?.name?.takeIf { it.isNotBlank() } ?: "第 ${index + 1} 话"
}

private fun DramaSeriesDetail?.hasComicPages(): Boolean {
    return this?.dramaSeriesImgVos.orEmpty().any { normalizeComicImageUrl(it.imageUrl) != null }
}

private fun DramaSeriesDetail?.toComicPages(chapterIndex: Int, chapterName: String): List<ComicPageItem> {
    val sorted = this?.dramaSeriesImgVos.orEmpty()
        .mapIndexedNotNull { originalIndex, image ->
            val rawUrl = image.imageUrl.trim().takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
            val url = normalizeComicImageUrl(rawUrl) ?: return@mapIndexedNotNull null
            ComicPageItem(
                chapterIndex = chapterIndex,
                chapterName = chapterName,
                order = comicImageOrder(image.sort, url, originalIndex),
                originalIndex = originalIndex,
                url = url,
                pageIndex = originalIndex,
                pageTotal = 1
            )
        }
        .sortedWith(compareBy<ComicPageItem> { it.order }.thenBy { it.originalIndex })
    val total = sorted.size.coerceAtLeast(1)
    return sorted.mapIndexed { pageIndex, item ->
        item.copy(pageIndex = pageIndex, pageTotal = total)
    }
}

private fun normalizeComicImageUrl(raw: String): String? {
    val value = raw.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: return null
    return when {
        value.startsWith("http://", true) || value.startsWith("https://", true) -> value
        value.startsWith("file://", true) || value.startsWith("content://", true) -> value
        value.startsWith("//") -> "https:$value"
        value.contains('.') && value.contains('/') -> "https://$value"
        else -> null
    }
}

private fun comicImageOrder(explicitSort: Int, url: String, fallbackIndex: Int): Int {
    if (explicitSort > 0) return explicitSort
    val fileName = url.substringBefore('?').substringAfterLast('/')
    val number = Regex("\\d+").findAll(fileName).mapNotNull { it.value.toIntOrNull() }.lastOrNull()
    return number ?: (fallbackIndex + 1)
}

private fun loadComicReaderSettings(context: Context): ComicReaderSettings {
    val p = context.getSharedPreferences(READER_PREF, Context.MODE_PRIVATE)
    return ComicReaderSettings(
        volumeKeyPageTurn = p.getBoolean("volumeKeyPageTurn", true),
        imageZoom = p.getBoolean("imageZoom", true)
    )
}

private fun saveComicReaderSettings(context: Context, settings: ComicReaderSettings) {
    context.getSharedPreferences(READER_PREF, Context.MODE_PRIVATE).edit()
        .putBoolean("volumeKeyPageTurn", settings.volumeKeyPageTurn)
        .putBoolean("imageZoom", settings.imageZoom)
        .apply()
}

@Composable
private fun HideComicSystemBars(background: Color) {
    val context = LocalContext.current
    DisposableEffect(context, background) {
        val activity = context.findActivity()
        val window = activity?.window
        val decor = window?.decorView
        val oldUi = decor?.systemUiVisibility ?: 0
        val oldStatus = window?.statusBarColor ?: AndroidColor.TRANSPARENT
        val oldNavigation = window?.navigationBarColor ?: AndroidColor.TRANSPARENT
        val oldBackground = window?.decorView?.background
        val oldFlags = window?.attributes?.flags ?: 0
        val oldCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowCutoutCompatApi28.read(window)
        } else {
            null
        }
        if (window != null && decor != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.setBackgroundDrawable(ColorDrawable(background.toArgb()))
            window.statusBarColor = background.toArgb()
            window.navigationBarColor = background.toArgb()
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                WindowCutoutCompatApi28.useShortEdges(window)
            }
            @Suppress("DEPRECATION")
            decor.systemUiVisibility = oldUi or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.insetsController?.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                window.insetsController?.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
        onDispose {
            if (window != null && decor != null) {
                WindowCompat.setDecorFitsSystemWindows(window, false)
                window.statusBarColor = oldStatus
                window.navigationBarColor = oldNavigation
                window.setBackgroundDrawable(oldBackground)
                window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
                window.addFlags(oldFlags and (WindowManager.LayoutParams.FLAG_FULLSCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && oldCutoutMode != null) {
                    WindowCutoutCompatApi28.restore(window, oldCutoutMode)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    window.insetsController?.show(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                }
                @Suppress("DEPRECATION")
                decor.systemUiVisibility = oldUi
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
