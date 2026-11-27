package com.miaowufm.player.ui.common

import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.miaowufm.player.ui.LocalGlobalSnackbarHost
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import com.miaowufm.player.ui.appDialogContainerColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * UI规范标记：被此注解标记的组件是项目默认 UI 入口。
 *
 * 后续页面开发应优先使用这些组件；只有选中态、播放控制、封面尺寸等真正的业务差异才在页面内自定义。
 * 不要在业务页重复声明通用按钮、对话框、输入框、加载/空/错误状态的颜色、圆角和间距。
 */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.SOURCE)
annotation class MiaoWuUiStandard

@MiaoWuUiStandard
object AppDimens {
    val PagePadding = 16.dp
    val SectionGap = 16.dp
    val ItemGap = 10.dp
    val ControlHeight = 46.dp
    val IconButtonSize = 44.dp
    val CardRadius = 11.dp
    val DialogRadius = 18.dp
    val SheetTopRadius = 16.dp
}

/**
 * 全局标准半屏弹窗。
 * 视觉基线在浅/深色模式下统一跟随应用主题：28dp 顶部圆角、固定拖动手势、统一灰阶与安全区。
 * 业务页只提供内容，不再自行声明 ModalBottomSheet 的容器颜色、圆角、拖动条与中性色。
 */
@OptIn(ExperimentalMaterial3Api::class)
@MiaoWuUiStandard
@Composable
fun AppStandardBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    useThemeColors: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 24.dp),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { false }
    )
    val scheme = MaterialTheme.colorScheme
    val sheetContainerColor = if (useThemeColors) scheme.surface else Color.White
    val sheetContentColor = if (useThemeColors) scheme.onSurface else Color(0xFF181725)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetContainerColor,
        tonalElevation = 0.dp,
        contentColor = sheetContentColor,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        val sheetContent: @Composable () -> Unit = {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change, _ -> change.consume() }
                    }
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(contentPadding),
                horizontalAlignment = horizontalAlignment,
                verticalArrangement = verticalArrangement
            ) {
                Surface(
                    modifier = Modifier
                        .size(width = 38.dp, height = 4.dp)
                        .align(Alignment.CenterHorizontally),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {}
                content()
            }
        }
        if (useThemeColors) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = scheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                sheetContent()
            }
        } else {
            AppStandardBottomSheetLightSurface { sheetContent() }
        }
    }
}

@Composable
private fun AppStandardBottomSheetLightSurface(content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    MaterialTheme(
        colorScheme = base.copy(
            surface = Color.White,
            onSurface = Color(0xFF181725),
            surfaceVariant = Color(0xFFF1F1F4),
            onSurfaceVariant = Color(0xFF6F6D7D),
            secondaryContainer = Color(0xFFF1F1F4),
            surfaceContainerHigh = Color(0xFFF0F0F3),
            outline = Color(0xFF767680),
            outlineVariant = Color(0xFFD4D4DA)
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            content()
        }
    }
}

@Composable
fun Modifier.appSilentClickable(
    enabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") shape: Shape? = null,
    onClick: () -> Unit
): Modifier = clickable(
    enabled = enabled,
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    onClick = onClick
)

@MiaoWuUiStandard
object AppShapes {
    val Card = RoundedCornerShape(AppDimens.CardRadius)
    val Control = RoundedCornerShape(9.dp)
    val Dialog = RoundedCornerShape(AppDimens.DialogRadius)
    val Sheet = RoundedCornerShape(topStart = AppDimens.SheetTopRadius, topEnd = AppDimens.SheetTopRadius)
}

@MiaoWuUiStandard
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    tonal: Boolean = false,
    content: @Composable () -> Unit
) {
    val baseModifier = modifier.fillMaxWidth()
    Surface(
        modifier = if (onClick == null) baseModifier else baseModifier.appSilentClickable(onClick = onClick),
        shape = AppShapes.Card,
        color = if (tonal) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        content = content
    )
}

/**
 * 页面内同级大卡片的统一容器。
 * 业务页面只负责内容；背景色、圆角、内边距与深浅色适配由标准控件统一处理。
 */
