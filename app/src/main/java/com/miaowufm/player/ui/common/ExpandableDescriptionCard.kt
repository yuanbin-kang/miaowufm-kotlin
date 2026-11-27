package com.miaowufm.player.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Surface
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun ExpandableDescriptionCard(
    text: String?,
    modifier: Modifier = Modifier,
    title: String = "简介",
    collapsedMaxLines: Int = 4,
    collapsedHeight: Dp? = 92.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    emptyText: String = "暂无简介"
) {
    val content = text?.trim().orEmpty().ifBlank { emptyText }
    var expanded by remember(content) { mutableStateOf(false) }
    var hasOverflow by remember(content) { mutableStateOf(false) }
    val showToggle = hasOverflow || content.length > 90

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = content,
                modifier = if (expanded || collapsedHeight == null) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier.fillMaxWidth().height(collapsedHeight)
                },
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = MaterialTheme.typography.bodyMedium.lineHeight,
                color = textColor,
                maxLines = if (expanded) Int.MAX_VALUE else collapsedMaxLines,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    if (!expanded) hasOverflow = result.hasVisualOverflow
                }
            )
            if (showToggle) {
                AppPlainIconButton(
                    icon = if (expanded) MiaoWuIcons.ArrowUpward else MiaoWuIcons.ArrowDownward,
                    contentDescription = if (expanded) "收起简介" else "展开简介",
                    onClick = { expanded = !expanded },
                    modifier = Modifier.align(Alignment.End),
                    iconSize = 18.dp,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
