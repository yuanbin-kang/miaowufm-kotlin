package com.miaowufm.player.ui.profile

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miaowufm.player.R
import com.miaowufm.player.data.model.AccountRuleConfig
import com.miaowufm.player.ui.LocalGlobalSnackbarHost
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import com.miaowufm.player.ui.common.AppAlertDialog
import com.miaowufm.player.ui.common.AppAuthLoginMethodSwitch
import com.miaowufm.player.ui.common.AppDialogButtonRow
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppSingleLineActionButton
import com.miaowufm.player.ui.common.AppToast
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.appSilentClickable

private val AuthControlHeight = 52.dp
private val AuthControlGap = 8.dp

@Composable
internal fun CloudLoginExperiencePage(
    isLoading: Boolean,
    oldDeviceLoginEnabled: Boolean,
    oldDeviceLoginDisabledReason: String,
    onBack: () -> Unit,
    onLogin: (String, String, String) -> Unit,
    onDeviceLogin: (String) -> Unit,
    onOpenRegister: () -> Unit,
    onOpenPasswordReset: () -> Unit,
    onOpenUserAgreement: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    var account by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var loginType by rememberSaveable { mutableStateOf("account") }
    var agreementAccepted by rememberSaveable { mutableStateOf(true) }
    var agreementPromptVisible by rememberSaveable { mutableStateOf(false) }

    if (agreementPromptVisible) AuthAgreementPrompt { agreementPromptVisible = false }

    AuthPage(
        title = "登录喵呜FM",
        onBack = onBack,
        footer = {
            AuthLinkRow("还没有账号？", "立即注册", !isLoading, onOpenRegister)
        }
    ) {
        AppAuthLoginMethodSwitch(
            loginType = loginType,
            enabled = !isLoading,
            onLoginTypeChange = { selected ->
                loginType = selected
                account = ""
            },
            modifier = Modifier.height(AuthControlHeight)
        )
        AuthInput(
            value = account,
            onValueChange = { account = it },
            leading = if (loginType == "email") "邮箱" else "账号",
            placeholder = if (loginType == "email") "请输入邮箱" else "请输入账号",
            enabled = !isLoading,
            keyboardType = if (loginType == "email") KeyboardType.Email else KeyboardType.Text
        )
        AuthPasswordInput(
            value = password,
            onValueChange = { password = it },
            enabled = !isLoading,
            leading = "密码",
            trailing = "找回密码",
            onTrailingClick = onOpenPasswordReset
        )
        AuthPrimaryButton(
            text = if (isLoading) "正在登录…" else "登录",
            enabled = !isLoading && account.isNotBlank() && password.isNotBlank(),
            onClick = {
                if (agreementAccepted) onLogin(account, password, loginType)
                else agreementPromptVisible = true
            }
        )
        AuthSecondaryButton(
            text = "本机免密登录",
            // 入口始终保留；设备能力关闭时置灰，并显示具体原因。
            enabled = oldDeviceLoginEnabled && !isLoading
        ) {
            if (agreementAccepted) onDeviceLogin("") else agreementPromptVisible = true
        }
        if (!oldDeviceLoginEnabled && oldDeviceLoginDisabledReason.isNotBlank()) {
                Text(
                    oldDeviceLoginDisabledReason,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
                )
            }
        AuthAgreement(
            agreementAccepted,
            !isLoading,
            { agreementAccepted = it },
            onOpenUserAgreement,
            onOpenPrivacyPolicy
        )
    }
}

