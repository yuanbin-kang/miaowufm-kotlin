package com.miaowufm.player.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import com.miaowufm.player.ui.LocalMiaoWuThemeColorId

private val AuthActionMuted = Color(0xFF858590)
private val AuthActionBorder = Color(0xFFE8E7EE)

/**
 * 认证主按钮沿用最初确认的三段同色系渐变结构。
 * 紫罗兰主题精确恢复原始色值；其他主题使用对应的三段同色系预设，
 * 不再通过向主题色混入黑色或白色来生成按钮渐变。
 */
@MiaoWuUiStandard
@Composable
fun AppAuthReferencePrimaryButton(
    text: String,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalMiaoWuBrandVisuals.current.isDark
    val themeColorId = LocalMiaoWuThemeColorId.current
    val active = enabled && !loading
    val colors = authButtonGradientColors(themeColorId = themeColorId, isDark = isDark)
    val gradient = Brush.horizontalGradient(
        if (enabled) colors else colors.map { it.copy(alpha = 0.42f) }
    )

    Box(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(gradient)
            .then(if (active) Modifier.appSilentClickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (loading) "处理中…" else text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = if (enabled) 1f else 0.72f)
        )
    }
}

private fun authButtonGradientColors(themeColorId: String, isDark: Boolean): List<Color> {
    return when (themeColorId) {
        "classic_red" -> if (isDark) {
            listOf(Color(0xFFB9363A), Color(0xFFFF6B72), Color(0xFFD94F58))
        } else {
            listOf(Color(0xFFFF7B80), Color(0xFFE53935), Color(0xFFF45D62))
        }

        "sakura_pink" -> if (isDark) {
            listOf(Color(0xFFB72A50), Color(0xFFFF5B8C), Color(0xFFD94C78))
        } else {
            listOf(Color(0xFFFF7A9C), Color(0xFFE42C63), Color(0xFFF45C86))
        }

        "violet" -> if (isDark) {
            // 原始深色模式渐变：精确恢复。
            listOf(Color(0xFF7152CC), Color(0xFF9C7AEB), Color(0xFF8665D5))
        } else {
            // 原始浅色模式渐变：精确恢复。
            listOf(Color(0xFFA988FF), Color(0xFF8B61FF), Color(0xFFA982F6))
        }

        "sea_salt_blue" -> if (isDark) {
            listOf(Color(0xFF376FAE), Color(0xFF70B4FF), Color(0xFF4F92D6))
        } else {
            listOf(Color(0xFF79BAFF), Color(0xFF3F8EE8), Color(0xFF69A9F2))
        }

        "mint_green" -> if (isDark) {
            listOf(Color(0xFF38773C), Color(0xFF71C874), Color(0xFF55A75A))
        } else {
            listOf(Color(0xFF78C77A), Color(0xFF3F9142), Color(0xFF68B36B))
        }

        "warm_orange" -> if (isDark) {
            listOf(Color(0xFFB85C14), Color(0xFFFFA14D), Color(0xFFD98138))
        } else {
            listOf(Color(0xFFFFB06B), Color(0xFFF07A16), Color(0xFFFF9840))
        }

        "moon_white" -> if (isDark) {
            listOf(Color(0xFFD9D9DE), Color(0xFFF2F2F5), Color(0xFFE2E2E7))
        } else {
            listOf(Color(0xFFD0D0D7), Color(0xFFA4A4AE), Color(0xFFC0C0C8))
        }

        "obsidian_black" -> if (isDark) {
            listOf(Color(0xFFA8A8AE), Color(0xFFE8E8ED), Color(0xFFC8C8CE))
        } else {
            listOf(Color(0xFF55555C), Color(0xFF242429), Color(0xFF3E3E45))
        }

        else -> if (isDark) {
            listOf(Color(0xFFB9363A), Color(0xFFFF6B72), Color(0xFFD94F58))
        } else {
            listOf(Color(0xFFFF7B80), Color(0xFFE53935), Color(0xFFF45D62))
        }
    }
}

/** 认证页输入区域附近的低权重文字动作，例如“找回密码”。 */
@MiaoWuUiStandard
@Composable
fun AppAuthInlineAction(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visuals = LocalMiaoWuBrandVisuals.current
    val accent = if (visuals.isDark) visuals.accent else MaterialTheme.colorScheme.primary
    Text(
        text = text,
        modifier = modifier.appSilentClickable(enabled = enabled, onClick = onClick),
        style = MaterialTheme.typography.bodySmall,
        fontSize = 13.sp,
        color = accent.copy(alpha = if (enabled) 0.92f else 0.42f),
        fontWeight = FontWeight.Medium
    )
}

/** 参考图“其他方式”圆形入口。 */
@MiaoWuUiStandard
@Composable
fun AppAuthReferenceQuickMethod(
    text: String,
    @DrawableRes iconRes: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalMiaoWuBrandVisuals.current.isDark
    val alpha = if (enabled) 1f else 0.42f
    val container = if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White
    val border = if (isDark) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f) else AuthActionBorder
    val iconColor = if (isDark) MaterialTheme.colorScheme.onSurface else Color(0xFF303039)
    val labelColor = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else AuthActionMuted

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            modifier = Modifier.size(50.dp).then(if (enabled) Modifier.appSilentClickable(onClick = onClick) else Modifier),
            shape = CircleShape,
            color = container.copy(alpha = if (enabled) 1f else 0.72f),
            border = BorderStroke(1.dp, border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    iconRes = iconRes,
                    contentDescription = text,
                    modifier = Modifier.size(22.dp),
                    tint = iconColor.copy(alpha = alpha)
                )
            }
        }
        Text(
            text = text,
            modifier = Modifier.height(31.dp),
            style = MaterialTheme.typography.bodySmall,
            fontSize = 13.sp,
            color = labelColor.copy(alpha = alpha),
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
