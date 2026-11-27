package com.miaowufm.player.ui.list

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.miaowufm.player.data.model.CommunityPost
import com.miaowufm.player.data.model.CommunityConfigData
import com.miaowufm.player.data.model.CommunityBanner
import com.miaowufm.player.data.model.CommunityCategory
import com.miaowufm.player.data.model.CommunityHotTopic
import com.miaowufm.player.data.model.CommunityReply
import com.miaowufm.player.data.model.CommunityTopic
import com.miaowufm.player.data.model.CommunityUserTopic
import com.miaowufm.player.data.model.CommunityUserSummary
import com.miaowufm.player.ui.CommunityUiState
import com.miaowufm.player.ui.CommunityUploadInput
import com.miaowufm.player.ui.MainViewModel
import com.miaowufm.player.ui.SearchTarget
import com.miaowufm.player.ui.common.AppAlertDialog
import com.miaowufm.player.ui.common.AppDialogButtonRow
import com.miaowufm.player.ui.common.AppGlobalDialog
import com.miaowufm.player.ui.common.AppInlineEmptyState
import com.miaowufm.player.ui.common.AppInlineErrorState
import com.miaowufm.player.ui.common.AppSearchEmptyState
import com.miaowufm.player.ui.common.AppMediaCover
import com.miaowufm.player.ui.common.AppMediaTitle
import com.miaowufm.player.ui.common.AppPageHeader
import com.miaowufm.player.ui.common.AppPullRefreshBox
import com.miaowufm.player.ui.common.AppPageCoverHost
import com.miaowufm.player.ui.common.AppPrimaryTextTabs
import com.miaowufm.player.ui.common.AppSectionHeader
import com.miaowufm.player.ui.common.AppScrollablePrimaryTextTabs
import com.miaowufm.player.ui.common.AppTextField
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuLoadingIndicator
import com.miaowufm.player.ui.common.MiaoWuScreenBackground
import com.miaowufm.player.ui.common.appSilentClickable
import com.miaowufm.player.ui.common.appInputContainerColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FoxCardShape = RoundedCornerShape(16.dp)
// Community uses the same classic-red brand accent and selected state as the rest of the app.
private val FoxBrand: Color @Composable get() = Color(0xFFE53935)
private val FoxBrandSoft: Color @Composable get() = FoxBrand.copy(alpha = 0.11f)
private val FoxInk: Color @Composable get() = MaterialTheme.colorScheme.onSurface
private val FoxMuted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val FoxLine: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant
private val FoxPage: Color @Composable get() = MaterialTheme.colorScheme.background
private val FoxSoft: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh
private val FoxSurface: Color @Composable get() = MaterialTheme.colorScheme.surface
private val FoxCoral: Color @Composable get() = FoxBrand
private const val CommunityMaxAvatarUploadBytes = 3 * 1024 * 1024
private const val CommunityMaxCoverUploadBytes = 8 * 1024 * 1024

private fun launchCommunityPostShare(context: Context, post: CommunityPost) {
    val text = buildString {
        append("喵呜FM社区")
        if (post.topicName.isNotBlank()) append(" · ").append(post.topicName)
        append("\n")
        if (post.title.isNotBlank()) append(post.title).append("\n")
        append(post.content)
        if (post.linkedTitle.isNotBlank()) append("\n关联作品：").append(post.linkedTitle)
    }.trim()
    runCatching {
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }, "分享帖子"))
    }
}

private fun readCommunityImageBytes(context: Context, uri: Uri, maxBytes: Int, label: String): ByteArray {
    val resolver = context.contentResolver
    resolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
        if (descriptor.length > maxBytes) {
            throw IllegalArgumentException("${label}不能超过 ${maxBytes / 1024 / 1024}MB")
        }
    }
    val output = ByteArrayOutputStream()
    resolver.openInputStream(uri)?.use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("${label}不能超过 ${maxBytes / 1024 / 1024}MB")
            }
            output.write(buffer, 0, read)
        }
    } ?: throw IllegalArgumentException("无法读取图片，请重新选择")
    return output.toByteArray()
}

private fun readCommunityAvatarBytes(context: Context, uri: Uri): ByteArray =
    readCommunityImageBytes(context, uri, CommunityMaxAvatarUploadBytes, "头像")

private data class CommunityAssociationCandidate(
    val id: String,
    val title: String,
    val coverUrl: String?,
    val subtitle: String
)

