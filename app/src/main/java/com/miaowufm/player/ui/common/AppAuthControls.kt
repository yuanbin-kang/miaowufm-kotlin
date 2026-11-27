package com.miaowufm.player.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import kotlin.math.abs

private val AuthLavender = Color(0xFF8D68FF)
private val AuthLavenderLight = Color(0xFFB99DFF)
private val AuthFieldBorderLight = Color(0xFFE8E8EE)
private val AuthTextSecondaryLight = Color(0xFF8C8C98)

/**
 * 认证页账号 / 邮箱登录方式切换。
 * 旧入口仍保留给其它认证场景；新版登录页主要通过底部“邮箱登录”入口切换。
 */
@MiaoWuUiStandard
@Composable
fun AppAuthLoginMethodSwitch(
    loginType: String,
    enabled: Boolean,
    onLoginTypeChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedPosition = if (loginType == "email") 1f else 0f
    val animatedSelectedPosition by animateFloatAsState(
        targetValue = selectedPosition,
        animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard),
        label = "auth-login-method-position"
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        AppAuthLoginMethodOption(
            title = "账号登录",
            activation = (1f - abs(animatedSelectedPosition - 0f)).coerceIn(0f, 1f),
            enabled = enabled,
            onClick = { onLoginTypeChange("account") },
            modifier = Modifier.weight(1f)
        )
        AppAuthLoginMethodOption(
            title = "邮箱登录",
            activation = (1f - abs(animatedSelectedPosition - 1f)).coerceIn(0f, 1f),
            enabled = enabled,
            onClick = { onLoginTypeChange("email") },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AppAuthLoginMethodOption(
    title: String,
    activation: Float,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .appSilentClickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (activation >= 0.5f) FontWeight.Bold else FontWeight.Medium,
            color = if (activation >= 0.5f) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.66f)
        )
        Spacer(Modifier.height(7.dp))
        Box(Modifier.width(28.dp).height(3.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .width(28.dp)
                    .height(3.dp)
                    .graphicsLayer {
                        scaleX = activation.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin.Center
                    }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

/**
 * 认证页输入框。视觉按当前登录/注册参考图定稿：
 * 白色/深色 Surface、20dp 圆角、细边框、紫色前置图标，支持右侧文字动作和密码显隐。
 */
@MiaoWuUiStandard
@Composable
fun AppAuthPillTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    @DrawableRes leadingIcon: Int,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    enabled: Boolean = true,
    outlinedWhenFocused: Boolean = false,
    trailingText: String? = null,
    onTrailingClick: (() -> Unit)? = null
) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val visuals = LocalMiaoWuBrandVisuals.current
    val containerColor = if (visuals.isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White
    val fieldBorder = if (visuals.isDark) {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f)
    } else {
        AuthFieldBorderLight
    }
    val textColor = MaterialTheme.colorScheme.onSurface
    val placeholderColor = if (visuals.isDark) {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.66f)
    } else {
        AuthTextSecondaryLight.copy(alpha = 0.78f)
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp),
        enabled = enabled,
        singleLine = true,
        shape = RoundedCornerShape(20.dp),
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = textColor,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp
        ),
        visualTransformation = if (password && !passwordVisible) PasswordVisualTransformation()
        else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = placeholderColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                iconRes = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(21.dp),
                tint = AuthLavender
            )
        },
        trailingIcon = when {
            password -> {
                {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .appSilentClickable(enabled = enabled) { passwordVisible = !passwordVisible },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            iconRes = if (passwordVisible) MiaoWuIcons.VisibilityOff else MiaoWuIcons.Visibility,
                            contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f)
                        )
                    }
                }
            }
            !trailingText.isNullOrBlank() -> {
                {
                    Text(
                        text = trailingText,
                        modifier = Modifier
                            .appSilentClickable(enabled = enabled && onTrailingClick != null) { onTrailingClick?.invoke() }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuthLavender,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
            else -> null
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
            disabledContainerColor = containerColor.copy(alpha = 0.72f),
            focusedBorderColor = if (outlinedWhenFocused) AuthLavender.copy(alpha = 0.72f) else fieldBorder,
            unfocusedBorderColor = fieldBorder,
            disabledBorderColor = fieldBorder.copy(alpha = 0.60f),
            cursorColor = AuthLavender,
            focusedTextColor = textColor,
            unfocusedTextColor = textColor
        )
    )
}

/** 认证页主按钮：参考图中的低饱和紫色横向渐变、20dp 圆角、56dp 高度。 */
@MiaoWuUiStandard
@Composable
fun AppAuthPrimaryPillButton(
    text: String,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    val active = enabled && !loading
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(
                if (enabled) {
                    Brush.horizontalGradient(listOf(AuthLavender, AuthLavenderLight))
                } else {
                    Brush.horizontalGradient(
                        listOf(AuthLavender.copy(alpha = 0.40f), AuthLavenderLight.copy(alpha = 0.40f))
                    )
                }
            )
            .then(if (active) Modifier.appSilentClickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (loading) "处理中…" else text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = if (enabled) 1f else 0.72f)
        )
    }
}

/** 参考图底部“其他登录方式”的圆形入口。 */
@MiaoWuUiStandard
@Composable
fun AppAuthQuickMethod(
    @DrawableRes iconRes: Int,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visuals = LocalMiaoWuBrandVisuals.current
    val alpha = if (enabled) 1f else 0.38f
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier
                .size(54.dp)
                .then(if (enabled) Modifier.appSilentClickable(onClick = onClick) else Modifier),
            shape = CircleShape,
            color = if (visuals.isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White,
            border = BorderStroke(
                1.dp,
                if (visuals.isDark) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.60f)
                else AuthFieldBorderLight
            ),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    iconRes = iconRes,
                    contentDescription = label,
                    modifier = Modifier.size(23.dp),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.84f * alpha),
            fontWeight = FontWeight.Normal,
            maxLines = 1
        )
    }
}

/** 兼容旧调用的本机免密入口。 */
@MiaoWuUiStandard
@Composable
fun AppAuthDeviceQuickLogin(
    enabled: Boolean,
    disabledReason: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppAuthQuickMethod(
            iconRes = MiaoWuIcons.Device,
            label = "本机免密登录",
            enabled = enabled,
            onClick = onClick
        )
        if (!enabled && disabledReason.isNotBlank()) {
            Text(
                text = disabledReason,
                modifier = Modifier
                    .padding(top = 5.dp)
                    .widthIn(max = 150.dp),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 注册页左上角返回登录按钮，保持参考图的无底色白色细箭头。 */
@MiaoWuUiStandard
@Composable
fun AppAuthBackButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .appSilentClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            iconRes = MiaoWuIcons.Back,
            contentDescription = "返回登录",
            modifier = Modifier.size(23.dp),
            tint = Color.White.copy(alpha = if (enabled) 0.96f else 0.46f)
        )
    }
}
