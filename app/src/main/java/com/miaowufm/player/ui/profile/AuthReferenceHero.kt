package com.miaowufm.player.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import com.miaowufm.player.ui.common.AppAuthBackButton

private fun authMixColor(from: Color, to: Color, ratio: Float): Color {
    val t = ratio.coerceIn(0f, 1f)
    return Color(
        red = from.red + (to.red - from.red) * t,
        green = from.green + (to.green - from.green) * t,
        blue = from.blue + (to.blue - from.blue) * t,
        alpha = from.alpha + (to.alpha - from.alpha) * t
    )
}

/**
 * 参考图顶部视觉区。
 * 视觉结构固定，但颜色全部由当前应用主题派生，不再绑定紫色。
 */
@Composable
internal fun AuthReferenceHero(
    isRegister: Boolean,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visuals = LocalMiaoWuBrandVisuals.current
    val isDark = visuals.isDark
    val seed = visuals.seed
    val accent = visuals.accent

    val heroColors = if (isDark) {
        listOf(
            visuals.gradientStart,
            authMixColor(visuals.gradientStart, visuals.gradientEnd, 0.48f),
            visuals.gradientEnd
        )
    } else {
        listOf(
            authMixColor(seed, Color.White, 0.76f),
            authMixColor(seed, Color.White, 0.52f),
            authMixColor(visuals.gradientEnd, Color.White, 0.18f)
        )
    }

    val lightThemeNeedsLightText = !isDark && seed.luminance() < 0.08f
    val titleColor = when {
        isDark -> MaterialTheme.colorScheme.onBackground
        lightThemeNeedsLightText -> Color.White
        else -> MaterialTheme.colorScheme.onBackground
    }
    val subtitleColor = titleColor.copy(alpha = if (isDark) 0.72f else 0.62f)
    val frontWaveColor = MaterialTheme.colorScheme.background
    val rearWaveColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f)
    } else {
        Color.White.copy(alpha = 0.72f)
    }
    val mountainColor = (if (isDark) accent else seed).copy(alpha = if (isDark) 0.18f else 0.14f)
    val decorBase = if (!isDark && seed.luminance() > 0.32f) {
        MaterialTheme.colorScheme.onBackground
    } else {
        Color.White
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(294.dp)
            .background(
                Brush.linearGradient(
                    colors = heroColors,
                    start = Offset.Zero,
                    end = Offset.Infinite
                )
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val line = decorBase.copy(alpha = if (isDark) 0.18f else 0.26f)

            drawArc(
                color = line,
                startAngle = 205f,
                sweepAngle = 148f,
                useCenter = false,
                topLeft = Offset(-w * 0.14f, -h * 0.17f),
                size = Size(w * 1.28f, h * 0.80f),
                style = Stroke(width = 1.15.dp.toPx())
            )
            drawArc(
                color = decorBase.copy(alpha = if (isDark) 0.10f else 0.14f),
                startAngle = 211f,
                sweepAngle = 133f,
                useCenter = false,
                topLeft = Offset(-w * 0.18f, h * 0.02f),
                size = Size(w * 1.12f, h * 0.52f),
                style = Stroke(width = 0.9.dp.toPx())
            )

            drawCircle(
                decorBase.copy(alpha = if (isDark) 0.05f else 0.08f),
                radius = w * 0.19f,
                center = Offset(w * 0.89f, h * 0.57f)
            )

            fun sparkle(cx: Float, cy: Float, radius: Float, alpha: Float) {
                val path = Path().apply {
                    moveTo(cx, cy - radius)
                    lineTo(cx + radius * 0.28f, cy - radius * 0.28f)
                    lineTo(cx + radius, cy)
                    lineTo(cx + radius * 0.28f, cy + radius * 0.28f)
                    lineTo(cx, cy + radius)
                    lineTo(cx - radius * 0.28f, cy + radius * 0.28f)
                    lineTo(cx - radius, cy)
                    lineTo(cx - radius * 0.28f, cy - radius * 0.28f)
                    close()
                }
                drawPath(path, decorBase.copy(alpha = alpha))
            }

            sparkle(w * 0.55f, h * 0.29f, 5.dp.toPx(), if (isDark) 0.62f else 0.72f)
            sparkle(w * 0.60f, h * 0.18f, 2.dp.toPx(), if (isDark) 0.56f else 0.64f)
            sparkle(w * 0.64f, h * 0.40f, 2.dp.toPx(), if (isDark) 0.52f else 0.60f)
            drawCircle(
                decorBase.copy(alpha = if (isDark) 0.66f else 0.72f),
                radius = 1.6.dp.toPx(),
                center = Offset(w * 0.77f, h * 0.14f)
            )

            drawLine(
                color = decorBase.copy(alpha = if (isDark) 0.22f else 0.28f),
                start = Offset(w * 0.84f, h * 0.14f),
                end = Offset(w * 0.79f, h * 0.22f),
                strokeWidth = 1.2.dp.toPx()
            )
            drawCircle(
                decorBase.copy(alpha = if (isDark) 0.84f else 0.78f),
                radius = 2.6.dp.toPx(),
                center = Offset(w * 0.79f, h * 0.22f)
            )

            val mountains = Path().apply {
                moveTo(0f, h * 0.65f)
                cubicTo(w * 0.12f, h * 0.54f, w * 0.17f, h * 0.76f, w * 0.28f, h * 0.66f)
                cubicTo(w * 0.38f, h * 0.57f, w * 0.44f, h * 0.72f, w * 0.52f, h * 0.67f)
                lineTo(w * 0.52f, h)
                lineTo(0f, h)
                close()
            }
            drawPath(mountains, mountainColor)

            val rearWave = Path().apply {
                moveTo(0f, h * 0.69f)
                cubicTo(w * 0.18f, h * 0.77f, w * 0.38f, h * 0.77f, w * 0.54f, h * 0.80f)
                cubicTo(w * 0.73f, h * 0.84f, w * 0.86f, h * 0.76f, w, h * 0.70f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(rearWave, rearWaveColor)

            val frontWave = Path().apply {
                moveTo(0f, h * 0.83f)
                cubicTo(w * 0.20f, h * 0.77f, w * 0.40f, h * 0.80f, w * 0.57f, h * 0.82f)
                cubicTo(w * 0.76f, h * 0.85f, w * 0.88f, h * 0.80f, w, h * 0.76f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(frontWave, frontWaveColor)
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 29.dp, top = 121.dp)
        ) {
            androidx.compose.material3.Text(
                text = if (isRegister) "创建账号" else "登录喵呜FM",
                fontSize = 31.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Black,
                color = titleColor
            )
            androidx.compose.material3.Text(
                text = if (isRegister) "注册后，收藏喜欢的内容与记录" else "登录后可以同步你的收藏、歌单和播放历史",
                modifier = Modifier.padding(top = 10.dp),
                fontSize = 14.sp,
                color = subtitleColor,
                fontWeight = FontWeight.Normal
            )
        }

        if (isRegister) {
            AppAuthBackButton(
                onClick = onBackToLogin,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 12.dp, top = 6.dp)
            )
        }
    }
}