@Composable
internal fun CloudRegisterExperiencePage(
    isLoading: Boolean,
    pendingInviteCode: String,
    accountRule: AccountRuleConfig,
    onRegister: (String, String, String, String) -> Unit,
    onOpenLogin: () -> Unit,
    onOpenUserAgreement: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    var account by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var nickname by rememberSaveable { mutableStateOf("") }
    var inviteCode by rememberSaveable { mutableStateOf(pendingInviteCode) }
    var agreementAccepted by rememberSaveable { mutableStateOf(true) }
    var agreementPromptVisible by rememberSaveable { mutableStateOf(false) }
    val mismatch = confirmPassword.isNotBlank() && password != confirmPassword
    val toastScope = rememberCoroutineScope()
    val toastHost = LocalGlobalSnackbarHost.current

    if (agreementPromptVisible) AuthAgreementPrompt { agreementPromptVisible = false }

    AuthPage(
        title = "创建喵呜FM账号",
        onBack = onOpenLogin,
        footer = {
            AuthLinkRow("已有账号？", "立即登录", !isLoading, onOpenLogin)
        }
    ) {
        AuthInput(
            value = account,
            onValueChange = { value ->
                account = if (accountRule.enabled) {
                    value.filter(Char::isLetterOrDigit).take(32).lowercase()
                } else {
                    value.take(32)
                }
            },
            leading = "账号",
            placeholder = if (accountRule.enabled) "3-32位数字或字母" else "请输入登录账号",
            enabled = !isLoading
        )
        AuthPasswordInput(password, { password = it }, !isLoading, leading = "密码")
        AuthPasswordInput(
            confirmPassword,
            { confirmPassword = it },
            !isLoading,
            leading = "确认",
            placeholder = "再次输入密码"
        )
        AuthInput(nickname, { nickname = it.take(24) }, "昵称", "选填", !isLoading)
        AuthInput(
            inviteCode,
            { inviteCode = it.filter(Char::isLetterOrDigit).take(8).uppercase() },
            "邀请码",
            "选填",
            !isLoading
        )
        AuthAgreement(
            agreementAccepted,
            !isLoading,
            { agreementAccepted = it },
            onOpenUserAgreement,
            onOpenPrivacyPolicy
        )
        AuthPrimaryButton(
            text = if (isLoading) "正在注册…" else "注册",
            enabled = !isLoading && account.isNotBlank() && password.isNotBlank() && confirmPassword.isNotBlank(),
            onClick = {
                when {
                    mismatch -> AppToast.show(toastHost, toastScope, "两次输入的密码不一致")
                    agreementAccepted -> onRegister(account, password, nickname, inviteCode)
                    else -> agreementPromptVisible = true
                }
            }
        )
    }
}