@MiaoWuUiStandard
@Composable
fun AppSectionCard(
    modifier: Modifier = Modifier,
    sectionTitle: String? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(10.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        if (!sectionTitle.isNullOrBlank()) {
            Text(
                text = sectionTitle,
                modifier = Modifier.padding(start = 5.dp, bottom = 1.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AppCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(contentPadding),
                verticalArrangement = verticalArrangement,
                content = content
            )
        }
    }
}

@Composable
fun AppListItemSurface(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val background = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    Surface(
        modifier = if (onClick == null) modifier.fillMaxWidth() else modifier.fillMaxWidth().appSilentClickable(onClick = onClick),
        shape = AppShapes.Card,
        color = background,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        content = content
    )
}

/** 广播剧、小说、漫画目录统一条目。当前章节仅使用主题色文字，不增加圆角或背景。 */
@MiaoWuUiStandard
@Composable
fun AppDirectoryRow(
    indexText: String,
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .appSilentClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leadingContent?.invoke()
        Box(modifier = Modifier.width(30.dp), contentAlignment = Alignment.Center) {
            Text(
                text = indexText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            supportingText?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailingContent?.invoke()
    }
}

/**
 * UI规范：页面内说明/提示卡片统一入口。
 *
 * 适用于权益说明、设备登录说明、列表操作提示等非弹窗提示信息。
 * 后续新增类似“说明 + 可选动作”的卡片时优先复用本组件，避免在业务页面重复写圆角、颜色、间距。
 */
@MiaoWuUiStandard
@Composable
fun AppNoticeCard(
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    AppSectionCard(modifier = modifier) {
        val safeTitle = title?.trim().orEmpty()
        if (safeTitle.isNotBlank()) {
            Text(
                safeTitle,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 18.sp
        )
        if (!actionText.isNullOrBlank() && onAction != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    text = actionText,
                    modifier = Modifier
                        .clip(AppShapes.Control)
                        .appSilentClickable(onClick = onAction)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, lineHeight = 14.sp),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * UI规范：带“不再提示/关闭”等轻动作的说明卡片统一入口。
 */
@MiaoWuUiStandard
@Composable
fun AppDismissibleNoticeCard(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String = "不再提示"
) {
    AppNoticeCard(
        title = title,
        message = message,
        modifier = modifier,
        actionText = dismissText,
        onAction = onDismiss
    )
}

/**
 * 一级选卡的连续切换进度。
 *
 * [position] 是连续页坐标：0f 表示第一项完全选中，0.5f 表示第一、二项各完成一半，
 * 1f 表示第二项完全选中。顶部文字与点缀线只读取这个状态，避免滑动时重组整页内容。
 */
@Stable
class AppPrimaryTabProgressState internal constructor(initialPosition: Float) {
    var position by mutableStateOf(initialPosition)
        internal set
}

@Composable
fun rememberAppPrimaryTabProgressState(
    initialIndex: Int = 0,
    ownerKey: Any? = null
): AppPrimaryTabProgressState {
    return remember(ownerKey) {
        AppPrimaryTabProgressState(initialIndex.coerceAtLeast(0).toFloat())
    }
}

/**
 * 项目统一的一级分页容器。所有一级选卡默认支持横向手势滑动和点击切换；
 * 顶部文字与点缀线由同一连续进度驱动。二级选卡不得接入本组件。
 */
@OptIn(ExperimentalFoundationApi::class)
@MiaoWuUiStandard
@Composable
fun AppPrimarySwipeTabPages(
    selectedIndex: Int,
    pageCount: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    progressState: AppPrimaryTabProgressState? = null,
    userScrollEnabled: Boolean = true,
    content: @Composable (Int) -> Unit
) {
    if (pageCount <= 0) return
    val safeSelectedIndex = selectedIndex.coerceIn(0, pageCount - 1)
    val latestSelectedIndex by rememberUpdatedState(safeSelectedIndex)
    val latestOnSelected by rememberUpdatedState(onSelected)
    val latestProgressState by rememberUpdatedState(progressState)
    val pagerState = rememberPagerState(
        initialPage = safeSelectedIndex,
        pageCount = { pageCount }
    )

    // 新目标会自动取消上一轮动画，并从当前偏移继续移动；禁止直接 scrollToPage，
    // 避免频繁点击和跨项切换时出现瞬移、停顿或中间状态结算。
    LaunchedEffect(safeSelectedIndex, pageCount) {
        if (pagerState.settledPage == safeSelectedIndex && !pagerState.isScrollInProgress) {
            return@LaunchedEffect
        }
        val currentPosition = pagerState.currentPage + pagerState.currentPageOffsetFraction
        val distance = kotlin.math.abs(currentPosition - safeSelectedIndex.toFloat())
        val duration = (170f + distance.coerceAtMost(2f) * 35f).toInt()
        pagerState.animateScrollToPage(
            page = safeSelectedIndex,
            animationSpec = tween(
                durationMillis = duration,
                easing = MiaoWuMotion.Standard
            )
        )
    }

    // 只在真正停靠后同步业务选中项。拖动过程由 progressState 单独驱动顶部视觉，
    // 不触发首页/发现页整块数据与列表重组。
    LaunchedEffect(pagerState, pageCount) {
        snapshotFlow { pagerState.isScrollInProgress to pagerState.settledPage }
            .distinctUntilChanged()
            .collect { (isScrolling, settledPage) ->
                if (
                    !isScrolling &&
                    settledPage in 0 until pageCount &&
                    settledPage != latestSelectedIndex
                ) {
                    latestOnSelected(settledPage)
                }
            }
    }

    // currentPage + currentPageOffsetFraction 是连续且随手指实时变化的绝对页坐标。
    // 这里只更新稳定状态对象，读取范围局限在顶部选卡，减少滑动掉帧。
    LaunchedEffect(pagerState, pageCount, progressState) {
        snapshotFlow {
            (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                .coerceIn(0f, (pageCount - 1).toFloat())
        }
            .distinctUntilChanged()
            .collect { pagePosition ->
                latestProgressState?.position = pagePosition
            }
    }

    HorizontalPager(
        state = pagerState,
        modifier = modifier,
        userScrollEnabled = userScrollEnabled,
        key = { page -> page }
    ) { page ->
        content(page)
    }
}

/**
 * 无滑动、无过渡动画的选卡内容容器。
 *
 * 仅供二级选卡和不需要一级切换动效的局部内容使用。内容在同一位置立即替换，
 * 不创建 Pager，也不注册横向手势。一级选卡统一使用 [AppPrimarySwipeTabPages]。
 */
@MiaoWuUiStandard
@Composable
fun AppTabPageContent(
    selectedIndex: Int,
    pageCount: Int,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit
) {
    if (pageCount <= 0) return
    Box(modifier = modifier) {
        content(selectedIndex.coerceIn(0, pageCount - 1))
    }
}

@Composable
fun AppTabCard(
    tabs: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    redDots: List<Boolean> = emptyList()
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.Control,
        color = MaterialTheme.colorScheme.secondaryContainer,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, title ->
                val selected = selectedIndex == index
                val itemColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard),
                    label = "app-tab-card-color"
                )
                val itemContentColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard),
                    label = "app-tab-card-content-color"
                )
                val itemScale by animateFloatAsState(
                    targetValue = if (selected) 1f else 0.97f,
                    animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard),
                    label = "app-tab-card-scale"
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .graphicsLayer {
                            scaleX = itemScale
                            scaleY = itemScale
                        }
                        .appSilentClickable { onSelected(index) },
                    shape = RoundedCornerShape(14.dp),
                    color = itemColor,
                    contentColor = itemContentColor,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = itemContentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (redDots.getOrNull(index) == true) {
                                Spacer(Modifier.size(5.dp))
                                Box(Modifier.size(6.dp).background(Color(0xFFE53935), CircleShape))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 广播剧详情页原始“继续播放 / 立即播放”卡片。
 *
 * 仅从 DramaDetailScreen 原样迁移到统一控件文件，布局、尺寸、圆角、文案和按钮均保持原实现。
 */
@MiaoWuUiStandard
@Composable
fun AppContinuePlayCard(
    isContinue: Boolean,
    isPlayingNow: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isContinue) "继续播放" else "立即播放",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isPlayingNow) "当前剧集正在播放，点击进入播放器" else if (isContinue) "从当前集和当前进度继续播放" else "从第一集开始播放",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onClick,
                shape = MaterialTheme.shapes.large,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Icon(
                    if (isPlayingNow) MiaoWuIcons.Pause else MiaoWuIcons.Play,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (isContinue) "继续播放" else "立即播放")
            }
        }
    }
}


