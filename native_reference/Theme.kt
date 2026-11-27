package com.miaowufm.player.ui

import android.app.ActivityManager
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.LocalRippleTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material.ripple.RippleTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miaowufm.player.ui.common.MiaoWuUiStandard

/**
 * 喵呜FM 主题体系。
 *
 * 设计目标：
 * 1. 采用经过完整校准的品牌主题预设，确保控件、插图和商业化页面保持一致。
 * 2. 通过统一派生规则生成容器、渐变、光晕与独立夜间版，避免业务页面硬编码颜色。
 * 3. 错误、成功、警告、VIP 等语义色固定，防止主题切换破坏信息含义。
 */
object MiaoWuPalette {
    // 默认品牌主题：经典红。紫色仍作为“紫罗兰”预设保留。
    val DefaultSeed = Color(0xFFE53935)
    val DefaultAccent = Color(0xFFFF7A82)

    val DangerRed = Color(0xFFE53935)
    val SuccessGreen = Color(0xFF45D98A)
    val WarningOrange = Color(0xFFFFB45B)
    val VipGold = Color(0xFFFFD166)
    val CertifiedBlue = Color(0xFF6DA8FF)

    val LightInk = Color(0xFF181725)
    val LightMuted = Color(0xFF6F6D7D)
    // 浅色模式统一采用“浅灰页面 + 白色前景控件”的层级。
    val LightPage = Color(0xFFF7F7F9)
    val LightCard = Color(0xFFFFFFFF)
    val LightDivider = Color(0xFFE9E8F1)

    val DarkPage = Color(0xFF121212)
    val DarkPageRaised = DarkPage
    val DarkCard = DarkPage
    val DarkCardRaised = Color(0xFF202024)
    val DarkInk = Color(0xFFF5F4FF)
    val DarkMuted = Color(0xFFB6B3C8)
    val DarkDivider = Color(0xFF34343A)

    // 兼容旧业务命名，旧页面会自动获得新主题体系，而不是继续维护第二套颜色。
    val Coral = DefaultSeed
    val CoralPressed = Color(0xFFC45563)
    val CoralSoft = Color(0xFFFCE7EA)
    val CoralMist = Color(0xFFFFF7F8)
    val Peach = DefaultAccent
    val Cocoa = LightInk
    val Page = LightPage
    val PageTop = Color.White
    val Panel = LightCard
    val PanelDeep = Color(0xFFF2F1FA)
    val Card = LightCard
    val CardMuted = Color(0xFFF2F1F8)
    val Chip = Color(0xFFEFEEF7)
    val Divider = LightDivider
    val Ink = LightInk
    val TextMuted = LightMuted
    val SoftBlue = Color(0xFFF0F3FF)
    val Pink = DefaultSeed
    val PinkDark = CoralPressed
    val PinkDeep = LightInk
    val PinkSoft = CoralSoft
    val PinkUltraSoft = CoralMist
    val Cream = LightCard
    val Mint = DefaultSeed
    val MintDark = CoralPressed
    val MintSoft = Chip
    val MintUltraSoft = CardMuted
}

data class MiaoWuThemeColorOption(
    val id: String,
    val label: String,
    val light: Color,
    val dark: Color = light,
    val darkContainer: Color
)

const val MIAOWU_DEFAULT_THEME_COLOR_ID = "classic_red"
const val MIAOWU_THEME_COLOR_ARGB_KEY = "theme_color_argb"
const val MIAOWU_THEME_COLOR_ID_KEY = "theme_color_id"

/** Keeps the window shown before Compose consistent with the user's in-app theme choice. */
fun miaowuUsesDarkTheme(context: Context): Boolean {
    val mode = context.getSharedPreferences("miaowu_settings", Context.MODE_PRIVATE)
        .getString("theme_mode", "浅色")
        ?: "浅色"
    return when (mode) {
        "深色" -> true
        "跟随系统" -> context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        else -> false
    }
}

