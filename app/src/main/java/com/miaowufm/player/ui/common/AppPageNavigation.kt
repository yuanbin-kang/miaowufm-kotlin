package com.miaowufm.player.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import kotlinx.coroutines.delay


/**
 * 全局页面覆盖进入动画。NavHost 与页面内 [AppPageCoverHost] 必须共用此定义，
 * 后续新增完整子页面不得自行声明另一套横向转场参数。
 */
@MiaoWuUiStandard
fun appStandardPageEnterTransition(): EnterTransition = slideInHorizontally(
    animationSpec = tween(
        durationMillis = MiaoWuMotion.PageEnterMillis,
        easing = MiaoWuMotion.EmphasizedDecelerate
    ),
    initialOffsetX = { fullWidth -> fullWidth }
)

/** 与 [appStandardPageEnterTransition] 成对的标准返回动画。 */
@MiaoWuUiStandard
fun appStandardPageExitTransition(): ExitTransition = slideOutHorizontally(
    animationSpec = tween(
        durationMillis = MiaoWuMotion.PageExitMillis,
        easing = MiaoWuMotion.EmphasizedAccelerate
    ),
    targetOffsetX = { fullWidth -> fullWidth }
)

/**
 * 页面覆盖导航标准控件。
 *
 * 规范：页面内打开“下一层完整页面”时统一复用本控件，禁止业务页面私自实现另一套覆盖动画。
 * 底层页面始终保留在组合树中，因此 LazyList/滚动、输入和局部状态在返回后原样保留；
 * 进入时仅新页面从右侧覆盖，返回时底层静止，仅当前页面向右退出，与应用 NavHost 的页面动画一致。
 * 退出动画完成前会保留最后一个真实目标，避免先清空内容造成闪白或 0 宽度页面。
 */
@MiaoWuUiStandard
@Composable
fun <T : Any> AppPageCoverHost(
    target: T?,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    content: @Composable (T) -> Unit
) {
    var retainedTarget by remember { mutableStateOf(target) }
    val renderedTarget = target ?: retainedTarget

    BackHandler(enabled = target != null && onBack != null) {
        onBack?.invoke()
    }

    SideEffect {
        if (target != null) retainedTarget = target
    }
    LaunchedEffect(target) {
        if (target == null && retainedTarget != null) {
            delay(MiaoWuMotion.PageExitMillis.toLong() + 32L)
            retainedTarget = null
        }
    }

    AnimatedVisibility(
        visible = target != null,
        modifier = modifier.fillMaxSize(),
        enter = appStandardPageEnterTransition(),
        exit = appStandardPageExitTransition()
    ) {
        if (renderedTarget != null) {
            content(renderedTarget)
        }
    }
}
