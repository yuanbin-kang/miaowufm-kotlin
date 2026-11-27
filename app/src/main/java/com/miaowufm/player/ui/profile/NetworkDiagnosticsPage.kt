package com.miaowufm.player.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.miaowufm.player.R
import com.miaowufm.player.data.api.DiagnosticItem
import com.miaowufm.player.data.api.DiagnosticStatus
import com.miaowufm.player.data.api.NetworkDiagnosticReport
import com.miaowufm.player.data.api.NetworkDiagnostics
import com.miaowufm.player.data.api.RetrofitClient
import com.miaowufm.player.ui.common.AppCard
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppScaffold
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.MiaoWuLoadingIndicator
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NetworkDiagnosticsPage(
    onBack: () -> Unit,
    bottomContentPadding: Dp = 42.dp
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<NetworkDiagnosticReport?>(null) }

    fun runDetect() {
        if (loading) return
        loading = true
        scope.launch {
            val startedAt = android.os.SystemClock.elapsedRealtime()
            report = NetworkDiagnostics.run(context, RetrofitClient.baseUrl)
            val elapsed = android.os.SystemClock.elapsedRealtime() - startedAt
            delay((520L - elapsed).coerceAtLeast(0L))
            loading = false
        }
    }

    LaunchedEffect(Unit) { runDetect() }

    AppScaffold(title = "网络诊断", onBack = onBack) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 14.dp,
                bottom = bottomContentPadding + 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AppCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("当前后端接口", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(RetrofitClient.baseUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (loading) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MiaoWuLoadingIndicator(compact = true, size = 24.dp, modifier = Modifier.padding(vertical = 2.dp))
                                Text("正在检测 VPN、DNS、端口、HTTP 状态和接口可用性……", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            Text(report?.conclusion.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = statusColor(report?.overall ?: DiagnosticStatus.WARNING), fontWeight = FontWeight.SemiBold)
                            AppPrimaryButton(text = "重新检测", onClick = { runDetect() }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            val diagnosticItems = report?.items.orEmpty()
            items(diagnosticItems) { item ->
                DiagnosticItemCard(item)
            }
        }
        }
    }
}

@Composable
internal fun DiagnosticItemCard(item: DiagnosticItem) {
    AppCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    iconRes = when (item.status) {
                        DiagnosticStatus.PASS -> MiaoWuIcons.CheckCircle
                        DiagnosticStatus.WARNING -> R.drawable.ic_webicon_info
                        DiagnosticStatus.FAIL -> R.drawable.ic_webicon_error
                        DiagnosticStatus.RUNNING -> R.drawable.ic_webicon_network
                    },
                    contentDescription = null,
                    tint = statusColor(item.status)
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(item.summary, style = MaterialTheme.typography.bodySmall, color = statusColor(item.status))
                }
            }
            if (item.detail.isNotBlank()) {
                Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (item.solution.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("解决方案", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(item.solution, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun statusColor(status: DiagnosticStatus): androidx.compose.ui.graphics.Color {
    val visuals = LocalMiaoWuBrandVisuals.current
    return when (status) {
        DiagnosticStatus.PASS -> visuals.success
        DiagnosticStatus.WARNING -> visuals.warning
        DiagnosticStatus.FAIL -> MaterialTheme.colorScheme.error
        DiagnosticStatus.RUNNING -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}
