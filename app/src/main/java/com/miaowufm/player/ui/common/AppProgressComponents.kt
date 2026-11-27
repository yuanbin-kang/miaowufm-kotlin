package com.miaowufm.player.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals

/** 下载任务、安装包更新等场景唯一的下载进度条。 */
@MiaoWuUiStandard
@Composable
fun AppDownloadProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    animated: Boolean = true
) {
    val visuals = LocalMiaoWuBrandVisuals.current
    val safeProgress = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = safeProgress,
        animationSpec = tween(if (animated) MiaoWuMotion.QuickMillis else 0, easing = MiaoWuMotion.Standard),
        label = "app-download-progress"
    )
    val shape = RoundedCornerShape(height * 0.5f)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
                shape = shape
            )
    ) {
        if (animatedProgress > 0f) {
            Box(
                modifier = Modifier
                    .width(maxWidth * animatedProgress)
                    .fillMaxHeight()
                    .background(
                        brush = Brush.horizontalGradient(
                            listOf(visuals.seed, visuals.accent, visuals.seed)
                        ),
                        shape = shape
                    )
            )
        }
    }
}

/**
 * 播放页和迷你播放栏唯一的播放进度条。
 * 交互层始终保持固定触摸高度，视觉轨道、圆角和拖动圆点由该组件统一绘制。
 */
@MiaoWuUiStandard
@Composable
fun AppPlaybackProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    bufferedProgress: Float? = null,
    bufferedRanges: List<ClosedFloatingPointRange<Float>> = emptyList(),
    onProgressChange: ((Float) -> Unit)? = null,
    onProgressChangeFinished: (() -> Unit)? = null,
    height: Dp = 44.dp,
    trackHeight: Dp = 4.dp,
    thumbRadius: Dp = 6.dp,
    showThumb: Boolean = onProgressChange != null,
    trackColorOverride: Color? = null,
    bufferedColorOverride: Color? = null,
    activeColorOverride: Color? = null,
    thumbColorOverride: Color? = null,
    thumbRingColorOverride: Color? = null
) {
    val latestOnProgressChange by rememberUpdatedState(onProgressChange)
    val latestOnProgressChangeFinished by rememberUpdatedState(onProgressChangeFinished)
    val safeProgress = progress.coerceIn(0f, 1f)
    val safeBufferedProgress = bufferedProgress?.coerceIn(0f, 1f)
    val safeBufferedRanges = bufferedRanges.mapNotNull { range ->
        val start = range.start.coerceIn(0f, 1f)
        val end = range.endInclusive.coerceIn(start, 1f)
        (start..end).takeIf { end > start }
    }
    val trackColor = trackColorOverride ?: MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 0.12f else 0.08f)
    val bufferedColor = bufferedColorOverride ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f)
    val disabledColor = MaterialTheme.colorScheme.outlineVariant
    val activeColor = activeColorOverride ?: MaterialTheme.colorScheme.primary
    val thumbColor = thumbColorOverride ?: MaterialTheme.colorScheme.primary
    val thumbRingColor = thumbRingColorOverride ?: MaterialTheme.colorScheme.surface

    val inputModifier = if (enabled && onProgressChange != null) {
        Modifier.pointerInput(enabled) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val width = size.width.toFloat().coerceAtLeast(1f)
                latestOnProgressChange?.invoke((down.position.x / width).coerceIn(0f, 1f))
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    latestOnProgressChange?.invoke((change.position.x / width).coerceIn(0f, 1f))
                    if (!change.pressed) break
                }
                latestOnProgressChangeFinished?.invoke()
            }
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(inputModifier)
    ) {
        val trackPx = trackHeight.toPx().coerceAtMost(size.height)
        val trackTop = (size.height - trackPx) / 2f
        val corner = CornerRadius(trackPx / 2f, trackPx / 2f)
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, trackTop),
            size = Size(size.width, trackPx),
            cornerRadius = corner
        )

        val activeWidth = size.width * safeProgress

        // 多段缓存用于广播剧：已经缓存过的区间永久按原位置保留，seek 只移动白色播放进度，
        // 不会把灰色缓存层重置到新的播放位置。多个不连续缓存区间会分别绘制，不虚填中间缺口。
        if (safeBufferedRanges.isNotEmpty()) {
            safeBufferedRanges.forEach { range ->
                val startX = size.width * range.start
                val endX = size.width * range.endInclusive
                val width = (endX - startX).coerceAtLeast(0f)
                if (width > 0f) {
                    drawRoundRect(
                        color = if (enabled) bufferedColor else disabledColor,
                        topLeft = Offset(startX, trackTop),
                        size = Size(width, trackPx),
                        cornerRadius = corner
                    )
                }
            }
        } else {
            // 兼容其他页面现有的单段 bufferedProgress 行为。
            val bufferedEndX = size.width * (safeBufferedProgress ?: safeProgress)
            val bufferedStartX = activeWidth.coerceIn(0f, size.width)
            val bufferedSegmentWidth = (bufferedEndX - bufferedStartX).coerceAtLeast(0f)
            if (safeBufferedProgress != null && bufferedSegmentWidth > 0f) {
                drawRoundRect(
                    color = if (enabled) bufferedColor else disabledColor,
                    topLeft = Offset(bufferedStartX, trackTop),
                    size = Size(bufferedSegmentWidth, trackPx),
                    cornerRadius = corner
                )
            }
        }

        if (activeWidth > 0f) {
            drawRoundRect(
                color = if (enabled) activeColor else disabledColor,
                topLeft = Offset(0f, trackTop),
                size = Size(activeWidth, trackPx),
                cornerRadius = corner
            )
        }

        if (showThumb) {
            val radius = thumbRadius.toPx()
            val center = Offset(activeWidth.coerceIn(radius, (size.width - radius).coerceAtLeast(radius)), size.height / 2f)
            drawCircle(color = thumbRingColor, radius = radius + 2.dp.toPx(), center = center)
            drawCircle(color = if (enabled) thumbColor else disabledColor, radius = radius, center = center)
        }
    }
}

/**
 * 设置页统一的数值滑杆。复用播放进度条的轨道和带外圈旋钮，避免各页面自行绘制 Slider。
 */
@MiaoWuUiStandard
@Composable
fun AppValueSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val start = valueRange.start
    val end = valueRange.endInclusive
    val span = (end - start).takeIf { it > 0f } ?: 1f
    val safeValue = value.coerceIn(start, end)
    val progress = ((safeValue - start) / span).coerceIn(0f, 1f)

    AppPlaybackProgressBar(
        progress = progress,
        modifier = modifier,
        enabled = enabled,
        onProgressChange = { fraction ->
            onValueChange((start + span * fraction.coerceIn(0f, 1f)).coerceIn(start, end))
        },
        onProgressChangeFinished = onValueChangeFinished,
        height = 36.dp,
        trackHeight = 5.dp,
        thumbRadius = 8.dp,
        thumbColorOverride = MaterialTheme.colorScheme.surface,
        thumbRingColorOverride = MaterialTheme.colorScheme.primary
    )
}

