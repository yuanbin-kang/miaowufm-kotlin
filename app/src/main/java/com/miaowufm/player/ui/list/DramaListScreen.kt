package com.miaowufm.player.ui.list

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.miaowufm.player.ui.common.XiaomiaoIllustration
import com.miaowufm.player.ui.common.appSilentClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.miaowufm.player.R
import com.miaowufm.player.ui.common.AppCoverImage
import com.miaowufm.player.data.model.DramaItem
import com.miaowufm.player.data.model.SeriesClassGroup
import com.miaowufm.player.data.model.SeriesClassLabel
import com.miaowufm.player.ui.MainViewModel
import com.miaowufm.player.ui.DramaListUiState
import com.miaowufm.player.ui.ComicListUiState
import com.miaowufm.player.ui.BookListUiState
import com.miaowufm.player.ui.SeriesClassUiState
import com.miaowufm.player.ui.SeriesContentType
import com.miaowufm.player.ui.common.AppListItemSurface
import com.miaowufm.player.ui.common.AppCard
import com.miaowufm.player.ui.common.AppInlineErrorState
import com.miaowufm.player.ui.common.AppInlineLoadingState
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuSearchAffordanceIconSize
import com.miaowufm.player.ui.common.MiaoWuTopBarNavigationIconSize
import com.miaowufm.player.ui.common.MiaoWuPortraitCoverAspectRatio
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.AppPlainIconButton
import com.miaowufm.player.ui.common.AppPageHeader
import com.miaowufm.player.ui.common.AppPullRefreshBox
import com.miaowufm.player.ui.common.MiaoWuVisualScene
import com.miaowufm.player.ui.common.MiaoWuScreenBackground
import com.miaowufm.player.ui.common.AppStatusPill
import com.miaowufm.player.ui.common.AppPrimarySwipeTabPages
import com.miaowufm.player.ui.common.AppPrimaryTopBarContentHeight
import com.miaowufm.player.ui.common.AppPrimaryTopBarToContentSpacing
import com.miaowufm.player.ui.common.rememberAppPrimaryTabProgressState
import com.miaowufm.player.ui.common.AppContentPosterCard
import com.miaowufm.player.ui.common.AppPosterGridSkeleton
import com.miaowufm.player.ui.common.MiaoWuMotion

