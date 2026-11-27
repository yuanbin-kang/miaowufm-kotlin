package com.miaowufm.player.ui.profile

import androidx.annotation.DrawableRes
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.miaowufm.player.R
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.miaowufm.player.data.model.VipBenefitItem
import com.miaowufm.player.data.model.VipOrderResult
import com.miaowufm.player.data.model.VipPayMode
import com.miaowufm.player.data.model.VipPlan
import com.miaowufm.player.data.model.VipPlansData
import com.miaowufm.player.data.model.VipStatus
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import com.miaowufm.player.ui.appDialogContainerColor
import com.miaowufm.player.ui.common.AppAlertDialog
import com.miaowufm.player.ui.common.AppDialogButtonRow
import com.miaowufm.player.ui.common.AppStandardBottomSheet
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppDialogSecondaryButton
import com.miaowufm.player.ui.common.AppSearchEmptyState
import com.miaowufm.player.ui.common.AppTextField
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.miaowufm.player.ui.common.FanjiaoLoadingOverlay
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.appSilentClickable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.absoluteValue

private data class VipBenefitVisual(
    @DrawableRes val icon: Int,
    val iconUrl: String = "",
    val title: String,
    val subtitle: String,
    val description: String
)

@Composable
internal fun VipCenterExperiencePage(
    vipStatus: VipStatus,
    vipPlans: VipPlansData?,
    lastOrder: VipOrderResult?,
    isLoading: Boolean,
    visiblePaymentOrderNo: String?,
    isOpeningPaymentDialog: Boolean,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onRedeemCard: (String) -> Unit,
    onCreateOrder: (String, String) -> Unit,
    onRefreshOrder: () -> Unit,
    onPaymentDialogPresented: (String) -> Unit,
    onDismissPaymentDialog: (String) -> Unit,
    onShowPaymentDialog: (String) -> Unit,
    onOpenRules: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalMiaoWuBrandVisuals.current.isDark
    val plans = vipPlans?.plans.orEmpty()
    // 权益的名称 / 文案 / 图标由后台 vip_config 下发，可增可删可改；
    // 只有服务端没下发（老后台或没配置）时才回落到内置那 11 条，避免会员中心开天窗。
    val localContext = LocalContext.current
    val benefits = remember(vipPlans, localContext) {
        vipBenefitVisuals(vipPlans?.benefitItems.orEmpty(), localContext)
    }
    val payModes = remember(vipPlans) {
        vipPlans?.paid?.payModes.orEmpty()
            .map { it.copy(id = normalizeExperiencePayModeId(it.id)) }
            .filter { it.id in setOf("alipay", "wxpay", "qqpay") }
            .distinctBy { it.id }
    }

    var selectedPlanId by remember(vipPlans) { mutableStateOf(plans.firstOrNull()?.id.orEmpty()) }
    var selectedPayMode by remember(vipPlans) {
        mutableStateOf(payModes.firstOrNull { it.isAvailable }?.id.orEmpty())
    }
    var cardCode by rememberSaveable { mutableStateOf("") }
    var showCardRedeem by rememberSaveable { mutableStateOf(false) }
    var showPaymentSheet by rememberSaveable { mutableStateOf(false) }
    var selectedBenefitIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var disabledPayModeName by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(plans) {
        if (selectedPlanId.isBlank() || plans.none { it.id == selectedPlanId }) {
            selectedPlanId = plans.firstOrNull()?.id.orEmpty()
        }
    }
    LaunchedEffect(payModes) {
        if (selectedPayMode.isBlank() || payModes.none { it.id == selectedPayMode && it.isAvailable }) {
            selectedPayMode = payModes.firstOrNull { it.isAvailable }?.id.orEmpty()
        }
    }

    val selectedPlan = plans.firstOrNull { it.id == selectedPlanId } ?: plans.firstOrNull()
    val selectedModeAvailable = payModes.any { it.id == selectedPayMode && it.isAvailable }
    val canOpenPayment = !isLoading && selectedPlan != null && selectedPlan.id.isNotBlank() && payModes.any { it.isAvailable }

    disabledPayModeName?.let {
        AppAlertDialog(
            onDismissRequest = { disabledPayModeName = null },
            title = { Text("支付方式暂不可用") },
            text = { Text("$it 当前不可用，请选择其他支付方式。") },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "知道了",
                    onConfirm = { disabledPayModeName = null }
                )
            },
            containerColor = appDialogContainerColor(),
            tonalElevation = 0.dp
        )
    }

    if (showCardRedeem) {
        VipCardRedeemDialog(
            cardCode = cardCode,
            onCardCodeChange = { cardCode = it },
            isLoading = isLoading,
            onDismiss = { showCardRedeem = false },
            onRedeem = {
                val code = cardCode.trim()
                if (code.isNotBlank() && !isLoading) {
                    onRedeemCard(code)
                    showCardRedeem = false
                }
            }
        )
    }

    if (showPaymentSheet && selectedPlan != null) {
        VipPaymentMethodSheet(
            plan = selectedPlan,
            payModes = payModes,
            selectedPayMode = selectedPayMode,
            isLoading = isLoading,
            onPayModeSelected = { mode ->
                if (mode.isAvailable) selectedPayMode = mode.id
                else disabledPayModeName = mode.name.ifBlank { payModeTitle(mode.id) }
            },
            onDismiss = { if (!isLoading) showPaymentSheet = false },
            onConfirm = {
                if (!isLoading && selectedModeAvailable) {
                    showPaymentSheet = false
                    onCreateOrder(selectedPlan.id, normalizeExperiencePayModeId(selectedPayMode))
                }
            }
        )
    }

    val visibleOrder = lastOrder?.takeIf { order ->
        !order.isPaid &&
            order.hasPaymentQr &&
            order.orderNo.isNotBlank() &&
            order.orderNo == visiblePaymentOrderNo
    }
    if (visibleOrder != null) {
        LaunchedEffect(visibleOrder.orderNo, isOpeningPaymentDialog) {
            if (isOpeningPaymentDialog) onPaymentDialogPresented(visibleOrder.orderNo)
        }
        VipPaymentQrDialog(
            order = visibleOrder,
            onDismiss = { onDismissPaymentDialog(visibleOrder.orderNo) },
            onRefresh = onRefreshOrder
        )
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = scheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        scheme.primaryContainer.copy(alpha = if (dark) 0.26f else 0.72f),
                                        scheme.primary.copy(alpha = if (dark) 0.08f else 0.06f),
                                        scheme.background
                                    )
                                )
                            )
                    ) {
                        VipExperienceTopBar(onBack = onBack, onOpenCardRedeem = { showCardRedeem = true }, onOpenRules = onOpenRules)
                        VipExperienceHero(
                            vipStatus = vipStatus,
                            description = vipPlans?.description.orEmpty()
                        )
                        Spacer(Modifier.height(18.dp))
                        VipBenefitGrid(
                            benefits = benefits,
                            onBenefitClick = { selectedBenefitIndex = it }
                        )
                        Spacer(Modifier.height(18.dp))
                    }
                }

                item {
                    VipPurchasePanel(
                        vipStatus = vipStatus,
                        plans = plans,
                        selectedPlan = selectedPlan,
                        selectedPlanId = selectedPlanId,
                        onPlanSelected = { selectedPlanId = it },
                        canOpenPayment = canOpenPayment,
                        onRequestPayment = { showPaymentSheet = true },
                        lastOrder = lastOrder,
                        onRefreshOrder = onRefreshOrder,
                        onShowPaymentDialog = onShowPaymentDialog,
                        onOpenRules = onOpenRules,
                        bottomContentPadding = bottomContentPadding
                    )
                }
            }
        }

        if (isLoading) FanjiaoLoadingOverlay()

        selectedBenefitIndex?.let { initialPage ->
            VipBenefitDetailOverlay(
                benefits = benefits,
                initialPage = initialPage,
                onDismiss = { selectedBenefitIndex = null }
            )
        }
    }
}