@Composable
private fun AuthPage(
    title: String,
    onBack: () -> Unit,
    mergeFooterIntoContent: Boolean = false,
    footer: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val visuals = LocalMiaoWuBrandVisuals.current
    var foregroundContentHeight by remember { mutableStateOf(0) }

    Box(Modifier.fillMaxSize().background(scheme.background)) {
        AuthCoverHero(onBack = onBack)
        // 先把封面洗浅、压低饱和度，再叠加前景渐变和控件，避免两层视觉抢焦点。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(446.dp)
                .background(Color.White.copy(alpha = if (visuals.isDark) 0.12f else 0.26f))
        )
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val contentHeightDp = with(LocalDensity.current) { foregroundContentHeight.toDp() }
            val topOffset = if (foregroundContentHeight == 0) {
                318.dp
            } else {
                maxOf(0.dp, minOf(318.dp, maxHeight - contentHeightDp))
            }
            val foregroundShift = topOffset - 318.dp
            // 前景上移后把实体底色向下延伸，避免底部露出封面浅色遮罩。
            val foregroundPageHeight = maxHeight - foregroundShift
            // 封面是独立背景；渐变与登录/注册控件同属前景页面，整体同步上移。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // Keep the shifted foreground fill extending to the viewport bottom.
                    .requiredHeight(foregroundPageHeight)
                    .offset(y = foregroundShift)
            ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(418.dp)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to scheme.background.copy(alpha = if (visuals.isDark) 0.025f else 0.018f),
                                0.14f to scheme.background.copy(alpha = if (visuals.isDark) 0.045f else 0.035f),
                                0.28f to scheme.background.copy(alpha = if (visuals.isDark) 0.085f else 0.070f),
                                0.42f to scheme.background.copy(alpha = if (visuals.isDark) 0.16f else 0.14f),
                                0.54f to scheme.background.copy(alpha = if (visuals.isDark) 0.28f else 0.24f),
                                0.62f to scheme.background.copy(alpha = if (visuals.isDark) 0.42f else 0.38f),
                                0.70f to scheme.background.copy(alpha = if (visuals.isDark) 0.56f else 0.52f),
                                0.80f to scheme.background.copy(alpha = if (visuals.isDark) 0.72f else 0.68f),
                                0.90f to scheme.background.copy(alpha = 0.86f),
                                0.96f to scheme.background.copy(alpha = 0.95f),
                                1f to scheme.background
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 418.dp)
                    .background(scheme.background)
            )
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .offset(y = 318.dp)
                        .onSizeChanged { foregroundContentHeight = it.height },
                ) {
                    if (mergeFooterIntoContent) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .padding(top = 6.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(AuthControlGap),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = title,
                                color = scheme.onBackground,
                                fontSize = 22.sp,
                                lineHeight = 28.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            content()
                            footer()
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .padding(top = 6.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(AuthControlGap),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = title,
                                color = scheme.onBackground,
                                fontSize = 22.sp,
                                lineHeight = 28.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            content()
                        }
                        Spacer(Modifier.height(AuthControlGap))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .heightIn(min = AuthControlHeight),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            content = footer
                        )
                    }
                    Spacer(Modifier.height(AuthControlGap))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.auth_footer_story_art),
                            contentDescription = "好故事值得被听见",
                            modifier = Modifier
                                .requiredWidth(210.dp)
                                .requiredHeight(46.dp),
                            contentScale = ContentScale.Fit,
                            colorFilter = ColorFilter.tint(scheme.onSurfaceVariant.copy(alpha = 0.58f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthCoverHero(onBack: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val visuals = LocalMiaoWuBrandVisuals.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(446.dp)
            .clipToBounds()
    ) {
        AuthCoverRow(
            tiles = listOf(
                AuthHeroTile.Image(R.drawable.auth_cover_poyun),
                AuthHeroTile.Image(R.drawable.auth_cover_modu),
                AuthHeroTile.Image(R.drawable.auth_cover_saye),
                AuthHeroTile.Image(R.drawable.auth_cover_panguan),
                AuthHeroTile.Image(R.drawable.auth_cover_moumou),
                AuthHeroTile.Image(R.drawable.auth_cover_tianguan),
                AuthHeroTile.Image(R.drawable.auth_cover_awm),
                AuthHeroTile.Image(R.drawable.auth_cover_renyu)
            ),
            moveLeft = true,
            durationMillis = 52000,
            phaseOffsetDp = 34,
            modifier = Modifier.offset(y = 4.dp)
        )
        AuthCoverRow(
            tiles = listOf(
                AuthHeroTile.Image(R.drawable.auth_cover_fog),
                AuthHeroTile.Image(R.drawable.auth_cover_jiangjinjiu),
                AuthHeroTile.Image(R.drawable.auth_cover_gaokao),
                AuthHeroTile.Image(R.drawable.auth_cover_suiyutouzhu),
                AuthHeroTile.Image(R.drawable.auth_cover_tunhai),
                AuthHeroTile.Image(R.drawable.auth_cover_heiyueguang),
                AuthHeroTile.Image(R.drawable.auth_cover_quanzhigaoshou),
                AuthHeroTile.Image(R.drawable.auth_cover_weizhuangxuezha)
            ),
            moveLeft = false,
            durationMillis = 56000,
            phaseOffsetDp = 86,
            modifier = Modifier.offset(y = 114.dp)
        )
        AuthCoverRow(
            tiles = listOf(
                AuthHeroTile.Image(R.drawable.auth_cover_yingye),
                AuthHeroTile.Image(R.drawable.auth_cover_cancipin),
                AuthHeroTile.Image(R.drawable.auth_cover_shuangcheng),
                AuthHeroTile.Image(R.drawable.auth_cover_fangxuedengwo),
                AuthHeroTile.Image(R.drawable.auth_cover_diaoxiansheng),
                AuthHeroTile.Image(R.drawable.auth_cover_qingkuang),
                AuthHeroTile.Image(R.drawable.auth_cover_xinxinsu),
                AuthHeroTile.Image(R.drawable.auth_cover_guomen)
            ),
            moveLeft = true,
            durationMillis = 50000,
            phaseOffsetDp = 50,
            modifier = Modifier.offset(y = 224.dp)
        )
        AuthCoverRow(
            tiles = listOf(
                AuthHeroTile.Image(R.drawable.auth_cover_liuyao),
                AuthHeroTile.Image(R.drawable.auth_cover_woxingrangwolai),
                AuthHeroTile.Image(R.drawable.auth_cover_qianqiu),
                AuthHeroTile.Image(R.drawable.auth_cover_renshe),
                AuthHeroTile.Image(R.drawable.auth_cover_huangjintai),
                AuthHeroTile.Image(R.drawable.auth_cover_yijilvshi),
                AuthHeroTile.Image(R.drawable.auth_cover_diqiushangxian),
                AuthHeroTile.Image(R.drawable.auth_cover_modaozushi)
            ),
            moveLeft = false,
            durationMillis = 60000,
            phaseOffsetDp = 104,
            modifier = Modifier.offset(y = 334.dp)
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(scheme.background.copy(alpha = if (visuals.isDark) 0.12f else 0.08f))
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to scheme.background.copy(alpha = if (visuals.isDark) 0.03f else 0.025f),
                            0.55f to scheme.background.copy(alpha = if (visuals.isDark) 0.05f else 0.04f),
                            0.72f to scheme.background.copy(alpha = if (visuals.isDark) 0.08f else 0.07f),
                            1f to scheme.background.copy(alpha = if (visuals.isDark) 0.16f else 0.13f)
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 12.dp, top = 8.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(scheme.surface.copy(alpha = if (visuals.isDark) 0.76f else 0.84f))
                .appSilentClickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                iconRes = MiaoWuIcons.Back,
                contentDescription = "返回",
                modifier = Modifier.size(21.dp),
                tint = scheme.onSurface.copy(alpha = 0.88f)
            )
        }
    }
}

