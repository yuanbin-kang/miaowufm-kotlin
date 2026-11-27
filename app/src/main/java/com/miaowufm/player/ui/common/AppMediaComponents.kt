package com.miaowufm.player.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import com.miaowufm.player.ui.LocalMiaoWuAmbientMotionEnabled

/**
 * 作品名统一展示：始终单行，超出可用宽度时横向滚动。
 * 仅用于广播剧、小说、漫画等作品实体，不用于栏目、章节或社区帖标题。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppMediaTitle(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    fontWeight: FontWeight? = null,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null
) {
    Text(
        text = text,
        modifier = modifier.fillMaxWidth().basicMarquee(iterations = 3),
        style = style,
        fontWeight = fontWeight,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        textAlign = textAlign
    )
}

/**
 * 项目统一媒体封面。
 *
 * 小说、漫画、广播剧、下载列表等页面必须复用此组件，避免每个页面重复实现
 * 圆角、占位图、错误图和背景色。保留多个可选 URL 参数是为了兼容现有页面
 * 已使用的命名；组件最终只选择第一个有效来源，不改变任何业务数据。
 */
@MiaoWuUiStandard
@Composable
fun AppMediaCover(
    model: Any? = null,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    imageModel: Any? = null,
    source: Any? = null,
    imageUrl: String? = null,
    coverUrl: String? = null,
    cover: String? = null,
    url: String? = null,
    shape: Shape = RoundedCornerShape(12.dp),
    contentScale: ContentScale = ContentScale.Crop,
    @DrawableRes placeholderIcon: Int? = null,
    @DrawableRes fallbackIcon: Int? = null,
    @DrawableRes emptyIcon: Int? = null,
    @DrawableRes errorIcon: Int? = null,
    @DrawableRes placeholder: Int? = null,
    @DrawableRes fallback: Int? = null,
    @DrawableRes icon: Int? = null,
    @DrawableRes iconRes: Int? = null,
    backgroundColor: Color = Color.Unspecified,
    iconTint: Color = Color.Unspecified,
    placeholderText: String? = null,
    fallbackModel: Any? = null
) {
    val resolvedModel = model
        ?: imageModel
        ?: source
        ?: imageUrl?.takeIf(String::isNotBlank)
        ?: coverUrl?.takeIf(String::isNotBlank)
        ?: cover?.takeIf(String::isNotBlank)
        ?: url?.takeIf(String::isNotBlank)
    val resolvedFallbackModel = fallbackModel?.takeUnless { candidate ->
        candidate == resolvedModel || (candidate is String && candidate.isBlank())
    }
    val resolvedIcon = placeholderIcon
        ?: fallbackIcon
        ?: emptyIcon
        ?: errorIcon
        ?: placeholder
        ?: fallback
        ?: icon
        ?: iconRes

    val resolvedBackground = if (backgroundColor == Color.Unspecified) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        backgroundColor
    }
    val resolvedTint = if (iconTint == Color.Unspecified) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        iconTint
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(resolvedBackground),
        contentAlignment = Alignment.Center
    ) {
        if (resolvedModel == null || (resolvedModel is String && resolvedModel.isBlank())) {
            if (!placeholderText.isNullOrBlank()) {
                Text(
                    text = placeholderText,
                    modifier = Modifier.padding(8.dp),
                    color = resolvedTint,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center
                )
            } else if (resolvedIcon != null) {
                Icon(
                    iconRes = resolvedIcon,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    tint = resolvedTint
                )
            } else {
                AppCoverLoadingPlaceholder(
                    modifier = Modifier.fillMaxSize(),
                    loading = false
                )
            }
        } else {
            // AsyncImage 比 SubcomposeAsyncImage 更适合 LazyColumn/LazyRow；这里只在状态变化时重组一次。
            var useFallback by remember(resolvedModel, resolvedFallbackModel) { mutableStateOf(false) }
            var imageReady by remember(resolvedModel, resolvedFallbackModel) { mutableStateOf(false) }
            var imageFailed by remember(resolvedModel, resolvedFallbackModel) { mutableStateOf(false) }
            val activeModel = if (useFallback) resolvedFallbackModel else resolvedModel
            var placeholderVisible by remember(activeModel) { mutableStateOf(false) }
            LaunchedEffect(activeModel, imageReady, imageFailed) {
                if (!imageReady && !imageFailed) {
                    // Memory-cache hits complete immediately. Delay the placeholder so recycled
                    // home/banner items do not flash while Coil reattaches the cached drawable.
                    delay(120L)
                    if (!imageReady && !imageFailed) placeholderVisible = true
                } else {
                    placeholderVisible = false
                }
            }
            AsyncImage(
                model = activeModel,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
                onLoading = {
                    imageReady = false
                    imageFailed = false
                },
                onSuccess = {
                    imageReady = true
                    imageFailed = false
                },
                onError = {
                    if (!useFallback && resolvedFallbackModel != null) {
                        useFallback = true
                        imageReady = false
                        imageFailed = false
                    } else {
                        imageReady = false
                        imageFailed = true
                    }
                }
            )
            if (imageFailed) {
                if (resolvedIcon != null) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(resolvedBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            iconRes = resolvedIcon,
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                            tint = resolvedTint
                        )
                    }
                } else {
                    AppCoverLoadingPlaceholder(
                        modifier = Modifier.fillMaxSize(),
                        loading = false
                    )
                }
            } else if (!imageReady && placeholderVisible) {
                AppCoverLoadingPlaceholder(
                    modifier = Modifier.fillMaxSize(),
                    loading = !imageFailed
                )
            }
        }
    }
}