@Composable
private fun VipExperienceTopBar(
    onBack: () -> Unit,
    onOpenCardRedeem: () -> Unit,
    onOpenRules: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(44.dp)
                .appSilentClickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                MiaoWuIcons.Back,
                contentDescription = "返回",
                modifier = Modifier.size(23.dp),
                tint = scheme.onBackground
            )
        }
        Text(
            text = "会员中心",
            modifier = Modifier.align(Alignment.Center),
            color = scheme.onBackground,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .appSilentClickable(onClick = onOpenCardRedeem),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    MiaoWuIcons.CardGiftcard,
                    contentDescription = "卡密开通",
                    modifier = Modifier.size(22.dp),
                    tint = scheme.onBackground
                )
            }
        }
    }
}

@Composable
private fun VipExperienceHero(
    vipStatus: VipStatus,
    description: String
) {
    val dark = LocalMiaoWuBrandVisuals.current.isDark
    val nonVip = !vipStatus.isVip
    val catAsset = when {
        nonVip && dark -> "member_anim/vip_expire_cat_dark/data.json"
        nonVip -> "member_anim/vip_expire_cat/data.json"
        dark -> "member_anim/vip_cat_dark/data.json"
        else -> "member_anim/vip_cat/data.json"
    }
    val composition by rememberLottieComposition(LottieCompositionSpec.Asset(catAsset))
    val animatedProgress by animateLottieCompositionAsState(
        composition = composition,
        isPlaying = composition != null,
        restartOnPlay = true,
        iterations = LottieConstants.IterateForever
    )
    // 会员和非会员是两套卡片视觉：非会员（包括已过期会员）不能复用黄色 VIP 外壳。
    val cardTextColor = if (nonVip) Color(0xFF5F5A53) else Color(0xFF602A01)
    val title = if (vipStatus.isVip) experienceVipStatusTitle(vipStatus) else "普通用户"
    val subtitle = description.trim().ifBlank { experienceVipStatusSubtitle(vipStatus) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(180.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White)
    ) {
        if (nonVip) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(1.dp)
                    .clip(RoundedCornerShape(24.dp)),
            ) {
                // Compose 的 painterResource 不支持 shape XML，直接使用同规格颜色避免启动时崩溃。
                Box(Modifier.fillMaxSize().background(Color(0xFFB6B0A3)))
            }
        } else {
            Image(
                painter = painterResource(R.drawable.member_vip_card_bg),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(1.dp)
                    .clip(RoundedCornerShape(24.dp)),
                contentScale = ContentScale.Crop
            )
        }

        if (composition != null) {
            LottieAnimation(
                composition = composition,
                progress = { animatedProgress },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 1.dp)
                    .size(212.dp)
                    .clip(RoundedCornerShape(24.dp))
            )
        }

        Image(
            painter = painterResource(
                if (nonVip) R.drawable.member_center_page_vip_icon_expired
                else R.drawable.member_center_page_vip_icon
            ),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 24.dp, top = 24.dp)
                .size(width = 74.dp, height = 34.dp),
            contentScale = ContentScale.Fit
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 24.dp, end = 173.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = cardTextColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = cardTextColor,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/*
 * The previous hero implementation intentionally ends here. The member page
 * below remains unchanged; this migration is limited to the VIP card itself.
 */
