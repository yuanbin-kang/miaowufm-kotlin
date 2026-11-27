package com.miaowufm.player.ui.list

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.miaowufm.player.R
import com.miaowufm.player.data.analytics.AnalyticsReporter
import com.miaowufm.player.ui.common.AppCoverImage
import com.miaowufm.player.data.model.BookItem
import com.miaowufm.player.data.model.DramaItem
import com.miaowufm.player.data.model.HomeBanner
import com.miaowufm.player.data.model.HomeContentChannel
import com.miaowufm.player.data.model.IndexColumn
import com.miaowufm.player.data.model.UserMessage
import com.miaowufm.player.data.model.homeContentChannel
import com.miaowufm.player.ui.MainViewModel
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import com.miaowufm.player.ui.common.appSilentClickable
import com.miaowufm.player.ui.common.AppErrorState
import com.miaowufm.player.ui.common.AppInlineEmptyState
import com.miaowufm.player.ui.common.AppSearchEmptyState
import com.miaowufm.player.ui.common.AppLoadingState
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.AppPrimarySwipeTabPages
import com.miaowufm.player.ui.common.AppPrimaryTextTabs
import com.miaowufm.player.ui.common.AppPrimaryTopBarContentHeight
import com.miaowufm.player.ui.common.AppPrimaryTopBarToContentSpacing
import com.miaowufm.player.ui.common.AppPrimaryTabProgressState
import com.miaowufm.player.ui.common.rememberAppPrimaryTabProgressState
import com.miaowufm.player.ui.common.AppSectionHeader
import com.miaowufm.player.ui.common.MiaoWuVisualScene
import com.miaowufm.player.ui.common.MiaoWuScreenBackground
import com.miaowufm.player.ui.common.MiaoWuPortraitCoverAspectRatio
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppScaffold
import com.miaowufm.player.ui.common.AppPullRefreshBox
import com.miaowufm.player.ui.common.AppPageCoverHost
import com.miaowufm.player.ui.common.AppSemanticMetadata
import com.miaowufm.player.ui.common.AppSemanticInlineText
import com.miaowufm.player.ui.common.AppSemanticPillKind
import com.miaowufm.player.ui.common.AppMediaTitle
import com.miaowufm.player.ui.common.AppHomePagerIndicator
import com.miaowufm.player.ui.common.AppHomeSectionHeader
import com.miaowufm.player.ui.common.AppHomeStateBadge
import com.miaowufm.player.ui.common.MiaoWuMotion
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest

// 旧通用尺寸继续服务栏目“更多”页 / JSON 页等固定子页面。
private val HomeCardWidth = 108.dp
private val HomeCoverShape = RoundedCornerShape(14.dp)
private val HomeDramaCardWidth = 108.dp
private val HomeDramaCardHeight = 154.dp
private val HomeDramaCoverShape = RoundedCornerShape(12.dp)
private val HomeDramaTitleHeight = 18.dp
private val HomeSectionHorizontalInset = 20.dp

// 仅后台可配置栏目使用的新视觉尺寸；固定主页板块和固定子页面不使用。
private val HomeColumnCardWidth = 116.dp
private val HomeColumnCoverShape = RoundedCornerShape(16.dp)
private val HomeColumnDramaCoverShape = RoundedCornerShape(16.dp)
private val HomeColumnCompactCoverShape = RoundedCornerShape(13.dp)

@Composable
private fun HomeHorizontalRail(
    modifier: Modifier = Modifier,
    itemSpacing: Dp = 10.dp,
    verticalPadding: Dp = 0.dp,
    content: LazyListScope.() -> Unit
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = HomeSectionHorizontalInset)
            .clipToBounds(),
        contentPadding = PaddingValues(vertical = verticalPadding),
        horizontalArrangement = Arrangement.spacedBy(itemSpacing),
        content = content
    )
}

private enum class HomeChannel(val label: String, val key: String) {
    Drama("广播剧", "drama"),
    Comic("漫画", "comic"),
    Book("小说", "book")
}

private sealed interface HomeCoverDestination {
    data class ColumnPage(val column: IndexColumn) : HomeCoverDestination
    object BannerJsonPage : HomeCoverDestination
    object MessagePage : HomeCoverDestination
}

private fun homeColumnKey(column: IndexColumn): String {
    return column.columnId.orEmpty().ifBlank { column.title.orEmpty() }
}


private fun reportHomeColumnAction(
    column: IndexColumn,
    action: String,
    contentType: String = "",
    contentId: String = "",
    itemTitle: String = ""
) {
    AnalyticsReporter.track(
        event = "home_column_click",
        contentType = contentType,
        contentId = contentId,
        columnId = homeColumnKey(column),
        metadata = buildMap {
            column.title?.takeIf { it.isNotBlank() }?.let { put("columnTitle", it) }
            put("action", action)
            if (itemTitle.isNotBlank()) put("itemTitle", itemTitle)
        }
    )
}

private fun IndexColumn.homeChannel(): HomeChannel {
    return when (homeContentChannel()) {
        HomeContentChannel.DRAMA -> HomeChannel.Drama
        HomeContentChannel.COMIC -> HomeChannel.Comic
        HomeContentChannel.BOOK -> HomeChannel.Book
    }
}

private fun HomeChannel.contentChannel(): HomeContentChannel = when (this) {
    HomeChannel.Drama -> HomeContentChannel.DRAMA
    HomeChannel.Comic -> HomeContentChannel.COMIC
    HomeChannel.Book -> HomeContentChannel.BOOK
}

private fun IndexColumn.matchesChannel(channel: HomeChannel): Boolean {
    val raw = this.channel.orEmpty()
    if (raw.equals("all", ignoreCase = true) || raw == "*") return true
    return homeChannel() == channel
}

private fun IndexColumn.isServerHomeColumn(): Boolean {
    return managedByServer || source.orEmpty().contains("server", ignoreCase = true) || !layout.isNullOrBlank()
}

private fun IndexColumn.visibleInChannel(channel: HomeChannel): Boolean {
    if (!matchesChannel(channel)) return false
    if (channel == HomeChannel.Drama) return true
    // 喵呜漫画和小说优先展示后台配置栏目；外部漫画源展示它自己生成的网页栏目。
    // 频道实时接口（api/index/bookData、api/index/comicsData）下发的栏目不带
    // layout/managedByServer/source，只按服务端栏目判可见会让整屏空掉
    // （bootstrap 失败或走 fallback 时尤其明显），所以真正带回条目的栏目本身也算可见。
    return isServerHomeColumn() || itemCount() > 0
}

private fun IndexColumn.itemCount(): Int {
    return if (homeChannel() == HomeChannel.Book) bookData.orEmpty().size else data.orEmpty().size
}

private fun normalizedLayout(column: IndexColumn, channel: HomeChannel): String {
    return resolveHomeLayout(column.layout)
}

private fun resolveHomeLayout(raw: String?): String {
    return when (raw?.trim()?.lowercase()) {
        null, "", "horizontal", "row", "scroll", "slider", "横排", "横向", "三列推荐", "今日推荐" -> "horizontal"
        "grid", "two_column", "two-column", "双列", "宫格", "网格", "双列推荐", "双列精选" -> "grid"
        "large_grid", "large-grid", "largegrid", "大宫格", "大卡双列", "主次精选", "主次推荐" -> "large_grid"
        "compact", "compact_grid", "compact-grid", "small_grid", "small-grid", "小宫格", "紧凑", "横幅精选", "宽幅精选" -> "compact_grid"
        "poster_wall", "poster-wall", "cover_wall", "wall", "封面墙", "海报墙" -> "poster_wall"
        "two_row", "two-row", "double_row", "双行", "双行横滑" -> "two_row"
        "vertical", "list", "列表", "竖排" -> "list"
        "text_list", "text-list", "simple_list", "文字列表", "纯文字" -> "text_list"
        "mini_list", "mini-list", "dense", "dense_list", "迷你列表", "紧凑清单" -> "mini_list"
        "feature", "featured", "large", "big", "hero", "大图", "大卡" -> "featured"
        "magazine", "mosaic", "collage", "杂志", "杂志混排", "错落拼图" -> "magazine"
        "spotlight", "focus", "banner", "焦点", "焦点推荐", "横幅大图" -> "spotlight"
        "rank", "ranking", "top", "榜单", "排行", "排行榜" -> "ranking"
        else -> "horizontal"
    }
}

private fun bannerImageUrl(banner: HomeBanner): String {
    // Android/Coil 原生支持 WebP。优先原格式代理图，避免服务端先转 PNG 再下载更大的文件。
    return banner.imageProxyUrl?.takeIf { it.isNotBlank() }
        ?: banner.imageUrl?.takeIf { it.isNotBlank() }
        ?: banner.webpCompatImageUrl?.takeIf { it.isNotBlank() }
        ?: banner.originalImageUrl.orEmpty()
}

private fun HomeBanner.matchesChannel(channel: HomeChannel): Boolean {
    val raw = this.channel.orEmpty()
    return raw.isBlank() || raw.equals("all", ignoreCase = true) || raw == "*" || raw.equals(channel.key, ignoreCase = true)
}

private fun noticeTargetChannel(text: String): HomeChannel? {
    val value = text.trim().lowercase()
    return when {
        value.startsWith("[drama]") || value.startsWith("drama:") || value.startsWith("广播剧:") || value.startsWith("广播剧：") -> HomeChannel.Drama
        value.startsWith("[comic]") || value.startsWith("comic:") || value.startsWith("漫画:") || value.startsWith("漫画：") -> HomeChannel.Comic
        value.startsWith("[book]") || value.startsWith("book:") || value.startsWith("小说:") || value.startsWith("小说：") -> HomeChannel.Book
        else -> null
    }
}

private fun stripNoticeChannelPrefix(text: String): String {
    return text.trim()
        .replace(Regex("^\\s*\\[(drama|comic|book)\\]\\s*", RegexOption.IGNORE_CASE), "")
        .replace(Regex("^\\s*(drama|comic|book|广播剧|漫画|小说)\\s*[:：]\\s*", RegexOption.IGNORE_CASE), "")
        .trim()
}

private fun globalHomeNotices(items: List<String>): List<String> {
    return items.map { it.trim() }
        .filter { it.isNotBlank() && noticeTargetChannel(it) == null }
        .map { stripNoticeChannelPrefix(it) }
        .distinct()
}