@MiaoWuUiStandard
@Composable
fun AppPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: Int? = null,
    loading: Boolean = false,
    minHeight: Dp = 44.dp,
    horizontalPadding: Dp = 12.dp,
    verticalPadding: Dp = 8.dp,
    shape: Shape = RoundedCornerShape(12.dp)
) {
    // 页面主操作按钮与标准弹窗确认按钮共用同一套视觉：主题色填充、44dp 基准高度、12dp 圆角。
    // 登录、注册、VIP、重试等页面不再维护一套独立的大圆角按钮样式。
    val interactive = enabled && !loading
    if (loading) {
        // 请求期间加载仍统一登记到屏幕中央标准加载卡，按钮本体保持稳定尺寸。
        FanjiaoLoadingOverlay()
    }
    val container = MaterialTheme.colorScheme.primary
    val content = MaterialTheme.colorScheme.onPrimary
    Surface(
        modifier = modifier
            .heightIn(min = maxOf(minHeight, 44.dp))
            .then(if (interactive) Modifier.appSilentClickable(onClick = onClick) else Modifier),
        shape = shape,
        color = if (enabled) container else container.copy(alpha = 0.38f),
        contentColor = if (enabled) content else content.copy(alpha = 0.58f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = horizontalPadding.coerceAtLeast(12.dp),
                    vertical = verticalPadding.coerceAtLeast(8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (!loading && icon != null) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp), tint = if (enabled) content else content.copy(alpha = 0.58f))
                    androidx.compose.foundation.layout.Spacer(Modifier.size(7.dp))
                }
                Text(
                    text = text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@MiaoWuUiStandard
@Composable
fun AppSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: Int? = null
) {
    // 次级按钮统一为文字按钮样式：不再使用浅色模式下不明显的纯白外层卡片。
    val contentColor = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
    Surface(
        modifier = if (enabled) modifier.heightIn(min = AppDimens.ControlHeight).appSilentClickable(onClick = onClick) else modifier.heightIn(min = AppDimens.ControlHeight),
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
            }
            Text(
                text = text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}


/**
 * UI规范：单行全宽辅助/取消型按钮。
 * 适用于“免密登录”“同步 QQ 信息”“获取验证码”等次级操作；视觉与标准弹窗取消按钮一致：
 * 中性底色、44dp 基准高度、12dp 圆角，不再使用“白底/透明底 + 主题色字 + 描边”的旧样式。
 */
@MiaoWuUiStandard
@Composable
fun AppSingleLineActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: Int? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    shape: Shape = RoundedCornerShape(12.dp)
) {
    val container = MaterialTheme.colorScheme.secondaryContainer
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .then(if (enabled) Modifier.appSilentClickable(onClick = onClick) else Modifier),
        shape = shape,
        color = if (enabled) container else container.copy(alpha = 0.58f),
        contentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.38f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
                androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
            }
            Text(
                text = text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Normal
            )
        }
    }
}

@MiaoWuUiStandard
@Composable
fun AppTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
    leadingIcon: Int? = null,
    trailingIcon: Int? = null,
    iconSize: Dp = 18.dp
) {
    val contentColor = if (enabled) color else color.copy(alpha = 0.42f)
    Surface(
        modifier = if (enabled) modifier.heightIn(min = 44.dp).appSilentClickable(onClick = onClick) else modifier.heightIn(min = 44.dp),
        shape = AppShapes.Control,
        color = Color.Transparent,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(iconSize))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            if (trailingIcon != null) {
                Spacer(Modifier.width(6.dp))
                Icon(trailingIcon, contentDescription = null, modifier = Modifier.size(iconSize))
            }
        }
    }
}

@MiaoWuUiStandard
@Composable
fun AppPlainIconButton(
    icon: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.size(AppDimens.IconButtonSize),
    enabled: Boolean = true,
    iconSize: Dp = 22.dp,
    tint: Color = LocalContentColor.current,
    @Suppress("UNUSED_PARAMETER") useClickEffect: Boolean = false
) {
    val clickModifier = if (enabled) {
        Modifier.appSilentClickable(onClick = onClick)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .then(clickModifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            iconRes = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(iconSize),
            tint = if (enabled) tint else tint.copy(alpha = 0.42f)
        )
    }
}

