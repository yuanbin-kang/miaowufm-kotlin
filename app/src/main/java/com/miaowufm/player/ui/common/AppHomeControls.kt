package com.miaowufm.player.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 后台可配置栏目中的轮播/焦点分页指示器；固定主页 Banner 不使用。 */
@MiaoWuUiStandard
@Composable
fun AppHomePagerIndicator(
    total: Int,
    current: Int,
    modifier: Modifier = Modifier,
    lightContent: Boolean = true
) {
    if (total <= 1) return
    val safeTotal = total.coerceAtLeast(1)
    val safeCurrent = current.coerceIn(0, safeTotal - 1)
    val visibleCount = safeTotal.coerceAtMost(7)
    val start = if (safeTotal <= visibleCount) 0 else {
        (safeCurrent - visibleCount / 2).coerceIn(0, safeTotal - visibleCount)
    }
    val activeColor = if (lightContent) Color.White else MaterialTheme.colorScheme.primary
    val inactiveColor = if (lightContent) Color.White.copy(alpha = 0.45f)
    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f)
    val containerColor = if (lightContent) MaterialTheme.colorScheme.scrim.copy(alpha = 0.18f)
    else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.68f)

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(visibleCount) { offset ->
                val actualIndex = start + offset
                val active = actualIndex == safeCurrent
                Box(
                    modifier = Modifier
                        .width(if (active) 17.dp else 5.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(if (active) activeColor else inactiveColor)
                )
            }
        }
    }
}

/** 后台可配置栏目标题；固定主页板块不使用此控件。 */
@MiaoWuUiStandard
@Composable
fun AppHomeSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onSeeAll: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(Modifier.width(9.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontSize = 18.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (onSeeAll != null) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .appSilentClickable(onClick = onSeeAll)
                    .padding(start = 12.dp, end = 3.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "更多",
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    iconRes = MiaoWuIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f)
                )
            }
        }
    }
}

/** 后台栏目封面状态角标，保持轻量中性语义，不抢封面主体。 */
@MiaoWuUiStandard
@Composable
fun AppHomeStateBadge(
    text: String,
    modifier: Modifier = Modifier
) {
    if (text.isBlank()) return
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f))
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