private sealed interface AuthHeroTile {
    data class Image(@DrawableRes val resId: Int) : AuthHeroTile
}

private const val AuthCoverTileSizeDp = 94
private const val AuthCoverTrackHeightDp = 108
private const val AuthCoverGapDp = 10
private const val AuthCoverRowAngleDeg = -9f

@Composable
private fun AuthCoverRow(
    tiles: List<AuthHeroTile>,
    moveLeft: Boolean,
    durationMillis: Int,
    phaseOffsetDp: Int,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val loopTiles = tiles + tiles
    val cycleWidthPx = with(density) {
        (tiles.size * (AuthCoverTileSizeDp + AuthCoverGapDp)).dp.toPx()
    }
    val phaseOffsetPx = with(density) { phaseOffsetDp.dp.toPx() }
    val infiniteTransition = rememberInfiniteTransition(label = "auth-cover-row")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auth-cover-row-progress"
    )
    val translationX = if (moveLeft) {
        -phaseOffsetPx - cycleWidthPx * progress
    } else {
        -cycleWidthPx - phaseOffsetPx + cycleWidthPx * progress
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(AuthCoverTrackHeightDp.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .height(AuthCoverTileSizeDp.dp)
                .graphicsLayer { rotationZ = AuthCoverRowAngleDeg }
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .wrapContentWidth(unbounded = true, align = Alignment.Start)
                    .graphicsLayer { this.translationX = translationX },
                horizontalArrangement = Arrangement.spacedBy(AuthCoverGapDp.dp)
            ) {
                loopTiles.forEach { tile -> AuthCoverTile(tile) }
            }
        }
    }
}

@Composable
private fun AuthCoverTile(tile: AuthHeroTile) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    when (tile) {
        is AuthHeroTile.Image -> Image(
            painter = painterResource(tile.resId),
            contentDescription = null,
            modifier = Modifier
                .size(AuthCoverTileSizeDp.dp)
                .clip(shape)
                .background(scheme.surfaceVariant),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
private fun AuthInput(
    value: String,
    onValueChange: (String) -> Unit,
    leading: String,
    placeholder: String,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val scheme = MaterialTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = TextStyle(
            color = scheme.onBackground,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium
        ),
        cursorBrush = SolidColor(scheme.primary),
        modifier = Modifier.fillMaxWidth().height(AuthControlHeight),
        decorationBox = { inner ->
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = leading,
                        modifier = Modifier.width(64.dp),
                        color = scheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Box(Modifier.weight(1f)) {
                        if (value.isBlank()) {
                            Text(
                                placeholder,
                                color = scheme.onSurfaceVariant.copy(alpha = 0.52f),
                                fontSize = 16.sp
                            )
                        }
                        inner()
                    }
                    if (value.isNotBlank()) {
                        Box(
                            modifier = Modifier.size(32.dp).appSilentClickable { onValueChange("") },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("×", color = scheme.onSurfaceVariant.copy(alpha = 0.62f), fontSize = 22.sp)
                        }
                    }
                }
                Spacer(Modifier.height(9.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.outlineVariant.copy(alpha = 0.74f)))
            }
        }
    )
}

