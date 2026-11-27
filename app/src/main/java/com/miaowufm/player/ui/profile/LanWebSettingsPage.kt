package com.miaowufm.player.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.miaowufm.player.ui.common.AppCompactPageHeader
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppSecondaryButton
import com.miaowufm.player.ui.common.AppSettingsActionRow
import com.miaowufm.player.ui.common.AppSettingsSection
import com.miaowufm.player.ui.common.AppSettingsSwitchRow
import com.miaowufm.player.ui.common.AppTextField
import com.miaowufm.player.web.LanWebService
import com.miaowufm.player.web.LanWebStatusStore
import com.miaowufm.player.ui.common.MiaoWuScreenBackground

@Composable
fun LanWebSettingsPage(onBack: () -> Unit, bottomContentPadding: Dp = 42.dp) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = LocalClipboardManager.current
    val status by LanWebStatusStore.state.collectAsState()
    var portText by rememberSaveable { mutableStateOf(LanWebStatusStore.readPort(context).toString()) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    MiaoWuScreenBackground {
        Column(Modifier.fillMaxSize()) {
            AppCompactPageHeader(title = "局域网 Web 服务", onBack = onBack, modifier = Modifier.padding(horizontal = 18.dp))
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AppSettingsSection {
                        AppSettingsSwitchRow(
                            title = "启用局域网 Web 服务",
                            subtitle = if (status.running) "运行中 · ${status.port}" else "仅在你主动开启时监听手机局域网",
                            checked = status.running || status.starting,
                            enabled = !status.starting,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    val port = portText.toIntOrNull()
                                    if (port == null || port !in 1024..65535) message = "端口须为 1024–65535"
                                    else {
                                        LanWebStatusStore.savePort(context, port)
                                        LanWebService.start(context, port)
                                        message = "正在启动，请稍候"
                                    }
                                } else {
                                    LanWebService.stop(context)
                                    message = "已请求停止服务"
                                }
                            },
                            isLast = true
                        )
                    }
                }
                item {
                    AppSettingsSection(title = "监听设置") {
                        AppTextField(
                            value = portText,
                            onValueChange = { value -> portText = value.filter(Char::isDigit).take(5) },
                            label = "端口",
                            placeholder = "8765",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            enabled = !status.running && !status.starting,
                            supportingText = if (!status.running) "默认 8765；服务运行时不能修改" else null
                        )
                    }
                }
                item {
                    AppSettingsSection(title = "访问地址") {
                        if (status.running) {
                            AppSettingsActionRow(
                                title = "当前局域网 IPv4",
                                subtitle = status.addresses.joinToString("、").ifBlank { "未发现 Wi‑Fi/以太网地址" },
                                showChevron = false,
                                onClick = { LanWebStatusStore.refreshAddresses(context) }
                            )
                            AppSettingsActionRow(
                                title = "配对 URL",
                                subtitle = status.pairingUrl ?: "等待地址",
                                showChevron = false,
                                isLast = true,
                                onClick = {
                                    status.pairingUrl?.let {
                                        clipboard.setText(AnnotatedString(it))
                                        message = "配对 URL 已复制"
                                    }
                                }
                            )
                        } else {
                            AppSettingsActionRow(title = "服务未运行", subtitle = "开启后在这里复制一次性配对 URL", showChevron = false, isLast = true, onClick = {})
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppPrimaryButton(
                            text = "重新生成配对令牌",
                            enabled = !status.running && !status.starting,
                            modifier = Modifier.weight(1f),
                            onClick = { message = "下次启动将生成新的配对令牌" }
                        )
                        AppSecondaryButton(
                            text = "停止服务",
                            enabled = status.running || status.starting,
                            modifier = Modifier.weight(1f),
                            onClick = { LanWebService.stop(context); message = "已请求停止服务" }
                        )
                    }
                }
                if (message != null) item { Text(message!!, modifier = Modifier.padding(horizontal = 4.dp), color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant) }
                item { Spacer(Modifier.height(8.dp)); Text("浏览器只会拿到本地配对会话；App 登录态、客户端密钥和音频地址不会下发。", color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}