@MiaoWuUiStandard
@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checkedTrackColor: Color = MaterialTheme.colorScheme.primary,
    uncheckedTrackColor: Color = MaterialTheme.colorScheme.outlineVariant
) {
    // Switch 只反映当前状态，不保留按下、波纹或切换位移动画。
    // 用户点击后由业务状态直接决定轨道颜色和圆点位置。
    val trackColor = when {
        !enabled && checked -> checkedTrackColor.copy(alpha = 0.35f)
        !enabled -> uncheckedTrackColor.copy(alpha = 0.35f)
        checked -> checkedTrackColor
        else -> uncheckedTrackColor
    }
    val thumbOffset = if (checked) 20.dp else 0.dp
    val switchInputModifier = if (enabled) {
        Modifier.pointerInput(checked, onCheckedChange) {
            detectTapGestures(onTap = { onCheckedChange(!checked) })
        }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .width(46.dp)
            .height(26.dp)
            .clip(CircleShape)
            .background(trackColor)
            .then(switchInputModifier)
            .semantics {
                role = Role.Switch
                stateDescription = if (checked) "已开启" else "已关闭"
                if (enabled) {
                    semanticsOnClick {
                        onCheckedChange(!checked)
                        true
                    }
                }
            }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = if (enabled) 1f else 0.70f))
        )
    }
}

@MiaoWuUiStandard
@Composable
fun AppIconButton(
    icon: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false
) {
    AppPlainIconButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier.size(AppDimens.IconButtonSize),
        enabled = enabled,
        iconSize = 22.dp,
        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    )
}

/**
 * UI规范：无波纹、无状态补间动画的单选圆点。
 * 外层列表项已经承载点击时，onClick 传 null，避免同一区域重复响应。
 */
@MiaoWuUiStandard
@Composable
fun AppRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedColor: Color = MaterialTheme.colorScheme.primary,
    unselectedColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val borderColor = when {
        !enabled -> unselectedColor.copy(alpha = 0.36f)
        selected -> selectedColor
        else -> unselectedColor
    }
    val base = modifier
        .size(24.dp)
        .clip(CircleShape)
        .border(2.dp, borderColor, CircleShape)
        .semantics {
            role = Role.RadioButton
            stateDescription = if (selected) "已选择" else "未选择"
        }
    Box(
        modifier = if (enabled && onClick != null) base.appSilentClickable(onClick = onClick) else base,
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(12.dp)
                    .background(if (enabled) selectedColor else selectedColor.copy(alpha = 0.36f), CircleShape)
            )
        }
    }
}

/** UI规范：可选择标签，统一静态选中态、无边框和无波纹点击。 */
@MiaoWuUiStandard
@Composable
fun AppChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedContainerColor: Color = Color.Transparent,
    unselectedContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    selectedContentColor: Color = MaterialTheme.colorScheme.onSurface,
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val container = if (selected) selectedContainerColor else unselectedContainerColor
    val content = when {
        !enabled -> unselectedContentColor.copy(alpha = 0.42f)
        selected -> selectedContentColor
        else -> unselectedContentColor
    }
    Surface(
        modifier = if (enabled) modifier.appSilentClickable(onClick = onClick) else modifier,
        shape = CircleShape,
        color = if (enabled) container else container.copy(alpha = 0.55f),
        contentColor = content,
        border = if (selected && enabled) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@MiaoWuUiStandard
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    supportingText: String? = null
) {
    val containerColor = appInputContainerColor()
    // Manbo-style fields keep the hint inside the filled surface; never use
    // Material's floating label treatment above the field.
    val inlinePlaceholder = placeholder ?: label
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = singleLine,
        shape = RoundedCornerShape(if (singleLine) 14.dp else 12.dp),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        label = null,
        placeholder = inlinePlaceholder?.let { { Text(it) } },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        isError = isError,
        supportingText = supportingText?.let {
            {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            disabledBorderColor = Color.Transparent,
            errorBorderColor = MaterialTheme.colorScheme.error,
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
            disabledContainerColor = containerColor.copy(alpha = 0.68f),
            cursorColor = MaterialTheme.colorScheme.primary,
            focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
        )
    )
}


/**
 * 会员购/充值类页面使用的标准卡密输入框。
 * 保留 App* 控件约束，但视觉上采用更轻的圆角、弱边框和可配置强调色，
 * 避免直接复用普通表单输入框后与支付页面风格割裂。
 */
@MiaoWuUiStandard
@Composable
fun AppPurchaseCodeField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = appInputContainerColor(),
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    activeBorderColor: Color = accentColor.copy(alpha = 0.55f)
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, if (value.isNotBlank()) activeBorderColor else borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
            label = null,
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
            },
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                disabledBorderColor = Color.Transparent,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                cursorColor = accentColor,
                focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
            )
        )
    }
}

/** 搜索页专用的紧凑胶囊输入框，保持 44dp 高度，不继承表单输入框的浮动标签布局。 */
@MiaoWuUiStandard
@Composable
fun AppSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    Surface(
        modifier = modifier.height(36.dp),
        shape = RoundedCornerShape(10.dp),
        color = appInputContainerColor(compact = true),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            leadingIcon?.invoke()
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                decorationBox = { innerField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isBlank()) {
                            Text(
                                placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                                maxLines = 1
                            )
                        }
                        innerField()
                    }
                }
            )
            trailingIcon?.invoke()
        }
    }
}

