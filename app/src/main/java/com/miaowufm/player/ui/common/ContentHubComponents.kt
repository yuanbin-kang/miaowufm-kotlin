package com.miaowufm.player.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

/** 一级 Tab 自身拥有的指示线下底边距；页面不得再额外叠加同类留白。 */
val AppPrimaryTabBottomSpacing = 5.dp

/**
 * 顶部一级 Tab 菜单栏标准内容高度。
 * 一级 Tab 视觉本体为 27 + 1 + 2 = 30dp，再由标准控件自身保留 5dp 指示线下底边距。
 * 首页、发现、追剧、详情等所有复用点都由同一个控件得到一致留白，业务页禁止另加底部补丁。
 */
val AppPrimaryTopBarContentHeight = 30.dp + AppPrimaryTabBottomSpacing
/**
 * 一级顶部 Tab 指示线到底部内容的标准间距。
 * 页面不得再额外叠加 10~16dp 的列表 top padding。
 */
// 指示线下面不再由列表重复留白；顶部菜单栏自身的视觉余量只在栏内部控制。
val AppPrimaryTopBarToContentSpacing = 0.dp

/** 首页、发现页统一使用的固定顶部频道导航。 */
@Composable
fun AppPinnedContentTopBar(
    title: String,
    subtitle: String,
    tabs: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    tabProgressState: AppPrimaryTabProgressState? = null,
    onSearch: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailingIcon: Int? = null,
    trailingDescription: String? = null,
    onTrailingClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (title.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 14.dp, top = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppPrimaryTextTabs(
                        tabs = tabs,
                        selectedIndex = selectedIndex,
                        onSelected = onSelected,
                        progressState = tabProgressState,
                        // 关键：一级 Tab 必须贴外层菜单栏底部，不能被 42dp 右侧动作按钮按垂直居中抬起；
                        // 否则点缀线下面会出现约 6dp 的伪留白。
                        modifier = Modifier.weight(1f).align(Alignment.Bottom)
                    )
                    if (onSearch != null) {
                        ContentTopBarIconButton(
                            icon = MiaoWuIcons.Search,
                            contentDescription = "搜索",
                            onClick = onSearch
                        )
                    }
                    if (trailingIcon != null && onTrailingClick != null) {
                        ContentTopBarIconButton(
                            icon = trailingIcon,
                            contentDescription = trailingDescription,
                            onClick = onTrailingClick
                        )
                    }
                }
            } else {
                AppPageHeader(
                    title = title,
                    subtitle = subtitle,
                    modifier = Modifier.padding(horizontal = 20.dp),
                    actions = {
                        if (onSearch != null) {
                            ContentTopBarIconButton(
                                icon = MiaoWuIcons.Search,
                                contentDescription = "搜索",
                                onClick = onSearch
                            )
                        }
                        if (trailingIcon != null && onTrailingClick != null) {
                            ContentTopBarIconButton(
                                icon = trailingIcon,
                                contentDescription = trailingDescription,
                                onClick = onTrailingClick
                            )
                        }
                    }
                )
                AppPrimaryTextTabs(
                    tabs = tabs,
                    selectedIndex = selectedIndex,
                    onSelected = onSelected,
                    progressState = tabProgressState,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 1.dp, bottom = 0.dp)
                )
            }
        }
    }
}

@Composable
private fun ContentTopBarIconButton(
    icon: Int,
    contentDescription: String?,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.size(42.dp).appSilentClickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
        Icon(
            iconRes = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(23.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
        }
    }
}

/**
 * 项目唯一的一级文字 Tab 基准控件。
 *
 * 规范：所有一级 Tab（首页、发现、追剧、下载、详情等）必须复用本组件；
 * 业务页面不得自行复制字体、间距、指示条尺寸或再做独立缩放。后续新增一级 Tab 同样遵循此规范。
 * 可滚动一级 Tab 只能通过 [AppScrollablePrimaryTextTabs] 包装，本质仍复用同一个 [AppPrimaryTabItem]。
 *
 * 文字大小、粗细与底部点缀线完全由连续切换进度驱动：离开的选卡逐渐缩小、变细，
 * 点缀线逐渐缩短；进入的选卡从小到大、从细到粗，点缀线从无到有逐渐变长。
 */
