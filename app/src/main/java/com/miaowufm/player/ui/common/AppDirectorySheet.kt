package com.miaowufm.player.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.WindowInsets
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.ViewCompat
import com.miaowufm.player.R
import kotlinx.coroutines.launch

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** 所有剧集、章节目录及下载选择统一使用的全屏弹层骨架。 */
@MiaoWuUiStandard
@Composable
internal fun AppDirectorySheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    centerTitle: Boolean = false,
    showCloseAction: Boolean = true,
    headerLeading: @Composable () -> Unit = {},
    headerActions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.(listMaxHeight: androidx.compose.ui.unit.Dp) -> Unit
) {
    if (!visible) return
    BackHandler(onBack = onDismiss)
    // Capture the host before entering Dialog: inside Dialog, LocalContext is a
    // dialog-themed wrapper whose chain does not reliably expose the Activity.
    val hostContext = LocalContext.current
    val hostActivity = hostContext.findActivity()
    val hostResources = hostContext.resources

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val dialogView = LocalView.current
        val density = LocalDensity.current
        var rootHeightPx by remember { mutableIntStateOf(0) }
        var headerHeightPx by remember { mutableIntStateOf(0) }
        DisposableEffect(dialogView) {
            val window = (dialogView.parent as? DialogWindowProvider)?.window
            val oldStatusBarColor = window?.statusBarColor
            val oldNavigationBarColor = window?.navigationBarColor
            val oldBackground = window?.decorView?.background
            val oldFlags = window?.attributes?.flags
            val oldDimAmount = window?.attributes?.dimAmount
            val insetsController = window?.let { WindowCompat.getInsetsController(it, dialogView) }
            val oldLightStatusBars = insetsController?.isAppearanceLightStatusBars
            val oldLightNavigationBars = insetsController?.isAppearanceLightNavigationBars
            val oldStatusBarContrast = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window?.isStatusBarContrastEnforced else null
            val oldNavigationBarContrast = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window?.isNavigationBarContrastEnforced else null

            window?.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN or WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
            window?.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window?.attributes = window?.attributes?.apply { dimAmount = 0.32f }
            window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            window?.setBackgroundDrawable(ColorDrawable(Color.Transparent.toArgb()))
            window?.let { WindowCompat.setDecorFitsSystemWindows(it, false) }
            window?.statusBarColor = Color.Transparent.toArgb()
            window?.navigationBarColor = Color.Transparent.toArgb()
            insetsController?.show(WindowInsetsCompat.Type.statusBars())
            insetsController?.isAppearanceLightStatusBars = false
            insetsController?.isAppearanceLightNavigationBars = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window?.isStatusBarContrastEnforced = false
                window?.isNavigationBarContrastEnforced = false
            }

            onDispose {
                if (oldStatusBarColor != null) window?.statusBarColor = oldStatusBarColor
                if (oldNavigationBarColor != null) window?.navigationBarColor = oldNavigationBarColor
                window?.setBackgroundDrawable(oldBackground)
                if (oldDimAmount != null) window?.attributes = window.attributes.apply { dimAmount = oldDimAmount }
                if (oldLightStatusBars != null) insetsController?.isAppearanceLightStatusBars = oldLightStatusBars
                if (oldLightNavigationBars != null) insetsController?.isAppearanceLightNavigationBars = oldLightNavigationBars
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    if (oldStatusBarContrast != null) window?.isStatusBarContrastEnforced = oldStatusBarContrast
                    if (oldNavigationBarContrast != null) window?.isNavigationBarContrastEnforced = oldNavigationBarContrast
                }
                if (oldFlags != null && window != null) window.attributes.flags = oldFlags
            }
        }

        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .onSizeChanged { rootHeightPx = it.height }
        ) {
            val measuredRootHeight = if (rootHeightPx > 0) {
                with(density) { rootHeightPx.toDp() }
            } else {
                maxHeight
            }
            val hostDecorView = hostActivity?.window?.decorView
            fun WindowInsetsCompat.safeBottom(): Int = maxOf(
                getInsets(WindowInsetsCompat.Type.navigationBars()).bottom,
                getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars()).bottom,
                getInsets(WindowInsetsCompat.Type.systemGestures()).bottom,
                getInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemGestures()).bottom,
                getInsets(WindowInsetsCompat.Type.mandatorySystemGestures()).bottom,
                getInsetsIgnoringVisibility(WindowInsetsCompat.Type.mandatorySystemGestures()).bottom,
                getInsets(WindowInsetsCompat.Type.tappableElement()).bottom,
                getInsetsIgnoringVisibility(WindowInsetsCompat.Type.tappableElement()).bottom,
                @Suppress("DEPRECATION") systemWindowInsetBottom,
                @Suppress("DEPRECATION") stableInsetBottom
            )
            val hostBottomPx = hostDecorView
                ?.let(ViewCompat::getRootWindowInsets)
                ?.safeBottom()
                ?: 0
            val dialogBottomPx = ViewCompat.getRootWindowInsets(dialogView)?.safeBottom() ?: 0
            val metricsBottomPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                hostActivity?.windowManager?.currentWindowMetrics?.windowInsets
                    ?.getInsetsIgnoringVisibility(
                        WindowInsets.Type.navigationBars() or
                            WindowInsets.Type.systemGestures() or
                            WindowInsets.Type.mandatorySystemGestures()
                    )?.bottom ?: 0
            } else 0
            fun androidDimensionPx(resources: android.content.res.Resources, name: String): Int {
                val id = resources.getIdentifier(name, "dimen", "android")
                return if (id != 0) resources.getDimensionPixelSize(id) else 0
            }
            val navigationBarResourcePx = maxOf(
                androidDimensionPx(hostResources, "navigation_bar_height"),
                androidDimensionPx(dialogView.resources, "navigation_bar_height"),
                androidDimensionPx(hostResources, "navigation_bar_gesture_height"),
                androidDimensionPx(dialogView.resources, "navigation_bar_gesture_height"),
                androidDimensionPx(hostResources, "navigation_bar_frame_height"),
                androidDimensionPx(dialogView.resources, "navigation_bar_frame_height")
            )
            val navigationBottomPx = maxOf(
                hostBottomPx,
                dialogBottomPx,
                metricsBottomPx,
                navigationBarResourcePx
            )
            val navigationBottom = with(density) { navigationBottomPx.toDp() }
            val headerHeight = with(density) { headerHeightPx.toDp() }
            val sheetMaxHeight = measuredRootHeight * 0.62f
            val listMaxHeight = (sheetMaxHeight - headerHeight - navigationBottom).coerceAtLeast(0.dp)
            Box(Modifier.fillMaxSize().background(Color.Transparent).appSilentClickable(onClick = onDismiss))
            AnimatedVisibility(
                visible = true,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                enter = slideInVertically(
                    animationSpec = tween(MiaoWuMotion.ContentMillis, easing = MiaoWuMotion.EmphasizedDecelerate)
                ) { it } + fadeIn(animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard))
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth().heightIn(max = sheetMaxHeight),
                    shape = AppShapes.Sheet,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = navigationBottom)
                    ) {
                        if (centerTitle) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onSizeChanged { headerHeightPx = it.height }
                                    .padding(horizontal = 18.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.align(Alignment.CenterStart),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    headerLeading()
                                }
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = 72.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    modifier = Modifier.align(Alignment.CenterEnd),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    headerActions()
                                    if (showCloseAction) {
                                        AppPlainIconButton(
                                            icon = MiaoWuIcons.Close,
                                            contentDescription = "关闭",
                                            onClick = onDismiss,
                                            iconSize = 17.dp,
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onSizeChanged { headerHeightPx = it.height }
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                headerLeading()
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                headerActions()
                                if (showCloseAction) {
                                    AppPlainIconButton(
                                        icon = MiaoWuIcons.Close,
                                        contentDescription = "关闭",
                                        onClick = onDismiss,
                                        iconSize = 17.dp,
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        content(listMaxHeight)
                    }
                }
            }
        }
    }
}