private fun channelHomeNotices(globalItems: List<String>, byChannel: Map<String, List<String>>, channel: HomeChannel): List<String> {
    val exact = byChannel[channel.key].orEmpty().map { it.trim() }.filter { it.isNotBlank() }
    val tagged = globalItems.map { it.trim() }
        .filter { it.isNotBlank() && noticeTargetChannel(it) == channel }
        .map { stripNoticeChannelPrefix(it) }
    return (exact + tagged).distinct()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateToDramaList: () -> Unit,
    onNavigateToComicList: () -> Unit,
    onNavigateToBookList: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToComicDetail: (String) -> Unit,
    onNavigateToBookDetail: (String) -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToMessages: () -> Unit,
    onNavigateToDownloads: () -> Unit,
    onNavigateToHistory: () -> Unit,
    bottomContentPadding: Dp = 126.dp
) {
    val state by viewModel.homeState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var selectedChannel by rememberSaveable { mutableStateOf(HomeChannel.Drama) }
    var userSelectedChannel by rememberSaveable { mutableStateOf(false) }
    var selectedColumnKey by rememberSaveable { mutableStateOf<String?>(null) }
    val uriHandler = LocalUriHandler.current

    val columns = remember(state.columns) {
        // 首页栏目顺序完全服从服务端“首页编排”中的数字排序；数字越小越靠前。
        // orderNum 相同或旧服务端未下发排序值时，保持接口原始顺序，避免栏目跳动。
        state.columns
            .filter { !it.columnId.isNullOrBlank() }
            .mapIndexed { sourceIndex, column -> sourceIndex to column }
            .sortedWith(
                compareBy<Pair<Int, IndexColumn>> { (_, column) -> column.orderNum }
                    .thenBy { (sourceIndex, _) -> sourceIndex }
            )
            .map { (_, column) -> column }
    }
    // 后台关掉某个频道（/api/app/control 的 featureFlags）时，顶部 tab 与内容都要跟着消失；
    // 这里不 remember：开关是控制接口回来后才更新的，缓存住会让第一次拉取白拿。
    val orderedChannels = listOf(HomeChannel.Drama, HomeChannel.Comic, HomeChannel.Book)
        .filter { com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled(it.key) }
    val primaryTabProgressState = rememberAppPrimaryTabProgressState(
        orderedChannels.indexOf(selectedChannel).coerceAtLeast(0)
    )
    val firstConfiguredChannel = orderedChannels.firstOrNull() ?: HomeChannel.Drama
    LaunchedEffect(firstConfiguredChannel, orderedChannels, userSelectedChannel) {
        if (!userSelectedChannel && selectedChannel != firstConfiguredChannel) {
            selectedChannel = firstConfiguredChannel
            selectedColumnKey = null
        } else if (selectedChannel !in orderedChannels) {
            selectedChannel = firstConfiguredChannel
            selectedColumnKey = null
        }
    }
    LaunchedEffect(selectedChannel) {
        // 首屏只请求广播剧栏目，切到漫画/小说时才拉该频道的实时栏目。
        viewModel.ensureHomeChannelLoaded(selectedChannel.contentChannel())
    }
    val hasLoadedSelectedChannelItems = remember(state.columns, selectedChannel) {
        state.columns.any { column ->
            column.matchesChannel(selectedChannel) &&
                (!column.data.isNullOrEmpty() || !column.bookData.isNullOrEmpty())
        }
    }
    LaunchedEffect(Unit) {
        viewModel.refreshHomeIfNeeded()
    }
    LaunchedEffect(state.banners) {
        // Banner 数据通常早于栏目返回。只预取前两张（当前 + 下一张）写入 Coil 缓存：
        // 轮播一次只呈现一张，全部预取会让冷启动多打 6-7 个图片请求
        // （实测 /api/home/banner-image ×8 = 684KB，占首屏字节数的 60%），
        // 其余图片由 pager 在真正翻到时按需加载。
        state.banners.asSequence()
            .map(::bannerImageUrl)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(2)
            .forEach { url ->
                context.imageLoader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .networkCachePolicy(CachePolicy.ENABLED)
                        .crossfade(false)
                        .build()
                )
            }
    }
    LaunchedEffect(selectedChannel, state.isLoading, state.error, hasLoadedSelectedChannelItems) {
        if (!state.isLoading && !hasLoadedSelectedChannelItems) {
            delay(1_200L)
            viewModel.retryHomeChannelIfIncomplete(selectedChannel.key)
        }
    }
    val globalNotices = remember(state.notices) {
        globalHomeNotices(state.notices)
    }
    val selectedColumn = remember(selectedColumnKey, columns) {
        selectedColumnKey?.let { key -> columns.firstOrNull { homeColumnKey(it) == key || it.columnId == key || it.title == key } }
    }
    fun openColumnTarget(target: String?) {
        val value = target?.trim().orEmpty()
        if (value.isBlank()) return
        val targetColumn = columns.firstOrNull { it.columnId == value || it.title == value || homeColumnKey(it) == value }
        if (targetColumn != null) selectedColumnKey = homeColumnKey(targetColumn)
    }
    LaunchedEffect(state.pendingColumnTarget, columns) {
        val target = state.pendingColumnTarget?.trim().orEmpty()
        if (target.isNotBlank()) {
            openColumnTarget(target)
            if (columns.any { it.columnId == target || it.title == target || homeColumnKey(it) == target }) {
                viewModel.consumeHomeColumnTarget()
            }
        }
    }

    fun handleBannerClick(banner: HomeBanner, channel: HomeChannel) {
        val type = banner.resolvedActionType.lowercase()
        val actionValue = banner.actionValue?.trim().orEmpty()
        when (type) {
            "drama" -> {
                val id = actionValue.ifBlank { banner.dramaId?.trim().orEmpty() }
                if (id.isNotBlank()) {
                    when (channel) {
                        HomeChannel.Comic -> onNavigateToComicDetail(id)
                        HomeChannel.Book -> onNavigateToBookDetail(id)
                        HomeChannel.Drama -> onNavigateToDetail(id)
                    }
                }
            }
            "column" -> openColumnTarget(actionValue.ifBlank { banner.column?.trim().orEmpty() })
            "json" -> viewModel.openBannerJsonList(actionValue.ifBlank { banner.jsonUrl?.trim().orEmpty().ifBlank { banner.url?.trim().orEmpty() } })
            "message" -> viewModel.openHomeMessage(messageId = banner.messageId, messageKey = actionValue.ifBlank { banner.messageKey?.trim().orEmpty() })
            "url" -> {
                val url = actionValue.ifBlank { banner.url?.trim().orEmpty() }
                if (url.startsWith("http://") || url.startsWith("https://")) uriHandler.openUri(url)
            }
        }
    }

    BackHandler(enabled = selectedColumn != null || state.showBannerJsonPage || state.showHomeMessagePage) {
        when {
            selectedColumn != null -> selectedColumnKey = null
            state.showHomeMessagePage -> viewModel.closeHomeMessage()
            else -> viewModel.closeBannerJsonList()
        }
    }

    MiaoWuScreenBackground {
        Box(Modifier.fillMaxSize()) {
            Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                HomeHeader(
                    channel = selectedChannel,
                    channels = orderedChannels,
                    onChannelSelected = { channel ->
                        userSelectedChannel = true
                        selectedColumnKey = null
                        if (selectedChannel != channel) selectedChannel = channel
                    },
                    tabProgressState = primaryTabProgressState,
                    onSearch = onNavigateToSearch,
                    onMessages = onNavigateToMessages
                )
            },
            containerColor = Color.Transparent
            ) { pagePadding ->
            AppPullRefreshBox(
                refreshing = state.isLoading && state.columns.isNotEmpty(),
                onRefresh = { viewModel.loadHome(forceRefresh = true) },
                modifier = Modifier.fillMaxSize().padding(pagePadding)
            ) {
                when {
                    state.isLoading && state.columns.isEmpty() && state.banners.isEmpty() -> AppLoadingState(Modifier.fillMaxSize())
                    state.error != null && state.columns.isEmpty() && state.banners.isEmpty() -> AppErrorState(
                        modifier = Modifier.fillMaxSize(),
                        message = state.error ?: "首页加载失败",
                        onRetry = { viewModel.loadHome(forceRefresh = true) }
                    )
                    else -> AppPrimarySwipeTabPages(
                        selectedIndex = orderedChannels.indexOf(selectedChannel).coerceAtLeast(0),
                        pageCount = orderedChannels.size,
                        onSelected = { page ->
                            orderedChannels.getOrNull(page)?.let { channel ->
                                if (selectedChannel != channel) {
                                    selectedChannel = channel
                                    userSelectedChannel = true
                                    selectedColumnKey = null
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                        progressState = primaryTabProgressState
                    ) { page ->
                        val pageChannel = orderedChannels[page]
                        val pageColumns = remember(columns, pageChannel) {
                            columns.filter {
                                it.visibleInChannel(pageChannel) && it.title.orEmpty().trim() !in setOf("自治剧", "自制剧")
                            }
                        }
                        val pageBanners = remember(state.banners, pageChannel) {
                            state.banners.filter { it.matchesChannel(pageChannel) && bannerImageUrl(it).isNotBlank() }
                        }
                        val pageNotices = remember(state.notices, state.noticeItemsByChannel, pageChannel) {
                            channelHomeNotices(state.notices, state.noticeItemsByChannel, pageChannel)
                        }
                        val pageListState = rememberSaveable(
                            pageChannel.key,
                            saver = LazyListState.Saver
                        ) { LazyListState() }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = pageListState,
                            contentPadding = PaddingValues(top = AppPrimaryTopBarToContentSpacing, bottom = bottomContentPadding),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (pageBanners.isNotEmpty()) {
                                item(key = "home_banner_${pageChannel.key}") {
                                    HomeBannerRow(
                                        banners = pageBanners,
                                        onBannerClick = { handleBannerClick(it, pageChannel) }
                                    )
                                }
                            }

                            if (globalNotices.isNotEmpty()) {
                                item(key = "home_global_notice_${pageChannel.key}") {
                                    HomeNoticeBar(
                                        title = "全局公告",
                                        notices = globalNotices,
                                        marquee = state.noticeMarquee,
                                        speed = state.noticeSpeed
                                    )
                                }
                            }

                            if (pageChannel == HomeChannel.Drama) {
                                item(key = "home_quick_services") {
                                    HomeQuickServices(
                                        onDiscover = onNavigateToDramaList,
                                        onUpdates = onNavigateToDramaList,
                                        onDownloads = onNavigateToDownloads,
                                        onHistory = onNavigateToHistory
                                    )
                                }
                            }

                            if (pageNotices.isNotEmpty()) {
                                item(key = "home_channel_notice_${pageChannel.key}") {
                                    HomeNoticeBar(
                                        title = "${pageChannel.label}公告",
                                        notices = pageNotices,
                                        marquee = state.noticeMarquee,
                                        speed = state.noticeSpeed
                                    )
                                }
                            }

                            if (pageColumns.isEmpty()) {
                                if (!state.isLoading) {
                                    item(key = "home_empty_${pageChannel.key}") {
                                        AppSearchEmptyState(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp)
                                                .height(240.dp),
                                            title = when (pageChannel) {
                                                HomeChannel.Drama -> "暂无广播剧内容"
                                                HomeChannel.Comic -> "暂无漫画内容"
                                                HomeChannel.Book -> "暂无小说内容"
                                            },
                                            subtitle = when (pageChannel) {
                                                HomeChannel.Drama -> "新的广播剧栏目会显示在这里"
                                                HomeChannel.Comic -> "新的漫画栏目会显示在这里"
                                                HomeChannel.Book -> "新的小说栏目会显示在这里"
                                            }
                                        )
                                    }
                                }
                            } else {
                                pageColumns.forEachIndexed { sectionIndex, column ->
                                    item(key = "${pageChannel.key}_section_${sectionIndex}_${homeColumnKey(column)}") {
                                        ColumnSection(
                                            column = column,
                                            onSeeAll = {
                                                reportHomeColumnAction(column, "more", column.homeChannel().key)
                                                selectedColumnKey = homeColumnKey(column)
                                            },
                                            onDramaClick = { item ->
                                                reportHomeColumnAction(column, "item", "drama", item.dramaId, item.name.orEmpty())
                                                onNavigateToDetail(item.dramaId)
                                            },
                                            onComicClick = { item ->
                                                reportHomeColumnAction(column, "item", "comic", item.dramaId, item.name.orEmpty())
                                                onNavigateToComicDetail(item.dramaId)
                                            },
                                            onBookClick = { book ->
                                                reportHomeColumnAction(column, "item", "book", book.bookId, book.bookName.orEmpty())
                                                onNavigateToBookDetail(book.bookId)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            val coverTarget: HomeCoverDestination? = when {
                selectedColumn != null -> HomeCoverDestination.ColumnPage(selectedColumn)
                state.showHomeMessagePage -> HomeCoverDestination.MessagePage
                state.showBannerJsonPage -> HomeCoverDestination.BannerJsonPage
                else -> null
            }
            AppPageCoverHost(
                target = coverTarget,
                modifier = Modifier.zIndex(8f)
            ) { destination ->
                when (destination) {
                    is HomeCoverDestination.ColumnPage -> HomeColumnListPage(
                        column = destination.column,
                        bottomContentPadding = bottomContentPadding,
                        onBack = { selectedColumnKey = null },
                        onDramaClick = { item ->
                            reportHomeColumnAction(destination.column, "item", "drama", item.dramaId, item.name.orEmpty())
                            onNavigateToDetail(item.dramaId)
                        },
                        onComicClick = { item ->
                            reportHomeColumnAction(destination.column, "item", "comic", item.dramaId, item.name.orEmpty())
                            onNavigateToComicDetail(item.dramaId)
                        },
                        onBookClick = { book ->
                            reportHomeColumnAction(destination.column, "item", "book", book.bookId, book.bookName.orEmpty())
                            onNavigateToBookDetail(book.bookId)
                        }
                    )
                    HomeCoverDestination.BannerJsonPage -> BannerJsonListPage(
                        title = state.bannerJsonTitle,
                        items = state.bannerJsonItems,
                        isLoading = state.bannerJsonLoading,
                        error = state.bannerJsonError,
                        bottomContentPadding = bottomContentPadding,
                        onBack = { viewModel.closeBannerJsonList() },
                        onItemClick = { item ->
                            if (selectedChannel == HomeChannel.Comic) onNavigateToComicDetail(item.dramaId)
                            else onNavigateToDetail(item.dramaId)
                        }
                    )
                    HomeCoverDestination.MessagePage -> HomeMessagePage(
                        message = state.homeMessage,
                        isLoading = state.homeMessageLoading,
                        error = state.homeMessageError,
                        onBack = { viewModel.closeHomeMessage() },
                        onAction = { message ->
                            when (message.actionType.lowercase()) {
                                "url" -> message.actionValue.takeIf { it.isNotBlank() }?.let {
                                    runCatching { uriHandler.openUri(it) }
                                }
                                "drama" -> message.actionValue.takeIf { it.isNotBlank() }?.let {
                                    viewModel.closeHomeMessage()
                                    onNavigateToDetail(it)
                                }
                                else -> message.dramaId?.takeIf { it.isNotBlank() }?.let {
                                    viewModel.closeHomeMessage()
                                    onNavigateToDetail(it)
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    channel: HomeChannel,
    channels: List<HomeChannel>,
    onChannelSelected: (HomeChannel) -> Unit,
    tabProgressState: AppPrimaryTabProgressState,
    onSearch: () -> Unit,
    onMessages: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(top = 6.dp)
            .height(AppPrimaryTopBarContentHeight)
            .padding(start = 20.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppPrimaryTextTabs(
            tabs = channels.map { it.label },
            selectedIndex = channels.indexOf(channel).coerceAtLeast(0),
            onSelected = { index -> channels.getOrNull(index)?.let(onChannelSelected) },
            modifier = Modifier
                .weight(1f)
                .align(Alignment.Bottom),
            progressState = tabProgressState
        )
        HomeHeaderAction(iconRes = MiaoWuIcons.Email, description = "消息", onClick = onMessages)
        Spacer(Modifier.width(6.dp))
        // 后台关掉搜索时入口一起收掉，不留"点进去才知道不能用"的壳。
        if (com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("search")) {
            HomeHeaderAction(iconRes = MiaoWuIcons.Search, description = "搜索", onClick = onSearch)
        }
    }
}

@Composable
private fun HomeHeaderAction(iconRes: Int, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            // 一级 Tab 下方还有指示条；图标应与文字本身居中，而不是与整个 Tab 控件居中。
            .offset(y = (-2).dp)
            .size(48.dp)
            .appSilentClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            iconRes = iconRes,
            contentDescription = description,
            modifier = Modifier.size(23.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeBannerRow(
    banners: List<HomeBanner>,
    onBannerClick: (HomeBanner) -> Unit
) {
    if (banners.isEmpty()) return
    val visibleBanners = banners.filter { bannerImageUrl(it).isNotBlank() }
    if (visibleBanners.isEmpty()) return

    val bannerLoopPageCount = remember(visibleBanners.size) {
        if (visibleBanners.size <= 1) 1 else visibleBanners.size * 200
    }
    val initialBannerPage = remember(visibleBanners.size, bannerLoopPageCount) {
        if (visibleBanners.size <= 1) 0 else {
            val middle = bannerLoopPageCount / 2
            middle - middle % visibleBanners.size
        }
    }
    val pagerState = rememberPagerState(initialPage = initialBannerPage) {
        bannerLoopPageCount
    }
    LaunchedEffect(visibleBanners.size) {
        if (visibleBanners.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4200)
            pagerState.animateScrollToPage(
                page = pagerState.currentPage + 1,
                animationSpec = tween(
                    durationMillis = 420,
                    easing = MiaoWuMotion.Standard
                )
            )
        }
    }

    Box(Modifier.fillMaxWidth().clipToBounds()) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (visibleBanners.size == 1) {
                HomeBannerCard(
                    banner = visibleBanners.first(),
                    modifier = Modifier
                        .padding(horizontal = 26.dp)
                        .widthIn(max = 520.dp)
                        .fillMaxWidth(),
                    onClick = { onBannerClick(visibleBanners.first()) }
                )
            } else {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val cardWidth = (maxWidth - 52.dp).coerceAtMost(520.dp)
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 26.dp),
                        pageSize = PageSize.Fixed(cardWidth),
                        pageSpacing = 12.dp
                    ) { page ->
                        val banner = visibleBanners[page % visibleBanners.size]
                        HomeBannerCard(
                            banner = banner,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onBannerClick(banner) }
                        )
                    }
                    Row(
                        modifier = Modifier.align(Alignment.BottomStart).padding(start = 35.dp, bottom = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(visibleBanners.size.coerceAtMost(8)) { index ->
                            val active = index == pagerState.currentPage % visibleBanners.size
                            Box(
                                modifier = Modifier
                                    .width(if (active) 16.dp else 8.dp)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(if (active) Color.White else Color.White.copy(alpha = 0.37f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeBannerCard(
    banner: HomeBanner,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .aspectRatio(1.85f)
            .appSilentClickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null
    ) {
        Box(Modifier.fillMaxSize().clipToBounds()) {
            AppCoverImage(
                model = bannerImageUrl(banner),
                fallbackModel = banner.originalImageUrl,
                contentDescription = banner.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}

private data class HomeQuickService(
    val label: String,
    val imageRes: Int,
    val onClick: () -> Unit
)

@Composable
private fun HomeQuickServices(
    onDiscover: () -> Unit,
    onUpdates: () -> Unit,
    onDownloads: () -> Unit,
    onHistory: () -> Unit
) {
    val services = buildList {
        add(HomeQuickService("发现剧集", R.drawable.home_quick_discover, onDiscover))
        add(HomeQuickService("今日更新", R.drawable.home_quick_updates, onUpdates))
        if (com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("download")) {
            add(HomeQuickService("下载管理", R.drawable.home_quick_downloads, onDownloads))
        }
        add(HomeQuickService("观看记录", R.drawable.home_quick_history, onHistory))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        services.forEach { service ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .appSilentClickable(onClick = service.onClick),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Image(
                    painter = painterResource(service.imageRes),
                    contentDescription = service.label,
                    modifier = Modifier.size(50.dp),
                    contentScale = ContentScale.Fit
                )
                Text(
                    text = service.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp, lineHeight = 16.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HomeNoticeBar(title: String, notices: List<String>, marquee: Boolean, speed: Int) {
    val normalizedNotices = remember(notices) { notices.map { it.trim() }.filter { it.isNotBlank() } }
    if (normalizedNotices.isEmpty()) return
    val normalizedSpeed = speed.coerceIn(1, 5)

    var currentIndex by remember(normalizedNotices) { mutableStateOf(0) }
    var previousIndex by remember(normalizedNotices) { mutableStateOf(0) }
    val slideProgress = remember(normalizedNotices) { Animatable(1f) }

    LaunchedEffect(normalizedNotices) {
        currentIndex = 0
        previousIndex = 0
        slideProgress.snapTo(1f)
    }

    LaunchedEffect(normalizedNotices, normalizedSpeed) {
        if (normalizedNotices.size <= 1) return@LaunchedEffect
        while (true) {
            delay(7_200L - normalizedSpeed * 1_000L)
            previousIndex = currentIndex
            currentIndex = (currentIndex + 1) % normalizedNotices.size
            slideProgress.snapTo(0f)
            slideProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = MiaoWuMotion.ContentMillis,
                    easing = MiaoWuMotion.Standard
                )
            )
            previousIndex = currentIndex
        }
    }

    val jumpDistancePx = with(LocalDensity.current) { 30.dp.toPx() }
    val progress = slideProgress.asState()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    MiaoWuIcons.Campaign,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(9.dp))
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(22.dp)
                    .clipToBounds(),
                contentAlignment = Alignment.CenterStart
            ) {
                if (previousIndex != currentIndex) {
                    AutoMarqueeNoticeText(
                        text = normalizedNotices[previousIndex],
                        marquee = marquee,
                        speed = speed,
                        modifier = Modifier.graphicsLayer {
                            translationY = -progress.value * jumpDistancePx
                            alpha = 1f - progress.value
                        }
                    )
                    AutoMarqueeNoticeText(
                        text = normalizedNotices[currentIndex],
                        marquee = marquee,
                        speed = speed,
                        modifier = Modifier.graphicsLayer {
                            translationY = (1f - progress.value) * jumpDistancePx
                            alpha = progress.value
                        }
                    )
                } else {
                    AutoMarqueeNoticeText(
                        text = normalizedNotices[currentIndex],
                        marquee = marquee,
                        speed = speed
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AutoMarqueeNoticeText(
    text: String,
    marquee: Boolean,
    speed: Int,
    modifier: Modifier = Modifier
) {
    val marqueeModifier = if (marquee) {
        Modifier.basicMarquee(
            iterations = 3,
            velocity = (24 + speed.coerceIn(1, 5) * 8).dp
        )
    } else {
        Modifier
    }
    Text(
        text = text,
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .wrapContentHeight(Alignment.CenterVertically)
            .then(marqueeModifier),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip
    )
}

@Composable
private fun ColumnSection(
    column: IndexColumn,
    onSeeAll: () -> Unit,
    onDramaClick: (DramaItem) -> Unit,
    onComicClick: (DramaItem) -> Unit,
    onBookClick: (BookItem) -> Unit
) {
    val channel = column.homeChannel()
    val title = column.title ?: "栏目"
    val count = column.itemCount()
    val layout = normalizedLayout(column, channel)

    if (channel == HomeChannel.Drama) {
        LegacyDramaColumnSection(
            column = column,
            onSeeAll = onSeeAll,
            onItemClick = onDramaClick
        )
        return
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        HomeSectionHeader(
            title = title,
            // 漫画/小说首页栏目标题统一使用广播剧同款红色竖线，不显示栏目图片。
            subtitle = null,
            onSeeAll = if (count > 0 && column.showMore != false) onSeeAll else null
        )

        when (channel) {
            HomeChannel.Book -> {
                val books = column.bookData.orEmpty()
                if (books.isEmpty()) AppInlineEmptyState("该栏目暂无条目", contained = false) else BookSectionContent(books, layout, onBookClick)
            }
            HomeChannel.Comic -> {
                val items = column.data.orEmpty()
                if (items.isEmpty()) AppInlineEmptyState("该栏目暂无条目", contained = false) else MediaSectionContent(
                    items = items,
                    layout = layout,
                    isComic = true,
                    onClick = { item -> onComicClick(item) }
                )
            }
            HomeChannel.Drama -> Unit
        }
    }
}

private fun IndexColumn.resolvedDramaHomeLayout(): String = resolveHomeLayout(layout)

@Composable
private fun LegacyDramaColumnSection(
    column: IndexColumn,
    onSeeAll: () -> Unit,
    onItemClick: (DramaItem) -> Unit
) {
    val title = column.title ?: "为你推荐"
    val items = column.data ?: emptyList()
    val layout = column.resolvedDramaHomeLayout()
    if (layout in setOf("horizontal", "grid", "large_grid", "compact_grid")) {
        var refreshPage by rememberSaveable(homeColumnKey(column), items.size) { mutableStateOf(0) }
        val firstLayoutItems = remember(items, refreshPage) {
            if (items.isEmpty()) emptyList() else {
                val visibleCount = minOf(3, items.size)
                val start = (refreshPage * visibleCount) % items.size
                List(visibleCount) { offset -> items[(start + offset) % items.size] }
            }
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            ReferenceHomeSectionHeader(
                title = title,
                actionText = if (layout == "horizontal") "换一换" else "更多",
                onAction = when {
                    layout == "horizontal" && items.isNotEmpty() -> ({ refreshPage += 1 })
                    column.showMore != false && items.isNotEmpty() -> onSeeAll
                    else -> null
                }
            )
            if (items.isEmpty()) AppInlineEmptyState("该栏目暂无条目", modifier = Modifier.padding(horizontal = 20.dp))
            else DramaSectionContent(if (layout == "horizontal") firstLayoutItems else items, layout, onItemClick)
        }
        return
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        HomeSectionHeader(title, column.miniText?.takeIf { it.isNotBlank() }, if (items.isNotEmpty() && column.showMore != false) onSeeAll else null)
        if (items.isEmpty()) AppInlineEmptyState("该栏目暂无条目", modifier = Modifier.padding(horizontal = 20.dp))
        else DramaSectionContent(items, layout, onItemClick)
    }
}

@Composable
private fun ReferenceHomeSectionHeader(title: String, actionText: String? = null, onAction: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (onAction != null) {
            Row(
                modifier = Modifier.appSilentClickable(onClick = onAction).padding(start = 10.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (!actionText.isNullOrBlank()) {
                    Text(
                        text = actionText,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
                        maxLines = 1
                    )
                }
                Icon(
                    iconRes = if (actionText == "换一换") MiaoWuIcons.Refresh else MiaoWuIcons.ChevronRight,
                    contentDescription = actionText ?: "更多",
                    modifier = Modifier.size(if (actionText == "换一换") 15.dp else 14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
                )
            }
        }
    }
}

private val ReferenceHomeCoverSize = 96.dp
private val ReferenceHomeRowHeight = 108.dp
private val ReferenceHomeCoverRadius = 10.dp

private fun referenceDramaMeta(item: DramaItem): String {
    val labels = item.dramaLabelNameList.orEmpty().map { it.trim() }.filter { it.isNotBlank() }.take(2)
    return if (labels.isNotEmpty()) labels.joinToString(" · ") else "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放"
}

private fun referenceDramaListMeta(item: DramaItem): String {
    val parts = item.dramaLabelNameList.orEmpty()
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .take(2)
        .toMutableList()
    item.stateFlag?.trim()?.takeIf { it.isNotBlank() && it !in parts }?.let(parts::add)
    return parts.joinToString(" · ").ifBlank { "${item.dramaSeriesTotal} 集" }
}

private fun referenceDramaDescription(item: DramaItem): String {
    val synopsis = item.synopsis.orEmpty()
        .replace('\n', ' ')
        .replace('\r', ' ')
        .trim()
    if (synopsis.isNotBlank()) return synopsis
    val author = item.authorName?.trim().orEmpty()
    if (author.isNotBlank()) return "作者 · $author"
    return item.stateFlag?.trim().takeUnless { it.isNullOrBlank() } ?: "广播剧"
}

private fun referenceDramaStats(item: DramaItem): String {
    val parts = mutableListOf<String>()
    if (item.dramaSeriesTotal > 0) parts += "${item.dramaSeriesTotal}集"
    if (item.playNum > 0L) parts += "${formatPlayNum(item.playNum)}播放"
    if (item.collectNum > 0L) parts += "${formatPlayNum(item.collectNum)}收藏"
    return parts.joinToString(" · ").ifBlank { "查看详情" }
}

@Composable
private fun ReferencePlayBadge(modifier: Modifier = Modifier) {
    Surface(modifier = modifier.size(30.dp), shape = CircleShape, color = Color.White.copy(alpha = 0.96f), contentColor = MaterialTheme.colorScheme.primary, tonalElevation = 0.dp, shadowElevation = 1.dp) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(MiaoWuIcons.Play, null, Modifier.size(15.dp), MaterialTheme.colorScheme.primary) }
    }
}

@Composable
private fun ReferenceDramaTextBlock(item: DramaItem, titleFontSize: androidx.compose.ui.unit.TextUnit = 14.sp) {
    AppMediaTitle(
        text = item.name.ifBlank { "未命名广播剧" },
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = titleFontSize, lineHeight = (titleFontSize.value + 4).sp),
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(Modifier.height(2.dp))
    Text(referenceDramaMeta(item), fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun DramaSectionContent(items: List<DramaItem>, layout: String, onClick: (DramaItem) -> Unit) {
    when (layout) {
        "grid" -> GridColumnSection(items, onClick)
        "large_grid" -> LargeDramaGridSection(items, onClick)
        "compact_grid" -> CompactGridColumnSection(items, onClick)
        "poster_wall" -> DramaPosterWallSection(items, onClick)
        "two_row" -> TwoRowDramaSection(items, onClick)
        "text_list" -> TextDramaListSection(items, onClick)
        "mini_list" -> MiniDramaListSection(items, onClick)
        "magazine" -> MagazineDramaSection(items, onClick)
        "spotlight" -> SpotlightDramaSection(items, onClick)
        "list" -> ListColumnSection(items, onClick)
        "featured" -> FeaturedColumnSection(items, onClick)
        "ranking" -> RankingColumnSection(items, onClick)
        else -> HorizontalColumnSection(items, onClick)
    }
}

@Composable
private fun HorizontalColumnSection(items: List<DramaItem>, onItemClick: (DramaItem) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 3.dp)) {
        val gap = 10.dp
        val cardWidth = (maxWidth - 20.dp) / 3f
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            items.take(3).forEach { item ->
                Column(Modifier.width(cardWidth).appSilentClickable { onItemClick(item) }) {
                    Box(
                        Modifier
                            .size(ReferenceHomeCoverSize)
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(ReferenceHomeCoverRadius))
                    ) {
                        AppCoverImage(item.displayCoverUrl, item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    Spacer(Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .width(ReferenceHomeCoverSize)
                            .align(Alignment.CenterHorizontally)
                    ) {
                        ReferenceDramaTextBlock(item)
                    }
                }
            }
            repeat((3 - items.take(3).size).coerceAtLeast(0)) { Spacer(Modifier.width(cardWidth)) }
        }
    }
}
@Composable
private fun GridColumnSection(items: List<DramaItem>, onItemClick: (DramaItem) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.take(3).forEachIndexed { index, item ->
            Row(
                modifier = Modifier.fillMaxWidth().height(ReferenceHomeRowHeight).appSilentClickable { onItemClick(item) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = (index + 1).toString(),
                    modifier = Modifier.width(28.dp),
                    fontSize = 17.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = when (index) {
                        0 -> MaterialTheme.colorScheme.primary
                        1 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.80f)
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.68f)
                    }
                )
                HomeColumnMediaCover(
                    item = item,
                    modifier = Modifier.size(ReferenceHomeCoverSize),
                    showState = false,
                    shape = RoundedCornerShape(ReferenceHomeCoverRadius)
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f).height(ReferenceHomeCoverSize),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppMediaTitle(
                            text = item.name.ifBlank { "未命名广播剧" },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(MiaoWuIcons.Headphones, null, Modifier.size(14.dp), MaterialTheme.colorScheme.primary)
                            Text(
                                text = formatPlayNum(item.playNum),
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = referenceDramaListMeta(item),
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = referenceDramaDescription(item),
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.74f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = referenceDramaStats(item),
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
@Composable
private fun CompactGridColumnSection(items: List<DramaItem>, onItemClick: (DramaItem) -> Unit) {
    if (items.isEmpty()) return
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    val tabs = remember { listOf("热播榜", "新剧榜", "口碑榜", "收藏榜") }
    val rankedItems = remember(items, selectedTab) {
        when (selectedTab) {
            0 -> items.sortedByDescending { it.playNum }
            1 -> items
            2 -> items.sortedByDescending { it.collectNum + (it.playNum / 100L) }
            else -> items.sortedByDescending { it.collectNum }
        }.take(5)
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 1.dp)) {
        AppPrimaryTextTabs(
            tabs = tabs,
            selectedIndex = selectedTab,
            onSelected = { selectedTab = it },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        rankedItems.forEachIndexed { index, item ->
            Row(
                modifier = Modifier.fillMaxWidth().height(ReferenceHomeRowHeight).appSilentClickable { onItemClick(item) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = (index + 1).toString(),
                    modifier = Modifier.width(28.dp),
                    fontSize = 17.sp,
                    lineHeight = 21.sp,
                    fontWeight = if (index < 3) FontWeight.Bold else FontWeight.Medium,
                    color = if (index < 3) MaterialTheme.colorScheme.primary.copy(alpha = 1f - index * 0.14f)
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                )
                HomeColumnMediaCover(
                    item = item,
                    modifier = Modifier.size(ReferenceHomeCoverSize),
                    showState = false,
                    shape = RoundedCornerShape(ReferenceHomeCoverRadius)
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f).height(ReferenceHomeCoverSize),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    AppMediaTitle(
                        text = item.name.ifBlank { "未命名广播剧" },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = referenceDramaListMeta(item),
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = referenceDramaDescription(item),
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.74f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = referenceDramaStats(item),
                            modifier = Modifier.weight(1f),
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            modifier = Modifier.size(30.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                            contentColor = MaterialTheme.colorScheme.primary,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(MiaoWuIcons.Play, null, Modifier.size(14.dp), MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun ListColumnSection(items: List<DramaItem>, onItemClick: (DramaItem) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        items.take(10).forEach { item ->
            HomeColumnDramaListItem(item = item, onClick = { onItemClick(item) })
        }
    }
}

@Composable
private fun FeaturedColumnSection(items: List<DramaItem>, onItemClick: (DramaItem) -> Unit) {
    if (items.isEmpty()) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.firstOrNull()?.let { first ->
            Box(Modifier.fillMaxWidth().padding(horizontal = HomeSectionHorizontalInset)) {
                FeaturedDramaCard(item = first, onClick = { onItemClick(first) })
            }
        }
        val rest = items.drop(1)
        if (rest.isNotEmpty()) {
            HomeHorizontalRail(itemSpacing = 12.dp) {
                itemsIndexed(rest.take(8), key = { index, item -> "featured_drama_${index}_${item.dramaId.ifBlank { "empty" }}" }) { _, item ->
                    DramaCard(item = item, onClick = { onItemClick(item) })
                }
            }
        }
    }
}

@Composable
private fun RankingColumnSection(items: List<DramaItem>, onItemClick: (DramaItem) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        items.take(10).forEachIndexed { index, item ->
            RankingDramaItem(rank = index + 1, item = item, onClick = { onItemClick(item) })
            if (index < items.take(10).lastIndex) HomeColumnDivider(Modifier.padding(start = 42.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AutoScrollingHomeTitle(
    text: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.labelMedium,
    fontWeight: FontWeight = FontWeight.Bold,
    color: Color = MaterialTheme.colorScheme.onSurface,
    height: Dp = HomeDramaTitleHeight
) {
    AppMediaTitle(
        text = text,
        modifier = modifier.height(height),
        style = style,
        fontWeight = fontWeight,
        color = color
    )
}

@Composable
private fun HomeDramaCover(
    item: DramaItem,
    modifier: Modifier,
    showState: Boolean = true
) {
    Box(
        modifier = modifier.clip(HomeDramaCoverShape)
    ) {
        AppCoverImage(
            model = item.displayCoverUrl,
            contentDescription = item.name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        if (showState) {
            item.stateFlag?.trim()?.takeIf { it.isNotBlank() }?.let { state ->
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                    shape = RoundedCornerShape(5.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Text(
                        text = state,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}


@Composable
private fun HomeColumnMediaCover(
    item: DramaItem,
    modifier: Modifier,
    showState: Boolean = true,
    shape: RoundedCornerShape = HomeColumnDramaCoverShape
) {
    Box(modifier = modifier.clip(shape)) {
        AppCoverImage(
            model = item.displayCoverUrl,
            contentDescription = item.name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        if (showState) {
            item.stateFlag?.trim()?.takeIf { it.isNotBlank() }?.let { state ->
                AppHomeStateBadge(
                    text = state,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeColumnBookCover(
    book: BookItem,
    modifier: Modifier,
    shape: RoundedCornerShape = HomeColumnCoverShape
) {
    AppCoverImage(
        model = book.displayCoverUrl,
        contentDescription = book.bookName,
        modifier = modifier.clip(shape),
        contentScale = ContentScale.Crop
    )
}

@Composable
private fun HomeColumnDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f))
    )
}

@Composable
private fun HomeColumnDramaListItem(item: DramaItem, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .appSilentClickable(onClick = onClick)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeColumnMediaCover(
                item = item,
                modifier = Modifier.size(76.dp),
                showState = true,
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                AppMediaTitle(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 19.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                item.synopsis?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AppSemanticMetadata(text = "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放")
            }
        }
        HomeColumnDivider(Modifier.padding(start = 88.dp))
    }
}

@Composable
private fun HomeColumnMediaListItem(item: DramaItem, isComic: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .appSilentClickable(onClick = onClick)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeColumnMediaCover(
                item = item,
                modifier = Modifier.width(58.dp).aspectRatio(MiaoWuPortraitCoverAspectRatio),
                showState = true,
                shape = RoundedCornerShape(13.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                AppMediaTitle(
                    text = item.name.ifBlank { if (isComic) "未命名漫画" else "未命名广播剧" },
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 19.sp),
                    fontWeight = FontWeight.SemiBold
                )
                item.synopsis?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AppSemanticMetadata(
                    text = if (isComic) "${item.dramaSeriesTotal} 话 · ${formatPlayNum(item.playNum)} 热度"
                    else "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放"
                )
            }
        }
        HomeColumnDivider(Modifier.padding(start = 70.dp))
    }
}

@Composable
private fun HomeColumnBookListItem(book: BookItem, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .appSilentClickable(onClick = onClick)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeColumnBookCover(
                book = book,
                modifier = Modifier.width(58.dp).aspectRatio(MiaoWuPortraitCoverAspectRatio),
                shape = RoundedCornerShape(13.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                AppMediaTitle(
                    text = book.bookName.ifBlank { "未命名小说" },
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 19.sp),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = book.authorName.ifBlank { book.categoryName },
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AppSemanticMetadata(text = "${formatWordCount(book.wordCount)} · ${formatPlayNum(book.visitCount)} 热度")
            }
        }
        HomeColumnDivider(Modifier.padding(start = 70.dp))
    }
}

@Composable
private fun HomeColumnDramaTwoRowItem(item: DramaItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .width(224.dp)
            .height(66.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .appSilentClickable(onClick = onClick)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HomeColumnMediaCover(
            item = item,
            modifier = Modifier.size(54.dp),
            showState = false,
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AppMediaTitle(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放",
                fontSize = 10.sp,
                lineHeight = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeColumnMediaTwoRowItem(item: DramaItem, isComic: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .width(224.dp)
            .height(70.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .appSilentClickable(onClick = onClick)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HomeColumnMediaCover(
            item = item,
            modifier = Modifier.width(42.dp).fillMaxHeight(),
            showState = false,
            shape = RoundedCornerShape(11.dp)
        )
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AppMediaTitle(
                text = item.name.ifBlank { if (isComic) "未命名漫画" else "未命名广播剧" },
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (isComic) "${item.dramaSeriesTotal} 话" else "${item.dramaSeriesTotal} 集",
                fontSize = 10.sp,
                lineHeight = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HomeColumnBookTwoRowItem(book: BookItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .width(224.dp)
            .height(70.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .appSilentClickable(onClick = onClick)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HomeColumnBookCover(
            book = book,
            modifier = Modifier.width(42.dp).fillMaxHeight(),
            shape = RoundedCornerShape(11.dp)
        )
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AppMediaTitle(
                text = book.bookName.ifBlank { "未命名小说" },
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = book.authorName.ifBlank { formatWordCount(book.wordCount) },
                fontSize = 10.sp,
                lineHeight = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeDramaTags(item: DramaItem, modifier: Modifier = Modifier) {
    val labels = item.dramaLabelNameList.orEmpty().map { it.trim() }.filter { it.isNotBlank() }.take(2)
    if (labels.isEmpty()) return
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        labels.forEach { label ->
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DramaCard(item: DramaItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(HomeColumnCardWidth)
            .appSilentClickable(onClick = onClick)
    ) {
        HomeColumnMediaCover(
            item = item,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            showState = true
        )
        Spacer(Modifier.height(8.dp))
        AppMediaTitle(
            text = item.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "${formatPlayNum(item.playNum)} 播放",
            fontSize = 10.sp,
            lineHeight = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
            maxLines = 1
        )
    }
}

@Composable
private fun DramaGridCard(item: DramaItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier = modifier.appSilentClickable(onClick = onClick)) {
        HomeColumnMediaCover(
            item = item,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            showState = true
        )
        Spacer(Modifier.height(8.dp))
        AppMediaTitle(
            text = item.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放",
            fontSize = 11.sp,
            lineHeight = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactDramaCard(item: DramaItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier = modifier.appSilentClickable(onClick = onClick)) {
        HomeColumnMediaCover(
            item = item,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            showState = false,
            shape = HomeColumnCompactCoverShape
        )
        Spacer(Modifier.height(6.dp))
        AppMediaTitle(
            text = item.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, lineHeight = 15.sp),
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun FeaturedDramaCard(item: DramaItem, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().appSilentClickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            HomeColumnMediaCover(item, Modifier.size(118.dp), showState = true)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                AppMediaTitle(
                    text = item.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, lineHeight = 23.sp),
                    fontWeight = FontWeight.Bold
                )
                item.synopsis?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HomeDramaTags(item)
                AppSemanticMetadata(text = "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放")
            }
        }
    }
}

@Composable
private fun rankSemanticColor(rank: Int): Color = if (rank <= 3) {
    MaterialTheme.colorScheme.primary
} else MaterialTheme.colorScheme.onSurfaceVariant

@Composable
private fun RankingDramaItem(rank: Int, item: DramaItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().appSilentClickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = rank.toString().padStart(2, '0'),
            modifier = Modifier.width(42.dp),
            fontSize = if (rank <= 3) 24.sp else 17.sp,
            lineHeight = 28.sp,
            color = rankSemanticColor(rank),
            fontWeight = if (rank <= 3) FontWeight.Black else FontWeight.Bold
        )
        HomeColumnMediaCover(
            item = item,
            modifier = Modifier.size(if (rank <= 3) 66.dp else 58.dp),
            showState = false,
            shape = RoundedCornerShape(13.dp)
        )
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AppMediaTitle(
                text = item.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 19.sp),
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = item.authorName?.takeIf { it.isNotBlank() }
                    ?: item.synopsis?.takeIf { it.isNotBlank() }
                    ?: "${item.dramaSeriesTotal} 集",
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            AppSemanticMetadata(text = "${formatPlayNum(item.playNum)} 播放")
        }
    }
}

@Composable
private fun RelatedDramaItem(item: DramaItem, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().appSilentClickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeDramaCover(item = item, modifier = Modifier.size(82.dp))
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                AppMediaTitle(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 19.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!item.synopsis.isNullOrBlank()) {
                    Text(
                        item.synopsis,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HomeDramaTags(item)
                Text(
                    text = "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放",
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TwoRowDramaSection(items: List<DramaItem>, onItemClick: (DramaItem) -> Unit) {
    HomeHorizontalRail(itemSpacing = 10.dp, verticalPadding = 4.dp) {
        itemsIndexed(items.take(12).chunked(2), key = { index, _ -> "drama_two_row_$index" }) { _, group ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                group.forEach { item -> HomeColumnDramaTwoRowItem(item) { onItemClick(item) } }
            }
        }
    }
}

@Composable
private fun TextDramaListSection(items: List<DramaItem>, onItemClick: (DramaItem) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        items.take(12).forEachIndexed { index, item ->
            Row(
                modifier = Modifier.fillMaxWidth().appSilentClickable { onItemClick(item) }.padding(vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    AppMediaTitle(text = item.name.ifBlank { "未命名广播剧" }, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Icon(MiaoWuIcons.ChevronRight, null, Modifier.size(15.dp), MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
            }
            if (index < items.take(12).lastIndex) HomeColumnDivider(Modifier.padding(start = 16.dp))
        }
    }
}

@Composable
private fun LargeDramaGridSection(items: List<DramaItem>, onClick: (DramaItem) -> Unit) {
    if (items.isEmpty()) return
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 1.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.take(3).forEachIndexed { index, item ->
            val score = when (index) {
                0 -> "9.8"
                1 -> "9.6"
                else -> "9.5"
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(ReferenceHomeRowHeight).appSilentClickable { onClick(item) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeColumnMediaCover(
                    item = item,
                    modifier = Modifier.size(ReferenceHomeCoverSize),
                    showState = false,
                    shape = RoundedCornerShape(ReferenceHomeCoverRadius)
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f).height(ReferenceHomeCoverSize),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        AppMediaTitle(
                            text = item.name.ifBlank { "未命名广播剧" },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = score,
                                fontSize = 19.sp,
                                lineHeight = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${formatPlayNum(if (item.collectNum > 0L) item.collectNum else item.playNum)}人评分",
                                fontSize = 9.sp,
                                lineHeight = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = referenceDramaListMeta(item),
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = referenceDramaDescription(item),
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.74f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = referenceDramaStats(item),
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
@Composable
private fun LargeDramaSquareTile(item: DramaItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier.aspectRatio(1f).clip(RoundedCornerShape(20.dp)).appSilentClickable(onClick = onClick)
    ) {
        AppCoverImage(item.displayCoverUrl, item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        item.stateFlag?.trim()?.takeIf { it.isNotBlank() }?.let {
            AppHomeStateBadge(it, Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(86.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.scrim.copy(alpha = 0.78f))))
        )
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AppMediaTitle(item.name, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
            Text(
                "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放",
                fontSize = 10.sp,
                lineHeight = 13.sp,
                color = Color.White.copy(alpha = 0.80f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DramaPosterWallSection(items: List<DramaItem>, onClick: (DramaItem) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        items.take(12).chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                row.forEach { item ->
                    AppCoverImage(
                        model = item.displayCoverUrl,
                        contentDescription = item.name,
                        modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(11.dp)).appSilentClickable { onClick(item) },
                        contentScale = ContentScale.Crop
                    )
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MiniDramaListSection(
    items: List<DramaItem>,
    onClick: (DramaItem) -> Unit,
    modifier: Modifier = Modifier.padding(horizontal = 20.dp)
) {
    Column(modifier) {
        items.take(10).forEachIndexed { index, item ->
            Row(
                Modifier.fillMaxWidth().appSilentClickable { onClick(item) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeColumnMediaCover(item, Modifier.size(44.dp), showState = false, shape = RoundedCornerShape(10.dp))
                Spacer(Modifier.width(10.dp))
                AppMediaTitle(
                    text = item.name.ifBlank { "未命名广播剧" },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "${item.dramaSeriesTotal} 集",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (index < items.take(10).lastIndex) HomeColumnDivider(Modifier.padding(start = 54.dp))
        }
    }
}

@Composable
private fun MagazineDramaSection(items: List<DramaItem>, onClick: (DramaItem) -> Unit) {
    if (items.isEmpty()) return
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = 10.dp
            val mainWidth = (maxWidth - gap) * 0.58f
            val height = mainWidth.coerceAtMost(210.dp)
            Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(gap)) {
                val first = items.first()
                Box(
                    Modifier.width(mainWidth).fillMaxHeight().clip(RoundedCornerShape(20.dp)).appSilentClickable { onClick(first) }
                ) {
                    AppCoverImage(first.displayCoverUrl, first.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    first.stateFlag?.trim()?.takeIf { it.isNotBlank() }?.let {
                        AppHomeStateBadge(it, Modifier.align(Alignment.TopEnd).padding(8.dp))
                    }
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(82.dp)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.scrim.copy(alpha = 0.76f))))
                    )
                    AppMediaTitle(
                        first.name.ifBlank { "未命名广播剧" },
                        modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.drop(1).take(2).forEach { item ->
                        Box(
                            Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).appSilentClickable { onClick(item) }
                        ) {
                            AppCoverImage(item.displayCoverUrl, item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            Box(
                                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(48.dp)
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f))))
                            )
                            AppMediaTitle(
                                item.name,
                                modifier = Modifier.align(Alignment.BottomStart).padding(9.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    repeat((2 - items.drop(1).take(2).size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (items.size > 3) MiniDramaListSection(items.drop(3), onClick, Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpotlightDramaSection(items: List<DramaItem>, onClick: (DramaItem) -> Unit) {
    val focusItems = items.take(6)
    if (focusItems.isEmpty()) return
    val pageCount = remember(focusItems.size) { if (focusItems.size <= 1) 1 else focusItems.size * 100 }
    val initial = remember(focusItems.size, pageCount) {
        if (focusItems.size <= 1) 0 else (pageCount / 2).let { it - it % focusItems.size }
    }
    val pagerState = rememberPagerState(initialPage = initial) { pageCount }
    LaunchedEffect(focusItems.size) {
        if (focusItems.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4_200L)
            pagerState.animateScrollToPage(pagerState.currentPage + 1, animationSpec = tween(420, easing = MiaoWuMotion.Standard))
        }
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth().height(190.dp)) { page ->
            val item = focusItems[page % focusItems.size]
            Surface(
                modifier = Modifier.fillMaxSize().appSilentClickable { onClick(item) },
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    HomeColumnMediaCover(item, Modifier.size(142.dp), showState = true, shape = RoundedCornerShape(18.dp))
                    Spacer(Modifier.width(15.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        AppMediaTitle(item.name.ifBlank { "未命名广播剧" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        item.synopsis?.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        AppSemanticMetadata(text = "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放")
                    }
                }
            }
        }
        AppHomePagerIndicator(
            total = focusItems.size,
            current = pagerState.currentPage % focusItems.size,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 10.dp),
            lightContent = false
        )
    }
}

@Composable
private fun LargeMediaGrid(items: List<DramaItem>, isComic: Boolean, onClick: (DramaItem) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.take(6).chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { item -> LargeMediaTile(item, isComic, Modifier.weight(1f)) { onClick(item) } }
                repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun LargeBookGrid(books: List<BookItem>, onClick: (BookItem) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        books.take(6).chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { book -> LargeBookTile(book, Modifier.weight(1f)) { onClick(book) } }
                repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun LargeMediaTile(item: DramaItem, isComic: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier.aspectRatio(MiaoWuPortraitCoverAspectRatio).clip(RoundedCornerShape(20.dp)).appSilentClickable { onClick() }
    ) {
        AppCoverImage(item.displayCoverUrl, item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        item.stateFlag?.trim()?.takeIf { it.isNotBlank() }?.let {
            AppHomeStateBadge(it, Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(94.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.scrim.copy(alpha = 0.78f))))
        )
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AppMediaTitle(
                item.name.ifBlank { if (isComic) "未命名漫画" else "未命名广播剧" },
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (isComic) "${item.dramaSeriesTotal} 话" else "${item.dramaSeriesTotal} 集",
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.80f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LargeBookTile(book: BookItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier.aspectRatio(MiaoWuPortraitCoverAspectRatio).clip(RoundedCornerShape(20.dp)).appSilentClickable { onClick() }
    ) {
        AppCoverImage(book.displayCoverUrl, book.bookName, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(94.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.scrim.copy(alpha = 0.78f))))
        )
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AppMediaTitle(book.bookName.ifBlank { "未命名小说" }, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
            Text(
                book.authorName.ifBlank { formatWordCount(book.wordCount) },
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.80f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PosterWallMedia(items: List<DramaItem>, onClick: (DramaItem) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        items.take(12).chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                row.forEach { item ->
                    AppCoverImage(
                        item.displayCoverUrl,
                        item.name,
                        Modifier.weight(1f).aspectRatio(MiaoWuPortraitCoverAspectRatio).clip(RoundedCornerShape(11.dp)).appSilentClickable { onClick(item) },
                        contentScale = ContentScale.Crop
                    )
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun PosterWallBook(books: List<BookItem>, onClick: (BookItem) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        books.take(12).chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                row.forEach { book ->
                    AppCoverImage(
                        book.displayCoverUrl,
                        book.bookName,
                        Modifier.weight(1f).aspectRatio(MiaoWuPortraitCoverAspectRatio).clip(RoundedCornerShape(11.dp)).appSilentClickable { onClick(book) },
                        contentScale = ContentScale.Crop
                    )
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MiniMediaList(
    items: List<DramaItem>,
    isComic: Boolean,
    onClick: (DramaItem) -> Unit,
    modifier: Modifier = Modifier.padding(horizontal = 20.dp)
) {
    Column(modifier) {
        items.take(10).forEachIndexed { index, item ->
            Row(Modifier.fillMaxWidth().appSilentClickable { onClick(item) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                HomeColumnMediaCover(item, Modifier.width(36.dp).height(50.dp), showState = false, shape = RoundedCornerShape(9.dp))
                Spacer(Modifier.width(10.dp))
                AppMediaTitle(
                    item.name.ifBlank { if (isComic) "未命名漫画" else "未命名广播剧" },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isComic) "${item.dramaSeriesTotal} 话" else "${item.dramaSeriesTotal} 集",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (index < items.take(10).lastIndex) HomeColumnDivider(Modifier.padding(start = 46.dp))
        }
    }
}

@Composable
private fun MiniBookList(
    books: List<BookItem>,
    onClick: (BookItem) -> Unit,
    modifier: Modifier = Modifier.padding(horizontal = 20.dp)
) {
    Column(modifier) {
        books.take(10).forEachIndexed { index, book ->
            Row(Modifier.fillMaxWidth().appSilentClickable { onClick(book) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                HomeColumnBookCover(book, Modifier.width(36.dp).height(50.dp), RoundedCornerShape(9.dp))
                Spacer(Modifier.width(10.dp))
                AppMediaTitle(
                    book.bookName.ifBlank { "未命名小说" },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    formatWordCount(book.wordCount),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (index < books.take(10).lastIndex) HomeColumnDivider(Modifier.padding(start = 46.dp))
        }
    }
}

@Composable
private fun MagazineMediaList(items: List<DramaItem>, isComic: Boolean, onClick: (DramaItem) -> Unit) {
    if (items.isEmpty()) return
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().height(202.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val first = items.first()
            Box(Modifier.weight(1.25f).fillMaxHeight().clip(RoundedCornerShape(20.dp)).appSilentClickable { onClick(first) }) {
                AppCoverImage(first.displayCoverUrl, first.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                first.stateFlag?.trim()?.takeIf { it.isNotBlank() }?.let {
                    AppHomeStateBadge(it, Modifier.align(Alignment.TopEnd).padding(8.dp))
                }
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(86.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.scrim.copy(alpha = 0.76f))))
                )
                Column(Modifier.align(Alignment.BottomStart).padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    AppMediaTitle(first.name, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(
                        if (isComic) "${first.dramaSeriesTotal} 话" else "${first.dramaSeriesTotal} 集",
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.80f)
                    )
                }
            }
            Column(Modifier.weight(0.85f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items.drop(1).take(2).forEach { item ->
                    Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).appSilentClickable { onClick(item) }) {
                        AppCoverImage(item.displayCoverUrl, item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(52.dp)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f))))
                        )
                        AppMediaTitle(item.name, Modifier.align(Alignment.BottomStart).padding(9.dp), MaterialTheme.typography.labelMedium, FontWeight.Bold, Color.White)
                    }
                }
                repeat((2 - items.drop(1).take(2).size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (items.size > 3) MiniMediaList(items.drop(3), isComic, onClick, Modifier.fillMaxWidth())
    }
}

@Composable
private fun MagazineBookList(books: List<BookItem>, onClick: (BookItem) -> Unit) {
    if (books.isEmpty()) return
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().height(202.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val first = books.first()
            Box(Modifier.weight(1.25f).fillMaxHeight().clip(RoundedCornerShape(20.dp)).appSilentClickable { onClick(first) }) {
                AppCoverImage(first.displayCoverUrl, first.bookName, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(86.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.scrim.copy(alpha = 0.76f))))
                )
                Column(Modifier.align(Alignment.BottomStart).padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    AppMediaTitle(first.bookName.ifBlank { "未命名小说" }, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(first.authorName.ifBlank { formatWordCount(first.wordCount) }, fontSize = 10.sp, color = Color.White.copy(alpha = 0.80f), maxLines = 1)
                }
            }
            Column(Modifier.weight(0.85f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                books.drop(1).take(2).forEach { book ->
                    Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).appSilentClickable { onClick(book) }) {
                        AppCoverImage(book.displayCoverUrl, book.bookName, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(52.dp)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f))))
                        )
                        AppMediaTitle(book.bookName.ifBlank { "未命名小说" }, Modifier.align(Alignment.BottomStart).padding(9.dp), MaterialTheme.typography.labelMedium, FontWeight.Bold, Color.White)
                    }
                }
                repeat((2 - books.drop(1).take(2).size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (books.size > 3) MiniBookList(books.drop(3), onClick, Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpotlightMediaList(items: List<DramaItem>, isComic: Boolean, onClick: (DramaItem) -> Unit) {
    val focusItems = items.take(6)
    if (focusItems.isEmpty()) return
    val pageCount = remember(focusItems.size) { if (focusItems.size <= 1) 1 else focusItems.size * 100 }
    val initial = remember(focusItems.size, pageCount) {
        if (focusItems.size <= 1) 0 else (pageCount / 2).let { it - it % focusItems.size }
    }
    val pagerState = rememberPagerState(initialPage = initial) { pageCount }
    LaunchedEffect(focusItems.size) {
        if (focusItems.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4_200L)
            pagerState.animateScrollToPage(pagerState.currentPage + 1, animationSpec = tween(420, easing = MiaoWuMotion.Standard))
        }
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth().height(190.dp)) { page ->
            val item = focusItems[page % focusItems.size]
            Surface(
                modifier = Modifier.fillMaxSize().appSilentClickable { onClick(item) },
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    HomeColumnMediaCover(
                        item,
                        Modifier.width(106.dp).fillMaxHeight(),
                        showState = true,
                        shape = RoundedCornerShape(17.dp)
                    )
                    Spacer(Modifier.width(15.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        AppMediaTitle(item.name.ifBlank { if (isComic) "未命名漫画" else "未命名广播剧" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        item.synopsis?.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        AppSemanticMetadata(text = if (isComic) "${item.dramaSeriesTotal} 话 · ${formatPlayNum(item.playNum)} 热度" else "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放")
                    }
                }
            }
        }
        AppHomePagerIndicator(focusItems.size, pagerState.currentPage % focusItems.size, Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 10.dp), false)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpotlightBookList(books: List<BookItem>, onClick: (BookItem) -> Unit) {
    val focusBooks = books.take(6)
    if (focusBooks.isEmpty()) return
    val pageCount = remember(focusBooks.size) { if (focusBooks.size <= 1) 1 else focusBooks.size * 100 }
    val initial = remember(focusBooks.size, pageCount) {
        if (focusBooks.size <= 1) 0 else (pageCount / 2).let { it - it % focusBooks.size }
    }
    val pagerState = rememberPagerState(initialPage = initial) { pageCount }
    LaunchedEffect(focusBooks.size) {
        if (focusBooks.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4_200L)
            pagerState.animateScrollToPage(pagerState.currentPage + 1, animationSpec = tween(420, easing = MiaoWuMotion.Standard))
        }
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth().height(190.dp)) { page ->
            val book = focusBooks[page % focusBooks.size]
            Surface(
                modifier = Modifier.fillMaxSize().appSilentClickable { onClick(book) },
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    HomeColumnBookCover(book, Modifier.width(106.dp).fillMaxHeight(), RoundedCornerShape(17.dp))
                    Spacer(Modifier.width(15.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        AppMediaTitle(book.bookName.ifBlank { "未命名小说" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (book.bookDesc.isNotBlank()) {
                            Text(book.bookDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        Text(book.authorName.ifBlank { book.categoryName }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        AppSemanticMetadata(text = "${formatWordCount(book.wordCount)} · ${formatPlayNum(book.visitCount)} 热度")
                    }
                }
            }
        }
        AppHomePagerIndicator(focusBooks.size, pagerState.currentPage % focusBooks.size, Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 10.dp), false)
    }
}

@Composable
private fun MediaSectionContent(items: List<DramaItem>, layout: String, isComic: Boolean, onClick: (DramaItem) -> Unit) {
    if (!isComic) {
        DramaSectionContent(items = items, layout = layout, onClick = onClick)
        return
    }
    when (layout) {
        "grid" -> MediaGrid(items, 2, isComic, onClick)
        "large_grid" -> LargeMediaGrid(items, isComic, onClick)
        "compact_grid" -> MediaGrid(items, 3, isComic, onClick)
        "poster_wall" -> PosterWallMedia(items, onClick)
        "two_row" -> TwoRowMedia(items, isComic, onClick)
        "text_list" -> TextMediaList(items, isComic, onClick)
        "mini_list" -> MiniMediaList(items, isComic, onClick)
        "magazine" -> MagazineMediaList(items, isComic, onClick)
        "spotlight" -> SpotlightMediaList(items, isComic, onClick)
        "list" -> Column(Modifier.padding(horizontal = 20.dp)) {
            items.take(10).forEach { item -> HomeColumnMediaListItem(item, isComic) { onClick(item) } }
        }
        "featured" -> FeaturedMediaList(items, isComic, onClick)
        "ranking" -> Column(Modifier.padding(horizontal = 20.dp)) {
            items.take(10).forEachIndexed { index, item ->
                RankingMediaItem(index + 1, item, isComic) { onClick(item) }
                if (index < items.take(10).lastIndex) HomeColumnDivider(Modifier.padding(start = 42.dp))
            }
        }
        else -> HomeHorizontalRail(itemSpacing = 12.dp, verticalPadding = 6.dp) {
            itemsIndexed(items, key = { index, item -> "media_${index}_${item.dramaId.ifBlank { "empty" }}" }) { _, item ->
                MediaColumnCard(item, showMeta = true, isComic = isComic) { onClick(item) }
            }
        }
    }
}

@Composable
private fun BookSectionContent(books: List<BookItem>, layout: String, onClick: (BookItem) -> Unit) {
    when (layout) {
        "grid" -> BookGrid(books, 2, onClick)
        "large_grid" -> LargeBookGrid(books, onClick)
        "compact_grid" -> BookGrid(books, 3, onClick)
        "poster_wall" -> PosterWallBook(books, onClick)
        "two_row" -> TwoRowBook(books, onClick)
        "text_list" -> TextBookList(books, onClick)
        "mini_list" -> MiniBookList(books, onClick)
        "magazine" -> MagazineBookList(books, onClick)
        "spotlight" -> SpotlightBookList(books, onClick)
        "list" -> Column(Modifier.padding(horizontal = 20.dp)) {
            books.take(10).forEach { book -> HomeColumnBookListItem(book) { onClick(book) } }
        }
        "featured" -> FeaturedBookList(books, onClick)
        "ranking" -> Column(Modifier.padding(horizontal = 20.dp)) {
            books.take(10).forEachIndexed { index, book ->
                RankingBookItem(index + 1, book) { onClick(book) }
                if (index < books.take(10).lastIndex) HomeColumnDivider(Modifier.padding(start = 42.dp))
            }
        }
        else -> HomeHorizontalRail(itemSpacing = 12.dp, verticalPadding = 6.dp) {
            itemsIndexed(books, key = { index, item -> "book_${index}_${item.bookId.ifBlank { "empty" }}" }) { _, book ->
                BookColumnCard(book) { onClick(book) }
            }
        }
    }
}

@Composable
private fun TwoRowMedia(items: List<DramaItem>, isComic: Boolean, onClick: (DramaItem) -> Unit) {
    HomeHorizontalRail(itemSpacing = 10.dp, verticalPadding = 4.dp) {
        itemsIndexed(items.take(12).chunked(2), key = { index, _ -> "media_two_row_$index" }) { _, group ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                group.forEach { item -> HomeColumnMediaTwoRowItem(item, isComic) { onClick(item) } }
            }
        }
    }
}

@Composable
private fun TwoRowBook(books: List<BookItem>, onClick: (BookItem) -> Unit) {
    HomeHorizontalRail(itemSpacing = 10.dp, verticalPadding = 4.dp) {
        itemsIndexed(books.take(12).chunked(2), key = { index, _ -> "book_two_row_$index" }) { _, group ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                group.forEach { book -> HomeColumnBookTwoRowItem(book) { onClick(book) } }
            }
        }
    }
}

@Composable
private fun TextMediaList(items: List<DramaItem>, isComic: Boolean, onClick: (DramaItem) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        items.take(12).forEachIndexed { index, item ->
            Row(Modifier.fillMaxWidth().appSilentClickable { onClick(item) }.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    AppMediaTitle(item.name.ifBlank { if (isComic) "未命名漫画" else "未命名广播剧" }, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (isComic) "${item.dramaSeriesTotal} 话 · ${formatPlayNum(item.playNum)} 热度" else "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(MiaoWuIcons.ChevronRight, null, Modifier.size(15.dp), MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
            }
            if (index < items.take(12).lastIndex) HomeColumnDivider(Modifier.padding(start = 16.dp))
        }
    }
}

@Composable
private fun TextBookList(books: List<BookItem>, onClick: (BookItem) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        books.take(12).forEachIndexed { index, book ->
            Row(Modifier.fillMaxWidth().appSilentClickable { onClick(book) }.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    AppMediaTitle(book.bookName.ifBlank { "未命名小说" }, fontWeight = FontWeight.SemiBold)
                    Text(
                        book.authorName.ifBlank { formatWordCount(book.wordCount) },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(MiaoWuIcons.ChevronRight, null, Modifier.size(15.dp), MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
            }
            if (index < books.take(12).lastIndex) HomeColumnDivider(Modifier.padding(start = 16.dp))
        }
    }
}

@Composable
private fun MediaGrid(items: List<DramaItem>, columns: Int, isComic: Boolean, onClick: (DramaItem) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(if (columns == 2) 16.dp else 14.dp)) {
        items.take(if (columns == 3) 9 else 6).chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(if (columns == 2) 12.dp else 10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { item ->
                    Box(Modifier.weight(1f)) {
                        if (columns == 2) MediaGridCard(item, isComic) { onClick(item) }
                        else MediaCompactGridCard(item, isComic) { onClick(item) }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun BookGrid(books: List<BookItem>, columns: Int, onClick: (BookItem) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(if (columns == 2) 16.dp else 14.dp)) {
        books.take(if (columns == 3) 9 else 6).chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(if (columns == 2) 12.dp else 10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { book ->
                    Box(Modifier.weight(1f)) {
                        if (columns == 2) BookGridCard(book) { onClick(book) }
                        else BookCompactGridCard(book) { onClick(book) }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun FeaturedMediaList(items: List<DramaItem>, isComic: Boolean, onClick: (DramaItem) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.firstOrNull()?.let { item ->
            Box(Modifier.fillMaxWidth().padding(horizontal = HomeSectionHorizontalInset)) {
                FeaturedMediaCard(item, isComic) { onClick(item) }
            }
        }
        if (items.size > 1) {
            HomeHorizontalRail(itemSpacing = 12.dp) {
                itemsIndexed(items.drop(1).take(8), key = { index, item -> "feature_media_${index}_${item.dramaId.ifBlank { "empty" }}" }) { _, item ->
                    MediaColumnCard(item, showMeta = true, isComic = isComic) { onClick(item) }
                }
            }
        }
    }
}

@Composable
private fun FeaturedBookList(books: List<BookItem>, onClick: (BookItem) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        books.firstOrNull()?.let { book ->
            Box(Modifier.fillMaxWidth().padding(horizontal = HomeSectionHorizontalInset)) {
                FeaturedBookCard(book) { onClick(book) }
            }
        }
        if (books.size > 1) {
            HomeHorizontalRail(itemSpacing = 12.dp) {
                itemsIndexed(books.drop(1).take(8), key = { index, item -> "feature_book_${index}_${item.bookId.ifBlank { "empty" }}" }) { _, book ->
                    BookColumnCard(book) { onClick(book) }
                }
            }
        }
    }
}

@Composable
private fun FeaturedMediaCard(item: DramaItem, isComic: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().appSilentClickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            HomeColumnMediaCover(
                item,
                Modifier.width(94.dp).height(132.dp),
                showState = true,
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                AppMediaTitle(item.name.ifBlank { if (isComic) "未命名漫画" else "未命名广播剧" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                item.synopsis?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                AppSemanticMetadata(text = if (isComic) "${item.dramaSeriesTotal} 话 · ${formatPlayNum(item.playNum)} 热度" else "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放")
            }
        }
    }
}

@Composable
private fun FeaturedBookCard(book: BookItem, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().appSilentClickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            HomeColumnBookCover(book, Modifier.width(94.dp).height(132.dp), RoundedCornerShape(16.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                AppMediaTitle(book.bookName.ifBlank { "未命名小说" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(book.authorName.ifBlank { book.categoryName }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (book.bookDesc.isNotBlank()) {
                    Text(book.bookDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                AppSemanticMetadata(text = "${formatWordCount(book.wordCount)} · ${formatPlayNum(book.visitCount)} 热度")
            }
        }
    }
}

@Composable
private fun RankingMediaItem(rank: Int, item: DramaItem, isComic: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().appSilentClickable { onClick() }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            rank.toString().padStart(2, '0'),
            modifier = Modifier.width(42.dp),
            fontSize = if (rank <= 3) 24.sp else 17.sp,
            lineHeight = 28.sp,
            color = rankSemanticColor(rank),
            fontWeight = if (rank <= 3) FontWeight.Black else FontWeight.Bold
        )
        HomeColumnMediaCover(
            item,
            Modifier.width(if (rank <= 3) 50.dp else 44.dp).height(if (rank <= 3) 70.dp else 62.dp),
            showState = false,
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AppMediaTitle(item.name.ifBlank { if (isComic) "未命名漫画" else "未命名广播剧" }, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), fontWeight = FontWeight.SemiBold)
            item.synopsis?.takeIf { it.isNotBlank() }?.let {
                Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            AppSemanticMetadata(text = if (isComic) "${item.dramaSeriesTotal} 话 · ${formatPlayNum(item.playNum)} 热度" else "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放")
        }
    }
}

@Composable
private fun RankingBookItem(rank: Int, book: BookItem, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().appSilentClickable { onClick() }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            rank.toString().padStart(2, '0'),
            modifier = Modifier.width(42.dp),
            fontSize = if (rank <= 3) 24.sp else 17.sp,
            lineHeight = 28.sp,
            color = rankSemanticColor(rank),
            fontWeight = if (rank <= 3) FontWeight.Black else FontWeight.Bold
        )
        HomeColumnBookCover(
            book,
            Modifier.width(if (rank <= 3) 50.dp else 44.dp).height(if (rank <= 3) 70.dp else 62.dp),
            RoundedCornerShape(12.dp)
        )
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AppMediaTitle(book.bookName.ifBlank { "未命名小说" }, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), fontWeight = FontWeight.SemiBold)
            Text(book.authorName.ifBlank { book.categoryName }, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            AppSemanticMetadata(text = "${formatWordCount(book.wordCount)} · ${formatPlayNum(book.visitCount)} 热度")
        }
    }
}

@Composable
private fun HomeColumnListPage(
    column: IndexColumn,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onDramaClick: (DramaItem) -> Unit,
    onComicClick: (DramaItem) -> Unit,
    onBookClick: (BookItem) -> Unit
) {
    val channel = column.homeChannel()
    val title = column.title ?: "栏目内容"
    val count = column.itemCount()

    AppScaffold(title = title, onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AppSectionHeader(title = "全部内容", subtitle = "共 $count 个条目")
            }
                when (channel) {
                    HomeChannel.Book -> {
                        val books = column.bookData.orEmpty()
                        if (books.isEmpty()) item { AppInlineEmptyState("该栏目暂无小说") }
                        else itemsIndexed(books, key = { index, item -> "column_book_${column.columnId}_${index}_${item.bookId.ifBlank { "empty" }}" }) { _, book -> RelatedBookItem(book = book, onClick = { onBookClick(book) }) }
                    }
                    HomeChannel.Comic -> {
                        val items = column.data.orEmpty()
                        if (items.isEmpty()) item { AppInlineEmptyState("该栏目暂无条目") }
                        else itemsIndexed(items, key = { index, item -> "column_comic_${column.columnId}_${index}_${item.dramaId.ifBlank { "empty" }}" }) { _, item ->
                            RelatedMediaItem(item = item, isComic = true, onClick = { onComicClick(item) })
                        }
                    }
                    HomeChannel.Drama -> {
                        val items = column.data.orEmpty()
                        if (items.isEmpty()) item { AppInlineEmptyState("该栏目暂无条目") }
                        else itemsIndexed(items, key = { index, item -> "column_drama_${column.columnId}_${index}_${item.dramaId.ifBlank { "empty" }}" }) { _, item ->
                            RelatedDramaItem(item = item, onClick = { onDramaClick(item) })
                        }
                    }
                }
            }
        }
    }

@Composable
private fun BannerJsonListPage(title: String, items: List<DramaItem>, isLoading: Boolean, error: String?, bottomContentPadding: Dp, onBack: () -> Unit, onItemClick: (DramaItem) -> Unit) {
    AppScaffold(title = title, onBack = onBack) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                isLoading -> AppLoadingState(Modifier.fillMaxSize())
                error != null -> AppErrorState(modifier = Modifier.fillMaxSize(), message = error, onRetry = {})
                else -> LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = bottomContentPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(items, key = { index, item -> "json_${index}_${item.dramaId.ifBlank { "empty" }}" }) { _, item ->
                        RelatedDramaItem(item = item, onClick = { onItemClick(item) })
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMessagePage(
    message: UserMessage?,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onAction: (UserMessage) -> Unit
) {
    AppScaffold(title = "系统消息", onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when {
                isLoading -> item { AppLoadingState(Modifier.fillMaxWidth().height(220.dp)) }
                error != null -> item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(18.dp))
                    }
                }
                message != null -> item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(message.title.ifBlank { "消息详情" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            if (!message.imageUrl.isNullOrBlank()) {
                                AppCoverImage(
                                    model = message.imageUrl,
                                    contentDescription = message.title,
                                    modifier = Modifier.fillMaxWidth().height(180.dp).clip(MaterialTheme.shapes.extraLarge),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Text(message.content.ifBlank { message.summary }, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            val hasAction = (message.actionType != "none" && message.actionValue.isNotBlank()) || !message.dramaId.isNullOrBlank()
                            if (hasAction) {
                                AppPrimaryButton(
                                    text = message.actionText.ifBlank { "立即查看" },
                                    onClick = { onAction(message) },
                                    modifier = Modifier.fillMaxWidth(),
                                    icon = MiaoWuIcons.OpenInNew
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSectionHeader(
    title: String,
    subtitle: String?,
    onSeeAll: (() -> Unit)?,
    modifier: Modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
) {
    AppHomeSectionHeader(title = title, subtitle = subtitle, onSeeAll = onSeeAll, modifier = modifier)
}

@Composable
private fun MediaColumnCard(
    item: DramaItem,
    showMeta: Boolean = true,
    isComic: Boolean = false,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.width(HomeColumnCardWidth).appSilentClickable { onClick() }) {
        HomeColumnMediaCover(
            item,
            Modifier.fillMaxWidth().aspectRatio(MiaoWuPortraitCoverAspectRatio),
            showState = true,
            shape = HomeColumnCoverShape
        )
        Spacer(Modifier.height(8.dp))
        AppMediaTitle(item.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        if (showMeta) {
            Spacer(Modifier.height(3.dp))
            Text(
                if (isComic) "${item.dramaSeriesTotal} 话" else "${formatPlayNum(item.playNum)} 播放",
                fontSize = 10.sp,
                lineHeight = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BookColumnCard(book: BookItem, onClick: () -> Unit) {
    Column(modifier = Modifier.width(HomeColumnCardWidth).appSilentClickable { onClick() }) {
        HomeColumnBookCover(book, Modifier.fillMaxWidth().aspectRatio(MiaoWuPortraitCoverAspectRatio), HomeColumnCoverShape)
        Spacer(Modifier.height(8.dp))
        AppMediaTitle(book.bookName.ifBlank { "未命名小说" }, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(3.dp))
        Text(
            book.authorName.ifBlank { formatWordCount(book.wordCount) },
            fontSize = 10.sp,
            lineHeight = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MediaGridCard(item: DramaItem, isComic: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().appSilentClickable { onClick() }) {
        HomeColumnMediaCover(
            item,
            Modifier.fillMaxWidth().aspectRatio(MiaoWuPortraitCoverAspectRatio),
            showState = true,
            shape = HomeColumnCoverShape
        )
        Spacer(Modifier.height(8.dp))
        AppMediaTitle(item.name.ifBlank { if (isComic) "未命名漫画" else "未命名广播剧" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(3.dp))
        Text(
            if (isComic) "${item.dramaSeriesTotal} 话 · ${formatPlayNum(item.playNum)} 热度" else "${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放",
            fontSize = 10.sp,
            lineHeight = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BookGridCard(book: BookItem, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().appSilentClickable { onClick() }) {
        HomeColumnBookCover(book, Modifier.fillMaxWidth().aspectRatio(MiaoWuPortraitCoverAspectRatio), HomeColumnCoverShape)
        Spacer(Modifier.height(8.dp))
        AppMediaTitle(book.bookName.ifBlank { "未命名小说" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(3.dp))
        Text(
            book.authorName.ifBlank { formatWordCount(book.wordCount) },
            fontSize = 10.sp,
            lineHeight = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


@Composable
private fun MediaCompactGridCard(item: DramaItem, isComic: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().appSilentClickable(onClick = onClick)) {
        HomeColumnMediaCover(
            item,
            Modifier.fillMaxWidth().aspectRatio(MiaoWuPortraitCoverAspectRatio),
            showState = false,
            shape = HomeColumnCompactCoverShape
        )
        Spacer(Modifier.height(6.dp))
        AppMediaTitle(
            item.name.ifBlank { if (isComic) "未命名漫画" else "未命名广播剧" },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun BookCompactGridCard(book: BookItem, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().appSilentClickable(onClick = onClick)) {
        HomeColumnBookCover(book, Modifier.fillMaxWidth().aspectRatio(MiaoWuPortraitCoverAspectRatio), HomeColumnCompactCoverShape)
        Spacer(Modifier.height(6.dp))
        AppMediaTitle(book.bookName.ifBlank { "未命名小说" }, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun RelatedMediaItem(item: DramaItem, isComic: Boolean, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().appSilentClickable { onClick() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        AppCoverImage(model = item.displayCoverUrl, contentDescription = item.name, modifier = Modifier.width(78.dp).aspectRatio(MiaoWuPortraitCoverAspectRatio).clip(HomeCoverShape), contentScale = ContentScale.Crop)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AutoScrollingHomeTitle(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                height = 24.dp
            )
            if (!item.synopsis.isNullOrBlank()) Text(item.synopsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            AppSemanticMetadata(text = if (isComic) "共 ${item.dramaSeriesTotal} 话 · ${formatPlayNum(item.playNum)} 热度" else "共 ${item.dramaSeriesTotal} 集 · ${formatPlayNum(item.playNum)} 播放")
        }
    }
}

@Composable
private fun RelatedBookItem(book: BookItem, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().appSilentClickable { onClick() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        AppCoverImage(model = book.displayCoverUrl, contentDescription = book.bookName, modifier = Modifier.width(78.dp).aspectRatio(MiaoWuPortraitCoverAspectRatio).clip(HomeCoverShape), contentScale = ContentScale.Crop)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AutoScrollingHomeTitle(
                text = book.bookName.ifBlank { "未命名小说" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                height = 24.dp
            )
            Text(book.authorName.ifBlank { book.categoryName }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (book.bookDesc.isNotBlank()) Text(book.bookDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            AppSemanticMetadata(text = "${formatWordCount(book.wordCount)} · ${formatPlayNum(book.visitCount)} 热度")
        }
    }
}

private fun formatPlayNum(num: Long): String {
    return when {
        num >= 100_000_000 -> "${num / 100_000_000}亿"
        num >= 10_000 -> String.format("%.1f万", num / 10_000.0)
        else -> num.toString()
    }
}

private fun formatWordCount(num: Long): String {
    return when {
        num <= 0L -> "字数未知"
        num >= 10_000 -> String.format("%.1f万字", num / 10_000.0)
        else -> "${num}字"
    }
}