/** Neutral filled input surfaces measured from the installed Manbo app. */
@Composable
internal fun appInputContainerColor(compact: Boolean = false): Color =
    if (LocalMiaoWuBrandVisuals.current.isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else if (compact) {
        Color(0xFFF2F2F3)
    } else {
        // Keep enough contrast against the white dialog surface so the field
        // remains visibly filled, including on low-contrast displays.
        Color(0xFFF0F0F2)
    }

/** Standard password field. Password visibility belongs here so every form behaves identically. */
@MiaoWuUiStandard
@Composable
fun AppPasswordTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    var passwordVisible by remember { mutableStateOf(false) }
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        placeholder = placeholder,
        enabled = enabled,
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        keyboardActions = keyboardActions,
        trailingIcon = {
            AppPlainIconButton(
                icon = if (passwordVisible) MiaoWuIcons.VisibilityOff else MiaoWuIcons.Visibility,
                contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                onClick = { passwordVisible = !passwordVisible },
                iconSize = 16.dp
            )
        },
        isError = isError,
        supportingText = supportingText
    )
}

const val MiaoWuLoadingPageMessage = "正在加载..."
val MiaoWuPageLoadingSize = 52.dp

/**
 * 内容页首屏骨架。参考目标应用的加载策略：没有旧数据时显示页面结构，刷新时保留旧内容，
 * 只有分页才在列表底部显示小型进度。整页只创建一个动画，避免每个占位块各自占用 GPU。
 */
