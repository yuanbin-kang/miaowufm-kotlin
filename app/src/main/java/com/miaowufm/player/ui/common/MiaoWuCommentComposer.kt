package com.miaowufm.player.ui.common

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 评论区统一输入栏。
 * 当前只保留“文字 + 图片”的一体式胶囊布局；有可发送内容时追加发送图标。
 */
@Composable
fun MiaoWuCommentComposer(
    value: String,
    onValueChange: (String) -> Unit,
    onPickImage: () -> Unit,
    onPickEmote: ((Uri) -> Unit)? = null,
    onSubmit: () -> Unit,
    canSubmit: Boolean,
    modifier: Modifier = Modifier,
    placeholder: String = "有什么想法，展开说说",
    focusRequester: FocusRequester? = null
) {
    val iconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f)
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    var showCatgirlEmotes by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(28.dp),
        color = appInputContainerColor(compact = true),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 17.dp, end = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .weight(1f)
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .padding(end = 4.dp),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 17.sp,
                    lineHeight = 22.sp
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (canSubmit) onSubmit() }),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (value.isBlank()) {
                            Text(
                                text = placeholder,
                                color = placeholderColor,
                                fontSize = 17.sp,
                                lineHeight = 22.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            )

            if (onPickEmote != null) {
                CommentComposerIconButton(
                    icon = MiaoWuIcons.Emoji,
                    contentDescription = "选择猫娘表情",
                    tint = iconColor,
                    onClick = { showCatgirlEmotes = true }
                )
            }
            CommentComposerIconButton(
                icon = MiaoWuIcons.Image,
                contentDescription = "选择评论图片",
                tint = iconColor,
                onClick = onPickImage
            )
            if (canSubmit) {
                CommentComposerIconButton(
                    icon = MiaoWuIcons.Send,
                    contentDescription = "发送评论",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onSubmit
                )
            }
        }
    }

    if (showCatgirlEmotes && onPickEmote != null) {
        CatgirlEmotePickerDialog(
            onDismiss = { showCatgirlEmotes = false },
            onSelect = { uri ->
                showCatgirlEmotes = false
                onPickEmote(uri)
            }
        )
    }
}

@Composable
private fun CommentComposerIconButton(
    icon: Int,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .appSilentClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            iconRes = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(25.dp),
            tint = tint
        )
    }
}
