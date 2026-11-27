package com.miaowufm.player.notification

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.miaowufm.player.R
import kotlin.math.abs
import kotlin.math.roundToInt

class DesktopSubtitleOverlay(
    context: Context,
    private val onAction: (String) -> Unit
) {

    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    private var rootView: FrameLayout? = null
    private var containerView: LinearLayout? = null
    private var headerRow: LinearLayout? = null
    private var actionRow: LinearLayout? = null
    private var dividerView: View? = null
    private var subtitleTextView: TextView? = null
    private var lockButton: ImageButton? = null
    private var closeButton: ImageButton? = null
    private var colorButton: ImageButton? = null
    private var previousButton: ImageButton? = null
    private var playPauseButton: ImageButton? = null
    private var nextButton: ImageButton? = null
    private var colorPickerLayout: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var overlayWidthPx: Int = 0

    private var locked: Boolean = prefs.getBoolean(KEY_LOCKED, false)
    private var selectedColor: Int = loadSavedColor()
    private var compactMode: Boolean = prefs.getBoolean(KEY_COMPACT_MODE, false)
    private var isPlaying: Boolean = false
    private var colorPickerVisible = false
    private var lastSubtitleText: String = ""
    private var dragStartRawY = 0f
    private var dragStartY = 0
    private var dragging = false
    private val touchSlop: Float by lazy {
        ViewConfiguration.get(appContext).scaledTouchSlop.toFloat()
    }

    fun canDrawOverlays(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(appContext)
    }

    fun showOrUpdate(text: String, isPlaying: Boolean = this.isPlaying) {
        if (!canDrawOverlays()) return
        this.isPlaying = isPlaying
        ensureView()
        layoutParams?.apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
        }
        updateText(text)
        refreshUiState()
    }

    fun hide() {
        val view = rootView ?: return
        runCatching { windowManager.removeView(view) }
        rootView = null
        containerView = null
        headerRow = null
        actionRow = null
        dividerView = null
        subtitleTextView = null
        lockButton = null
        closeButton = null
        colorButton = null
        previousButton = null
        playPauseButton = null
        nextButton = null
        colorPickerLayout = null
        layoutParams = null
        colorPickerVisible = false
        dragging = false
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureView() {
        if (rootView != null) return

        val density = appContext.resources.displayMetrics.density
        val screenWidth = appContext.resources.displayMetrics.widthPixels
        overlayWidthPx = (screenWidth - (34f * density).roundToInt() * 2).coerceAtLeast((240f * density).roundToInt())
        val verticalOffset = (140f * density).roundToInt()
        val horizontalPadding = (18f * density).roundToInt()
        val subtitleVerticalPadding = (12f * density).roundToInt()
        val compactVerticalPadding = (10f * density).roundToInt()
        val topBottomPadding = (10f * density).roundToInt()
        // 桌面字幕顶部按钮统一使用同一个点击区域和 Reicon Outline 图标系列。
        // Xmark 的官方图形留白比锁/编辑图标更大，因此仅放大显示盒做视觉校正，
        // 不修改任何 Reicon 路径数据。
        val headerIconSize = (22f * density).roundToInt()
        val closeIconSize = (28f * density).roundToInt()
        val headerButtonSize = (36f * density).roundToInt()
        val controlButtonSize = (48f * density).roundToInt()
        val controlMargin = (14f * density).roundToInt()

        val subtitle = TextView(appContext).apply {
            gravity = Gravity.CENTER
            textSize = 22f
            includeFontPadding = false
            setTextColor(selectedColor)
            setShadowLayer(5f, 0f, 1f, Color.argb(170, 0, 0, 0))
            maxLines = 3
            setPadding(0, subtitleVerticalPadding, 0, subtitleVerticalPadding)
            this.maxWidth = overlayWidthPx
            setOnClickListener { toggleCompactModeKeepingSubtitleAnchor() }
            setOnTouchListener { view, event -> handleMoveTouch(view, event) }
        }

        val headerLeft = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val headerRight = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val color = buildIconButton(
            iconRes = R.drawable.ic_webicon_edit,
            iconSize = headerIconSize,
            buttonSize = headerButtonSize,
            tint = Color.WHITE,
            backgroundColor = Color.TRANSPARENT
        ).apply {
            contentDescription = "选择桌面字幕颜色"
            setOnClickListener {
                colorPickerVisible = !colorPickerVisible
                refreshUiState()
            }
        }

        val lock = buildIconButton(
            iconRes = if (locked) R.drawable.ic_webicon_lock else R.drawable.ic_webicon_unlock,
            iconSize = headerIconSize,
            buttonSize = headerButtonSize,
            tint = Color.WHITE,
            backgroundColor = Color.TRANSPARENT
        ).apply {
            contentDescription = if (locked) "桌面字幕已锁定，点击解锁" else "桌面字幕未锁定，点击锁定"
            setOnClickListener {
                locked = !locked
                prefs.edit().putBoolean(KEY_LOCKED, locked).apply()
                refreshUiState()
            }
        }

        val close = buildIconButton(
            iconRes = R.drawable.ic_webicon_close,
            iconSize = closeIconSize,
            buttonSize = headerButtonSize,
            tint = Color.WHITE,
            backgroundColor = Color.TRANSPARENT
        ).apply {
            contentDescription = "关闭桌面字幕"
            setOnClickListener {
                DesktopSubtitleStateStore.setEnabled(appContext, false)
                onAction(ACTION_CLOSE)
                hide()
            }
        }

        headerLeft.addView(color)
        headerRight.addView(lock)
        headerRight.addView(close, LinearLayout.LayoutParams(
            headerButtonSize,
            headerButtonSize
        ).apply { leftMargin = (8f * density).roundToInt() })

        val header = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(headerLeft, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(headerRight, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }

        val divider = View(appContext).apply {
            setBackgroundColor(Color.argb(90, 255, 255, 255))
        }

        val previous = buildControlButton(
            iconRes = R.drawable.ic_webicon_skip_previous,
            iconSize = (30f * density).roundToInt(),
            buttonSize = controlButtonSize,
            onClick = { onAction(ACTION_PREVIOUS) }
        )

        val playPause = buildControlButton(
            iconRes = if (isPlaying) R.drawable.ic_webicon_pause else R.drawable.ic_webicon_play,
            iconSize = (34f * density).roundToInt(),
            buttonSize = controlButtonSize,
            onClick = { onAction(ACTION_TOGGLE_PLAY) }
        )

        val next = buildControlButton(
            iconRes = R.drawable.ic_webicon_skip_next,
            iconSize = (30f * density).roundToInt(),
            buttonSize = controlButtonSize,
            onClick = { onAction(ACTION_NEXT) }
        )

        val actions = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(previous)
            addView(playPause, LinearLayout.LayoutParams(controlButtonSize, controlButtonSize).apply {
                leftMargin = controlMargin
                rightMargin = controlMargin
            })
            addView(next)
        }

        val picker = createColorPicker(density)

        val container = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = buildPanelBackground(density)
            setPadding(horizontalPadding, topBottomPadding, horizontalPadding, compactVerticalPadding)
            isClickable = false
            isFocusable = false
        }

        // 字幕始终作为首个子项，展开/收起只改变其下方控件，避免字幕位置上下跳动。
        container.addView(subtitle, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        container.addView(header, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        container.addView(picker, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = (10f * density).roundToInt() })
        container.addView(divider, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            (1f * density).roundToInt().coerceAtLeast(1)
        ).apply { topMargin = (4f * density).roundToInt(); bottomMargin = (12f * density).roundToInt() })
        container.addView(actions, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val root = FrameLayout(appContext).apply {
            addView(container, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ))
            visibility = View.INVISIBLE
        }

        val savedY = prefs.getInt(KEY_Y, Int.MIN_VALUE)
        val params = WindowManager.LayoutParams(
            overlayWidthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = if (savedY != Int.MIN_VALUE) savedY else {
                val screenHeight = appContext.resources.displayMetrics.heightPixels
                (screenHeight - verticalOffset).coerceAtLeast(0)
            }
        }

        prefs.edit().remove(KEY_X).apply()

        rootView = root
        containerView = container
        headerRow = header
        actionRow = actions
        dividerView = divider
        subtitleTextView = subtitle
        lockButton = lock
        closeButton = close
        colorButton = color
        previousButton = previous
        playPauseButton = playPause
        nextButton = next
        colorPickerLayout = picker
        layoutParams = params

        refreshUiState()
        runCatching { windowManager.addView(root, params) }
            .onFailure {
                rootView = null
                containerView = null
                headerRow = null
                actionRow = null
                dividerView = null
                subtitleTextView = null
                lockButton = null
                closeButton = null
                colorButton = null
                previousButton = null
                playPauseButton = null
                nextButton = null
                colorPickerLayout = null
                layoutParams = null
            }
    }

    private fun createColorPicker(density: Float): LinearLayout {
        val picker = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            background = roundedDrawable(Color.argb(52, 255, 255, 255), 12f, density)
            setPadding((8f * density).roundToInt(), (8f * density).roundToInt(), (8f * density).roundToInt(), (8f * density).roundToInt())
        }
        val swatchSize = (24f * density).roundToInt()
        val swatchMargin = (5f * density).roundToInt()
        SUBTITLE_COLORS.toList().chunked(5).forEach { rowColors ->
            val row = LinearLayout(appContext).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            rowColors.forEach { color ->
                val swatch = View(appContext).apply {
                    tag = color
                    background = swatchDrawable(color, color == selectedColor, density)
                    contentDescription = "选择桌面字幕颜色"
                    setOnClickListener {
                        selectedColor = color
                        colorPickerVisible = false
                        prefs.edit()
                            .putInt(KEY_COLOR_VALUE, selectedColor)
                            .putInt(KEY_COLOR_INDEX, SUBTITLE_COLORS.indexOf(selectedColor).coerceAtLeast(0))
                            .apply()
                        refreshUiState()
                    }
                }
                row.addView(swatch, LinearLayout.LayoutParams(swatchSize, swatchSize).apply {
                    leftMargin = swatchMargin
                    rightMargin = swatchMargin
                })
            }
            picker.addView(row, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { if (picker.childCount > 0) topMargin = (6f * density).roundToInt() })
        }
        return picker
    }

    private fun buildIconButton(
        iconRes: Int,
        iconSize: Int,
        buttonSize: Int,
        tint: Int,
        backgroundColor: Int,
    ): ImageButton {
        val iconPadding = ((buttonSize - iconSize) / 2).coerceAtLeast(0)
        return ImageButton(appContext).apply {
            setImageResource(iconRes)
            background = roundedDrawable(backgroundColor, 999f, appContext.resources.displayMetrics.density)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setColorFilter(tint)
            setPadding(iconPadding, iconPadding, iconPadding, iconPadding)
            minimumWidth = buttonSize
            minimumHeight = buttonSize
            layoutParams = LinearLayout.LayoutParams(buttonSize, buttonSize)
            imageTintList = null
            adjustViewBounds = false
            alpha = HEADER_ICON_INACTIVE_ALPHA
            setOnTouchListener(null)
        }
    }

    private fun buildControlButton(
        iconRes: Int,
        iconSize: Int,
        buttonSize: Int,
        onClick: () -> Unit,
    ): ImageButton {
        return ImageButton(appContext).apply {
            setImageResource(iconRes)
            background = roundedDrawable(Color.TRANSPARENT, 999f, appContext.resources.displayMetrics.density)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setColorFilter(Color.WHITE)
            setPadding((8f * appContext.resources.displayMetrics.density).roundToInt(), (8f * appContext.resources.displayMetrics.density).roundToInt(), (8f * appContext.resources.displayMetrics.density).roundToInt(), (8f * appContext.resources.displayMetrics.density).roundToInt())
            layoutParams = LinearLayout.LayoutParams(buttonSize, buttonSize)
            setOnClickListener { onClick() }
        }
    }

    private fun updateText(text: String) {
        lastSubtitleText = text.trim()
        val view = rootView ?: return
        val textView = subtitleTextView ?: return
        textView.text = lastSubtitleText.ifBlank { "暂无字幕" }
        view.visibility = View.VISIBLE
    }

    private fun toggleCompactModeKeepingSubtitleAnchor() {
        val subtitle = subtitleTextView
        val anchorBefore = IntArray(2)
        val hadAnchor = subtitle != null && runCatching {
            subtitle.getLocationOnScreen(anchorBefore)
            true
        }.getOrDefault(false)
        val currentY = layoutParams?.y
        compactMode = !compactMode
        prefs.edit().putBoolean(KEY_COMPACT_MODE, compactMode).apply()
        colorPickerVisible = false
        refreshUiState()
        if (currentY != null) {
            layoutParams?.y = currentY
            rootView?.let { root -> layoutParams?.let { params ->
                runCatching { windowManager.updateViewLayout(root, params) }
            } }
        }
        rootView?.post {
            if (hadAnchor && subtitle != null) {
                val anchorAfter = IntArray(2)
                runCatching { subtitle.getLocationOnScreen(anchorAfter) }
                val delta = anchorBefore[1] - anchorAfter[1]
                if (delta != 0) {
                    val params = layoutParams ?: return@post
                    params.y += delta
                    rootView?.let { root -> runCatching { windowManager.updateViewLayout(root, params) } }
                }
            }
            saveCurrentPosition()
        }
    }

    private fun handleMoveTouch(view: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragging = false
                dragStartRawY = event.rawY
                ensureTopCenterPosition(rootView ?: view)
                val params = layoutParams ?: return false
                dragStartY = params.y
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dy = abs(event.rawY - dragStartRawY)
                if (!dragging && dy > touchSlop) {
                    dragging = true
                }
                if (dragging && !locked) {
                    moveToY(dragStartY + (event.rawY - dragStartRawY).roundToInt())
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                val insideText = event.x >= 0f && event.x <= view.width.toFloat() &&
                    event.y >= 0f && event.y <= view.height.toFloat()
                val isStrictTap = !dragging &&
                    insideText &&
                    (event.eventTime - event.downTime) <= TAP_TIMEOUT_MS
                if (dragging && !locked) {
                    saveCurrentPosition()
                }
                dragging = false
                if (isStrictTap) {
                    view.performClick()
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                dragging = false
                return true
            }
        }
        return false
    }

    private fun ensureTopCenterPosition(view: View) {
        val params = layoutParams ?: return
        if (params.gravity == (Gravity.TOP or Gravity.CENTER_HORIZONTAL) && params.x == 0) return
        val location = IntArray(2)
        runCatching { view.getLocationOnScreen(location) }
        params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        params.x = 0
        params.y = location[1]
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun moveToY(newY: Int) {
        val view = rootView ?: return
        val params = layoutParams ?: return
        val displayMetrics = appContext.resources.displayMetrics
        val maxY = (displayMetrics.heightPixels - view.height).coerceAtLeast(0)
        params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        params.x = 0
        params.y = newY.coerceIn(0, maxY)
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun saveCurrentPosition() {
        val params = layoutParams ?: return
        prefs.edit().remove(KEY_X).putInt(KEY_Y, params.y).apply()
    }

    private fun refreshUiState() {
        subtitleTextView?.setTextColor(selectedColor)
        subtitleTextView?.text = lastSubtitleText.ifBlank { "暂无字幕" }

        colorPickerLayout?.apply {
            visibility = if (!compactMode && colorPickerVisible) View.VISIBLE else View.GONE
            refreshSwatchSelection(this)
        }

        // 展开与收起始终复用同一个固定宽度窗口；只切换背景和控制区，避免字幕横向锚点变化。
        headerRow?.visibility = if (compactMode) View.GONE else View.VISIBLE
        dividerView?.visibility = if (compactMode) View.GONE else View.VISIBLE
        actionRow?.visibility = if (compactMode) View.GONE else View.VISIBLE

        val density = appContext.resources.displayMetrics.density
        val stableSubtitleVerticalPadding = (8f * density).roundToInt()
        val stableHorizontalPadding = (18f * density).roundToInt()

        // 字幕文字始终占用同一个固定宽度和同一个横向中心锚点。
        // 展开/收起只切换背景与控制区可见性；切换下一条字幕时也只覆盖 text，
        // 不允许 WRAP_CONTENT 重新测量窗口宽度，否则长短字幕会造成左右漂移。
        subtitleTextView?.apply {
            setPadding(0, stableSubtitleVerticalPadding, 0, stableSubtitleVerticalPadding)
            minWidth = 0
            maxWidth = overlayWidthPx - stableHorizontalPadding * 2
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        containerView?.apply {
            background = if (compactMode) null else buildPanelBackground(density)
            minimumWidth = overlayWidthPx
            setPadding(
                stableHorizontalPadding,
                0,
                stableHorizontalPadding,
                if (compactMode) 0 else (14f * density).roundToInt()
            )
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val root = rootView
        val params = layoutParams
        if (root != null && params != null && params.width != overlayWidthPx) {
            params.width = overlayWidthPx
            params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            params.x = 0
            runCatching { windowManager.updateViewLayout(root, params) }
        }

        lockButton?.apply {
            setImageResource(if (locked) R.drawable.ic_webicon_lock else R.drawable.ic_webicon_unlock)
            contentDescription = if (locked) "桌面字幕已锁定，点击解锁" else "桌面字幕未锁定，点击锁定"
            isSelected = locked
            alpha = if (locked) 1f else HEADER_ICON_INACTIVE_ALPHA
            setColorFilter(Color.WHITE)
        }

        colorButton?.apply {
            setImageResource(R.drawable.ic_webicon_edit)
            contentDescription = if (colorPickerVisible) "关闭桌面字幕颜色选择" else "选择桌面字幕颜色"
            alpha = if (colorPickerVisible) 1f else HEADER_ICON_INACTIVE_ALPHA
            setColorFilter(selectedColor)
        }

        closeButton?.apply {
            alpha = HEADER_ICON_INACTIVE_ALPHA
            setColorFilter(Color.WHITE)
        }

        playPauseButton?.setImageResource(if (isPlaying) R.drawable.ic_webicon_pause else R.drawable.ic_webicon_play)
    }

    private fun refreshSwatchSelection(container: LinearLayout) {
        val density = appContext.resources.displayMetrics.density
        for (i in 0 until container.childCount) {
            val row = container.getChildAt(i) as? LinearLayout ?: continue
            for (j in 0 until row.childCount) {
                val swatch = row.getChildAt(j)
                val color = swatch.tag as? Int ?: continue
                swatch.background = swatchDrawable(color, color == selectedColor, density)
            }
        }
    }

    private fun loadSavedColor(): Int {
        if (prefs.contains(KEY_COLOR_VALUE)) return prefs.getInt(KEY_COLOR_VALUE, Color.WHITE)
        val legacyIndex = prefs.getInt(KEY_COLOR_INDEX, 0).coerceIn(0, SUBTITLE_COLORS.lastIndex)
        return SUBTITLE_COLORS[legacyIndex]
    }

    private fun buildPanelBackground(density: Float): GradientDrawable {
        val isDark = (appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val bgColor = if (isDark) Color.argb(194, 22, 22, 22) else Color.argb(188, 70, 70, 70)
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 24f * density
            setColor(bgColor)
        }
    }

    private fun roundedDrawable(color: Int, radiusDp: Float, density: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * density
            setColor(color)
        }
    }

    private fun swatchDrawable(color: Int, selected: Boolean, density: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            setStroke(
                if (selected) (2.5f * density).roundToInt() else (1f * density).roundToInt(),
                if (selected) Color.WHITE else Color.argb(180, 255, 255, 255)
            )
        }
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    companion object {
        private const val PREF_NAME = "desktop_subtitle_overlay"
        private const val KEY_LOCKED = "locked"
        private const val KEY_COLOR_INDEX = "color_index"
        private const val KEY_COLOR_VALUE = "color_value"
        private const val KEY_COMPACT_MODE = "compact_mode"
        private const val KEY_X = "x"
        private const val KEY_Y = "y"

        const val ACTION_TOGGLE_PLAY = "togglePlay"
        const val ACTION_PREVIOUS = "previous"
        const val ACTION_NEXT = "next"
        const val ACTION_CLOSE = "close"
        private const val HEADER_ICON_INACTIVE_ALPHA = 0.82f
        private const val TAP_TIMEOUT_MS = 420L

        private val SUBTITLE_COLORS = intArrayOf(
            Color.WHITE,
            Color.rgb(255, 236, 120),
            Color.rgb(107, 232, 255),
            Color.rgb(155, 255, 172),
            Color.rgb(255, 164, 210),
            Color.rgb(255, 128, 128),
            Color.rgb(135, 170, 255),
            Color.rgb(196, 145, 255),
            Color.rgb(255, 185, 82),
            Color.rgb(190, 190, 190)
        )
    }
}
