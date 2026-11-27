package com.miaowufm.player.ui.reader

import android.annotation.TargetApi
import android.view.Window
import android.view.WindowManager

/**
 * Physical API-level isolation for vendor Android 8.x verifiers.
 *
 * Some Android 8.1 ROMs resolve fields for an entire loaded method before honoring an SDK guard.
 * Keeping every layoutInDisplayCutoutMode reference in this API-28-only class prevents API 27
 * from resolving a field that does not exist in its framework.
 */
@TargetApi(28)
object WindowCutoutCompatApi28 {
    fun read(window: Window?): Int? = window?.attributes?.layoutInDisplayCutoutMode

    fun useShortEdges(window: Window) {
        val attributes = window.attributes
        attributes.layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        window.attributes = attributes
    }

    fun restore(window: Window, mode: Int) {
        val attributes = window.attributes
        attributes.layoutInDisplayCutoutMode = mode
        window.attributes = attributes
    }
}
