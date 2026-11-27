package com.miaowufm.player.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

private val XiaomiaoIllustrationSize = 180.dp

/** 所有小喵空状态插画共用尺寸，避免不同页面的视觉占比忽大忽小。 */
@MiaoWuUiStandard
@Composable
fun XiaomiaoIllustration(
    @DrawableRes illustrationRes: Int,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(illustrationRes),
        contentDescription = null,
        modifier = modifier.size(XiaomiaoIllustrationSize),
        contentScale = ContentScale.Fit
    )
}
