package com.miaowufm.player.ui.comic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.miaowufm.player.ui.common.SimpleCircularLoadingSpinner

@Composable
internal fun ComicLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        SimpleCircularLoadingSpinner(
            diameter = size,
            color = color
        )
    }
}
