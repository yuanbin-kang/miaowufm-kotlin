package com.miaowufm.player.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import com.miaowufm.player.ui.MiaoWuThemeColorOption
import com.miaowufm.player.ui.MiaoWuThemeColorOptions
import com.miaowufm.player.ui.appDialogContainerColor
import com.miaowufm.player.ui.miaoWuThemeSwatchColor

private const val THEME_COLOR_TILE_COLUMNS = 4

/**
 * 品牌主题选择器。
 *
 * 只提供经过深浅主题、插图和商业化页面完整校准的主题预设，
 * 避免自由取色导致状态色、会员视觉和内容层级失真。
 */
@MiaoWuUiStandard
@Composable
fun MiaoWuThemeColorDialog(
    initialColor: Color,
    onDismissRequest: () -> Unit,
    onConfirm: (Color) -> Unit
) {
    val initial = remember(initialColor) {
        MiaoWuThemeColorOptions.minByOrNull { option ->
            val dr = option.light.red - initialColor.red
            val dg = option.light.green - initialColor.green
            val db = option.light.blue - initialColor.blue
            dr * dr + dg * dg + db * db
        } ?: MiaoWuThemeColorOptions.first()
    }
    var selectedId by remember(initial.id) { mutableStateOf(initial.id) }
    val selected = MiaoWuThemeColorOptions.firstOrNull { it.id == selectedId } ?: initial

    AppAlertDialog(
        onDismissRequest = onDismissRequest,
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text("选择主题色") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "色块显示的是当前深浅模式下会生效的主色。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MiaoWuThemeColorOptions.chunked(THEME_COLOR_TILE_COLUMNS).forEach { rowOptions ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowOptions.forEach { option ->
                            ThemeColorSwatchTile(
                                option = option,
                                selected = option.id == selectedId,
                                modifier = Modifier.weight(1f),
                                onClick = { selectedId = option.id }
                            )
                        }
                        // 末行不满时补空位，否则剩下的色块会被 weight 拉成不同宽度。
                        repeat(THEME_COLOR_TILE_COLUMNS - rowOptions.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogButtonRow(
                confirmText = "应用主题",
                dismissText = "取消",
                onConfirm = { onConfirm(selected.light) },
                onDismiss = onDismissRequest
            )
        },
        dismissButton = { }
    )
}

/**
 * 单个预设色块。沿用页面主操作按钮那套视觉（16dp 圆角、静默点击、不加阴影），
 * 选中态只加一圈同色外环 + 勾，避免旧版整行描边加色底把弹窗压成八条重块。
 */
@Composable
private fun ThemeColorSwatchTile(
    option: MiaoWuThemeColorOption,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalMiaoWuBrandVisuals.current.isDark
    val swatch = miaoWuThemeSwatchColor(option, isDark)
    val tileShape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .clip(tileShape)
            .appSilentClickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                // 外环只包色块、不包标签：选中项和相邻项留同一圈空隙，色块尺寸保持一致。
                // 中性主题在夜间派生出的主色偏暗灰，纯透明描边会让那一格跟背景糊在一起。
                .border(
                    width = 2.dp,
                    color = if (selected) swatch.copy(alpha = 0.55f) else scheme.outlineVariant,
                    shape = tileShape
                )
                .padding(3.dp)
                .clip(tileShape)
                .background(swatch),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(scheme.surface)
                        .border(1.dp, swatch.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "✓",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = swatch
                    )
                }
            }
        }
        Text(
            text = option.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