@MiaoWuUiStandard
@Composable
fun AppContentSkeleton(
    modifier: Modifier = Modifier,
    rows: Int = 5,
    showHero: Boolean = true,
    message: String? = null,
    expandToMaxHeight: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "content-skeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.82f,
        animationSpec = infiniteRepeatable(
            animation = tween(920, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "content-skeleton-pulse"
    )
    val blockColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = pulse)
    val skeletonBackground = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.18f)
    val visibleRows = if (expandToMaxHeight) rows.coerceIn(8, 10) else rows.coerceIn(1, 8)
    Box(
        modifier = modifier
            .then(if (expandToMaxHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .background(skeletonBackground)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (showHero) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(166.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(blockColor)
                )
            }
            repeat(visibleRows) { index ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(76.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(70.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(blockColor)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(if (index % 2 == 0) 0.72f else 0.56f)
                                .height(15.dp)
                                .clip(CircleShape)
                                .background(blockColor)
                        )
                        Box(
                            Modifier
                                .fillMaxWidth(if (index % 3 == 0) 0.9f else 0.76f)
                                .height(11.dp)
                                .clip(CircleShape)
                                .background(blockColor.copy(alpha = pulse * 0.76f))
                        )
                    }
                }
            }
            if (!message.isNullOrBlank()) {
                Text(
                    text = message,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** 首屏海报网格骨架，用于发现页等以封面卡片为主的内容区，避免用列表骨架造成布局跳动。 */
@MiaoWuUiStandard
@Composable
fun AppPosterGridSkeleton(
    modifier: Modifier = Modifier,
    columns: Int,
    rows: Int = 5,
    portrait: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "poster-grid-skeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.82f,
        animationSpec = infiniteRepeatable(
            animation = tween(920, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "poster-grid-skeleton-pulse"
    )
    val blockColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = pulse)
    val safeColumns = columns.coerceIn(2, 7)
    val skeletonBackground = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.18f)
    Box(
        modifier = modifier.fillMaxSize().background(skeletonBackground)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            repeat(rows.coerceIn(5, 6)) { rowIndex ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    repeat(safeColumns) { columnIndex ->
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(if (portrait) 0.68f else 1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(blockColor)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if ((rowIndex + columnIndex) % 2 == 0) 0.82f else 0.64f)
                                    .height(12.dp)
                                    .clip(CircleShape)
                                    .background(blockColor.copy(alpha = pulse * 0.82f))
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * UI规范：页面/整块内容的标准加载态。
 * 统一复用首页同款灰色卡片 + 饭角 GIF，并在当前可用区域正中央显示。
 * 注意：骨架屏继续使用 AppContentSkeleton / AppPosterGridSkeleton，禁止替换。
 */
@MiaoWuUiStandard
@Composable
fun AppLoadingPage(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") message: String = MiaoWuLoadingPageMessage,
    containerColor: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") contentColor: Color = Color.Unspecified
) {
    val resolvedContainerColor = if (containerColor == Color.Unspecified) {
        Color.Transparent
    } else {
        containerColor
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(resolvedContainerColor)
    )
    FanjiaoLoadingOverlay()
}

/** 兼容旧调用；所有页面级纯加载态统一进入标准加载组件。 */
@MiaoWuUiStandard
@Composable
fun AppLoadingState(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") message: String? = MiaoWuLoadingPageMessage
) {
    Box(modifier = modifier.fillMaxSize())
    FanjiaoLoadingOverlay()
}

/** 列表/局部区域加载也复用同一标准卡片；仅居中区域由调用方 modifier 决定。 */
@MiaoWuUiStandard
@Composable
fun AppInlineLoadingState(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") compact: Boolean = false
) {
    // 保留列表占位高度以避免分页时内容跳动，动画本体统一显示在屏幕正中的最高层标准卡片。
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp)
    )
    FanjiaoLoadingOverlay()
}

/** UI规范：列表/分区内空状态。 */
@MiaoWuUiStandard
@Composable
fun AppInlineEmptyState(
    message: String,
    modifier: Modifier = Modifier,
    contentPadding: Dp = 18.dp,
    contained: Boolean = true
) {
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth().padding(contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppIconTile(
                iconRes = MiaoWuIcons.Info,
                size = 42.dp,
                iconSize = 20.dp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                message,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
    if (contained) AppCard(modifier = modifier, tonal = true, content = content)
    else Box(modifier = modifier, contentAlignment = Alignment.Center) { content() }
}

/** UI规范：列表内可重试错误状态。 */
@MiaoWuUiStandard
@Composable
fun AppInlineErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppDimens.SectionGap)
        ) {
            Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            AppPrimaryButton(text = "重试", onClick = onRetry)
        }
    }
}

@MiaoWuUiStandard
@Composable
fun AppEmptyState(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppIconTile(
                iconRes = MiaoWuIcons.Info,
                size = 48.dp,
                iconSize = 22.dp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            if (!message.isNullOrBlank()) {
                Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            if (actionText != null && onAction != null) {
                AppPrimaryButton(text = actionText, onClick = onAction, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@MiaoWuUiStandard
@Composable
fun AppErrorState(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    AppEmptyState(
        title = "加载失败",
        message = message,
        actionText = if (onRetry == null) null else "重试",
        onAction = onRetry,
        modifier = modifier
    )
}

/** 全项目唯一的圆形勾选控件。 */
@MiaoWuUiStandard
@Composable
fun AppCircularCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 16.dp
) {
    val borderColor = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val backgroundColor = if (checked) MaterialTheme.colorScheme.primary else Color.Transparent
    Surface(
        modifier = modifier
            .size(size)
            .then(
                if (onCheckedChange != null) Modifier.appSilentClickable(enabled) { onCheckedChange(!checked) }
                else Modifier
            ),
        shape = CircleShape,
        color = backgroundColor,
        contentColor = if (checked) MaterialTheme.colorScheme.onPrimary else Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        if (checked) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    iconRes = MiaoWuIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(size * 0.46f),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

/** 全项目统一的下拉选择控件。
 * 选中值与箭头始终横向紧邻，业务页不得再复制下拉框布局。
 */
@MiaoWuUiStandard
@Composable
fun AppDropdownSelect(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onExpandedChange: (Boolean) -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    val safeIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    val canExpand = enabled && options.isNotEmpty()

    fun updateExpanded(next: Boolean) {
        if (expanded == next) return
        expanded = next
        onExpandedChange(next)
    }

    Box(modifier = modifier.wrapContentWidth()) {
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .appSilentClickable(canExpand) { updateExpanded(!expanded) }
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = options.getOrNull(safeIndex).orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
            Icon(
                iconRes = MiaoWuIcons.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(17.dp).rotate(if (expanded) 180f else 0f),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { updateExpanded(false) },
            modifier = Modifier
                .widthIn(min = 144.dp, max = 184.dp)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            fontWeight = if (index == safeIndex) FontWeight.Bold else FontWeight.Normal,
                            color = if (index == safeIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    onClick = {
                        updateExpanded(false)
                        onSelected(index)
                    },
                    trailingIcon = if (index == safeIndex) {
                        { Icon(MiaoWuIcons.Check, null, Modifier.size(18.dp), MaterialTheme.colorScheme.primary) }
                    } else null
                )
            }
        }
    }
}

/** 页面统一下拉刷新容器。 */
@OptIn(ExperimentalMaterialApi::class)
@MiaoWuUiStandard
@Composable
fun AppPullRefreshBox(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    refreshFeedbackText: String = "刷新完成",
    content: @Composable () -> Unit
) {
    if (!enabled) {
        Box(modifier = modifier) { content() }
        return
    }
    val globalSnackbarHostState = LocalGlobalSnackbarHost.current
    var refreshAnimationActive by remember { mutableStateOf(false) }
    var userRefreshPending by remember { mutableStateOf(false) }
    var userRefreshStarted by remember { mutableStateOf(false) }
    // `refreshing` is the data layer's loading state. It can become true when a screen
    // enters, resumes, retries, or refreshes silently. Only a pull gesture should move
    // the pull-refresh indicator into its refreshing position, otherwise every
    // background load looks like an automatic pull-to-refresh.
    val effectiveRefreshing = refreshAnimationActive

    // 保留最短刷新指示时长，避免接口返回过快时动画闪烁。
    // 只要真实数据层仍在 refreshing，本段 delay 就会因 key 变化被取消；
    // 必须在真实 refreshing=false 后重新完整走完收尾动画。
    LaunchedEffect(refreshing, refreshAnimationActive) {
        if (refreshAnimationActive && !refreshing) {
            delay(420)
            refreshAnimationActive = false
        }
    }

    // 刷新反馈必须晚于刷新控件“真正离开组合树”。
    // 这里额外跨过一个显示帧，保证全局加载 Host 已完成 token 注销和窗口销毁，
    // 然后才把 Toast 推入同一最高瞬态层，二者不会抢占屏幕中央。
    LaunchedEffect(userRefreshPending, userRefreshStarted, refreshing, refreshAnimationActive) {
        if (
            userRefreshPending &&
            userRefreshStarted &&
            !refreshing &&
            !refreshAnimationActive
        ) {
            delay(32)
            val host = globalSnackbarHostState
            if (host != null) {
                host.currentSnackbarData?.dismiss()
                host.showSnackbar(refreshFeedbackText)
            } else {
                AppGlobalDialog.show(refreshFeedbackText)
            }
            userRefreshPending = false
            userRefreshStarted = false
        }
    }
    val state = rememberPullRefreshState(
        refreshing = effectiveRefreshing,
        onRefresh = {
            userRefreshPending = true
            userRefreshStarted = true
            refreshAnimationActive = true
            onRefresh()
        }
    )
    Box(modifier = modifier.pullRefresh(state)) {
        content()
        AppPullRefreshIndicator(refreshing = effectiveRefreshing)
    }
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
private fun AppPullRefreshIndicator(
    refreshing: Boolean
) {
    // 全局标准加载卡只绑定明确的刷新生命周期，不再跟随 PullRefreshState 的残余 progress。
    // 部分 OEM 在手势回弹结束后仍会短暂保留 progress>0；若继续读取它，会出现数据已刷新完成但
    // 屏幕中央加载卡仍滞留的现象。
    if (!refreshing) return
    FanjiaoLoadingOverlay()
}

private val LocalAppDialogDismissRequest = compositionLocalOf<(() -> Unit)?> { null }

/**
 * UI规范：项目唯一的 Material 对话框入口。
 * 新增对话框必须使用本组件，统一背景、圆角、高度和默认文字颜色。
 */
@MiaoWuUiStandard
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = AppShapes.Dialog,
    containerColor: Color = appDialogContainerColor(),
    iconContentColor: Color = MaterialTheme.colorScheme.secondary,
    titleContentColor: Color = MaterialTheme.colorScheme.onSurface,
    textContentColor: Color = MaterialTheme.colorScheme.onSurface,
    tonalElevation: Dp = 0.dp,
    autoScrollText: Boolean = true,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
) {
    /*
     * 标准弹窗几何以漫播隐私协议弹窗为参考：
     * - 手机端约 32~36dp 外边距，最大宽度 360dp；
     * - 标题居中；
     * - 正文 14sp / 20sp，滚动视口最高 372dp；
     * - 底部 26dp 渐隐层只覆盖正文，“下滑查看更多”独立排在正文框下方；
     * - 两个动作按钮等宽、44dp 高、12dp 圆角，并保留更充足的内容/按钮呼吸空间。
     * 所有业务弹窗只提供内容，不得在页面内重新定义这些参数。
     */
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.apply {
                // 强制所有 OEM 使用同一物理窗口坐标系和同一全屏 dim 区域，
                // 避免状态栏/手势栏 inset 差异把弹窗整体挤高、挤窄。
                WindowCompat.setDecorFitsSystemWindows(this, false)
                setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                addFlags(
                    WindowManager.LayoutParams.FLAG_DIM_BEHIND or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                )
                setDimAmount(0.58f)
                attributes = attributes.apply {
                    width = WindowManager.LayoutParams.MATCH_PARENT
                    height = WindowManager.LayoutParams.MATCH_PARENT
                    gravity = Gravity.FILL
                    x = 0
                    y = 0
                }
                setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT
                )
                decorView.setPadding(0, 0, 0, 0)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 36.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(),
                shape = shape,
                color = containerColor,
                contentColor = textContentColor,
                tonalElevation = tonalElevation,
                shadowElevation = 0.dp
            ) {
                CompositionLocalProvider(LocalAppDialogDismissRequest provides onDismissRequest) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 12.dp)
                ) {
                    icon?.let { iconContent ->
                        CompositionLocalProvider(LocalContentColor provides iconContentColor) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                iconContent()
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    title?.let { titleContent ->
                        CompositionLocalProvider(LocalContentColor provides titleContentColor) {
                            ProvideTextStyle(
                                MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 19.sp,
                                    lineHeight = 27.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    titleContent()
                                }
                            }
                        }
                        if (text != null) Spacer(Modifier.height(11.dp))
                    }

                    text?.let { dialogContent ->
                        CompositionLocalProvider(LocalContentColor provides textContentColor) {
                            ProvideTextStyle(
                                MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Normal
                                )
                            ) {
                                if (autoScrollText) {
                                    AppDialogScrollableArea(
                                        maxHeight = 372.dp,
                                        containerColor = containerColor
                                    ) {
                                        dialogContent()
                                    }
                                } else {
                                    Box(Modifier.padding(horizontal = 8.dp)) {
                                        dialogContent()
                                    }
                                }
                            }
                        }
                    }

                    if (text != null) Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        dismissButton?.invoke()
                        confirmButton()
                    }
                }
                }
            }
        }
    }
}