/*
    val scheme = MaterialTheme.colorScheme
    val dark = LocalMiaoWuBrandVisuals.current.isDark
    val heroText = scheme.onPrimary

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(190.dp),
        shape = RoundedCornerShape(26.dp),
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            scheme.primary,
                            scheme.primary.copy(alpha = if (dark) 0.74f else 0.82f),
                            scheme.primaryContainer.copy(alpha = if (dark) 0.78f else 0.92f)
                        )
                    )
                )
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 26.dp)
                    .size(92.dp)
                    .background(heroText.copy(alpha = 0.06f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 18.dp, bottom = 10.dp)
                    .size(68.dp)
                    .background(heroText.copy(alpha = 0.05f), CircleShape)
            )

            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 24.dp, top = 24.dp, end = 184.dp)
            ) {
                Text(
                    text = "VIP",
                    color = heroText,
                    fontSize = 46.sp,
                    lineHeight = 48.sp,
                    fontWeight = FontWeight.Black
                )
            }
            Text(
                text = if (vipStatus.isVip) experienceVipStatusTitle(vipStatus) else description.trim(),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 25.dp, end = 184.dp, bottom = 22.dp),
                color = heroText.copy(alpha = 0.78f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Image(
                painter = painterResource(R.drawable.vip_purchase_hero),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .width(190.dp)
                    .height(186.dp)
                    .padding(end = 4.dp, bottom = 2.dp),
                contentScale = ContentScale.Fit
            )
        }
    }
*/