/** Persists the same choice for Android's launch-window resource resolution on Android 12+. */
fun syncMiaoWuLaunchNightMode(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val mode = context.getSharedPreferences("miaowu_settings", Context.MODE_PRIVATE)
        .getString("theme_mode", "浅色")
        ?: "浅色"
    val systemMode = context.getSystemService(UiModeManager::class.java) ?: return
    systemMode.setApplicationNightMode(
        when (mode) {
            "深色" -> UiModeManager.MODE_NIGHT_YES
            "浅色" -> UiModeManager.MODE_NIGHT_NO
            else -> UiModeManager.MODE_NIGHT_AUTO
        }
    )
}

/**
 * 经过完整视觉校准的品牌主题预设。
 *
 * 不再允许任意自由取色，避免控件、插图、会员视觉和状态层级被不受控颜色破坏。
 * 每套主题都同时定义浅色主色、夜间高亮色和夜间容器色。
 */
val MiaoWuThemeColorOptions = listOf(
    MiaoWuThemeColorOption(
        id = "classic_red",
        label = "经典红",
        light = Color(0xFFE53935),
        dark = Color(0xFFFF6B72),
        darkContainer = Color(0xFF5A2024)
    ),
    MiaoWuThemeColorOption(
        id = "sakura_pink",
        label = "樱花粉",
        light = Color(0xFFE42C63),
        dark = Color(0xFFFF5B8C),
        darkContainer = Color(0xFF5C1B33)
    ),
    MiaoWuThemeColorOption(
        id = "violet",
        label = "紫罗兰",
        light = Color(0xFF915AF6),
        dark = Color(0xFFB995FF),
        darkContainer = Color(0xFF38265F)
    ),
    MiaoWuThemeColorOption(
        id = "sea_salt_blue",
        label = "海盐蓝",
        light = Color(0xFF3F8EE8),
        dark = Color(0xFF70B4FF),
        darkContainer = Color(0xFF1D426A)
    ),
    MiaoWuThemeColorOption(
        id = "mint_green",
        label = "薄荷绿",
        light = Color(0xFF3F9142),
        dark = Color(0xFF71C874),
        darkContainer = Color(0xFF234A26)
    ),
    MiaoWuThemeColorOption(
        id = "warm_orange",
        label = "暖橙色",
        light = Color(0xFFF07A16),
        dark = Color(0xFFFFA14D),
        darkContainer = Color(0xFF5A3517)
    ),
    MiaoWuThemeColorOption(
        id = "moon_white",
        label = "月光白",
        light = Color(0xFFA4A4AE),
        dark = Color(0xFFF2F2F5),
        darkContainer = Color(0xFF34343A)
    ),
    MiaoWuThemeColorOption(
        id = "obsidian_black",
        label = "曜石黑",
        light = Color(0xFF242429),
        dark = Color(0xFFE8E8ED),
        darkContainer = Color(0xFF29292E)
    )
)

fun miaoWuThemeColorOption(id: String?): MiaoWuThemeColorOption {
    val raw = id?.trim()?.lowercase().orEmpty()
    val normalized = when (raw) {
        "miaowu_rose", "night_rose" -> "classic_red"
        "mist_mauve" -> "violet"
        "cream_dawn" -> "sea_salt_blue"
        "jade_green" -> "mint_green"
        "amber_orange" -> "warm_orange"
        else -> raw
    }
    return MiaoWuThemeColorOptions.firstOrNull { it.id == normalized }
        ?: MiaoWuThemeColorOptions.first { it.id == MIAOWU_DEFAULT_THEME_COLOR_ID }
}

fun miaoWuThemeColorLabel(id: String?): String = miaoWuThemeColorOption(id).label

fun miaoWuThemeSeedFromPreferences(context: Context): Color {
    val preferences = context.getSharedPreferences("miaowu_settings", Context.MODE_PRIVATE)
    val savedId = preferences.getString(MIAOWU_THEME_COLOR_ID_KEY, null)
    if (!savedId.isNullOrBlank()) return miaoWuThemeColorOption(savedId).light

    // 兼容旧版保存的自由取色值，并一次性迁移到最接近的、经过校准的主题预设。
    val legacyArgb = if (preferences.contains(MIAOWU_THEME_COLOR_ARGB_KEY)) {
        preferences.getLong(MIAOWU_THEME_COLOR_ARGB_KEY, MiaoWuPalette.DefaultSeed.toArgbLong())
    } else null
    val migrated = legacyArgb
        ?.let { nearestMiaoWuThemeOption(Color(it.toULong())) }
        ?: miaoWuThemeColorOption(MIAOWU_DEFAULT_THEME_COLOR_ID)
    preferences.edit()
        .remove(MIAOWU_THEME_COLOR_ARGB_KEY)
        .putString(MIAOWU_THEME_COLOR_ID_KEY, migrated.id)
        .apply()
    return migrated.light
}