/** 统一的弹窗选择项，供账号、设备、播放源等选择场景复用。 */
@MiaoWuUiStandard
@Composable
fun AppSelectionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    AppListItemSurface(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            leadingContent?.invoke()
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                subtitle?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            trailingContent?.invoke()
        }
    }
}

/** 仅滚动弹窗中的说明正文；输入框、倒计时、提示和底部动作保持固定。 */
@MiaoWuUiStandard
@Composable
fun AppDialogScrollableText(
    text: String,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 116.dp,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    if (text.isBlank()) return
    AppDialogScrollableArea(
        modifier = modifier,
        maxHeight = maxHeight,
        containerColor = appDialogContainerColor()
    ) {
        Text(text = text, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * 弹窗统一滚动正文框：
 * - 正文独立滚动；
 * - 底部 26dp 渐隐层提示仍有内容，但不为渐隐层额外预留空白；
 * - “下滑查看更多”独立排在正文框下方；渐隐层仍固定覆盖正文框底部原位置。
 */
@Composable
private fun AppDialogScrollableArea(
    maxHeight: Dp,
    containerColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scrollState = rememberScrollState()
    val showBottomFade by remember(scrollState) {
        derivedStateOf { scrollState.maxValue > 0 && scrollState.value < scrollState.maxValue }
    }

    // 渐隐层仍然固定覆盖正文框底部；提示文字独立排在正文框下面，不再压在渐变遮罩上。
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .clipToBounds()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 8.dp),
                content = content
            )
            if (showBottomFade) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(26.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    containerColor.copy(alpha = 0.72f),
                                    containerColor
                                )
                            )
                        )
                )
            }
        }
        // 提示行始终保留固定高度：滚动到底后只隐藏文字，不回收占位，
        // 这样正文框、渐变遮罩和底部按钮都不会因为提示消失而发生纵向跳动。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            if (showBottomFade) {
                Text(
                    text = "下滑查看更多",
                    modifier = Modifier.padding(top = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
                    fontSize = 11.sp,
                    lineHeight = 14.sp
                )
            }
        }
    }
}