@Composable
private fun VipBenefitGrid(
    benefits: List<VipBenefitVisual>,
    onBenefitClick: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalMiaoWuBrandVisuals.current.isDark
    Column {
        val columns = remember(benefits) { benefits.chunked(3) }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(columns) { columnIndex, column ->
                Column(
                    modifier = Modifier.width(158.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    column.forEachIndexed { rowIndex, benefit ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(62.dp)
                                .appSilentClickable {
                                    onBenefitClick(columnIndex * 3 + rowIndex)
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = if (dark) scheme.surfaceContainerLow else scheme.surface.copy(alpha = 0.76f),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VipBenefitIcon(
                                    visual = benefit,
                                    size = 40.dp
                                )
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = benefit.title,
                                        color = scheme.onSurface,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = benefit.subtitle,
                                        color = scheme.onSurfaceVariant,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    repeat((3 - column.size).coerceAtLeast(0)) {
                        Spacer(Modifier.height(62.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VipBenefitDetailOverlay(
    benefits: List<VipBenefitVisual>,
    initialPage: Int,
    onDismiss: () -> Unit
) {
    if (benefits.isEmpty()) return

    val dark = LocalMiaoWuBrandVisuals.current.isDark
    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, benefits.lastIndex)
    ) { benefits.size }

    BackHandler(onBack = onDismiss)

    Box(Modifier.fillMaxSize()) {
        // The reference widget is attached to the decor view and dismisses when
        // its full-screen background is tapped. Keeping the scrim as a sibling
        // behind the pager preserves that hit target without swallowing swipes.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (dark) 0.52f else 0.32f))
                .appSilentClickable(onClick = onDismiss)
        )

        AnimatedVisibility(
            visible = true,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(300)) + scaleIn(tween(300), initialScale = 0.9f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 45.dp),
                    pageSpacing = 0.dp,
                    beyondBoundsPageCount = 1,
                    userScrollEnabled = benefits.size > 1
                ) { page ->
                    val pageOffset = (
                        (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                        ).absoluteValue.coerceIn(0f, 1f)
                    val pageAlpha = 1f - (pageOffset * 0.4f)
                    val pageScale = 1f - (pageOffset * 0.1f)

                    VipBenefitDetailCard(
                        benefit = benefits[page],
                        dark = dark,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                            .graphicsLayer {
                                alpha = pageAlpha
                                scaleX = pageScale
                                scaleY = pageScale
                            }
                    )
                }

                Spacer(Modifier.height(16.dp))
                VipBenefitPagerDots(
                    count = benefits.size,
                    selected = pagerState.currentPage,
                    dark = dark
                )
            }
        }
    }
}

@Composable
private fun VipBenefitDetailCard(
    benefit: VipBenefitVisual,
    dark: Boolean,
    modifier: Modifier
) {
    val background = if (dark) Color(0xFF1B252B) else Color.White
    val titleColor = if (dark) Color(0xFFF4F7F8) else Color(0xFF101519)
    val descriptionColor = if (dark) Color(0xFFC8D1D5) else Color(0xFFA6152128)
    val iconBackground = if (dark) Color(0xFF2C3940) else Color(0xFF101519)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = background,
        tonalElevation = 0.dp,
        shadowElevation = 18.dp
    ) {
        Box(Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(R.drawable.member_benifits_checkerbottom_bg),
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(168.dp),
                    contentScale = ContentScale.FillBounds
                )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                VipBenefitIcon(
                    visual = benefit,
                    size = 70.dp,
                    modifier = Modifier.padding(top = 22.dp)
                )

                Row(
                    modifier = Modifier.padding(top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.member_benifits_checker_title_left),
                        contentDescription = null,
                        modifier = Modifier.size(width = 30.dp, height = 4.dp),
                        contentScale = ContentScale.FillBounds,
                        colorFilter = if (dark) ColorFilter.tint(Color.White) else null
                    )
                    Text(
                        text = benefit.title,
                        modifier = Modifier.padding(horizontal = 12.dp),
                        color = titleColor,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Image(
                        painter = painterResource(R.drawable.member_benifits_checker_title_right),
                        contentDescription = null,
                        modifier = Modifier.size(width = 30.dp, height = 4.dp),
                        contentScale = ContentScale.FillBounds,
                        colorFilter = if (dark) ColorFilter.tint(Color.White) else null
                    )
                }

                Text(
                    text = benefit.description,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                        .verticalScroll(rememberScrollState()),
                    color = descriptionColor,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Start
                )
            }
        }
    }
}

@Composable
private fun VipBenefitPagerDots(
    count: Int,
    selected: Int,
    dark: Boolean
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { index ->
            Surface(
                modifier = Modifier.size(
                    width = if (index == selected) 16.dp else 6.dp,
                    height = 6.dp
                ),
                shape = RoundedCornerShape(3.dp),
                color = if (index == selected) {
                    Color.White
                } else {
                    Color.White.copy(alpha = if (dark) 0.48f else 0.76f)
                },
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) { }
        }
    }
}


@Composable
private fun VipCardRedeemDialog(
    cardCode: String,
    onCardCodeChange: (String) -> Unit,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onRedeem: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val canRedeem = cardCode.isNotBlank() && !isLoading
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("卡密开通") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "输入会员卡密后将直接兑换到当前账号。",
                    color = scheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
                AppTextField(
                    value = cardCode,
                    onValueChange = onCardCodeChange,
                    placeholder = "请输入 VIP 卡密",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading,
                    leadingIcon = {
                        Icon(
                            MiaoWuIcons.CardGiftcard,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                            tint = scheme.onSurfaceVariant
                        )
                    }
                )
            }
        },
        confirmButton = {
            AppDialogButtonRow(
                confirmText = if (isLoading) "处理中…" else "兑换并开通",
                onConfirm = onRedeem,
                confirmEnabled = canRedeem,
                dismissText = "取消",
                onDismiss = onDismiss
            )
        },
        dismissButton = { },
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp
    )
}
@Composable
private fun VipPurchasePanel(
    vipStatus: VipStatus,
    plans: List<VipPlan>,
    selectedPlan: VipPlan?,
    selectedPlanId: String,
    onPlanSelected: (String) -> Unit,
    canOpenPayment: Boolean,
    onRequestPayment: () -> Unit,
    lastOrder: VipOrderResult?,
    onRefreshOrder: () -> Unit,
    onShowPaymentDialog: (String) -> Unit,
    onOpenRules: () -> Unit,
    bottomContentPadding: Dp
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalMiaoWuBrandVisuals.current.isDark
    var agreementChecked by rememberSaveable { mutableStateOf(true) }
    val planRowState = rememberLazyListState()
    val planScrollScope = rememberCoroutineScope()
    // 只在"程序自己发起的居中动画"期间为 true；用户手拖时始终为 false。
    var planAutoScrolling by remember { mutableStateOf(false) }
    // 连点两张卡会各自 launch 一条协程；先 cancel 上一条，并只让「最后一次点击」
    // 那条协程有权把拦截放回来，否则前一条先跑完就把还在动画的窗口重新装上指针拦截。
    var planScrollSeq by remember { mutableStateOf(0) }
    var planScrollJob by remember { mutableStateOf<Job?>(null) }
    val density = LocalDensity.current
    val planCardWidthPx = with(density) { 110.dp.toPx() }
    val planGapPx = with(density) { 8.dp.toPx() }
    val planStepPx = planCardWidthPx + planGapPx

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        color = if (dark) scheme.surfaceContainerLow else scheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 18.dp,
                    end = 18.dp,
                    top = 20.dp,
                    bottom = bottomContentPadding + 24.dp
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (plans.isEmpty()) {
                AppSearchEmptyState(
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                    title = "暂无可购买的会员套餐",
                    subtitle = "套餐更新后会显示在这里"
                )
            } else {
                // 不添加尾部占位：首卡只能贴左边界，尾卡只能贴右边界，避免滚动后两端出现空白。
                LazyRow(
                    state = planRowState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    // 动画期间关掉「用户可滚动」：LazyRow 这时不装指针拦截，
                    // 落在相邻卡片上的第一次点击就不会被「按住停止滚动」消费掉，
                    // 而 animateScrollBy 是程序滚动，照常播放 —— 动画与随时可点两者兼顾。
                    userScrollEnabled = !planAutoScrolling
                ) {
                    itemsIndexed(plans) { index, plan ->
                        VipExperiencePlanCard(
                            plan = plan,
                            selected = plan.id == selectedPlanId,
                            recommended = plan.id == plans.firstOrNull()?.id,
                            onClick = {
                                onPlanSelected(plan.id)
                                // 以当前选中套餐为方向基准：索引变大时左滑，索引变小时右滑。
                                // 最大距离按真实内容宽度计算，确保首卡/尾卡都不会滑出空白。
                                val selectedIndex = plans.indexOfFirst { it.id == selectedPlanId }
                                val currentScrollPx =
                                    planRowState.firstVisibleItemIndex * planStepPx +
                                        planRowState.firstVisibleItemScrollOffset
                                val viewportWidthPx =
                                    (planRowState.layoutInfo.viewportEndOffset -
                                        planRowState.layoutInfo.viewportStartOffset).toFloat()
                                val contentWidthPx =
                                    plans.size * planCardWidthPx + plans.lastIndex * planGapPx
                                val maxPlanScrollPx =
                                    (contentWidthPx - viewportWidthPx).coerceAtLeast(0f)
                                val logicalTargetPx = (index * planStepPx)
                                    .coerceIn(0f, maxPlanScrollPx)
                                val targetScrollPx = when {
                                    index > selectedIndex ->
                                        maxOf(logicalTargetPx, currentScrollPx + planStepPx)
                                            .coerceAtMost(maxPlanScrollPx)
                                    index < selectedIndex ->
                                        minOf(logicalTargetPx, currentScrollPx - planStepPx)
                                            .coerceAtLeast(0f)
                                    else -> currentScrollPx
                                }
                                val scrollDeltaPx = targetScrollPx - currentScrollPx
                                if (scrollDeltaPx.absoluteValue > 0.5f) {
                                    val seq = ++planScrollSeq
                                    planAutoScrolling = true
                                    planScrollJob?.cancel()
                                    planScrollJob = planScrollScope.launch {
                                        try {
                                            // tween(420) 是这条动画被改成瞬时 scrollBy 之前的手感，原样恢复；
                                            // 动画期间靠上面的 userScrollEnabled=false 交还指针输入，
                                            // 所以不会再出现「落在相邻卡上的第一次点击被按住停滚消费掉」。
                                            planRowState.animateScrollBy(scrollDeltaPx, tween(durationMillis = 420))
                                        } finally {
                                            // 动画被新的点击打断或抛异常都要把拦截放回来，
                                            // 否则这一行会永久失去用户拖动能力。
                                            // 但只有最后一次点击才放：中途被打断的那条不能替后面还在跑的动画放。
                                            if (seq == planScrollSeq) planAutoScrolling = false
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }

            selectedPlan?.let { plan ->
                Text(
                    text = selectedPlanHint(plan),
                    color = scheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }

            VipExperiencePrimaryButton(
                text = if (vipStatus.vipPermanent) "永久会员已生效" else "立即开通",
                enabled = canOpenPayment && !vipStatus.vipPermanent && agreementChecked,
                onClick = onRequestPayment
            )

            VipAgreementRow(
                checked = agreementChecked,
                onCheckedChange = { agreementChecked = it },
                onOpenRules = onOpenRules
            )

            lastOrder?.takeIf { it.orderNo.isNotBlank() }?.let { order ->
                VipExperienceOrderStatus(
                    order = order,
                    onRefresh = onRefreshOrder,
                    onShowPayment = { onShowPaymentDialog(order.orderNo) }
                )
            }

            Text(
                text = "会员权益、套餐有效期与支付金额以服务端和订单实际返回为准",
                modifier = Modifier
                    .fillMaxWidth()
                    .appSilentClickable(onClick = onOpenRules)
                    .padding(vertical = 2.dp),
                color = scheme.onSurfaceVariant,
                fontSize = 10.5.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun VipPaymentMethodSheet(
    plan: VipPlan,
    payModes: List<VipPayMode>,
    selectedPayMode: String,
    isLoading: Boolean,
    onPayModeSelected: (VipPayMode) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val selectedAvailable = payModes.any { it.id == selectedPayMode && it.isAvailable }

    AppStandardBottomSheet(
        onDismiss = onDismiss,
        useThemeColors = true
    ) {
        val scheme = MaterialTheme.colorScheme
        Text(
            text = "选择支付方式",
            color = scheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = plan.name.ifBlank { "会员套餐" },
                modifier = Modifier.weight(1f),
                color = scheme.onSurfaceVariant,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "¥",
                color = scheme.primary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = plan.price.ifBlank { "--" },
                color = scheme.primary,
                fontSize = 28.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Black
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = scheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                listOf("wxpay", "alipay", "qqpay").forEach { id ->
                    val mode = payModes.firstOrNull { it.id == id }
                    val enabled = mode?.isAvailable == true
                    val selected = enabled && selectedPayMode == id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .appSilentClickable {
                                onPayModeSelected(
                                    mode ?: VipPayMode(
                                        id = id,
                                        name = payModeTitle(id),
                                        enabled = false,
                                        status = "disabled"
                                    )
                                )
                            }
                            .alpha(if (enabled) 1f else 0.48f)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val icon = when (id) {
                            "wxpay" -> R.drawable.vip_pay_wechat
                            "alipay" -> R.drawable.vip_pay_alipay
                            "qqpay" -> R.drawable.vip_pay_qqpay
                            else -> null
                        }
                        if (icon != null) {
                            Image(
                                painter = painterResource(icon),
                                contentDescription = null,
                                modifier = Modifier.size(29.dp),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Icon(
                                MiaoWuIcons.Payments,
                                contentDescription = null,
                                modifier = Modifier.size(27.dp),
                                tint = scheme.primary
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = mode?.name?.takeIf { it.isNotBlank() } ?: payModeTitle(id),
                            modifier = Modifier.weight(1f),
                            color = scheme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                        Surface(
                            modifier = Modifier.size(20.dp),
                            shape = CircleShape,
                            color = if (selected) scheme.primary else Color.Transparent,
                            border = BorderStroke(
                                1.4.dp,
                                if (selected) scheme.primary else scheme.outline
                            ),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            if (selected) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        MiaoWuIcons.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(10.dp),
                                        tint = scheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AppPrimaryButton(
            text = if (isLoading) "正在创建订单…" else "确认支付",
            enabled = !isLoading && selectedAvailable,
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth()
        )
        AppDialogSecondaryButton(
            text = "取消",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "实际支付金额以订单返回结果为准",
            modifier = Modifier.fillMaxWidth(),
            color = scheme.onSurfaceVariant,
            fontSize = 10.5.sp,
            textAlign = TextAlign.Center
        )
    }
}
@Composable
private fun VipAgreementRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onOpenRules: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .appSilentClickable { onCheckedChange(!checked) },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.size(19.dp),
                shape = CircleShape,
                color = if (checked) scheme.primary else Color.Transparent,
                border = BorderStroke(
                    width = 1.4.dp,
                    color = if (checked) scheme.primary else scheme.outline
                ),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                if (checked) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            MiaoWuIcons.Check,
                            contentDescription = null,
                            modifier = Modifier.size(11.dp),
                            tint = scheme.onPrimary
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        Text(
            // 协议名用主题色挑出来：整行同色时它像是说明文字的一部分，点不到的样子。
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = scheme.onSurfaceVariant)) { append("我已阅读并同意") }
                withStyle(SpanStyle(color = scheme.primary, fontWeight = FontWeight.SemiBold)) {
                    append("《会员服务协议》")
                }
            },
            modifier = Modifier
                .weight(1f)
                .appSilentClickable(onClick = onOpenRules),
            color = scheme.onSurfaceVariant,
            fontSize = 10.5.sp,
            lineHeight = 15.sp
        )
    }
}
@Composable
private fun VipExperiencePlanCard(
    plan: VipPlan,
    selected: Boolean,
    recommended: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val numericPrice = plan.price.toDoubleOrNull()
    val dayPrice = if (numericPrice != null && plan.days > 0) {
        "¥${"%.2f".format(Locale.US, numericPrice / plan.days)}/天"
    } else {
        ""
    }

    Box(
        modifier = Modifier
            .width(110.dp)
            .height(126.dp)
            .appSilentClickable(onClick = onClick)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(18.dp),
            color = scheme.secondaryContainer,
            border = if (selected) BorderStroke(2.dp, scheme.primary) else null,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = plan.name.ifBlank { "会员套餐" },
                    color = scheme.onSurface,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "¥",
                        color = scheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = plan.price.ifBlank { "--" },
                        color = scheme.onSurface,
                        fontSize = 30.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    // 底部这行与永久 VIP 卡走同一个服务端字段 description：
                    // 后台改了立刻生效，不再由客户端用 价格÷天数 现算出「¥x.xx/天」。
                    // 只有服务端没下发 description 时才回落到旧的计算值。
                    text = plan.description.ifBlank {
                        dayPrice.ifBlank { if (plan.days > 0) "${plan.days} 天" else "会员专属" }
                    },
                    color = scheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

    }
}

@Composable
private fun VipExperiencePayMethodCard(
    id: String,
    title: String,
    enabled: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val icon = when (id) {
        "wxpay" -> R.drawable.vip_pay_wechat
        "alipay" -> R.drawable.vip_pay_alipay
        "qqpay" -> R.drawable.vip_pay_qqpay
        else -> null
    }

    Surface(
        modifier = modifier
            .height(64.dp)
            .appSilentClickable(onClick = onClick)
            .alpha(if (enabled) 1f else 0.52f),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) scheme.primary.copy(alpha = 0.08f) else scheme.surfaceContainerLow,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) scheme.primary else scheme.outlineVariant
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(top = 9.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Image(
                        painter = painterResource(icon),
                        contentDescription = null,
                        modifier = Modifier.size(27.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Icon(
                        MiaoWuIcons.Payments,
                        contentDescription = null,
                        modifier = Modifier.size(27.dp),
                        tint = scheme.primary
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = title,
                    color = scheme.onSurface,
                    fontSize = 10.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(17.dp),
                    shape = CircleShape,
                    color = scheme.primary,
                    contentColor = scheme.onPrimary
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            MiaoWuIcons.Check,
                            contentDescription = null,
                            modifier = Modifier.size(9.dp),
                            tint = scheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VipExperiencePrimaryButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalMiaoWuBrandVisuals.current.isDark
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .appSilentClickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (enabled) {
                        Brush.horizontalGradient(
                            listOf(
                                scheme.primary,
                                scheme.primary.copy(alpha = if (dark) 0.78f else 0.84f)
                            )
                        )
                    } else {
                        Brush.horizontalGradient(
                            listOf(scheme.surfaceContainerHighest, scheme.surfaceContainerHighest)
                        )
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = if (enabled) scheme.onPrimary else scheme.onSurfaceVariant.copy(alpha = 0.58f),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun VipExperienceOrderStatus(
    order: VipOrderResult,
    onRefresh: () -> Unit,
    onShowPayment: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalMiaoWuBrandVisuals.current.isDark
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = scheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (order.isPaid) MiaoWuIcons.CheckCircle else MiaoWuIcons.Info,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = scheme.primary
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = if (order.isPaid) "会员已开通" else order.message.ifBlank { "订单待支付 / 待确认" },
                    modifier = Modifier.weight(1f),
                    color = scheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "订单号：${order.orderNo}",
                color = scheme.onSurfaceVariant,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!order.isPaid) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (order.hasPaymentQr) {
                        Text(
                            text = "查看支付二维码",
                            modifier = Modifier.appSilentClickable(onClick = onShowPayment).padding(vertical = 5.dp),
                            color = scheme.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "刷新支付结果",
                        modifier = Modifier.appSilentClickable(onClick = onRefresh).padding(vertical = 5.dp),
                        color = scheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * 后台 vip_config 下发的权益条目 → 页面渲染模型。
 * icon 既可以是 http(s) 图片地址，也可以是内置 drawable 名（如 vip_benefit_download），
 * 让运营不上传也能换图标；两者都没有时用内置默认图标。
 */
private fun vipBenefitVisuals(
    items: List<VipBenefitItem>,
    context: Context
): List<VipBenefitVisual> {
    if (items.isEmpty()) return fixedVipBenefitVisuals()
    return items.mapNotNull { item ->
        val title = item.title.trim()
        if (title.isEmpty()) return@mapNotNull null
        val icon = item.icon.trim()
        val isRemote = icon.startsWith("http://", ignoreCase = true) ||
            icon.startsWith("https://", ignoreCase = true)
        val localDrawable = if (isRemote || icon.isEmpty()) {
            0
        } else {
            context.resources.getIdentifier(icon, "drawable", context.packageName)
        }
        VipBenefitVisual(
            icon = localDrawable.takeIf { it != 0 } ?: R.drawable.vip_benefit_identity,
            iconUrl = if (isRemote) icon else "",
            title = title,
            subtitle = item.subtitle.trim(),
            description = item.description.trim().ifBlank { item.subtitle.trim() }
        )
    }
}

@Composable
private fun VipBenefitIcon(
    visual: VipBenefitVisual,
    size: Dp,
    modifier: Modifier = Modifier
) {
    if (visual.iconUrl.isNotEmpty()) {
        AsyncImage(
            model = visual.iconUrl,
            contentDescription = null,
            modifier = modifier.size(size),
            contentScale = ContentScale.Fit
        )
    } else {
        Image(
            painter = painterResource(visual.icon),
            contentDescription = null,
            modifier = modifier.size(size),
            contentScale = ContentScale.Fit
        )
    }
}

private fun fixedVipBenefitVisuals(): List<VipBenefitVisual> = listOf(
    VipBenefitVisual(
        icon = R.drawable.vip_benefit_passwordless,
        title = "免密访问",
        subtitle = "每日资源密码免输入",
        description = "每日自动获取并更新资源访问密码，无需手动输入。"
    ),
    VipBenefitVisual(
        icon = R.drawable.vip_benefit_download,
        title = "资源下载",
        subtitle = "广播剧 · 小说 · 漫画",
        description = "解锁广播剧、小说、漫画的下载功能。"
    ),
    VipBenefitVisual(
        icon = R.drawable.vip_benefit_cloud_favorite,
        title = "云端收藏",
        subtitle = "收藏内容云端同步",
        description = "收藏广播剧、小说、漫画，并同步至云端账号。"
    ),
    VipBenefitVisual(
        icon = R.drawable.vip_benefit_history_sync,
        title = "记录同步",
        subtitle = "阅读与播放记录保存",
        description = "保存广播剧播放记录、小说阅读记录和漫画阅读记录。"
    ),
    VipBenefitVisual(
        icon = R.drawable.vip_benefit_identity,
        title = "专属标识",
        subtitle = "VIP 专属身份标签",
        description = "获得 VIP 专属身份标签，彰显会员身份。"
    ),
    VipBenefitVisual(
        icon = R.drawable.vip_benefit_devices,
        title = "多设备登录",
        subtitle = "最多同时登录 3 台设备",
        description = "同一账号最多支持同时登录 3 台设备。"
    ),
    VipBenefitVisual(
        icon = R.drawable.vip_benefit_checkin_bonus,
        title = "签到加成",
        subtitle = "每日签到额外喵币",
        description = "每日签到可获得额外喵币奖励。"
    ),
    VipBenefitVisual(
        icon = R.drawable.vip_benefit_comment_bonus,
        title = "评论加成",
        subtitle = "每日首评额外喵币",
        description = "每日首次评论可获得额外喵币奖励。"
    ),
    VipBenefitVisual(
        icon = R.drawable.vip_benefit_fast_launch,
        title = "极速启动",
        subtitle = "免启动页直接进入 App",
        description = "免启动页等待，打开 App 后直接进入应用。"
    ),
    VipBenefitVisual(
        icon = R.drawable.vip_benefit_subtitle_priority,
        title = "字幕优先",
        subtitle = "求字幕优先处理",
        description = "提交求字幕申请后享受会员优先处理。"
    ),
    VipBenefitVisual(
        icon = R.drawable.vip_benefit_early_access,
        title = "功能优享",
        subtitle = "会员新功能优先体验",
        description = "后续新增的会员专属功能可优先体验。"
    )
)

private fun normalizeExperiencePayModeId(id: String): String {
    return when (id.trim().lowercase(Locale.ROOT)) {
        "ali", "alipay" -> "alipay"
        "wechat", "weixin", "wx", "wxpay" -> "wxpay"
        "qq", "qqpay" -> "qqpay"
        else -> id.trim().lowercase(Locale.ROOT)
    }
}

private fun payModeTitle(id: String): String {
    return when (normalizeExperiencePayModeId(id)) {
        "wxpay" -> "微信支付"
        "alipay" -> "支付宝"
        "qqpay" -> "QQ支付"
        else -> "支付方式"
    }
}

private fun experienceVipStatusTitle(vipStatus: VipStatus): String {
    val level = vipStatus.vipLevel.trim()
    return when {
        vipStatus.vipPermanent -> "永久 VIP"
        level.contains("ANNUAL", ignoreCase = true) || level.contains("YEAR", ignoreCase = true) || level.contains("年") -> "年度 VIP"
        level.contains("QUARTER", ignoreCase = true) || level.contains("SEASON", ignoreCase = true) || level.contains("季") -> "季度 VIP"
        vipStatus.isVip -> vipStatus.vipName.ifBlank { "VIP 会员" }
        else -> "普通用户"
    }
}

private fun experienceVipStatusSubtitle(vipStatus: VipStatus): String {
    return when {
        !vipStatus.isVip -> "开通会员，解锁更多专属权益"
        vipStatus.vipPermanent -> "永久有效"
        vipStatus.vipExpireAt > 0L -> "有效期至 ${experienceFormatVipDate(vipStatus.vipExpireAt)}"
        else -> "会员权益已开通"
    }
}

private fun experienceFormatVipDate(seconds: Long): String {
    if (seconds <= 0L) return "--"
    return SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(seconds * 1000L))
}

private fun selectedPlanHint(plan: VipPlan): String {
    val name = plan.name.trim()
    return when {
        name.contains("连续") -> "当前选择 ${name.ifBlank { "连续会员" }}，支付与续费规则以订单实际返回和会员规则为准。"
        plan.days > 0 -> "当前选择 ${name.ifBlank { "会员套餐" }} · ${plan.days} 天，支付后按服务端实际到账结果开通。"
        else -> "当前选择 ${name.ifBlank { "会员套餐" }}，支付后按服务端实际到账结果开通。"
    }
}
