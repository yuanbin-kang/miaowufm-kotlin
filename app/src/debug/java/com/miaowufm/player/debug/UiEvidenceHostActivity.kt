package com.miaowufm.player.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.miaowufm.player.MaintenanceDialog
import com.miaowufm.player.data.model.MaintenanceConfig
import com.miaowufm.player.data.model.UpdateLogData
import com.miaowufm.player.data.model.UpdateLogItem
import com.miaowufm.player.ui.MiaoWuFMTheme
import com.miaowufm.player.ui.common.MiaoWuThemeColorDialog
import com.miaowufm.player.ui.miaoWuThemeSeedFromPreferences
import com.miaowufm.player.ui.profile.MessageMarkdownContent
import com.miaowufm.player.ui.profile.UpdateLogsPage

/**
 * 只存在于 debug 变体的取证宿主：把没法用 adb 点进去的界面直接摆到前台，
 * 好让 `am start` + `screencap` 能拿到真像素（这台机器的触摸注入被 MIUI 丢掉了）。
 *
 * adb shell am start -n com.miaowufm.player/com.miaowufm.player.debug.UiEvidenceHostActivity --es panel theme_color
 * adb shell am start -n com.miaowufm.player/com.miaowufm.player.debug.UiEvidenceHostActivity --es panel markdown
 * adb shell am start -n com.miaowufm.player/com.miaowufm.player.debug.UiEvidenceHostActivity --es panel update_logs
 *
 * 深色：**别指望 `--ez dark true`** —— MiaoWuFMTheme 只在 theme_mode=="跟随系统" 时才看传进来的
 * darkTheme，本机 pref 是"浅色"，所以拍出来仍是浅色。要深色像素就走真设置项：
 * 我的 → 右上角设置图标 → 深浅模式 → 深色（拍完记得切回浅色）。
 * adb shell am start -n com.miaowufm.player/com.miaowufm.player.debug.UiEvidenceHostActivity --es panel theme_color
 */
class UiEvidenceHostActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val panel = intent.getStringExtra("panel") ?: "theme_color"
        val dark = intent.getBooleanExtra("dark", false)
        setContent {
            MiaoWuFMTheme(darkTheme = dark) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when (panel) {
                        "markdown" -> MarkdownPanel()
                        "md_wide" -> WideTablePanel()
                        "update_logs" -> UpdateLogsPanel()
                        "maintenance" -> MaintenancePanel()
                        else -> ThemeColorPanel(this)
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeColorPanel(activity: ComponentActivity) {
    Box(Modifier.fillMaxSize()) {
        MiaoWuThemeColorDialog(
            initialColor = miaoWuThemeSeedFromPreferences(activity),
            onDismissRequest = { activity.finish() },
            onConfirm = { activity.finish() }
        )
    }
}

@Composable
private fun MarkdownPanel() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
    ) {
        MessageMarkdownContent(MARKDOWN_EVIDENCE_SAMPLE, "")
    }
}

/**
 * 列数 >4 时表格走的是另一条分支（固定列宽 + 横向滚动），
 * 三列那条改成了按宽度等分，所以这条分支必须单独拍一张，否则改版把宽表弄坏了没人知道。
 */
@Composable
private fun WideTablePanel() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
    ) {
        MessageMarkdownContent(WIDE_TABLE_SAMPLE, "")
    }
}

private const val WIDE_TABLE_SAMPLE = """
### 六列宽表（走固定列宽 + 横向滚动那条分支）

| 端点 | 方法 | 闸门 | 业务码 | 上线环境 | 状态 |
| --- | :---: | :---: | :---: | --- | ---: |
| /api/book/text | GET | 423 | 460 | 预发 | 已上线 |
| /api/manwa/image | GET | 423 | 460 | 预发 | 已上线 |
| /api/miaowu-comic/image | GET | 423 | 460 | 生产 | 待补丁 |

![预发站图标：独占一行时应渲染成真正的图片](https://www.mwfm.cn/favicon.ico)

![坏地址：加载失败要留下框和这句说明，不能凭空少一截](https://www.mwfm.cn/definitely-not-here.png)

![](https://www.mwfm.cn/favicon.ico)

这一行没有图注的空图片同样要出图（上面那张）。段落里的空图注走行内标记，要显示成「[图片]」而不是「[图片：]」：![](https://www.mwfm.cn/favicon.ico) 这行字不该被劈成两截。

段落中间的图片仍走行内标记：![行内图](https://www.mwfm.cn/favicon.ico) 这行字不该被劈成两截。
"""

/** 更新日志页正文现在也走 md 渲染器（以前是裸 Text，会把 `- `、`## ` 原样画出来）。 */
@Composable
private fun UpdateLogsPanel() {
    UpdateLogsPage(
        updateLogs = UpdateLogData(
            title = "更新日志",
            logs = listOf(
                UpdateLogItem(
                    versionCode = 200,
                    versionName = "2.0.0",
                    title = "服务端授权与阅读体验",
                    content = MARKDOWN_EVIDENCE_SAMPLE,
                    createdAt = 1_760_000_000L
                ),
                UpdateLogItem(
                    versionCode = 199,
                    versionName = "1.9.9",
                    title = "纯文本旧记录",
                    content = "这一条没有 markdown 标记，应该按普通段落显示。",
                    createdAt = 1_759_000_000L
                )
            )
        ),
        bottomContentPadding = 24.dp,
        onBack = {}
    )
}

/**
 * 维护提示弹窗：这是第 4 项里最后一处"正文走 md 渲染器"的弹窗。
 * 它由服务端 app_control.maintenance 驱动，本机拿不到真授权/真维护态，
 * 所以直接宿主真 composable（MainActivity 里那个，已改 internal）+ 真载荷形状，
 * 而不是自己重搭一个长得像的。
 */
@Composable
private fun MaintenancePanel() {
    Box(Modifier.fillMaxSize()) {
        MaintenanceDialog(
            config = MaintenanceConfig(
                enabled = true,
                title = "系统维护中",
                content = MARKDOWN_EVIDENCE_SAMPLE,
                buttonText = "我知道了"
            )
        )
    }
}

private const val MARKDOWN_EVIDENCE_SAMPLE = """
## 更新说明

> 本次把小说与漫画的正文分发挪到了服务端授权之后。

### 主要变化

- **服务端闸门**：未授权时统一回 423，不再只靠客户端弹窗
  - 小说正文走签名代理
  - 漫画页图同样受控
- 官方消息支持表格与任务清单
1. 先看广告换授权
2. 再回阅读器重试

- [x] 已完成的项
- [ ] 未完成的项

| 端点 | 闸门 | 状态 |
| :--- | :---: | ---: |
| /api/book/text | 460 | 已上线 |
| /api/manwa/image | 460 | 已上线 |

`inline code` 与 [可点链接](https://mwfm.cn) 混排。

```
fun gate() = 423
```
"""
