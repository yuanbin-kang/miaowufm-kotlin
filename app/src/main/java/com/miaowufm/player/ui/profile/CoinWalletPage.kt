package com.miaowufm.player.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miaowufm.player.R
import com.miaowufm.player.data.model.CoinLedgerItem
import com.miaowufm.player.data.model.CoinRewardConfig
import com.miaowufm.player.ui.MainViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun CoinWalletPage(
    viewModel: MainViewModel,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onOpenCoinShop: () -> Unit,
    onOpenCommentTask: () -> Unit = {}
) {
    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val wallet = profile.coinWallet
    val rewardConfig = wallet.rewardConfig
    val signedToday = profile.coinLedger.any { ledger ->
        ledger.type.equals("reward_sign_in", ignoreCase = true) && isCoinLedgerToday(ledger.createdAt)
    }
    val commentCompletedToday = profile.coinLedger.any { ledger ->
        ledger.type.equals("reward_first_comment", ignoreCase = true) && isCoinLedgerToday(ledger.createdAt)
    }
    val signInVipExtra = if (profile.vipStatus.isVip) rewardConfig.signInVipExtra.coerceAtLeast(0) else 0
    val commentVipExtra = if (profile.vipStatus.isVip) rewardConfig.firstCommentVipExtra.coerceAtLeast(0) else 0
    val todayReward = rewardConfig.signInBase.coerceAtLeast(0) + signInVipExtra
    val commentReward = rewardConfig.firstCommentBase.coerceAtLeast(0) + commentVipExtra
    val streakDays = currentCoinSignInStreak(profile.coinLedger)
    // 7 天为一个签到展示周期：第 8 天重新从第 1 天开始高亮，
    // streakDays 仍保持真实连续签到总天数用于标题展示。
    val completedDays = if (signedToday && streakDays > 0) {
        ((streakDays - 1) % 7) + 1
    } else {
        streakDays % 7
    }
    val todayGridDay = if (signedToday) {
        completedDays.coerceAtLeast(1)
    } else {
        (completedDays % 7) + 1
    }
    var showRules by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        viewModel.refreshCoinWallet(silent = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFFE6F1FF),
                            0.46f to Color(0xFFF1F7FF),
                            1.00f to Color(0xFFF8FBFF)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.background
                        )
                    )
                }
            )
    ) {
        CheckInTopBar(
            onBack = onBack,
            onRules = { showRules = true }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomContentPadding + 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                CheckInOverviewCard(
                    balance = wallet.balance,
                    streakDays = streakDays,
                    completedDays = completedDays,
                    todayGridDay = todayGridDay,
                    reward = todayReward,
                    signedToday = signedToday,
                    signing = profile.isSigningInCoin,
                    onOpenCoinShop = onOpenCoinShop,
                    onSignIn = { viewModel.signInCoin() },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            item {
                CoinTasksCard(
                    signInReward = todayReward,
                    commentReward = commentReward,
                    signedToday = signedToday,
                    commentCompletedToday = commentCompletedToday,
                    signing = profile.isSigningInCoin,
                    onSignIn = { viewModel.signInCoin() },
                    onOpenCommentTask = onOpenCommentTask,
                    onOpenCoinShop = onOpenCoinShop,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                )
            }
        }
    }

    if (showRules) {
        CoinRulesDialog(
            rewardConfig = rewardConfig,
            isVip = profile.vipStatus.isVip,
            onDismiss = { showRules = false }
        )
    }
}

