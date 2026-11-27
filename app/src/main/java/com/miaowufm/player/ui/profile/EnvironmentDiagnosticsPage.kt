package com.miaowufm.player.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.miaowufm.player.data.api.DiagnosticStatus
import com.miaowufm.player.data.security.EnvironmentDiagnosticReport
import com.miaowufm.player.data.security.EnvironmentDiagnostics
import com.miaowufm.player.ui.common.AppCard
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppScaffold
import com.miaowufm.player.ui.common.MiaoWuLoadingIndicator
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun EnvironmentDiagnosticsPage(
    onBack: () -> Unit,
    bottomContentPadding: Dp = 42.dp
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<EnvironmentDiagnosticReport?>(null) }

    fun runDetect() {
        if (loading) return
        loading = true
        scope.launch {
            val startedAt = android.os.SystemClock.elapsedRealtime()
            report = EnvironmentDiagnostics.run(context)
            val elapsed = android.os.SystemClock.elapsedRealtime() - startedAt
            delay((520L - elapsed).coerceAtLeast(0L))
            loading = false
        }
    }

    LaunchedEffect(Unit) { runDetect() }

    AppScaffold(title = "环境检测", onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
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
                        Text("设备安全环境自查", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "检测 Root、Magisk、KernelSU、APatch、Hook、Frida、调试器、无障碍自动化、高权限工具、系统完整性、模拟器和分身环境。结果仅用于自查，隐藏工具或厂商定制系统可能造成漏报或误报。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (loading) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MiaoWuLoadingIndicator(compact = true, size = 24.dp, modifier = Modifier.padding(vertical = 2.dp))
                                Text("正在检查设备运行环境……", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            Text(
                                report?.conclusion.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = statusColor(report?.overall ?: DiagnosticStatus.WARNING),
                                fontWeight = FontWeight.SemiBold
                            )
                            AppPrimaryButton(text = "重新检测", onClick = { runDetect() }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            items(report?.items.orEmpty()) { item -> DiagnosticItemCard(item) }
        }
    }
}
