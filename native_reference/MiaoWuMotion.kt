package com.miaowufm.player.ui.common

import androidx.compose.animation.core.CubicBezierEasing

/** 全项目统一运动参数，避免页面、选卡和加载反馈各自使用生硬的默认动画。 */
@MiaoWuUiStandard
object MiaoWuMotion {
    /** Material emphasized decelerate：页面覆盖进入时前段快、后段柔和收住。 */
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.70f, 0.10f, 1.00f)

    /** Material emphasized accelerate：页面退出时快速离场，不拖尾。 */
    val EmphasizedAccelerate = CubicBezierEasing(0.30f, 0.00f, 0.80f, 0.15f)

    /** 普通位移、透明度和短距离状态变化。 */
    val Standard = CubicBezierEasing(0.20f, 0.00f, 0.00f, 1.00f)

    // 漫播 APK 的核心页面/播放器过渡统一为 250ms；局部反馈略短但不突兀。
    const val PageEnterMillis = 250
    const val PageExitMillis = 250
    const val ContentMillis = 250
    const val QuickMillis = 180
}