fun saveMiaoWuThemeSeed(context: Context, color: Color) {
    val option = nearestMiaoWuThemeOption(color)
    context.getSharedPreferences("miaowu_settings", Context.MODE_PRIVATE)
        .edit()
        .remove(MIAOWU_THEME_COLOR_ARGB_KEY)
        .putString(MIAOWU_THEME_COLOR_ID_KEY, option.id)
        .apply()
}

private fun nearestMiaoWuThemeOption(color: Color): MiaoWuThemeColorOption {
    fun distance(candidate: Color): Float {
        val dr = candidate.red - color.red
        val dg = candidate.green - color.green
        val db = candidate.blue - color.blue
        return dr * dr + dg * dg + db * db
    }
    return MiaoWuThemeColorOptions.minByOrNull { distance(it.light) }
        ?: MiaoWuThemeColorOptions.first()
}

private fun Color.toArgbLong(): Long {
    val a = (alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
    val r = (red * 255f + 0.5f).toInt().coerceIn(0, 255)
    val g = (green * 255f + 0.5f).toInt().coerceIn(0, 255)
    val b = (blue * 255f + 0.5f).toInt().coerceIn(0, 255)
    return ((a.toLong() shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
}

private fun Color.mix(other: Color, ratio: Float): Color {
    val t = ratio.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * t,
        green = green + (other.green - green) * t,
        blue = blue + (other.blue - blue) * t,
        alpha = alpha + (other.alpha - alpha) * t
    )
}

private fun readableOn(color: Color): Color = if (color.luminance() > 0.48f) Color(0xFF11111A) else Color.White

@Immutable
data class MiaoWuBrandVisuals(
    val seed: Color,
    val accent: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
    val glow: Color,
    val success: Color = MiaoWuPalette.SuccessGreen,
    val warning: Color = MiaoWuPalette.WarningOrange,
    val vip: Color = MiaoWuPalette.VipGold,
    val certified: Color = MiaoWuPalette.CertifiedBlue,
    val isDark: Boolean
)

val LocalMiaoWuBrandVisuals = staticCompositionLocalOf {
    MiaoWuBrandVisuals(
        seed = MiaoWuPalette.DefaultSeed,
        accent = MiaoWuPalette.DefaultAccent,
        gradientStart = MiaoWuPalette.DefaultSeed,
        gradientEnd = MiaoWuPalette.DefaultAccent,
        glow = MiaoWuPalette.DefaultSeed.copy(alpha = 0.28f),
        isDark = false
    )
}

val LocalMiaoWuThemeColorId = staticCompositionLocalOf { MIAOWU_DEFAULT_THEME_COLOR_ID }

/** 低内存设备或系统关闭动画时停用持续氛围动画；必要交互反馈仍保留。 */
val LocalMiaoWuAmbientMotionEnabled = staticCompositionLocalOf { true }

private fun buildLightScheme(seed: Color): Pair<ColorScheme, MiaoWuBrandVisuals> {
    // 辅助色只调整同一主色的明度，不混入固定粉色，保证整个品牌视觉忠实跟随精选主题。
    val accent = if (seed.luminance() > 0.55f) seed.mix(Color.Black, 0.30f) else seed.mix(Color.White, 0.46f)
    val primaryContainer = Color(0xFFF1EAFE)
    val secondary = accent.mix(MiaoWuPalette.LightInk, 0.12f)
    val secondaryContainer = Color(0xFFF1F1F4)
    val pageTint = MiaoWuPalette.LightPage
    val scheme = lightColorScheme(
        primary = seed,
        onPrimary = readableOn(seed),
        primaryContainer = primaryContainer,
        onPrimaryContainer = seed.mix(MiaoWuPalette.LightInk, 0.64f),
        secondary = secondary,
        onSecondary = readableOn(secondary),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = accent.mix(MiaoWuPalette.LightInk, 0.68f),
        tertiary = MiaoWuPalette.WarningOrange,
        onTertiary = Color(0xFF4A2B00),
        tertiaryContainer = Color(0xFFFFF0DC),
        onTertiaryContainer = Color(0xFFA85A00),
        error = MiaoWuPalette.DangerRed,
        onError = Color.White,
        errorContainer = Color(0xFFFFE7EA),
        onErrorContainer = Color(0xFFC62828),
        background = pageTint,
        onBackground = MiaoWuPalette.LightInk,
        surface = MiaoWuPalette.LightCard,
        onSurface = MiaoWuPalette.LightInk,
        surfaceVariant = secondaryContainer,
        onSurfaceVariant = MiaoWuPalette.LightMuted,
        surfaceTint = Color.Transparent,
        surfaceBright = Color.White,
        surfaceDim = Color(0xFFE8E8EC),
        surfaceContainer = MiaoWuPalette.LightCard,
        surfaceContainerHigh = Color(0xFFF0F0F3),
        surfaceContainerHighest = Color(0xFFE7E7EC),
        // 普通前景卡片保持白色；标签、按钮、剧集卡等小型中性控件单独使用
        // secondaryContainer / surfaceVariant / surfaceContainerHigh 灰阶。
        surfaceContainerLow = MiaoWuPalette.LightCard,
        surfaceContainerLowest = MiaoWuPalette.LightCard,
        outline = Color(0xFF767680),
        outlineVariant = Color(0xFFD4D4DA),
        inverseSurface = Color(0xFF272634),
        inverseOnSurface = Color(0xFFF7F6FF),
        inversePrimary = seed.mix(Color.White, 0.28f),
        scrim = Color(0x99000000)
    )
    val visuals = MiaoWuBrandVisuals(
        seed = seed,
        accent = accent,
        gradientStart = seed.mix(Color.Black, 0.08f),
        gradientEnd = accent,
        glow = seed.copy(alpha = 0.25f),
        isDark = false
    )
    return scheme to visuals
}

private fun buildDarkScheme(seed: Color): Pair<ColorScheme, MiaoWuBrandVisuals> {
    // 夜间版不是浅色方案的简单反色，而是独立的“星夜舞台”视觉层级。
    val brightSeed = seed.mix(Color.White, 0.18f)
    val accent = seed.mix(Color.White, 0.52f)
    val primaryContainer = Color(0xFF28282C)
    val scheme = darkColorScheme(
        primary = brightSeed,
        onPrimary = readableOn(brightSeed),
        primaryContainer = primaryContainer,
        onPrimaryContainer = Color(0xFFF6F4FF),
        secondary = accent,
        onSecondary = readableOn(accent),
        secondaryContainer = Color(0xFF28282C),
        onSecondaryContainer = Color(0xFFFFF2F8),
        tertiary = Color(0xFFFFC36D),
        onTertiary = Color(0xFF3B2300),
        tertiaryContainer = Color(0xFF5C3A0A),
        onTertiaryContainer = Color(0xFFFFE9C5),
        error = Color(0xFFFF5252),
        onError = Color.White,
        errorContainer = Color(0xFF61202A),
        onErrorContainer = Color(0xFFFF6B6B),
        background = MiaoWuPalette.DarkPage,
        onBackground = MiaoWuPalette.DarkInk,
        surface = MiaoWuPalette.DarkCard,
        onSurface = MiaoWuPalette.DarkInk,
        // 深色模式的中性色阶刻意拉开明度差：只调整原本就不同的颜色层级，
        // 所有复用同一 ColorScheme token 的控件仍保持完全一致，避免同类卡片出现新的色差。
        surfaceVariant = Color(0xFF303035),
        onSurfaceVariant = MiaoWuPalette.DarkMuted,
        surfaceTint = Color.Transparent,
        surfaceBright = Color(0xFF3A3A40),
        surfaceDim = Color(0xFF08080A),
        surfaceContainer = Color(0xFF222225),
        surfaceContainerHigh = Color(0xFF29292D),
        surfaceContainerHighest = Color(0xFF343439),
        surfaceContainerLow = Color(0xFF1A1A1D),
        surfaceContainerLowest = Color(0xFF070709),
        outline = Color(0xFF8A8A92),
        outlineVariant = Color(0xFF35353B),
        inverseSurface = Color(0xFFF1F0FA),
        inverseOnSurface = Color(0xFF242331),
        inversePrimary = seed,
        scrim = Color(0xCC000000)
    )
    val visuals = MiaoWuBrandVisuals(
        seed = brightSeed,
        accent = accent,
        gradientStart = seed.mix(Color(0xFF171027), 0.30f),
        gradientEnd = accent.mix(Color(0xFF0B0B18), 0.55f),
        glow = brightSeed.copy(alpha = 0.34f),
        isDark = true
    )
    return scheme to visuals
}

@MiaoWuUiStandard
private val MiaoWuShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

private val BodyFontFamily = FontFamily.SansSerif
private val BrandTitleFontFamily = FontFamily.SansSerif

private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = BrandTitleFontFamily, fontWeight = FontWeight.Black, fontSize = 48.sp, lineHeight = 56.sp, letterSpacing = (-0.8).sp),
    displayMedium = TextStyle(fontFamily = BrandTitleFontFamily, fontWeight = FontWeight.Black, fontSize = 40.sp, lineHeight = 48.sp, letterSpacing = (-0.5).sp),
    displaySmall = TextStyle(fontFamily = BrandTitleFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 42.sp),
    headlineLarge = TextStyle(fontFamily = BrandTitleFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = BrandTitleFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 34.sp),
    headlineSmall = TextStyle(fontFamily = BrandTitleFontFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = BrandTitleFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = BrandTitleFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = BrandTitleFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 21.sp),
    bodyLarge = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp)
)