@Composable
private fun AuthPasswordInput(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    leading: String,
    trailing: String? = null,
    onTrailingClick: () -> Unit = {},
    placeholder: String = "请输入密码"
) {
    val scheme = MaterialTheme.colorScheme
    var visible by rememberSaveable { mutableStateOf(false) }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        textStyle = TextStyle(
            color = scheme.onBackground,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium
        ),
        cursorBrush = SolidColor(scheme.primary),
        modifier = Modifier.fillMaxWidth().height(AuthControlHeight),
        decorationBox = { inner ->
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = leading,
                        modifier = Modifier.width(64.dp),
                        color = scheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Box(Modifier.weight(1f)) {
                        if (value.isBlank()) {
                            Text(
                                placeholder,
                                color = scheme.onSurfaceVariant.copy(alpha = 0.52f),
                                fontSize = 16.sp
                            )
                        }
                        inner()
                    }
                    Box(
                        modifier = Modifier.size(36.dp).appSilentClickable { visible = !visible },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            iconRes = if (visible) MiaoWuIcons.Visibility else MiaoWuIcons.VisibilityOff,
                            contentDescription = if (visible) "隐藏密码" else "显示密码",
                            modifier = Modifier.size(18.dp),
                            tint = scheme.onSurfaceVariant.copy(alpha = 0.62f)
                        )
                    }
                    if (trailing != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            trailing,
                            color = scheme.primary,
                            fontSize = 13.sp,
                            modifier = Modifier.appSilentClickable(onClick = onTrailingClick)
                        )
                    }
                }
                Spacer(Modifier.height(9.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.outlineVariant.copy(alpha = 0.74f)))
            }
        }
    )
}

@Composable
private fun AuthAgreement(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onOpenUserAgreement: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .height(AuthControlHeight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(if (checked) scheme.primary else Color.Transparent)
                .border(1.dp, if (checked) scheme.primary else scheme.outline.copy(alpha = 0.62f), CircleShape)
                .appSilentClickable(enabled = enabled) { onCheckedChange(!checked) },
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    iconRes = MiaoWuIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = scheme.onPrimary
                )
            }
        }
        Spacer(Modifier.width(7.dp))
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text("我已阅读并同意", color = scheme.onSurfaceVariant.copy(alpha = 0.78f), fontSize = 12.sp)
            AuthInlineLink("《用户协议》", enabled, onOpenUserAgreement)
            Text("和", color = scheme.onSurfaceVariant.copy(alpha = 0.78f), fontSize = 12.sp)
            AuthInlineLink("《隐私政策》", enabled, onOpenPrivacyPolicy)
        }
    }
}

@Composable
private fun AuthInlineLink(text: String, enabled: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Text(
        text,
        color = primary.copy(alpha = if (enabled) 0.96f else 0.48f),
        fontSize = 12.sp,
        modifier = Modifier.appSilentClickable(enabled = enabled, onClick = onClick)
    )
}

@Composable
private fun AuthPrimaryButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    AppPrimaryButton(
        text = text,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(AuthControlHeight),
        enabled = enabled
    )
}

@Composable
private fun AuthSecondaryButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    AppSingleLineActionButton(
        text = text,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(AuthControlHeight),
        enabled = enabled
    )
}
@Composable
private fun AuthLinkRow(text: String, link: String, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val primary = scheme.primary
    Row(
        modifier = Modifier.heightIn(min = AuthControlHeight),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = scheme.onSurfaceVariant.copy(alpha = 0.70f), fontSize = 13.sp)
        Spacer(Modifier.width(5.dp))
        Text(
            link,
            color = primary.copy(alpha = if (enabled) 1f else 0.5f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.appSilentClickable(enabled = enabled, onClick = onClick)
        )
    }
}

@Composable
private fun AuthAgreementPrompt(onDismiss: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("请先同意协议") },
        text = { Text("请先阅读并勾选同意《用户协议》和《隐私政策》，再继续操作。") },
        confirmButton = { AppDialogButtonRow(confirmText = "去勾选", onConfirm = onDismiss) }
    )
}
