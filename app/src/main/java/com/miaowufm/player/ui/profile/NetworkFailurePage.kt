package com.miaowufm.player.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppSingleLineActionButton
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuScreenBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NetworkFailurePage(
    reason: String,
    onRetry: () -> Unit,
    onNetworkDiagnostics: () -> Unit,
    onEnvironmentDiagnostics: () -> Unit,
    onDownloads: () -> Unit,
    onExit: () -> Unit
) {
    BackHandler(onBack = onExit)
    val scope = rememberCoroutineScope()
    var retrying by remember { mutableStateOf(false) }
    MiaoWuScreenBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "网络加载失败",
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 25.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "暂时无法连接内容服务，请检查后重新加载",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(18.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
                        ),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                iconRes = MiaoWuIcons.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "失败原因",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = reason.ifBlank { "当前网络不可用或服务端暂时无法访问" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 19.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NetworkCheckRow(MiaoWuIcons.Cloud, "确认设备已连接可用网络")
                        NetworkCheckRow(MiaoWuIcons.Security, "关闭可能影响请求的 VPN、代理或抓包工具")
                        NetworkCheckRow(MiaoWuIcons.Device, "仍无法加载时，可运行网络诊断或环境检测")
                    }

                    Spacer(Modifier.height(20.dp))
                    AppPrimaryButton(
                        text = if (retrying) "正在重新加载..." else "重新加载",
                        icon = MiaoWuIcons.Refresh,
                        loading = retrying,
                        onClick = {
                            if (retrying) return@AppPrimaryButton
                            retrying = true
                            scope.launch {
                                val startedAt = android.os.SystemClock.elapsedRealtime()
                                onRetry()
                                val elapsed = android.os.SystemClock.elapsedRealtime() - startedAt
                                delay((520L - elapsed).coerceAtLeast(0L))
                                retrying = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppSingleLineActionButton(
                            text = "网络诊断",
                            icon = MiaoWuIcons.Cloud,
                            onClick = onNetworkDiagnostics,
                            modifier = Modifier.weight(1f)
                        )
                        AppSingleLineActionButton(
                            text = "环境检测",
                            icon = MiaoWuIcons.Security,
                            onClick = onEnvironmentDiagnostics,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppSingleLineActionButton(
                            text = "下载页",
                            icon = MiaoWuIcons.Download,
                            onClick = onDownloads,
                            modifier = Modifier.weight(1f)
                        )
                        AppSingleLineActionButton(
                            text = "退出",
                            icon = MiaoWuIcons.Close,
                            onClick = onExit,
                            modifier = Modifier.weight(1f),
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkCheckRow(icon: Int, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Surface(
            modifier = Modifier.size(30.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    iconRes = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
