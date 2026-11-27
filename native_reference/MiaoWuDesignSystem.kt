package com.miaowufm.player.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals

/** 小说与漫画封面统一使用固定 18:25 竖版比例（宽/高 = 0.72）。 */
const val MiaoWuPortraitCoverAspectRatio: Float = 0.72f

/** 全项目只维护这一套页面节奏。 */
@MiaoWuUiStandard
object MiaoWuSpacing {
    val ScreenHorizontal = 18.dp
    val ScreenHorizontalExpanded = 28.dp
    val ScreenTop = 10.dp
    val Section = 20.dp
    val Group = 14.dp
    val Item = 10.dp
    val Dense = 6.dp
}

@MiaoWuUiStandard
enum class MiaoWuWindowClass { Compact, Medium, Expanded }

@Composable
fun rememberMiaoWuWindowClass(maxWidth: Dp): MiaoWuWindowClass = when {
    maxWidth < 600.dp -> MiaoWuWindowClass.Compact
    maxWidth < 840.dp -> MiaoWuWindowClass.Medium
    else -> MiaoWuWindowClass.Expanded
}

/**
 * 手机、平板、折叠屏统一内容壳层。所有一级/二级页面都可复用，不在业务页复制 maxWidth 逻辑。
 */
@MiaoWuUiStandard
@Composable
fun MiaoWuAdaptiveContent(
    modifier: Modifier = Modifier,
    maxContentWidth: Dp = 1180.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxContentWidth)
                .fillMaxSize(),
            content = content
        )
    }
}

/** 页面统一背景：保持纯净、稳定，不叠加装饰性星空或大面积渐变。 */
@MiaoWuUiStandard
@Composable
fun MiaoWuScreenBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        MiaoWuAdaptiveContent {
            content()
        }
    }
}

/** 根页面标题：品牌字标、说明文字和操作区形成一致识别。 */
@MiaoWuUiStandard
@Composable
fun AppPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = MiaoWuSpacing.ScreenTop, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            AppPlainIconButton(
                icon = MiaoWuIcons.Back,
                contentDescription = "返回",
                onClick = onBack,
                iconSize = 21.dp,
                tint = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** 二级页面使用的紧凑居中标题栏。 */
@MiaoWuUiStandard
@Composable
fun AppCompactPageHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppPlainIconButton(
                icon = MiaoWuIcons.Back,
                contentDescription = "返回",
                onClick = onBack,
                iconSize = 21.dp,
                tint = MaterialTheme.colorScheme.onSurface
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.width(48.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}

@MiaoWuUiStandard
@Composable
fun AppSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    accentColor: Color? = null
) {
    val visuals = LocalMiaoWuBrandVisuals.current
    val accent = accentColor ?: visuals.accent
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(20.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        if (accentColor != null) listOf(accent, accent.copy(alpha = 0.72f))
                        else listOf(visuals.seed, accent)
                    )
                )
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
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
        }
        if (!actionText.isNullOrBlank() && onAction != null) {
            Surface(
                modifier = Modifier.appSilentClickable(onClick = onAction),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                 contentColor = accent,
                 border = BorderStroke(1.dp, accent.copy(alpha = 0.12f))
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        actionText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        MiaoWuIcons.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                         tint = accent
                    )
                }
            }
        }
    }
}

/** VIP、充值与权益页共用的紧凑状态面板，不使用宣传海报式大卡。 */
@MiaoWuUiStandard
@Composable
fun MiaoWuVipStatusPanel(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    badgeText: String = "喵呜会员",
    active: Boolean = false,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    val vip = LocalMiaoWuBrandVisuals.current.vip
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, vip.copy(alpha = 0.24f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                AppStatusPill(text = badgeText, color = vip, emphasized = active)
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!actionText.isNullOrBlank() && onAction != null) {
                AppTextButton(
                    text = actionText,
                    onClick = onAction,
                    color = vip
                )
            }
        }
    }
}

/** 图标统一放在具有品牌层次的柔和底座里。 */
@MiaoWuUiStandard
@Composable
fun AppIconTile(
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    selected: Boolean = false,
    tint: Color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(size * 0.34f),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = tint,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(iconRes, contentDescription = null, modifier = Modifier.size(iconSize), tint = tint)
        }
    }
}

@MiaoWuUiStandard
enum class AppSemanticPillKind {
    Theme,
    Completed,
    Updating,
    Label,
    EpisodeCount,
    ChapterCount,
    PageCount,
    WordCount,
    PlayCount
}

private data class AppSemanticPillPalette(
    val foreground: Color,
    val background: Color,
    val border: Color
)

