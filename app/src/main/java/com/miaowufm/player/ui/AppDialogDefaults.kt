package com.miaowufm.player.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.miaowufm.player.ui.common.MiaoWuUiStandard

/** UI规范：所有对话框统一使用同一层级的容器色，避免浅色纯白、深色灰黑各自漂移。 */
@MiaoWuUiStandard
@Composable
fun appDialogContainerColor(): Color = MaterialTheme.colorScheme.surface