/** 全项目统一的展开/收起图标按钮。 */
@MiaoWuUiStandard
@Composable
fun AppExpandCollapseButton(
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expandedDescription: String = "收起",
    collapsedDescription: String = "展开",
    iconSize: Dp = MiaoWuTopBarNavigationIconSize,
    useClickEffect: Boolean = true
) {
    AppPlainIconButton(
        icon = if (expanded) MiaoWuIcons.KeyboardArrowDown else MiaoWuIcons.KeyboardArrowUp,
        contentDescription = if (expanded) expandedDescription else collapsedDescription,
        onClick = onClick,
        modifier = modifier,
        iconSize = iconSize,
        tint = MaterialTheme.colorScheme.onSurface,
        useClickEffect = useClickEffect
    )
}

/**
 * 对话框内的“三级/行内动作”纯文字按钮。
 * 标准弹窗底部的取消/确认必须使用 [AppDialogButtonRow]；
 * 本组件仅保留给三动作弹窗、播放器词条操作等明确需要轻量行内动作的场景。
 */
@MiaoWuUiStandard
@Composable
fun AppDialogTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
    maxLines: Int = 1,
    horizontalPadding: Dp = 12.dp
) {
    // 三级/行内动作：主题色纯文字，无边框、无底色、无点击反馈。
    // 个别长文案（例如资源访问弹窗“开通VIP免密码”）允许两行完整展示，默认行为保持不变。
    Surface(
        modifier = if (enabled) modifier.heightIn(min = 44.dp).appSilentClickable(onClick = onClick) else modifier.heightIn(min = 44.dp),
        shape = AppShapes.Control,
        color = Color.Transparent,
        contentColor = if (enabled) color else color.copy(alpha = 0.38f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                maxLines = maxLines.coerceAtLeast(1),
                overflow = if (maxLines <= 1) TextOverflow.Ellipsis else TextOverflow.Clip,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * UI规范：对话框底部动作区。
 * 按“提示绑定邮箱/设备”的布局规范排列：左侧为纯文字次要动作，右侧为主题色主动作；
 * 两个按钮等宽、横向间距固定。后续弹窗不要再用 Material 默认 confirm/dismiss 排布。
 */
@MiaoWuUiStandard
@Composable
fun AppDialogSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val container = MaterialTheme.colorScheme.secondaryContainer
    val content = MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = modifier
            .height(44.dp)
            .then(if (enabled) Modifier.appSilentClickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(12.dp),
        color = if (enabled) container else container.copy(alpha = 0.58f),
        contentColor = if (enabled) content else content.copy(alpha = 0.38f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@MiaoWuUiStandard
@Composable
fun AppDialogPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val container = MaterialTheme.colorScheme.primary
    val content = MaterialTheme.colorScheme.onPrimary
    Surface(
        modifier = modifier
            .height(44.dp)
            .then(if (enabled) Modifier.appSilentClickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(12.dp),
        color = if (enabled) container else container.copy(alpha = 0.38f),
        contentColor = if (enabled) content else content.copy(alpha = 0.58f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 项目标准弹窗底部动作区。
 * 参考漫播：双按钮等宽，左侧浅灰/深灰次要按钮，右侧主题色主按钮；
 * 44dp 高、12dp 圆角、10dp 间距；正文与动作区之间统一保留 10dp；业务页禁止覆盖这些几何参数。
 */
@MiaoWuUiStandard
@Composable
fun AppDialogButtonRow(
    confirmText: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String? = null,
    onDismiss: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    dismissEnabled: Boolean = true,
    showDismiss: Boolean = true
) {
    val resolvedDismiss: () -> Unit = if (!showDismiss) {
        { }
    } else {
        onDismiss ?: requireNotNull(LocalAppDialogDismissRequest.current) {
            "AppDialogButtonRow must be hosted by AppAlertDialog or provide onDismiss explicitly"
        }
    }
    val resolvedDismissText = dismissText?.takeIf { it.isNotBlank() } ?: "取消"
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showDismiss) {
            AppDialogSecondaryButton(
                text = resolvedDismissText,
                onClick = resolvedDismiss,
                enabled = dismissEnabled,
                modifier = Modifier.weight(1f)
            )
        }
        AppDialogPrimaryButton(
            text = confirmText,
            onClick = onConfirm,
            enabled = confirmEnabled,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Standard three-action dialog footer for entitlement/paywall flows.
 * The primary decision gets a full-width button, the alternative remains equally reachable,
 * and cancel is visually quiet at the bottom. This stays readable on narrow screens.
 */
@MiaoWuUiStandard
@Composable
fun AppDialogThreeActionColumn(
    primaryText: String,
    onPrimary: () -> Unit,
    secondaryText: String,
    onSecondary: () -> Unit,
    cancelText: String = "取消",
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppDialogPrimaryButton(
            text = primaryText,
            onClick = onPrimary,
            modifier = Modifier.fillMaxWidth()
        )
        AppDialogSecondaryButton(
            text = secondaryText,
            onClick = onSecondary,
            modifier = Modifier.fillMaxWidth()
        )
        AppDialogTextAction(
            text = cancelText,
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@MiaoWuUiStandard
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    CenterAlignedTopAppBar(
        title = {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        navigationIcon = {
            if (onBack != null) {
                AppIconButton(icon = MiaoWuIcons.Back, contentDescription = "Back", onClick = onBack)
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
        )
    )
}

@MiaoWuUiStandard
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    snackbarHostState: SnackbarHostState? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    MiaoWuScreenBackground(modifier = modifier) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = { AppTopBar(title = title, onBack = onBack, actions = actions) },
            snackbarHost = {
                if (snackbarHostState != null) SnackbarHost(snackbarHostState)
            },
            containerColor = Color.Transparent,
            content = content
        )
    }
}
