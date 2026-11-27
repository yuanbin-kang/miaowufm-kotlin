@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.miaowufm.player.ui.profile

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.ContentValues
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.annotation.DrawableRes
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.miaowufm.player.ui.common.XiaomiaoIllustration
import com.miaowufm.player.ui.common.appSilentClickable
import com.miaowufm.player.ui.common.AppTabCard
import com.miaowufm.player.ui.common.AppPrimaryTextTabs
import com.miaowufm.player.ui.common.AppPrimarySwipeTabPages
import com.miaowufm.player.ui.common.rememberAppPrimaryTabProgressState
import com.miaowufm.player.ui.common.AppTabPageContent
import com.miaowufm.player.ui.common.AppAlertDialog
import com.miaowufm.player.ui.common.AppListItemSurface
import com.miaowufm.player.ui.common.AppDialogButtonRow
import com.miaowufm.player.ui.common.AppNoticeCard
import com.miaowufm.player.ui.common.AppDismissibleNoticeCard
import com.miaowufm.player.ui.common.AppCard
import com.miaowufm.player.ui.common.AppSectionCard
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppSecondaryButton
import com.miaowufm.player.ui.common.AppShapes
import com.miaowufm.player.ui.common.AppTextButton
import com.miaowufm.player.ui.common.AppCircularCheckbox
import com.miaowufm.player.ui.common.AppChoiceChip
import com.miaowufm.player.ui.common.AppSearchEmptyState
import com.miaowufm.player.ui.common.AppLibraryEmptyState
import com.miaowufm.player.ui.common.AppMediaCover
import com.miaowufm.player.ui.common.AppMediaTitle
import com.miaowufm.player.ui.common.AppPlaybackProgressBar
import com.miaowufm.player.ui.common.MiaoWuLoadingIndicator
import com.miaowufm.player.ui.common.MiaoWuLoadingPageMessage
import com.miaowufm.player.ui.common.MiaoWuPageLoadingSize
import com.miaowufm.player.ui.common.SimpleCircularLoadingSpinner
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.miaowufm.player.BuildConfig
import com.miaowufm.player.R
import com.miaowufm.player.resourcePasswordDialogKey
import com.miaowufm.player.data.api.RetrofitClient
import com.miaowufm.player.data.api.AvatarUrlResolver
import com.miaowufm.player.data.auth.AppControlStore
import com.miaowufm.player.data.auth.CloudAccountStore
import com.miaowufm.player.data.auth.DeviceIdFeatureStore
import com.miaowufm.player.data.auth.VisitorIdFeatureStore
import com.miaowufm.player.data.comic.ComicSourceManager

import com.miaowufm.player.data.model.CloudPlaybackRecord
import com.miaowufm.player.data.model.ComicReadRecord
import com.miaowufm.player.data.model.BookItem
import com.miaowufm.player.data.model.BookReadRecord
import com.miaowufm.player.data.model.DramaItem
import com.miaowufm.player.data.model.LibraryContentKind
import com.miaowufm.player.data.model.libraryContentKind
import com.miaowufm.player.data.model.VipOrderResult
import com.miaowufm.player.data.model.VipPlansData
import com.miaowufm.player.data.model.VipPlan
import com.miaowufm.player.data.model.VipStatus
import com.miaowufm.player.data.model.UserMessage
import com.miaowufm.player.data.model.UserDeviceInfo
import com.miaowufm.player.data.model.UserDevicePayload
import com.miaowufm.player.data.model.DeviceLoginAccount
import com.miaowufm.player.data.model.ContactChannel
import com.miaowufm.player.data.model.ContactConfig
import com.miaowufm.player.data.model.SiteInfoConfig
import com.miaowufm.player.data.model.UpdateLogData
import com.miaowufm.player.data.model.UpdateLogItem
import com.miaowufm.player.data.model.AccountRuleConfig
import com.miaowufm.player.data.model.InviteSummaryData
import com.miaowufm.player.data.model.CertificationPayload
import com.miaowufm.player.data.model.CertificationQuestion
import com.miaowufm.player.data.model.CertificationSubmitResult
import com.miaowufm.player.data.model.SocialBindingsData
import com.miaowufm.player.player.AudioPlayerManager
import com.miaowufm.player.player.PlayerEngineType
import com.miaowufm.player.player.TrackInfo
import com.miaowufm.player.ui.MainViewModel
import com.miaowufm.player.ui.LocalGlobalSnackbarHost
import com.miaowufm.player.ui.LocalMiaoWuBrandVisuals
import com.miaowufm.player.ui.miaoWuThemeSeedFromPreferences
import com.miaowufm.player.ui.miaoWuThemeColorLabel
import com.miaowufm.player.ui.saveMiaoWuThemeSeed
import com.miaowufm.player.ui.appDialogContainerColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuThemeColorDialog
import com.miaowufm.player.ui.common.MiaoWuTopBarNavigationIconSize
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.AppPlainIconButton
import com.miaowufm.player.ui.common.AppIconButton
import com.miaowufm.player.ui.common.AppRadioButton
import com.miaowufm.player.ui.common.AppStatusPill
import com.miaowufm.player.ui.common.AppPullRefreshBox
import com.miaowufm.player.ui.common.AppPageCoverHost
import com.miaowufm.player.ui.comic.ComicSourceLoginActivity
import com.miaowufm.player.ui.comic.ThirdPartyComicHubPage
import com.miaowufm.player.ui.common.AppPageHeader
import com.miaowufm.player.ui.common.AppSectionHeader
import com.miaowufm.player.ui.common.MiaoWuVipStatusPanel
import com.miaowufm.player.ui.common.MiaoWuScreenBackground
import com.miaowufm.player.ui.common.FanjiaoLoadingOverlay
import com.miaowufm.player.ui.common.AppScaffold
import com.miaowufm.player.ui.common.AppCompactPageHeader
import com.miaowufm.player.ui.common.MiaoWuPortraitCoverAspectRatio
import com.miaowufm.player.ui.common.AppSettingsSection
import com.miaowufm.player.ui.common.AppSettingsActionRow
import com.miaowufm.player.ui.common.AppSettingsSwitchRow
import com.miaowufm.player.ui.common.AppSingleLineActionButton
import com.miaowufm.player.ui.common.AppProfileGuestIdentityCard
import com.miaowufm.player.ui.common.AppProfileIdentityCard
import com.miaowufm.player.ui.common.AppProfileMembershipCard
import com.miaowufm.player.ui.common.AppProfileMetricItem
import com.miaowufm.player.ui.common.AppProfileQuickAction
import com.miaowufm.player.ui.common.AppProfileQuickActionGrid
import com.miaowufm.player.ui.common.AppProfileFormBottomSheet
import com.miaowufm.player.ui.common.AppProfileNoticeBottomSheet
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.miaowufm.player.ui.common.AppGlobalDialog
import com.miaowufm.player.ui.common.AppTextField
import com.miaowufm.player.ui.common.AppPurchaseCodeField
import com.miaowufm.player.ui.common.AppPasswordTextField

// QQ/微信登录与绑定仍处于内部调试阶段。保留实现，当前客户端不展示任何入口。
private const val ENABLE_QQ_WX_AUTH_UI = false
private const val SHOW_LAN_WEB_SETTINGS_ENTRY = false
private const val MAX_AVATAR_UPLOAD_BYTES = 3 * 1024 * 1024

private fun readAvatarBytes(context: Context, uri: Uri): ByteArray {
    val resolver = context.contentResolver
    resolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
        if (descriptor.length > MAX_AVATAR_UPLOAD_BYTES) {
            throw IllegalArgumentException("头像不能超过 3MB")
        }
    }
    val output = ByteArrayOutputStream()
    resolver.openInputStream(uri)?.use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_AVATAR_UPLOAD_BYTES) {
                throw IllegalArgumentException("头像不能超过 3MB")
            }
            output.write(buffer, 0, read)
        }
    } ?: throw IllegalArgumentException("无法读取所选图片")
    return output.toByteArray()
}

@Composable
fun ProfileScreen(
    viewModel: MainViewModel,
    playerManager: AudioPlayerManager,
    onNavigateToDetail: (String) -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onSignInCoin: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    onOpenInvite: () -> Unit = {},
    onOpenVipCenter: () -> Unit,
    onOpenCoinShop: () -> Unit,
    onOpenComicSources: () -> Unit,
    onOpenResourceAuthorization: () -> Unit = {},
    onOpenMessages: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenUpdateLogs: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenContactPage: () -> Unit,
    onOpenCertificationPage: () -> Unit,
    onOpenLogin: () -> Unit,
    bottomContentPadding: Dp = 132.dp
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshCloudProfileAfterEmailConfirm()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }


    val state by viewModel.profileState.collectAsStateWithLifecycle()
    val appControlState by viewModel.appControlState.collectAsStateWithLifecycle()
    val appControlConfig = appControlState.config
    val siteInfoConfig = appControlConfig?.siteInfo ?: SiteInfoConfig()
    val deviceIdFeatureState by DeviceIdFeatureStore.state.collectAsStateWithLifecycle()
    val avatarUploading by rememberUpdatedState(state.isAvatarUploading)
    val context = LocalContext.current
    val socialLoginUriHandler = LocalUriHandler.current
    val avatarScope = rememberCoroutineScope()
    val profileSnackbarHostState = LocalGlobalSnackbarHost.current
    fun showProfileToast(message: String) {
        val host = profileSnackbarHostState
        if (host != null) {
            avatarScope.launch {
                host.currentSnackbarData?.dismiss()
                host.showSnackbar(message, duration = SnackbarDuration.Short)
            }
        } else {
            AppGlobalDialog.show(message)
        }
    }
    val avatarLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (avatarUploading) {
            return@rememberLauncherForActivityResult
        }
        if (uri != null) {
            avatarScope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
                        mimeType to readAvatarBytes(context, uri)
                    }
                }
                result.onSuccess { (mimeType, bytes) ->
                    if (bytes.isNotEmpty()) {
                        val ext = when {
                            mimeType.contains("png") -> "png"
                            mimeType.contains("webp") -> "webp"
                            else -> "jpg"
                        }
                        viewModel.uploadAvatar("avatar_${System.currentTimeMillis()}.$ext", mimeType, bytes)
                    } else {
                        showProfileToast("读取图片失败，请重新选择")
                    }
                }.onFailure { error ->
                    showProfileToast(error.message ?: "读取图片失败，请重新选择")
                }
            }
        }
    }
    LaunchedEffect(state.isCloudLoggedIn) {
        if (state.isCloudLoggedIn) {
            viewModel.refreshProfileCloudData(silent = true)
        }
    }

    MiaoWuScreenBackground {
        Scaffold(
            snackbarHost = { },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = Color.Transparent
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "我的",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.weight(1f))
                        AppPlainIconButton(
                            icon = R.drawable.ic_webicon_settings,
                            contentDescription = "设置",
                            onClick = onOpenSettings,
                            iconSize = 22.dp,
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                item {
                    val cloudUser = state.user
                    if (state.isCloudLoggedIn && cloudUser != null) {
                        CloudProfileCard(
                            nickname = cloudUser.nickname.ifBlank { cloudUser.account },
                            account = cloudUser.account,
                            avatarUrl = cloudUser.avatarUrl ?: cloudUser.avatar,
                            rawAvatarUrl = cloudUser.rawAvatarUrl,
                            email = cloudUser.email,
                            isAdmin = cloudUser.isAdmin || state.vipStatus.isAdmin,
                            adminBadge = (cloudUser.adminBadge.ifBlank { state.vipStatus.adminBadge }).ifBlank { "管理员" },
                            isCertified = cloudUser.isCertified,
                            certificationLabel = cloudUser.certificationLabel.ifBlank { "认证用户" },
                            certificationEntryEnabled = true,
                            avatarVersion = state.avatarVersion,
                            favoriteCount = state.favoriteTotal + state.bookFavoriteTotal,
                            historyCount = state.playbackTotal + state.bookReadHistoryTotal + state.comicReadHistoryTotal,
                            vipStatus = state.vipStatus,
                            coinWallet = state.coinWallet,
                            isLoading = state.isAvatarUploading,
                            showEmailBindGuide = state.showEmailBindGuide,
                            emailBindGuideMessage = state.emailBindGuideMessage,
                            showAccountNormalizeGuide = state.showAccountNormalizeGuide,
                            accountNormalizeGuideMessage = state.accountNormalizeGuideMessage,
                            accountRule = appControlConfig?.accountRule ?: AccountRuleConfig(),
                            onDismissEmailBindGuide = { viewModel.dismissEmailBindGuide() },
                            onDismissAccountNormalizeGuide = { viewModel.dismissAccountNormalizeGuide() },
                            onSignInCoin = onSignInCoin,
                            onUpdateNickname = { viewModel.updateCloudNickname(it) },
                            onChangeAccount = { viewModel.updateCloudAccount(it) },
                            onSyncQqInfo = { viewModel.syncQqProfileInfo() },
                            onBindEmail = { viewModel.bindCloudEmail(it) },
                            onChangePassword = { oldPassword, newPassword, confirmPassword ->
                                viewModel.changeCloudPassword(oldPassword, newPassword, confirmPassword)
                            },
                            unreadMessageCount = state.unreadMessageCount,
                            onOpenVipCenter = onOpenVipCenter,
                            onOpenMessages = onOpenMessages,
                            onOpenDevices = onOpenDevices,
                            onOpenContact = onOpenContactPage,
                            onOpenUpdateLogs = onOpenUpdateLogs,
                            onOpenFavorites = onOpenFavorites,
                            onOpenHistory = onOpenHistory,
                            onOpenDownloads = onOpenDownloads,
                            onOpenInvite = onOpenInvite,
                            onOpenCertification = onOpenCertificationPage,
                            onUploadAvatar = { avatarLauncher.launch("image/*") },
                            onLogout = { viewModel.cloudLogout() },
                            onDeleteAccount = { viewModel.requestDeleteCloudAccount() }
                        )
                    } else {
                        GuestProfileCard(
                            onLogin = onOpenLogin,
                            favoriteCount = state.favoriteTotal + state.bookFavoriteTotal,
                            historyCount = state.playbackTotal + state.bookReadHistoryTotal + state.comicReadHistoryTotal,
                            onOpenFavorites = onOpenFavorites,
                            onOpenHistory = onOpenHistory
                        )
                    }
                }

                if (state.isCloudLoggedIn) {
                    item {
                        Box(Modifier.padding(horizontal = 20.dp)) {
                            AppSettingsSection(title = "内容与权益") {
                                AppSettingsActionRow(
                                    title = "第三方漫画源",
                                    iconRes = R.drawable.profile_action_comic_sources,
                                    iconSize = 30.dp,
                                    isLast = false,
                                    onClick = onOpenComicSources
                                )
                                AppSettingsActionRow(
                                    title = "喵币商城",
                                    iconRes = R.drawable.profile_action_coin_shop,
                                    iconSize = 30.dp,
                                    isLast = true,
                                    onClick = onOpenCoinShop
                                )
                            }
                        }
                    }
                }

                if (appControlConfig?.resourcePassword?.newUserTrialActive != true
                    && (appControlConfig?.resourcePassword?.authorizationEnabled == true
                        || appControlConfig?.resourcePassword?.pool?.authorizationEnabled == true)
                ) {
                    item {
                        Box(Modifier.padding(horizontal = 20.dp)) {
                            AppSettingsSection {
                                AppSettingsActionRow(
                                    title = "授权中心",
                                    iconRes = R.drawable.profile_action_authorization,
                                    iconSize = 30.dp,
                                    isLast = true,
                                    onClick = onOpenResourceAuthorization
                                )
                            }
                        }
                    }
                }

                if (siteInfoConfig.enabled && (siteInfoConfig.officialWebsite.isNotBlank() || siteInfoConfig.domain.isNotBlank())) {
                    item {
                        Box(Modifier.padding(horizontal = 20.dp)) {
                            SiteInfoBanner(siteInfo = siteInfoConfig)
                        }
                    }
                }



            }
        }
    }
}

@Composable
private fun GuestProfileCard(
    onLogin: () -> Unit,
    favoriteCount: Long,
    historyCount: Long,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.padding(horizontal = 20.dp)) {
            AppProfileGuestIdentityCard(
                onLogin = onLogin,
                metrics = listOf(
                    AppProfileMetricItem(
                        value = favoriteCount.toString(),
                        label = "收藏",
                        iconRes = MiaoWuIcons.Favorite,
                        onClick = onOpenFavorites
                    ),
                    AppProfileMetricItem(
                        value = historyCount.toString(),
                        label = "历史",
                        iconRes = MiaoWuIcons.History,
                        onClick = onOpenHistory
                    )
                )
            )
        }
    }
}



@Composable
private fun SiteInfoBanner(siteInfo: SiteInfoConfig) {
    val uriHandler = LocalUriHandler.current
    val officialWebsite = siteInfo.officialWebsite.trim()
    val domain = siteInfo.domain.trim().ifBlank { displayDomainFromUrl(officialWebsite) }
    val title = siteInfo.title.ifBlank { "官网信息" }
    val displayTitle = if (title.contains("官网")) title else "${title}官网"
    val description = siteInfo.description.trim()
    val targetUrl = officialWebsite.ifBlank {
        if (domain.startsWith("http://") || domain.startsWith("https://")) domain else "https://$domain"
    }

    AppSettingsSection {
        AppSettingsActionRow(
            title = displayTitle,
            subtitle = description.ifBlank { "查看官方站点与最新信息" },
            trailingText = domain.ifBlank { displayDomainFromUrl(officialWebsite) },
            iconRes = MiaoWuIcons.Website,
            isLast = true,
            onClick = { if (targetUrl.isNotBlank()) openExternalUrl(uriHandler, targetUrl) }
        )
    }
}

@Composable
private fun PublicSupportActions(onOpenContact: () -> Unit, onOpenUpdateLogs: () -> Unit) {
    AppSettingsSection {
        AppSettingsActionRow(
            title = "联系我们",
            iconRes = MiaoWuIcons.Contact,
            onClick = onOpenContact
        )
        AppSettingsActionRow(
            title = "更新日志",
            iconRes = R.drawable.ic_webicon_document,
            isLast = true,
            onClick = onOpenUpdateLogs
        )
    }
}