@Composable
private fun appSemanticPillPalette(kind: AppSemanticPillKind): AppSemanticPillPalette {
    val foreground = when (kind) {
        AppSemanticPillKind.Theme,
        AppSemanticPillKind.Completed,
        AppSemanticPillKind.Updating,
        AppSemanticPillKind.Label -> MaterialTheme.colorScheme.primary
        AppSemanticPillKind.EpisodeCount,
        AppSemanticPillKind.ChapterCount,
        AppSemanticPillKind.PageCount,
        AppSemanticPillKind.WordCount,
        AppSemanticPillKind.PlayCount -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    return AppSemanticPillPalette(
        foreground = foreground,
        background = if (foreground == MaterialTheme.colorScheme.primary) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        } else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (foreground == MaterialTheme.colorScheme.primary) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        } else MaterialTheme.colorScheme.outlineVariant
    )
}

private fun inferSemanticPillKind(text: String): AppSemanticPillKind {
    val normalized = text.trim()
    return when {
        normalized.contains("已完结") || normalized == "完结" -> AppSemanticPillKind.Completed
        normalized.contains("更新中") || normalized.contains("连载") || normalized.contains("未完结") -> AppSemanticPillKind.Updating
        normalized.contains("播放") || normalized.contains("收听") || normalized.contains("人气") -> AppSemanticPillKind.PlayCount
        normalized.contains("字") -> AppSemanticPillKind.WordCount
        normalized.contains("页") -> AppSemanticPillKind.PageCount
        normalized.contains("章") -> AppSemanticPillKind.ChapterCount
        normalized.contains("集") || normalized.contains("话") -> AppSemanticPillKind.EpisodeCount
        else -> AppSemanticPillKind.Label
    }
}

@MiaoWuUiStandard
@Composable
fun AppSemanticPill(
    text: String,
    kind: AppSemanticPillKind,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false
) {
    val palette = appSemanticPillPalette(kind)
    if (!emphasized) {
        Text(
            text = text,
            modifier = modifier.padding(horizontal = 2.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            color = palette.foreground,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        return
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = palette.foreground,
        contentColor = Color.White,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}


@MiaoWuUiStandard
@Composable
fun AppSemanticInlineText(
    text: String,
    kind: AppSemanticPillKind,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.SemiBold
) {
    val palette = appSemanticPillPalette(kind)
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = palette.foreground,
        fontWeight = fontWeight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@MiaoWuUiStandard
@Composable
fun AppSemanticMetadata(
    text: String,
    modifier: Modifier = Modifier,
    separator: String = " · "
) {
    val parts = text.split('·').map { it.trim() }.filter { it.isNotBlank() }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        parts.forEachIndexed { index, part ->
            if (index > 0) {
                Text(
                    text = separator,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            AppSemanticInlineText(
                text = part,
                kind = inferSemanticPillKind(part)
            )
        }
    }
}

@MiaoWuUiStandard
@Composable
fun AppStatusPill(
    text: String,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    color: Color? = null
) {
    if (color == null) {
        AppSemanticPill(
            text = text,
            kind = inferSemanticPillKind(text),
            modifier = modifier,
            emphasized = emphasized
        )
        return
    }
    if (!emphasized) {
        Text(
            text = text,
            modifier = modifier.padding(horizontal = 2.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        return
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = color,
        contentColor = Color.White,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** 设置、账号、安全等列表页面的统一分组容器。 */
@MiaoWuUiStandard
@Composable
fun AppSettingsSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    AppSectionCard(
        modifier = modifier,
        sectionTitle = title,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        verticalArrangement = Arrangement.Top,
        content = content
    )
}

@MiaoWuUiStandard
@Composable
fun AppSettingsActionRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingText: String? = null,
    trailingTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
    @DrawableRes iconRes: Int? = null,
    iconSize: Dp = 26.dp,
    showChevron: Boolean = true,
    subtitleMaxLines: Int = 2,
    isLast: Boolean = false,
    onClick: () -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .appSilentClickable(onClick = onClick)
                .heightIn(min = 62.dp)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (iconRes != null) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(iconSize)
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = subtitleMaxLines,
                        overflow = if (subtitleMaxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis
                    )
                }
            }
            if (!trailingText.isNullOrBlank()) {
                Text(
                    trailingText,
                    modifier = Modifier.widthIn(max = 148.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = trailingTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
            }
            if (showChevron) {
                Icon(
                    MiaoWuIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                )
            }
        }
        if (!isLast) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.46f),
                thickness = 0.5.dp
            )
        }
    }
}

@MiaoWuUiStandard
@Composable
fun AppSettingsSwitchRow(
    title: String,
    @DrawableRes iconRes: Int? = null,
    checked: Boolean,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    isLast: Boolean = false,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .appSilentClickable(enabled = enabled) { onCheckedChange(!checked) }
                .heightIn(min = 62.dp)
                .padding(vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val alpha = if (enabled) 1f else 0.46f
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            AppSwitch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
        }
        if (!isLast) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.46f),
                thickness = 0.5.dp
            )
        }
    }
}

private fun Color.luminanceForUi(): Float = red * 0.2126f + green * 0.7152f + blue * 0.0722f
