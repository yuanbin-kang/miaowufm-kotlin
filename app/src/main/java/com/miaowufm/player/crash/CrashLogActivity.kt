package com.miaowufm.player.crash

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.miaowufm.player.MainActivity
import com.miaowufm.player.ui.MiaoWuFMTheme
import com.miaowufm.player.ui.common.AppGlobalDialog
import com.miaowufm.player.ui.common.AppGlobalDialogHost
import com.miaowufm.player.ui.common.AppCard
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppSecondaryButton

class CrashLogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val crashLog = AppCrashHandler.readLastCrash(this)
        setContent {
            MiaoWuFMTheme {
                Box(Modifier.fillMaxSize()) {
                    CrashLogPage(
                        crashLog = crashLog,
                        onCopy = { copyCrashLog(crashLog) },
                        onRestart = ::restartApplication
                    )
                    AppGlobalDialogHost()
                }
            }
        }
    }

    private fun copyCrashLog(log: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("喵呜FM崩溃日志", log))
        AppGlobalDialog.show("崩溃日志已复制")
    }

    private fun restartApplication() {
        AppCrashHandler.clearLastCrash(this)
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
        )
        finishAndRemoveTask()
    }

    @Composable
    private fun CrashLogPage(
        crashLog: String,
        onCopy: () -> Unit,
        onRestart: () -> Unit
    ) {
        BackHandler(onBack = onRestart)
        val scrollState = rememberScrollState()
        val pageBackground = MaterialTheme.colorScheme.background

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBackground)
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 20.dp)
        ) {
            val logPanelHeight = (maxHeight - 194.dp).coerceAtLeast(220.dp)
            val actionButtonWidth = ((maxWidth - 12.dp) / 2).coerceAtLeast(132.dp)

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "应用发生异常",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "崩溃日志已保留，可直接复制后发送用于定位问题。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
                AppCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(logPanelHeight),
                    tonal = true
                ) {
                    SelectionContainer {
                        Text(
                            text = crashLog,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(14.dp),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppSecondaryButton(
                        text = "复制日志",
                        onClick = onCopy,
                        modifier = Modifier.width(actionButtonWidth)
                    )
                    AppPrimaryButton(
                        text = "重新进入",
                        onClick = onRestart,
                        modifier = Modifier.width(actionButtonWidth)
                    )
                }
            }
        }
    }
}
