package com.miaowufm.player.ui.common

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage

/** 待发送评论图片：缩略图右上角独立叉号用于取消选择。 */
@Composable
fun MiaoWuPendingCommentImageStrip(
    imageUris: List<Uri>,
    onRemoveImage: (Uri) -> Unit,
    imageSize: Dp = 56.dp
) {
    if (imageUris.isEmpty()) return

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        imageUris.take(4).forEach { uri ->
            Box(modifier = Modifier.size(imageSize)) {
                AsyncImage(
                    model = uri,
                    contentDescription = "待发送评论图片",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(19.dp)
                        .appSilentClickable { onRemoveImage(uri) },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            iconRes = MiaoWuIcons.Close,
                            contentDescription = "取消选择图片",
                            modifier = Modifier.size(12.dp),
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

/** 评论图片统一展示：点击缩略图后全屏查看大图。 */
@Composable
fun MiaoWuCommentImageStrip(
    imageUrls: List<String>,
    imageSize: Dp = 96.dp
) {
    val urls = imageUrls.filter { it.isNotBlank() }.distinct().take(4)
    if (urls.isEmpty()) return

    var previewUrl by remember(urls) { mutableStateOf<String?>(null) }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        urls.forEach { url ->
            AsyncImage(
                model = url,
                contentDescription = "评论图片",
                modifier = Modifier
                    .size(imageSize)
                    .clip(RoundedCornerShape(10.dp))
                    .appSilentClickable { previewUrl = url },
                contentScale = ContentScale.Crop
            )
        }
    }

    previewUrl?.let { url ->
        Dialog(
            onDismissRequest = { previewUrl = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.96f))
                    .appSilentClickable { previewUrl = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = "查看评论图片",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}