@Composable
fun FoxHubScreen(
    viewModel: MainViewModel,
    onMessages: () -> Unit,
    onRequireLogin: () -> Unit,
    onOpenMine: () -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenLinkedContent: (String, String) -> Unit,
    initialGroupId: String? = null,
    onInitialGroupHandled: () -> Unit = {},
    bottomContentPadding: Dp = 126.dp
) {
    val state by viewModel.communityState.collectAsStateWithLifecycle()
    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showPublisher by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showAllGroups by remember { mutableStateOf(false) }
    var showAllTopics by remember { mutableStateOf(false) }
    var publisherTopic by remember { mutableStateOf<String?>(null) }
    var selectedGroup by remember { mutableStateOf<CommunityTopic?>(null) }
    var memberGroup by remember { mutableStateOf<CommunityTopic?>(null) }
    var postPendingDelete by remember { mutableStateOf<CommunityPost?>(null) }
    fun shareCommunityPost(postId: String) {
        viewModel.shareCommunityPost(postId)
        val post = (listOfNotNull(state.selectedPost) + state.posts + state.searchPosts + state.selectedUserPosts)
            .firstOrNull { it.id == postId }
        if (post != null) launchCommunityPostShare(context, post)
    }
    val shouldLoadMore by remember(listState, state.posts.size, state.total) {
        derivedStateOf {
            val visible = listState.layoutInfo.visibleItemsInfo
            visible.isNotEmpty() &&
                visible.last().index >= listState.layoutInfo.totalItemsCount - 4 &&
                state.posts.size.toLong() < state.total
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadCommunityConfig()
        if (state.posts.isEmpty() && state.error == null) viewModel.loadCommunity(refresh = true)
    }
    // Message-center actions can deep-link into a user-created circle.  Keep
    // this as an input event rather than baking navigation into the community
    // state, so a back action never re-opens the same circle indefinitely.
    LaunchedEffect(initialGroupId, state.config.groups, state.topics) {
        val groupId = initialGroupId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val group = (state.config.groups + state.topics).firstOrNull { it.id == groupId }
        if (group != null) {
            selectedGroup = group
            viewModel.loadCommunity(refresh = true, scope = "recommend", topic = group.id)
            onInitialGroupHandled()
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadCommunity(refresh = false)
    }

    MiaoWuScreenBackground {
        Box(Modifier.fillMaxSize()) {
            Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                FoxHubHeader(
                    selectedScope = state.scope,
                    unreadMessageCount = profile.unreadMessageCount,
                    onScopeSelected = { scope ->
                        if (scope == "following" && !profile.isCloudLoggedIn) onRequireLogin()
                        else viewModel.loadCommunity(refresh = true, scope = scope)
                    },
                    onSearch = { showSearch = true },
                    onMessages = onMessages,
                    onOpenMine = onOpenMine,
                    onCreate = {
                        if (profile.isCloudLoggedIn) showPublisher = true else onRequireLogin()
                    }
                )
            }
        ) { padding ->
            AppPullRefreshBox(
                refreshing = state.isRefreshing,
                onRefresh = { viewModel.loadCommunity(refresh = true) },
                modifier = Modifier.fillMaxSize().padding(padding)
            ) {
                when {
                    state.isLoading && state.posts.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        MiaoWuLoadingIndicator()
                    }
                    state.error != null && state.posts.isEmpty() -> Box(
                        Modifier.fillMaxSize().padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AppInlineErrorState(
                            message = state.error ?: "社区加载失败",
                            onRetry = { viewModel.loadCommunity(refresh = true) }
                        )
                    }
                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 0.dp, bottom = bottomContentPadding),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        item(key = "fox_topics") {
                            FoxCommunityDiscoveryHeader(
                                topics = state.config.groups.ifEmpty { state.topics },
                                config = state.config,
                                onOpenGroup = { topic ->
                                    selectedGroup = topic
                                    viewModel.loadCommunity(refresh = true, scope = "recommend", topic = topic.id)
                                },
                                onOpenTopic = { hotTopic ->
                                    if (hotTopic.kind.equals("user", true)) {
                                        val group = (state.config.groups + state.topics).firstOrNull { it.id == hotTopic.groupId }
                                        if (group != null) {
                                            selectedGroup = group
                                            viewModel.loadCommunity(refresh = true, scope = "recommend", topic = group.id, tag = hotTopic.id)
                                        }
                                    } else {
                                        showSearch = true
                                        viewModel.searchCommunity(hotTopic.title)
                                    }
                                },
                                onAllGroups = { showAllGroups = true },
                                onAllTopics = { showAllTopics = true },
                                onBanner = { type, value ->
                                    when (type.lowercase()) {
                                        "group", "topic" -> (state.config.groups + state.topics).firstOrNull { it.id == value }?.let { group ->
                                            selectedGroup = group
                                            viewModel.loadCommunity(refresh = true, topic = group.id)
                                        }
                                        "search" -> { showSearch = true; viewModel.searchCommunity(value) }
                                        else -> if (value.isNotBlank()) { showSearch = true; viewModel.searchCommunity(value) }
                                    }
                                }
                            )
                        }
                        item(key = "fox_channels") {
                            FoxTopicRail(
                                topics = state.config.groups.ifEmpty { state.topics },
                                selectedTopic = state.selectedTopic,
                                onSelected = { viewModel.loadCommunity(refresh = true, topic = it) }
                            )
                        }
                        if (state.keyword.isNotBlank()) {
                            item(key = "community_search_status") {
                                Surface(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                                    shape = CircleShape,
                                    color = FoxBrandSoft
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("社区搜索：${state.keyword}", Modifier.weight(1f), color = FoxBrand)
                                        Text(
                                            "清除",
                                            Modifier.appSilentClickable { viewModel.loadCommunity(refresh = true, keyword = "") }.padding(4.dp),
                                            color = FoxBrand,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        if (state.scope == "following" && state.posts.isEmpty()) {
                            item {
                                FoxEmptyCommunity(
                                    title = "关注页还没有动态",
                                    message = "在推荐页关注喜欢的喵友，他们的新帖子会出现在这里。",
                                    actionText = "去看看推荐",
                                    onAction = { viewModel.loadCommunity(refresh = true, scope = "recommend") }
                                )
                            }
                        } else if (state.posts.isEmpty()) {
                            item {
                                FoxEmptyCommunity(
                                    title = "这个话题还没有帖子",
                                    message = "分享正在听的作品、角色感受或创作灵感，成为第一个发帖的人。",
                                    actionText = if (profile.isCloudLoggedIn) "发布第一帖" else "登录后发帖",
                                    onAction = { if (profile.isCloudLoggedIn) showPublisher = true else onRequireLogin() }
                                )
                            }
                        } else {
                            items(state.posts, key = { it.id }) { post ->
                                FoxPostCard(
                                    post = post,
                                    onOpen = { viewModel.loadCommunityPost(post.id) },
                                    onLike = { viewModel.toggleCommunityLike(post.id) },
                                    onReply = { viewModel.loadCommunityPost(post.id) },
                                    onFollow = { viewModel.toggleCommunityFollow(post.userId) },
                                    onOpenUser = onOpenUser,
                                    onDelete = { postPendingDelete = post },
                                    onOpenLinkedContent = onOpenLinkedContent,
                                     onBookmark = { viewModel.toggleCommunityBookmark(post.id) },
                                      onShare = { shareCommunityPost(post.id) },
                                     onReport = { reason, detail -> viewModel.reportCommunityContent("post", post.id, reason, detail) {} },
                                     onEdit = if (post.isOwn) { { viewModel.loadCommunityPost(post.id) } } else null
                                )
                            }
                        }
                        if (state.isLoadingMore) item {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                MiaoWuLoadingIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (showPublisher) {
        FoxPublisherDialog(
            viewModel = viewModel,
            topics = state.config.groups.ifEmpty { state.topics },
            config = state.config,
            initialTopic = publisherTopic,
            isSubmitting = state.isSubmitting,
            onDismiss = { if (!state.isSubmitting) { showPublisher = false; publisherTopic = null } },
            onPublish = { title, content, topic, uploads, tags, declaration, linkedType, linkedId, linkedTitle, linkedCover ->
                viewModel.publishCommunityPostV2(title, content, topic, uploads, tags, declaration, linkedType, linkedId, linkedTitle, linkedCover) { success ->
                    if (success) showPublisher = false
                }
            }
        )
    }

    if (showSearch) {
        Dialog(onDismissRequest = { showSearch = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            CommunitySearchPage(
                viewModel = viewModel,
                onDismiss = { showSearch = false; viewModel.clearCommunitySearch() },
                 onOpenUser = onOpenUser,
                 onOpenPost = viewModel::loadCommunityPost,
                 onOpenLinkedContent = onOpenLinkedContent,
                 onShare = ::shareCommunityPost,
                 onOpenGroup = { topic ->
                    showSearch = false
                    selectedGroup = topic
                    viewModel.loadCommunity(refresh = true, scope = "recommend", topic = topic.id)
                }
            )
        }
    }

    if (showAllGroups) {
        Dialog(onDismissRequest = { showAllGroups = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            CommunityBrowserPage(
                title = "全部圈子",
                groups = state.config.groups.ifEmpty { state.topics },
                categories = state.config.categories,
                onBack = { showAllGroups = false },
                onOpen = { group -> showAllGroups = false; selectedGroup = group; viewModel.loadCommunity(refresh = true, topic = group.id) }
            )
        }
    }
    if (showAllTopics) {
        Dialog(onDismissRequest = { showAllTopics = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            CommunityTopicsBrowserPage(
                title = "全部话题",
                topics = communityHotTopics(state.config, state.config.groups.ifEmpty { state.topics }),
                groups = state.config.groups.ifEmpty { state.topics },
                onBack = { showAllTopics = false },
                onReport = { topicId, reason -> viewModel.reportCommunityContent("topic", topicId, reason, "") {} },
                onOpen = { hotTopic, group ->
                    showAllTopics = false
                    val isUserTopic = hotTopic.kind.equals("user", true)
                    val keyword = hotTopic.title.removePrefix("#").trim()
                    if (group != null) {
                        selectedGroup = group
                        viewModel.loadCommunity(
                            refresh = true,
                            topic = group.id,
                            tag = hotTopic.id.takeIf { isUserTopic },
                            keyword = keyword.takeUnless { isUserTopic }.orEmpty()
                        )
                    } else {
                        showSearch = true
                        viewModel.searchCommunity(keyword)
                    }
                }
            )
        }
    }

    selectedGroup?.let { group ->
        Dialog(onDismissRequest = {
            selectedGroup = null
            viewModel.loadCommunity(refresh = true, scope = "recommend", topic = "recommend")
        }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            CommunityGroupPage(
                group = group,
                state = state,
                bottomContentPadding = bottomContentPadding,
                onBack = {
                    selectedGroup = null
                    viewModel.loadCommunity(refresh = true, scope = "recommend", topic = "recommend")
                },
                onRefresh = { viewModel.loadCommunity(refresh = true, scope = "recommend", topic = group.id) },
                onLoad = { sort, featured, tag -> viewModel.loadCommunity(refresh = true, scope = "recommend", topic = group.id, sort = sort, featured = featured, tag = tag) },
                onOpenPost = viewModel::loadCommunityPost,
                onLike = viewModel::toggleCommunityLike,
                onReply = viewModel::loadCommunityPost,
                onFollow = viewModel::toggleCommunityFollow,
                onOpenUser = onOpenUser,
                isOwner = profile.user?.userId?.let { it == group.ownerId } == true,
                onDelete = { postPendingDelete = it },
                onPublish = { publisherTopic = group.id; showPublisher = true },
                onToggleJoin = { done -> viewModel.toggleCommunityGroupJoin(group.id) { result -> done(result?.joined, result?.memberCount) } },
                onOpenMembers = {
                    memberGroup = group
                    viewModel.loadCommunityGroupMembers(group.id)
                },
                onOpenLinkedContent = onOpenLinkedContent,
                onBookmark = viewModel::toggleCommunityBookmark,
                 onShare = ::shareCommunityPost,
                onReportPost = { postId, reason -> viewModel.reportCommunityContent("post", postId, reason, "") {} },
                onReport = { reason, detail -> viewModel.reportCommunityContent("group", group.id, reason, detail) {} }
            )
        }
    }

    memberGroup?.let { group ->
        Dialog(
            onDismissRequest = { memberGroup = null; viewModel.clearCommunityGroupMembers() },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            CommunityGroupMembersPage(
                group = group,
                state = state,
                onBack = { memberGroup = null; viewModel.clearCommunityGroupMembers() },
                onRetry = { viewModel.loadCommunityGroupMembers(group.id) },
                onLoadMore = { viewModel.loadMoreCommunityGroupMembers(group.id) },
                onOpenUser = onOpenUser,
                onFollow = viewModel::toggleCommunityFollow
            )
        }
    }

    state.selectedPost?.let { post ->
        FoxPostDetailDialog(
            post = post,
            isLoading = state.detailLoading,
            onDismiss = viewModel::closeCommunityPost,
            onLike = { viewModel.toggleCommunityLike(post.id) },
            onFollow = { viewModel.toggleCommunityFollow(post.userId) },
            onOpenUser = onOpenUser,
            onReply = { text, done -> viewModel.replyCommunityPost(post.id, text, done) },
            onReplyTo = { text, parentReplyId, replyToUserId, replyToNickname, done ->
                viewModel.replyCommunityPost(post.id, text, parentReplyId, replyToUserId, replyToNickname, done)
            },
            onEditPost = { title, content, done -> viewModel.updateCommunityPost(post, title, content, done) },
            onDeletePost = { postPendingDelete = post },
             onDeleteReply = viewModel::deleteCommunityReply,
             onLikeReply = viewModel::toggleCommunityReplyLike,
             onEditReply = { reply, content, done -> viewModel.updateCommunityReply(reply, content, done) },
            onReportReply = { replyId, reason -> viewModel.reportCommunityContent("reply", replyId, reason, "") {} },
            onOpenLinkedContent = onOpenLinkedContent,
            onOpenGroup = { topicId ->
                state.topics.firstOrNull { it.id == topicId }?.let { group ->
                    viewModel.closeCommunityPost()
                    selectedGroup = group
                    viewModel.loadCommunity(refresh = true, scope = "recommend", topic = group.id)
                }
            },
            onBookmark = { viewModel.toggleCommunityBookmark(post.id) },
             onShare = { shareCommunityPost(post.id) },
            onReport = { reason, detail -> viewModel.reportCommunityContent("post", post.id, reason, detail) {} }
        )
    }

    postPendingDelete?.let { post ->
        AppAlertDialog(
            onDismissRequest = { postPendingDelete = null },
            title = { Text("删除帖子") },
            text = { Text("确定删除这条社区帖子吗？删除后其他人将无法再查看。") },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "删除",
                    dismissText = "取消",
                    onConfirm = {
                        postPendingDelete = null
                        viewModel.deleteCommunityPost(post.id)
                    },
                    onDismiss = { postPendingDelete = null }
                )
            },
            dismissButton = { }
        )
    }
}

@Composable
private fun FoxHubHeader(
    selectedScope: String,
    unreadMessageCount: Int,
    onScopeSelected: (String) -> Unit,
    onSearch: () -> Unit,
    onMessages: () -> Unit,
    onOpenMine: () -> Unit,
    onCreate: () -> Unit
) {
    val selectedRecommend = selectedScope != "following"
    Row(
        modifier = Modifier.fillMaxWidth().background(FoxPage).statusBarsPadding().height(56.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("社区", fontSize = 21.sp, color = if (selectedRecommend) FoxBrand else FoxInk, fontWeight = FontWeight.Bold,
            modifier = Modifier.appSilentClickable { onScopeSelected("recommend") })
        Spacer(Modifier.width(16.dp))
        Text("关注", fontSize = 15.sp, color = if (!selectedRecommend) FoxBrand else FoxMuted,
            fontWeight = if (!selectedRecommend) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.appSilentClickable { onScopeSelected("following") })
        Spacer(Modifier.weight(1f))
        FoxCircleAction(MiaoWuIcons.Person, "我的社区主页", onOpenMine, size = 34.dp, iconSize = 18.dp, showContainer = false)
        Spacer(Modifier.width(2.dp))
        FoxCircleAction(MiaoWuIcons.Email, "消息", onMessages, unreadMessageCount, size = 34.dp, iconSize = 18.dp, showContainer = false)
        Spacer(Modifier.width(6.dp))
        FoxCircleAction(MiaoWuIcons.Search, "搜索", onSearch, size = 34.dp, iconSize = 18.dp, showContainer = false)
        Spacer(Modifier.width(7.dp))
        Surface(
            modifier = Modifier.size(34.dp).appSilentClickable(onClick = onCreate),
            shape = CircleShape,
            color = FoxBrand
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(MiaoWuIcons.Add, "发布帖子", Modifier.size(20.dp), Color.White) }
        }
    }
}

@Composable
private fun FoxCircleAction(icon: Int, description: String, onClick: () -> Unit, badgeCount: Int = 0, size: Dp = 42.dp, iconSize: Dp = 20.dp, showContainer: Boolean = true) {
    Surface(
        modifier = Modifier.size(size).appSilentClickable(onClick = onClick),
        shape = CircleShape,
        color = if (showContainer) FoxSurface else Color.Transparent,
        border = if (showContainer) BorderStroke(1.dp, FoxLine) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, description, Modifier.size(iconSize), FoxInk)
            if (badgeCount > 0) {
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).size(8.dp),
                    shape = CircleShape,
                    color = FoxBrand,
                    border = BorderStroke(1.dp, FoxSurface)
                ) {}
            }
        }
    }
}

@Composable
private fun FoxCommunityDiscoveryHeader(
    topics: List<CommunityTopic>,
    config: CommunityConfigData,
    onOpenGroup: (CommunityTopic) -> Unit,
    onOpenTopic: (CommunityHotTopic) -> Unit,
    onAllGroups: () -> Unit,
    onAllTopics: () -> Unit,
    onBanner: (String, String) -> Unit
) {
    val groups = topics.filterNot { it.id == "recommend" }
    val hotTopics = communityHotTopics(config, groups)
    val banner = config.banners.firstOrNull() ?: CommunityBanner(
        id = "fallback_welcome",
        title = "社区活动",
        subtitle = "分享正在听的作品，认识更多同好",
        accent = "red",
        actionType = "group",
        actionValue = groups.firstOrNull()?.id.orEmpty()
    )
    Column(
        Modifier
            .fillMaxWidth()
            .background(FoxPage)
            .padding(top = 4.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            LazyRow(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(groups, key = { "group_${it.id}" }) { group ->
                    Column(
                        modifier = Modifier.width(56.dp).appSilentClickable { onOpenGroup(group) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(communityAccentBrush(group.accent)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!group.coverUrl.isNullOrBlank()) AsyncImage(group.coverUrl, group.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else Icon(foxTopicIcon(group), null, Modifier.size(22.dp), Color.White)
                        }
                        Text(group.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 10.sp, color = FoxInk, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Column(
                Modifier.width(56.dp).appSilentClickable(onClick = onAllGroups).padding(end = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(Modifier.size(48.dp), RoundedCornerShape(10.dp), FoxBrandSoft) {
                    Box(contentAlignment = Alignment.Center) { Text("ALL", color = FoxBrand, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(5.dp))
                Text("更多", fontSize = 10.sp, color = FoxInk, fontWeight = FontWeight.Medium)
            }
        }
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(72.dp)
                .clip(RoundedCornerShape(12.dp)).background(communityAccentBrush(banner.accent))
                .appSilentClickable { onBanner(banner.actionType, banner.actionValue) }
        ) {
            if (banner.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = banner.imageUrl,
                    contentDescription = banner.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.horizontalGradient(
                            0f to Color.Black.copy(alpha = 0.42f),
                            0.56f to Color.Black.copy(alpha = 0.08f),
                            1f to Color.Transparent
                        )
                    )
                )
            }
            Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(banner.title.ifBlank { "社区活动" }, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(banner.subtitle.ifBlank { "分享你的声音，认识更多同好" }, color = Color.White.copy(alpha = 0.86f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(MiaoWuIcons.Campaign, null, Modifier.align(Alignment.CenterEnd).padding(end = 16.dp).size(30.dp), Color.White.copy(alpha = 0.28f))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("HOT TOPICS", color = FoxMuted.copy(alpha = 0.74f), fontSize = 9.sp, letterSpacing = 1.1.sp, fontWeight = FontWeight.Medium)
                Text("热议话题", color = FoxInk, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Text("更多 〉", color = FoxBrand, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.appSilentClickable(onClick = onAllTopics).padding(4.dp))
        }
        Surface(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(14.dp),
            color = FoxBrandSoft
        ) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                hotTopics.chunked(2).forEach { rowTopics ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        rowTopics.forEach { topic ->
                            Row(
                                Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(8.dp)).appSilentClickable { onOpenTopic(topic) }
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(Modifier.size(22.dp), CircleShape, color = FoxSurface) {
                                    Box(contentAlignment = Alignment.Center) { Icon(MiaoWuIcons.Comment, null, Modifier.size(13.dp), FoxBrand) }
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(topic.title, Modifier.weight(1f), color = FoxInk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (rowTopics.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun communityAccentBrush(accent: String): Brush {
    val customColors = accent.split(',').mapNotNull { value ->
        value.trim().takeIf { it.startsWith("#") }?.let { hex -> runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull() }
    }
    val colors = if (customColors.isNotEmpty()) {
        if (customColors.size == 1) listOf(customColors.first(), customColors.first().copy(alpha = 0.72f)) else customColors.take(2)
    } else when (accent) {
        "purple" -> listOf(Color(0xFF6F4CC1), Color(0xFFA58AEF))
        "blue" -> listOf(Color(0xFF4355C8), Color(0xFF7E9BFF))
        "indigo" -> listOf(Color(0xFF27376D), Color(0xFF6D83DB))
        "pink" -> listOf(Color(0xFFB94C86), Color(0xFFFF9DC9))
        "cyan" -> listOf(Color(0xFF087F9B), Color(0xFF63D2DF))
        "green" -> listOf(Color(0xFF287A4D), Color(0xFF7CCF9D))
        "amber" -> listOf(Color(0xFFA96527), Color(0xFFFFC978))
        "teal" -> listOf(Color(0xFF167D78), Color(0xFF67CFC4))
        "orange" -> listOf(Color(0xFFB9513B), Color(0xFFFF9977))
        "red" -> listOf(Color(0xFFC62828), Color(0xFFF25B54))
        else -> listOf(Color(0xFFC62828), Color(0xFFF25B54))
    }
    return Brush.linearGradient(colors)
}

private fun communityHotTopics(config: CommunityConfigData, groups: List<CommunityTopic>): List<CommunityHotTopic> {
    val createdTopics = config.userTopics.map { topic ->
        CommunityHotTopic(
            id = topic.id,
            title = "#${topic.name}",
            subtitle = topic.description.ifBlank { groups.firstOrNull { it.id == topic.groupId }?.name.orEmpty() },
            groupId = topic.groupId,
            kind = "user",
            active = topic.status == "visible"
        )
    }
    if (config.hotTopics.isNotEmpty()) {
        // Reserve a few discovery slots for community-created topics even
        // when the operator has a full editorial list configured.
        return (config.hotTopics.take(8) + createdTopics + config.hotTopics.drop(8))
            .distinctBy { it.id }
            .take(12)
    }
    // Even when the operator has not configured editorial hot topics, user-
    // created topics must remain discoverable instead of disappearing from
    // the "全部话题" entry until the next server seed is added.
    val fallbackTopics = groups.filterNot { it.id == "recommend" }.map { group ->
        CommunityHotTopic(
            id = "fallback_${group.id}",
            title = "${group.name}聊点什么",
            subtitle = group.description.ifBlank { "进入圈子和同好聊聊" },
            groupId = group.id,
            kind = "discussion",
            active = true
        )
    }
    return (createdTopics + fallbackTopics).distinctBy { it.id }.take(12)
}

@Composable
private fun CommunityBrowserPage(
    title: String,
    groups: List<CommunityTopic>,
    categories: List<CommunityCategory>,
    onBack: () -> Unit,
    onOpen: (CommunityTopic) -> Unit
) {
    Box(Modifier.fillMaxSize().background(FoxPage)) {
        Scaffold(containerColor = FoxPage, topBar = {
            AppPageHeader(
                title = title.replace("小组", "圈子"),
                subtitle = "浏览兴趣圈子，找到属于你的同好圈",
                modifier = Modifier.padding(horizontal = 18.dp),
                onBack = onBack
            )
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                val sections = if (categories.isEmpty()) {
                    listOf("人气圈子" to groups)
                } else {
                    val configured = categories.sortedBy { it.sort }.map { category ->
                        category.name to groups.filter { group -> group.category == category.id }
                    }
                    val categoryIds = categories.map { it.id }.toSet()
                    configured + listOf("其他圈子" to groups.filter { it.category !in categoryIds })
                }
                items(sections.filter { it.second.isNotEmpty() }, key = { "section_${it.first}" }) { (name, sectionGroups) ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                         AppSectionHeader(name, subtitle = "${sectionGroups.size} 个圈子", accentColor = FoxBrand)
                        sectionGroups.chunked(2).forEach { rowGroups ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                rowGroups.forEach { group ->
                                    Surface(
                                        Modifier.weight(1f).height(82.dp).appSilentClickable { onOpen(group) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = FoxSurface,
                                        border = BorderStroke(1.dp, FoxLine.copy(alpha = 0.6f))
                                    ) {
                                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(communityAccentBrush(group.accent)), contentAlignment = Alignment.Center) {
                                                if (!group.coverUrl.isNullOrBlank()) AsyncImage(group.coverUrl, group.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                                else Icon(foxTopicIcon(group), null, Modifier.size(27.dp), Color.White)
                                            }
                                            Spacer(Modifier.width(9.dp))
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(group.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, color = FoxInk, fontWeight = FontWeight.Bold)
                                                Text("${group.memberCount} 人 · ${group.postCount} 帖子", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, color = FoxMuted)
                                            }
                                        }
                                    }
                                }
                                if (rowGroups.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                if (groups.isEmpty()) item {
                    AppSearchEmptyState(
                        modifier = Modifier.fillParentMaxHeight(0.68f),
                        title = "暂无可浏览的圈子",
                        subtitle = "新的圈子会显示在这里"
                    )
                }
            }
        }
    }
}

@Composable
private fun CommunityTopicsBrowserPage(
    title: String,
    topics: List<CommunityHotTopic>,
    groups: List<CommunityTopic>,
    onBack: () -> Unit,
    onReport: (String, String) -> Unit,
    onOpen: (CommunityHotTopic, CommunityTopic?) -> Unit
) {
    var selectedCategory by remember { mutableStateOf("all") }
    var reportTopic by remember { mutableStateOf<CommunityHotTopic?>(null) }
    var reportReason by remember { mutableStateOf("") }
    val categoryTabs = listOf("all" to "综合") + groups.filterNot { it.id == "recommend" }.map { it.category to it.category }.filter { it.first.isNotBlank() }.distinctBy { it.first }.map { (id, _) -> id to (groups.firstOrNull { it.category == id }?.let { group -> group.categoryLabel() } ?: id) }
    val visibleTopics = if (selectedCategory == "all") topics else topics.filter { topic -> groups.firstOrNull { it.id == topic.groupId }?.category == selectedCategory }
    Box(Modifier.fillMaxSize().background(FoxPage)) {
        Scaffold(containerColor = FoxPage, topBar = {
            Column(Modifier.fillMaxWidth().background(FoxSurface)) {
            AppPageHeader(
                title = title,
                subtitle = "看看大家最近在讨论什么",
                modifier = Modifier.padding(horizontal = 18.dp),
                onBack = onBack
            )
            AppScrollablePrimaryTextTabs(
                tabs = categoryTabs.map { it.second },
                selectedIndex = categoryTabs.indexOfFirst { it.first == selectedCategory }.coerceAtLeast(0),
                onSelected = { index -> categoryTabs.getOrNull(index)?.first?.let { selectedCategory = it } },
                activeTextColor = FoxBrand,
                inactiveTextColor = FoxInk,
                indicatorColor = FoxBrand
            )
            }
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 32.dp)) {
                items(visibleTopics, key = { it.id }) { topic ->
                    Row(
                        Modifier.fillMaxWidth().appSilentClickable { onOpen(topic, groups.firstOrNull { it.id == topic.groupId }) }.padding(horizontal = 12.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(if (topic.kind.equals("activity", true)) MiaoWuIcons.Campaign else MiaoWuIcons.Comment, null, Modifier.padding(top = 2.dp).size(18.dp), FoxBrand)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text((if (topic.kind.equals("activity", true)) "活动 · " else "") + topic.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 16.sp, color = FoxInk)
                            Text(topic.subtitle.ifBlank { groups.firstOrNull { it.id == topic.groupId }?.name.orEmpty() }, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = FoxMuted)
                        }
                        if (topic.kind.equals("user", true)) {
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).appSilentClickable {
                                    reportTopic = topic
                                    reportReason = ""
                                },
                                contentAlignment = Alignment.Center
                            ) { Icon(MiaoWuIcons.MoreHoriz, "举报话题", Modifier.size(19.dp), FoxMuted) }
                        }
                    }
                }
                if (visibleTopics.isEmpty()) item {
                    AppSearchEmptyState(
                        modifier = Modifier.fillParentMaxHeight(0.68f),
                        title = "暂无可浏览的话题",
                        subtitle = "新的话题会显示在这里"
                    )
                }
            }
        }
    }
    reportTopic?.let { topic ->
        AppAlertDialog(
            onDismissRequest = { reportTopic = null },
            title = { Text("举报话题") },
            text = { AppTextField(reportReason, { reportReason = it.take(120) }, Modifier.fillMaxWidth(), placeholder = "请说明举报原因", singleLine = false) },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "提交",
                    dismissText = "取消",
                    onConfirm = {
                        if (reportReason.isNotBlank()) {
                            onReport(topic.id, reportReason.trim())
                            reportReason = ""
                            reportTopic = null
                        }
                    },
                    onDismiss = { reportTopic = null }
                )
            },
            dismissButton = {}
        )
    }
}

private fun CommunityTopic.categoryLabel(): String = when (category.lowercase()) {
    "popular" -> "人气"
    "listen" -> "听剧"
    "interest" -> "兴趣"
    "create" -> "创作"
    "drama" -> "广播剧"
    "voice" -> "声优"
    "novel" -> "小说"
    "comic", "acg" -> "二次元"
    "creation" -> "创作"
    "chat", "other" -> "其它"
    else -> category.ifBlank { name }
}

@Composable
private fun FoxTopicRail(topics: List<CommunityTopic>, selectedTopic: String, onSelected: (String) -> Unit) {
    if (topics.isEmpty()) return
    val effectiveTopics = topics
    LazyRow(
        modifier = Modifier.fillMaxWidth().height(65.dp).background(FoxSurface),
        contentPadding = PaddingValues(horizontal = 0.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        items(effectiveTopics, key = { it.id }) { topic ->
            val selected = selectedTopic == topic.id
            Row(Modifier.width(56.dp).height(54.dp).appSilentClickable { onSelected(topic.id) }, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(0.5.dp).height(24.dp).background(FoxLine))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(foxTopicIcon(topic), null, Modifier.size(24.dp), if (selected) FoxBrand else FoxMuted)
                Text(
                    if (topic.id == "recommend") "热门" else topic.name.replace("交流圈", "").replace("讨论小组", "").replace("茶话会", ""),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 10.sp,
                    color = if (selected) FoxBrand else FoxMuted,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
                }
            }
        }
    }
}

private fun foxTopicIcon(topic: CommunityTopic): Int = when (topic.icon.lowercase().ifBlank { topic.id.lowercase() }) {
    "drama" -> MiaoWuIcons.Drama
    "headphones" -> MiaoWuIcons.Headphones
    "voice", "microphone", "person" -> MiaoWuIcons.Person
    "music" -> MiaoWuIcons.MusicNote
    "comic" -> MiaoWuIcons.Comic
    "novel", "book" -> MiaoWuIcons.Book
    "creation", "edit" -> MiaoWuIcons.Edit
    "chat", "comment", "message" -> MiaoWuIcons.Comment
    else -> MiaoWuIcons.Campaign
}

@Composable
private fun FoxPostCard(
    post: CommunityPost,
    onOpen: (() -> Unit)?,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onFollow: () -> Unit,
    onOpenUser: (String) -> Unit,
    onDelete: () -> Unit,
    onOpenLinkedContent: (String, String) -> Unit,
    onBookmark: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onReport: ((String, String) -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val contentLines = post.content.lines().filter { it.isNotBlank() }
    val title = post.title.ifBlank { contentLines.firstOrNull().orEmpty() }
    val body = if (post.title.isBlank()) contentLines.drop(1).joinToString("\n") else post.content
    val media = post.mediaUrls.ifEmpty { listOfNotNull(post.imageUrl) }
    var showReport by remember(post.id) { mutableStateOf(false) }
    var reportReason by remember(post.id) { mutableStateOf("") }
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = if (onOpen == null) 8.dp else 14.dp, vertical = 6.dp)
            .then(if (onOpen != null) Modifier.appSilentClickable(onClick = onOpen) else Modifier),
        shape = FoxCardShape,
        color = FoxSurface,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, FoxLine.copy(alpha = 0.58f))
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppMediaCover(
                    model = post.avatarUrl,
                    contentDescription = post.nickname,
                    modifier = Modifier.size(40.dp).appSilentClickable { onOpenUser(post.userId) },
                    shape = CircleShape
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).appSilentClickable { onOpenUser(post.userId) }) {
                    Text(post.nickname.ifBlank { "喵友" }, fontSize = 15.sp, color = FoxInk, fontWeight = FontWeight.Medium)
                    Text(
                        "${foxRelativeTime(post.createdAt)}  ·  ${post.topicName.ifBlank { "社区" }}",
                        fontSize = 11.sp,
                        color = FoxMuted
                    )
                }
                if (post.isOwn) {
                    if (onEdit != null) FoxSmallAction(MiaoWuIcons.Edit, "编辑", onEdit)
                    FoxSmallAction(MiaoWuIcons.Delete, "删除", onDelete)
                } else {
                    Surface(
                        modifier = Modifier.appSilentClickable(onClick = onFollow),
                        shape = CircleShape,
                        color = if (post.followed) FoxSoft else FoxCoral
                    ) {
                        Text(
                            if (post.followed) "已关注" else "+ 关注",
                            Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                            fontSize = 12.sp,
                            color = if (post.followed) FoxMuted else Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (onReport != null) {
                    Spacer(Modifier.width(3.dp))
                    FoxSmallAction(MiaoWuIcons.MoreHoriz, "更多", onClick = { showReport = true })
                }
            }
            if (post.pinned || post.featured) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (post.pinned) FoxPostBadge("置顶")
                if (post.featured) FoxPostBadge("精选")
            }
            Surface(shape = RoundedCornerShape(5.dp), color = FoxBrandSoft) {
                Text(
                    "# ${post.topicName.ifBlank { "闲聊" }}",
                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontSize = 11.sp,
                    color = FoxBrand,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(title, fontSize = 17.sp, color = FoxInk, fontWeight = FontWeight.Bold)
            if (body.isNotBlank()) Text(
                body,
                fontSize = 15.sp,
                lineHeight = 23.sp,
                color = FoxInk,
                maxLines = if (onOpen != null) 6 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis
            )
            if (post.tagIds.isNotEmpty() || post.declarationTitle.isNotBlank()) LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(post.tagIds, key = { "${post.id}_tag_$it" }) { tag -> FoxPostBadge("#$tag") }
                if (post.declarationTitle.isNotBlank()) item { FoxPostBadge(post.declarationTitle) }
            }
            FoxPostMediaGrid(media, onOpen != null)
            if (post.linkedType.isNotBlank() && post.linkedId.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().appSilentClickable { onOpenLinkedContent(post.linkedType, post.linkedId) },
                    shape = RoundedCornerShape(12.dp),
                    color = FoxSoft
                ) {
                    Row(Modifier.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppMediaCover(
                            model = post.linkedCoverUrl,
                            contentDescription = post.linkedTitle,
                            modifier = Modifier.size(54.dp),
                            shape = RoundedCornerShape(9.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            AppMediaTitle(text = post.linkedTitle.ifBlank { "查看关联作品" }, fontWeight = FontWeight.SemiBold)
                            Text("打开作品详情", fontSize = 11.sp, color = FoxBrand)
                        }
                    }
                }
            }
            HorizontalDivider(color = FoxLine)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                FoxPostAction(MiaoWuIcons.Share, if (post.shareCount > 0) post.shareCount.toString() else "分享", false) {
                    val shareText = buildString {
                        append("#").append(post.topicName.ifBlank { "社区" }).append(" ")
                        append(post.content)
                        if (post.linkedTitle.isNotBlank()) append("\n关联作品：").append(post.linkedTitle)
                    }
                    runCatching {
                        context.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                },
                                "分享社区帖子"
                            )
                        )
                    }
                    onShare?.invoke()
                }
                FoxPostAction(MiaoWuIcons.Comment, if (post.replyCount > 0) post.replyCount.toString() else "评论", false, onReply)
                FoxPostAction(
                    icon = if (post.liked) MiaoWuIcons.Favorite else MiaoWuIcons.FavoriteBorder,
                    text = if (post.likeCount > 0) post.likeCount.toString() else "点赞",
                    active = post.liked,
                    onClick = onLike
                )
                onBookmark?.let { bookmark -> FoxPostAction(MiaoWuIcons.MenuBook, if (post.collectCount > 0) post.collectCount.toString() else "收藏", post.collected, bookmark) }
            }
        }
    }
    if (showReport) AppAlertDialog(
        onDismissRequest = { showReport = false },
        title = { Text("举报内容") },
        text = { AppTextField(reportReason, { reportReason = it.take(120) }, Modifier.fillMaxWidth(), placeholder = "请说明举报原因", singleLine = false) },
        confirmButton = { AppDialogButtonRow(confirmText = "提交", dismissText = "取消", onConfirm = { if (reportReason.isNotBlank()) { onReport?.invoke(reportReason, ""); showReport = false } }, onDismiss = { showReport = false }) },
        dismissButton = {}
    )
}

@Composable
private fun FoxPostBadge(text: String) = Surface(shape = RoundedCornerShape(5.dp), color = FoxBrandSoft) { Text(text, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 10.sp, color = FoxBrand) }

@Composable
private fun FoxPostMediaGrid(media: List<String>, compact: Boolean) {
    if (media.isEmpty()) return
    val visible = media.take(9)
    if (visible.size == 1) SubcomposeAsyncImage(
        model = visible.first(),
        contentDescription = "帖子配图",
        modifier = Modifier.fillMaxWidth().height(if (compact) 220.dp else 300.dp).clip(RoundedCornerShape(10.dp)),
        contentScale = ContentScale.Crop,
        loading = { Box(Modifier.fillMaxSize().background(FoxBrandSoft), contentAlignment = Alignment.Center) { MiaoWuLoadingIndicator(compact = true, size = 24.dp, color = FoxBrand) } },
        error = { Box(Modifier.fillMaxSize().background(FoxBrandSoft), contentAlignment = Alignment.Center) { Icon(MiaoWuIcons.Comment, "帖子配图", Modifier.size(34.dp), FoxBrand.copy(alpha = 0.72f)) } }
    )
    else {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            visible.chunked(if (visible.size == 2) 2 else 3).forEach { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { image ->
                    SubcomposeAsyncImage(
                        model = image,
                        contentDescription = "帖子配图",
                        modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop,
                        loading = { Box(Modifier.fillMaxSize().background(FoxBrandSoft)) },
                        error = { Box(Modifier.fillMaxSize().background(FoxBrandSoft), contentAlignment = Alignment.Center) { Icon(MiaoWuIcons.Comment, "帖子配图", Modifier.size(22.dp), FoxBrand.copy(alpha = 0.72f)) } }
                    )
                }
                repeat((if (visible.size == 2) 2 else 3) - row.size) { Spacer(Modifier.weight(1f)) }
            } }
        }
    }
}

@Composable
private fun FoxPostAction(icon: Int, text: String, active: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.appSilentClickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, text, Modifier.size(19.dp), if (active) FoxBrand else FoxMuted)
        Text(text, fontSize = 12.sp, color = if (active) FoxBrand else FoxMuted)
    }
}

@Composable
private fun FoxSmallAction(icon: Int, description: String, onClick: () -> Unit, size: Dp = 36.dp, iconSize: Dp = 18.dp) {
    Box(Modifier.size(size).clip(CircleShape).appSilentClickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, Modifier.size(iconSize), FoxMuted)
    }
}

@Composable
private fun FoxEmptyCommunity(title: String, message: String, actionText: String, onAction: () -> Unit) {
    Column(
        // Keep the CTA inside the visible viewport above the persistent bottom bar on
        // smaller phones while retaining the generous Manbo-style empty-state rhythm.
        Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 42.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(Modifier.size(64.dp), CircleShape, color = FoxBrandSoft) {
            Box(contentAlignment = Alignment.Center) { Icon(MiaoWuIcons.Comment, null, Modifier.size(28.dp), FoxBrand) }
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            modifier = Modifier.padding(top = 6.dp).appSilentClickable(onClick = onAction),
            shape = CircleShape,
            color = FoxBrand
        ) {
            Text(actionText, Modifier.padding(horizontal = 18.dp, vertical = 9.dp), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CommunitySearchPage(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenLinkedContent: (String, String) -> Unit,
    onShare: (String) -> Unit,
    onOpenGroup: (CommunityTopic) -> Unit
) {
    val state by viewModel.communityState.collectAsStateWithLifecycle()
    var keyword by remember(state.searchKeyword) { mutableStateOf(state.searchKeyword) }
    var selectedTab by remember { mutableStateOf("all") }
    var historySearches by remember { mutableStateOf<List<String>>(emptyList()) }
    val groups = state.config.groups.ifEmpty { state.topics }.filterNot { it.id == "recommend" }
    val hotSearches = (
        state.config.hotTopics.filter { it.active }.map { it.title } +
            groups.flatMap { group -> group.tags.map { it.name } } +
            groups.map { it.name }
        ).map(String::trim).filter(String::isNotBlank).distinct().take(12)
    val hotTags = groups
        .flatMap { group -> group.tags.map { it.name } }
        .map(String::trim)
        .filter(String::isNotBlank)
        .distinct()
        .take(9)
    Box(Modifier.fillMaxSize().background(FoxPage)) {
        Scaffold(
            containerColor = FoxPage,
            topBar = {
                Column(Modifier.fillMaxWidth().statusBarsPadding().background(FoxSurface)) {
                    Row(
                        Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(MiaoWuIcons.History, null, Modifier.size(23.dp), FoxInk)
                        Surface(Modifier.weight(1f).height(36.dp), RoundedCornerShape(10.dp), appInputContainerColor(compact = true)) {
                            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(MiaoWuIcons.Search, null, Modifier.size(18.dp), FoxMuted)
                                Spacer(Modifier.width(8.dp))
                                BasicTextField(keyword, { if (it.length <= 60) keyword = it }, Modifier.weight(1f), singleLine = true, textStyle = TextStyle(fontSize = 15.sp, color = FoxInk), decorationBox = { inner -> Box { if (keyword.isBlank()) Text("搜索感兴趣的人/内容", color = FoxMuted, fontSize = 15.sp); inner() } })
                            }
                        }
                        Text(
                            if (keyword.isBlank()) "取消" else "搜索",
                            Modifier.appSilentClickable {
                                if (keyword.isBlank()) onDismiss() else {
                                    historySearches = (listOf(keyword.trim()) + historySearches).distinct().take(8)
                                    viewModel.searchCommunity(keyword)
                                }
                            }.padding(start = 4.dp, top = 8.dp, bottom = 8.dp),
                            color = FoxInk,
                            fontSize = 15.sp
                        )
                    }
                    if (state.searchKeyword.isNotBlank()) {
                        val searchTabs = listOf("all" to "综合", "posts" to "帖子", "users" to "用户", "groups" to "圈子")
                        AppScrollablePrimaryTextTabs(
                            tabs = searchTabs.map { it.second },
                            selectedIndex = searchTabs.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0),
                            onSelected = { index -> searchTabs.getOrNull(index)?.first?.let { selectedTab = it } },
                            activeTextColor = FoxBrand,
                            inactiveTextColor = FoxMuted,
                            indicatorColor = FoxBrand,
                            contentPadding = PaddingValues(horizontal = 14.dp)
                        )
                    }
                }
            }
        ) { padding ->
            when {
                state.searchLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { MiaoWuLoadingIndicator() }
                state.searchError != null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    AppInlineErrorState(state.searchError ?: "搜索失败", onRetry = { viewModel.searchCommunity(keyword) })
                }
                state.searchKeyword.isBlank() -> LazyColumn(
                    Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    if (historySearches.isNotEmpty()) item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("历史记录", Modifier.weight(1f), color = FoxInk, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Icon(MiaoWuIcons.Delete, "清空历史", Modifier.size(18.dp).appSilentClickable { historySearches = emptyList() }, FoxMuted)
                        }
                        Spacer(Modifier.height(12.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(historySearches) { item -> Surface(Modifier.appSilentClickable { keyword = item; viewModel.searchCommunity(item) }, CircleShape, FoxSoft) { Text(item, Modifier.padding(horizontal = 12.dp, vertical = 7.dp), color = FoxInk, fontSize = 13.sp) } }
                        }
                    }
                    item {
                        Text("热门搜索", color = FoxInk, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            hotSearches.chunked(2).forEachIndexed { rowIndex, row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    row.forEachIndexed { index, item ->
                                        Row(Modifier.weight(1f).appSilentClickable { keyword = item; historySearches = (listOf(item) + historySearches).distinct().take(8); viewModel.searchCommunity(item) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text("${rowIndex * 2 + index + 1}", color = if (rowIndex * 2 + index < 3) FoxCoral else FoxMuted, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                                Spacer(Modifier.width(10.dp))
                                                Text(item, maxLines = 1, overflow = TextOverflow.Ellipsis, color = FoxInk, fontSize = 14.sp)
                                        }
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    item {
                        Text("热门圈子", color = FoxInk, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            groups.take(6).chunked(3).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { group -> Surface(Modifier.appSilentClickable { onOpenGroup(group) }, RoundedCornerShape(5.dp), FoxBrandSoft) { Text(group.name, Modifier.padding(horizontal = 11.dp, vertical = 7.dp), color = FoxInk, fontSize = 13.sp) } }
                                }
                            }
                        }
                    }
                    if (hotTags.isNotEmpty()) item {
                        Text("热门标签", color = FoxInk, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            hotTags.chunked(3).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { tag ->
                                    Surface(
                                            Modifier.appSilentClickable {
                                                keyword = tag
                                                historySearches = (listOf(tag) + historySearches).distinct().take(8)
                                                viewModel.searchCommunity(tag)
                                            },
                                            RoundedCornerShape(5.dp),
                                            FoxSoft
                                        ) {
                                            Text("# $tag", Modifier.padding(horizontal = 11.dp, vertical = 7.dp), color = FoxBrand, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    val matchingGroups = groups.filter {
                        it.name.contains(state.searchKeyword, ignoreCase = true) || it.description.contains(state.searchKeyword, ignoreCase = true)
                    }
                    LazyColumn(
                        Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(start = 0.dp, top = 14.dp, end = 0.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (selectedTab in setOf("all", "users") && state.searchUsers.isNotEmpty()) {
                            item { SearchSectionTitle("用户", state.searchUsers.size) }
                            items(state.searchUsers, key = { "search_user_${it.userId}" }) { user ->
                                CommunityUserRow(user, onOpenUser, onFollow = { viewModel.toggleCommunityFollow(user.userId) })
                            }
                        }
                        if (selectedTab in setOf("all", "groups") && matchingGroups.isNotEmpty()) {
                            item { SearchSectionTitle("圈子", matchingGroups.size) }
                            items(matchingGroups, key = { "matched_group_${it.id}" }) { group -> CommunityGroupSearchRow(group, onOpenGroup) }
                        }
                        if (selectedTab in setOf("all", "posts") && state.searchPosts.isNotEmpty()) {
                            item { SearchSectionTitle("帖子", state.searchPosts.size) }
                            items(state.searchPosts, key = { "search_post_${it.id}" }) { post ->
                                FoxPostCard(
                                    post = post,
                                    onOpen = { onOpenPost(post.id) },
                                    onLike = { viewModel.toggleCommunityLike(post.id) },
                                    onReply = { onOpenPost(post.id) },
                                    onFollow = { viewModel.toggleCommunityFollow(post.userId) },
                                    onOpenUser = onOpenUser,
                                    onDelete = { viewModel.deleteCommunityPost(post.id) },
                                    onOpenLinkedContent = onOpenLinkedContent,
                                    onBookmark = { viewModel.toggleCommunityBookmark(post.id) },
                                     onShare = { onShare(post.id) },
                                    onReport = { reason, detail -> viewModel.reportCommunityContent("post", post.id, reason, detail) {} },
                                    onEdit = if (post.isOwn) { { onOpenPost(post.id) } } else null
                                )
                            }
                        }
                        if (state.searchUsers.isEmpty() && state.searchPosts.isEmpty() && matchingGroups.isEmpty()) {
                            item { AppSearchEmptyState(modifier = Modifier.fillParentMaxHeight(0.60f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionTitle(title: String, count: Int) {
    Text("$title $count", Modifier.padding(horizontal = 18.dp, vertical = 4.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
}

@Composable
private fun CommunityGroupSearchRow(group: CommunityTopic, onOpen: (CommunityTopic) -> Unit) {
    Row(
        Modifier.fillMaxWidth().appSilentClickable { onOpen(group) }.padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(58.dp).clip(RoundedCornerShape(11.dp)).background(communityAccentBrush(group.accent)), contentAlignment = Alignment.Center) {
            Icon(foxTopicIcon(group), null, Modifier.size(27.dp), Color.White)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(group.name, fontWeight = FontWeight.Bold)
            Text(group.description, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("去看看  ›", color = FoxBrand, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun CommunityUserRow(user: CommunityUserSummary, onOpen: (String) -> Unit, onFollow: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().appSilentClickable { onOpen(user.userId) }.padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppMediaCover(model = user.avatarUrl, contentDescription = user.nickname, modifier = Modifier.size(52.dp), shape = CircleShape)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(user.nickname.ifBlank { "喵友" }, fontWeight = FontWeight.Bold)
                if (user.isVip) {
                    Spacer(Modifier.width(6.dp))
                    Text(user.vipLevel, color = FoxBrand, style = MaterialTheme.typography.labelSmall)
                }
            }
            Text(user.signature, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${user.followerCount} 粉丝", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!user.isOwn) Surface(
            Modifier.appSilentClickable(onClick = onFollow),
            shape = CircleShape,
            color = if (user.followed) MaterialTheme.colorScheme.surfaceContainerHigh else FoxBrand
        ) {
            Text(if (user.followed) "已关注" else "+ 关注", Modifier.padding(horizontal = 14.dp, vertical = 8.dp), color = if (user.followed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CommunityGroupPage(
    group: CommunityTopic,
    state: CommunityUiState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoad: (String, Boolean, String?) -> Unit,
    onOpenPost: (String) -> Unit,
    onLike: (String) -> Unit,
    onReply: (String) -> Unit,
    onFollow: (String) -> Unit,
    onOpenUser: (String) -> Unit,
    isOwner: Boolean,
    onDelete: (CommunityPost) -> Unit,
    onPublish: () -> Unit,
    onToggleJoin: (((Boolean?, Int?) -> Unit) -> Unit),
    onOpenMembers: () -> Unit,
    onOpenLinkedContent: (String, String) -> Unit,
    onBookmark: (String) -> Unit,
    onShare: (String) -> Unit,
    onReportPost: (String, String) -> Unit,
    onReport: ((String, String) -> Unit)? = null
) {
    val context = LocalContext.current
    var joined by remember(group.id) { mutableStateOf(group.joined) }
    var memberCount by remember(group.id) { mutableStateOf(group.memberCount) }
    var joinSubmitting by remember(group.id) { mutableStateOf(false) }
    var selectedTab by remember(group.id) { mutableStateOf("posts") }
    var selectedSort by remember(group.id) { mutableStateOf("latest") }
    var selectedTag by remember(group.id) { mutableStateOf<String?>(null) }
    var showGroupReport by remember(group.id) { mutableStateOf(false) }
    var groupReportReason by remember(group.id) { mutableStateOf("") }
    MiaoWuScreenBackground {
        Box(Modifier.fillMaxSize()) {
            Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Row(
                    Modifier.fillMaxWidth().background(FoxPage).statusBarsPadding().height(58.dp).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(FoxSurface).appSilentClickable(onClick = onBack), contentAlignment = Alignment.Center) {
                        Icon(MiaoWuIcons.Back, "返回", Modifier.size(20.dp), FoxInk)
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(FoxSurface).appSilentClickable {
                            runCatching {
                                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "${group.name}\n${group.description}")
                                }, "分享圈子"))
                            }
                        },
                        contentAlignment = Alignment.Center
                    ) { Icon(MiaoWuIcons.Share, "分享圈子", Modifier.size(20.dp), FoxInk) }
                    if (group.isUserCreated && onReport != null) {
                        Spacer(Modifier.width(4.dp))
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).background(FoxSurface).appSilentClickable { showGroupReport = true },
                            contentAlignment = Alignment.Center
                        ) { Icon(MiaoWuIcons.MoreHoriz, "举报圈子", Modifier.size(20.dp), FoxInk) }
                    }
                }
            }
            ) { padding ->
                AppPullRefreshBox(
                refreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize().padding(padding)
            ) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(258.dp)
                                .background(communityAccentBrush(group.accent))
                        ) {
                            if (!group.coverUrl.isNullOrBlank()) {
                                AsyncImage(group.coverUrl, group.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.46f)))
                            }
                            Column(
                                Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(13.dp)
                            ) {
                                Spacer(Modifier.height(24.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                                        if (!group.coverUrl.isNullOrBlank()) AsyncImage(group.coverUrl, group.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                        else Icon(foxTopicIcon(group), null, Modifier.size(30.dp), Color.White)
                                    }
                                    Spacer(Modifier.width(13.dp))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(group.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${memberCount} 位成员  ›",
                                            Modifier.appSilentClickable(onClick = onOpenMembers),
                                            color = Color.White.copy(alpha = 0.86f),
                                            fontSize = 13.sp
                                        )
                                    }
                                        Surface(
                                        Modifier.appSilentClickable(enabled = !joinSubmitting && !isOwner) {
                                            joinSubmitting = true
                                            onToggleJoin { result, count ->
                                                joinSubmitting = false
                                                result?.let { joined = it }
                                                count?.let { memberCount = it }
                                            }
                                        },
                                        shape = CircleShape,
                                        color = if (joined || isOwner) Color.White.copy(alpha = 0.18f) else FoxBrand
                                    ) {
                                        Text(if (isOwner) "圈主" else if (joined) "已加入" else "+ 加入", Modifier.padding(horizontal = 17.dp, vertical = 9.dp), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(group.description.ifBlank { group.intro }.ifBlank { "和同好一起交流作品、角色与创作灵感" }, color = Color.White.copy(alpha = 0.94f), fontSize = 14.sp, lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    item {
                        Surface(
                            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = FoxSurface
                        ) {
                            Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(MiaoWuIcons.Campaign, null, Modifier.size(18.dp), FoxBrand)
                                    Spacer(Modifier.width(7.dp))
                                    Text(group.announcement.ifBlank { "欢迎来到${group.name}" }, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, color = FoxInk)
                                    Text("更多 ›", color = FoxMuted, fontSize = 11.sp)
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(group.tags, key = { it.id }) { item ->
                                        Surface(shape = RoundedCornerShape(5.dp), color = FoxBrandSoft) {
                                            Text("⚑ ${item.name}", Modifier.appSilentClickable { selectedTag = item.id; selectedTab = "posts"; onLoad(selectedSort, false, item.id) }.padding(horizontal = 9.dp, vertical = 6.dp), color = FoxInk, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Surface(
                            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                            color = FoxSurface
                        ) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                val groupTabs = listOf("intro" to "简介", "posts" to "帖子", "featured" to "精选")
                                AppPrimaryTextTabs(
                                    tabs = groupTabs.map { it.second },
                                    selectedIndex = groupTabs.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0),
                                    onSelected = { index ->
                                        groupTabs.getOrNull(index)?.first?.let { id ->
                                            selectedTab = id
                                            onLoad(selectedSort, id == "featured", selectedTag)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    activeTextColor = FoxInk,
                                    inactiveTextColor = FoxMuted,
                                    indicatorColor = FoxBrand
                                )
                                Surface(shape = RoundedCornerShape(6.dp), color = FoxSoft) {
                                    Row {
                                        Text("热度", Modifier.appSilentClickable { selectedSort = "hot"; onLoad("hot", selectedTab == "featured", selectedTag) }.padding(horizontal = 10.dp, vertical = 7.dp), color = if (selectedSort == "hot") FoxInk else FoxMuted, fontSize = 12.sp)
                                        Text("时间", Modifier.appSilentClickable { selectedSort = "latest"; onLoad("latest", selectedTab == "featured", selectedTag) }.padding(horizontal = 10.dp, vertical = 7.dp), color = if (selectedSort == "latest") FoxInk else FoxMuted, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                    if (selectedTab == "intro") item { Surface(Modifier.fillMaxWidth().padding(horizontal = 14.dp), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) { Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("圈子简介", fontWeight = FontWeight.Black); Text(group.intro.ifBlank { group.description }); Text("圈子规则", fontWeight = FontWeight.Black); Text(group.rules.ifBlank { "请遵守社区规范，友善交流。" }); Text("${group.postCount} 帖子 · ${group.featuredCount} 精选", color = MaterialTheme.colorScheme.onSurfaceVariant) } } }
                    else if (state.isLoading && state.posts.isEmpty()) item { Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) { MiaoWuLoadingIndicator() } }
                    else if (state.posts.isEmpty()) item {
                        Surface(Modifier.fillMaxWidth().padding(horizontal = 14.dp), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                            FoxEmptyCommunity("圈子还没有帖子", "发布第一条内容，和同好聊起来。", "去发帖", onPublish)
                        }
                    } else items(state.posts.chunked(2), key = { row -> "group_post_row_${row.joinToString("_") { it.id }}" }) { rowPosts ->
                        Row(Modifier.fillMaxWidth().background(FoxSurface).padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                            rowPosts.forEach { post ->
                                FoxGroupPostGridCard(
                                    post = post,
                                    modifier = Modifier.weight(1f),
                                    onOpen = { onOpenPost(post.id) },
                                    onLike = { onLike(post.id) },
                                    onReply = { onReply(post.id) },
                                    onFollow = { onFollow(post.userId) },
                                    onOpenUser = { onOpenUser(post.userId) },
                                    onDelete = { onDelete(post) },
                                    onOpenLinkedContent = onOpenLinkedContent,
                                    onBookmark = { onBookmark(post.id) },
                                    onShare = { onShare(post.id) },
                                    onReport = { reason -> onReportPost(post.id, reason) }
                                )
                            }
                            if (rowPosts.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                }
            }
            Surface(
                Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = bottomContentPadding + 14.dp).size(54.dp).appSilentClickable(onClick = onPublish),
                shape = CircleShape,
                color = FoxBrand,
                shadowElevation = 5.dp
            ) { Box(contentAlignment = Alignment.Center) { Icon(MiaoWuIcons.Edit, "发布帖子", Modifier.size(24.dp), Color.White) } }
        }
    }
    if (showGroupReport && onReport != null) AppAlertDialog(
        onDismissRequest = { showGroupReport = false },
        title = { Text("举报圈子") },
        text = { AppTextField(groupReportReason, { groupReportReason = it.take(120) }, Modifier.fillMaxWidth(), placeholder = "请说明举报原因", singleLine = false) },
        confirmButton = {
            AppDialogButtonRow(
                confirmText = "提交",
                dismissText = "取消",
                onConfirm = {
                    if (groupReportReason.isNotBlank()) {
                        onReport.invoke(groupReportReason.trim(), "")
                        groupReportReason = ""
                        showGroupReport = false
                    }
                },
                onDismiss = { showGroupReport = false }
            )
        },
        dismissButton = {}
    )
}

@Composable
private fun CommunityGroupMembersPage(
    group: CommunityTopic,
    state: CommunityUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenUser: (String) -> Unit,
    onFollow: (String) -> Unit
) {
    MiaoWuScreenBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().height(58.dp).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FoxSmallAction(MiaoWuIcons.Back, "返回", onBack)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(group.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${state.groupMembersTotal.coerceAtLeast(group.memberCount.toLong())} 位成员", style = MaterialTheme.typography.labelSmall, color = FoxMuted)
                    }
                    Spacer(Modifier.width(36.dp))
                }
            }
        ) { padding ->
            when {
                state.groupMembersLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    MiaoWuLoadingIndicator()
                }
                state.groupMembersError != null -> Box(Modifier.fillMaxSize().padding(padding).padding(horizontal = 22.dp), contentAlignment = Alignment.Center) {
                    AppInlineErrorState(state.groupMembersError ?: "成员列表加载失败", onRetry = onRetry)
                }
                state.groupMembers.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    AppSearchEmptyState(
                        modifier = Modifier.fillMaxSize(),
                        title = "暂时还没有成员",
                        subtitle = "加入圈子后，你会出现在这里"
                    )
                }
                else -> LazyColumn(
                    Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 40.dp)
                ) {
                    item {
                        Surface(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = FoxBrandSoft
                        ) {
                            Text(
                                "圈子成员公开展示，点击头像或昵称查看主页",
                                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                color = FoxBrand,
                                fontSize = 12.sp
                            )
                        }
                    }
                    items(state.groupMembers, key = { "community_group_member_${group.id}_${it.userId}" }) { user ->
                        CommunityUserRow(user, onOpen = onOpenUser, onFollow = { onFollow(user.userId) })
                        HorizontalDivider(Modifier.padding(start = 82.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    }
                    if (state.groupMembersLoadMoreError != null) {
                        item {
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(state.groupMembersLoadMoreError ?: "更多成员加载失败", color = FoxMuted, fontSize = 12.sp)
                                Text(
                                    "点击重试",
                                    Modifier.appSilentClickable(onClick = onLoadMore).padding(horizontal = 18.dp, vertical = 6.dp),
                                    color = FoxBrand,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    } else if (state.groupMembersHasMore) {
                        item {
                            if (state.groupMembersLoadingMore) {
                                Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                                    MiaoWuLoadingIndicator()
                                }
                            } else {
                                Text(
                                    "加载更多成员",
                                    Modifier.fillMaxWidth().appSilentClickable(onClick = onLoadMore).padding(vertical = 18.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    color = FoxBrand,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else if (state.groupMembers.size > 1) {
                        item {
                            Text(
                                "已展示全部成员",
                                Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                color = FoxMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoxGroupPostGridCard(
    post: CommunityPost,
    modifier: Modifier,
    onOpen: () -> Unit,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onFollow: () -> Unit,
    onOpenUser: () -> Unit,
    onDelete: () -> Unit,
    onOpenLinkedContent: (String, String) -> Unit,
    onBookmark: () -> Unit,
    onShare: () -> Unit,
    onReport: (String) -> Unit
) {
    var showReport by remember(post.id) { mutableStateOf(false) }
    var reportReason by remember(post.id) { mutableStateOf("") }
    val media = post.mediaUrls.ifEmpty { listOfNotNull(post.imageUrl) }
    Surface(modifier.appSilentClickable(onClick = onOpen), shape = RoundedCornerShape(10.dp), color = FoxSurface, border = BorderStroke(1.dp, FoxLine.copy(alpha = 0.72f))) {
        Column {
            if (media.isNotEmpty()) {
                SubcomposeAsyncImage(
                    model = media.first(),
                    contentDescription = post.title,
                    modifier = Modifier.fillMaxWidth().height(184.dp),
                    contentScale = ContentScale.Crop,
                    loading = { Box(Modifier.fillMaxSize().background(FoxBrandSoft), contentAlignment = Alignment.Center) { MiaoWuLoadingIndicator(compact = true, size = 22.dp, color = FoxBrand) } },
                    error = { Box(Modifier.fillMaxSize().background(FoxBrandSoft), contentAlignment = Alignment.Center) { Icon(MiaoWuIcons.Comment, "帖子", Modifier.size(30.dp), FoxBrand.copy(alpha = 0.72f)) } }
                )
            } else {
                Box(Modifier.fillMaxWidth().height(84.dp).background(FoxBrandSoft), contentAlignment = Alignment.Center) {
                    Icon(MiaoWuIcons.Comment, null, Modifier.size(30.dp), FoxBrand.copy(alpha = 0.7f))
                }
            }
            Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(post.title.ifBlank { post.content }, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, lineHeight = 19.sp, color = FoxInk, fontWeight = FontWeight.Medium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppMediaCover(model = post.avatarUrl, contentDescription = post.nickname, modifier = Modifier.size(20.dp).appSilentClickable(onClick = onOpenUser), shape = CircleShape)
                    Spacer(Modifier.width(6.dp))
                    Text(post.nickname.ifBlank { "喵友" }, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 10.sp, color = FoxMuted)
                    if (post.isOwn) {
                        FoxSmallAction(MiaoWuIcons.Delete, "删除", onDelete, size = 28.dp, iconSize = 15.dp)
                    } else {
                        Text(if (post.followed) "已关注" else "+关注", Modifier.appSilentClickable(onClick = onFollow).padding(horizontal = 4.dp, vertical = 3.dp), fontSize = 10.sp, color = if (post.followed) FoxMuted else FoxBrand, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.appSilentClickable(onClick = onReply), verticalAlignment = Alignment.CenterVertically) {
                            Icon(MiaoWuIcons.Comment, "评论", Modifier.size(15.dp), FoxMuted)
                            if (post.replyCount > 0) Text(post.replyCount.toString(), fontSize = 10.sp, color = FoxMuted)
                        }
                        Row(Modifier.appSilentClickable(onClick = onLike), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (post.liked) MiaoWuIcons.Favorite else MiaoWuIcons.FavoriteBorder, "点赞", Modifier.size(15.dp), if (post.liked) FoxBrand else FoxMuted)
                            if (post.likeCount > 0) Text(post.likeCount.toString(), fontSize = 10.sp, color = FoxMuted)
                        }
                        Box(Modifier.size(22.dp).appSilentClickable(onClick = onBookmark), contentAlignment = Alignment.Center) {
                            Icon(MiaoWuIcons.MenuBook, "收藏", Modifier.size(14.dp), if (post.collected) FoxBrand else FoxMuted)
                        }
                        Box(Modifier.size(22.dp).appSilentClickable(onClick = onShare), contentAlignment = Alignment.Center) {
                            Icon(MiaoWuIcons.Share, "分享", Modifier.size(14.dp), FoxMuted)
                        }
                        if (!post.isOwn) {
                            Box(Modifier.size(22.dp).appSilentClickable { showReport = true }, contentAlignment = Alignment.Center) {
                                Icon(MiaoWuIcons.MoreHoriz, "更多", Modifier.size(14.dp), FoxMuted)
                            }
                        }
                    }
                }
                if (post.linkedType.isNotBlank() && post.linkedId.isNotBlank() && post.linkedTitle.isNotBlank()) {
                    Text("关联 · ${post.linkedTitle}", Modifier.fillMaxWidth().appSilentClickable { onOpenLinkedContent(post.linkedType, post.linkedId) }, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 10.sp, color = FoxBrand)
                }
            }
        }
    }
    if (showReport) AppAlertDialog(
        onDismissRequest = { showReport = false },
        title = { Text("举报帖子") },
        text = { AppTextField(reportReason, { reportReason = it.take(120) }, Modifier.fillMaxWidth(), placeholder = "请说明举报原因", singleLine = false) },
        confirmButton = {
            AppDialogButtonRow(
                confirmText = "提交",
                dismissText = "取消",
                onConfirm = {
                    if (reportReason.isNotBlank()) {
                        onReport(reportReason.trim())
                        reportReason = ""
                        showReport = false
                    }
                },
                onDismiss = { showReport = false }
            )
        },
        dismissButton = {}
    )
}

@Composable
private fun FoxPublisherDialog(
    viewModel: MainViewModel,
    topics: List<CommunityTopic>,
    config: CommunityConfigData,
    initialTopic: String? = null,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onPublish: (String, String, String, List<CommunityUploadInput>, List<String>, String, String, String, String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var selectedTopic by remember(initialTopic, topics) {
        mutableStateOf(initialTopic?.takeIf { id -> topics.any { it.id == id } } ?: topics.firstOrNull { it.id != "recommend" }?.id.orEmpty())
    }
    var imageUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var selectedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var declarationId by remember { mutableStateOf("") }
    var linkedType by remember(config.composer.linkedTypes) {
        mutableStateOf(config.composer.linkedTypes.firstOrNull()?.id.orEmpty())
    }
    var linkedId by remember { mutableStateOf("") }
    var linkedTitle by remember { mutableStateOf("") }
    var linkedCover by remember { mutableStateOf("") }
    var associationKeyword by remember { mutableStateOf("") }
    var associationSource by remember { mutableStateOf("saved") }
    var manualAssociation by remember { mutableStateOf(false) }
    var tagKeyword by remember { mutableStateOf("") }
    var showGroupPicker by remember { mutableStateOf(false) }
    var showAssociation by remember { mutableStateOf(false) }
    var showTagPicker by remember { mutableStateOf(false) }
    var showDeclarationPicker by remember { mutableStateOf(false) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris -> imageUris = (imageUris + uris).distinct().take(config.composer.maxMediaCount.coerceAtLeast(1)) }
    val selectableTopics = topics.filterNot { it.id == "recommend" }
    val canPublish = !isSubmitting && content.trim().length >= 2 && title.length <= config.composer.titleMax &&
        (!config.composer.requireGroup || selectedTopic.isNotBlank())
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val associationTarget = when (linkedType) {
        "comic" -> SearchTarget.Comic
        "book" -> SearchTarget.Book
        else -> SearchTarget.Drama
    }
    val savedAssociations = when (associationTarget) {
        SearchTarget.Drama -> profileState.favorites.map { CommunityAssociationCandidate(it.dramaId, it.name, it.displayCoverUrl, "已收藏广播剧") }
        SearchTarget.Book -> profileState.bookFavorites.map { CommunityAssociationCandidate(it.bookId, it.bookName, it.displayCoverUrl, it.authorName.ifBlank { "已收藏小说" }) }
        SearchTarget.Comic -> emptyList()
    }
    val recentAssociations = when (associationTarget) {
        SearchTarget.Drama -> profileState.playbackRecords.distinctBy { it.dramaId }.map { CommunityAssociationCandidate(it.dramaId, it.name, it.coverImgUrl, it.seriesName.ifBlank { "最近听过" }) }
        SearchTarget.Comic -> profileState.comicReadHistory.map { CommunityAssociationCandidate(it.comicId, it.name, it.coverImgUrl, it.seriesName.ifBlank { "最近阅读" }) }
        SearchTarget.Book -> profileState.bookReadHistory.map { CommunityAssociationCandidate(it.bookId, it.bookName.ifBlank { it.name }, it.coverImgUrl, it.indexName.ifBlank { "最近阅读" }) }
    }

    LaunchedEffect(showAssociation, associationSource, associationKeyword, associationTarget) {
        val keyword = associationKeyword.trim()
        if (showAssociation && associationSource == "search" && !manualAssociation && keyword.length >= 2) {
            delay(350)
            viewModel.search(keyword, associationTarget)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(FoxPage)) {
            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                containerColor = FoxPage,
                topBar = {
                    Row(
                        Modifier.fillMaxWidth().background(FoxSurface).statusBarsPadding().height(58.dp).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("取消", Modifier.appSilentClickable(onClick = onDismiss).padding(vertical = 8.dp), color = FoxInk, fontSize = 16.sp)
                        Text("发帖子", Modifier.weight(1f), fontSize = 20.sp, color = FoxInk, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        Box(
                            modifier = Modifier.width(52.dp).height(38.dp).appSilentClickable(enabled = canPublish) {
                                scope.launch {
                                    val uploads = imageUris.mapIndexedNotNull { index, uri -> withContext(Dispatchers.IO) {
                                        context.contentResolver.openInputStream(uri)?.use { stream ->
                                            val bytes = stream.readBytes()
                                            if (bytes.size.toLong() <= config.composer.maxMediaBytes) CommunityUploadInput(bytes, "community-${System.currentTimeMillis()}-$index.${when (context.contentResolver.getType(uri)) { "image/png" -> "png"; "image/webp" -> "webp"; "image/gif" -> "gif"; else -> "jpg" }}", context.contentResolver.getType(uri) ?: "image/jpeg") else null
                                        }
                                    } }
                                    onPublish(title.trim(), content.trim(), selectedTopic, uploads, selectedTags.toList(), declarationId, linkedType.takeIf { linkedId.isNotBlank() }.orEmpty(), linkedId, linkedTitle, linkedCover)
                                }
                            },
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            if (isSubmitting) MiaoWuLoadingIndicator(compact = true, size = 18.dp, color = FoxBrand, strokeWidth = 2.dp)
                            else Text("发布", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (canPublish) FoxBrand else FoxBrand.copy(alpha = 0.35f))
                        }
                    }
                }
            ) { padding ->
                LazyColumn(
                    Modifier.fillMaxSize().padding(padding).imePadding(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    item {
                        BasicTextField(
                            value = title,
                            onValueChange = { if (it.length <= config.composer.titleMax) title = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(appInputContainerColor())
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 18.sp, color = FoxInk),
                            decorationBox = { inner ->
                                Box {
                                    if (title.isBlank()) Text("优秀的标题更吸引人~", color = FoxMuted, fontSize = 18.sp)
                                    inner()
                                }
                            }
                        )
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("标题", color = FoxMuted, fontSize = 11.sp)
                            Spacer(Modifier.weight(1f))
                            Text("${title.length}/${config.composer.titleMax}", color = FoxMuted, fontSize = 11.sp)
                        }
                        HorizontalDivider(color = FoxLine)
                    }
                    item {
                        BasicTextField(
                            value = content,
                            onValueChange = { if (it.length <= config.composer.contentMax) content = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(155.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(appInputContainerColor())
                                .padding(horizontal = 14.dp, vertical = 16.dp),
                            textStyle = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, color = FoxInk),
                            decorationBox = { inner ->
                                Box {
                                    if (content.isBlank()) Text("分享你的想法~", color = FoxMuted, fontSize = 17.sp)
                                    inner()
                                }
                            }
                        )
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("正文", color = FoxMuted, fontSize = 11.sp)
                            Spacer(Modifier.weight(1f))
                            Text("${content.length}/${config.composer.contentMax}", color = FoxMuted, fontSize = 11.sp)
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("配图", color = FoxInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text("可选 · 最多 ${config.composer.maxMediaCount} 张", color = FoxMuted, fontSize = 11.sp)
                        }
                        LazyRow(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            items(imageUris, key = { it.toString() }) { uri -> Box(Modifier.size(112.dp)) {
                                    AsyncImage(uri, "待发布配图", Modifier.fillMaxSize().clip(RoundedCornerShape(9.dp)), contentScale = ContentScale.Crop)
                                    Surface(Modifier.align(Alignment.TopEnd).size(26.dp).appSilentClickable { imageUris = imageUris - uri }, CircleShape, color = Color.Black.copy(alpha = .58f)) { Box(contentAlignment = Alignment.Center) { Icon(MiaoWuIcons.Close, "移除配图", Modifier.size(15.dp), Color.White) } }
                                }
                            }
                            if (imageUris.size < config.composer.maxMediaCount) item {
                                Surface(
                                    modifier = Modifier.size(112.dp).appSilentClickable { imagePicker.launch("image/*") },
                                    shape = RoundedCornerShape(9.dp),
                                    color = FoxSoft
                                ) {
                                    Box(contentAlignment = Alignment.Center) { Icon(MiaoWuIcons.Add, "添加图片", Modifier.size(34.dp), FoxMuted.copy(alpha = 0.42f)) }
                                }
                            }
                        }
                        HorizontalDivider(color = FoxLine)
                    }
                    item {
                        Column {
                    AppSectionHeader("补充信息", subtitle = "选择圈子、关联作品和内容声明", modifier = Modifier.padding(top = 10.dp, bottom = 3.dp), accentColor = FoxBrand)
                            val groupTags = selectableTopics.firstOrNull { it.id == selectedTopic }?.tags.orEmpty()
                            PublisherSettingRow(MiaoWuIcons.Comment, "选择圈子", selectableTopics.firstOrNull { it.id == selectedTopic }?.name ?: "后台暂未配置可发布圈子", enabled = selectableTopics.isNotEmpty(), onClick = { showGroupPicker = true })
                            PublisherSettingRow(MiaoWuIcons.Drama, "关联作品", linkedTitle.ifBlank { if (config.composer.linkedTypes.isEmpty()) "后台暂未配置关联类型" else "点击填写关联作品" }, enabled = config.composer.linkedTypes.isNotEmpty(), onClick = { showAssociation = true })
                            val selectedTagNames = groupTags.filter { it.id in selectedTags }.joinToString("、") { it.name }
                            PublisherSettingRow(MiaoWuIcons.Campaign, "添加话题", selectedTagNames.ifBlank { if (groupTags.isEmpty()) "当前圈子暂无可选话题" else "选择圈子话题" }, enabled = groupTags.isNotEmpty()) { showTagPicker = true }
                            PublisherSettingRow(MiaoWuIcons.Info, "内容声明", config.composer.declarations.firstOrNull { it.id == declarationId }?.title ?: if (config.composer.declarations.isEmpty()) "后台暂未配置内容声明" else "请选择", enabled = config.composer.declarations.isNotEmpty()) { showDeclarationPicker = true }
                        }
                    }
                }
            }
        }
    }
    if (showGroupPicker) CommunityGroupPickerDialog(
        groups = selectableTopics,
        selectedId = selectedTopic,
        onDismiss = { showGroupPicker = false },
        onSelect = { topic -> selectedTopic = topic.id; selectedTags = emptySet(); showGroupPicker = false }
    )
    if (showAssociation) Dialog(onDismissRequest = { showAssociation = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Scaffold(containerColor = FoxPage, topBar = {
            Column(Modifier.fillMaxWidth().background(FoxSurface).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(Modifier.weight(1f).height(36.dp), RoundedCornerShape(10.dp), appInputContainerColor(compact = true)) {
                        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(MiaoWuIcons.Search, null, Modifier.size(18.dp), FoxMuted)
                            Spacer(Modifier.width(8.dp))
                            BasicTextField(
                                associationKeyword,
                                { associationKeyword = it.take(60); associationSource = "search"; manualAssociation = false },
                                Modifier.weight(1f),
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 15.sp, color = FoxInk),
                                decorationBox = { inner -> Box { if (associationKeyword.isBlank()) Text("搜索广播剧/漫画/小说", color = FoxMuted, fontSize = 15.sp); inner() } }
                            )
                        }
                    }
                    Text("取消", Modifier.appSilentClickable { showAssociation = false }.padding(start = 12.dp, top = 8.dp, bottom = 8.dp), color = FoxInk, fontSize = 15.sp)
                }
                AppScrollablePrimaryTextTabs(
                    tabs = config.composer.linkedTypes.map { it.name },
                    selectedIndex = config.composer.linkedTypes.indexOfFirst { it.id == linkedType }.coerceAtLeast(0),
                    onSelected = { index ->
                        config.composer.linkedTypes.getOrNull(index)?.let { type ->
                            linkedType = type.id
                            associationKeyword = ""
                            associationSource = "saved"
                            manualAssociation = false
                        }
                    },
                    activeTextColor = FoxBrand,
                    inactiveTextColor = FoxInk,
                    indicatorColor = FoxBrand
                )
            }
        }) { padding ->
            if (manualAssociation) {
                Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("填写关联信息", Modifier.weight(1f), fontSize = 18.sp, color = FoxInk, fontWeight = FontWeight.Bold)
                        Text("返回选择", Modifier.appSilentClickable { manualAssociation = false }.padding(8.dp), color = FoxBrand, fontSize = 13.sp)
                    }
                    Text("仅在全站未收录该内容时使用", fontSize = 12.sp, color = FoxMuted)
                    AppTextField(linkedId, { linkedId = it.take(80) }, placeholder = "作品 ID")
                    AppTextField(linkedTitle, { linkedTitle = it.take(120) }, placeholder = "作品标题")
                    AppTextField(linkedCover, { linkedCover = it.take(500) }, placeholder = "封面地址（可选）")
                    Surface(Modifier.fillMaxWidth().appSilentClickable(enabled = linkedId.isNotBlank() && linkedTitle.isNotBlank()) { showAssociation = false }, CircleShape, if (linkedId.isNotBlank() && linkedTitle.isNotBlank()) FoxBrand else FoxBrandSoft) {
                        Text("完成", Modifier.padding(vertical = 12.dp), color = if (linkedId.isNotBlank() && linkedTitle.isNotBlank()) Color.White else FoxMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(padding)) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            AssociationSourceChip("我的收藏", associationSource == "saved") {
                                associationSource = "saved"; associationKeyword = ""
                            }
                        }
                        item {
                            AssociationSourceChip(if (associationTarget == SearchTarget.Drama) "最近听过" else "最近阅读", associationSource == "recent") {
                                associationSource = "recent"; associationKeyword = ""
                            }
                        }
                        item {
                            AssociationSourceChip("全站搜索", associationSource == "search") { associationSource = "search" }
                        }
                    }

                    val localCandidates = if (associationSource == "saved") savedAssociations else recentAssociations
                    when {
                        associationSource != "search" && localCandidates.isEmpty() -> AssociationEmptyState(
                            text = if (associationSource == "saved") "暂无收藏的${associationTarget.label}" else "暂无最近浏览的${associationTarget.label}",
                            onManual = { manualAssociation = true }
                        )
                        associationSource != "search" -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                            items(localCandidates, key = { "association_${associationSource}_${it.id}" }) { item ->
                                AssociationCandidateRow(item) {
                                    linkedId = item.id; linkedTitle = item.title; linkedCover = item.coverUrl.orEmpty(); showAssociation = false
                                }
                            }
                            item { AssociationManualEntry { manualAssociation = true } }
                        }
                        associationKeyword.trim().length < 2 -> AssociationEmptyState("输入至少两个字搜索${associationTarget.label}", onManual = { manualAssociation = true })
                        searchState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { MiaoWuLoadingIndicator() }
                        searchState.error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { AppInlineErrorState(searchState.error ?: "搜索失败", onRetry = { viewModel.search(associationKeyword.trim(), associationTarget) }) }
                        associationTarget == SearchTarget.Book && searchState.bookItems.isNotEmpty() -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                            items(searchState.bookItems, key = { "association_book_${it.bookId}" }) { book ->
                                AssociationCandidateRow(CommunityAssociationCandidate(book.bookId, book.bookName, book.displayCoverUrl, book.authorName.ifBlank { "小说" })) {
                                    linkedId = book.bookId; linkedTitle = book.bookName; linkedCover = book.displayCoverUrl.orEmpty(); showAssociation = false
                                }
                            }
                            item { AssociationManualEntry { manualAssociation = true } }
                        }
                        associationTarget != SearchTarget.Book && (if (associationTarget == SearchTarget.Comic) searchState.comicItems else searchState.items).isNotEmpty() -> {
                            val results = if (associationTarget == SearchTarget.Comic) searchState.comicItems else searchState.items
                            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                                items(results, key = { "association_${associationTarget.name}_${it.dramaId}" }) { drama ->
                                    AssociationCandidateRow(CommunityAssociationCandidate(drama.dramaId, drama.name, drama.displayCoverUrl, drama.authorName.orEmpty().ifBlank { associationTarget.label })) {
                                        linkedId = drama.dramaId; linkedTitle = drama.name; linkedCover = drama.displayCoverUrl.orEmpty(); showAssociation = false
                                    }
                                }
                                item { AssociationManualEntry { manualAssociation = true } }
                            }
                        }
                        else -> AssociationEmptyState("没有找到相关${associationTarget.label}", onManual = { manualAssociation = true })
                    }
                }
            }
        }
    }
    if (showTagPicker) {
        val groupTags = selectableTopics.firstOrNull { it.id == selectedTopic }?.tags.orEmpty()
        val visibleTags = groupTags.filter { tagKeyword.isBlank() || it.name.contains(tagKeyword.trim(), ignoreCase = true) }
        Dialog(onDismissRequest = { showTagPicker = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Scaffold(containerColor = FoxPage, topBar = {
                Row(Modifier.fillMaxWidth().background(FoxSurface).statusBarsPadding().height(58.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(Modifier.weight(1f).height(36.dp), RoundedCornerShape(10.dp), appInputContainerColor(compact = true)) {
                        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(MiaoWuIcons.Search, null, Modifier.size(18.dp), FoxMuted)
                            Spacer(Modifier.width(8.dp))
                            BasicTextField(
                                tagKeyword,
                                { tagKeyword = it.take(40) },
                                Modifier.weight(1f),
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 15.sp, color = FoxInk),
                                decorationBox = { inner -> Box { if (tagKeyword.isBlank()) Text("搜索话题", color = FoxMuted, fontSize = 15.sp); inner() } }
                            )
                        }
                    }
                    Text("完成", Modifier.appSilentClickable { showTagPicker = false }.padding(start = 12.dp, top = 8.dp, bottom = 8.dp), color = FoxBrand, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }) { padding ->
                if (visibleTags.isEmpty()) {
                    AppSearchEmptyState(
                        modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 24.dp),
                        title = if (groupTags.isEmpty()) "当前圈子暂未配置话题" else "没有匹配的话题",
                        subtitle = if (groupTags.isEmpty()) "管理员配置话题后会显示在这里" else "换个关键词试试吧～"
                    )
                }
                else LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(visibleTags, key = { it.id }) { tag ->
                        val selected = tag.id in selectedTags
                        Row(
                            modifier = Modifier.fillMaxWidth().appSilentClickable {
                                selectedTags = if (selected) selectedTags - tag.id else if (selectedTags.size < 5) selectedTags + tag.id else selectedTags
                            }.padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("#", color = FoxBrand, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(10.dp))
                            Text(tag.name, Modifier.weight(1f), color = FoxInk, fontSize = 16.sp)
                            if (selected) Icon(MiaoWuIcons.Check, "已选择", Modifier.size(20.dp), FoxBrand)
                        }
                        HorizontalDivider(Modifier.padding(start = 48.dp), color = FoxLine)
                    }
                }
            }
        }
    }
    if (showDeclarationPicker) Dialog(onDismissRequest = { showDeclarationPicker = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)).appSilentClickable { showDeclarationPicker = false }) {
            Surface(Modifier.fillMaxWidth().align(Alignment.BottomCenter).navigationBarsPadding(), RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp), FoxSurface) {
                Column {
                    Spacer(Modifier.height(18.dp))
                    Text("选择内容声明", Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = FoxInk, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("内容声明仅作标注展示，不影响作品流量", Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = FoxMuted, fontSize = 12.sp)
                    val options = listOf(null) + config.composer.declarations
                    options.forEach { declaration ->
                        val id = declaration?.id.orEmpty()
                        Row(Modifier.fillMaxWidth().height(56.dp).appSilentClickable { declarationId = id; showDeclarationPicker = false }.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(declaration?.title ?: "无需声明", Modifier.weight(1f), color = FoxInk, fontSize = 15.sp)
                            if (declarationId == id) Icon(MiaoWuIcons.Check, "已选择", Modifier.size(20.dp), FoxBrand)
                        }
                        HorizontalDivider(color = FoxLine)
                    }
                }
            }
        }
    }
}

@Composable
private fun AssociationSourceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.appSilentClickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) FoxSurface else FoxSoft,
        border = if (selected) BorderStroke(1.dp, FoxBrand) else null
    ) {
        Text(label, Modifier.padding(horizontal = 13.dp, vertical = 7.dp), color = if (selected) FoxBrand else FoxInk, fontSize = 13.sp)
    }
}

@Composable
private fun AssociationCandidateRow(item: CommunityAssociationCandidate, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().appSilentClickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppMediaCover(model = item.coverUrl, contentDescription = item.title, modifier = Modifier.size(62.dp), shape = RoundedCornerShape(8.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AppMediaTitle(text = item.title, color = FoxInk, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), fontWeight = FontWeight.SemiBold)
            Text(item.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, color = FoxMuted, fontSize = 12.sp)
        }
        Icon(MiaoWuIcons.ChevronRight, null, Modifier.size(20.dp), FoxMuted)
    }
    HorizontalDivider(Modifier.padding(start = 90.dp), color = FoxLine)
}

@Composable
private fun AssociationManualEntry(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().appSilentClickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(MiaoWuIcons.Edit, null, Modifier.size(17.dp), FoxBrand)
        Spacer(Modifier.width(7.dp))
        Text("找不到内容？手动填写", color = FoxBrand, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun AssociationEmptyState(text: String, onManual: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AppSearchEmptyState(
            modifier = Modifier.fillMaxWidth(),
            title = text,
            subtitle = "也可以手动填写关联信息"
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "手动填写关联信息",
            Modifier.appSilentClickable(onClick = onManual).padding(8.dp),
            color = FoxBrand,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun CommunityGroupPickerDialog(
    groups: List<CommunityTopic>,
    selectedId: String,
    onDismiss: () -> Unit,
    onSelect: (CommunityTopic) -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Scaffold(containerColor = FoxPage, topBar = {
            Column(Modifier.fillMaxWidth().background(FoxSurface).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    FoxSmallAction(MiaoWuIcons.Back, "返回", onDismiss)
                    Text("选择圈子", Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = FoxInk, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(36.dp))
                }
                Row(Modifier.padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("我的圈子", color = FoxInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(7.dp)); Box(Modifier.width(16.dp).height(3.dp).clip(CircleShape).background(FoxBrand))
                    }
                    Text("热门圈子", color = FoxMuted, fontSize = 16.sp)
                }
                Spacer(Modifier.height(9.dp))
            }
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(groups, key = { "picker_group_${it.id}" }) { group ->
                    Row(Modifier.fillMaxWidth().appSilentClickable { onSelect(group) }.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppMediaCover(model = group.coverUrl, contentDescription = group.name, modifier = Modifier.width(48.dp).height(64.dp), shape = RoundedCornerShape(7.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(group.name, color = FoxInk, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Text(group.description, maxLines = 1, overflow = TextOverflow.Ellipsis, color = FoxMuted, fontSize = 12.sp)
        Text("${group.memberCount} 位成员", color = FoxMuted, fontSize = 11.sp)
                        }
                        if (selectedId == group.id) Icon(MiaoWuIcons.Check, "已选择", Modifier.size(20.dp), FoxBrand)
                    }
                    HorizontalDivider(Modifier.padding(start = 74.dp), color = FoxLine)
                }
            }
        }
    }
}

@Composable
private fun PublisherSettingRow(icon: Int, title: String, description: String, enabled: Boolean = true, onClick: (() -> Unit)? = null) {
    val contentAlpha = if (enabled) 1f else 0.45f
    Row(Modifier.fillMaxWidth().height(52.dp).then(if (enabled && onClick != null) Modifier.appSilentClickable(onClick = onClick) else Modifier), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), FoxMuted.copy(alpha = 0.72f * contentAlpha))
        Spacer(Modifier.width(13.dp))
        Text(title, Modifier.weight(1f), color = FoxInk.copy(alpha = contentAlpha), fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Text(description, modifier = Modifier.width(172.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.End, fontSize = 12.sp, color = FoxMuted.copy(alpha = contentAlpha))
        if (enabled && onClick != null) {
            Spacer(Modifier.width(5.dp))
            Icon(MiaoWuIcons.ChevronRight, null, Modifier.size(18.dp), FoxMuted)
        }
    }
    HorizontalDivider(color = FoxLine)
}

@Composable
private fun FoxPostDetailDialog(
    post: CommunityPost,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onLike: () -> Unit,
    onFollow: () -> Unit,
    onOpenUser: (String) -> Unit,
    onReply: (String, (Boolean) -> Unit) -> Unit,
    onReplyTo: ((String, String, String, String, (Boolean) -> Unit) -> Unit)? = null,
    onEditPost: ((String, String, (Boolean) -> Unit) -> Unit)? = null,
    onDeletePost: () -> Unit,
    onDeleteReply: (String) -> Unit,
    onLikeReply: ((String) -> Unit)? = null,
    onEditReply: ((CommunityReply, String, (Boolean) -> Unit) -> Unit)? = null,
    onReportReply: ((String, String) -> Unit)? = null,
    onOpenLinkedContent: (String, String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onBookmark: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onReport: ((String, String) -> Unit)? = null
) {
    var replyText by remember(post.id) { mutableStateOf("") }
    var replySubmitting by remember(post.id) { mutableStateOf(false) }
    var replyTarget by remember(post.id) { mutableStateOf<CommunityReply?>(null) }
    var reportReply by remember(post.id) { mutableStateOf<CommunityReply?>(null) }
    var replyReportReason by remember(post.id) { mutableStateOf("") }
    var showEditPost by remember(post.id) { mutableStateOf(false) }
    var editTitle by remember(post.id) { mutableStateOf(post.title) }
    var editContent by remember(post.id) { mutableStateOf(post.content) }
    var editSubmitting by remember(post.id) { mutableStateOf(false) }
    var editReply by remember(post.id) { mutableStateOf<CommunityReply?>(null) }
    var editReplyContent by remember(post.id) { mutableStateOf("") }
    var editReplySubmitting by remember(post.id) { mutableStateOf(false) }
    var replySort by remember(post.id) { mutableStateOf("latest") }
    val displayedReplies = if (replySort == "hot") {
        post.replies.sortedWith(compareByDescending<CommunityReply> { it.likeCount }.thenByDescending { it.createdAt })
    } else {
        post.replies.sortedBy { it.createdAt }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(FoxPage)) {
            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                containerColor = FoxPage,
                topBar = {
                    Row(Modifier.fillMaxWidth().background(FoxSurface).statusBarsPadding().height(58.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(CircleShape).background(FoxSoft).appSilentClickable(onClick = onDismiss), contentAlignment = Alignment.Center) { Icon(MiaoWuIcons.Back, "返回", Modifier.size(21.dp), FoxInk) }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(post.topicName.ifBlank { "社区" }, color = FoxInk, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("帖子详情", color = FoxMuted, fontSize = 11.sp)
                        }
                        Surface(Modifier.appSilentClickable { onOpenGroup(post.topic) }, CircleShape, FoxBrandSoft) {
                            Text("去逛逛", Modifier.padding(horizontal = 13.dp, vertical = 8.dp), color = FoxBrand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                bottomBar = {
                    Column(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding().imePadding().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        replyTarget?.let { target ->
                            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("回复 @${target.nickname.ifBlank { "喵友" }}", Modifier.weight(1f), color = FoxBrand, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                FoxSmallAction(MiaoWuIcons.Close, "取消回复", onClick = { replyTarget = null }, size = 28.dp, iconSize = 16.dp)
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(Modifier.weight(1f).height(42.dp), RoundedCornerShape(12.dp), appInputContainerColor()) {
                                BasicTextField(replyText, { if (it.length <= 800) replyText = it }, Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp), singleLine = true, textStyle = TextStyle(fontSize = 14.sp, color = FoxInk), decorationBox = { inner -> Box { if (replyText.isBlank()) Text(if (replyTarget == null) "就差你的神评了" else "回复 @${replyTarget?.nickname.orEmpty()}", color = FoxMuted, fontSize = 14.sp); inner() } })
                            }
                            Box(
                                Modifier.size(44.dp).clip(CircleShape).appSilentClickable(onClick = onLike),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(if (post.liked) MiaoWuIcons.Favorite else MiaoWuIcons.FavoriteBorder, "点赞", Modifier.size(22.dp), if (post.liked) FoxBrand else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(
                                modifier = Modifier.size(44.dp).appSilentClickable(enabled = !replySubmitting && replyText.trim().length >= 2) {
                                    replySubmitting = true
                                    val target = replyTarget
                                    if (target != null && onReplyTo != null) {
                                        onReplyTo.invoke(replyText, target.id, target.userId, target.nickname) { success ->
                                            replySubmitting = false
                                            if (success) {
                                                replyText = ""
                                                replyTarget = null
                                            }
                                        }
                                    } else {
                                        onReply(replyText) { success ->
                                            replySubmitting = false
                                            if (success) replyText = ""
                                        }
                                    }
                                },
                                shape = CircleShape,
                                color = FoxBrand
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (replySubmitting) MiaoWuLoadingIndicator(compact = true, size = 18.dp, color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                    else Icon(MiaoWuIcons.Send, "发送回复", Modifier.size(19.dp), MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        }
                    }
                }
            ) { padding ->
                if (isLoading && post.replies.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { MiaoWuLoadingIndicator() }
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(top = 10.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        item {
                            FoxPostCard(post, null, onLike, {}, onFollow, onOpenUser, onDeletePost, onOpenLinkedContent, onBookmark, onShare, onReport, onEdit = onEditPost?.let { { editTitle = post.title; editContent = post.content; showEditPost = true } })
                        }
                        item {
                            Surface(Modifier.fillMaxWidth().padding(horizontal = 6.dp), color = FoxSurface) {
                                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("评论 ${post.replyCount}", Modifier.weight(1f), color = FoxInk, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                                     Row(
                                         modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(FoxSoft).padding(3.dp),
                                         horizontalArrangement = Arrangement.spacedBy(2.dp)
                                     ) {
                                         listOf("hot" to "热度", "latest" to "时间").forEach { (sort, label) ->
                                             Surface(
                                                 modifier = Modifier.appSilentClickable { replySort = sort },
                                                 shape = RoundedCornerShape(5.dp),
                                                 color = if (replySort == sort) FoxSurface else Color.Transparent
                                             ) {
                                                 Text(label, Modifier.padding(horizontal = 8.dp, vertical = 5.dp), color = if (replySort == sort) FoxBrand else FoxMuted, fontSize = 12.sp, fontWeight = if (replySort == sort) FontWeight.Bold else FontWeight.Normal)
                                             }
                                         }
                                     }
                                 }
                             }
                         }
                         if (displayedReplies.isEmpty()) item { Surface(Modifier.fillMaxWidth().padding(horizontal = 6.dp), color = FoxSurface) { AppInlineEmptyState("还没有回复，来聊第一句吧") } }
                         else items(displayedReplies, key = { it.id }) { reply ->
                            val replyIndent = if (reply.parentReplyId.isNullOrBlank()) 0.dp else 24.dp
                            Surface(Modifier.fillMaxWidth().padding(start = replyIndent, end = 6.dp), color = FoxSurface) {
                                FoxReplyRow(
                                    reply,
                                    onOpenUser = { onOpenUser(reply.userId) },
                                     onReply = { replyTarget = reply },
                                     onDelete = { onDeleteReply(reply.id) },
                                     onLike = onLikeReply?.let { { it(reply.id) } },
                                     onEdit = if (reply.isOwn && onEditReply != null) {
                                        { editReply = reply; editReplyContent = reply.content }
                                    } else null,
                                    onReport = if (onReportReply != null) {
                                        {
                                            replyReportReason = ""
                                            reportReply = reply
                                        }
                                    } else null
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    reportReply?.let { reply ->
        AppAlertDialog(
            onDismissRequest = { reportReply = null },
            title = { Text("举报回复") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("请说明这条回复存在的问题，平台会尽快处理。", color = FoxMuted, fontSize = 13.sp)
                    AppTextField(
                        replyReportReason,
                        { replyReportReason = it.take(120) },
                        Modifier.fillMaxWidth(),
                        placeholder = "请说明举报原因",
                        singleLine = false
                    )
                }
            },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "提交",
                    dismissText = "取消",
                    onConfirm = {
                        if (replyReportReason.isNotBlank()) {
                            onReportReply?.invoke(reply.id, replyReportReason.trim())
                            replyReportReason = ""
                            reportReply = null
                        }
                    },
                    onDismiss = { reportReply = null }
                )
            },
            dismissButton = {}
        )
    }
    if (showEditPost && onEditPost != null) {
        AppAlertDialog(
            onDismissRequest = { if (!editSubmitting) showEditPost = false },
            title = { Text("编辑帖子") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppTextField(editTitle, { editTitle = it.take(160) }, placeholder = "标题（可选）")
                    AppTextField(editContent, { editContent = it.take(8000) }, placeholder = "正文内容", singleLine = false)
                }
            },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = if (editSubmitting) "保存中" else "保存",
                    dismissText = "取消",
                    onConfirm = {
                        if (!editSubmitting && editContent.trim().length >= 2) {
                            editSubmitting = true
                            onEditPost.invoke(editTitle, editContent) { success ->
                                editSubmitting = false
                                if (success) showEditPost = false
                            }
                        }
                    },
                    onDismiss = { if (!editSubmitting) showEditPost = false }
                )
            },
            dismissButton = {}
        )
    }
    editReply?.let { reply ->
        if (onEditReply != null) {
            AppAlertDialog(
                onDismissRequest = { if (!editReplySubmitting) editReply = null },
                title = { Text("编辑回复") },
                text = {
                    AppTextField(
                        editReplyContent,
                        { editReplyContent = it.take(800) },
                        Modifier.fillMaxWidth(),
                        placeholder = "回复内容",
                        singleLine = false
                    )
                },
                confirmButton = {
                    AppDialogButtonRow(
                        confirmText = if (editReplySubmitting) "保存中" else "保存",
                        dismissText = "取消",
                        onConfirm = {
                            if (!editReplySubmitting && editReplyContent.trim().length >= 2) {
                                editReplySubmitting = true
                                onEditReply.invoke(reply, editReplyContent) { success ->
                                    editReplySubmitting = false
                                    if (success) editReply = null
                                }
                            }
                        },
                        onDismiss = { if (!editReplySubmitting) editReply = null }
                    )
                },
                dismissButton = {}
            )
        }
    }
}

private fun communityAccentForTopic(topicId: String): String = when (topicId) {
    "drama" -> "blue"
    "voice" -> "indigo"
    "comic" -> "pink"
    "novel" -> "amber"
    "creation" -> "teal"
    "chat" -> "orange"
    else -> "red"
}

@Composable
private fun FoxReplyRow(
    reply: CommunityReply,
    onOpenUser: () -> Unit,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onLike: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onReport: (() -> Unit)? = null
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.Top) {
        AppMediaCover(
            model = reply.avatarUrl,
            contentDescription = reply.nickname,
            modifier = Modifier.size(46.dp).appSilentClickable(onClick = onOpenUser),
            shape = CircleShape
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).appSilentClickable(onClick = onOpenUser), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(reply.nickname.ifBlank { "喵友" }, Modifier.weight(1f), color = FoxMuted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(foxRelativeTime(reply.createdAt), fontSize = 11.sp, color = FoxMuted)
            }
            reply.replyToNickname?.takeIf { it.isNotBlank() }?.let { target ->
                Text("回复 @$target", color = FoxBrand, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(reply.content, color = FoxInk, fontSize = 15.sp, lineHeight = 21.sp)
        }
         if (onLike != null) {
             Row(
                 Modifier.appSilentClickable(onClick = onLike).padding(horizontal = 5.dp, vertical = 6.dp),
                 verticalAlignment = Alignment.CenterVertically,
                 horizontalArrangement = Arrangement.spacedBy(3.dp)
             ) {
                 Icon(if (reply.liked) MiaoWuIcons.Favorite else MiaoWuIcons.FavoriteBorder, "点赞回复", Modifier.size(17.dp), if (reply.liked) FoxBrand else FoxMuted)
                 if (reply.likeCount > 0) Text(reply.likeCount.toString(), color = if (reply.liked) FoxBrand else FoxMuted, fontSize = 11.sp)
             }
         }
         FoxSmallAction(MiaoWuIcons.Comment, "回复", onReply)
        if (reply.isOwn) {
            if (onEdit != null) FoxSmallAction(MiaoWuIcons.Edit, "编辑回复", onEdit)
            FoxSmallAction(MiaoWuIcons.Delete, "删除回复", onDelete)
        } else if (onReport != null) {
            FoxSmallAction(MiaoWuIcons.MoreHoriz, "举报回复", onReport)
        }
    }
}

@Composable
fun CommunityUserPage(
    viewModel: MainViewModel,
    userId: String,
    onBack: () -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenLinkedContent: (String, String) -> Unit,
    bottomContentPadding: Dp = 96.dp
) {
    val state by viewModel.communityState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    fun shareCommunityPost(postId: String) {
        viewModel.shareCommunityPost(postId)
        val post = (listOfNotNull(state.selectedPost) + state.selectedUserPosts)
            .firstOrNull { it.id == postId }
        if (post != null) launchCommunityPostShare(context, post)
    }
    val communityGroups = state.config.groups.ifEmpty { state.topics }
    var selectedTab by remember(userId) { mutableStateOf("profile") }
    var relationPage by remember(userId) { mutableStateOf<String?>(null) }
    var showCreateCircle by remember(userId) { mutableStateOf(false) }
    var showCreateTopic by remember(userId) { mutableStateOf(false) }
    var showEditProfile by remember(userId) { mutableStateOf(false) }
    var showTopicGroupPicker by remember(userId) { mutableStateOf(false) }
    var editNickname by remember(userId) { mutableStateOf("") }
    var editSignature by remember(userId) { mutableStateOf("") }
    var circleCoverUrl by remember(userId) { mutableStateOf("") }
    var circleCoverUploading by remember(userId) { mutableStateOf(false) }
    var circleName by remember(userId) { mutableStateOf("") }
    var circleDescription by remember(userId) { mutableStateOf("") }
    var circleAnnouncement by remember(userId) { mutableStateOf("") }
    var circleIntro by remember(userId) { mutableStateOf("") }
    var circleRules by remember(userId) { mutableStateOf("") }
    var editingCircle by remember(userId) { mutableStateOf<CommunityTopic?>(null) }
    var topicName by remember(userId) { mutableStateOf("") }
    var topicDescription by remember(userId) { mutableStateOf("") }
    var topicGroupId by remember(userId) { mutableStateOf("") }
    var editingTopic by remember(userId) { mutableStateOf<CommunityUserTopic?>(null) }
    var pendingDeleteGroup by remember(userId) { mutableStateOf<CommunityTopic?>(null) }
    var pendingDeleteTopic by remember(userId) { mutableStateOf<CommunityUserTopic?>(null) }
    var showUserReport by remember(userId) { mutableStateOf(false) }
    var userReportReason by remember(userId) { mutableStateOf("") }
    val avatarScope = rememberCoroutineScope()
    val avatarLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null || profileState.isAvatarUploading) return@rememberLauncherForActivityResult
        avatarScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
                    mimeType to readCommunityAvatarBytes(context, uri)
                }
            }
            result.onSuccess { (mimeType, bytes) ->
                if (bytes.isEmpty()) {
                    AppGlobalDialog.show("读取图片失败，请重新选择")
                } else {
                    val extension = when {
                        mimeType.contains("png", ignoreCase = true) -> "png"
                        mimeType.contains("webp", ignoreCase = true) -> "webp"
                        else -> "jpg"
                    }
                    viewModel.uploadAvatar("community_avatar_${System.currentTimeMillis()}.$extension", mimeType, bytes)
                }
            }.onFailure { error -> AppGlobalDialog.show(error.message ?: "读取图片失败，请重新选择") }
        }
    }
    val coverLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null || circleCoverUploading) return@rememberLauncherForActivityResult
        circleCoverUploading = true
        avatarScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
                    mimeType to readCommunityImageBytes(context, uri, CommunityMaxCoverUploadBytes, "圈子封面")
                }
            }
            result.onSuccess { (mimeType, bytes) ->
                if (bytes.isEmpty()) {
                    circleCoverUploading = false
                    AppGlobalDialog.show("读取图片失败，请重新选择")
                } else {
                    val extension = when {
                        mimeType.contains("png", ignoreCase = true) -> "png"
                        mimeType.contains("webp", ignoreCase = true) -> "webp"
                        else -> "jpg"
                    }
                    viewModel.uploadCommunityImage(bytes, "community_cover_${System.currentTimeMillis()}.$extension", mimeType) { url ->
                        circleCoverUploading = false
                        if (!url.isNullOrBlank()) circleCoverUrl = url
                    }
                }
            }.onFailure { error ->
                circleCoverUploading = false
                AppGlobalDialog.show(error.message ?: "读取图片失败，请重新选择")
            }
        }
    }
    LaunchedEffect(userId) { viewModel.loadCommunityUserProfile(userId) }
    LaunchedEffect(userId, state.selectedUser?.isOwn) {
        if (state.selectedUser?.isOwn == true) viewModel.loadCommunityCreatedContent()
    }
    LaunchedEffect(userId, profileState.avatarVersion) {
        if (state.selectedUser?.isOwn == true && profileState.avatarVersion > 0L) {
            viewModel.loadCommunityUserProfile(userId)
        }
    }
    val exitUserPage = {
        if (state.scope == "bookmarks") viewModel.loadCommunity(refresh = true, scope = "recommend", topic = "recommend")
        onBack()
    }

    Box(Modifier.fillMaxSize()) {
        MiaoWuScreenBackground {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    AppPageHeader(
                        title = "社区主页",
                        subtitle = state.selectedUser?.nickname?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "个人资料",
                        modifier = Modifier.padding(horizontal = 18.dp),
                         onBack = exitUserPage,
                        actions = {
                            if (state.selectedUser?.isOwn == true) {
                                FoxCircleAction(MiaoWuIcons.Edit, "编辑资料", {
                                    editNickname = state.selectedUser?.nickname.orEmpty()
                                    editSignature = state.selectedUser?.signature.orEmpty().takeUnless { it == "这个人很神秘，还没有留下签名" }.orEmpty()
                                    showEditProfile = true
                                })
                            } else if (state.selectedUser != null) {
                                FoxCircleAction(MiaoWuIcons.MoreHoriz, "举报用户", {
                                    userReportReason = ""
                                    showUserReport = true
                                })
                            }
                            FoxCircleAction(MiaoWuIcons.Share, "分享主页", {
                                state.selectedUser?.let { profile ->
                                    runCatching {
                                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "${profile.nickname} 的社区主页\nID：${profile.account.ifBlank { profile.userId }}")
                                        }, "分享用户主页"))
                                    }
                                }
                            })
                        }
                    )
                }
            ) { padding ->
            when {
                state.userProfileLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    MiaoWuLoadingIndicator()
                }
                state.userProfileError != null -> Box(
                    Modifier.fillMaxSize().padding(padding).padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AppInlineErrorState(
                        message = state.userProfileError ?: "用户主页加载失败",
                        onRetry = { viewModel.loadCommunityUserProfile(userId) }
                    )
                }
                state.selectedUser != null -> {
                    val profile = state.selectedUser!!
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                                shape = RoundedCornerShape(20.dp),
                                color = FoxSurface
                            ) {
                                Column(
                                    Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(92.dp)
                                                .clip(CircleShape)
                                                .appSilentClickable(enabled = profile.isOwn && !profileState.isAvatarUploading) {
                                                    avatarLauncher.launch("image/*")
                                                }
                                        ) {
                                            AppMediaCover(model = profile.avatarUrl, contentDescription = profile.nickname, modifier = Modifier.fillMaxSize(), shape = CircleShape)
                                            if (profile.isOwn) {
                                                Surface(
                                                    modifier = Modifier.align(Alignment.BottomEnd).size(28.dp),
                                                    shape = CircleShape,
                                                    color = FoxBrand,
                                                    border = BorderStroke(2.dp, FoxSurface)
                                                ) {
                                                    Icon(
                                                        MiaoWuIcons.Edit,
                                                        if (profileState.isAvatarUploading) "头像上传中" else "更换头像",
                                                        Modifier.padding(6.dp),
                                                        Color.White
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.width(14.dp))
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                                Text(profile.nickname.ifBlank { "喵友" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                                                if (profile.isVip) Surface(shape = CircleShape, color = FoxBrandSoft) {
                                                    Text(profile.vipLevel, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, color = FoxBrand)
                                                }
                                            }
                                            Text("ID：${profile.account.ifBlank { profile.userId }}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(profile.signature, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                        CommunityProfileStat(profile.followingCount, "关注") { relationPage = "following" }
                                        CommunityProfileStat(profile.followerCount, "粉丝") { relationPage = "followers" }
                                        CommunityProfileStat(profile.postCount, "动态") { selectedTab = "dynamic" }
                                    }
                                    if (!profile.isOwn) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Surface(Modifier.weight(1f).appSilentClickable { selectedTab = "dynamic" }, shape = CircleShape, color = FoxSoft) {
                                                Text("查看动态", Modifier.padding(vertical = 10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.Bold)
                                            }
                                            Surface(
                                                modifier = Modifier.weight(1f).appSilentClickable { viewModel.toggleCommunityFollow(profile.userId) },
                                                shape = CircleShape,
                                                color = if (profile.followed) FoxSoft else FoxBrand
                                            ) {
                                                Text(if (profile.followed) "已关注" else "+ 关注", Modifier.padding(vertical = 10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = if (profile.followed) FoxMuted else Color.White, fontWeight = FontWeight.Black)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Surface(Modifier.fillMaxWidth().padding(horizontal = 14.dp), shape = RoundedCornerShape(20.dp), color = FoxSurface) {
                                val profileTabs = buildList {
                                    add("profile" to "资料")
                                    add("dynamic" to "动态")
                                    if (profile.isOwn) add("bookmarks" to "收藏")
                                }
                                AppPrimaryTextTabs(
                                    tabs = profileTabs.map { it.second },
                                    selectedIndex = profileTabs.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0),
                                    onSelected = { index -> profileTabs.getOrNull(index)?.first?.let {
                                        selectedTab = it
                                        if (it == "bookmarks") viewModel.loadCommunity(refresh = true, scope = "bookmarks", topic = "recommend")
                                    } },
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
                                    activeTextColor = FoxBrand,
                                    inactiveTextColor = FoxMuted,
                                    indicatorColor = FoxBrand
                                )
                            }
                        }
                        if (selectedTab == "profile") {
                            item {
                                Surface(Modifier.fillMaxWidth().padding(horizontal = 14.dp), shape = RoundedCornerShape(20.dp), color = FoxSurface) {
                                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Text("基本信息", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                                        ProfileInfoLine("签名", profile.signature)
                                        ProfileInfoLine("账号", profile.account.ifBlank { profile.userId })
                                        ProfileInfoLine("社区动态", "${profile.postCount} 条")
                                        if (profile.region.isNotBlank()) ProfileInfoLine("地区", profile.region)
                                    }
                                }
                            }
                            if (profile.isOwn) {
                                item {
                                    CommunityCreatorDashboard(
                                        state = state,
                                        onCreateCircle = {
                                            editingCircle = null
                                            circleName = ""
                                            circleDescription = ""
                                            circleAnnouncement = ""
                                            circleIntro = ""
                                            circleRules = ""
                                            circleCoverUrl = ""
                                            circleCoverUploading = false
                                            showCreateCircle = true
                                        },
                                        onEditGroup = { group ->
                                            editingCircle = group
                                            circleName = group.name
                                            circleDescription = group.description
                                            circleAnnouncement = group.announcement
                                            circleIntro = group.intro
                                            circleRules = group.rules
                                            circleCoverUrl = group.coverUrl.orEmpty()
                                            circleCoverUploading = false
                                            showCreateCircle = true
                                        },
                                        onCreateTopic = {
                                            editingTopic = null
                                            topicName = ""
                                            topicDescription = ""
                                            topicGroupId = communityGroups.firstOrNull { it.id != "recommend" }?.id.orEmpty()
                                            showCreateTopic = true
                                        },
                                        onEditTopic = { topic ->
                                            editingTopic = topic
                                            topicName = topic.name
                                            topicDescription = topic.description
                                            topicGroupId = topic.groupId
                                            showCreateTopic = true
                                        },
                                        onDeleteGroup = { pendingDeleteGroup = it },
                                        onDeleteTopic = { pendingDeleteTopic = it }
                                    )
                                }
                            }
                        } else if (selectedTab == "dynamic") {
                            item { Text("社区动态 ${profile.postCount}", Modifier.padding(horizontal = 18.dp, vertical = 4.dp), color = FoxInk, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black) }
                            if (state.selectedUserPosts.isEmpty()) item {
                                Surface(
                                    Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                                    shape = RoundedCornerShape(20.dp),
                                    color = FoxSurface
                                ) {
                                    AppSearchEmptyState(
                                        modifier = Modifier.fillMaxWidth().height(260.dp),
                                        title = "还没有发布社区动态",
                                        subtitle = "发布后的动态会显示在这里"
                                    )
                                }
                            } else items(state.selectedUserPosts, key = { it.id }) { post ->
                                FoxPostCard(
                                    post = post,
                                    onOpen = { viewModel.loadCommunityPost(post.id) },
                                    onLike = { viewModel.toggleCommunityLike(post.id) },
                                    onReply = { viewModel.loadCommunityPost(post.id) },
                                    onFollow = { viewModel.toggleCommunityFollow(post.userId) },
                                    onOpenUser = onOpenUser,
                                    onDelete = { viewModel.deleteCommunityPost(post.id) },
                                    onOpenLinkedContent = onOpenLinkedContent,
                                    onBookmark = { viewModel.toggleCommunityBookmark(post.id) },
                                     onShare = { shareCommunityPost(post.id) },
                                    onReport = { reason, detail -> viewModel.reportCommunityContent("post", post.id, reason, detail) {} },
                                    onEdit = if (post.isOwn) { { viewModel.loadCommunityPost(post.id) } } else null
                                )
                            }
                        } else {
                            item { Text("我的收藏 ${state.total}", Modifier.padding(horizontal = 18.dp, vertical = 4.dp), color = FoxInk, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black) }
                            when {
                                state.isLoading && state.posts.isEmpty() -> item { Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) { MiaoWuLoadingIndicator() } }
                                state.posts.isEmpty() -> item {
                                    Surface(Modifier.fillMaxWidth().padding(horizontal = 14.dp), shape = RoundedCornerShape(20.dp), color = FoxSurface) {
                                        AppSearchEmptyState(modifier = Modifier.fillMaxWidth().height(260.dp), title = "还没有收藏帖子", subtitle = "在帖子详情点击收藏，之后可以在这里快速找回")
                                    }
                                }
                                else -> items(state.posts, key = { "bookmark_${it.id}" }) { post ->
                                    FoxPostCard(
                                        post = post,
                                        onOpen = { viewModel.loadCommunityPost(post.id) },
                                        onLike = { viewModel.toggleCommunityLike(post.id) },
                                        onReply = { viewModel.loadCommunityPost(post.id) },
                                        onFollow = { viewModel.toggleCommunityFollow(post.userId) },
                                        onOpenUser = onOpenUser,
                                        onDelete = { viewModel.deleteCommunityPost(post.id) },
                                        onOpenLinkedContent = onOpenLinkedContent,
                                        onBookmark = { viewModel.toggleCommunityBookmark(post.id) },
                                         onShare = { shareCommunityPost(post.id) },
                                        onReport = { reason, detail -> viewModel.reportCommunityContent("post", post.id, reason, detail) {} },
                                        onEdit = if (post.isOwn) { { viewModel.loadCommunityPost(post.id) } } else null
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.selectedPost?.let { post ->
        FoxPostDetailDialog(
            post = post,
            isLoading = state.detailLoading,
            onDismiss = viewModel::closeCommunityPost,
            onLike = { viewModel.toggleCommunityLike(post.id) },
            onFollow = { viewModel.toggleCommunityFollow(post.userId) },
            onOpenUser = onOpenUser,
            onReply = { text, done -> viewModel.replyCommunityPost(post.id, text, done) },
            onReplyTo = { text, parentReplyId, replyToUserId, replyToNickname, done ->
                viewModel.replyCommunityPost(post.id, text, parentReplyId, replyToUserId, replyToNickname, done)
            },
            onEditPost = { title, content, done -> viewModel.updateCommunityPost(post, title, content, done) },
            onDeletePost = { viewModel.deleteCommunityPost(post.id) },
             onDeleteReply = viewModel::deleteCommunityReply,
             onLikeReply = viewModel::toggleCommunityReplyLike,
             onEditReply = { reply, content, done -> viewModel.updateCommunityReply(reply, content, done) },
             onReportReply = { replyId, reason -> viewModel.reportCommunityContent("reply", replyId, reason, "") {} },
             onOpenLinkedContent = onOpenLinkedContent,
             onOpenGroup = { topicId ->
                 viewModel.closeCommunityPost()
                 viewModel.loadCommunity(refresh = true, scope = "recommend", topic = topicId)
              onBack()
             },
             onBookmark = { viewModel.toggleCommunityBookmark(post.id) },
             onShare = { shareCommunityPost(post.id) },
             onReport = { reason, detail -> viewModel.reportCommunityContent("post", post.id, reason, detail) {} }
         )
    }
    AppPageCoverHost(
        target = relationPage,
        modifier = Modifier.zIndex(20f)
    ) { relation ->
        CommunityRelationPage(
            viewModel = viewModel,
            userId = userId,
            relation = relation,
            onBack = { relationPage = null; viewModel.clearCommunityRelations() },
            onOpenUser = onOpenUser
        )
    }

    if (showCreateCircle) {
        AppAlertDialog(
            onDismissRequest = { showCreateCircle = false; editingCircle = null },
            title = { Text(if (editingCircle == null) "创建圈子" else "编辑圈子") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (editingCircle == null) "创建一个属于你的兴趣空间，创建后会自动加入并展示在社区圈子列表。" else "更新圈子资料，已加入的成员和历史内容都会保留。", color = FoxMuted, fontSize = 13.sp)
                    AppTextField(circleName, { circleName = it.take(40) }, placeholder = "圈子名称（至少 2 个字）")
                    AppTextField(circleDescription, { circleDescription = it.take(500) }, placeholder = "圈子简介（至少 4 个字）", singleLine = false)
                    AppTextField(circleAnnouncement, { circleAnnouncement = it.take(500) }, placeholder = "圈子公告（可选）", singleLine = false)
                    AppTextField(circleIntro, { circleIntro = it.take(2000) }, placeholder = "详细介绍（可选）", singleLine = false)
                    AppTextField(circleRules, { circleRules = it.take(2000) }, placeholder = "圈规（可选）", singleLine = false)
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(126.dp).appSilentClickable(enabled = !circleCoverUploading) { coverLauncher.launch("image/*") },
                        shape = RoundedCornerShape(14.dp),
                        color = FoxSoft
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            if (circleCoverUrl.isNotBlank()) {
                                AppMediaCover(model = circleCoverUrl, contentDescription = "圈子封面", modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(14.dp))
                            } else {
                                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Icon(MiaoWuIcons.Image, "添加圈子封面", Modifier.size(28.dp), FoxMuted)
                                    Text("添加圈子封面（可选）", color = FoxMuted, fontSize = 12.sp)
                                }
                            }
                            Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), color = FoxInk.copy(alpha = 0.62f)) {
                                Text(if (circleCoverUploading) "封面上传中…" else if (circleCoverUrl.isBlank()) "点击选择封面" else "点击更换封面", Modifier.padding(vertical = 6.dp), color = Color.White, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                val enabled = circleName.trim().length >= 2 && circleDescription.trim().length >= 4 && !state.createdContentLoading && !circleCoverUploading
                AppDialogButtonRow(
                    confirmText = if (state.createdContentLoading) "保存中…" else if (editingCircle == null) "创建圈子" else "保存修改",
                    confirmEnabled = enabled,
                    dismissText = "取消",
                    onConfirm = {
                        val currentEditing = editingCircle
                        if (currentEditing == null) {
                            viewModel.createCommunityGroup(circleName, circleDescription, circleCoverUrl, circleAnnouncement, circleIntro, circleRules) { success -> if (success) { showCreateCircle = false; editingCircle = null } }
                        } else {
                            viewModel.updateCommunityGroup(currentEditing.id, circleName, circleDescription, circleCoverUrl, circleAnnouncement, circleIntro, circleRules) { success -> if (success) { showCreateCircle = false; editingCircle = null } }
                        }
                    },
                    onDismiss = { showCreateCircle = false; editingCircle = null }
                )
            },
            dismissButton = {}
        )
    }

    if (showEditProfile) {
        AppAlertDialog(
            onDismissRequest = { showEditProfile = false },
            title = { Text("编辑资料") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("昵称和签名会同步到社区主页、动态、关注列表和消息中心。", color = FoxMuted, fontSize = 13.sp)
                    AppTextField(editNickname, { editNickname = it.take(24) }, placeholder = "昵称（1-24 个字）")
                    AppTextField(editSignature, { editSignature = it.take(80) }, placeholder = "个性签名（最多 80 个字）", singleLine = false)
                }
            },
            confirmButton = {
                val enabled = editNickname.trim().isNotBlank() && !state.createdContentLoading
                AppDialogButtonRow(
                    confirmText = "保存",
                    confirmEnabled = enabled,
                    dismissText = "取消",
                    onConfirm = {
                        viewModel.updateCommunityProfile(userId, editNickname, editSignature) { success -> if (success) showEditProfile = false }
                    },
                    onDismiss = { showEditProfile = false }
                )
            },
            dismissButton = {}
        )
    }

    if (showCreateTopic) {
        AppAlertDialog(
            onDismissRequest = { showCreateTopic = false; editingTopic = null },
            title = { Text(if (editingTopic == null) "发起话题" else "编辑话题") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (editingTopic == null) "话题会归属于一个圈子，发布帖子时所有成员都能选择它。" else "更新话题资料，历史动态和讨论内容都会保留。", color = FoxMuted, fontSize = 13.sp)
                    AppTextField(topicName, { topicName = it.take(40) }, placeholder = "话题名称（至少 2 个字）")
                    AppTextField(topicDescription, { topicDescription = it.take(255) }, placeholder = "话题说明（可选）", singleLine = false)
                    val selectedGroup = communityGroups.firstOrNull { it.id == topicGroupId }
                    Surface(
                        Modifier.fillMaxWidth().appSilentClickable { showTopicGroupPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        color = FoxSoft
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("所属圈子", color = FoxMuted, fontSize = 12.sp)
                                Text(selectedGroup?.name ?: "请选择圈子", fontWeight = FontWeight.Bold, color = if (selectedGroup == null) FoxMuted else FoxInk)
                            }
                            Icon(MiaoWuIcons.ChevronRight, "选择圈子", Modifier.size(18.dp), FoxMuted)
                        }
                    }
                }
            },
            confirmButton = {
                val enabled = topicName.trim().length >= 2 && topicGroupId.isNotBlank() && !state.createdContentLoading
                AppDialogButtonRow(
                    confirmText = if (state.createdContentLoading) "保存中…" else if (editingTopic == null) "发起话题" else "保存修改",
                    confirmEnabled = enabled,
                    dismissText = "取消",
                    onConfirm = {
                        val currentEditing = editingTopic
                        if (currentEditing == null) {
                            viewModel.createCommunityTopic(topicName, topicGroupId, topicDescription) { success -> if (success) { showCreateTopic = false; editingTopic = null } }
                        } else {
                            viewModel.updateCommunityTopic(currentEditing.id, topicName, topicGroupId, topicDescription) { success -> if (success) { showCreateTopic = false; editingTopic = null } }
                        }
                    },
                    onDismiss = { showCreateTopic = false; editingTopic = null }
                )
            },
            dismissButton = {}
        )
    }

    if (showTopicGroupPicker) {
        CommunityGroupPickerDialog(
            groups = communityGroups.filterNot { it.id == "recommend" },
            selectedId = topicGroupId,
            onDismiss = { showTopicGroupPicker = false },
            onSelect = { group -> topicGroupId = group.id; showTopicGroupPicker = false }
        )
    }

    pendingDeleteGroup?.let { group ->
        AppAlertDialog(
            onDismissRequest = { pendingDeleteGroup = null },
            title = { Text("删除圈子") },
            text = { Text("确定删除“${group.name}”吗？圈子会从社区列表中隐藏，所属话题和已发布内容也会一并下架。") },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "删除",
                    dismissText = "取消",
                    onConfirm = { pendingDeleteGroup = null; viewModel.deleteCommunityGroup(group.id) },
                    onDismiss = { pendingDeleteGroup = null }
                )
            },
            dismissButton = {}
        )
    }

    pendingDeleteTopic?.let { topic ->
        AppAlertDialog(
            onDismissRequest = { pendingDeleteTopic = null },
            title = { Text("删除话题") },
            text = { Text("确定删除“${topic.name}”吗？删除后不能再用于发布新内容。") },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "删除",
                    dismissText = "取消",
                    onConfirm = { pendingDeleteTopic = null; viewModel.deleteCommunityTopic(topic.id) },
                    onDismiss = { pendingDeleteTopic = null }
                )
            },
            dismissButton = {}
        )
    }
    if (showUserReport) {
        AppAlertDialog(
            onDismissRequest = { showUserReport = false },
            title = { Text("举报用户") },
            text = {
                AppTextField(
                    userReportReason,
                    { userReportReason = it.take(120) },
                    Modifier.fillMaxWidth(),
                    placeholder = "请说明举报原因",
                    singleLine = false
                )
            },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "提交",
                    dismissText = "取消",
                    onConfirm = {
                        if (userReportReason.isNotBlank()) {
                            viewModel.reportCommunityContent("user", userId, userReportReason.trim(), "") {}
                            userReportReason = ""
                            showUserReport = false
                        }
                    },
                    onDismiss = { showUserReport = false }
                )
            },
            dismissButton = {}
        )
    }
    }
}

@Composable
private fun CommunityProfileStat(value: Int, label: String, onClick: () -> Unit) {
    Column(Modifier.appSilentClickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProfileInfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text("$label：", Modifier.width(88.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f))
    }
}

@Composable
private fun CommunityCreatorDashboard(
    state: CommunityUiState,
    onCreateCircle: () -> Unit,
    onEditGroup: (CommunityTopic) -> Unit,
    onCreateTopic: () -> Unit,
    onEditTopic: (CommunityUserTopic) -> Unit,
    onDeleteGroup: (CommunityTopic) -> Unit,
    onDeleteTopic: (CommunityUserTopic) -> Unit
) {
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        shape = RoundedCornerShape(20.dp),
        color = FoxSurface
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("我的社区内容", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                    Text("创建圈子、发起话题，经营你的兴趣空间", color = FoxMuted, fontSize = 12.sp)
                }
                if (state.createdContentLoading) MiaoWuLoadingIndicator(modifier = Modifier.size(22.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(Modifier.weight(1f).appSilentClickable(onClick = onCreateCircle), RoundedCornerShape(12.dp), FoxBrandSoft) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(MiaoWuIcons.Add, "创建圈子", Modifier.size(18.dp), FoxBrand)
                        Text("创建圈子", color = FoxBrand, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                Surface(Modifier.weight(1f).appSilentClickable(onClick = onCreateTopic), RoundedCornerShape(12.dp), FoxSoft) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(MiaoWuIcons.Comment, "发起话题", Modifier.size(18.dp), FoxInk)
                        Text("发起话题", color = FoxInk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
            state.createdContentError?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
            if (state.createdContent.groups.isNotEmpty()) {
                Text("我创建的圈子", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                state.createdContent.groups.forEach { group ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        AppMediaCover(model = group.coverUrl, contentDescription = group.name, modifier = Modifier.size(42.dp), shape = RoundedCornerShape(12.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(group.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${group.memberCount} 人 · ${group.postCount} 帖子", color = FoxMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("编辑", Modifier.appSilentClickable { onEditGroup(group) }.padding(horizontal = 6.dp, vertical = 8.dp), color = FoxBrand, fontSize = 12.sp)
                        Text("删除", Modifier.appSilentClickable { onDeleteGroup(group) }.padding(horizontal = 6.dp, vertical = 8.dp), color = FoxMuted, fontSize = 12.sp)
                    }
                }
            }
            if (state.createdContent.topics.isNotEmpty()) {
                Text("我发起的话题", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                state.createdContent.topics.forEach { topic ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Surface(Modifier.size(34.dp), CircleShape, FoxBrandSoft) { Box(contentAlignment = Alignment.Center) { Text("#", color = FoxBrand, fontWeight = FontWeight.Black) } }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("#${topic.name}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${topic.postCount} 条动态 · ${topic.description.ifBlank { "社区话题" }}", color = FoxMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("编辑", Modifier.appSilentClickable { onEditTopic(topic) }.padding(horizontal = 6.dp, vertical = 8.dp), color = FoxBrand, fontSize = 12.sp)
                        Text("删除", Modifier.appSilentClickable { onDeleteTopic(topic) }.padding(horizontal = 6.dp, vertical = 8.dp), color = FoxMuted, fontSize = 12.sp)
                    }
                }
            }
            if (!state.createdContentLoading && state.createdContent.groups.isEmpty() && state.createdContent.topics.isEmpty()) {
                Text("你还没有创建内容，先建立一个圈子吧。", color = FoxMuted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun CommunityRelationPage(
    viewModel: MainViewModel,
    userId: String,
    relation: String,
    onBack: () -> Unit,
    onOpenUser: (String) -> Unit
) {
    val state by viewModel.communityState.collectAsStateWithLifecycle()
    val title = if (relation == "followers") "他的粉丝" else "他的关注"
    LaunchedEffect(userId, relation) { viewModel.loadCommunityRelations(userId, relation) }
    MiaoWuScreenBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Row(Modifier.fillMaxWidth().statusBarsPadding().height(58.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    FoxSmallAction(MiaoWuIcons.Back, "返回", onBack)
                    Text(title, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    Spacer(Modifier.width(36.dp))
                }
            }
        ) { padding ->
            when {
                state.relationLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { MiaoWuLoadingIndicator() }
                state.relationError != null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    AppInlineErrorState(state.relationError ?: "用户列表加载失败", onRetry = { viewModel.loadCommunityRelations(userId, relation) })
                }
                state.relationUsers.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    AppSearchEmptyState(
                        modifier = Modifier.fillMaxSize(),
                        title = "这里还没有用户",
                        subtitle = if (relation == "followers") "有新粉丝时会显示在这里" else "关注用户后会显示在这里"
                    )
                }
                else -> LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(start = 0.dp, top = 8.dp, end = 0.dp, bottom = 80.dp)) {
                    items(state.relationUsers, key = { "relation_${relation}_${it.userId}" }) { user ->
                        CommunityUserRow(user, onOpen = onOpenUser, onFollow = { viewModel.toggleCommunityFollow(user.userId) })
                        HorizontalDivider(Modifier.padding(start = 82.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    }
                }
            }
        }
    }
}

private fun foxRelativeTime(timestampSeconds: Long): String {
    if (timestampSeconds <= 0) return "刚刚"
    val delta = (System.currentTimeMillis() / 1000L - timestampSeconds).coerceAtLeast(0)
    return when {
        delta < 60 -> "刚刚"
        delta < 3600 -> "${delta / 60}分钟前"
        delta < 86400 -> "${delta / 3600}小时前"
        delta < 7 * 86400 -> "${delta / 86400}天前"
        else -> SimpleDateFormat("MM-dd", Locale.CHINA).format(Date(timestampSeconds * 1000L))
    }
}