@Composable
private fun CheckInOverviewCard(
    balance: Int,
    streakDays: Int,
    completedDays: Int,
    todayGridDay: Int,
    reward: Int,
    signedToday: Boolean,
    signing: Boolean,
    onOpenCoinShop: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val outerShape = RoundedCornerShape(
        topStart = 22.dp,
        topEnd = 22.dp,
        bottomStart = 28.dp,
        bottomEnd = 28.dp
    )
    val surfaceColor = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color.White else MaterialTheme.colorScheme.surface

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = outerShape,
        color = Color.Transparent,
        shadowElevation = 0.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .clip(outerShape)
        ) {
            val headerHeight = maxWidth * (233f / 652f)
            val whiteBodyStart = headerHeight * 0.755f
            val streakTop = headerHeight * 0.805f

            CheckInCardContent(
                completedDays = completedDays,
                todayGridDay = todayGridDay,
                reward = reward,
                signedToday = signedToday,
                signing = signing,
                onSignIn = onSignIn,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = whiteBodyStart)
                    .background(surfaceColor)
            )

            Image(
                painter = painterResource(R.drawable.coin_checkin_header_exact),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(headerHeight)
                    .graphicsLayer {
                        scaleX = 1.035f
                        scaleY = 1.012f
                        translationX = (-5).dp.toPx()
                    },
                contentScale = ContentScale.FillBounds
            )

            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 22.dp, top = headerHeight * 0.25f)
                    .noRippleClick(onClick = onOpenCoinShop)
            ) {
                Text(
                    text = "我的喵币  ›",
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF162338).copy(alpha = 0.86f)
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = balance.toString(),
                    fontSize = 36.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF08111F)
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 18.dp, top = streakTop, end = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "您已连续签到 ",
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = streakDays.toString(),
                    fontSize = 23.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = " 天",
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun CheckInTopBar(
    onBack: () -> Unit,
    onRules: () -> Unit
) {
    val backIconColor = MaterialTheme.colorScheme.onBackground
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .noRippleClick(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(25.dp)) {
                val stroke = 2.5.dp.toPx()
                drawLine(
                    color = backIconColor,
                    start = Offset(size.width * 0.64f, size.height * 0.14f),
                    end = Offset(size.width * 0.34f, size.height * 0.50f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = backIconColor,
                    start = Offset(size.width * 0.34f, size.height * 0.50f),
                    end = Offset(size.width * 0.64f, size.height * 0.86f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        }

        Text(
            text = "每日签到",
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            fontSize = 20.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Box(
            modifier = Modifier
                .width(44.dp)
                .height(44.dp)
                .noRippleClick(onClick = onRules),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "规则",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.68f)
            )
        }
    }
}

@Composable
private fun CheckInCardContent(
    completedDays: Int,
    todayGridDay: Int,
    reward: Int,
    signedToday: Boolean,
    signing: Boolean,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(
            start = 18.dp,
            end = 18.dp,
            top = 54.dp,
            bottom = 20.dp
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (day in 1..4) {
                DayRewardCard(
                    day = day,
                    reward = reward,
                    completed = day <= completedDays,
                    current = day == todayGridDay,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DayRewardCard(
                day = 5,
                reward = reward,
                completed = 5 <= completedDays,
                current = todayGridDay == 5,
                modifier = Modifier.weight(1f)
            )
            DayRewardCard(
                day = 6,
                reward = reward,
                completed = 6 <= completedDays,
                current = todayGridDay == 6,
                modifier = Modifier.weight(1f)
            )
            DaySevenRewardCard(
                reward = reward,
                completed = 7 <= completedDays,
                current = todayGridDay == 7,
                modifier = Modifier.weight(2f)
            )
        }

        Spacer(Modifier.height(18.dp))

        CheckInPrimaryButton(
            text = when {
                signedToday -> "已签到"
                signing -> "签到中…"
                else -> "签到领取喵币"
            },
            enabled = !signedToday && !signing,
            onClick = onSignIn
        )
    }
}

@Composable
private fun DayRewardCard(
    day: Int,
    reward: Int,
    completed: Boolean,
    current: Boolean,
    modifier: Modifier = Modifier
) {
    val primary = Color(0xFF4F8EF7)
    val shape = RoundedCornerShape(16.dp)
    val containerColor = when {
        current -> primary.copy(alpha = 0.075f)
        completed -> primary.copy(alpha = 0.035f)
        else -> if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color(0xFFF8FAFD) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }


    Box(
        modifier = modifier
            .height(96.dp)
            .clip(shape)
            .background(containerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 8.dp, bottom = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (current) "今日" else "第${day}天",
                fontSize = 13.sp,
                fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                color = if (current) primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
            )
            Image(
                painter = painterResource(R.drawable.coin_checkin_coin),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                contentScale = ContentScale.Fit
            )
            Text(
                text = "+$reward",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (completed) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "✓",
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun DaySevenRewardCard(
    reward: Int,
    completed: Boolean,
    current: Boolean,
    modifier: Modifier = Modifier
) {
    val primary = Color(0xFF4F8EF7)
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .height(96.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        primary.copy(alpha = if (current) 0.10f else 0.035f),
                        if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color(0xFFF8FAFD) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                )
            )
            .padding(horizontal = 11.dp, vertical = 9.dp)
    ) {
        Column(modifier = Modifier.align(Alignment.CenterStart)) {
            Text(
                text = "第7天",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (current) primary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "连续签到7天",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "+$reward 喵币",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = primary
            )
        }

        Image(
            painter = painterResource(R.drawable.coin_checkin_gift),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(54.dp),
            contentScale = ContentScale.Fit
        )

        if (completed) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "✓",
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun CheckInPrimaryButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(30.dp)
    val primary = Color(0xFF1E2B44)
    val background = if (enabled) {
        Brush.horizontalGradient(
            colors = listOf(
                primary.copy(alpha = 0.94f),
                primary,
                primary.copy(alpha = 0.88f)
            )
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            )
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(background)
            .noRippleClick(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            text = text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.48f)
        )
    }
}

@Composable
private fun CoinTasksCard(
    signInReward: Int,
    commentReward: Int,
    signedToday: Boolean,
    commentCompletedToday: Boolean,
    signing: Boolean,
    onSignIn: () -> Unit,
    onOpenCommentTask: () -> Unit,
    onOpenCoinShop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color.White else MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Text(
                text = "完成任务 赚喵币",
                fontSize = 20.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))

            CoinTaskRow(
                iconRes = R.drawable.coin_task_checkin,
                title = "每日签到",
                subtitle = "每日成功签到",
                reward = signInReward,
                buttonText = when {
                    signedToday -> "已完成"
                    signing -> "签到中…"
                    else -> "去签到"
                },
                buttonEnabled = !signedToday && !signing,
                buttonColor = Color(0xFF4F8EF7),
                onClick = onSignIn
            )

            CoinTaskDivider()
            CoinTaskRow(
                iconRes = R.drawable.coin_task_comment,
                title = "每日评论",
                subtitle = "每日首次评论任意内容",
                reward = commentReward,
                buttonText = if (commentCompletedToday) "已完成" else "去评论",
                buttonEnabled = !commentCompletedToday,
                buttonColor = Color(0xFF4F8EF7),
                onClick = onOpenCommentTask
            )
            Spacer(Modifier.height(8.dp))
            CoinFooter(
                onOpenCoinShop = onOpenCoinShop,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CoinTaskRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    reward: Int?,
    buttonText: String,
    buttonEnabled: Boolean,
    buttonColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            contentScale = ContentScale.Fit
        )
        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (reward != null && reward > 0) {
            Row(
                modifier = Modifier.padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.coin_checkin_coin),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = "+$reward",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Box(
            modifier = Modifier
                .width(82.dp)
                .height(38.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    if (buttonEnabled) buttonColor
                    else buttonColor.copy(alpha = 0.12f)
                )
                .noRippleClick(enabled = buttonEnabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = buttonText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (buttonEnabled) Color.White
                else buttonColor.copy(alpha = 0.68f)
            )
        }
    }
}

@Composable
private fun CoinTaskDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 56.dp)
            .height(1.dp)
            .background(if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color(0xFFE7EFFA) else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
    )
}