private val SeriesMediaCoverShape = RoundedCornerShape(16.dp)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DramaListScreen(
    viewModel: MainViewModel,
    onBack: (() -> Unit)? = null,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToComicDetail: (String) -> Unit = {},
    onNavigateToBookDetail: (String) -> Unit = {},
    onNavigateToSearch: (() -> Unit)? = null,
    initialTag: String? = null,
    bottomContentPadding: Dp = 126.dp
) {
    val dramaState by viewModel.listState.collectAsStateWithLifecycle()
    val comicState by viewModel.comicListState.collectAsStateWithLifecycle()
    val bookState by viewModel.bookListState.collectAsStateWithLifecycle()
    val classState by viewModel.seriesClassState.collectAsStateWithLifecycle()
    val types = remember { listOf(SeriesContentType.Drama, SeriesContentType.Comic, SeriesContentType.Book) }
    var selectedType by rememberSaveable(initialTag) { mutableStateOf(SeriesContentType.Drama) }
    var selectedDramaLabelId by rememberSaveable { mutableStateOf("") }
    var selectedComicLabelId by rememberSaveable { mutableStateOf("") }
    var selectedBookLabelId by rememberSaveable { mutableStateOf("") }
    val primaryTabProgressState = rememberAppPrimaryTabProgressState(
        initialIndex = types.indexOf(selectedType).coerceAtLeast(0),
        ownerKey = "discover_primary_tabs"
    )

    fun selectedLabelId(type: SeriesContentType): String = when (type) {
        SeriesContentType.Drama -> selectedDramaLabelId
        SeriesContentType.Comic -> selectedComicLabelId
        SeriesContentType.Book -> selectedBookLabelId
    }

    fun selectLabel(type: SeriesContentType, label: SeriesClassLabel?) {
        when (type) {
            SeriesContentType.Drama -> {
                selectedDramaLabelId = label?.labelId.orEmpty()
                viewModel.selectDramaFilter(label)
            }
            SeriesContentType.Comic -> {
                selectedComicLabelId = label?.labelId.orEmpty()
                viewModel.selectComicClass(label)
            }
            SeriesContentType.Book -> {
                selectedBookLabelId = label?.labelId.orEmpty()
                viewModel.selectBookClass(label)
            }
        }
    }

    val isTagPage = !initialTag.isNullOrBlank()
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val gridColumns = when {
        screenWidth >= 1100 -> 7
        screenWidth >= 840 -> 6
        screenWidth >= 600 -> 5
        screenWidth >= 480 -> 4
        else -> 3
    }

    LaunchedEffect(initialTag) {
        if (!initialTag.isNullOrBlank()) viewModel.openDramaTagList(initialTag)
    }

    LaunchedEffect(selectedType) {
        viewModel.loadSeriesClasses(selectedType)
        when (selectedType) {
            SeriesContentType.Drama -> if (!isTagPage && dramaState.items.isEmpty()) viewModel.loadDramaList(refresh = true)
            SeriesContentType.Comic -> if (comicState.items.isEmpty()) viewModel.loadComicList(refresh = true)
            SeriesContentType.Book -> if (bookState.items.isEmpty()) viewModel.loadBookList(refresh = true)
        }
    }
    val selectedContentLoading = when (selectedType) {
        SeriesContentType.Drama -> dramaState.isLoading
        SeriesContentType.Comic -> comicState.isLoading
        SeriesContentType.Book -> bookState.isLoading
    }
    val selectedContentCount = when (selectedType) {
        SeriesContentType.Drama -> dramaState.items.size
        SeriesContentType.Comic -> comicState.items.size
        SeriesContentType.Book -> bookState.items.size
    }
    val selectedContentError = when (selectedType) {
        SeriesContentType.Drama -> dramaState.error
        SeriesContentType.Comic -> comicState.error
        SeriesContentType.Book -> bookState.error
    }
    LaunchedEffect(selectedType, selectedContentLoading, selectedContentCount, selectedContentError) {
        if (!isTagPage && !selectedContentLoading && selectedContentCount == 0) {
            delay(1_200L)
            viewModel.retryDiscoveryIfIncomplete(selectedType)
        }
    }

    MiaoWuScreenBackground {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (isTagPage) {
                    TopAppBar(
                        title = {
                            Column {
                                Text("同标签广播剧", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "标签：${initialTag.orEmpty()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        navigationIcon = {
                            if (onBack != null) {
                                AppPlainIconButton(
                                    icon = MiaoWuIcons.Back,
                                    contentDescription = "返回",
                                    onClick = onBack,
                                    iconSize = MiaoWuTopBarNavigationIconSize,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                } else {
                    DiscoverHubHeader(
                        types = types,
                        selectedType = selectedType,
                        progressState = primaryTabProgressState,
                        onSelected = { selectedType = it },
                        onSearch = onNavigateToSearch
                    )
                }
            },
            containerColor = Color.Transparent
        ) { padding ->
            if (isTagPage) {
                SeriesDiscoveryPage(
                    pageType = SeriesContentType.Drama,
                    viewModel = viewModel,
                    dramaState = dramaState,
                    comicState = comicState,
                    bookState = bookState,
                    classState = classState,
                    selectedLabelId = selectedDramaLabelId,
                    onSelectedLabel = { label ->
                        selectedDramaLabelId = label?.labelId.orEmpty()
                        viewModel.selectDramaFilter(label)
                    },
                    showClassPanel = false,
                    gridColumns = gridColumns,
                    bottomContentPadding = bottomContentPadding,
                    onNavigateToDetail = onNavigateToDetail,
                    onNavigateToComicDetail = onNavigateToComicDetail,
                    onNavigateToBookDetail = onNavigateToBookDetail,
                    modifier = Modifier.fillMaxSize().padding(padding)
                )
            } else {
                AppPrimarySwipeTabPages(
                    selectedIndex = types.indexOf(selectedType).coerceAtLeast(0),
                    pageCount = types.size,
                    onSelected = { page -> types.getOrNull(page)?.let { selectedType = it } },
                    modifier = Modifier.fillMaxSize().padding(padding),
                    progressState = primaryTabProgressState
                ) { page ->
                    val pageType = types[page]
                    SeriesDiscoveryPage(
                        pageType = pageType,
                        viewModel = viewModel,
                        dramaState = dramaState,
                        comicState = comicState,
                        bookState = bookState,
                        classState = classState,
                        selectedLabelId = selectedLabelId(pageType),
                        onSelectedLabel = { label -> selectLabel(pageType, label) },
                        showClassPanel = true,
                        gridColumns = gridColumns,
                        bottomContentPadding = bottomContentPadding,
                        onNavigateToDetail = onNavigateToDetail,
                        onNavigateToComicDetail = onNavigateToComicDetail,
                        onNavigateToBookDetail = onNavigateToBookDetail,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverHubHeader(
    types: List<SeriesContentType>,
    selectedType: SeriesContentType,
    progressState: com.miaowufm.player.ui.common.AppPrimaryTabProgressState,
    onSelected: (SeriesContentType) -> Unit,
    onSearch: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 6.dp)
            .height(AppPrimaryTopBarContentHeight)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        com.miaowufm.player.ui.common.AppPrimaryTextTabs(
            tabs = types.map { type ->
                when (type) {
                    SeriesContentType.Drama -> "广播剧"
                    SeriesContentType.Comic -> "漫画"
                    SeriesContentType.Book -> "小说"
                }
            },
            selectedIndex = types.indexOf(selectedType).coerceAtLeast(0),
            onSelected = { index -> types.getOrNull(index)?.let(onSelected) },
            progressState = progressState,
            modifier = Modifier
                .weight(1f)
                .align(Alignment.Bottom)
        )
        onSearch?.let { action ->
            DiscoverCircleAction(MiaoWuIcons.Search, "搜索", action)
        }
    }
}

@Composable
private fun DiscoverCircleAction(icon: Int, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(40.dp).appSilentClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            modifier = Modifier.size(21.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SeriesDiscoveryPage(
    pageType: SeriesContentType,
    viewModel: MainViewModel,
    dramaState: DramaListUiState,
    comicState: ComicListUiState,
    bookState: BookListUiState,
    classState: SeriesClassUiState,
    selectedLabelId: String,
    onSelectedLabel: (SeriesClassLabel?) -> Unit,
    showClassPanel: Boolean,
    gridColumns: Int,
    bottomContentPadding: Dp,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToComicDetail: (String) -> Unit,
    onNavigateToBookDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val itemCount = when (pageType) {
        SeriesContentType.Drama -> dramaState.items.size
        SeriesContentType.Comic -> comicState.items.size
        SeriesContentType.Book -> bookState.items.size
    }
    val total = when (pageType) {
        SeriesContentType.Drama -> dramaState.total
        SeriesContentType.Comic -> comicState.total
        SeriesContentType.Book -> bookState.total
    }
    val loadingMore = when (pageType) {
        SeriesContentType.Drama -> dramaState.isLoadingMore
        SeriesContentType.Comic -> comicState.isLoading
        SeriesContentType.Book -> bookState.isLoading
    }
    val pageClassGroups = classState.groupsByType[pageType.key].orEmpty()
    val classResultReady = !showClassPanel || classState.groupsByType.containsKey(pageType.key)
    val contentInitialLoading = when (pageType) {
        SeriesContentType.Drama -> dramaState.isLoading && dramaState.items.isEmpty()
        SeriesContentType.Comic -> comicState.isLoading && comicState.items.isEmpty()
        SeriesContentType.Book -> bookState.isLoading && bookState.items.isEmpty()
    }
    val contentInitialError = when (pageType) {
        SeriesContentType.Drama -> dramaState.error?.takeIf { dramaState.items.isEmpty() }
        SeriesContentType.Comic -> comicState.error?.takeIf { comicState.items.isEmpty() }
        SeriesContentType.Book -> bookState.error?.takeIf { bookState.items.isEmpty() }
    }
    val classInitialError = classState.error?.takeIf { showClassPanel && !classResultReady }
    val initialError = classInitialError ?: contentInitialError
    val initialLoading = initialError == null && ((showClassPanel && !classResultReady) || contentInitialLoading)
    val shouldLoadMore by remember(listState) {
        derivedStateOf {
            val visible = listState.layoutInfo.visibleItemsInfo
            visible.isNotEmpty() &&
                listState.layoutInfo.totalItemsCount > 0 &&
                visible.last().index >= listState.layoutInfo.totalItemsCount - 4
        }
    }
    LaunchedEffect(shouldLoadMore, pageType, itemCount, total, loadingMore) {
        if (!shouldLoadMore || loadingMore || itemCount.toLong() >= total) return@LaunchedEffect
        when (pageType) {
            SeriesContentType.Drama -> viewModel.loadMore()
            SeriesContentType.Comic -> viewModel.loadMoreComic()
            SeriesContentType.Book -> viewModel.loadMoreBook()
        }
    }

    val refreshing = when (pageType) {
        SeriesContentType.Drama -> dramaState.isLoading && dramaState.items.isNotEmpty()
        SeriesContentType.Comic -> comicState.isLoading && comicState.items.isNotEmpty()
        SeriesContentType.Book -> bookState.isLoading && bookState.items.isNotEmpty()
    }
    AppPullRefreshBox(
        refreshing = refreshing,
        onRefresh = {
            if (showClassPanel) viewModel.loadSeriesClasses(pageType, refresh = true)
            when (pageType) {
                SeriesContentType.Drama -> viewModel.loadDramaList(refresh = true)
                SeriesContentType.Comic -> viewModel.loadComicList(refresh = true)
                SeriesContentType.Book -> viewModel.loadBookList(refresh = true)
            }
        },
        modifier = modifier
    ) {
        when {
            initialLoading -> AppPosterGridSkeleton(
                modifier = Modifier.fillMaxSize(),
                columns = gridColumns,
                portrait = pageType != SeriesContentType.Drama
            )
            initialError != null -> Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                AppInlineErrorState(
                    message = initialError,
                    onRetry = {
                        if (showClassPanel) viewModel.loadSeriesClasses(pageType, refresh = true)
                        when (pageType) {
                            SeriesContentType.Drama -> viewModel.loadDramaList(refresh = true)
                            SeriesContentType.Comic -> viewModel.loadComicList(refresh = true)
                            SeriesContentType.Book -> viewModel.loadBookList(refresh = true)
                        }
                    }
                )
            }
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    top = AppPrimaryTopBarToContentSpacing,
                    end = 18.dp,
                    bottom = bottomContentPadding
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (showClassPanel && pageClassGroups.isNotEmpty()) {
                    item(key = "${pageType.key}-class-panel") {
                        SeriesClassPanel(
                            groups = pageClassGroups,
                            selectedLabelId = selectedLabelId,
                            isLoading = false,
                            onSelected = onSelectedLabel
                        )
                    }
                }
                when (pageType) {
                SeriesContentType.Drama -> {
                    when {
                        dramaState.error != null && dramaState.items.isEmpty() -> item {
                            AppInlineErrorState(dramaState.error ?: "加载失败", onRetry = viewModel::refreshList)
                        }
                        dramaState.items.isEmpty() -> item { SeriesListEmptyState("暂无广播剧", "新的广播剧会显示在这里") }
                        else -> gridRows(
                            items = dramaState.items,
                            keyPrefix = "drama",
                            key = { it.dramaId },
                            columns = gridColumns
                        ) { item ->
                            AppContentPosterCard(
                                title = item.name,
                                coverUrl = item.displayCoverUrl,
                                coverAspectRatio = PosterAspectRatioSquare,
                                metadata = listOfNotNull(
                                    item.stateFlag?.takeIf { it.isNotBlank() },
                                    item.dramaSeriesTotal.takeIf { it > 0 }?.let { "${it}集" }
                                ).joinToString(" · "),
                                onClick = { onNavigateToDetail(item.dramaId) }
                            )
                        }
                    }
                    if (dramaState.isLoadingMore) item { AppInlineLoadingState(compact = true) }
                }
                SeriesContentType.Comic -> {
                    when {
                        comicState.error != null && comicState.items.isEmpty() -> item {
                            AppInlineErrorState(
                                comicState.error ?: "漫画加载失败",
                                onRetry = { viewModel.loadComicList(refresh = true) }
                            )
                        }
                        comicState.items.isEmpty() -> item { SeriesListEmptyState("暂无漫画", "新的漫画会显示在这里") }
                        else -> gridRows(
                            items = comicState.items,
                            keyPrefix = "comic",
                            key = { it.dramaId },
                            columns = gridColumns
                        ) { item ->
                            AppContentPosterCard(
                                title = item.name,
                                coverUrl = item.displayCoverUrl,
                                coverAspectRatio = PosterAspectRatioVertical,
                                metadata = listOfNotNull(
                                    item.stateFlag?.takeIf { it.isNotBlank() },
                                    item.dramaSeriesTotal.takeIf { it > 0 }?.let { "${it}话" }
                                ).joinToString(" · "),
                                coverShape = SeriesMediaCoverShape,
                                onClick = { onNavigateToComicDetail(item.dramaId) }
                            )
                        }
                    }
                }
                SeriesContentType.Book -> {
                    when {
                        bookState.error != null && bookState.items.isEmpty() -> item {
                            AppInlineErrorState(
                                bookState.error ?: "小说加载失败",
                                onRetry = { viewModel.loadBookList(refresh = true) }
                            )
                        }
                        bookState.items.isEmpty() -> item { SeriesListEmptyState("暂无小说", "新的小说会显示在这里") }
                        else -> gridRows(
                            items = bookState.items,
                            keyPrefix = "book",
                            key = { it.bookId },
                            columns = gridColumns
                        ) { item ->
                            AppContentPosterCard(
                                title = item.bookName,
                                coverUrl = item.displayCoverUrl,
                                coverAspectRatio = PosterAspectRatioVertical,
                                metadata = listOfNotNull(
                                    item.indexTotal.takeIf { it > 0 }?.let { "${it}章" },
                                    item.wordCount.takeIf { it > 0 }?.let { "${it / 10000}万字" }
                                ).joinToString(" · "),
                                coverShape = SeriesMediaCoverShape,
                                onClick = { onNavigateToBookDetail(item.bookId) }
                            )
                        }
                    }
                }
            }
        }
    }
}
}

private fun <T> androidx.compose.foundation.lazy.LazyListScope.gridRows(
    items: List<T>,
    keyPrefix: String,
    key: (T) -> String,
    columns: Int,
    itemContent: @Composable (T) -> Unit
) {
    itemsIndexed(items.chunked(columns), key = { rowIndex, row -> "$keyPrefix-row-$rowIndex-${row.firstOrNull()?.let(key).orEmpty()}" }) { _, rowItems ->
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            rowItems.forEach { item ->
                Box(Modifier.weight(1f)) { itemContent(item) }
            }
            repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun SeriesListEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val illustrationRes = R.drawable.xiaomiao_search_empty


    Box(
        modifier = modifier.fillMaxWidth().height(280.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            XiaomiaoIllustration(illustrationRes)
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeriesClassPanel(
    groups: List<SeriesClassGroup>,
    selectedLabelId: String,
    isLoading: Boolean,
    onSelected: (SeriesClassLabel?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (isLoading && groups.isEmpty()) return
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val perRow = when {
        screenWidth >= 840 -> 8
        screenWidth >= 600 -> 6
        else -> 4
    }
    val collapsedCount = perRow * 3
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        groups.forEachIndexed { groupIndex, group ->
            val labels = remember(group.labelInfoList) {
                group.labelInfoList
                    .filter { it.labelName.isNotBlank() }
                    .distinctBy { it.labelId.ifBlank { it.labelName } }
            }
            if (labels.isEmpty()) return@forEachIndexed
            val groupKey = group.className.ifBlank { "group_$groupIndex" }
            val expanded = expandedGroups[groupKey] == true
            val visibleLabels = if (expanded) labels else labels.take(collapsedCount)
            val hasExpandAction = labels.size > collapsedCount
            val chipCount = visibleLabels.size + if (groupIndex == 0) 1 else 0
            // 所有标签分组统一使用当前屏幕对应的网格列数；
            // 不再为 3 个标签的分组单独改成三等分，最后一行不足时用空位补齐。
            // 例如手机 4 列时，“常规 / 耳机 / 独家”占前三格，第四格留空，
            // 与“纯爱 / 言情 / 百合 / 四爱”等标签保持完全一致的宽度和间距。
            val columnsInGroup = perRow
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = columnsInGroup
            ) {
                if (groupIndex == 0) {
                    SeriesFilterChip(
                        label = SeriesClassLabel(labelId = "", labelName = "全部"),
                        selected = selectedLabelId.isBlank(),
                        modifier = Modifier.weight(1f),
                        onClick = { onSelected(null) }
                    )
                }
                visibleLabels.forEach { label ->
                    SeriesFilterChip(
                        label = label,
                        selected = selectedLabelId.isNotBlank() && selectedLabelId == label.labelId,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelected(label) }
                    )
                }
                if (hasExpandAction) {
                    val spacerCount = (columnsInGroup - 1 - chipCount % columnsInGroup + columnsInGroup) % columnsInGroup
                    repeat(spacerCount) { Spacer(Modifier.weight(1f)) }
                    AppPlainIconButton(
                        icon = if (expanded) MiaoWuIcons.ExpandLess else MiaoWuIcons.ExpandMore,
                        contentDescription = if (expanded) "收起" else "展开",
                        onClick = { expandedGroups[groupKey] = !expanded },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    val trailingSpacerCount = (columnsInGroup - chipCount % columnsInGroup) % columnsInGroup
                    repeat(trailingSpacerCount) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun SeriesFilterChip(
    label: SeriesClassLabel,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.appSilentClickable(onClick = onClick),
        shape = MaterialTheme.shapes.extraLarge,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Text(
            label.labelName.ifBlank { "全部" },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private const val PosterAspectRatioSquare = 1f
private const val PosterAspectRatioVertical = MiaoWuPortraitCoverAspectRatio

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DramaListItem(item: DramaItem, onClick: () -> Unit) {
    AppListItemSurface(onClick = onClick) {
        Row(modifier = Modifier.padding(12.dp).height(116.dp), verticalAlignment = Alignment.Top) {
            AppCoverImage(
                model = item.displayCoverUrl,
                contentDescription = item.name,
                modifier = Modifier.size(116.dp).clip(MaterialTheme.shapes.large),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        item.name,
                        modifier = Modifier.fillMaxWidth().basicMarquee(iterations = 3),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                    Text(
                        text = item.synopsis?.takeIf { it.isNotBlank() } ?: "暂无简介",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(MiaoWuIcons.Headphones, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(4.dp))
                    Text(formatPlayNum(item.playNum), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (item.dramaSeriesTotal > 0) {
                        Spacer(Modifier.width(10.dp))
                        Icon(MiaoWuIcons.PlaylistPlay, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(4.dp))
                        AppStatusPill(text = "${item.dramaSeriesTotal}集")
                    }
                }
            }
        }
    }
}

private fun formatPlayNum(num: Long): String {
    return when {
        num >= 10000 -> "${num / 10000}万"
        num >= 1000 -> "${num / 1000}k"
        else -> num.toString()
    }
}
