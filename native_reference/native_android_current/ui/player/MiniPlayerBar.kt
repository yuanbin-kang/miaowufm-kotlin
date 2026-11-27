package com.miaowufm.player.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miaowufm.player.player.AudioPlayerManager
import com.miaowufm.player.player.PlayerState
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.MiaoWuAudioPulse
import com.miaowufm.player.ui.common.AppMediaCover
import com.miaowufm.player.ui.common.AppPlaybackProgressBar
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuMotion
import com.miaowufm.player.ui.common.appSilentClickable

/**
 * 全局唯一迷你播放栏。
 *
 * 业务页面不得再创建第二套播放栏；封面、信息、播放反馈和进度都由这里统一维护。
 */
@Composable
fun MiniPlayerBar(
    playerManager: AudioPlayerManager,
    playerState: PlayerState,
    onExpand: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val safeDuration = playerState.duration.coerceAtLeast(1L)
    val safePosition = playerState.currentPosition.coerceIn(0L, safeDuration)
    val progress = if (playerState.duration > 0) {
        (safePosition.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 220, easing = LinearEasing),
        label = "mini-player-ring-progress"
    )

    AnimatedVisibility(
        visible = playerState.currentUrl != null,
        enter = slideInVertically(
            animationSpec = tween(250, easing = MiaoWuMotion.EmphasizedDecelerate),
            initialOffsetY = { it }
        ),
        exit = slideOutVertically(
            animationSpec = tween(250, easing = MiaoWuMotion.EmphasizedAccelerate),
            targetOffsetY = { it }
        )
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .appSilentClickable(onClick = onExpand),
            shape = RoundedCornerShape(25.dp),
            color = Color(0xE06A6D73),
            border = null,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 2.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.28f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke)
                        )
                        if (animatedProgress > 0f) {
                            drawArc(
                                color = primaryColor,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                style = Stroke(width = stroke)
                            )
                        }
                    }
                        AppMediaCover(
                            model = playerState.currentCoverUrl,
                            contentDescription = playerState.currentTitle,
                            modifier = Modifier.size(38.dp),
                            shape = CircleShape,
                            contentScale = ContentScale.Crop,
                            iconRes = MiaoWuIcons.MusicNote,
                            iconTint = Color.White,
                            backgroundColor = Color(0xFF8B8E94)
                        )
                }

                Spacer(Modifier.width(9.dp))

                Text(
                    text = playerState.currentTitle.ifBlank { "正在播放" },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.width(6.dp))

                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape)
                        .appSilentClickable(onClick = { playerManager.togglePlayPause() }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (playerState.isPlaying) MiaoWuIcons.Pause else MiaoWuIcons.Play,
                        contentDescription = if (playerState.isPlaying) "暂停" else "播放",
                        modifier = Modifier.size(22.dp),
                        tint = Color.White
                    )
                }
                Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        MiaoWuIcons.EpisodeList,
                        contentDescription = "播放列表",
                        modifier = Modifier.size(22.dp),
                        tint = Color.White
                    )
                }
            }
        }
    }
}