private object AppPrimaryTabTokens {
    val TextBoxHeight = 27.dp
    val TextSize = 22.sp
    val ItemVerticalPadding = 0.dp
    val IndicatorSpacing = 1.dp
    val BottomSpacing = AppPrimaryTabBottomSpacing
    val IndicatorWidth = 18.dp
    val IndicatorHeight = 2.dp
    val HorizontalSpacing = 18.dp
    val RedDotSize = 6.dp
    const val InactiveTextScale = 0.84f
    const val ActiveTextScale = 1.04f
}

@Composable
private fun AppPrimaryTabItem(
    title: String,
    activation: Float,
    onClick: () -> Unit,
    activeTextColor: Color,
    inactiveTextColor: Color,
    indicatorColor: Color,
    showRedDot: Boolean = false
) {
    val safeActivation = activation.coerceIn(0f, 1f)
    val textScale = AppPrimaryTabTokens.InactiveTextScale +
        (AppPrimaryTabTokens.ActiveTextScale - AppPrimaryTabTokens.InactiveTextScale) * safeActivation
    val textColor = androidx.compose.ui.graphics.lerp(
        inactiveTextColor,
        activeTextColor,
        safeActivation
    )

    Column(
        modifier = Modifier
            .appSilentClickable(onClick = onClick)
            .padding(top = AppPrimaryTabTokens.ItemVerticalPadding, bottom = 0.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppPrimaryTabTokens.IndicatorSpacing)
    ) {
        Box(
            modifier = Modifier.height(AppPrimaryTabTokens.TextBoxHeight),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title,
                modifier = Modifier.graphicsLayer {
                    scaleX = textScale
                    scaleY = textScale
                },
                fontSize = AppPrimaryTabTokens.TextSize,
                fontWeight = if (safeActivation >= 0.5f) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
                maxLines = 1
            )
            if (showRedDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(AppPrimaryTabTokens.RedDotSize)
                        .clip(CircleShape)
                        .background(Color(0xFFE53935))
                )
            }
        }
        Box(
            modifier = Modifier
                .width(AppPrimaryTabTokens.IndicatorWidth)
                .height(AppPrimaryTabTokens.IndicatorHeight),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(AppPrimaryTabTokens.IndicatorWidth)
                    .height(AppPrimaryTabTokens.IndicatorHeight)
                    .graphicsLayer {
                        scaleX = safeActivation
                        transformOrigin = TransformOrigin.Center
                    }
                    .clip(CircleShape)
                    .background(indicatorColor)
            )
        }
    }
}

@MiaoWuUiStandard
@Composable
fun AppPrimaryTextTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    progressState: AppPrimaryTabProgressState? = null,
    redDots: List<Boolean> = emptyList(),
    activeTextColor: Color = MaterialTheme.colorScheme.onBackground,
    inactiveTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    indicatorColor: Color = MaterialTheme.colorScheme.primary
) {
    if (tabs.isEmpty()) return
    val selectedPosition = selectedIndex.coerceIn(0, tabs.lastIndex).toFloat()
    val animatedSelectedPosition by animateFloatAsState(
        targetValue = selectedPosition,
        animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard),
        label = "primary-tab-position"
    )
    val pagePosition = progressState?.position
        ?.coerceIn(0f, tabs.lastIndex.toFloat())
        ?: animatedSelectedPosition

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = AppPrimaryTabTokens.BottomSpacing),
        horizontalArrangement = Arrangement.spacedBy(AppPrimaryTabTokens.HorizontalSpacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEachIndexed { index, title ->
            val activation = (1f - kotlin.math.abs(pagePosition - index.toFloat()))
                .coerceIn(0f, 1f)
            AppPrimaryTabItem(
                title = title,
                activation = activation,
                onClick = { onSelected(index) },
                activeTextColor = activeTextColor,
                inactiveTextColor = inactiveTextColor,
                indicatorColor = indicatorColor,
                showRedDot = redDots.getOrNull(index) == true
            )
        }
    }
}

