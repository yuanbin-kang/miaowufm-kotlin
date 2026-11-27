package com.miaowufm.player.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.miaowufm.player.ui.appDialogContainerColor
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow

private data class AppGlobalDialogMessage(
    val title: String,
    val content: String,
    val buttonText: String
)

/**
 * 全项目统一的提示弹窗入口。
 *
 * 后台服务或页面可以随时投递消息；没有前台 Host 时消息保留在队列中，
 * 等主界面或独立 Activity 挂载 [AppGlobalDialogHost] 后再显示。
 */
@MiaoWuUiStandard
object AppGlobalDialog {
    private val messages = Channel<AppGlobalDialogMessage>(capacity = Channel.BUFFERED)

    fun show(
        message: CharSequence,
        title: String = "提示",
        buttonText: String = "知道了"
    ) {
        val content = message.toString().trim()
        if (content.isEmpty()) return
        messages.trySend(
            AppGlobalDialogMessage(
                title = title.trim().ifBlank { "提示" },
                content = content,
                buttonText = buttonText.trim().ifBlank { "知道了" }
            )
        )
    }

    @Composable
    internal fun Host(modifier: Modifier = Modifier) {
        var current by remember { mutableStateOf<AppGlobalDialogMessage?>(null) }

        LaunchedEffect(Unit) {
            messages.receiveAsFlow().collect { event ->
                current = event
                snapshotFlow { current }
                    .filter { it == null }
                    .first()
            }
        }

        current?.let { message ->
            AppAlertDialog(
                modifier = modifier,
                containerColor = appDialogContainerColor(),
                tonalElevation = 0.dp,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                onDismissRequest = { current = null },
                title = { Text(message.title) },
                text = { Text(message.content) },
                confirmButton = {
                    AppDialogButtonRow(
                        confirmText = message.buttonText,
                        onConfirm = { current = null }
                    )
                },
                dismissButton = { }
            )
        }
    }
}

@MiaoWuUiStandard
@Composable
fun AppGlobalDialogHost(modifier: Modifier = Modifier) {
    AppGlobalDialog.Host(modifier)
}
