package com.miaowufm.player.config

/**
 * App 端功能可见性总开关。
 * 社区入口、接口和页面默认开放，服务端仍可通过权限与配置控制写操作。
 *
 * 2.0.0（2026-10-03）：按要求关掉底部「社区」tab。这本就是这个开关支持的形态 ——
 * 关掉后 `bottomTabs` 少一项，搜索/通知等 14 处引用一律走 else 分支回落到「发现」页；
 * 社区页面与接口代码保留未删，恢复只需把这里改回 true。
 */
object AppFeatureVisibility {
    const val COMMUNITY_ENABLED = false
}