@Composable
private fun CoinFooter(
    onOpenCoinShop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .noRippleClick(onClick = onOpenCoinShop),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.coin_checkin_coin),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            contentScale = ContentScale.Fit
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "喵币可在喵币商城兑换可用权益  ›",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
        )
    }
}

@Composable
private fun CoinRulesDialog(
    rewardConfig: CoinRewardConfig,
    isVip: Boolean,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 22.dp)
            ) {
                Text(
                    text = "签到规则",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(14.dp))
                RuleLine("每日签到基础奖励 +${rewardConfig.signInBase.coerceAtLeast(0)} 喵币")
                if (rewardConfig.signInVipExtra > 0) {
                    RuleLine(
                        if (isVip) {
                            "当前 VIP 每日签到额外 +${rewardConfig.signInVipExtra} 喵币"
                        } else {
                            "VIP 每日签到额外 +${rewardConfig.signInVipExtra} 喵币"
                        }
                    )
                }
                RuleLine("每日首次评论基础奖励 +${rewardConfig.firstCommentBase.coerceAtLeast(0)} 喵币")
                if (rewardConfig.firstCommentVipExtra > 0) {
                    RuleLine("VIP 每日首次评论额外 +${rewardConfig.firstCommentVipExtra} 喵币")
                }
                RuleLine("奖励金额以服务端实际到账为准")

                Spacer(Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .noRippleClick(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "我知道了",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleLine(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "•",
            modifier = Modifier.width(18.dp),
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun Modifier.noRippleClick(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    return clickable(
        enabled = enabled,
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick
    )
}

private fun currentCoinSignInStreak(entries: List<CoinLedgerItem>): Int {
    val formatter = SimpleDateFormat("yyyyMMdd", Locale.CHINA)
    val signInDays = entries.asSequence()
        .filter { it.type.equals("reward_sign_in", ignoreCase = true) && it.createdAt > 0L }
        .map { formatter.format(Date(coinLedgerMillis(it.createdAt))) }
        .toSet()

    if (signInDays.isEmpty()) return 0

    val calendar = Calendar.getInstance()
    val todayKey = formatter.format(calendar.time)
    if (!signInDays.contains(todayKey)) {
        calendar.add(Calendar.DAY_OF_YEAR, -1)
    }

    var streak = 0
    while (streak < 365) {
        val key = formatter.format(calendar.time)
        if (!signInDays.contains(key)) break
        streak += 1
        calendar.add(Calendar.DAY_OF_YEAR, -1)
    }
    return streak
}

private fun coinLedgerMillis(timestamp: Long): Long {
    return if (timestamp > 10_000_000_000L) timestamp else timestamp * 1000L
}

private fun isCoinLedgerToday(timestamp: Long): Boolean {
    if (timestamp <= 0L) return false
    val formatter = SimpleDateFormat("yyyyMMdd", Locale.CHINA)
    return formatter.format(Date(coinLedgerMillis(timestamp))) == formatter.format(Date())
}
