package com.miaowufm.player.ui.common

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil.compose.AsyncImage
import com.miaowufm.player.data.api.RetrofitClient
import com.miaowufm.player.data.model.DramaComment
import com.miaowufm.player.data.model.DramaCommentReply
import com.miaowufm.player.ui.CommunityUploadInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ReplyTarget(
    val commentId: String,
    val replyId: String? = null,
    val nickname: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentBottomSheet(
    visible: Boolean,
    title: String,
    comments: List<DramaComment>,
    isLoading: Boolean,
    total: Long,
    focusCommentId: String? = null,
    focusReplyId: String? = null,
    onFocusConsumed: () -> Unit = {},
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSubmit: (String, List<CommunityUploadInput>) -> Unit,
    onReply: (commentId: String, replyId: String?, content: String, uploads: List<CommunityUploadInput>) -> Unit,
    onDelete: (commentId: String, replyId: String?) -> Unit,
    onLike: (commentId: String, replyId: String?) -> Unit
) {
    if (!visible) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ReplyTarget?>(null) }
    var imageUris by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        imageUris = (imageUris + uris).distinct().take(4)
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    LaunchedEffect(focusCommentId, focusReplyId, comments, isLoading) {
        val commentId = focusCommentId?.takeIf { it.isNotBlank() }
        val replyId = focusReplyId?.takeIf { it.isNotBlank() }
        if (isLoading || comments.isEmpty() || (commentId == null && replyId == null)) return@LaunchedEffect
        val index = comments.indexOfFirst { comment ->
            comment.id == commentId || (replyId != null && comment.replies.any { it.id == replyId })
        }
        if (index >= 0) {
            listState.animateScrollToItem(index)
            delay(1200L)
            onFocusConsumed()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (total > 0) {
                        Text("$total 条评论", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                AppTextButton(text = "刷新", onClick = onRefresh)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    isLoading && comments.isEmpty() -> item {
                        AppContentSkeleton(
                            modifier = Modifier.fillMaxWidth(),
                            rows = 3,
                            showHero = false,
                            message = null,
                            expandToMaxHeight = false
                        )
                    }
                    comments.isEmpty() -> item {
                        Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) {
                            Text("暂无评论", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    else -> items(comments, key = { it.id }) { comment ->
                        CommentSheetCard(
                            comment = comment,
                            highlightCommentId = focusCommentId,
                            highlightReplyId = focusReplyId,
                            onBeginReply = { target -> replyTarget = target },
                            onDelete = onDelete,
                            onLike = onLike
                        )
                    }
                }
            }
            replyTarget?.let { target ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "回复 ${target.nickname.ifBlank { "评论" }}",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        AppTextButton(text = "取消", onClick = { replyTarget = null })
                    }
                }
            }
            if (imageUris.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiaoWuPendingCommentImageStrip(
                        imageUris = imageUris,
                        onRemoveImage = { uri -> imageUris = imageUris.filterNot { it == uri } }
                    )
                    Text("已选择 ${imageUris.size} 张图片", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets(0, 0, 0, 0))
                    .imePadding()
                    .navigationBarsPadding(),
                color = MaterialTheme.colorScheme.surface
            ) {
                MiaoWuCommentComposer(
                    value = input,
                    onValueChange = { input = it },
                    onPickImage = { imagePicker.launch("image/*") },
                    onPickEmote = { uri ->
                        scope.launch {
                            val upload = catgirlEmoteUploadFromAssetUri(context, uri) ?: return@launch
                            val target = replyTarget
                            if (target == null) {
                                onSubmit("", listOf(upload))
                            } else {
                                onReply(target.commentId, target.replyId, "", listOf(upload))
                                replyTarget = null
                            }
                        }
                    },
                    canSubmit = input.trim().isNotEmpty() || imageUris.isNotEmpty(),
                    placeholder = replyTarget?.let { target ->
                        "回复 ${target.nickname.ifBlank { "评论" }}"
                    } ?: "有什么想法，展开说说",
                    onSubmit = {
                        val content = input.trim()
                        if (content.isNotBlank() || imageUris.isNotEmpty()) {
                            val selectedUris = imageUris
                            val target = replyTarget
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
                                if (target == null) onSubmit(content, uploads) else onReply(target.commentId, target.replyId, content, uploads)
                                input = ""
                                imageUris = emptyList()
                                replyTarget = null
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun CommentSheetCard(
    comment: DramaComment,
    highlightCommentId: String?,
    highlightReplyId: String?,
    onBeginReply: (ReplyTarget) -> Unit,
    onDelete: (commentId: String, replyId: String?) -> Unit,
    onLike: (commentId: String, replyId: String?) -> Unit
) {
    val highlighted = comment.id == highlightCommentId || comment.replies.any { it.id == highlightReplyId }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.Card,
        color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (highlighted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
            }
        )
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CommentAvatar(name = comment.nickname, avatarUrl = comment.avatarUrl)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            comment.nickname.ifBlank { "喵友" },
                            modifier = Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (comment.isAdmin) CommentAdminBadge(label = comment.adminBadge.ifBlank { "管理员" })
                        if (comment.isCertified) CommentCertifiedBadge(label = comment.certificationLabel.ifBlank { "认证用户" })
                        if (comment.isVipComment()) CommentVipBadge(permanent = comment.vipPermanent, level = comment.vipLevel.ifBlank { comment.groupName })
                        Spacer(Modifier.weight(1f))
                        Text(formatCommentTime(comment.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (comment.content.isNotBlank()) Text(comment.content, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    CommentImageStrip(comment.imageUrls)
                    CommentActionRow(
                        liked = comment.liked,
                        likeCount = comment.likeCount,
                        canDelete = comment.canDelete,
                        onReply = { onBeginReply(ReplyTarget(comment.id, null, comment.nickname)) },
                        onLike = { onLike(comment.id, null) },
                        onDelete = { onDelete(comment.id, null) }
                    )
                }
            }
            if (comment.replies.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .padding(start = 42.dp)
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    comment.replies.forEach { reply ->
                        CommentReplyRow(
                            commentId = comment.id,
                            reply = reply,
                            highlighted = reply.id == highlightReplyId,
                            onBeginReply = onBeginReply,
                            onDelete = onDelete,
                            onLike = onLike
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentReplyRow(
    commentId: String,
    reply: DramaCommentReply,
    highlighted: Boolean,
    onBeginReply: (ReplyTarget) -> Unit,
    onDelete: (commentId: String, replyId: String?) -> Unit,
    onLike: (commentId: String, replyId: String?) -> Unit
) {
    Row(
        modifier = if (highlighted) {
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.48f), MaterialTheme.shapes.small)
                .padding(6.dp)
        } else Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        CommentAvatar(name = reply.nickname, avatarUrl = reply.avatarUrl, size = 26.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    reply.nickname.ifBlank { "喵友" },
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (reply.isAdmin) CommentAdminBadge(label = reply.adminBadge.ifBlank { "管理员" })
                if (reply.isCertified) CommentCertifiedBadge(label = reply.certificationLabel.ifBlank { "认证用户" })
                if (reply.isVipComment()) CommentVipBadge(permanent = reply.vipPermanent, level = reply.vipLevel.ifBlank { reply.groupName })
                if (!reply.replyToNickname.isNullOrBlank()) {
                    Text(" 回复 ${reply.replyToNickname}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.weight(1f))
                Text(formatCommentTime(reply.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (reply.content.isNotBlank()) Text(reply.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            CommentImageStrip(reply.imageUrls, imageSize = 72.dp)
            CommentActionRow(
                liked = reply.liked,
                likeCount = reply.likeCount,
                canDelete = reply.canDelete,
                onReply = { onBeginReply(ReplyTarget(commentId, reply.id, reply.nickname)) },
                onLike = { onLike(commentId, reply.id) },
                onDelete = { onDelete(commentId, reply.id) }
            )
        }
    }
}

@Composable
private fun CommentImageStrip(imageUrls: List<String>, imageSize: androidx.compose.ui.unit.Dp = 96.dp) {
    MiaoWuCommentImageStrip(imageUrls = imageUrls, imageSize = imageSize)
}

@Composable
private fun CommentActionRow(
    liked: Boolean,
    likeCount: Int,
    canDelete: Boolean,
    onReply: () -> Unit,
    onLike: () -> Unit,
    onDelete: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        SmallCommentAction(icon = MiaoWuIcons.Reply, text = "回复", onClick = onReply)
        SmallCommentAction(icon = if (liked) MiaoWuIcons.Favorite else MiaoWuIcons.FavoriteBorder, text = if (likeCount > 0) likeCount.toString() else "喜欢", selected = liked, onClick = onLike)
        if (canDelete) SmallCommentAction(icon = MiaoWuIcons.Delete, text = "删除", onClick = onDelete)
    }
}

@Composable
private fun SmallCommentAction(
    icon: Int,
    text: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.appSilentClickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = text, modifier = Modifier.size(15.dp), tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        Text(text, style = MaterialTheme.typography.labelSmall, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CommentAvatar(
    name: String,
    avatarUrl: String?,
    size: androidx.compose.ui.unit.Dp = 34.dp
) {
    val label = name.trim().take(1).ifBlank { "喵" }
    val resolvedAvatarUrl = resolveCommentAvatarUrl(avatarUrl)
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            fontSize = if (size <= 28.dp) 11.sp else 14.sp
        )
        if (!resolvedAvatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = resolvedAvatarUrl,
                contentDescription = "${name.ifBlank { "喵友" }}的头像",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}

private fun resolveCommentAvatarUrl(raw: String?): String? {
    val value = raw?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        ?: return null
    return when {
        value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true) ||
            value.startsWith("data:", ignoreCase = true) ||
            value.startsWith("content://", ignoreCase = true) ||
            value.startsWith("file://", ignoreCase = true) -> value
        value.startsWith("//") -> "https:$value"
        else -> RetrofitClient.baseUrl.trimEnd('/') + "/" + value.trimStart('/')
    }
}


@Composable
private fun CommentAdminBadge(label: String = "管理员") {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = Color(0xFFFFF3D6),
        border = BorderStroke(1.dp, Color(0xFFFFC857))
    ) {
        Text(
            text = label.ifBlank { "管理员" },
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFE0921F),
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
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
            border = BorderStroke(1.dp, colors.border)
        ) {
            Box(contentAlignment = Alignment.Center) {
                val label = commentVipBadgeLabel(tier)
                Text(
                    text = label,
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

private fun DramaComment.isVipComment(): Boolean {
    val group = userGroup + " " + groupName + " " + role + " " + vipLevel
    return isVip || vipPermanent || group.contains("vip", ignoreCase = true) || group.contains("会员") || group.contains("永久") || group.contains("年卡") || group.contains("季卡")
}

private fun DramaCommentReply.isVipComment(): Boolean {
    val group = userGroup + " " + groupName + " " + role + " " + vipLevel
    return isVip || vipPermanent || group.contains("vip", ignoreCase = true) || group.contains("会员") || group.contains("永久") || group.contains("年卡") || group.contains("季卡")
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
        else -> SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
    }
}
