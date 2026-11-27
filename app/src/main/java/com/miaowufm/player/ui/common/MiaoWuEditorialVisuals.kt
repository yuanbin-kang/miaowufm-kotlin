package com.miaowufm.player.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals

/** 内容类型只用于选择缺省图标，不再生成宣传海报或装饰插画。 */
@MiaoWuUiStandard
enum class MiaoWuVisualScene {
    Drama,
    Book,
    Comic,
    Search,
    Profile
}

@DrawableRes
private fun sceneIcon(scene: MiaoWuVisualScene): Int = when (scene) {
    MiaoWuVisualScene.Drama -> MiaoWuIcons.Headphones
    MiaoWuVisualScene.Book -> MiaoWuIcons.Book
    MiaoWuVisualScene.Comic -> MiaoWuIcons.Comic
    MiaoWuVisualScene.Search -> MiaoWuIcons.Search
    MiaoWuVisualScene.Profile -> MiaoWuIcons.Profile
}

/**
 * 广播剧、小说、漫画详情页共用的内容头部。
 * 只展示真实封面和真实元数据，不使用渐变海报、英文眉题、封面叠放或装饰画。
 */
@MiaoWuUiStandard
@Composable
fun MiaoWuDetailHeader(
    scene: MiaoWuVisualScene,
    title: String,
    subtitle: String?,
    coverUrl: String?,
    metrics: List<String>,
    modifier: Modifier = Modifier,
    footer: String? = null,
    actions: @Composable () -> Unit = {}
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val expanded = maxWidth >= 700.dp
        val compact = maxWidth < 390.dp
        val coverWidth = when {
            expanded -> 150.dp
            compact -> 92.dp
            else -> 108.dp
        }
        val coverHeight = coverWidth / MiaoWuPortraitCoverAspectRatio

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(if (expanded) 22.dp else 14.dp)
        ) {
            AppMediaCover(
                model = coverUrl,
                contentDescription = title,
                modifier = Modifier.size(width = coverWidth, height = coverHeight),
                shape = RoundedCornerShape(14.dp),
                contentScale = ContentScale.Crop,
                iconRes = sceneIcon(scene),
                iconTint = MaterialTheme.colorScheme.primary,
                backgroundColor = MaterialTheme.colorScheme.surfaceContainerLow
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(if (expanded) 10.dp else 7.dp)
            ) {
                AppMediaTitle(
                    text = title,
                    style = if (expanded) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expanded) 3 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val visibleMetrics = metrics.filter { it.isNotBlank() }.take(if (expanded) 4 else 2)
                if (visibleMetrics.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        visibleMetrics.forEach { metric ->
                            AppStatusPill(text = metric, emphasized = true)
                        }
                    }
                }
                if (!footer.isNullOrBlank() && !compact) {
                    Text(
                        text = footer,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                actions()
            }
        }
    }
}

/**
 * 广播剧详情页原有封面信息区。
 * 恢复封面卡、标题、状态和统计的原布局；阴影统一关闭，元数据使用固定语义色。
 */
@MiaoWuUiStandard
@Composable
fun MiaoWuDetailHero(
    scene: MiaoWuVisualScene,
    title: String,
    subtitle: String?,
    coverUrl: String?,
    metrics: List<String>,
    modifier: Modifier = Modifier,
    footer: String? = null,
    actions: @Composable () -> Unit = {}
) {
    val visuals = LocalMiaoWuBrandVisuals.current
    val startColor = if (visuals.isDark) visuals.gradientStart else MaterialTheme.colorScheme.primaryContainer
    val endColor = if (visuals.isDark) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLowest
    val accentColor = visuals.seed
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(startColor, endColor)))
                .padding(18.dp)
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    color = accentColor.copy(alpha = if (visuals.isDark) 0.18f else 0.15f),
                    radius = size.minDimension * 0.48f,
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.92f, size.height * 0.10f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = if (visuals.isDark) 0.035f else 0.34f),
                    radius = size.minDimension * 0.30f,
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.18f, size.height * 0.90f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    modifier = Modifier.size(width = 112.dp, height = 148.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f))
                ) {
                    AppMediaCover(
                        model = coverUrl,
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize().padding(5.dp),
                        shape = RoundedCornerShape(17.dp),
                        contentScale = ContentScale.Fit,
                        iconRes = sceneIcon(scene),
                        iconTint = accentColor,
                        backgroundColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = if (visuals.isDark) 0.22f else 0.13f),
                        contentColor = accentColor,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        border = BorderStroke(1.dp, accentColor.copy(alpha = if (visuals.isDark) 0.46f else 0.24f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(sceneIcon(scene), contentDescription = null, modifier = Modifier.size(14.dp), tint = accentColor)
                            Text(
                                text = when (scene) {
                                    MiaoWuVisualScene.Drama -> "声境剧场"
                                    MiaoWuVisualScene.Book -> "沉浸书馆"
                                    MiaoWuVisualScene.Comic -> "漫游画廊"
                                    MiaoWuVisualScene.Search -> "内容发现"
                                    MiaoWuVisualScene.Profile -> "喵呜空间"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        }
                    }
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (metrics.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            metrics.filter { it.isNotBlank() }.take(3).forEach { metric ->
                                AppStatusPill(text = metric, emphasized = true)
                            }
                        }
                    }
                    actions()
                    if (!footer.isNullOrBlank()) {
                        Text(
                            footer,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/** 详情页收藏、投币、评论等操作的唯一标准实现。 */
@MiaoWuUiStandard
@Composable
fun MiaoWuDetailAction(
    @DrawableRes iconRes: Int,
    label: String,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier.width(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val actionShape = RoundedCornerShape(12.dp)
        val actionBorderColor = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outline
        }
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(actionShape)
                .background(actionBorderColor, actionShape)
                .appSilentClickable(shape = actionShape, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(1.25.dp)
                    .clip(RoundedCornerShape(10.75.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    iconRes,
                    contentDescription = label,
                    modifier = Modifier.size(19.dp),
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

/** 播放页和迷你播放栏共用的均衡器；只有正在播放时才持续动画。 */
@MiaoWuUiStandard
@Composable
fun MiaoWuEqualizer(
    playing: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    barCount: Int = 5
) {
    val transition = rememberInfiniteTransition(label = "equalizer")
    val progressState = if (playing) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "equalizerProgress"
        )
    } else null
    Canvas(modifier) {
        val progress = progressState?.value ?: 0f
        val gap = size.width / (barCount * 2f)
        val barWidth = gap.coerceAtLeast(2f)
        repeat(barCount) { index ->
            val phase = if (playing) (progress + index * 0.17f) % 1f else (index + 1f) / (barCount + 2f)
            val normalized = 0.32f + kotlin.math.abs(kotlin.math.sin(phase * Math.PI)).toFloat() * 0.68f
            val barHeight = size.height * normalized
            val left = gap + index * gap * 2f
            drawRoundRect(
                color = color,
                topLeft = androidx.compose.ui.geometry.Offset(left, size.height - barHeight),
                size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f)
            )
        }
    }
}