/** 统一封面状态：请求期间只显示中性骨架，真正失败或没有地址时才显示本地占位图。 */
@Composable
private fun AppCoverLoadingPlaceholder(
    modifier: Modifier = Modifier,
    loading: Boolean
) {
    val motionEnabled = LocalMiaoWuAmbientMotionEnabled.current
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        if (loading && !motionEnabled) {
            // 系统关闭动画时保留页面结构，不让品牌图在列表滚动中反复闪现。
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            )
        } else if (loading) {
            val transition = rememberInfiniteTransition(label = "cover-placeholder-shimmer")
            val progress by transition.animateFloat(
                initialValue = -0.34f,
                targetValue = 1.34f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1320, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "cover-placeholder-progress"
            )
            // 只有真实加载期间才创建离屏图层和扫光 Canvas，避免列表滚动时大量无效 GPU 合成。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bandWidth = size.width * 0.30f
                    val centerX = progress * size.width
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.05f),
                                Color.White.copy(alpha = 0.22f),
                                Color.White.copy(alpha = 0.46f),
                                Color.White.copy(alpha = 0.22f),
                                Color.White.copy(alpha = 0.05f),
                                Color.Transparent
                            ),
                            start = Offset(centerX - bandWidth, 0f),
                            end = Offset(centerX + bandWidth, size.height)
                        ),
                        blendMode = BlendMode.SrcAtop
                    )
                }
            }
        }
    }
}

/** 兼容旧 AsyncImage 调用形式的统一封面入口。 */
@MiaoWuUiStandard
@Composable
fun AppCoverImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallbackModel: Any? = null
) {
    AppMediaCover(
        model = model,
        fallbackModel = fallbackModel,
        contentDescription = contentDescription,
        modifier = modifier,
        shape = RectangleShape,
        contentScale = contentScale
    )
}

/**
 * 旧调用兼容入口。
 *
 * 任何历史页面即使仍调用 MiaoWuLoadingIndicator，也只能渲染标准外层加载卡；
 * 不再存在“把 GIF 塞进旧转圈/条形加载位置”的独立动画实现。
 */
@MiaoWuUiStandard
@Composable
fun MiaoWuLoadingIndicator(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    @Suppress("UNUSED_PARAMETER") size: Dp = 32.dp,
    @Suppress("UNUSED_PARAMETER") strokeWidth: Dp = 3.dp,
    @Suppress("UNUSED_PARAMETER") color: Color = Color.Unspecified,
    message: String? = null,
    text: String? = null,
    label: String? = null,
    loadingText: String? = null,
    @Suppress("UNUSED_PARAMETER") textColor: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") progress: Float? = null
) {
    // 历史局部加载入口只负责注册全局标准加载层。
    // 禁止再把动画塞回列表行、按钮旁或旧转圈/条形控件所在位置。
    @Suppress("UNUSED_VARIABLE")
    val ignoredLegacyLabel = message?.takeIf(String::isNotBlank)
        ?: text?.takeIf(String::isNotBlank)
        ?: label?.takeIf(String::isNotBlank)
        ?: loadingText?.takeIf(String::isNotBlank)
    @Suppress("UNUSED_VARIABLE") val ignoredModifier = modifier
    @Suppress("UNUSED_VARIABLE") val ignoredCompact = compact
    FanjiaoLoadingOverlay()
}

