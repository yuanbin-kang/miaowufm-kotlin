package com.miaowufm.player.ui.common

import android.os.Build
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.request.ImageRequest
import coil.compose.AsyncImage
import com.miaowufm.player.R
import com.miaowufm.player.ui.LocalMiaoWuAmbientMotionEnabled
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import com.miaowufm.player.ui.GlobalLoadingOverlayState
import com.miaowufm.player.ui.LocalGlobalLoadingOverlay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/** 饭角加载控件：原始动图、浅灰方卡和居中文案的唯一生产实现。 */
@MiaoWuUiStandard
@Composable
fun FanjiaoLoadingCard(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    label: String = "加载中"
) {
    val isDark = LocalMiaoWuBrandVisuals.current.isDark
    // 视觉尺寸使用固定 dp，不再把 GIF 原始像素换算成 dp；这样 mdpi/xhdpi/xxhdpi/xxxhdpi
    // 的卡片占比一致，不会因设备密度不同出现动画忽大忽小。
    val gifWidth = if (compact) 22.dp else 38.dp
    val gifHeight = gifWidth * 1.6f
    val cardSize = if (compact) 48.dp else 88.dp
    val cardColor = if (isDark) Color(0xFF303036) else Color(0xFFF4F4F7)
    val loadingTextColor = if (isDark) Color(0xFFD8D7DD) else Color(0xFF57565B)
    val loadingImage = ImageRequest.Builder(LocalContext.current)
        .data(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                R.drawable.fanjiao_loading_chick_smooth
            } else {
                // Android 8/8.1 的 Movie 解码器不支持动画 WebP，保留授权源 GIF 兼容。
                R.drawable.fanjiao_loading_chick
            }
        )
        // 动图为 100×160；固定按原像素解码，避免跟随布局尺寸发生非整数二次采样。
        .size(100, 160)
        .allowHardware(false)
        .build()
    Surface(
        modifier = modifier.size(cardSize),
        shape = RoundedCornerShape(if (compact) 9.dp else 11.dp),
        color = cardColor,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AsyncImage(
                model = loadingImage,
                contentDescription = null,
                modifier = Modifier
                    .width(gifWidth)
                    .height(gifHeight),
                alignment = Alignment.Center,
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High
            )
            if (!compact) {
                Text(
                    text = label.ifBlank { "加载中" },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Normal
                    ),
                    color = loadingTextColor
                )
            }
        }
    }
}

/**
 * 项目唯一的标准加载组件。
 *
 * 规范：所有“纯加载态”统一使用首页同款浅灰/深灰卡片 + 饭角 GIF + “加载中”文案，
 * 默认在调用区域正中央显示。骨架屏不属于本组件，现有骨架屏必须保持原样。
 * 后续新增页面加载态禁止自行声明转圈、单独 GIF、不同卡片尺寸或不同居中参数。
 */
@MiaoWuUiStandard
@Composable
fun AppStandardLoading(
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    compact: Boolean = false,
    label: String = "加载中"
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        FanjiaoLoadingCard(
            modifier = Modifier.alpha(alpha.coerceIn(0f, 1f)),
            compact = compact,
            label = label
        )
    }
}

/**
 * 页面调用方只登记加载状态，真正的加载窗口由 Activity 根层统一绘制。
 * 这样搜索、支付弹窗、下拉刷新等场景全部共享同一个物理屏幕坐标系。
 */
@MiaoWuUiStandard
@Composable
fun FanjiaoLoadingOverlay(alpha: Float = 1f) {
    val globalState = LocalGlobalLoadingOverlay.current
    if (globalState != null) {
        val token = remember { Any() }
        SideEffect { globalState.update(token, alpha) }
        DisposableEffect(globalState, token) {
            onDispose { globalState.remove(token) }
        }
    } else if (alpha > 0f) {
        // 仅用于 Preview/独立组合兜底；生产 Activity 始终提供全局 Host。
        FanjiaoLoadingWindow(alpha = alpha)
    }
}

/** Activity 根层唯一的加载窗口 Host。 */
@MiaoWuUiStandard
@Composable
fun FanjiaoGlobalLoadingHost(state: GlobalLoadingOverlayState) {
    if (!state.isVisible) return
    FanjiaoLoadingWindow(alpha = state.alpha)
}

@Composable
private fun FanjiaoLoadingWindow(alpha: Float) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.apply {
                WindowCompat.setDecorFitsSystemWindows(this, false)
                setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                setDimAmount(0f)
                clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                addFlags(
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                )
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
        AppStandardLoading(
            modifier = Modifier.fillMaxSize(),
            alpha = alpha
        )
    }
}

@MiaoWuUiStandard
@Composable
fun MiaoWuAudioPulse(
    playing: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 4
) {
    val visuals = LocalMiaoWuBrandVisuals.current
    val shouldAnimate = playing && LocalMiaoWuAmbientMotionEnabled.current
    val barBrush = androidx.compose.runtime.remember(visuals.seed, visuals.accent) {
        Brush.verticalGradient(listOf(visuals.seed, visuals.accent))
    }
    val transition = rememberInfiniteTransition(label = "audioPulse")
    val phaseState = if (shouldAnimate) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 2f * kotlin.math.PI.toFloat(),
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
            label = "audioPulsePhase"
        )
    } else null
    Canvas(modifier) {
        val count = barCount.coerceIn(3, 7)
        val gap = size.width * 0.08f
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
        repeat(count) { index ->
            val phase = phaseState?.value ?: 0f
            val normalized = if (playing) {
                (0.5f + 0.5f * kotlin.math.sin(phase + index * 0.92f)).coerceIn(0f, 1f)
            } else {
                0.24f + index * 0.06f
            }
            val height = size.height * (0.28f + normalized * 0.66f)
            val left = index * (barWidth + gap)
            drawRoundRect(
                brush = barBrush,
                topLeft = Offset(left, (size.height - height) / 2f),
                size = Size(barWidth, height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f)
            )
        }
    }
}