@Composable
fun ContactPage(contact: ContactConfig, siteInfo: SiteInfoConfig, bottomContentPadding: Dp, onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val channels = remember(contact) {
        if (!contact.enabled) {
            emptyList()
        } else {
            contact.channels
                .filter { it.enabled && (it.value.isNotBlank() || it.url.isNotBlank()) }
                .sortedWith(compareBy<ContactChannel> { it.orderNum }.thenBy { it.key })
        }
    }

    AppScaffold(title = contact.title.ifBlank { "联系我们" }, onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (channels.isEmpty()) {
                item {
                    ContactEmptyState(
                        modifier = Modifier.fillParentMaxHeight().padding(bottom = bottomContentPadding)
                    )
                }
            } else {
                items(channels) { channel ->
                    ContactChannelRow(
                        channel = channel,
                        onOpen = {
                            focusManager.clearFocus(force = true)
                            hideKeyboardForProfilePage(context)
                            openContactChannel(context, uriHandler, channel)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactEmptyState(
    modifier: Modifier = Modifier
) {
    val illustrationRes = R.drawable.xiaomiao_contact_empty

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            XiaomiaoIllustration(illustrationRes)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "暂无可用联系渠道",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "官方联系方式会显示在这里",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ContactChannelRow(channel: ContactChannel, onOpen: () -> Unit) {
    val label = contactChannelLabel(channel)
    val value = channel.value.trim().ifBlank { channel.url.trim() }
    val openValue = contactChannelOpenValue(channel)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraLarge)
                .appSilentClickable(enabled = openValue.isNotBlank(), onClick = onOpen)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(modifier = Modifier.size(38.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(contactChannelIcon(channel.key), contentDescription = null, modifier = Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurface)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(MiaoWuIcons.ChevronRight, contentDescription = null, modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun UpdateLogsPage(updateLogs: UpdateLogData, bottomContentPadding: Dp, onBack: () -> Unit) {
    val logs = remember(updateLogs) { updateLogs.logs.sortedByDescending { it.createdAt } }
    AppScaffold(title = updateLogs.title.ifBlank { "更新日志" }, onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (logs.isEmpty()) {
                item {
                    UpdateLogsEmptyState(
                        modifier = Modifier.fillParentMaxHeight().padding(bottom = bottomContentPadding)
                    )
                }
            } else {
                items(logs) { log -> UpdateLogCard(log) }
            }
        }
    }
}

@Composable
private fun UpdateLogsEmptyState(
    modifier: Modifier = Modifier
) {
    val illustrationRes = R.drawable.xiaomiao_directory_empty


    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            XiaomiaoIllustration(illustrationRes)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "暂无更新日志",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "新版本记录会显示在这里",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun UpdateLogCard(log: UpdateLogItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("v${log.versionName.ifBlank { log.versionCode.toString() }}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                if (log.versionCode > 0) Text("#${log.versionCode}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            if (log.createdAt > 0) Text(formatUpdateLogTime(log.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (log.title.isNotBlank()) Text(log.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(log.content.ifBlank { "暂无详细内容" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun ProfileSubPageHeader(title: String, onBack: () -> Unit) {
    AppCompactPageHeader(title = title, onBack = onBack)
}

private fun contactChannelLabel(channel: ContactChannel): String {
    val label = channel.label.trim()
    if (label.isNotBlank()) return label
    return when (channel.key.trim().lowercase()) {
        "qq_group" -> "QQ群"
        "qq_channel" -> "QQ频道"
        "email" -> "邮箱"
        "wechat_official" -> "公众号"
        "wechat_group" -> "微信群"
        "customer_qq" -> "客服QQ"
        "official_website", "website" -> "官网"
        "domain" -> "域名"
        else -> "联系渠道"
    }
}

private fun contactChannelIcon(key: String): Int {
    return when (key.trim().lowercase()) {
        "email" -> R.drawable.ic_webicon_email
        "customer_qq" -> R.drawable.ic_webicon_headphones
        "official_website", "website", "domain" -> MiaoWuIcons.Website
        else -> R.drawable.ic_webicon_message
    }
}

private fun contactChannelOpenValue(channel: ContactChannel): String {
    val value = channel.value.trim().ifBlank { channel.url.trim() }
    val url = channel.url.trim()
    return if (channel.key.trim().equals("customer_qq", ignoreCase = true)) {
        normalizeCustomerQq(value).ifBlank { normalizeCustomerQq(url) }
    } else {
        url.ifBlank { value }
    }
}

private fun normalizeCustomerQq(raw: String): String {
    val value = raw.trim()
    if (value.isBlank()) return ""
    val fromUin = Regex("(?:uin=|qq=)(\\d{5,12})", RegexOption.IGNORE_CASE).find(value)?.groupValues?.getOrNull(1)
    if (!fromUin.isNullOrBlank()) return fromUin
    return Regex("\\d{5,12}").find(value)?.value.orEmpty()
}

private fun displayDomainFromUrl(raw: String): String {
    val value = raw.trim()
    if (value.isBlank()) return ""
    return runCatching {
        val noScheme = value.substringAfter("://", value)
        noScheme.substringBefore('/').substringBefore('?').trim()
    }.getOrDefault(value)
}

private fun openContactChannel(context: Context, uriHandler: androidx.compose.ui.platform.UriHandler, channel: ContactChannel) {
    val key = channel.key.trim().lowercase(Locale.ROOT)
    val openValue = contactChannelOpenValue(channel)
    if (openValue.isBlank()) return
    if (key == "email") {
        val email = normalizeContactEmail(openValue)
        if (email.isNotBlank()) {
            openEmailComposerWithoutPageShift(context, email)
        }
        return
    }
    if (key == "customer_qq") {
        val qq = normalizeCustomerQq(openValue)
        if (qq.isNotBlank()) {
            val qqUri = Uri.parse("mqqwpa://im/chat?chat_type=wpa&uin=$qq&version=1&src_type=web")
            val intent = Intent(Intent.ACTION_VIEW, qqUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opened = runCatching { context.startActivity(intent); true }.getOrDefault(false)
            if (opened) return
            openExternalUrl(uriHandler, "https://wpa.qq.com/msgrd?v=3&uin=$qq&site=qq&menu=yes")
            return
        }
    }
    openExternalUrl(uriHandler, openValue)
}

private fun hideKeyboardForProfilePage(context: Context) {
    val activity = context.findActivity()
    val focusView = activity?.currentFocus
    if (focusView != null) {
        runCatching { focusView.clearFocus() }
        runCatching {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(focusView.windowToken, 0)
        }
    }
}

private fun openEmailComposerWithoutPageShift(context: Context, email: String) {
    val activity = context.findActivity()
    hideKeyboardForProfilePage(context)
    activity?.window?.setSoftInputMode(
        WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
    )
    val mailUri = Uri.parse("mailto:${Uri.encode(email)}")
    val intent = Intent(Intent.ACTION_SENDTO, mailUri).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }
    val opened = runCatching { context.startActivity(intent); true }.getOrDefault(false)
    if (!opened) {
        AppGlobalDialog.show("未找到可用的邮箱应用")
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun normalizeContactEmail(raw: String): String {
    val value = raw.trim()
    if (value.isBlank()) return ""
    val mailto = if (value.startsWith("mailto:", ignoreCase = true)) value.substringAfter(":") else value
    val candidate = mailto.substringBefore('?').substringBefore('&').trim()
    return Regex("""[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}""", RegexOption.IGNORE_CASE).find(candidate)?.value.orEmpty()
}

private fun openExternalUrl(uriHandler: androidx.compose.ui.platform.UriHandler, raw: String) {
    val value = raw.trim()
    if (value.isBlank()) return
    val url = when {
        value.startsWith("http://", ignoreCase = true) || value.startsWith("https://", ignoreCase = true) -> value
        value.startsWith("mailto:", ignoreCase = true) -> value
        value.startsWith("mqqwpa://", ignoreCase = true) -> value
        value.contains("@") && !value.contains(" ") -> "mailto:$value"
        else -> "https://$value"
    }
    runCatching { uriHandler.openUri(url) }
}

private fun formatUpdateLogTime(timestamp: Long): String {
    val ms = if (timestamp > 10_000_000_000L) timestamp else timestamp * 1000L
    return runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(ms)) }.getOrDefault("")
}

@Composable
fun SettingsPage(
    onBack: () -> Unit,
    onOpenNetworkDiagnostics: () -> Unit,
    onOpenEnvironmentDiagnostics: () -> Unit,
    onOpenVip: () -> Unit,
    onOpenLanWeb: () -> Unit,
    viewModel: MainViewModel? = null,
    playerManager: AudioPlayerManager? = null,
    bottomContentPadding: Dp = 42.dp
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val vm = viewModel
    val profileStateState: State<com.miaowufm.player.ui.ProfileUiState?> = vm?.profileState?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) }
    val profileState = profileStateState.value
    val socialBindings by (vm?.socialBindings?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(SocialBindingsData()) })
    val scope = rememberCoroutineScope()
    val globalSnackbarHostState = LocalGlobalSnackbarHost.current
    fun showMessage(message: String) {
        val host = globalSnackbarHostState
        if (host != null) {
            scope.launch {
                host.currentSnackbarData?.dismiss()
                host.showSnackbar(message, duration = SnackbarDuration.Short)
            }
        } else {
            AppGlobalDialog.show(message)
        }
    }
    val prefs = remember { context.getSharedPreferences("miaowu_settings", Context.MODE_PRIVATE) }
    var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", "浅色") ?: "浅色") }
    var themeColor by remember { mutableStateOf(miaoWuThemeSeedFromPreferences(context)) }
    var showThemeModeDialog by remember { mutableStateOf(false) }
    var showThemeColorDialog by remember { mutableStateOf(false) }
    var showPlayerEngineDialog by remember { mutableStateOf(false) }
    val playerState = playerManager?.state?.collectAsStateWithLifecycle()?.value
    val deviceIdFeatureState by DeviceIdFeatureStore.state.collectAsStateWithLifecycle()
    val vipSkipNow = System.currentTimeMillis() / 1000L
    val vipSkipStatus = profileState?.vipStatus ?: VipStatus()
    val vipSkipUser = profileState?.user
    val canUseVipSkipSplash = vipSkipStatus.isAdmin || vipSkipStatus.vipPermanent || vipSkipStatus.vipExpireAt > vipSkipNow ||
        vipSkipUser?.isAdmin == true || vipSkipUser?.vipPermanent == true || (vipSkipUser?.vipExpireAt ?: 0L) > vipSkipNow
    var vipSkipSplashEnabled by remember { mutableStateOf(CloudAccountStore.vipSplashSkipEnabled()) }
    LaunchedEffect(canUseVipSkipSplash, vipSkipUser?.userId, vipSkipUser?.account, vipSkipStatus.vipExpireAt, vipSkipStatus.vipPermanent) {
        CloudAccountStore.reconcileVipSplashSkip(canUseVipSkipSplash)
        vipSkipSplashEnabled = CloudAccountStore.vipSplashSkipEnabled()
    }
    var cacheSize by remember { mutableStateOf("正在计算") }
    LaunchedEffect(context.cacheDir) {
        cacheSize = withContext(Dispatchers.IO) { formatByteSize(context.cacheDir.safeSize()) }
    }
    var dialogTitle by remember { mutableStateOf<String?>(null) }
    var dialogBody by remember { mutableStateOf("") }
    var legalDocument by rememberSaveable { mutableStateOf<LegalDocumentKind?>(null) }
    val versionName = BuildConfig.VERSION_NAME
    var isCheckingUpdate by remember { mutableStateOf(false) }
    val socialUriHandler = LocalUriHandler.current
    var pendingSocialUnbind by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(profileState?.isCloudLoggedIn, profileState?.user?.userId) {
        if (ENABLE_QQ_WX_AUTH_UI && profileState?.isCloudLoggedIn == true) {
            vm?.loadSocialBindings(silent = true)
        }
    }

    fun showInfo(title: String, body: String) {
        dialogTitle = title
        dialogBody = body
    }

    val settingsListState = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
    MiaoWuScreenBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                AppCompactPageHeader(
                    title = "设置",
                    onBack = onBack,
                    modifier = Modifier.statusBarsPadding().padding(horizontal = 18.dp)
                )
            }
        ) { padding ->
        LazyColumn(
            state = settingsListState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val visitorId = profileState?.user?.userId?.takeIf { it.isNotBlank() }
                    ?: VisitorIdFeatureStore.getVisitorIdOrNull()
                    ?: "当前设备"
                AppSettingsSection {
                    AppSettingsActionRow(
                        title = if (profileState?.isCloudLoggedIn == true) "账号ID" else "访客ID",
                        // ID 独占正文宽度展示，避免作为 trailingText 被 148dp 上限截断。
                        subtitle = visitorId,
                        subtitleMaxLines = Int.MAX_VALUE,
                        showChevron = false,
                        isLast = true,
                        onClick = {
                            clipboardManager.setText(AnnotatedString(visitorId))
                            showMessage("ID已复制")
                        }
                    )
                }
            }
            if (ENABLE_QQ_WX_AUTH_UI && profileState?.isCloudLoggedIn == true) {
                item {
                    AppSettingsSection {
                        AppSettingsActionRow(
                            title = "QQ 账号",
                            trailingText = if (socialBindings.qq.bound) socialBindings.qq.nickname.ifBlank { "已绑定" } else "未绑定",
                            onClick = {
                                if (socialBindings.qq.bound) pendingSocialUnbind = "qq"
                                else vm?.cloudSocialBind("qq") { socialUriHandler.openUri(it) }
                            }
                        )
                        AppSettingsActionRow(
                            title = "微信账号",
                            trailingText = if (socialBindings.wx.bound) socialBindings.wx.nickname.ifBlank { "已绑定" } else "未绑定",
                            onClick = {
                                if (socialBindings.wx.bound) pendingSocialUnbind = "wx"
                                else vm?.cloudSocialBind("wx") { socialUriHandler.openUri(it) }
                            },
                            isLast = true
                        )
                    }
                }
            }
            item {
                AppSettingsSection {
                    AppSettingsActionRow(
                        title = "深浅模式",
                        trailingText = themeMode,
                        onClick = { showThemeModeDialog = true }
                    )
                    AppSettingsActionRow(
                        title = "主题颜色",
                        trailingText = miaoWuThemeColorLabel(
                            prefs.getString(com.miaowufm.player.ui.MIAOWU_THEME_COLOR_ID_KEY, null)
                        ),
                        onClick = { showThemeColorDialog = true }
                    )
                    AppSettingsActionRow(
                        title = "播放引擎",
                        trailingText = when (playerState?.playerEngineType) {
                            PlayerEngineType.TENCENT -> "腾讯云播放器"
                            else -> "原生播放器"
                        },
                        onClick = { showPlayerEngineDialog = true }
                    )
                    AppSettingsSwitchRow(
                        title = "免密登录",
                        checked = deviceIdFeatureState.oldDeviceLoginEnabled,
                        onCheckedChange = { checked ->
                            DeviceIdFeatureStore.setOldDeviceLoginEnabled(checked)
                            showMessage(if (checked) "已开启免密登录" else "已关闭免密登录")
                        }
                    )
                    AppSettingsSwitchRow(
                        title = "VIP 跳过启动页",
                        checked = canUseVipSkipSplash && vipSkipSplashEnabled,
                        enabled = canUseVipSkipSplash,
                        isLast = true,
                        onCheckedChange = { checked ->
                            if (!canUseVipSkipSplash) {
                                CloudAccountStore.setVipSplashSkipEnabled(false)
                                vipSkipSplashEnabled = false
                                showMessage("开通 VIP 后才能开启跳过启动页")
                            } else {
                                CloudAccountStore.setVipSplashSkipEnabled(checked)
                                vipSkipSplashEnabled = CloudAccountStore.vipSplashSkipEnabled()
                                showMessage(if (vipSkipSplashEnabled) "已开启 VIP 跳过启动页" else "已关闭 VIP 跳过启动页")
                            }
                        }
                    )
                }
            }

            item {
                AppSettingsSection {
                    if (SHOW_LAN_WEB_SETTINGS_ENTRY) {
                        AppSettingsActionRow(
                            title = "局域网 Web 服务",
                            subtitle = "在同一局域网用浏览器查看真实内容并控制播放",
                            onClick = onOpenLanWeb
                        )
                    }
                    AppSettingsActionRow(
                        title = "网络诊断",
                        onClick = onOpenNetworkDiagnostics
                    )
                    AppSettingsActionRow(
                        title = "环境检测",
                        onClick = onOpenEnvironmentDiagnostics
                    )
                    AppSettingsActionRow(
                        title = "检查更新",
                        trailingText = if (isCheckingUpdate) "检查中…" else "v$versionName",
                        onClick = {
                            if (isCheckingUpdate) return@AppSettingsActionRow
                            val targetVm = vm
                            if (targetVm == null) {
                                showMessage("检查更新失败，请稍后重试")
                                return@AppSettingsActionRow
                            }
                            isCheckingUpdate = true
                            targetVm.checkForAppUpdate { updateAvailable, message ->
                                isCheckingUpdate = false
                                if (!updateAvailable && message.isNotBlank()) {
                                    showMessage(message)
                                }
                            }
                        }
                    )
                    AppSettingsActionRow(
                        title = "关于喵呜FM",
                        onClick = { showInfo("关于喵呜FM", "喵呜FM\n版本：v$versionName\n专注剧集收听、收藏、下载和消息通知。") },
                        isLast = true
                    )
                }
            }

            item {
                AppSettingsSection {
                    AppSettingsActionRow(
                        title = "用户协议",
                        onClick = { legalDocument = LegalDocumentKind.UserAgreement }
                    )
                    AppSettingsActionRow(
                        title = "隐私政策",
                        onClick = { legalDocument = LegalDocumentKind.PrivacyPolicy }
                    )
                    AppSettingsActionRow(
                        title = "隐私权限设置",
                        onClick = { showInfo("隐私权限设置", "头像上传会使用相册读取权限；播放通知会使用通知权限。你也可以在系统设置中关闭相关权限。") },
                        isLast = true
                    )
                }
            }

            item {
                AppSettingsSection {
                    AppSettingsActionRow(
                        title = "清空缓存",
                        trailingText = cacheSize,
                        showChevron = true,
                        onClick = {
                            scope.launch {
                                cacheSize = withContext(Dispatchers.IO) {
                                    runCatching { context.cacheDir.deleteChildren() }
                                    formatByteSize(context.cacheDir.safeSize())
                                }
                                showMessage("缓存已清空")
                            }
                        },
                        isLast = true
                    )
                }
            }
        }
    }

    if (ENABLE_QQ_WX_AUTH_UI) pendingSocialUnbind?.let { provider ->
        AppAlertDialog(
            onDismissRequest = { pendingSocialUnbind = null },
            title = { Text("解除绑定") },
            text = { Text("确定解除当前${if (provider == "wx") "微信" else "QQ"}账号绑定吗？解绑后将不能再用该方式登录此账号。") },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "确认解绑",
                    onConfirm = {
                        pendingSocialUnbind = null
                        vm?.unbindCloudSocial(provider)
                    },
                    dismissText = "取消",
                    onDismiss = { pendingSocialUnbind = null }
                )
            },
            dismissButton = { }
        )
    }
    }

    AppPageCoverHost(
        target = legalDocument,
        modifier = Modifier.zIndex(20f)
    ) { document ->
        LegalDocumentPage(
            kind = document,
            onBack = { legalDocument = null },
            bottomContentPadding = bottomContentPadding
        )
    }
    }

    if (showThemeModeDialog) {
        AppAlertDialog(
            onDismissRequest = { showThemeModeDialog = false },
            containerColor = appDialogContainerColor(),
            tonalElevation = 0.dp,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text("选择深浅模式") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("浅色", "深色", "跟随系统").forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.large)
                                .appSilentClickable {
                                    themeMode = mode
                                    prefs.edit().putString("theme_mode", mode).apply()
                                    // 主题切换只交给 Compose 立即重组。
                                    // 不在前台调用 setApplicationNightMode：Android 12+ 会重建 Activity，
                                    // 从而短暂重新显示系统启动容器图。启动窗口模式会在下次真正冷启动时由 Application 同步。
                                    showThemeModeDialog = false
                                    showMessage("已切换为 $mode")
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppRadioButton(selected = themeMode == mode, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(mode, fontWeight = if (themeMode == mode) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "关闭",
                    onConfirm = { showThemeModeDialog = false }
                )
            },
            dismissButton = { }
        )
    }

    if (showThemeColorDialog) {
        MiaoWuThemeColorDialog(
            initialColor = themeColor,
            onDismissRequest = { showThemeColorDialog = false },
            onConfirm = { selectedColor ->
                saveMiaoWuThemeSeed(context, selectedColor)
                themeColor = miaoWuThemeSeedFromPreferences(context)
                showThemeColorDialog = false
                showMessage("主题颜色已更新")
            }
        )
    }

    if (showPlayerEngineDialog) {
        AppAlertDialog(
            onDismissRequest = { showPlayerEngineDialog = false },
            containerColor = appDialogContainerColor(),
            tonalElevation = 0.dp,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text("选择播放引擎") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        PlayerEngineType.MEDIA3 to ("原生播放器" to "原生播放器，字幕匹配度高但是加载慢"),
                        PlayerEngineType.TENCENT to ("腾讯云播放器" to "腾讯云播放器，加载快但是字幕匹配度低")
                    ).forEach { (engine, labels) ->
                        val selected = playerState?.playerEngineType == engine
                        val available = engine != PlayerEngineType.TENCENT || playerState?.tencentEngineAvailable == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.large)
                                .appSilentClickable {
                                    if (!available) {
                                        showMessage("腾讯播放器 License 配置不完整，请补全 tencent-player.properties")
                                    } else if (playerManager?.switchPlayerEngine(engine) == true) {
                                        showPlayerEngineDialog = false
                                        showMessage("已切换为${labels.first}")
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppRadioButton(selected = selected, onClick = null, enabled = available)
                            Column(Modifier.weight(1f)) {
                                Text(labels.first, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (available) labels.second else "未配置当前应用的腾讯播放器 License",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "关闭",
                    onConfirm = { showPlayerEngineDialog = false }
                )
            },
            dismissButton = { }
        )
    }
    val title = dialogTitle
    if (title != null) {
        AppAlertDialog(
            onDismissRequest = { dialogTitle = null },
            containerColor = appDialogContainerColor(),
            tonalElevation = 0.dp,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(title) },
            text = { Text(dialogBody, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                AppDialogButtonRow(
                    confirmText = "知道了",
                    onConfirm = { dialogTitle = null }
                )
            },
            dismissButton = { }
        )
    }
}

@Composable
fun ResourceAuthorizationPage(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenVip: () -> Unit = {},
    bottomContentPadding: Dp = 24.dp
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val appControlState by viewModel.appControlState.collectAsStateWithLifecycle()
    val resourceConfig = appControlState.config?.resourcePassword
    val accountId = profileState.user?.userId?.takeIf { it.isNotBlank() }
    val visitorId = VisitorIdFeatureStore.getVisitorIdOrNull().orEmpty()
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = LocalGlobalSnackbarHost.current
    val vip = profileState.vipStatus.isVip
    val resourceAccessKey = resourceConfig?.let(::resourcePasswordDialogKey)
    val localAuthorized = resourceAccessKey != null && AppControlStore.hasValidResourceAccess(resourceAccessKey)
    val authorizationMode = resourceConfig?.authorizationEnabled == true || resourceConfig?.pool?.authorizationEnabled == true
    val serverAuthorized = resourceConfig?.authorized == true
    val authorized = vip || if (authorizationMode) serverAuthorized else localAuthorized
    val authorizedUntil = if (authorizationMode && serverAuthorized) {
        resourceConfig?.authorizedUntil ?: 0L
    } else {
        AppControlStore.resourceAccessExpiresAt()
    }
    val refreshing = appControlState.isLoading
    val statusText = when {
        vip -> "VIP免授权"
        authorized && authorizedUntil > 0L -> "已授权 · 有效至 ${formatVipDate(authorizedUntil, includeSeconds = true)}"
        authorized -> "已授权"
        else -> "未授权"
    }
    val statusMessage = when {
        vip -> "当前账号已享有 VIP 免授权权益。"
        authorized -> "当前身份可以访问受保护资源。授权到期后，请重新前往微信小程序观看广告。"
        else -> "请在微信小程序授权中心完整观看激励视频，授权会绑定到当前账号或访客ID。"
    }
    val description = resourceConfig?.content?.trim().orEmpty()
        .ifBlank { "完整观看激励视频后，服务端会直接为当前账号或访客ID开启资源访问权限。" }
    val authorizationDescription = resourceConfig?.authorizationContent?.trim().orEmpty()
        .ifBlank { "将上面的身份ID提交到微信小程序授权中心，完整观看激励视频后即可生效。" }
    val authorizationHelpUrl = resourceConfig?.helpUrl?.trim().orEmpty()
        .takeIf { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
    val authorizationImageUrl = resourceConfig?.authorizationImageUrl?.trim().orEmpty()
    val qrContext = LocalContext.current
    val authorizationImageRequest = remember(authorizationImageUrl, qrContext) {
        ImageRequest.Builder(qrContext)
            .data(authorizationImageUrl)
            .setHeader("User-Agent", "MiaoWuFM/${BuildConfig.VERSION_NAME} (Android ${Build.VERSION.SDK_INT})")
            .build()
    }
    var authorizationQrLoading by remember(authorizationImageUrl) {
        mutableStateOf(authorizationImageUrl.isNotBlank())
    }
    var authorizationQrError by remember(authorizationImageUrl) { mutableStateOf(false) }

    fun copyIdentity(value: String, label: String) {
        if (value.isBlank()) return
        clipboardManager.setText(AnnotatedString(value))
        val host = snackbarHostState
        if (host != null) {
            scope.launch {
                host.currentSnackbarData?.dismiss()
                host.showSnackbar("${label}已复制", duration = SnackbarDuration.Short)
            }
        } else {
            AppGlobalDialog.show("${label}已复制")
        }
    }

    LaunchedEffect(Unit) {
        // 授权可能在微信小程序中刚刚完成，进入页面时先拉一次服务端权威状态。
        viewModel.loadAppControl()
    }

    AppScaffold(title = "授权中心", onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                AppNoticeCard(
                    title = resourceConfig?.title?.trim().takeIf { !it.isNullOrBlank() } ?: "资源授权",
                    message = description
                )
            }
            item {
                AppSettingsSection(title = "授权身份") {
                    if (accountId != null) {
                        AppSettingsActionRow(
                            title = "账号ID",
                            subtitle = accountId,
                            trailingText = "复制",
                            trailingTextColor = MaterialTheme.colorScheme.primary,
                            subtitleMaxLines = Int.MAX_VALUE,
                            showChevron = false,
                            isLast = visitorId.isBlank(),
                            onClick = { copyIdentity(accountId, "账号ID") }
                        )
                    }
                    AppSettingsActionRow(
                        title = "访客ID",
                        subtitle = visitorId.ifBlank { "设备ID暂不可用" },
                        trailingText = "复制".takeIf { visitorId.isNotBlank() },
                        trailingTextColor = MaterialTheme.colorScheme.primary,
                        subtitleMaxLines = Int.MAX_VALUE,
                        showChevron = false,
                        isLast = true,
                        onClick = { copyIdentity(visitorId, "访客ID") }
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppSectionCard {
                        Text(
                            "授权状态",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            statusText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = if (authorized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                        Text(
                            statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                    AppPrimaryButton(
                        text = if (refreshing) "正在刷新…" else "刷新授权状态",
                        onClick = { viewModel.loadAppControl() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !refreshing
                    )
                }
            }
            item {
                AppSectionCard {
                    Text(
                        "VIP免授权",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        if (vip) {
                            "当前账号已享有 VIP 免授权权益。"
                        } else {
                            "开通 VIP 后，VIP 有效期内无需观看广告或重复获取授权，即可直接访问受保护资源。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                    if (!vip) {
                        AppPrimaryButton(
                            text = "立即开通 VIP",
                            onClick = onOpenVip,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            if (authorizationMode && authorizationHelpUrl != null) {
                item {
                    AppSectionCard {
                        Text(
                            "微信小程序授权",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            if (authorized) {
                                "授权已生效；如需重新授权，请打开授权中心并完整观看激励视频。"
                            } else {
                                "打开授权中心，使用上方账号ID或访客ID完成一次激励视频授权。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                        AppSecondaryButton(
                            text = if (authorized) "打开授权中心" else "前往授权中心",
                            onClick = { openExternalUrl(uriHandler, authorizationHelpUrl) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            if (authorizationImageUrl.isNotBlank()) {
                item {
                    AppSectionCard {
                        Text(
                            "扫码获取授权",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            authorizationDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 160.dp, max = 300.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = authorizationImageRequest,
                                contentDescription = "扫码获取授权",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 160.dp, max = 300.dp),
                                contentScale = ContentScale.Inside,
                                onLoading = {
                                    authorizationQrLoading = true
                                    authorizationQrError = false
                                },
                                onSuccess = {
                                    authorizationQrLoading = false
                                    authorizationQrError = false
                                },
                                onError = {
                                    authorizationQrLoading = false
                                    authorizationQrError = true
                                }
                            )
                            when {
                                authorizationQrLoading -> Box(
                                    modifier = Modifier.matchParentSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SimpleCircularLoadingSpinner(
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                authorizationQrError -> Box(
                                    modifier = Modifier.matchParentSize().padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "二维码加载失败，请检查网络后重试",
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun File.safeSize(): Long {
    if (!exists()) return 0L
    if (isFile) return length()
    return listFiles()?.sumOf { it.safeSize() } ?: 0L
}

private fun File.deleteChildren() {
    listFiles()?.forEach { runCatching { it.deleteRecursively() } }
}

private fun formatByteSize(size: Long): String {
    val mb = size / 1024.0 / 1024.0
    return if (mb >= 1) String.format(Locale.US, "%.2f MB", mb) else "${size / 1024} KB"
}

// PROFILE_STANDARD_ACTION_UI：
/*
 * “我的”页及账号相关弹窗的标准文字按钮。
 * 后续新增同类型文字操作时优先复用本控件，避免直接使用裸 TextButton 导致 UI 不统一。
 */
@Composable
private fun ProfilePlainTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
    noClickEffect: Boolean = false
) {
    val clickModifier = if (noClickEffect) {
        Modifier.appSilentClickable(enabled = enabled, onClick = onClick)
    } else {
        Modifier.appSilentClickable(enabled = enabled, onClick = onClick)
    }
    Text(
        text = text,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .then(clickModifier)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        color = if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

// PROFILE_STANDARD_ACTION_UI：
/*
 * “我的”页及账号相关弹窗的标准主按钮。
 * 需要突出的一步操作统一使用本控件；不要在同类弹窗里直接写裸 Button，以免圆角、高度、颜色规范不一致。
 */
@Composable
private fun ProfilePrimaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    AppPrimaryButton(
        text = text,
        onClick = onClick,
        modifier = modifier.heightIn(min = 42.dp),
        enabled = enabled
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PasswordResetDialog(
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onRequestPasswordReset: (String) -> Unit,
    onResetPassword: (String, String, String, String) -> Unit
) {
    var resetEmail by remember { mutableStateOf("") }
    var resetCode by remember { mutableStateOf("") }
    var resetPassword by remember { mutableStateOf("") }
    var resetConfirm by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { false }
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, _ -> change.consume() }
                }
                .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        MiaoWuIcons.Email,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                text = "找回密码",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "验证码会发送到已绑定邮箱，验证后直接设置新密码。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AppTextField(
                value = resetEmail,
                onValueChange = { resetEmail = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "绑定邮箱",
                enabled = !isLoading
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppTextField(
                    value = resetCode,
                    onValueChange = { resetCode = it },
                    modifier = Modifier.weight(1f),
                    placeholder = "验证码",
                    enabled = !isLoading
                )
                AppSingleLineActionButton(
                    text = "获取验证码",
                    onClick = { onRequestPasswordReset(resetEmail) },
                    enabled = !isLoading,
                    modifier = Modifier.width(112.dp)
                )
            }

            AppPasswordTextField(
                value = resetPassword,
                onValueChange = { resetPassword = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "新密码，至少 6 位",
                enabled = !isLoading
            )
            AppPasswordTextField(
                value = resetConfirm,
                onValueChange = { resetConfirm = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "再次输入新密码",
                enabled = !isLoading
            )

            Spacer(Modifier.height(2.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .then(
                        if (!isLoading) Modifier.appSilentClickable {
                            onResetPassword(resetEmail, resetCode, resetPassword, resetConfirm)
                        } else Modifier
                    ),
                shape = CircleShape,
                color = if (!isLoading) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                contentColor = MaterialTheme.colorScheme.onPrimary,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isLoading) "处理中…" else "确认新密码",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = "返回登录",
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .appSilentClickable(enabled = !isLoading, onClick = onDismiss)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
@Composable
private fun DeviceLoginAccountPickerDialog(
    accounts: List<DeviceLoginAccount>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    AppAlertDialog(
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp,
        onDismissRequest = onDismiss,
        autoScrollText = false,
        title = { Text("选择要登录的账号") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        "当前设备存在多个云账号登录记录，请选择需要恢复登录的账号。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(accounts, key = { it.account }) { account ->
                    AppListItemSurface(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onSelect(account.account) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            account.avatarUrl.takeIf { it.isNotBlank() }?.let { avatar ->
                                ProfileFastAvatarImage(
                                    url = avatar,
                                    modifier = Modifier.size(38.dp),
                                    contentDescription = null
                                )
                            } ?: Surface(
                                modifier = Modifier.size(38.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.default_avatar_miaowu),
                                    contentDescription = "默认头像",
                                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = account.nickname.ifBlank { account.account },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = account.account,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(MiaoWuIcons.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogButtonRow(
                confirmText = "关闭",
                onConfirm = onDismiss
            )
        },
        dismissButton = { }
    )
}

@Composable
fun CoinShopPage(
    viewModel: MainViewModel,
    bottomContentPadding: Dp,
    onBack: () -> Unit
) {
    val state by viewModel.coinShopState.collectAsStateWithLifecycle()
    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val data = state.data
    val wallet = data?.wallet ?: profile.coinWallet

    LaunchedEffect(Unit) {
        viewModel.loadCoinShop()
    }

    Box(Modifier.fillMaxSize()) {
        AppScaffold(title = "喵币商城", onBack = onBack) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = bottomContentPadding + 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AppSettingsSection(title = "账户") {
                        AppSettingsActionRow(
                            title = "喵币余额",
                            subtitle = "商城购买会直接从当前喵币余额扣除",
                            trailingText = "${wallet.balance} 喵币",
                            showChevron = false,
                            isLast = true,
                            onClick = {}
                        )
                    }
                }

                data?.subtitleRequest?.let { quota ->
                    item {
                        AppSettingsSection(title = "求字幕次数") {
                            AppSettingsActionRow(
                                title = if (quota.isVip) "VIP 今日求字幕" else "今日求字幕",
                                subtitle = "今日已用 ${quota.dailyUsed}/${quota.dailyLimit} 次，免费剩余 ${quota.dailyRemaining} 次；已购买字幕配额 ${quota.purchasedRemaining} 次",
                                trailingText = "共 ${quota.totalRemaining} 次",
                                showChevron = false,
                                subtitleMaxLines = Int.MAX_VALUE,
                                isLast = true,
                                onClick = {}
                            )
                        }
                    }
                }

                if (!state.error.isNullOrBlank() && data == null) {
                    item {
                        Text(
                            text = state.error.orEmpty(),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                val products = data?.products.orEmpty()
                if (data != null && products.isEmpty()) {
                    item {
                        AppSearchEmptyState(
                            modifier = Modifier.fillMaxWidth().height(220.dp),
                            title = "暂无可购买商品",
                            subtitle = "商品上架后会显示在这里"
                        )
                    }
                }

                items(products, key = { it.key }) { product ->
                    val currentQuota = when (product.key) {
                        "download" -> data?.quotas?.download ?: 0
                        "subtitle" -> data?.quotas?.subtitle ?: 0
                        else -> 0
                    }
                    AppSettingsSection(title = product.title.ifBlank { "配额商品" }) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (product.description.isNotBlank()) {
                                Text(
                                    text = product.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "当前剩余 $currentQuota 次 · 每次购买增加 ${product.quota} 次",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AppPrimaryButton(
                                text = if (product.enabled) "${product.price} 喵币购买" else "商品已下架",
                                onClick = {
                                    viewModel.purchaseCoinShopProduct(product.key) { _, message ->
                                        if (message.isNotBlank()) viewModel.showMessage(message)
                                    }
                                },
                                enabled = product.enabled && !state.isPurchasing,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        if (state.isLoading || state.isPurchasing) {
            FanjiaoLoadingOverlay()
        }
    }
}

@Composable
fun CloudLoginPage(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenRegister: () -> Unit,
    onLoginSuccess: () -> Unit
) {
    val state by viewModel.profileState.collectAsStateWithLifecycle()
    val deviceIdFeatureState by DeviceIdFeatureStore.state.collectAsStateWithLifecycle()
    val pendingInviteCode by CloudAccountStore.pendingInviteCodeFlow.collectAsStateWithLifecycle()

    LaunchedEffect(state.isCloudLoggedIn) {
        if (state.isCloudLoggedIn) onLoginSuccess()
    }
    LaunchedEffect(pendingInviteCode) {
        if (pendingInviteCode.filter { it.isLetterOrDigit() }.take(8).length == 8) {
            onOpenRegister()
        }
    }

    var legalDocument by rememberSaveable { mutableStateOf<LegalDocumentKind?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    val loginListState = rememberLazyListState()

    if (showResetDialog) {
        PasswordResetDialog(
            isLoading = state.isLoading,
            onDismiss = { showResetDialog = false },
            onRequestPasswordReset = viewModel::requestCloudPasswordReset,
            onResetPassword = viewModel::resetCloudPasswordByEmail
        )
    }

    if (state.showDeviceLoginAccountPicker) {
        DeviceLoginAccountPickerDialog(
            accounts = state.deviceLoginAccounts,
            onDismiss = viewModel::dismissDeviceLoginAccountPicker,
            onSelect = viewModel::selectDeviceLoginAccount
        )
    }

    Box(Modifier.fillMaxSize()) {
        MiaoWuScreenBackground {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { padding ->
                LazyColumn(
                    state = loginListState,
                    modifier = Modifier.fillMaxSize().padding(padding),
                ) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().fillParentMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            CloudLoginExperiencePage(
                                isLoading = state.isLoading,
                                oldDeviceLoginEnabled = deviceIdFeatureState.oldDeviceLoginEnabled,
                                oldDeviceLoginDisabledReason = deviceIdFeatureState.disabledReason,
                                onBack = onBack,
                                onLogin = viewModel::cloudLogin,
                                onDeviceLogin = viewModel::cloudDeviceLogin,
                                onOpenRegister = onOpenRegister,
                                onOpenPasswordReset = { showResetDialog = true },
                                onOpenUserAgreement = { legalDocument = LegalDocumentKind.UserAgreement },
                                onOpenPrivacyPolicy = { legalDocument = LegalDocumentKind.PrivacyPolicy }
                            )
                        }
                    }
                }
            }
        }

        AppPageCoverHost(
            target = legalDocument,
            modifier = Modifier.zIndex(20f)
        ) { document ->
            LegalDocumentPage(kind = document, onBack = { legalDocument = null })
        }

        if (state.isLoading) {
            FanjiaoLoadingOverlay()
        }
    }
}

@Composable
fun CloudRegisterPage(
    viewModel: MainViewModel,
    onBackToLogin: () -> Unit,
    onRegisterSuccess: () -> Unit
) {
    val state by viewModel.profileState.collectAsStateWithLifecycle()
    val appControlState by viewModel.appControlState.collectAsStateWithLifecycle()
    val pendingInviteCode by CloudAccountStore.pendingInviteCodeFlow.collectAsStateWithLifecycle()
    val registerListState = rememberLazyListState()
    var legalDocument by rememberSaveable { mutableStateOf<LegalDocumentKind?>(null) }

    LaunchedEffect(state.isCloudLoggedIn) {
        if (state.isCloudLoggedIn) onRegisterSuccess()
    }

    Box(Modifier.fillMaxSize()) {
        MiaoWuScreenBackground {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { padding ->
                LazyColumn(
                    state = registerListState,
                    modifier = Modifier.fillMaxSize().padding(padding),
                ) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().fillParentMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            CloudRegisterExperiencePage(
                                isLoading = state.isLoading,
                                pendingInviteCode = pendingInviteCode,
                                accountRule = appControlState.config?.accountRule ?: AccountRuleConfig(enabled = false),
                                onRegister = viewModel::cloudRegister,
                                onOpenLogin = onBackToLogin,
                                onOpenUserAgreement = { legalDocument = LegalDocumentKind.UserAgreement },
                                onOpenPrivacyPolicy = { legalDocument = LegalDocumentKind.PrivacyPolicy }
                            )
                        }
                    }
                }
            }
        }

        AppPageCoverHost(
            target = legalDocument,
            modifier = Modifier.zIndex(20f)
        ) { document ->
            LegalDocumentPage(kind = document, onBack = { legalDocument = null })
        }

        if (state.isLoading) {
            FanjiaoLoadingOverlay()
        }
    }
}
private fun normalizeAvatarUrl(raw: String?): String? = AvatarUrlResolver.resolve(raw)

@Composable
private fun ProfileFastAvatarImage(
    url: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val context = LocalContext.current
    val normalized = remember(url) { normalizeAvatarUrl(url) }
    val model = remember(normalized) {
        normalized?.let {
            ImageRequest.Builder(context)
                .data(it)
                .memoryCacheKey(it)
                .diskCacheKey(it)
                .crossfade(false)
                .allowHardware(false)
                .build()
        }
    }
    if (model != null) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            modifier = modifier
                .clip(CircleShape)
                .border(0.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
            contentScale = ContentScale.Crop
        )
    }
}

private fun accountRenameHint(rule: AccountRuleConfig): String {
    val normalDays = rule.normalRenameCycleDays.coerceAtLeast(1)
    val normalCount = rule.normalRenameMaxCount.coerceAtLeast(0)
    val vipDays = rule.vipRenameCycleDays.coerceAtLeast(1)
    val vipCount = rule.vipRenameMaxCount.coerceAtLeast(0)
    val normalRule = if (normalCount == 0) {
        "普通用户每 $normalDays 天修改次数不受限制"
    } else {
        "普通用户每 $normalDays 天最多可修改 $normalCount 次"
    }
    val vipRule = if (vipCount == 0) {
        "VIP 每 $vipDays 天修改次数不受限制"
    } else {
        "VIP 每 $vipDays 天最多可修改 $vipCount 次"
    }
    val formatMessage = rule.message.ifBlank { "账号名只能包含数字和字母" }
    val custom = rule.renameHint.trim()
    if (custom.isBlank()) return "$normalRule；$vipRule。$formatMessage。"
    return custom
        .replace("{normalDays}", normalDays.toString())
        .replace("{normalCount}", normalCount.toString())
        .replace("{vipDays}", vipDays.toString())
        .replace("{vipCount}", vipCount.toString())
        .replace("{normalRule}", normalRule)
        .replace("{vipRule}", vipRule)
        .replace("{formatMessage}", formatMessage)
}

@Composable
private fun CloudProfileCard(
    nickname: String,
    account: String,
    avatarUrl: String?,
    rawAvatarUrl: String?,
    email: String,
    isAdmin: Boolean,
    adminBadge: String,
    isCertified: Boolean,
    certificationLabel: String,
    certificationEntryEnabled: Boolean,
    avatarVersion: Long,
    favoriteCount: Long,
    historyCount: Long,
    vipStatus: VipStatus,
    coinWallet: com.miaowufm.player.data.model.CoinWallet,
    isLoading: Boolean,
    showEmailBindGuide: Boolean,
    emailBindGuideMessage: String,
    showAccountNormalizeGuide: Boolean,
    accountNormalizeGuideMessage: String,
    accountRule: AccountRuleConfig,
    onDismissEmailBindGuide: () -> Unit,
    onDismissAccountNormalizeGuide: () -> Unit,
    unreadMessageCount: Int,
    onSignInCoin: () -> Unit,
    onUpdateNickname: (String) -> Unit,
    onChangeAccount: (String) -> Unit,
    onSyncQqInfo: () -> Unit,
    onBindEmail: (String) -> Unit,
    onChangePassword: (String, String, String) -> Unit,
    onOpenVipCenter: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenContact: () -> Unit,
    onOpenUpdateLogs: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenInvite: () -> Unit,
    onOpenCertification: () -> Unit,
    onUploadAvatar: () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    var showEdit by remember { mutableStateOf(false) }
    var showChangeAccount by remember { mutableStateOf(false) }
    var showBindEmail by remember { mutableStateOf(false) }
    var showChangePassword by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val avatarCandidates = remember(avatarUrl, rawAvatarUrl, avatarVersion) {
        val remote = normalizeAvatarUrl(avatarUrl)
        val rawRemote = normalizeAvatarUrl(rawAvatarUrl)
        // 头像只使用服务端返回的公开可访问地址，不再使用本地 file:// 图片兜底。
        // 如果这里仍然 404，说明服务端保存文件路径或公开访问路由异常，不能用本地图片掩盖问题。
        val list = listOfNotNull(rawRemote, remote)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        list
    }
    var avatarCandidateIndex by remember(avatarCandidates, avatarVersion) { mutableStateOf(0) }
    val avatarModel = remember(avatarCandidates, avatarCandidateIndex, avatarVersion) {
        avatarCandidates.getOrNull(avatarCandidateIndex)?.let { candidate ->
            ImageRequest.Builder(context)
                .data(candidate)
                .memoryCacheKey("$candidate#$avatarVersion")
                .diskCacheKey("$candidate#$avatarVersion")
                .crossfade(false)
                .allowHardware(false)
                .build()
        }
    }
    var editedNickname by remember(nickname) { mutableStateOf(nickname) }
    var editedAccount by remember(account) { mutableStateOf(account) }
    var bindEmailValue by remember(email) { mutableStateOf(email) }
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    LaunchedEffect(email, showEmailBindGuide) {
        if (email.isNotBlank() && showEmailBindGuide) {
            onDismissEmailBindGuide()
        }
    }

    if (showEmailBindGuide && email.isBlank()) {
        AppProfileNoticeBottomSheet(
            title = "登录成功",
            message = emailBindGuideMessage.ifBlank { "请尽快绑定邮箱，防止以后忘记密码或设备丢失后无法找回账号。" },
            supportingText = "安全提醒：不要把账号借给别人，避免账号被他人直接使用。",
            supportingIsError = true,
            confirmText = "绑定邮箱",
            onConfirm = {
                onDismissEmailBindGuide()
                showBindEmail = true
            },
            onDismiss = onDismissEmailBindGuide,
            showIcon = false
        )
    }

    if (showAccountNormalizeGuide) {
        AppProfileNoticeBottomSheet(
            title = "账号名需要规范化",
            message = accountNormalizeGuideMessage.ifBlank { "当前账号名不符合新的账号规范，请修改为 3-32 位数字和字母，修改后登录和找回账号会更稳定。" },
            supportingText = "不会影响你的会员、收藏、历史和邀请数据，只是把登录账号改成规范格式。",
            confirmText = "去修改",
            onConfirm = {
                onDismissAccountNormalizeGuide()
                showChangeAccount = true
            },
            onDismiss = onDismissAccountNormalizeGuide
        )
    }


    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.padding(horizontal = 20.dp)) {
            AppProfileIdentityCard(
                nickname = nickname,
                account = account,
                avatarContent = {
                    Image(
                        painter = painterResource(R.drawable.default_avatar_miaowu),
                        contentDescription = "默认头像",
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    if (avatarModel != null) {
                        AsyncImage(
                            model = avatarModel,
                            contentDescription = "头像",
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop,
                            onError = {
                                if (avatarCandidateIndex < avatarCandidates.lastIndex) avatarCandidateIndex += 1
                            }
                        )
                    }
                    if (isLoading) {
                        MiaoWuLoadingIndicator(compact = true, size = 20.dp)
                    }
                },
                badgeContent = {
                    if (isAdmin) AdminBadge(label = adminBadge)
                    if (!isAdmin && isCertified) CertificationBadge(label = certificationLabel)
                    if (!isAdmin && vipStatus.isVip) ProfileVipBadge(vipStatus)
                },
                metrics = listOf(
                    AppProfileMetricItem(
                        value = favoriteCount.toString(),
                        label = "收藏",
                        iconRes = MiaoWuIcons.Favorite,
                        onClick = onOpenFavorites
                    ),
                    AppProfileMetricItem(
                        value = historyCount.toString(),
                        label = "历史",
                        iconRes = MiaoWuIcons.History,
                        onClick = onOpenHistory
                    ),
                    AppProfileMetricItem(
                        value = coinWallet.balance.toString(),
                        label = "喵币",
                        iconRes = MiaoWuIcons.Coin,
                        onClick = onSignInCoin
                    )
                ),
                onOpenProfile = { showEdit = true },
                onAvatarClick = onUploadAvatar
            )
        }

        Box(Modifier.padding(horizontal = 20.dp)) {
            AppProfileMembershipCard(
                title = if (vipStatus.isVip) "会员权益已开启" else "开启会员权益",
                subtitle = when {
                    !vipStatus.isVip -> "免密码等会员能力，按需开启"
                    vipStatus.vipPermanent -> "VIP 永久有效"
                    vipStatus.vipExpireAt > 0L -> "有效期至 ${formatVipDate(vipStatus.vipExpireAt)}"
                    else -> "VIP 已开通"
                },
                actionText = if (vipStatus.isVip) "查看权益" else "立即开通",
                onClick = onOpenVipCenter
            )
        }

        AppSectionHeader(
            title = "常用功能",
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Box(Modifier.padding(horizontal = 20.dp)) {
            AppProfileQuickActionGrid(
                items = listOf(
                    AppProfileQuickAction("邀请有礼", R.drawable.profile_action_invite, onOpenInvite),
                    AppProfileQuickAction("下载管理", R.drawable.profile_action_downloads, onOpenDownloads),
                    AppProfileQuickAction("消息中心", R.drawable.profile_action_messages, onOpenMessages, unreadMessageCount),
                    AppProfileQuickAction("我的设备", R.drawable.profile_action_devices, onOpenDevices)
                )
            )
        }

        Box(Modifier.padding(horizontal = 20.dp)) {
            AppSettingsSection(title = "账号与服务") {
                AppSettingsActionRow(
                    title = if (email.isBlank()) "绑定邮箱" else "更换邮箱",
                    iconRes = R.drawable.profile_action_email,
                    iconSize = 30.dp,
                    trailingText = email.ifBlank { "未绑定" },
                    isLast = false,
                    onClick = { showBindEmail = true }
                )
                AppSettingsActionRow(
                    title = "修改账号名",
                    iconRes = R.drawable.profile_action_edit,
                    iconSize = 30.dp,
                    trailingText = account,
                    isLast = false,
                    onClick = { showChangeAccount = true }
                )
                AppSettingsActionRow(
                    title = "修改密码",
                    iconRes = R.drawable.profile_action_password,
                    iconSize = 30.dp,
                    isLast = !certificationEntryEnabled,
                    onClick = { showChangePassword = true }
                )
                if (certificationEntryEnabled) {
                    AppSettingsActionRow(
                        title = "答题认证",
                        iconRes = R.drawable.profile_action_certification,
                        iconSize = 30.dp,
                        trailingText = if (isCertified) certificationLabel else "未认证",
                        isLast = true,
                        onClick = onOpenCertification
                    )
                }
            }
        }

        Box(Modifier.padding(horizontal = 20.dp)) {
            AppSettingsSection(title = "服务与支持") {
                AppSettingsActionRow(
                    title = "联系我们",
                    iconRes = R.drawable.profile_action_contact,
                    iconSize = 30.dp,
                    isLast = false,
                    onClick = onOpenContact
                )
                AppSettingsActionRow(
                    title = "更新日志",
                    iconRes = R.drawable.profile_action_updates,
                    iconSize = 30.dp,
                    isLast = true,
                    onClick = onOpenUpdateLogs
                )
            }
        }

        Box(Modifier.padding(horizontal = 20.dp)) {
            AppSettingsSection(title = "账号安全") {
                AppSettingsActionRow(
                    title = "退出登录",
                    iconRes = R.drawable.profile_action_logout,
                    iconSize = 30.dp,
                    showChevron = false,
                    isLast = false,
                    onClick = onLogout
                )
                AppSettingsActionRow(
                    title = "注销账号",
                    iconRes = R.drawable.profile_action_delete_account,
                    iconSize = 30.dp,
                    showChevron = false,
                    isLast = true,
                    onClick = onDeleteAccount
                )
            }
        }

        if (showEdit) {
            AppProfileFormBottomSheet(
                title = "编辑资料",
                subtitle = "修改昵称，或同步已绑定的 QQ 资料",
                confirmText = "保存",
                onDismiss = { showEdit = false },
                onConfirm = {
                    showEdit = false
                    onUpdateNickname(editedNickname)
                }
            ) {
                AppTextField(
                    value = editedNickname,
                    onValueChange = { editedNickname = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "昵称"
                )
                AppSingleLineActionButton(
                    text = "同步 QQ 信息",
                    onClick = {
                        showEdit = false
                        onSyncQqInfo()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (showChangeAccount) {
            AppProfileFormBottomSheet(
                title = "修改账号名",
                subtitle = "账号名用于登录和找回账号",
                confirmText = "保存",
                onDismiss = { showChangeAccount = false },
                onConfirm = {
                    showChangeAccount = false
                    onChangeAccount(editedAccount)
                }
            ) {
                AppTextField(
                    value = editedAccount,
                    onValueChange = { value -> editedAccount = value.filter { it.isLetterOrDigit() }.take(32).lowercase() },
                    modifier = Modifier.fillMaxWidth(),
                    label = "新账号名",
                    singleLine = true
                )
                Text(
                    accountRenameHint(accountRule),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (showBindEmail) {
            AppProfileFormBottomSheet(
                title = if (email.isBlank()) "绑定邮箱" else "更换绑定邮箱",
                subtitle = "邮箱可用于找回账号和接收安全确认",
                confirmText = if (email.isBlank()) "绑定" else "更换",
                onDismiss = { showBindEmail = false },
                onConfirm = {
                    showBindEmail = false
                    onBindEmail(bindEmailValue)
                }
            ) {
                AppTextField(
                    value = bindEmailValue,
                    onValueChange = { bindEmailValue = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "邮箱地址",
                    singleLine = true
                )
            }
        }

        if (showChangePassword) {
            AppProfileFormBottomSheet(
                title = "修改密码",
                subtitle = "修改后请使用新密码登录",
                confirmText = "保存",
                onDismiss = { showChangePassword = false },
                onConfirm = {
                    onChangePassword(oldPassword, newPassword, confirmPassword)
                    showChangePassword = false
                    oldPassword = ""
                    newPassword = ""
                    confirmPassword = ""
                }
            ) {
                AppPasswordTextField(
                    value = oldPassword,
                    onValueChange = { oldPassword = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "原密码"
                )
                AppPasswordTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "新密码，至少 6 位"
                )
                AppPasswordTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "确认新密码"
                )
            }
        }

    }
}

@Composable
fun MyDevicesPage(
    payload: UserDevicePayload,
    isLoading: Boolean,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRemove: (String) -> Unit
) {
    var hasCompletedInitialLoad by rememberSaveable {
        mutableStateOf(!isLoading || payload.devices.isNotEmpty())
    }
    LaunchedEffect(isLoading) {
        if (!isLoading) hasCompletedInitialLoad = true
    }
    val initialLoading = isLoading && !hasCompletedInitialLoad

    AppScaffold(
        title = "我的设备",
        onBack = onBack
    ) { padding ->
        AppPullRefreshBox(
            refreshing = isLoading && !initialLoading,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (initialLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    MiaoWuLoadingIndicator(
                        compact = false,
                        size = MiaoWuPageLoadingSize,
                        message = MiaoWuLoadingPageMessage
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 12.dp,
                        bottom = bottomContentPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        AppSectionHeader(
                            title = "设备状态",
                            subtitle = "已登录 ${payload.deviceCount}/${payload.maxDevices}"
                        )
                    }
                    if (payload.devices.isEmpty()) {
                        item {
                            DeviceEmptyState(
                                modifier = Modifier
                                    .fillParentMaxHeight(0.68f)
                                    .padding(bottom = 12.dp)
                            )
                        }
                    } else {
                        items(payload.devices, key = { it.deviceId }) { device ->
                            DeviceRecordCard(
                                device = device,
                                onRemove = { onRemove(device.deviceId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceEmptyState(
    modifier: Modifier = Modifier
) {
    val illustrationRes = R.drawable.xiaomiao_device_empty


    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            XiaomiaoIllustration(illustrationRes)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "暂无设备记录",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "重新登录后会自动登记当前设备",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DeviceRecordCard(
    device: UserDeviceInfo,
    onRemove: () -> Unit
) {
    val isDarkTheme = isSystemInDarkTheme()
    val clipboardManager = LocalClipboardManager.current
    val globalSnackbarHostState = LocalGlobalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val displayDeviceName = remember(device.deviceName) { cleanDeviceDisplayName(device.deviceName) }
    val androidVersion = remember(device.deviceName, device.userAgent) { extractAndroidVersion(device.deviceName, device.userAgent) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = if (isDarkTheme) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(Modifier.size(42.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            R.drawable.ic_webicon_device,
                            contentDescription = null,
                            modifier = Modifier.size(17.33.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            displayDeviceName.ifBlank { "未知设备" },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (device.current) {
                            Surface(
                                modifier = Modifier.width(54.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    "当前",
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip
                                )
                            }
                        }
                    }
                    Text(
                        text = "设备ID：${device.deviceId}",
                        modifier = Modifier.appSilentClickable(enabled = device.deviceId.isNotBlank()) {
                            clipboardManager.setText(AnnotatedString(device.deviceId))
                            val host = globalSnackbarHostState
                            if (host != null) {
                                scope.launch {
                                    host.currentSnackbarData?.dismiss()
                                    host.showSnackbar("设备ID已复制", duration = SnackbarDuration.Short)
                                }
                            } else {
                                AppGlobalDialog.show("设备ID已复制")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (androidVersion.isNotBlank()) {
                Text(
                    "安卓版本：$androidVersion",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                "首次登录：${formatDate(device.createdAt)} · 最近活跃：${formatDate(device.lastSeenAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (device.userAgent.isNotBlank()) {
                Text(
                    device.userAgent,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppSingleLineActionButton(
                    text = if (device.current) "当前设备" else "移除设备",
                    onClick = onRemove,
                    enabled = !device.current,
                    contentColor = if (device.current) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            }
        }
    }
}

private fun cleanDeviceDisplayName(raw: String): String {
    var value = raw.trim()
    value = value.replace(Regex("""\s*[·•]\s*Android\s*\d+(?:\.\d+)*""", RegexOption.IGNORE_CASE), "")
    value = value.replace(Regex("""\s*-\s*Android\s*\d+(?:\.\d+)*""", RegexOption.IGNORE_CASE), "")
    value = value.replace(Regex("""\s+Android\s*\d+(?:\.\d+)*""", RegexOption.IGNORE_CASE), "")
    return value.ifBlank { raw.trim().ifBlank { "未知设备" } }
}

private fun extractAndroidVersion(deviceName: String, userAgent: String): String {
    val combined = listOf(deviceName, userAgent).joinToString(" ")
    val match = Regex("""Android\s*([0-9]+(?:\.[0-9]+)*)""", RegexOption.IGNORE_CASE).find(combined)
    return match?.groupValues?.getOrNull(1).orEmpty()
}

@Composable
fun MessageCenterPage(
    messages: List<UserMessage>,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onMarkAllRead: () -> Unit,
    onMessageClick: (UserMessage) -> Unit,
    onOpenMessage: (UserMessage) -> Unit,
    onOpenUser: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    val officialMessages = remember(messages) { messages.filter { it.isOfficialMessage } }
    val systemMessages = remember(messages) { messages.filter { it.isSystemMessage } }
    val categoryMessages = if (selectedTab == 0) officialMessages else systemMessages
    val categoryUnreadCounts = remember(officialMessages, systemMessages) {
        listOf(
            officialMessages.count { it.unread },
            systemMessages.count { it.unread }
        )
    }
    val recentSenders = remember(systemMessages) {
        systemMessages
            .filter { !it.fromAvatarUrl.isNullOrBlank() || it.fromNickname.isNotBlank() }
            .distinctBy { it.fromUserId.ifBlank { it.fromNickname.ifBlank { it.fromAvatarUrl.orEmpty() } } }
            .take(12)
    }
    AppScaffold(
        title = "消息中心",
        onBack = onBack
    ) { padding ->
        AppPullRefreshBox(
            refreshing = false,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item {
                    MessageCategoryGrid(
                        selectedIndex = selectedTab,
                        unreadCounts = categoryUnreadCounts,
                        onSelected = { selectedTab = it.coerceIn(0, 1) }
                    )
                }
                if (selectedTab == 1 && recentSenders.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("最近联系", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                items(recentSenders, key = { it.id.ifBlank { it.fromUserId.ifBlank { it.fromNickname } } }) { message ->
                                    Column(
                                        modifier = Modifier.width(58.dp).appSilentClickable {
                                            onMessageClick(message)
                                            if (message.fromUserId.isNotBlank()) onOpenUser(message.fromUserId) else onOpenMessage(message)
                                        },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            modifier = Modifier.size(52.dp),
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primaryContainer)
                                        ) {
                                            val avatar = message.fromAvatarUrl?.takeIf { it.isNotBlank() }
                                            if (avatar != null) ProfileFastAvatarImage(url = avatar, modifier = Modifier.fillMaxSize())
                                            else Image(
                                                painter = painterResource(R.drawable.default_avatar_miaowu),
                                                contentDescription = "默认头像",
                                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                                contentScale = ContentScale.Crop
                                            )
                                        }
                                        Text(message.fromNickname.ifBlank { "系统" }, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    AppSectionHeader(
                        title = if (selectedTab == 0) "官方消息" else "系统消息",
                        subtitle = if (categoryMessages.isEmpty()) "暂时没有新消息" else "${categoryMessages.size} 条消息",
                        actionText = if (messages.any { it.unread }) "全部已读" else null,
                        onAction = if (messages.any { it.unread }) onMarkAllRead else null
                    )
                }
                if (categoryMessages.isEmpty()) {
                    item {
                        MessageCenterEmptyState(
                            title = if (selectedTab == 0) "暂无官方消息" else "暂无系统消息",
                            modifier = Modifier.fillMaxWidth().height(210.dp)
                        )
                    }
                } else {
                    itemsIndexed(
                        items = categoryMessages,
                        key = { index, message -> message.id.ifBlank { "message_${selectedTab}_$index" } }
                    ) { _, message ->
                        MessageCard(
                            message = message,
                            onOpenUser = onOpenUser,
                            onClick = {
                                onMessageClick(message)
                                onOpenMessage(message)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageCenterEmptyState(
    title: String,
    modifier: Modifier = Modifier
) {
    val illustrationRes = R.drawable.xiaomiao_message_empty

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            XiaomiaoIllustration(illustrationRes)
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "暂时没有新消息",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MessageCategoryGrid(
    selectedIndex: Int,
    unreadCounts: List<Int>,
    onSelected: (Int) -> Unit
) {
    // 消息中心分类图标保持与原“新增粉丝 / 收到喜欢 / 收到评论”同一套固定商业化配色。
    // 不跟随主题色变化，避免官方/系统消息在不同主题下与其余消息类别风格割裂。
    val specs = listOf(
        Triple("官方消息", MiaoWuIcons.Campaign, Color(0xFF6C91FF)),
        Triple("系统消息", MiaoWuIcons.Info, Color(0xFF8F7CF6))
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        specs.forEachIndexed { index, spec ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .appSilentClickable { onSelected(index) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box {
                    Surface(
                        modifier = Modifier.size(50.dp),
                        shape = RoundedCornerShape(15.dp),
                        color = if (selectedIndex == index) spec.third else spec.third.copy(alpha = 0.82f),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                spec.second,
                                contentDescription = spec.first,
                                modifier = Modifier.size(23.dp),
                                tint = Color.White
                            )
                        }
                    }
                    val unread = unreadCounts.getOrElse(index) { 0 }
                    if (unread > 0) {
                        Surface(
                            modifier = Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error
                        ) {
                            Text(unread.coerceAtMost(99).toString(), Modifier.padding(horizontal = 5.dp, vertical = 1.dp), color = MaterialTheme.colorScheme.onError, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Text(spec.first, style = MaterialTheme.typography.labelMedium, fontWeight = if (selectedIndex == index) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun MessageCard(
    message: UserMessage,
    onOpenUser: (String) -> Unit = {},
    onClick: () -> Unit
) {
    AppCard(onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Surface(
                Modifier.size(44.dp).then(
                    if (message.fromUserId.isNotBlank()) Modifier.appSilentClickable { onOpenUser(message.fromUserId) }
                    else Modifier
                ),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary)
            ) {
                val fromAvatar = message.fromAvatarUrl?.takeIf { it.isNotBlank() }
                if (fromAvatar != null) {
                    ProfileFastAvatarImage(url = fromAvatar, modifier = Modifier.fillMaxSize())
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (message.isOfficialMessage) MiaoWuIcons.Campaign else MiaoWuIcons.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        message.title.ifBlank { if (message.isOfficialMessage) "官方消息" else "系统消息" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (message.unread) {
                        Surface(shape = CircleShape, color = Color(0xFFE53935)) {
                            Box(Modifier.size(8.dp))
                        }
                    }
                }
                Text(
                    "发布时间：${formatMessagePublishedAt(message.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (message.fromNickname.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            message.fromNickname,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (message.fromIsAdmin) {
                            AdminBadge(label = message.fromAdminBadge.ifBlank { "管理员" })
                        } else if (message.fromIsVip) {
                            ProfileVipCircleBadge(label = "月", tier = VipDisplayBadgeTier.MONTH, size = 18.dp)
                        }
                    }
                }
                Text(
                    message.previewText,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MessageDetailPage(
    message: UserMessage,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onAction: (UserMessage) -> Unit
) {
    AppScaffold(
        title = if (message.isOfficialMessage) "官方消息" else "系统消息",
        onBack = onBack
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AppSectionCard(
                    contentPadding = PaddingValues(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(message.title.ifBlank { "消息详情" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "发布时间：${formatMessagePublishedAt(message.createdAt)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!message.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = message.imageUrl,
                            contentDescription = message.title,
                            modifier = Modifier.fillMaxWidth().height(180.dp).clip(MaterialTheme.shapes.extraLarge),
                            contentScale = ContentScale.Crop
                        )
                    }
                    MessageMarkdownContent(
                        content = message.content,
                        contentType = message.contentType,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val hasAction = (message.actionType != "none" && message.actionValue.isNotBlank()) || !message.dramaId.isNullOrBlank()
                    if (hasAction) {
                        AppPrimaryButton(
                            text = message.actionText.ifBlank { "立即查看" },
                            onClick = { onAction(message) },
                            modifier = Modifier.fillMaxWidth(),
                            icon = MiaoWuIcons.OpenInNew
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VipCenterPage(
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
    onShowPaymentDialog: (String) -> Unit
) {
    var showVipServiceAgreement by rememberSaveable { mutableStateOf(false) }

    if (showVipServiceAgreement) {
        LegalDocumentPage(
            kind = LegalDocumentKind.MembershipServiceAgreement,
            onBack = { showVipServiceAgreement = false },
            bottomContentPadding = bottomContentPadding
        )
        return
    }

    VipCenterExperiencePage(
        vipStatus = vipStatus,
        vipPlans = vipPlans,
        lastOrder = lastOrder,
        isLoading = isLoading,
        visiblePaymentOrderNo = visiblePaymentOrderNo,
        isOpeningPaymentDialog = isOpeningPaymentDialog,
        bottomContentPadding = bottomContentPadding,
        onBack = onBack,
        onRedeemCard = onRedeemCard,
        onCreateOrder = onCreateOrder,
        onRefreshOrder = onRefreshOrder,
        onPaymentDialogPresented = onPaymentDialogPresented,
        onDismissPaymentDialog = onDismissPaymentDialog,
        onShowPaymentDialog = onShowPaymentDialog,
        onOpenRules = { showVipServiceAgreement = true }
    )
}
@Composable
private fun VipPurchaseHeroHeader(
    onBack: () -> Unit,
    onOpenRules: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(258.dp)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFF746E),
                        Color(0xFFFF625D),
                        Color(0xFFF77A63)
                    ),
                    start = Offset.Zero,
                    end = Offset(900f, 700f)
                )
            )
    ) {
        Text(
            text = "✦",
            color = Color(0xFFFFE7B6).copy(alpha = 0.9f),
            fontSize = 17.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 46.dp, start = 98.dp)
        )
        Text(
            text = "✦",
            color = Color.White.copy(alpha = 0.34f),
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 13.dp, bottom = 30.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(54.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .appSilentClickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    MiaoWuIcons.Back,
                    contentDescription = "返回",
                    modifier = Modifier.size(27.dp),
                    tint = Color.White
                )
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .appSilentClickable(onClick = onOpenRules)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = "会员规则",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Surface(
                    modifier = Modifier.size(22.dp),
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, Color.White),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "?",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 24.dp, top = 24.dp)
                .width(178.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                text = "会员购",
                color = Color(0xFFFFF4DD),
                fontSize = 42.sp,
                lineHeight = 46.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Text(
                text = "精选套餐，随心开通",
                color = Color(0xFFFFE7DB),
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }

        Image(
            painter = painterResource(R.drawable.vip_purchase_hero),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .width(196.dp)
                .height(190.dp)
                .padding(end = 4.dp, bottom = 2.dp),
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
internal fun VipPaymentQrDialog(
    order: VipOrderResult,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    // qrCode 只能是支付接口返回的真实收款码内容，不能使用 payUrl/收银台页面地址二次生成。
    val qrContent = order.qrCode.orEmpty().trim()
    val qrImageUrl = order.qrImageUrl.orEmpty().trim()
    val actualAmount = order.actualAmount.trim()
    // Peak 的微信收款单通道返回 data:image/...;base64,... 形式的真实收款码图片。
    // Coil 无法稳定加载该 Data URI，因此先在本地解码，且绝不能把 Data URI 再生成二维码。
    val inlineQrBitmap = remember(qrImageUrl, qrContent) {
        decodeInlinePaymentQrBitmap(qrImageUrl) ?: decodeInlinePaymentQrBitmap(qrContent)
    }
    val remoteQrImageUrl = remember(qrImageUrl) {
        qrImageUrl.takeIf { it.isNotBlank() && !it.startsWith("data:image/", ignoreCase = true) }
            .orEmpty()
    }
    val qrPayload = remember(qrContent) {
        qrContent.takeIf { it.isNotBlank() && !it.startsWith("data:image/", ignoreCase = true) }
            .orEmpty()
    }
    val qrBitmap = remember(qrPayload) {
        qrPayload.takeIf { it.isNotBlank() }?.let { createQrBitmap(it, size = 520) }
    }
    val payModeName = when (normalizeVipPayModeId(order.payMode)) {
        "alipay" -> "支付宝"
        "wxpay" -> "微信"
        "qqpay" -> "QQ钱包"
        else -> "对应支付应用"
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("扫码支付") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                order.plan?.name?.takeIf { it.isNotBlank() }?.let { planName ->
                    Text(
                        text = planName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
                Text(
                    text = actualAmount.takeIf { it.isNotBlank() }?.let { "¥$it" } ?: "支付金额读取失败",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (actualAmount.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    when {
                        inlineQrBitmap != null -> {
                            Image(
                                bitmap = inlineQrBitmap.asImageBitmap(),
                                contentDescription = "支付二维码",
                                modifier = Modifier.size(184.dp).padding(10.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                        remoteQrImageUrl.isNotBlank() -> {
                            SubcomposeAsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(remoteQrImageUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "支付二维码",
                                modifier = Modifier.size(184.dp).padding(10.dp),
                                contentScale = ContentScale.Fit,
                                loading = {
                                    // 真实收款码加载同样登记到全局支付加载层；加载完成后 token 自动释放。
                                    FanjiaoLoadingOverlay()
                                    Box(Modifier.fillMaxSize())
                                },
                                error = {
                                    if (qrBitmap != null) {
                                        Image(
                                            bitmap = qrBitmap.asImageBitmap(),
                                            contentDescription = "支付二维码",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Fit
                                        )
                                    } else {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text("真实收款码加载失败", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                },
                                success = { SubcomposeAsyncImageContent() }
                            )
                        }
                        qrBitmap != null -> {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "支付二维码",
                                modifier = Modifier.size(184.dp).padding(10.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                        else -> {
                            Box(
                                modifier = Modifier.size(184.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("支付平台未返回真实收款码", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                Text(
                    text = "请使用${payModeName}扫一扫完成付款",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = actualAmount.takeIf { it.isNotBlank() }?.let {
                        "必须严格按照显示金额 ¥$it 付款，否则不会到账；少付、多付或自行修改金额均无法自动开通。"
                    } ?: "未取得支付接口返回的实际金额，请关闭后重新创建订单，切勿付款。",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "订单号：${order.orderNo}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            AppDialogButtonRow(
                confirmText = "刷新支付结果",
                onConfirm = onRefresh,
                dismissText = "关闭",
                onDismiss = onDismiss
            )
        },
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp
    )
}

@Composable
private fun VipBenefitsCard() {
    val visuals = LocalMiaoWuBrandVisuals.current
    val benefitItems = listOf(
        Triple(R.drawable.vip_benefit_discount, "专享折扣", "会员价更优惠"),
        Triple(R.drawable.vip_benefit_rocket, "抢先体验", "新功能优先用"),
        Triple(R.drawable.vip_benefit_download, "下载特权", "高清下载不限次"),
        Triple(R.drawable.vip_benefit_identity, "身份标识", "专属VIP标识")
    )
    val panelColor = if (visuals.isDark) Color(0xFF251F1D) else Color(0xFFFFFBF6)
    val dividerColor = if (visuals.isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFF0DFD5)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = panelColor,
        border = BorderStroke(1.dp, dividerColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            benefitItems.forEachIndexed { index, item ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(58.dp)
                            .background(dividerColor)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Image(
                        painter = painterResource(item.first),
                        contentDescription = null,
                        modifier = Modifier.size(38.dp),
                        contentScale = ContentScale.Fit
                    )
                    Text(
                        text = item.second,
                        color = if (visuals.isDark) MaterialTheme.colorScheme.onSurface else Color(0xFF49302B),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                    Text(
                        text = item.third,
                        color = if (visuals.isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF9E908B),
                        fontSize = 10.5.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun normalizeVipPayModeId(id: String): String {
    return when (id.trim().lowercase()) {
        "ali", "alipay" -> "alipay"
        "wechat", "weixin", "wx", "wxpay" -> "wxpay"
        "qq", "qqpay" -> "qqpay"
        else -> id.trim().lowercase()
    }
}

private fun normalizedVipPayMode(mode: com.miaowufm.player.data.model.VipPayMode): com.miaowufm.player.data.model.VipPayMode {
    return mode.copy(id = normalizeVipPayModeId(mode.id))
}

private fun firstAvailableVipPayModeId(modes: List<com.miaowufm.player.data.model.VipPayMode>): String {
    return modes.firstOrNull { it.isAvailable }?.id.orEmpty()
}

private fun vipStatusTitle(vipStatus: VipStatus): String {
    val level = vipStatus.vipLevel.trim()
    val isAnnual = level.equals("ANNUAL", ignoreCase = true) ||
        level.equals("YEAR", ignoreCase = true) ||
        level.equals("YEARLY", ignoreCase = true) ||
        level.contains("年度") ||
        level.contains("年卡")
    val isQuarter = level.equals("QUARTER", ignoreCase = true) ||
        level.equals("QUARTERLY", ignoreCase = true) ||
        level.equals("SEASON", ignoreCase = true) ||
        level.contains("季度") ||
        level.contains("季卡")
    return when {
        vipStatus.vipPermanent -> "永久 VIP"
        isAnnual -> "年度 VIP"
        isQuarter -> "季度 VIP"
        vipStatus.isVip -> vipStatus.vipName.ifBlank { "月度 VIP" }
        else -> "普通用户"
    }
}

private fun vipStatusSubTitle(vipStatus: VipStatus): String {
    return when {
        !vipStatus.isVip -> "选择套餐购买，或使用卡密充值"
        vipStatus.vipPermanent -> "永久有效"
        vipStatus.vipExpireAt > 0 -> "有效期至 ${formatVipDate(vipStatus.vipExpireAt)}"
        else -> "会员权益已开通"
    }
}

private fun vipPlanFallbackDescription(plan: VipPlan): String {
    val name = plan.name.trim()
    return when {
        name.contains("连续") -> "自动续费更省心"
        name.contains("年") -> "适合长期使用"
        name.contains("季") -> "适合轻度使用"
        name.contains("月") -> "适合短期体验"
        plan.days > 0 -> "${plan.days}天会员"
        else -> "会员专属套餐"
    }
}

@Composable
private fun VipPlanOptionCard(
    plan: VipPlan,
    index: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val visuals = LocalMiaoWuBrandVisuals.current
    val coral = Color(0xFFFF5870)
    val gold = Color(0xFFE4A24B)
    val name = plan.name.trim()
    val isAnnual = name.contains("年")
    val numericPrice = plan.price.toDoubleOrNull()
    val dayPrice = if (numericPrice != null && plan.days > 0) {
        "¥${"%.2f".format(Locale.US, numericPrice / plan.days)}/天"
    } else {
        ""
    }
    val comparisonPrice = when {
        name.contains("季") && numericPrice == 45.0 -> "¥54"
        isAnnual && numericPrice == 88.0 -> "¥178"
        else -> ""
    }
    val savingText = when {
        name.contains("季") && numericPrice == 45.0 -> "已省 ¥9"
        isAnnual && numericPrice == 88.0 -> "已省 ¥90"
        else -> ""
    }
    val badgeText = when {
        index == 0 -> "新人首选"
        isAnnual -> "立省50%"
        else -> ""
    }
    val badgeColor = if (isAnnual && index != 0) gold else coral
    val badgeBackground = if (visuals.isDark) {
        badgeColor.copy(alpha = 0.16f)
    } else if (isAnnual && index != 0) {
        Color(0xFFFFF5DF)
    } else {
        Color(0xFFFFEDF0)
    }
    val accentColor = if (isAnnual && !selected) gold else coral
    val borderColor = when {
        selected -> coral
        isAnnual -> gold.copy(alpha = 0.52f)
        visuals.isDark -> MaterialTheme.colorScheme.outlineVariant
        else -> Color(0xFFEDE5E1)
    }
    val cardColor = when {
        selected && visuals.isDark -> Color(0xFF352326)
        selected -> Color(0xFFFFF5F6)
        visuals.isDark -> Color(0xFF211E1D)
        isAnnual -> Color(0xFFFFFCF7)
        else -> Color(0xFFFFFEFD)
    }

    Box(
        modifier = modifier
            .height(164.dp)
            .appSilentClickable(onClick = onClick)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(18.dp),
            color = cardColor,
            border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 11.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(25.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (badgeText.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(badgeBackground)
                                .border(1.dp, badgeColor.copy(alpha = 0.32f), RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .background(badgeColor, CircleShape)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = badgeText,
                                color = badgeColor,
                                fontSize = 9.5.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                Text(
                    text = name.ifBlank { "会员套餐" },
                    color = if (visuals.isDark) MaterialTheme.colorScheme.onSurface else Color(0xFF49302B),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = plan.description.ifBlank { vipPlanFallbackDescription(plan) },
                    color = if (visuals.isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF9D928E),
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.weight(1f))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "¥",
                        color = accentColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = plan.price.ifBlank { "--" },
                        color = accentColor,
                        fontSize = 28.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (comparisonPrice.isNotBlank()) {
                            Text(
                                text = "原价 $comparisonPrice",
                                color = Color(0xFFAAA29E),
                                fontSize = 9.5.sp,
                                textDecoration = TextDecoration.LineThrough,
                                maxLines = 1
                            )
                        }
                        if (dayPrice.isNotBlank()) {
                            Text(
                                text = dayPrice,
                                color = Color(0xFF9D928E),
                                fontSize = 9.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                    if (savingText.isNotBlank()) {
                        Text(
                            text = savingText,
                            color = badgeColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 11.dp, end = 11.dp)
                .size(21.dp)
                .background(
                    if (selected) coral else if (visuals.isDark) Color(0xFF2C2928) else Color.White,
                    CircleShape
                )
                .border(
                    width = 1.dp,
                    color = if (selected) coral else Color(0xFFD7CECA),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    MiaoWuIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(10.dp),
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun VipPayMethodCard(
    title: String,
    @DrawableRes iconRes: Int?,
    brandText: String? = null,
    brandColor: Color = Color(0xFF9C9A99),
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val visuals = LocalMiaoWuBrandVisuals.current
    val coral = Color(0xFFFF5870)
    val borderColor = when {
        selected -> coral
        visuals.isDark -> MaterialTheme.colorScheme.outlineVariant
        else -> Color(0xFFE8E2DF)
    }
    val cardColor = if (visuals.isDark) Color(0xFF211E1D) else Color.White

    Box(
        modifier = modifier
            .height(82.dp)
            .appSilentClickable(onClick = onClick)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(13.dp),
            color = cardColor,
            border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                if (iconRes != null) {
                    Image(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(38.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Surface(
                        modifier = Modifier.size(38.dp),
                        shape = CircleShape,
                        color = if (brandText != null) brandColor else if (visuals.isDark) Color(0xFF393635) else Color(0xFFF1F1F1),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (brandText != null) {
                                Text(
                                    text = brandText,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                            } else {
                                Icon(
                                    MiaoWuIcons.MoreHoriz,
                                    contentDescription = null,
                                    modifier = Modifier.size(21.dp),
                                    tint = Color(0xFF9C9A99)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = title,
                    color = when {
                        !enabled -> Color(0xFFAAA5A2)
                        visuals.isDark -> MaterialTheme.colorScheme.onSurface
                        else -> Color(0xFF4C3833)
                    },
                    fontSize = 10.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(16.dp)
                .background(if (selected) coral else Color.Transparent, CircleShape)
                .border(
                    width = if (selected) 0.dp else 1.dp,
                    color = if (selected) Color.Transparent else Color(0xFFBFB7B2),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    MiaoWuIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(8.dp),
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun VipCenterCard(
    vipStatus: VipStatus,
    vipPlans: VipPlansData?,
    lastOrder: VipOrderResult?,
    isLoading: Boolean,
    onRedeemCard: (String) -> Unit,
    onCreateOrder: (String, String) -> Unit,
    onRefreshOrder: () -> Unit,
    onOpenRules: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visuals = LocalMiaoWuBrandVisuals.current
    val coral = Color(0xFFFF5870)
    val plans = vipPlans?.plans.orEmpty()
    var cardCode by remember { mutableStateOf("") }
    var dismissedPaymentOrderNo by rememberSaveable { mutableStateOf("") }
    var selectedPlanId by remember(vipPlans) { mutableStateOf(plans.firstOrNull()?.id.orEmpty()) }
    val payModes = remember(vipPlans) {
        vipPlans?.paid?.payModes.orEmpty()
            .map { normalizedVipPayMode(it) }
            .filter { it.id in setOf("alipay", "wxpay", "qqpay") }
            .distinctBy { it.id }
    }
    var selectedPayMode by remember(vipPlans) {
        mutableStateOf(firstAvailableVipPayModeId(payModes))
    }
    var disabledPayModeName by remember { mutableStateOf<String?>(null) }

    val selectedPlan = plans.firstOrNull { it.id == selectedPlanId } ?: plans.firstOrNull()
    val aliMode = payModes.firstOrNull { it.id == "alipay" }
    val wxMode = payModes.firstOrNull { it.id == "wxpay" }
    val qqMode = payModes.firstOrNull { it.id == "qqpay" }
    val selectedModeAvailable = payModes.any { it.id == selectedPayMode && it.isAvailable }
    val canCreateOrder = !isLoading && selectedPlanId.isNotBlank() && selectedModeAvailable

    disabledPayModeName?.let {
        AppAlertDialog(
            onDismissRequest = { disabledPayModeName = null },
            title = { Text("支付方式暂不可用") },
            text = { Text("该支付方式暂不可用，请切换其他支付方式") },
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


    lastOrder
        ?.takeIf { order ->
            !order.isPaid &&
                order.orderNo.isNotBlank() &&
                order.hasPaymentQr &&
                dismissedPaymentOrderNo != order.orderNo &&
                disabledPayModeName == null
        }
        ?.let { order ->
            VipPaymentQrDialog(
                order = order,
                onDismiss = { dismissedPaymentOrderNo = order.orderNo },
                onRefresh = onRefreshOrder
            )
        }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = if (visuals.isDark) Color(0xFF1E1B1A) else Color(0xFFFFFDFB),
            border = BorderStroke(
                1.dp,
                if (visuals.isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFF2E7DF)
            ),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text("◆", color = Color(0xFFE9AD72), fontSize = 10.sp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "开通会员 · 尊享专属特权",
                        color = if (visuals.isDark) MaterialTheme.colorScheme.onSurface else Color(0xFF7A3E2A),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("◆", color = Color(0xFFE9AD72), fontSize = 10.sp)
                }

                VipBenefitsCard()

                if (plans.isNotEmpty()) {
                    if (plans.size <= 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            plans.forEachIndexed { index, plan ->
                                VipPlanOptionCard(
                                    plan = plan,
                                    index = index,
                                    selected = selectedPlanId == plan.id,
                                    modifier = Modifier.weight(1f),
                                    onClick = { selectedPlanId = plan.id }
                                )
                            }
                        }
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(horizontal = 1.dp, vertical = 1.dp)
                        ) {
                            itemsIndexed(plans) { index, plan ->
                                VipPlanOptionCard(
                                    plan = plan,
                                    index = index,
                                    selected = selectedPlanId == plan.id,
                                    modifier = Modifier.width(126.dp),
                                    onClick = { selectedPlanId = plan.id }
                                )
                            }
                        }
                    }
                } else {
                    AppSearchEmptyState(
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                        title = "暂无可购买的会员套餐",
                        subtitle = "套餐更新后会显示在这里"
                    )
                }

                val renewalText = if (selectedPlan?.name.orEmpty().contains("连续")) {
                    "到期前24小时将自动为您发起续费，可随时在「我的-会员中心-自动续费管理」中取消，取消后不再自动续费。"
                } else {
                    "支付完成后按所选套餐开通会员，具体有效期与权益状态以会员中心显示为准。"
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (visuals.isDark) Color(0xFF312323) else Color(0xFFFFF3EF),
                    border = BorderStroke(1.dp, Color(0xFFFFD9D1)),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            MiaoWuIcons.Campaign,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = coral
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = renewalText,
                            modifier = Modifier.weight(1f),
                            color = if (visuals.isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF9C665E),
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "了解更多",
                            modifier = Modifier.appSilentClickable(onClick = onOpenRules),
                            color = coral,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Icon(
                            MiaoWuIcons.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = coral
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = if (visuals.isDark) Color(0xFF1E1B1A) else Color.White,
            border = BorderStroke(
                1.dp,
                if (visuals.isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFEDE7E3)
            ),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "支付方式",
                        color = if (visuals.isDark) MaterialTheme.colorScheme.onSurface else Color(0xFF2F2523),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(
                        MiaoWuIcons.Security,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = coral
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "支付安全保障中",
                        color = Color(0xFFAAA5A2),
                        fontSize = 10.5.sp
                    )
                    Icon(
                        MiaoWuIcons.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = Color(0xFFAAA5A2)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VipPayMethodCard(
                        title = "微信支付",
                        iconRes = R.drawable.vip_pay_wechat,
                        selected = wxMode?.isAvailable == true && selectedPayMode == "wxpay",
                        enabled = wxMode?.isAvailable == true,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (wxMode?.isAvailable == true) selectedPayMode = "wxpay"
                            else disabledPayModeName = "微信支付"
                        }
                    )
                    VipPayMethodCard(
                        title = "支付宝",
                        iconRes = R.drawable.vip_pay_alipay,
                        selected = aliMode?.isAvailable == true && selectedPayMode == "alipay",
                        enabled = aliMode?.isAvailable == true,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (aliMode?.isAvailable == true) selectedPayMode = "alipay"
                            else disabledPayModeName = "支付宝"
                        }
                    )
                    VipPayMethodCard(
                        title = "QQ支付",
                        iconRes = R.drawable.vip_pay_qqpay,
                        selected = qqMode?.isAvailable == true && selectedPayMode == "qqpay",
                        enabled = qqMode?.isAvailable == true,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (qqMode?.isAvailable == true) selectedPayMode = "qqpay"
                            else disabledPayModeName = "QQ支付"
                        }
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = if (visuals.isDark) Color(0xFF1E1B1A) else Color.White,
            border = BorderStroke(
                1.dp,
                if (visuals.isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFEDE7E3)
            ),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "卡密开通",
                            color = if (visuals.isDark) MaterialTheme.colorScheme.onSurface else Color(0xFF2F2523),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "已有会员卡密，可直接兑换到当前账号",
                            color = if (visuals.isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF9D928E),
                            fontSize = 10.5.sp
                        )
                    }
                    Icon(
                        MiaoWuIcons.Security,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = coral
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "兑换后立即生效",
                        color = coral,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                AppPurchaseCodeField(
                    value = cardCode,
                    onValueChange = { cardCode = it },
                    placeholder = "请输入 VIP 卡密",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isLoading,
                    leadingIcon = {
                        Icon(
                            MiaoWuIcons.CardGiftcard,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                            tint = coral
                        )
                    },
                    accentColor = coral,
                    containerColor = if (visuals.isDark) Color(0xFF2B2323) else Color(0xFFFFF6F6),
                    borderColor = if (visuals.isDark) MaterialTheme.colorScheme.outlineVariant else Color(0xFFFFE2E4),
                    activeBorderColor = coral.copy(alpha = 0.55f)
                )

                val canRedeemCard = !isLoading && cardCode.isNotBlank()
                val redeemButtonColors = if (canRedeemCard) {
                    listOf(Color(0xFFFF4C72), Color(0xFFFF626A), Color(0xFFFF7C67))
                } else {
                    listOf(Color(0xFFD6CCCA), Color(0xFFD3C9C7), Color(0xFFD6CCCA))
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .then(
                            if (canRedeemCard) {
                                Modifier.appSilentClickable { onRedeemCard(cardCode.trim()) }
                            } else {
                                Modifier
                            }
                        ),
                    shape = RoundedCornerShape(25.dp),
                    color = Color.Transparent,
                    border = BorderStroke(
                        1.dp,
                        if (canRedeemCard) Color(0xFFFFA9A2) else Color(0xFFD8CFCD)
                    ),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.horizontalGradient(redeemButtonColors)),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                MiaoWuIcons.CardGiftcard,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                                tint = Color.White
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "兑换并开通",
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        MiaoWuIcons.Security,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = Color(0xFFAAA5A2)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "卡密仅用于会员兑换，请妥善保管",
                        color = Color(0xFFAAA5A2),
                        fontSize = 10.sp
                    )
                }
            }
        }

        val buttonColors = if (canCreateOrder) {
            listOf(Color(0xFFFF4C72), Color(0xFFFF626A), Color(0xFFFF7C67))
        } else {
            listOf(Color(0xFFC8B9B7), Color(0xFFC9BFBD), Color(0xFFC8B9B7))
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .then(
                    if (canCreateOrder) {
                        Modifier.appSilentClickable {
                            onCreateOrder(
                                selectedPlanId,
                                normalizeVipPayModeId(selectedPayMode)
                            )
                        }
                    } else {
                        Modifier
                    }
                ),
            shape = RoundedCornerShape(30.dp),
            color = Color.Transparent,
            border = BorderStroke(2.dp, if (canCreateOrder) Color(0xFFFFA39B) else Color(0xFFD1C6C4)),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(Brush.horizontalGradient(buttonColors)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "立即开通会员",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Image(
                    painter = painterResource(R.drawable.vip_benefit_identity),
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 15.dp).size(39.dp),
                    contentScale = ContentScale.Fit
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                MiaoWuIcons.Security,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = Color(0xFFAAA5A2)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "开通即表示同意《会员服务协议》",
                color = Color(0xFFAAA5A2),
                fontSize = 10.5.sp,
                textAlign = TextAlign.Center
            )
        }

        lastOrder?.takeIf { it.orderNo.isNotBlank() }?.let { order ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = if (visuals.isDark) Color(0xFF211E1D) else Color(0xFFFFF7F4),
                border = BorderStroke(1.dp, Color(0xFFFFE0D8)),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = if (order.isPaid) "会员已开通" else order.message.ifBlank { "待支付 / 待确认" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (order.isPaid) Color(0xFF36A56A) else Color(0xFF7A5148)
                    )
                    Text(
                        text = "订单号：${order.orderNo}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!order.isPaid) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (order.hasPaymentQr) {
                                ProfilePlainTextAction(
                                    "查看支付二维码",
                                    onClick = { dismissedPaymentOrderNo = "" }
                                )
                            }
                            ProfilePlainTextAction("刷新支付结果", onClick = onRefreshOrder)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileCategoryTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit
) {
    AppTabCard(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelected = onSelected
    )
}


@Composable
private fun ProfilePrimarySectionTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    progressState: com.miaowufm.player.ui.common.AppPrimaryTabProgressState? = null
) {
    AppPrimaryTextTabs(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelected = onSelected,
        progressState = progressState,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}


private fun DramaItem.libraryKindForProfile(): LibraryContentKind =
    if (ComicSourceManager.isExternalContent(dramaId)) LibraryContentKind.COMIC else libraryContentKind()

private fun CloudPlaybackRecord.libraryKindForProfile(): LibraryContentKind =
    if (ComicSourceManager.isExternalContent(dramaId)) LibraryContentKind.COMIC else libraryContentKind()

@Composable
fun ChasingPage(
    viewModel: MainViewModel,
    initialSection: Int = 0,
    playerManager: AudioPlayerManager,
    bottomContentPadding: Dp,
    onNavigateToDetail: (String) -> Unit,
    onOpenPlayer: () -> Unit,
    onNavigateToBookReader: (String) -> Unit = {},
    onNavigateToBookDetail: (String) -> Unit = onNavigateToBookReader,
    onNavigateToComicDetail: (String) -> Unit = {},
    onNavigateToComicReader: (String) -> Unit = onNavigateToComicDetail,
    onOpenLocalNovel: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onEditingChanged: (Boolean) -> Unit = {}
) {
    val state by viewModel.profileState.collectAsStateWithLifecycle()
    var section by rememberSaveable(initialSection) { mutableStateOf(initialSection.coerceIn(0, 2)) }
    // 收藏与历史分别保存各自的二级分类，切换一级选卡时互不覆盖。
    var favoriteCategoryTab by rememberSaveable { mutableStateOf(0) }
    var historyCategoryTab by rememberSaveable { mutableStateOf(0) }
    var localCategoryTab by rememberSaveable { mutableStateOf(0) }
    var favoriteEditing by remember { mutableStateOf(false) }
    var historyEditing by remember { mutableStateOf(false) }
    var favoriteEditAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var historyEditAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val context = LocalContext.current
    val libraryNoticePrefs = remember(context) {
        context.getSharedPreferences("miaowufm_ui_preferences", android.content.Context.MODE_PRIVATE)
    }
    var showLibraryNotice by rememberSaveable {
        mutableStateOf(!libraryNoticePrefs.getBoolean("chasing_library_notice_dismissed", false))
    }
    var localItems by remember { mutableStateOf(loadLocalItemsForProfile(context)) }
    var localEditing by rememberSaveable { mutableStateOf(false) }
    val localActions = rememberLocalLibraryActions { localItems = it }
    val categoryTabs = remember { listOf("广播剧", "漫画", "小说") }
    val activeCategoryTab = when (section) {
        0 -> favoriteCategoryTab
        1 -> historyCategoryTab
        else -> localCategoryTab
    }
    val selectActiveCategoryTab: (Int) -> Unit = { target ->
        val safeTarget = target.coerceIn(categoryTabs.indices)
        when (section) {
            0 -> favoriteCategoryTab = safeTarget
            1 -> historyCategoryTab = safeTarget
            else -> localCategoryTab = safeTarget
        }
    }
    val showingLocal = section == 2
    val activeEditing = if (showingLocal) localEditing else if (section == 0) favoriteEditing else historyEditing
    val activeEditAction = if (showingLocal) {
        { localEditing = !localEditing }
    } else if (section == 0) favoriteEditAction else historyEditAction

    LaunchedEffect(section, activeEditing) {
        onEditingChanged(activeEditing)
    }
    DisposableEffect(Unit) {
        onDispose { onEditingChanged(false) }
    }

    MiaoWuScreenBackground {
        Scaffold(
            // 顶部标题已由 AppPageHeader 自行处理状态栏 inset；这里禁用 Scaffold 的额外 safeDrawing
            // content inset，正文间距只由二级栏自身统一控制，避免不同 OEM 重复叠加留白。
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp)
                ) {
                    ChasingPageActions(
                        editing = activeEditing,
                        onEdit = { activeEditAction?.invoke() },
                        localActions = localActions
                    )
                    ChasingQuickActions(
                        onLocalMedia = { section = 2 },
                        onDownloads = onOpenDownloads,
                        onFavorites = { section = 0 },
                        onHistory = { section = 1 }
                    )
                    if (showLibraryNotice) {
                        AppDismissibleNoticeCard(
                            title = "收藏与记录说明",
                            message = "仅 VIP 会员同步云端收藏和观看记录；未开通 VIP 时，收藏与记录仅保存在本地。",
                            onDismiss = {
                                showLibraryNotice = false
                                libraryNoticePrefs.edit()
                                    .putBoolean("chasing_library_notice_dismissed", true)
                                    .apply()
                            },
                            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                        )
                    }
                    ChasingCloudRecordNotice(
                        statusText = state.libraryStorageStatusText,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                    )
                    ChasingMediaTabs(
                        tabs = categoryTabs,
                        selectedIndex = activeCategoryTab,
                        onSelected = selectActiveCategoryTab
                    )
                    ChasingLibraryFilters(
                        selectedSection = section,
                        onSelected = { section = it }
                    )
                    // 二级筛选栏统一在自身保留 6dp 呼吸空间；子页面不要再叠加顶部 Spacer。
                }
            },
            containerColor = Color.Transparent
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                when {
                    section == 2 -> {
                        LocalMediaLibraryPage(
                            items = localItems,
                            selectedKind = when (localCategoryTab) {
                                0 -> LocalMediaKind.AUDIO
                                1 -> LocalMediaKind.COMIC
                                else -> LocalMediaKind.NOVEL
                            },
                            playerManager = playerManager,
                            bottomContentPadding = bottomContentPadding,
                            editing = localEditing,
                            onEditingChanged = { localEditing = it },
                            onDelete = { ids ->
                                localItems = localItems.filterNot { it.id in ids }
                                saveLocalItemsForProfile(context, localItems)
                                localEditing = false
                            },
                            onOpenPlayer = onOpenPlayer,
                            onOpenLocalNovel = onOpenLocalNovel
                        )
                    }
                    section == 0 -> {
                        FavoriteListPage(
                            viewModel = viewModel,
                            bottomContentPadding = bottomContentPadding,
                            onBack = {},
                            onNavigateToDetail = onNavigateToDetail,
                            onNavigateToBookReader = onNavigateToBookReader,
                            onNavigateToBookDetail = onNavigateToBookDetail,
                            onNavigateToComicDetail = onNavigateToComicDetail,
                            onNavigateToComicReader = onNavigateToComicReader,
                            showBack = false,
                            showPageHeader = false,
                            showCategoryTabs = false,
                            selectedCategoryTab = favoriteCategoryTab,
                            pageTitle = "追剧",
                            initialTab = favoriteCategoryTab,
                            onCategoryTabSelected = { favoriteCategoryTab = it },
                            onEditActionChanged = { favoriteEditAction = it },
                            onEditingChanged = { favoriteEditing = it },
                            containedEmptyState = false
                        )
                    }
                    else -> {
                        PlaybackHistoryPage(
                            viewModel = viewModel,
                            playerManager = playerManager,
                            bottomContentPadding = bottomContentPadding,
                            onBack = {},
                            onNavigateToDetail = onNavigateToDetail,
                            onOpenPlayer = onOpenPlayer,
                            onNavigateToBookReader = onNavigateToBookReader,
                            onNavigateToBookDetail = onNavigateToBookDetail,
                            onNavigateToComicDetail = onNavigateToComicDetail,
                            onNavigateToComicReader = onNavigateToComicReader,
                            showBack = false,
                            showPageHeader = false,
                            showCategoryTabs = false,
                            selectedCategoryTab = historyCategoryTab,
                            pageTitle = "追剧",
                            initialTab = historyCategoryTab,
                            onCategoryTabSelected = { historyCategoryTab = it },
                            onEditActionChanged = { historyEditAction = it },
                            onEditingChanged = { historyEditing = it },
                            containedEmptyState = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChasingQuickActions(
    onLocalMedia: () -> Unit,
    onDownloads: () -> Unit,
    onFavorites: () -> Unit,
    onHistory: () -> Unit
) {
    val actions = listOf(
        Triple("本地媒体", R.drawable.chasing_quick_local_media, onLocalMedia),
        Triple("我的下载", R.drawable.chasing_quick_downloads, onDownloads),
        Triple("我的收藏", R.drawable.chasing_quick_favorites, onFavorites),
        Triple("观看记录", R.drawable.chasing_quick_history, onHistory)
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        actions.forEach { (label, icon, onClick) ->
            Column(
                modifier = Modifier.weight(1f).appSilentClickable(onClick = onClick),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Image(
                    painter = painterResource(icon),
                    contentDescription = label,
                    modifier = Modifier.size(52.dp),
                    contentScale = ContentScale.Fit
                )
                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun ChasingMediaTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit
) {
    // 追剧一级媒体 Tab 直接复用全局一级 Tab 基准；筛选文字/图标入口已移除。
    AppPrimaryTextTabs(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelected = onSelected,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        activeTextColor = MaterialTheme.colorScheme.primary,
        inactiveTextColor = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun ChasingLibraryFilters(
    selectedSection: Int,
    onSelected: (Int) -> Unit
) {
    val filters = listOf("我的收藏", "观看记录", "本地内容")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 9.dp, bottom = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        filters.forEachIndexed { index, title ->
            AppChoiceChip(
                text = title,
                selected = index == selectedSection,
                onClick = { onSelected(index) }
            )
        }
    }
}

private fun compactCloudRecordStatus(raw: String): String {
    val value = raw.trim()
    val disabled = value.isBlank() || value.contains("未") || value.contains("停止") || value.contains("本地") || value.contains("关闭")
    return if (disabled) "云端记录未开启" else "云端记录已开启"
}

@Composable
private fun ChasingCloudRecordNotice(
    statusText: String,
    modifier: Modifier = Modifier
) {
    val compactStatus = compactCloudRecordStatus(statusText)
    val cloudEnabled = compactStatus.contains("已开启")
    val message = if (cloudEnabled) {
        "云端记录已开启，收藏与观看记录会同步到云端"
    } else {
        "云端记录未开启，当前收藏与观看记录仅保存在本地"
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        // 与“收藏与记录说明”共用项目统一说明卡片灰：浅色主题为 #F5F5F7。
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(8.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                MiaoWuIcons.Cloud,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChasingPageActions(
    editing: Boolean,
    onEdit: () -> Unit,
    localActions: LocalLibraryActions? = null
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .padding(top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End
    ) {
        if (editing) {
            AppTextButton(text = "完成", onClick = onEdit)
        } else {
            Box {
                AppPlainIconButton(
                    onClick = { menuExpanded = true },
                    icon = MiaoWuIcons.MoreHoriz,
                    contentDescription = "更多操作",
                    modifier = Modifier.size(32.dp),
                    iconSize = 20.dp
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("编辑") },
                        leadingIcon = { Icon(MiaoWuIcons.Edit, null, Modifier.size(20.dp)) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    localActions?.let { actions ->
                        DropdownMenuItem(
                            text = { Text("导入本地音频") },
                            leadingIcon = { Icon(MiaoWuIcons.MusicNote, null, Modifier.size(20.dp)) },
                            onClick = {
                                menuExpanded = false
                                actions.importAudio()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("导入本地漫画") },
                            leadingIcon = { Icon(MiaoWuIcons.Comic, null, Modifier.size(20.dp)) },
                            onClick = {
                                menuExpanded = false
                                actions.importComic()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("导入本地小说") },
                            leadingIcon = { Icon(MiaoWuIcons.Book, null, Modifier.size(20.dp)) },
                            onClick = {
                                menuExpanded = false
                                actions.importNovel()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FavoriteListPage(
    viewModel: MainViewModel,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToBookReader: (String) -> Unit = {},
    onNavigateToBookDetail: (String) -> Unit = onNavigateToBookReader,
    onNavigateToComicDetail: (String) -> Unit = {},
    onNavigateToComicReader: (String) -> Unit = onNavigateToComicDetail,
    initialTab: Int = 0,
    showBack: Boolean = true,
    showPageHeader: Boolean = true,
    showCategoryTabs: Boolean = true,
    selectedCategoryTab: Int? = null,
    pageTitle: String = "我的收藏",
    headerExtra: @Composable (() -> Unit)? = null,
    onCategoryTabSelected: (Int) -> Unit = {},
    onEditActionChanged: ((() -> Unit)?) -> Unit = {},
    onEditingChanged: (Boolean) -> Unit = {},
    containedEmptyState: Boolean = true
) {
    val state by viewModel.profileState.collectAsStateWithLifecycle()
    var internalSelectedTab by rememberSaveable(initialTab) { mutableStateOf(initialTab.coerceIn(0, 2)) }
    val selectedTab = selectedCategoryTab?.coerceIn(0, 2) ?: internalSelectedTab
    var multiSelectMode by rememberSaveable { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    val toggleEditing: () -> Unit = remember {
        {
            if (multiSelectMode) selectedIds = emptySet()
            multiSelectMode = !multiSelectMode
        }
    }
    SideEffect {
        if (!showPageHeader) onEditActionChanged(toggleEditing)
    }
    LaunchedEffect(Unit) { viewModel.refreshProfileCloudData(silent = true) }
    LaunchedEffect(selectedTab) { selectedIds = emptySet() }
    LaunchedEffect(multiSelectMode) { onEditingChanged(multiSelectMode) }
    DisposableEffect(showPageHeader) {
        onDispose {
            if (!showPageHeader) onEditActionChanged(null)
            onEditingChanged(false)
        }
    }
    BackHandler(enabled = multiSelectMode) {
        selectedIds = emptySet()
        multiSelectMode = false
    }

    val comicFavorites = remember(state.favorites) {
        state.favorites.filter { it.libraryKindForProfile() == LibraryContentKind.COMIC }
    }
    val dramaFavorites = remember(state.favorites) {
        state.favorites.filter { it.libraryKindForProfile() == LibraryContentKind.DRAMA }
    }
    val legacyBookFavorites = remember(state.favorites) {
        state.favorites.filter { it.libraryKindForProfile() == LibraryContentKind.BOOK }
    }
    val bookFavorites = remember(state.bookFavorites, legacyBookFavorites) {
        (state.bookFavorites + legacyBookFavorites.map { item ->
            BookItem(
                bookId = item.dramaId,
                bookName = item.name,
                authorName = item.authorName.orEmpty(),
                bookDesc = item.synopsis.orEmpty(),
                coverImgUrl = item.displayCoverUrl,
                indexTotal = item.dramaSeriesTotal
            )
        }).filter { it.bookId.isNotBlank() }.distinctBy { it.bookId }
    }
    val tabs = remember { listOf("广播剧", "漫画", "小说") }
    fun selectCategoryTab(tab: Int) {
        val safeTab = tab.coerceIn(tabs.indices)
        internalSelectedTab = safeTab
        onCategoryTabSelected(safeTab)
    }
    val selectableIds = when (selectedTab) {
        0 -> dramaFavorites.map { it.dramaId }.filter { it.isNotBlank() }
        1 -> comicFavorites.map { it.dramaId }.filter { it.isNotBlank() }
        else -> bookFavorites.map { it.bookId }.filter { it.isNotBlank() }
    }.distinct()
    val selectionBarBottomPadding = bottomContentPadding
    val scaffoldContentWindowInsets = if (showPageHeader) {
        ScaffoldDefaults.contentWindowInsets
    } else {
        WindowInsets(0, 0, 0, 0)
    }
    MiaoWuScreenBackground {
        Scaffold(
            contentWindowInsets = scaffoldContentWindowInsets,
            topBar = {
                if (showPageHeader) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 20.dp)
                    ) {
                        if (showBack) {
                            ProfileSubPageHeader(
                                title = pageTitle,
                                subtitle = "广播剧 ${dramaFavorites.size} · 漫画 ${comicFavorites.size} · 小说 ${bookFavorites.size}",
                                onBack = onBack,
                                onRefresh = { viewModel.refreshProfileCloudData() }
                            )
                        } else {
                            ChasingPageActions(
                                editing = multiSelectMode,
                                onEdit = toggleEditing
                            )
                        }
                        headerExtra?.invoke()
                    }
                }
            },
            bottomBar = {
                if (multiSelectMode) {
                    SelectionActionBar(
                        selectedCount = selectedIds.size,
                        totalCount = selectableIds.size,
                        allSelected = selectableIds.isNotEmpty() && selectedIds.containsAll(selectableIds),
                        onSelectAll = {
                            selectedIds = if (selectableIds.isNotEmpty() && selectedIds.containsAll(selectableIds)) emptySet() else selectableIds.toSet()
                        },
                        onDelete = {
                        when (selectedTab) {
                            0, 1 -> viewModel.removeDramaFavorites(selectedIds)
                            2 -> {
                                val legacyIds = legacyBookFavorites.map { it.dramaId }.toSet()
                                viewModel.removeBookFavorites(selectedIds - legacyIds)
                                viewModel.removeDramaFavorites(selectedIds intersect legacyIds)
                            }
                        }
                            selectedIds = emptySet()
                            multiSelectMode = false
                        },
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .padding(bottom = selectionBarBottomPadding)
                    )
                }
            },
            containerColor = Color.Transparent
        ) { padding ->
        AppPullRefreshBox(
            refreshing = state.isLoading,
            onRefresh = { viewModel.refreshProfileCloudData() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            if (showCategoryTabs) {
                Spacer(Modifier.height(12.dp))
                ProfileCategoryTabs(
                    tabs = tabs,
                    selectedIndex = selectedTab,
                    onSelected = ::selectCategoryTab
                )
                Spacer(Modifier.height(12.dp))
            }
            AppTabPageContent(
                selectedIndex = selectedTab,
                pageCount = tabs.size,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val emptyTitle = when (page) {
                    0 -> if (dramaFavorites.isEmpty()) "暂无广播剧收藏" else null
                    1 -> if (comicFavorites.isEmpty()) "暂无漫画收藏" else null
                    else -> if (bookFavorites.isEmpty()) "暂无小说收藏" else null
                }
                if (emptyTitle != null) {
                    AppLibraryEmptyState(
                        title = emptyTitle,
                        subtitle = "喜欢的内容会出现在这里", illustrationRes = R.drawable.xiaomiao_favorite_empty,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = bottomContentPadding)
                    )
                } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomContentPadding + if (multiSelectMode) 78.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            when (page) {
                0 -> {
                    if (dramaFavorites.isEmpty()) {
                        item { AppLibraryEmptyState(title = "暂无广播剧收藏", subtitle = "喜欢的内容会出现在这里", illustrationRes = R.drawable.xiaomiao_favorite_empty, modifier = Modifier.fillParentMaxHeight().padding(bottom = bottomContentPadding)) }
                    } else {
                        itemsIndexed(
                            dramaFavorites,
                            key = { index, drama -> "favorite_drama:${drama.dramaId}:$index" }
                        ) { _, drama ->
                            FavoriteDramaCard(
                                drama = drama,
                                selected = drama.dramaId in selectedIds,
                                selectionMode = multiSelectMode,
                                onClick = {
                                    if (multiSelectMode) {
                                        selectedIds = selectedIds.toggleMember(drama.dramaId)
                                    } else {
                                        onNavigateToDetail(drama.dramaId)
                                    }
                                }
                            )
                        }
                    }
                }
                1 -> {
                    if (comicFavorites.isEmpty()) {
                        item { AppLibraryEmptyState(title = "暂无漫画收藏", subtitle = "喜欢的内容会出现在这里", illustrationRes = R.drawable.xiaomiao_favorite_empty, modifier = Modifier.fillParentMaxHeight().padding(bottom = bottomContentPadding)) }
                    } else {
                        itemsIndexed(
                            comicFavorites,
                            key = { index, comic -> "favorite_comic:${comic.dramaId}:$index" }
                        ) { _, comic ->
                            FavoriteDramaCard(
                                drama = comic,
                                selected = comic.dramaId in selectedIds,
                                selectionMode = multiSelectMode,
                                coverMode = ProfileCoverMode.Portrait,
                                seriesUnit = "话",
                                onClick = {
                                    if (multiSelectMode) {
                                        selectedIds = selectedIds.toggleMember(comic.dramaId)
                                    } else {
                                        onNavigateToComicDetail(comic.dramaId)
                                    }
                                }
                            )
                        }
                    }
                }
                else -> {
                    if (bookFavorites.isEmpty()) {
                        item { AppLibraryEmptyState(title = "暂无小说收藏", subtitle = "喜欢的内容会出现在这里", illustrationRes = R.drawable.xiaomiao_favorite_empty, modifier = Modifier.fillParentMaxHeight().padding(bottom = bottomContentPadding)) }
                    } else {
                        itemsIndexed(bookFavorites, key = { index, book -> "favorite_book:${book.bookId}:$index" }) { _, book ->
                            BookCloudCard(
                                title = book.bookName,
                                subtitle = listOf(
                                    book.authorName,
                                    if (book.indexTotal > 0) "${book.indexTotal}章" else "",
                                    if (book.wordCount > 0) "${book.wordCount / 10000}万字" else ""
                                ).filter { it.isNotBlank() }.joinToString(" · "),
                                coverUrl = book.displayCoverUrl,
                                desc = book.bookDesc,
                                selected = book.bookId in selectedIds,
                                selectionMode = multiSelectMode,
                                onClick = {
                                    if (multiSelectMode) {
                                        selectedIds = selectedIds.toggleMember(book.bookId)
                                    } else {
                                        onNavigateToBookReader(book.bookId)
                                    }
                                }
                            )
                        }
                    }
                }
            }
            }
                }
            }
        }
        }
    }
    }
}

@Composable
fun PlaybackHistoryPage(
    viewModel: MainViewModel,
    playerManager: AudioPlayerManager,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    onOpenPlayer: () -> Unit,
    onNavigateToBookReader: (String) -> Unit = {},
    onNavigateToBookDetail: (String) -> Unit = onNavigateToBookReader,
    onNavigateToComicDetail: (String) -> Unit = {},
    onNavigateToComicReader: (String) -> Unit = onNavigateToComicDetail,
    initialTab: Int = 0,
    showBack: Boolean = true,
    showPageHeader: Boolean = true,
    showCategoryTabs: Boolean = true,
    selectedCategoryTab: Int? = null,
    pageTitle: String = "历史",
    headerExtra: @Composable (() -> Unit)? = null,
    onCategoryTabSelected: (Int) -> Unit = {},
    onEditActionChanged: ((() -> Unit)?) -> Unit = {},
    onEditingChanged: (Boolean) -> Unit = {},
    containedEmptyState: Boolean = true
) {
    val state by viewModel.profileState.collectAsStateWithLifecycle()
    var internalSelectedTab by rememberSaveable(initialTab) { mutableStateOf(initialTab.coerceIn(0, 2)) }
    val selectedTab = selectedCategoryTab?.coerceIn(0, 2) ?: internalSelectedTab
    var multiSelectMode by rememberSaveable { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    val toggleEditing: () -> Unit = remember {
        {
            if (multiSelectMode) selectedIds = emptySet()
            multiSelectMode = !multiSelectMode
        }
    }
    SideEffect {
        if (!showPageHeader) onEditActionChanged(toggleEditing)
    }
    val tabs = remember { listOf("广播剧", "漫画", "小说") }
    val dramaPlayback = remember(state.playbackRecords) {
        state.playbackRecords.filter { it.libraryKindForProfile() == LibraryContentKind.DRAMA }.distinctBy { it.dramaId }
    }
    val legacyComicPlayback = remember(state.playbackRecords) {
        state.playbackRecords.filter { it.libraryKindForProfile() == LibraryContentKind.COMIC }.distinctBy { it.dramaId }
    }
    val legacyBookPlayback = remember(state.playbackRecords) {
        state.playbackRecords.filter { it.libraryKindForProfile() == LibraryContentKind.BOOK }.distinctBy { it.dramaId }
    }
    val comicReadHistory = remember(state.comicReadHistory, legacyComicPlayback) {
        (state.comicReadHistory + legacyComicPlayback.map { record ->
            ComicReadRecord(
                comicId = record.dramaId,
                name = record.name,
                coverImgUrl = record.coverImgUrl,
                seriesId = record.seriesId,
                seriesName = record.seriesName,
                progressPercent = record.progressPercent,
                updatedAt = record.updatedAt
            )
        }).filter { it.comicId.isNotBlank() }.distinctBy { it.comicId }
    }
    val bookReadHistory = remember(state.bookReadHistory, legacyBookPlayback) {
        (state.bookReadHistory + legacyBookPlayback.map { record ->
            BookReadRecord(
                bookId = record.dramaId,
                bookName = record.name,
                name = record.name,
                coverImgUrl = record.coverImgUrl,
                indexId = record.seriesId,
                indexName = record.seriesName,
                progressPercent = record.progressPercent,
                updatedAt = record.updatedAt
            )
        }).filter { it.bookId.isNotBlank() }.distinctBy { it.bookId }
    }
    fun selectCategoryTab(tab: Int) {
        val safeTab = tab.coerceIn(tabs.indices)
        internalSelectedTab = safeTab
        onCategoryTabSelected(safeTab)
    }
    val selectableIds = when (selectedTab) {
        0 -> dramaPlayback.map { it.dramaId }.filter { it.isNotBlank() }
        1 -> comicReadHistory.map { it.comicId }.filter { it.isNotBlank() }
        else -> bookReadHistory.map { it.bookId }.filter { it.isNotBlank() }
    }.distinct()
    val selectionBarBottomPadding = bottomContentPadding
    LaunchedEffect(Unit) { viewModel.refreshProfileCloudData(silent = true) }
    LaunchedEffect(selectedTab) { selectedIds = emptySet() }
    LaunchedEffect(multiSelectMode) { onEditingChanged(multiSelectMode) }
    DisposableEffect(showPageHeader) {
        onDispose {
            if (!showPageHeader) onEditActionChanged(null)
            onEditingChanged(false)
        }
    }
    BackHandler(enabled = multiSelectMode) {
        selectedIds = emptySet()
        multiSelectMode = false
    }
    val scaffoldContentWindowInsets = if (showPageHeader) {
        ScaffoldDefaults.contentWindowInsets
    } else {
        WindowInsets(0, 0, 0, 0)
    }

    MiaoWuScreenBackground {
        Scaffold(
            contentWindowInsets = scaffoldContentWindowInsets,
            topBar = {
                if (showPageHeader) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 20.dp)
                    ) {
                        if (showBack) {
                            ProfileSubPageHeader(
                                title = pageTitle,
                                subtitle = "广播剧 ${dramaPlayback.size} · 漫画 ${comicReadHistory.size} · 小说 ${bookReadHistory.size}",
                                onBack = onBack,
                                onRefresh = { viewModel.refreshProfileCloudData() }
                            )
                        } else {
                            ChasingPageActions(
                                editing = multiSelectMode,
                                onEdit = toggleEditing
                            )
                        }
                        headerExtra?.invoke()
                    }
                }
            },
            bottomBar = {
                if (multiSelectMode) {
                    SelectionActionBar(
                        selectedCount = selectedIds.size,
                        totalCount = selectableIds.size,
                        allSelected = selectableIds.isNotEmpty() && selectedIds.containsAll(selectableIds),
                        onSelectAll = {
                            selectedIds = if (selectableIds.isNotEmpty() && selectedIds.containsAll(selectableIds)) emptySet() else selectableIds.toSet()
                        },
                        onDelete = {
                        when (selectedTab) {
                            0 -> viewModel.deleteCloudPlaybacks(selectedIds)
                            1 -> {
                                val legacyIds = legacyComicPlayback.map { it.dramaId }.toSet()
                                viewModel.deleteComicReadHistories(selectedIds - legacyIds)
                                viewModel.deleteCloudPlaybacks(selectedIds intersect legacyIds)
                            }
                            2 -> {
                                val legacyIds = legacyBookPlayback.map { it.dramaId }.toSet()
                                viewModel.deleteBookReadHistories(selectedIds - legacyIds)
                                viewModel.deleteCloudPlaybacks(selectedIds intersect legacyIds)
                            }
                        }
                            selectedIds = emptySet()
                            multiSelectMode = false
                        },
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .padding(bottom = selectionBarBottomPadding)
                    )
                }
            },
            containerColor = Color.Transparent
        ) { padding ->
        AppPullRefreshBox(
            refreshing = state.isLoading,
            onRefresh = { viewModel.refreshProfileCloudData() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            if (showCategoryTabs) {
                Spacer(Modifier.height(12.dp))
                ProfileCategoryTabs(
                    tabs = tabs,
                    selectedIndex = selectedTab,
                    onSelected = ::selectCategoryTab
                )
                Spacer(Modifier.height(12.dp))
            }
            AppTabPageContent(
                selectedIndex = selectedTab,
                pageCount = tabs.size,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val emptyTitle = when (page) {
                    0 -> if (dramaPlayback.isEmpty()) "暂无广播剧播放记录" else null
                    1 -> if (comicReadHistory.isEmpty()) "暂无漫画阅读记录" else null
                    else -> if (bookReadHistory.isEmpty()) "暂无小说阅读记录" else null
                }
                if (emptyTitle != null) {
                    AppLibraryEmptyState(
                        title = emptyTitle,
                        subtitle = "看过的内容会出现在这里", illustrationRes = R.drawable.xiaomiao_history_empty,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = bottomContentPadding)
                    )
                } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomContentPadding + if (multiSelectMode) 78.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            when (page) {
                0 -> {
                    if (dramaPlayback.isEmpty()) {
                        item { AppLibraryEmptyState(title = "暂无广播剧播放记录", subtitle = "看过的内容会出现在这里", illustrationRes = R.drawable.xiaomiao_history_empty, modifier = Modifier.fillParentMaxHeight().padding(bottom = bottomContentPadding)) }
                    } else {
                        itemsIndexed(
                            dramaPlayback,
                            key = { index, record -> "history_drama:${record.dramaId}:${record.seriesId}:$index" }
                        ) { _, record ->
                            val resolvedCover = record.coverImgUrl?.takeIf { it.isNotBlank() }
                                ?: state.favorites.firstOrNull { it.dramaId == record.dramaId }?.displayCoverUrl
                            PlaybackRecordCard(
                                record = record,
                                coverUrl = resolvedCover,
                                selected = record.dramaId in selectedIds,
                                selectionMode = multiSelectMode,
                                onContinue = {
                                    if (multiSelectMode) {
                                        selectedIds = selectedIds.toggleMember(record.dramaId)
                                    } else {
                                        viewModel.loadPlaybackQueueForRecord(
                                            record = record,
                                            onReady = { tracks, startIndex, startPositionMs ->
                                                playerManager.setPlaylist(tracks, startIndex, startPositionMs)
                                                onOpenPlayer()
                                            },
                                            onHydrated = { tracks, _ ->
                                                playerManager.updatePlaylistKeepingPlayback(
                                                    tracks = tracks,
                                                    expectedCurrentSeriesId = record.seriesId
                                                )
                                            },
                                            onFallback = {
                                                viewModel.loadSeriesDetail(record.seriesId) { detail ->
                                                    val url = detail?.playableUrl
                                                    val backupUrl = detail?.backupPlayableUrl
                                                    if (!url.isNullOrBlank()) {
                                                        playerManager.playSingleTrack(
                                                            TrackInfo(
                                                                seriesId = record.seriesId,
                                                                title = record.seriesName.ifBlank { detail?.name ?: "继续播放" },
                                                                audioUrl = url,
                                                                subtitleUrl = detail?.subtitleFileUrl,
                                                                coverUrl = record.coverImgUrl,
                                                                dramaId = record.dramaId,
                                                                dramaName = record.name,
                                                                backupAudioUrl = backupUrl
                                                            ),
                                                            startPositionMs = record.positionMs,
                                                            autoPlay = true
                                                        )
                                                        onOpenPlayer()
                                                    } else {
                                                        onNavigateToDetail(record.dramaId)
                                                    }
                                                }
                                            }
                                        )
                                    }
                                },
                                onOpenDetail = { if (multiSelectMode) selectedIds = selectedIds.toggleMember(record.dramaId) else onNavigateToDetail(record.dramaId) }
                            )
                        }
                    }
                }
                1 -> {
                    if (comicReadHistory.isEmpty()) {
                        item { AppLibraryEmptyState(title = "暂无漫画阅读记录", subtitle = "看过的内容会出现在这里", illustrationRes = R.drawable.xiaomiao_history_empty, modifier = Modifier.fillParentMaxHeight().padding(bottom = bottomContentPadding)) }
                    } else {
                        itemsIndexed(
                            comicReadHistory,
                            key = { index, record -> "history_comic:${record.comicId}:${record.seriesId}:$index" }
                        ) { _, record ->
                            val resolvedCover = record.coverImgUrl?.takeIf { it.isNotBlank() }
                                ?: state.favorites.firstOrNull { it.dramaId == record.comicId }?.displayCoverUrl
                            ComicReadRecordCard(
                                record = record,
                                coverUrl = resolvedCover,
                                selected = record.comicId in selectedIds,
                                selectionMode = multiSelectMode,
                                onContinue = {
                                    if (multiSelectMode) {
                                        selectedIds = selectedIds.toggleMember(record.comicId)
                                    } else {
                                        viewModel.prepareComicReaderFromHistory(record)
                                        onNavigateToComicReader(record.comicId)
                                    }
                                },
                                onOpenDetail = {
                                    if (multiSelectMode) selectedIds = selectedIds.toggleMember(record.comicId) else onNavigateToComicDetail(record.comicId)
                                }
                            )
                        }
                    }
                }
                else -> {
                    if (bookReadHistory.isEmpty()) {
                        item { AppLibraryEmptyState(title = "暂无小说阅读记录", subtitle = "看过的内容会出现在这里", illustrationRes = R.drawable.xiaomiao_history_empty, modifier = Modifier.fillParentMaxHeight().padding(bottom = bottomContentPadding)) }
                    } else {
                        itemsIndexed(
                            bookReadHistory,
                            key = { index, record -> "history_book:${record.bookId}:${record.indexId}:$index" }
                        ) { _, record ->
                            val resolvedCover = record.coverImgUrl?.takeIf { it.isNotBlank() }
                                ?: state.bookFavorites.firstOrNull { it.bookId == record.bookId }?.displayCoverUrl
                            BookReadRecordCard(
                                record = record,
                                coverUrl = resolvedCover,
                                selected = record.bookId in selectedIds,
                                selectionMode = multiSelectMode,
                                onContinue = {
                                    if (multiSelectMode) {
                                        selectedIds = selectedIds.toggleMember(record.bookId)
                                    } else {
                                        viewModel.prepareBookReaderFromHistory(record)
                                        onNavigateToBookReader(record.bookId)
                                    }
                                },
                                onOpenDetail = {
                                    if (multiSelectMode) selectedIds = selectedIds.toggleMember(record.bookId) else onNavigateToBookDetail(record.bookId)
                                }
                            )
                        }
                    }
                }
            }
            }
                }
            }
        }
        }
    }
    }
}


@Composable
private fun CertificationEmptyState(
    modifier: Modifier = Modifier,
    subtitle: String = "当前没有可用的认证题目"
) {
    val illustrationRes = R.drawable.xiaomiao_certification_empty


    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            XiaomiaoIllustration(illustrationRes)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "暂无认证题目",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun CertificationPage(
    certification: CertificationPayload?,
    isLoading: Boolean,
    pageSession: Long,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSubmit: (Map<String, String>, (CertificationSubmitResult?) -> Unit) -> Unit
) {
    // 加载中一律不使用旧 payload 渲染，避免重新进入页面时上一轮第一题残留一帧。
    val payload = if (isLoading) null else certification
    val questions = payload?.questions.orEmpty()
    val questionSessionKey = remember(pageSession, questions) {
        pageSession.toString() + ":" + questions.joinToString("|") { it.id }
    }
    var currentIndex by remember(questionSessionKey) { mutableIntStateOf(0) }
    var answers by remember(questionSessionKey) { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    var checkedCorrect by remember(questionSessionKey) { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var feedbackMessages by remember(questionSessionKey) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var localPassed by remember(questionSessionKey) { mutableStateOf(false) }
    var checkingQuestionId by remember(questionSessionKey) { mutableStateOf<String?>(null) }
    val safeIndex = currentIndex.coerceIn(0, (questions.size - 1).coerceAtLeast(0))
    val currentQuestion = questions.getOrNull(safeIndex)
    val showCertificationEmptyState = !isLoading && (
        payload == null || (!(payload.isCertified || localPassed) && questions.isEmpty())
    )

    fun encodedAnswers(): Map<String, String> = answers.mapValues { (_, letters) -> letters.sorted().joinToString(",") }

    fun setAnswer(q: CertificationQuestion, letter: String) {
        // 已答对的题目锁定，答错的题目允许重新选择并再次提交。
        if (checkedCorrect[q.id] == true) return
        val old = answers[q.id].orEmpty()
        val next = if (q.isMultipleChoice) {
            if (letter in old) old - letter else old + letter
        } else {
            setOf(letter)
        }
        answers = if (next.isEmpty()) answers - q.id else answers + (q.id to next)
        feedbackMessages = feedbackMessages - q.id
        if (checkedCorrect[q.id] == false) checkedCorrect = checkedCorrect - q.id
    }

    AppScaffold(title = "答题认证", onBack = onBack) { padding ->
        AppPullRefreshBox(
            refreshing = isLoading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(padding),
            refreshFeedbackText = "认证题目已刷新"
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = if (showCertificationEmptyState) {
                PaddingValues(bottom = bottomContentPadding)
            } else {
                PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = bottomContentPadding)
            },
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!showCertificationEmptyState) {
                item {
                    AppSectionHeader(
                        title = "认证答题",
                        subtitle = "按单选、多选、判断顺序完成题目；答错后可继续作答"
                    )
                }
            }
            if (showCertificationEmptyState) {
                item {
                    CertificationEmptyState(
                        subtitle = if (payload == null) {
                            "当前没有可用的认证题目，请稍后重试"
                        } else {
                            "当前没有可用的认证题目"
                        },
                        modifier = Modifier
                            .fillParentMaxHeight()
                            .padding(bottom = bottomContentPadding)
                    )
                }
            } else if (isLoading) {
                item(key = "cert-loading-$pageSession") {
                    MiaoWuLoadingIndicator(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        size = MiaoWuPageLoadingSize,
                        message = MiaoWuLoadingPageMessage
                    )
                }
            } else if (payload == null) {
                item {
                    CertificationEmptyState(
                        subtitle = "当前没有可用的认证题目，请稍后重试",
                        modifier = Modifier.fillParentMaxHeight().padding(bottom = bottomContentPadding)
                    )
                }
            } else {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("认证标签", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                CertificationBadge(label = payload.label)
                            }
                            val total = payload.questionCount.takeIf { it > 0 } ?: questions.size
                            Text(
                                if (payload.isCertified || localPassed) "你已通过答题认证，认证标签会常驻显示在资料页和评论区。" else "本次随机抽取 $total 题。完成各题型要求即可通过；答错后可重新选择并继续作答。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (payload.isCertified || localPassed) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.extraLarge,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                CertificationBadge(label = payload.label)
                                Text("认证已通过", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("后续再次进入此页面会保持认证通过状态，不再显示答题界面。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                            }
                        }
                    }
                } else if (questions.isEmpty()) {
                    item {
                        CertificationEmptyState(
                            subtitle = "当前没有可用的认证题目",
                            modifier = Modifier.fillParentMaxHeight().padding(bottom = bottomContentPadding)
                        )
                    }
                } else {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.extraLarge,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("选题号", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                                    questions.forEachIndexed { index, q ->
                                        val selected = index == safeIndex
                                        val correct = checkedCorrect[q.id]
                                        Surface(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .appSilentClickable { currentIndex = index },
                                            shape = CircleShape,
                                            color = when {
                                                selected -> MaterialTheme.colorScheme.primary
                                                correct == true -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                correct == false -> MaterialTheme.colorScheme.errorContainer
                                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                            },
                                            border = BorderStroke(0.5.dp, when { selected || correct == true -> MaterialTheme.colorScheme.primary; correct == false -> MaterialTheme.colorScheme.error; else -> MaterialTheme.colorScheme.outlineVariant })
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = (index + 1).toString(),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    currentQuestion?.let { q ->
                        item(key = "cert-question-$pageSession-${q.id}-$safeIndex") {
                            key(pageSession, q.id, safeIndex) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.extraLarge,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AppStatusPill(
                                            text = q.typeLabel,
                                            emphasized = true,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text("第 ${safeIndex + 1}/${questions.size} 题", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(q.question, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    q.options.forEachIndexed { index, option ->
                                        val letter = ('A'.code + index).toChar().toString()
                                        val selected = letter in answers[q.id].orEmpty()
                                        Surface(
                                            modifier = Modifier.fillMaxWidth().appSilentClickable(enabled = checkedCorrect[q.id] != true) { setAnswer(q, letter) },
                                            shape = MaterialTheme.shapes.large,
                                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHighest,
                                            border = BorderStroke(0.5.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                if (q.isMultipleChoice) {
                                                    AppCircularCheckbox(selected, onCheckedChange = { setAnswer(q, letter) }, enabled = checkedCorrect[q.id] != true)
                                                } else {
                                                    AppRadioButton(selected = selected, onClick = null, enabled = checkedCorrect[q.id] != true)
                                                }
                                                Text("$letter. $option", style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                    }
                                    if (q.isMultipleChoice) {
                                        Text("多选题可选择多个答案，确认后点击下一题。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (checkedCorrect[q.id] == true) {
                                        Text("当前题回答正确，可以继续。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    val feedback = feedbackMessages[q.id].orEmpty()
                                    if (feedback.isNotBlank()) {
                                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = MaterialTheme.shapes.large) {
                                            Text(feedback, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                        }
                                    }
                                }
                            }
                            }
                        }
                    }

                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppSingleLineActionButton(
                                text = "上一题",
                                onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
                                enabled = safeIndex > 0,
                                modifier = Modifier.weight(1f),
                                shape = AppShapes.Control
                            )
                            val q = currentQuestion
                            val hasAnswer = q != null && answers[q.id].orEmpty().isNotEmpty()
                            val currentChecked = q != null && checkedCorrect[q.id] == true
                            val currentWrong = q != null && checkedCorrect[q.id] == false
                            val isCheckingCurrent = q != null && checkingQuestionId == q.id
                            val buttonText = when {
                                isCheckingCurrent -> "校验中..."
                                (currentChecked || currentWrong) && safeIndex >= questions.lastIndex -> "完成答题"
                                safeIndex >= questions.lastIndex -> "提交认证"
                                else -> "下一题"
                            }
                            AppSingleLineActionButton(
                                text = buttonText,
                                onClick = {
                                    val question = currentQuestion ?: return@AppSingleLineActionButton
                                    if (checkedCorrect[question.id] == true) {
                                        if (safeIndex < questions.lastIndex) {
                                            currentIndex = safeIndex + 1
                                        } else {
                                            feedbackMessages = feedbackMessages + (question.id to "已完成本次全部题目；如未通过，请退出后重新进入重新抽题。")
                                        }
                                        return@AppSingleLineActionButton
                                    }
                                    if (checkedCorrect[question.id] == false) {
                                        if (safeIndex < questions.lastIndex) {
                                            currentIndex = safeIndex + 1
                                        } else {
                                            feedbackMessages = feedbackMessages + (question.id to "已完成本次全部题目；如未通过，可以重新选择错误题目再提交，或退出后重新进入重新抽题。")
                                        }
                                        return@AppSingleLineActionButton
                                    }
                                    checkingQuestionId = question.id
                                    onSubmit(encodedAnswers()) { result ->
                                        if (checkingQuestionId == question.id) checkingQuestionId = null
                                        val detail = result?.details?.firstOrNull { it.id == question.id }
                                        if (result?.passed == true) {
                                            feedbackMessages = feedbackMessages - question.id
                                            checkedCorrect = checkedCorrect + (question.id to true)
                                            localPassed = true
                                        } else if (detail?.correct == true) {
                                            feedbackMessages = feedbackMessages - question.id
                                            checkedCorrect = checkedCorrect + (question.id to true)
                                            if (safeIndex < questions.lastIndex) {
                                                currentIndex = safeIndex + 1
                                            } else {
                                                feedbackMessages = feedbackMessages + (question.id to "已完成本次全部题目，但未达到通过要求，请退出后重新进入再试。")
                                            }
                                        } else if (detail != null) {
                                            val answerText = detail.answer.ifBlank { detail.answers.joinToString(",") }
                                            checkedCorrect = checkedCorrect + (question.id to false)
                                            feedbackMessages = feedbackMessages + (question.id to buildString {
                                                append("回答错误。正确答案：")
                                                append(answerText)
                                                if (detail.explain.isNotBlank()) append("\n解析：").append(detail.explain)
                                                append("\n你可以重新选择正确答案后再次提交，也可以切换题号查看其它题目。")
                                            })
                                        }
                                    }
                                },
                                enabled = !isLoading && !isCheckingCurrent && hasAnswer,
                                modifier = Modifier.weight(1f),
                                shape = AppShapes.Control
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun InvitePage(
    viewModel: MainViewModel,
    siteInfo: SiteInfoConfig,
    bottomContentPadding: Dp,
    onBack: () -> Unit
) {
    val state by viewModel.profileState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val user = state.user
    val code = (state.inviteSummary?.inviteCode ?: user?.inviteCode).orEmpty()
    // 邀请链接优先使用服务端返回值；旧服务端字段缺失时按当前实际 API 地址兜底生成。
    val inviteLink = remember(state.inviteSummary, code) {
        state.inviteSummary?.inviteLink?.takeIf { it.isNotBlank() } ?: buildInviteLinkFromApiBase(code)
    }
    val qrBitmap = remember(inviteLink) { createQrBitmap(inviteLink, size = 320) }
    val rewardRuleText = state.inviteSummary?.rewardRuleText?.takeIf { it.isNotBlank() }
        ?: "有效邀请越多，邮箱绑定奖励越高：第1-2人每人1天，第3-5人每人2天，第6-10人每人3天，第11-20人每人5天，第21人起每人7天。"
    val rebatePercent = state.inviteSummary?.let { summary ->
        summary.rebatePercent?.takeIf { it >= 0.0 }
            ?: summary.rebateRate?.takeIf { it >= 0.0 }?.let { rate ->
                // rate/ratio 字段按比例解释：0.05=5%、1.0=100%；只有大于 1 的旧数据才按直接百分数兼容。
                if (rate <= 1.0) rate * 100.0 else rate
            }
    }
    val rebatePercentText = rebatePercent?.let { percent ->
        val rounded = kotlin.math.round(percent * 100.0) / 100.0
        if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString().trimEnd('0').trimEnd('.')
    }
    // 数字配置优先于服务端兼容文案，避免旧 rebateRuleText 缓存覆盖后台最新比例。
    val rebateRuleText = rebatePercentText?.let { percent ->
        val permanentDays = state.inviteSummary?.permanentRebateDays
        val permanentRule = permanentDays?.let { "永久会员返 $it 天 VIP" } ?: "永久会员返利规则以服务端配置为准"
        "被邀请人充值 VIP 后，邀请人按充值时长的 ${percent}% 获得返利；$permanentRule。"
    } ?: state.inviteSummary?.rebateRuleText?.takeIf { it.isNotBlank() }
        ?: "邀请返利比例与永久会员返利规则以服务端当前配置为准。"
    val shareText = remember(state.inviteSummary, inviteLink, code, rewardRuleText) {
        state.inviteSummary?.shareText?.takeIf { it.isNotBlank() }
            ?: if (inviteLink.isNotBlank()) "我在用喵呜FM听广播剧、漫画和小说，有趣内容一起追。用我的邀请码 $code 注册并绑定邮箱，有效邀请可领取VIP奖励：$inviteLink" else ""
    }

    LaunchedEffect(Unit) { viewModel.loadInviteSummary() }

    AppScaffold(title = "邀请有礼", onBack = onBack) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(
                    start = 18.dp,
                    end = 18.dp,
                    bottom = bottomContentPadding + 12.dp
                )
        ) {
            val compact = maxHeight < 650.dp
            val qrSize = if (compact) 106.dp else 132.dp
            val sectionSpacing = if (compact) 4.dp else 7.dp
            val ruleStyle = MaterialTheme.typography.bodySmall.copy(
                fontSize = if (compact) 11.sp else 12.sp,
                lineHeight = if (compact) 14.sp else 16.sp
            )

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(sectionSpacing),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "邀请码",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = code.ifBlank { "登录后生成" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .appSilentClickable(enabled = code.isNotBlank()) {
                                clipboardManager.setText(AnnotatedString(code))
                                viewModel.showMessage("邀请码已复制")
                            }
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (code.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "邀请二维码",
                                modifier = Modifier.size(qrSize),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Box(Modifier.size(qrSize), contentAlignment = Alignment.Center) {
                                Text("暂无二维码", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Text(
                        text = "邀请链接",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = inviteLink.ifBlank { if (state.isLoadingInviteSummary) "正在生成邀请链接" else "暂无邀请链接" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .appSilentClickable(enabled = inviteLink.isNotBlank()) {
                                clipboardManager.setText(AnnotatedString(inviteLink))
                                viewModel.showMessage("邀请链接已复制")
                            }
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (inviteLink.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = if (compact) 1 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InviteStatCard("有效邀请", "${state.inviteSummary?.invitedCount ?: 0}人", Modifier.weight(1f), compact)
                    InviteStatCard("已领取", "${state.inviteSummary?.rewardDays ?: 0}天VIP", Modifier.weight(1f), compact)
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        Modifier.padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 10.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            AppSingleLineActionButton(
                                text = "保存二维码",
                                onClick = {
                                    if (qrBitmap != null) {
                                        scope.launch {
                                            val ok = saveInviteQrToGallery(context, qrBitmap, code)
                                            viewModel.showMessage(if (ok) "二维码已保存到相册" else "二维码保存失败")
                                        }
                                    } else {
                                        viewModel.showMessage("二维码暂未生成")
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = AppShapes.Control
                            )
                            AppSingleLineActionButton(
                                text = "复制链接",
                                onClick = {
                                    if (inviteLink.isNotBlank()) {
                                        clipboardManager.setText(AnnotatedString(inviteLink))
                                        viewModel.showMessage("邀请链接已复制")
                                    } else {
                                        viewModel.showMessage("邀请链接暂未生成")
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = AppShapes.Control
                            )
                        }
                        AppPrimaryButton(
                            text = "分享",
                            onClick = {
                                if (shareText.isNotBlank()) {
                                    clipboardManager.setText(AnnotatedString(shareText))
                                    viewModel.showMessage("分享文案已复制")
                                    runCatching {
                                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }, "分享邀请"))
                                    }.onFailure {
                                        viewModel.showMessage("无法打开分享面板")
                                    }
                                } else {
                                    viewModel.showMessage("邀请信息暂未生成")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = AppShapes.Control
                        )
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        Modifier.padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 10.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp)
                    ) {
                        Text("奖励规则", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "只有有效邀请人数才能获得 VIP：被邀请人必须完成邮箱绑定，且不能与邀请人同设备或同 IP；同一人、重复设备、重复 IP 或异常邮箱均不赠送 VIP。",
                            style = ruleStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(rewardRuleText, style = ruleStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(rebateRuleText, style = ruleStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun InviteStatCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(modifier = modifier, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun buildInviteLinkFromApiBase(code: String): String {
    val inviteCode = code.trim().takeIf { it.isNotBlank() } ?: return ""
    val base = RetrofitClient.baseUrl.trim().trimEnd('/').takeIf { it.isNotBlank() } ?: return ""
    return "$base/invite?inviteCode=${URLEncoder.encode(inviteCode, "UTF-8")}"
}

private fun decodeInlinePaymentQrBitmap(value: String): Bitmap? {
    val text = value.trim()
    if (text.isBlank()) return null
    val encoded = when {
        text.startsWith("data:image/", ignoreCase = true) -> {
            val comma = text.indexOf(',')
            if (comma <= 0 || !text.substring(0, comma).contains(";base64", ignoreCase = true)) return null
            text.substring(comma + 1)
        }
        text.length >= 128 && text.all { it.isLetterOrDigit() || it == '+' || it == '/' || it == '=' || it.isWhitespace() } -> text
        else -> return null
    }
    return runCatching {
        val clean = encoded.filterNot { it.isWhitespace() }
        val bytes = runCatching { Base64.decode(clean, Base64.DEFAULT) }
            .getOrElse { Base64.decode(clean, Base64.URL_SAFE or Base64.NO_WRAP) }
        require(bytes.isNotEmpty() && bytes.size <= 8 * 1024 * 1024)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: error("Unsupported payment QR image")
    }.getOrNull()
}

private fun createQrBitmap(text: String, size: Int = 360): Bitmap? {
    if (text.isBlank()) return null
    return runCatching {
        val matrix = QRCodeWriter().encode(
            text,
            BarcodeFormat.QR_CODE,
            size,
            size,
            mapOf(EncodeHintType.MARGIN to 1)
        )
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
            for (x in 0 until size) {
                for (y in 0 until size) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
                }
            }
        }
    }.getOrNull()
}

private suspend fun saveInviteQrToGallery(context: Context, bitmap: Bitmap, code: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "miaowu_invite_${code.ifBlank { System.currentTimeMillis().toString() }}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/喵呜FM")
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
        resolver.openOutputStream(uri)?.use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) } ?: false
    }.getOrDefault(false)
}

@Composable
fun BookFavoriteListPage(
    viewModel: MainViewModel,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onNavigateToBookReader: (String) -> Unit
) {
    FavoriteListPage(
        viewModel = viewModel,
        bottomContentPadding = bottomContentPadding,
        onBack = onBack,
        onNavigateToDetail = { _ -> },
        onNavigateToBookReader = onNavigateToBookReader,
        initialTab = 2
    )
}

@Composable
fun BookReadHistoryPage(
    viewModel: MainViewModel,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onNavigateToBookReader: (String) -> Unit
) {
    val dummyPlayerManager = (LocalContext.current.applicationContext as? com.miaowufm.player.MiaoWuFMApp)?.playerManager
    if (dummyPlayerManager != null) {
        PlaybackHistoryPage(
            viewModel = viewModel,
            playerManager = dummyPlayerManager,
            bottomContentPadding = bottomContentPadding,
            onBack = onBack,
            onNavigateToDetail = { _ -> },
            onOpenPlayer = {},
            onNavigateToBookReader = onNavigateToBookReader,
            initialTab = 2
        )
    }
}


@Composable
private fun ProfileActionPill(
    text: String,
    icon: Int? = null,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.appSilentClickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(10.67.dp), tint = MaterialTheme.colorScheme.onSurface)
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun BookCloudCard(
    title: String,
    subtitle: String,
    coverUrl: String?,
    desc: String,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().appSilentClickable(onClick = onClick),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp).height(ProfileLibraryCoverHeight), verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                AppCircularCheckbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(end = 8.dp))
            }
            ProfileDownloadCoverImage(url = coverUrl, placeholder = "?", mode = ProfileCoverMode.Portrait)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Text(title.ifBlank { "未知作品" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = desc.ifBlank { "暂无简介" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!selectionMode) Icon(MiaoWuIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun BookReadRecordCard(
    record: BookReadRecord,
    coverUrl: String?,
    selected: Boolean,
    selectionMode: Boolean = false,
    onContinue: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val pageText = if (record.pageTotal > 0) "第${record.pageIndex.coerceIn(0, record.pageTotal - 1) + 1}/${record.pageTotal}页" else ""
    val chapterText = if (record.chapterTotal > 0) "第${record.chapterIndex + 1}/${record.chapterTotal}章" else record.indexName
    Card(
        modifier = Modifier.fillMaxWidth().appSilentClickable(onClick = onContinue),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp).height(ProfileLibraryCoverHeight), verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                AppCircularCheckbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(end = 8.dp))
            }
            ProfileDownloadCoverImage(url = coverUrl, placeholder = "书", mode = ProfileCoverMode.Portrait)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                AppMediaTitle(text = record.bookName.ifBlank { record.name.ifBlank { "未命名小说" } }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(record.indexName.ifBlank { chapterText }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(chapterText, pageText, formatDate(record.updatedAt)).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileActionPill(
                            text = "继续",
                            icon = MiaoWuIcons.Play,
                            onClick = onContinue
                        )
                        ProfileActionPill(
                            text = "详情",
                            onClick = onOpenDetail
                        )
                }
            }
        }
    }
}

@Composable
private fun ComicReadRecordCard(
    record: ComicReadRecord,
    coverUrl: String?,
    selected: Boolean,
    selectionMode: Boolean = false,
    onContinue: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val pageText = if (record.pageTotal > 0) "第${record.pageIndex.coerceIn(0, record.pageTotal - 1) + 1}/${record.pageTotal}页" else ""
    val chapterText = if (record.chapterTotal > 0) "第${record.chapterIndex + 1}/${record.chapterTotal}话" else record.seriesName
    Card(
        modifier = Modifier.fillMaxWidth().appSilentClickable(onClick = onContinue),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp).height(ProfileLibraryCoverHeight), verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                AppCircularCheckbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(end = 8.dp))
            }
            ProfileDownloadCoverImage(url = coverUrl, mode = ProfileCoverMode.Portrait)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                AppMediaTitle(text = record.name.ifBlank { "未命名漫画" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(record.seriesName.ifBlank { chapterText }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(chapterText, pageText, formatDate(record.updatedAt)).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileActionPill(
                            text = "继续",
                            icon = MiaoWuIcons.Play,
                            onClick = onContinue
                        )
                        ProfileActionPill(
                            text = "详情",
                            onClick = onOpenDetail
                        )
                }
            }
        }
    }
}

@Composable
private fun ProfileSubPageHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {
    AppCompactPageHeader(
        title = title,
        subtitle = subtitle,
        onBack = onBack,
        modifier = Modifier.statusBarsPadding(),
        actions = {
            AppIconButton(
                icon = MiaoWuIcons.Refresh,
                contentDescription = "刷新",
                onClick = onRefresh
            )
        }
    )
}

@Composable
private fun VipLockedTip(text: String) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(MiaoWuIcons.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val cardModifier = if (onClick != null) modifier.appSilentClickable(onClick = onClick) else modifier
    Surface(
        modifier = cardModifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlaybackRecordCard(
    record: CloudPlaybackRecord,
    coverUrl: String?,
    selected: Boolean,
    selectionMode: Boolean = false,
    onContinue: () -> Unit,
    onOpenDetail: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().appSilentClickable(onClick = onContinue),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp).height(ProfileLibraryCoverHeight), verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                AppCircularCheckbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(end = 8.dp))
            }
            ProfileDownloadCoverImage(url = coverUrl)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                AppMediaTitle(text = record.name.ifBlank { "未知剧目" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(record.seriesName.ifBlank { "未知剧集" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                AppPlaybackProgressBar(
                    progress = record.progressPercent.coerceIn(0, 100) / 100f,
                    modifier = Modifier.fillMaxWidth(),
                    height = 6.dp,
                    trackHeight = 5.dp,
                    thumbRadius = 0.dp,
                    showThumb = false
                )
                Text("${formatDuration(record.positionMs)} / ${formatDuration(record.durationMs)} · ${formatDate(record.updatedAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileActionPill(
                            text = "继续",
                            icon = MiaoWuIcons.Play,
                            onClick = onContinue
                        )
                        ProfileActionPill(
                            text = "详情",
                            onClick = onOpenDetail
                        )
                }
            }
        }
    }
}

@Composable
private fun FavoriteDramaCard(
    drama: DramaItem,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    coverMode: ProfileCoverMode = ProfileCoverMode.Square,
    seriesUnit: String = "集",
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().appSilentClickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp).height(ProfileLibraryCoverHeight), verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                AppCircularCheckbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(end = 8.dp))
            }
            ProfileDownloadCoverImage(url = drama.displayCoverUrl, mode = coverMode)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                AppMediaTitle(text = drama.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val seriesText = "${drama.dramaSeriesTotal}$seriesUnit"
                val stateText = drama.stateFlag?.takeIf { it.isNotBlank() }.orEmpty()
                Text(listOf(seriesText, stateText).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = drama.synopsis?.takeIf { it.isNotBlank() } ?: "暂无简介",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!selectionMode) Icon(MiaoWuIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
    }
}

private fun formatProfilePlayNum(num: Long): String {
    return when {
        num >= 10000 -> "${num / 10000}万"
        num >= 1000 -> "${num / 1000}k"
        else -> num.toString()
    }
}


@Composable
private fun LibraryStorageStatusCard(
    storageStatus: String,
    cloudActive: Boolean
) {
    val statusColor = MaterialTheme.colorScheme.error
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("当前同步状态", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(storageStatus, style = MaterialTheme.typography.labelMedium, color = statusColor)
        }
    }
}


@Composable
private fun MultiSelectHintCard(text: String) {
    AppNoticeCard(message = text)
}


@Composable
private fun SelectionActionBar(
    selectedCount: Int,
    totalCount: Int,
    allSelected: Boolean,
    onSelectAll: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (allSelected) "取消全选" else "全选",
                modifier = Modifier.appSilentClickable(enabled = totalCount > 0, onClick = onSelectAll),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (totalCount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "已选 $selectedCount 项",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            AppTextButton(
                text = "删除",
                onClick = onDelete,
                enabled = selectedCount > 0,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}


private fun Set<String>.toggleMember(id: String): Set<String> {
    return if (id in this) this - id else this + id
}


private val ProfileLibraryCoverHeight = 104.dp
private val ProfileLibraryPortraitCoverWidth = 78.dp

private enum class ProfileCoverMode { Square, Portrait }

@Composable
private fun ProfileDownloadCoverImage(
    url: String?,
    placeholder: String = "剧",
    mode: ProfileCoverMode = ProfileCoverMode.Square
) {
    val shape = RoundedCornerShape(10.dp)
    val coverModifier = when (mode) {
        ProfileCoverMode.Square -> Modifier.size(ProfileLibraryCoverHeight)
        ProfileCoverMode.Portrait -> Modifier.width(ProfileLibraryPortraitCoverWidth).height(ProfileLibraryCoverHeight)
    }
    AppMediaCover(
        model = url,
        contentDescription = null,
        modifier = coverModifier,
        shape = shape,
        contentScale = ContentScale.Crop,
        placeholderText = placeholder,
        backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun CoverImage(url: String?, size: Int) {
    Surface(Modifier.size(size.dp), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        AsyncImage(model = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
}

@Composable
private fun ProfileVipBadge(vipStatus: VipStatus) {
    val tier = vipDisplayBadgeTier(
        permanent = vipStatus.vipPermanent,
        level = vipStatus.vipLevel,
        fallback = vipStatus.vipName
    )
    ProfileVipCircleBadge(label = vipDisplayBadgeLabel(tier), tier = tier)
}

@Composable
private fun ProfileVipCircleBadge(
    label: String,
    tier: VipDisplayBadgeTier,
    size: Dp = 20.dp
) {
    val colors = vipDisplayBadgeColors(tier)
    var showTooltip by remember { mutableStateOf(false) }
    Box(modifier = Modifier.wrapContentSize(), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier
                .size(size)
                .appSilentClickable { showTooltip = !showTooltip },
            shape = CircleShape,
            color = colors.background,
            border = BorderStroke(1.dp, colors.border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = colors.text,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        if (showTooltip) {
            ProfileBadgeTooltip(
                text = vipDisplayBadgeTooltip(tier),
                onDismiss = { showTooltip = false }
            )
        }
    }
}

@Composable
private fun PermanentProfileVipBadge(label: String) {
    Box(
        modifier = Modifier
            .clip(MaterialTheme.shapes.extraLarge)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xFFFF5D6C),
                        Color(0xFFFF6E7C),
                        Color(0xFFFF8A96),
                        Color(0xFFFF7987),
                        Color(0xFFFF5D6C)
                    )
                )
            )
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

private enum class VipDisplayBadgeTier { MONTH, QUARTER, ANNUAL, PERMANENT }

private data class VipDisplayBadgeColors(
    val background: Color,
    val border: Color,
    val text: Color
)

@Composable
private fun vipDisplayBadgeColors(tier: VipDisplayBadgeTier): VipDisplayBadgeColors {
    return when (tier) {
        VipDisplayBadgeTier.PERMANENT -> VipDisplayBadgeColors(
            background = Color(0xFFFF5B6B),
            border = Color(0xFFFFD166),
            text = Color(0xFFFFF6D8)
        )
        VipDisplayBadgeTier.ANNUAL -> VipDisplayBadgeColors(
            background = Color(0xFFFF6A78),
            border = Color(0xFFFFC4CA),
            text = Color.White
        )
        VipDisplayBadgeTier.QUARTER -> VipDisplayBadgeColors(
            background = Color(0xFFFFEAF1),
            border = Color(0xFFFF78AE),
            text = Color(0xFFF04384)
        )
        VipDisplayBadgeTier.MONTH -> VipDisplayBadgeColors(
            background = Color(0xFFFFF1CC),
            border = Color(0xFFFFC84A),
            text = Color(0xFFE18B00)
        )
    }
}

private fun vipDisplayBadgeTier(permanent: Boolean, level: String, fallback: String = ""): VipDisplayBadgeTier {
    val raw = level.trim()
    val fallbackRaw = fallback.trim()
    val combined = "$raw $fallbackRaw"
    val upper = combined.uppercase(Locale.getDefault())
    return when {
        permanent || upper.contains("PERMANENT") || upper.contains("FOREVER") || combined.contains("永久") || combined.contains("终身") -> VipDisplayBadgeTier.PERMANENT
        upper.contains("ANNUAL") || upper.contains("YEAR") || upper.contains("YEARLY") || combined.contains("年度") || combined.contains("年卡") -> VipDisplayBadgeTier.ANNUAL
        upper.contains("QUARTER") || upper.contains("QUARTERLY") || upper.contains("SEASON") || combined.contains("季度") || combined.contains("季卡") -> VipDisplayBadgeTier.QUARTER
        upper.contains("MONTH") || upper.contains("MONTHLY") || combined.contains("月度") || combined.contains("月卡") -> VipDisplayBadgeTier.MONTH
        else -> VipDisplayBadgeTier.MONTH
    }
}

private fun vipDisplayBadgeLabel(tier: VipDisplayBadgeTier): String {
    return when (tier) {
        VipDisplayBadgeTier.PERMANENT -> "永"
        VipDisplayBadgeTier.ANNUAL -> "年"
        VipDisplayBadgeTier.QUARTER -> "季"
        VipDisplayBadgeTier.MONTH -> "月"
    }
}

private fun vipDisplayBadgeTooltip(tier: VipDisplayBadgeTier): String {
    return when (tier) {
        VipDisplayBadgeTier.PERMANENT -> "永久VIP"
        VipDisplayBadgeTier.ANNUAL -> "年度VIP"
        VipDisplayBadgeTier.QUARTER -> "季度VIP"
        VipDisplayBadgeTier.MONTH -> "月度VIP"
    }
}

@Composable
private fun ProfileBadgeTooltip(
    text: String,
    onDismiss: () -> Unit
) {
    Popup(
        alignment = Alignment.TopCenter,
        offset = IntOffset(0, -56),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.Black.copy(alpha = 0.86f)
        ) {
            Text(
                text = text,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CertificationBadge(label: String = "认证用户") {
    var showTooltip by remember { mutableStateOf(false) }
    Box(modifier = Modifier.wrapContentSize(), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier
                .size(19.dp)
                .appSilentClickable { showTooltip = !showTooltip },
            shape = CircleShape,
            color = Color(0xFF6DA8FF)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(R.drawable.ic_webicon_verified_medal_star, contentDescription = label.ifBlank { "认证用户" }, modifier = Modifier.size(12.dp), tint = Color.White)
            }
        }
        if (showTooltip) {
            ProfileBadgeTooltip(
                text = label.ifBlank { "认证用户" },
                onDismiss = { showTooltip = false }
            )
        }
    }
}

@Composable
private fun AdminBadge(label: String = "管理员") {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = Color(0xFFFFF3D6),
        border = BorderStroke(1.dp, Color(0xFFFFC857))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(MiaoWuIcons.VerifiedUser, contentDescription = null, modifier = Modifier.size(8.dp), tint = Color(0xFFE0921F))
            Text(label.ifBlank { "管理员" }, style = MaterialTheme.typography.labelSmall, color = Color(0xFFE0921F), maxLines = 1)
        }
    }
}

private fun formatVipDate(seconds: Long, includeSeconds: Boolean = false): String {
    if (seconds <= 0) return "未开通"
    val pattern = if (includeSeconds) "yyyy-MM-dd HH:mm:ss" else "yyyy-MM-dd"
    return SimpleDateFormat(pattern, Locale.CHINA).format(Date(seconds * 1000L))
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0) return "00:00"
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}

private fun formatMessagePublishedAt(timestamp: Long): String {
    if (timestamp <= 0L) return "时间未知"
    val millis = if (timestamp >= 1_000_000_000_000L) timestamp else timestamp * 1000L
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(millis))
    }.getOrDefault("时间未知")
}

private fun formatDate(seconds: Long): String {
    if (seconds <= 0) return "刚刚"
    return SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(seconds * 1000L))
}