/** 广播剧、小说、漫画的浏览/播放/阅读目录。 */
@MiaoWuUiStandard
@Composable
fun DirectoryBottomSheet(
    visible: Boolean,
    title: String = "目录",
    items: List<String>,
    currentIndex: Int = -1,
    itemPrefix: String = "第 ",
    itemSuffix: String = " 章",
    currentText: String = "当前",
    downloadedIndexes: Set<Int> = emptySet(),
    downloadingIndexes: Set<Int> = emptySet(),
    emptyText: String = "暂无目录",
    showOrderToggle: Boolean = true,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    var reversed by remember(items) { mutableStateOf(false) }
    val displayItems = remember(items, reversed) {
        items.mapIndexed { index, value -> index to value }.let { if (reversed) it.asReversed() else it }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(visible, items.size, currentIndex) {
        if (visible && items.isNotEmpty()) listState.scrollToItem((currentIndex.coerceIn(0, items.lastIndex) - 2).coerceAtLeast(0))
    }

    AppDirectorySheet(
        visible = visible,
        title = title,
        onDismiss = onDismiss,
        headerActions = {
            if (showOrderToggle && items.size > 1) {
                Row(
                    modifier = Modifier.heightIn(min = 40.dp).appSilentClickable {
                        reversed = !reversed
                        scope.launch { listState.scrollToItem(0) }
                    }.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(if (reversed) MiaoWuIcons.ArrowUpward else MiaoWuIcons.ArrowDownward, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (reversed) "倒序" else "正序", maxLines = 1)
                }
                Spacer(Modifier.width(4.dp))
            }
        }
    ) { _ ->
        if (items.isEmpty()) {
            AppDirectoryEmptyState(emptyText = emptyText, modifier = Modifier.fillMaxWidth().height(180.dp))
        } else {
            LazyColumn(
                state = listState,
                // The sheet uses a loose max-height constraint so weight alone cannot
                // reserve the header's space. Cap the list itself to the sheet limit
                // minus the header; otherwise Surface clips that extra header-height
                // and LazyColumn considers the clipped final row already visible.
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(start = 12.dp, top = 6.dp, end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(displayItems) { _, (index, rawTitle) ->
                    val selected = index == currentIndex
                    val statusText = when {
                        index in downloadingIndexes -> "下载中"
                        index in downloadedIndexes -> "已下载"
                        selected -> currentText
                        else -> null
                    }
                    AppDirectoryRow(
                        indexText = "${index + 1}",
                        title = rawTitle.ifBlank { "$itemPrefix${index + 1}$itemSuffix" },
                        selected = selected,
                        onClick = { onSelect(index) },
                        trailingContent = statusText?.let { status ->
                            { Spacer(Modifier.width(8.dp)); Text(status, style = MaterialTheme.typography.labelSmall, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppDirectoryEmptyState(
    emptyText: String,
    modifier: Modifier = Modifier
) {
    val illustrationRes = R.drawable.xiaomiao_directory_empty

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            XiaomiaoIllustration(illustrationRes)
            Spacer(Modifier.height(6.dp))
            Text(
                text = emptyText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** 广播剧、小说、漫画共用的批量下载目录。 */
@MiaoWuUiStandard
@Composable
fun DownloadSelectionBottomSheet(
    visible: Boolean,
    title: String,
    items: List<String>,
    itemSuffix: String,
    downloadedIndexes: Set<Int> = emptySet(),
    downloadingIndexes: Set<Int> = emptySet(),
    emptyText: String = "暂无可下载章节",
    onDismiss: () -> Unit,
    onConfirm: (List<Int>) -> Unit
) {
    val unavailableIndexes = remember(downloadedIndexes, downloadingIndexes) { downloadedIndexes + downloadingIndexes }
    var selectedIndexes by remember(items.size, unavailableIndexes) { mutableStateOf(emptySet<Int>()) }
    val selectableIndexes = remember(items.size, unavailableIndexes) { items.indices.filterNot { it in unavailableIndexes }.toSet() }

    AppDirectorySheet(visible = visible, title = title, onDismiss = onDismiss) { _ ->
        if (items.isEmpty()) {
            AppDirectoryEmptyState(emptyText = emptyText, modifier = Modifier.fillMaxWidth().height(180.dp))
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppTextButton(text = "全选", onClick = { selectedIndexes = selectableIndexes })
                AppTextButton(text = "清空", onClick = { selectedIndexes = emptySet() })
                Spacer(Modifier.weight(1f))
                Text("已选 ${selectedIndexes.size} / ${items.size} $itemSuffix", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(start = 12.dp, top = 6.dp, end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(items) { index, rawTitle ->
                    val selected = index in selectedIndexes
                    val selectable = index in selectableIndexes
                    val status = when {
                        index in downloadingIndexes -> "下载中"
                        index in downloadedIndexes -> "已下载"
                        selected -> "已选择"
                        else -> null
                    }
                    AppDirectoryRow(
                        indexText = "${index + 1}",
                        title = rawTitle.ifBlank { "第 ${index + 1}$itemSuffix" },
                        selected = selected,
                        onClick = { if (selectable) selectedIndexes = if (selected) selectedIndexes - index else selectedIndexes + index },
                        leadingContent = {
                            if (selectable) {
                                AppCircularCheckbox(checked = selected, onCheckedChange = { checked -> selectedIndexes = if (checked) selectedIndexes + index else selectedIndexes - index })
                                Spacer(Modifier.width(8.dp))
                            } else Spacer(Modifier.width(29.dp))
                        },
                        trailingContent = status?.let { value ->
                            { Spacer(Modifier.width(8.dp)); Text(value, style = MaterialTheme.typography.labelSmall, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    )
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppTextButton(modifier = Modifier.weight(1f), text = "取消", onClick = onDismiss)
            Spacer(Modifier.width(12.dp))
            AppPrimaryButton(
                modifier = Modifier.weight(1f),
                enabled = selectedIndexes.isNotEmpty(),
                text = "下载已选 ${selectedIndexes.size} $itemSuffix",
                onClick = { val result = selectedIndexes.sorted(); onDismiss(); onConfirm(result) }
            )
        }
    }
}