/**
 * 一级 Tab 的可横向滚动容器。
 * 这里只负责滚动与定位，单个 Tab 的尺寸和视觉必须复用 [AppPrimaryTabItem]，禁止单独定义另一套一级 Tab。
 */
@MiaoWuUiStandard
@Composable
fun AppScrollablePrimaryTextTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    activeTextColor: Color = MaterialTheme.colorScheme.onBackground,
    inactiveTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp)
) {
    if (tabs.isEmpty()) return
    val safeSelectedIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    val animatedPosition by animateFloatAsState(
        targetValue = safeSelectedIndex.toFloat(),
        animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard),
        label = "scrollable-primary-tab-position"
    )
    val listState = rememberLazyListState()
    LaunchedEffect(safeSelectedIndex, tabs.size) {
        listState.animateScrollToItem(safeSelectedIndex)
    }

    LazyRow(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = AppPrimaryTabTokens.BottomSpacing),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(AppPrimaryTabTokens.HorizontalSpacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(tabs, key = { index, title -> "primary_${index}_$title" }) { index, title ->
            val activation = (1f - kotlin.math.abs(animatedPosition - index.toFloat()))
                .coerceIn(0f, 1f)
            AppPrimaryTabItem(
                title = title,
                activation = activation,
                onClick = { onSelected(index) },
                activeTextColor = activeTextColor,
                inactiveTextColor = inactiveTextColor,
                indicatorColor = indicatorColor
            )
        }
    }
}



/** 首页等页面使用的二级选卡栏。选卡栏固定，只有下方业务组件切换。 */
@MiaoWuUiStandard
@Composable
fun AppSecondaryTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tabs.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    val listState = rememberLazyListState()
    LaunchedEffect(safeIndex, tabs.size) {
        if (tabs.size > 1) listState.animateScrollToItem(safeIndex)
    }
    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(tabs.size, key = { index -> "secondary_tab_${index}_${tabs[index]}" }) { index ->
            val selected = index == safeIndex
            val background by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard),
                label = "secondary-tab-background"
            )
            val foreground by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard),
                label = "secondary-tab-foreground"
            )
            Surface(
                modifier = Modifier.appSilentClickable { onSelected(index) },
                shape = RoundedCornerShape(14.dp),
                color = background,
                contentColor = foreground,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Text(
                    text = tabs[index],
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@MiaoWuUiStandard
@Composable
fun AppContentPosterCard(
    title: String,
    coverUrl: String?,
    coverAspectRatio: Float,
    metadata: String = "",
    modifier: Modifier = Modifier,
    coverShape: RoundedCornerShape = RoundedCornerShape(14.dp),
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .appSilentClickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        AppMediaCover(
            model = coverUrl,
            contentDescription = title,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(coverAspectRatio),
            shape = coverShape,
            contentScale = ContentScale.Crop
        )
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth().basicMarquee(iterations = 3),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
        if (metadata.isNotBlank()) {
            AppSemanticMetadata(
                text = metadata,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

data class AppRecommendationItem(
    val id: String,
    val title: String,
    val coverUrl: String?,
    val meta: String = ""
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRecommendationSection(
    items: List<AppRecommendationItem>,
    onItemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "猜你喜欢",
    portraitCovers: Boolean = false
) {
    if (items.isEmpty()) return
    val itemWidth = if (portraitCovers) 104.dp else 112.dp
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onBackground
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { it.id }) { item ->
                Column(
                    modifier = Modifier
                        .width(itemWidth)
                        .appSilentClickable { onItemClick(item.id) },
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    AppMediaCover(
                        model = item.coverUrl,
                        contentDescription = item.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (portraitCovers) Modifier.aspectRatio(MiaoWuPortraitCoverAspectRatio)
                                else Modifier.height(itemWidth)
                            ),
                        shape = RoundedCornerShape(10.dp),
                        contentScale = ContentScale.Crop
                    )
                    Text(
                        text = item.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .basicMarquee(iterations = 3),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (item.meta.isNotBlank()) {
                        AppSemanticMetadata(
                            text = item.meta,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
