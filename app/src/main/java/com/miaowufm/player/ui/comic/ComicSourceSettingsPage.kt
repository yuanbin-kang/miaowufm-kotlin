package com.miaowufm.player.ui.comic

import android.content.Intent
import android.content.ClipboardManager
import android.content.ClipData
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.miaowufm.player.R
import com.miaowufm.player.data.comic.ComicSourceManager
import com.miaowufm.player.ui.common.AppAlertDialog
import com.miaowufm.player.ui.common.AppDialogButtonRow
import com.miaowufm.player.ui.common.AppScaffold
import com.miaowufm.player.ui.common.AppSettingsActionRow
import com.miaowufm.player.ui.common.AppSettingsSection
import com.miaowufm.player.ui.common.AppTextField

@Composable
fun ComicSourceSettingsPage(
    onBack: () -> Unit,
    onSourceChanged: () -> Unit,
    onOpenSourceHome: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val sourceOptions = remember { ComicSourceManager.externalSources() }
    var selectedSource by remember {
        mutableStateOf(
            ComicSourceManager.selectedSource().takeIf { selected ->
                sourceOptions.any { it.id == selected.id }
            } ?: sourceOptions.first()
        )
    }
    var mirrorDialogVisible by remember { mutableStateOf(false) }
    var customMirrorDialogVisible by remember { mutableStateOf(false) }
    var customMirrorInput by remember {
        mutableStateOf(ComicSourceManager.customMirror(selectedSource.id))
    }
    var currentToken by remember { mutableStateOf(ComicSourceManager.token(selectedSource.id)) }
    var tokenMenuVisible by remember { mutableStateOf(false) }
    var manualTokenVisible by remember { mutableStateOf(false) }
    var tokenResultVisible by remember { mutableStateOf(false) }
    var tokenMissingVisible by remember { mutableStateOf(false) }
    var manualTokenInput by remember { mutableStateOf("") }
    val loginLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val returnedCookies = result.data
            ?.getStringExtra(ComicSourceLoginActivity.EXTRA_LOGIN_COOKIES)
            .orEmpty()
        val loginUrl = result.data
            ?.getStringExtra(ComicSourceLoginActivity.EXTRA_LOGIN_URL)
            .orEmpty()
        val captured = if (returnedCookies.isNotBlank()) {
            ComicSourceManager.saveLoginCookies(selectedSource.id, returnedCookies, loginUrl)
        } else {
            ComicSourceManager.captureTokenFromCookies(selectedSource.id)
        }
        currentToken = captured
        if (captured.isNotBlank()) {
            tokenResultVisible = true
            onSourceChanged()
        } else {
            tokenMissingVisible = true
        }
    }

    AppScaffold(title = "漫画源", onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 42.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AppSettingsSection(title = "选择漫画源") {
                    sourceOptions.forEachIndexed { index, source ->
                        AppSettingsActionRow(
                            title = source.displayName,
                            trailingText = if (selectedSource.id == source.id) "当前" else null,
                            iconRes = R.drawable.ic_webicon_comic,
                            isLast = index == sourceOptions.lastIndex,
                            onClick = {
                                if (selectedSource.id != source.id) {
                                    ComicSourceManager.select(source.id)
                                    selectedSource = source
                                    customMirrorInput = ComicSourceManager.customMirror(source.id)
                                    currentToken = ComicSourceManager.token(source.id)
                                    onSourceChanged()
                                }
                                // 选择行同时也是该漫画源的入口；当前源再次点击不能再是空操作。
                                onOpenSourceHome(source.id)
                            }
                        )
                    }
                }
            }

            if (selectedSource.mirrors.isNotEmpty() ||
                selectedSource.supportsCustomMirror ||
                selectedSource.supportsWebLogin
            ) {
                item {
                    AppSettingsSection(title = "${selectedSource.displayName} 设置") {
                        if (selectedSource.mirrors.isNotEmpty() || selectedSource.supportsCustomMirror) {
                            AppSettingsActionRow(
                                title = "镜像地址",
                                subtitle = ComicSourceManager.effectiveMirror(selectedSource.id),
                                iconRes = R.drawable.ic_webicon_website,
                                onClick = { mirrorDialogVisible = true }
                            )
                        }
                        if (selectedSource.supportsWebLogin) {
                            AppSettingsActionRow(
                                title = "登录",
                                trailingText = if (currentToken.isNotBlank()) "已登录" else "未登录",
                                iconRes = R.drawable.ic_webicon_lock,
                                isLast = true,
                                onClick = { tokenMenuVisible = true }
                            )
                        }
                    }
                }
            }
        }
    }

    if (tokenMenuVisible) {
        AppAlertDialog(
            onDismissRequest = { tokenMenuVisible = false },
            title = { Text("${selectedSource.displayName} 登录") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppSettingsActionRow(
                        title = "网页登录",
                        onClick = {
                            tokenMenuVisible = false
                            loginLauncher.launch(
                                Intent(context, ComicSourceLoginActivity::class.java)
                                    .putExtra(ComicSourceLoginActivity.EXTRA_SOURCE_ID, selectedSource.id)
                            )
                        }
                    )
                    AppSettingsActionRow(
                        title = "导入登录凭据",
                        onClick = {
                            manualTokenInput = currentToken
                            tokenMenuVisible = false
                            manualTokenVisible = true
                        }
                    )
                    if (currentToken.isNotBlank()) {
                        AppSettingsActionRow(
                            title = "复制登录凭据",
                            onClick = {
                                tokenMenuVisible = false
                                tokenResultVisible = true
                            }
                        )
                        AppSettingsActionRow(
                            title = "退出登录",
                            isLast = true,
                            onClick = {
                                ComicSourceManager.clearToken(selectedSource.id)
                                currentToken = ""
                                tokenMenuVisible = false
                                onSourceChanged()
                            }
                        )
                    }
                }
            },
            confirmButton = {
                AppDialogButtonRow(confirmText = "关闭", onConfirm = { tokenMenuVisible = false })
            },
            dismissButton = {}
        )
    }

    if (manualTokenVisible) {
        AppAlertDialog(
            onDismissRequest = { manualTokenVisible = false },
            title = { Text("导入登录凭据") },
            text = {
                AppTextField(
                    value = manualTokenInput,
                    onValueChange = { manualTokenInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    label = "登录凭据"
                )
            },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "保存",
                    onConfirm = {
                        if (manualTokenInput.isNotBlank()) {
                            ComicSourceManager.setToken(selectedSource.id, manualTokenInput)
                            currentToken = manualTokenInput.trim()
                            manualTokenVisible = false
                            tokenResultVisible = true
                            onSourceChanged()
                        }
                    },
                    dismissText = "取消",
                    onDismiss = { manualTokenVisible = false }
                )
            },
            dismissButton = {}
        )
    }

    if (tokenResultVisible) {
        AppAlertDialog(
            onDismissRequest = { tokenResultVisible = false },
            title = { Text("登录成功") },
            text = {
                Text(
                    currentToken,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "复制",
                    onConfirm = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Manwa Token", currentToken))
                        tokenResultVisible = false
                    },
                    dismissText = "关闭",
                    onDismiss = { tokenResultVisible = false }
                )
            },
            dismissButton = {}
        )
    }

    if (tokenMissingVisible) {
        AppAlertDialog(
            onDismissRequest = { tokenMissingVisible = false },
            title = { Text("登录失败") },
            text = { Text("请登录后重试") },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "导入",
                    onConfirm = {
                        tokenMissingVisible = false
                        manualTokenInput = ""
                        manualTokenVisible = true
                    },
                    dismissText = "关闭",
                    onDismiss = { tokenMissingVisible = false }
                )
            },
            dismissButton = {}
        )
    }

    if (mirrorDialogVisible) {
        AppAlertDialog(
            onDismissRequest = { mirrorDialogVisible = false },
            title = { Text("选择 ${selectedSource.displayName} 镜像") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    selectedSource.mirrors.forEach { mirror ->
                        AppSettingsActionRow(
                            title = mirror,
                            trailingText = if (ComicSourceManager.effectiveMirror(selectedSource.id) == mirror) "当前" else null,
                            onClick = {
                                ComicSourceManager.selectMirror(selectedSource.id, mirror)
                                mirrorDialogVisible = false
                                onSourceChanged()
                            }
                        )
                    }
                    if (selectedSource.supportsCustomMirror) {
                        AppSettingsActionRow(
                            title = "自定义镜像 URL",
                            subtitle = ComicSourceManager.customMirror(selectedSource.id).ifBlank { null },
                            onClick = {
                                customMirrorInput = ComicSourceManager.customMirror(selectedSource.id)
                                mirrorDialogVisible = false
                                customMirrorDialogVisible = true
                            }
                        )
                    }
                }
            },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "关闭",
                    onConfirm = { mirrorDialogVisible = false }
                )
            },
            dismissButton = { }
        )
    }

    if (customMirrorDialogVisible) {
        AppAlertDialog(
            onDismissRequest = { customMirrorDialogVisible = false },
            title = { Text("自定义 ${selectedSource.displayName} 镜像") },
            text = {
                AppTextField(
                    value = customMirrorInput,
                    onValueChange = { customMirrorInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = "https://example.com"
                )
            },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "保存",
                    onConfirm = {
                        val value = customMirrorInput.trim().trimEnd('/')
                        if (value.startsWith("https://")) {
                            ComicSourceManager.setCustomMirror(selectedSource.id, value)
                            customMirrorDialogVisible = false
                            onSourceChanged()
                        }
                    },
                    dismissText = "取消",
                    onDismiss = { customMirrorDialogVisible = false }
                )
            },
            dismissButton = { }
        )
    }
}