@Suppress("DEPRECATION")
private object MiaoWuNoRippleTheme : RippleTheme {
    @Composable
    override fun defaultColor(): Color = Color.Transparent

    @Composable
    override fun rippleAlpha(): RippleAlpha = RippleAlpha(
        pressedAlpha = 0f,
        focusedAlpha = 0f,
        draggedAlpha = 0f,
        hoveredAlpha = 0f
    )
}

@Composable
fun MiaoWuFMTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("miaowu_settings", Context.MODE_PRIVATE) }
    var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", "浅色") ?: "浅色") }
    var themeSeed by remember { mutableStateOf(miaoWuThemeSeedFromPreferences(context)) }
    var themeColorId by remember {
        mutableStateOf(miaoWuThemeColorOption(prefs.getString(MIAOWU_THEME_COLOR_ID_KEY, null)).id)
    }

    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                "theme_mode" -> themeMode = prefs.getString("theme_mode", "浅色") ?: "浅色"
                MIAOWU_THEME_COLOR_ARGB_KEY, MIAOWU_THEME_COLOR_ID_KEY -> {
                    themeSeed = miaoWuThemeSeedFromPreferences(context)
                    themeColorId = miaoWuThemeColorOption(prefs.getString(MIAOWU_THEME_COLOR_ID_KEY, null)).id
                }
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    val useDarkTheme = when (themeMode) {
        "深色" -> true
        "跟随系统" -> darkTheme
        else -> false
    }
    val (colorScheme, visuals) = remember(themeSeed, useDarkTheme) {
        if (useDarkTheme) buildDarkScheme(themeSeed) else buildLightScheme(themeSeed)
    }
    val ambientMotionEnabled = remember(context) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val hasEnoughMemory = activityManager?.let { !it.isLowRamDevice && it.memoryClass >= 192 } ?: true
        val systemAnimationsEnabled = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        }.getOrDefault(true)
        hasEnoughMemory && systemAnimationsEnabled
    }

    @Suppress("DEPRECATION")
    CompositionLocalProvider(
        LocalRippleTheme provides MiaoWuNoRippleTheme,
        LocalMiaoWuBrandVisuals provides visuals,
        LocalMiaoWuThemeColorId provides themeColorId,
        LocalMiaoWuAmbientMotionEnabled provides ambientMotionEnabled
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = MiaoWuShapes,
            content = content
        )
    }
}
