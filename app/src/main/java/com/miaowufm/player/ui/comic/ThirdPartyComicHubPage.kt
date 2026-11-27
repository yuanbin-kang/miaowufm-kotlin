package com.miaowufm.player.ui.comic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.miaowufm.player.data.comic.ComicSourceManager
import com.miaowufm.player.data.comic.ManwaComicSource
import com.miaowufm.player.data.comic.ThirdPartySourceAccessStatus
import com.miaowufm.player.data.model.DramaItem
import com.miaowufm.player.ui.common.AppContentPosterCard
import com.miaowufm.player.ui.common.AppCard
import com.miaowufm.player.ui.common.AppChoiceChip
import com.miaowufm.player.ui.common.AppInlineErrorState
import com.miaowufm.player.ui.common.AppNoticeCard
import com.miaowufm.player.ui.common.AppScaffold
import com.miaowufm.player.ui.common.AppPasswordTextField
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppTextButton
import com.miaowufm.player.ui.common.AppTextField
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun normalizeThirdPartySearchText(value: String): String =
    value.lowercase().replace(Regex("[\\s\\p{P}\\p{S}]+"), "")

private fun rankThirdPartySearchRows(rows: List<DramaItem>, keyword: String): List<DramaItem> {
    val semanticKeyword = keyword.substringAfter(':', keyword).trim()
    val key = normalizeThirdPartySearchText(semanticKeyword)
    if (key.isBlank()) return rows
    return rows.withIndex()
        .sortedWith(
            compareBy<IndexedValue<DramaItem>> { indexed ->
                val title = normalizeThirdPartySearchText(indexed.value.name)
                when {
                    title == key -> 0
                    title.startsWith(key) -> 1
                    title.contains(key) -> 2
                    else -> 3
                }
            }.thenBy { indexed ->
                normalizeThirdPartySearchText(indexed.value.name).indexOf(key).let {
                    if (it >= 0) it else Int.MAX_VALUE
                }
            }.thenBy { it.index }
        )
        .map { it.value }
}

@Composable
fun ThirdPartyComicHubPage(
    initialQuery: String = "",
    onBack: () -> Unit,
    onOpenVip: () -> Unit,
    onOpenDetail: (String) -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val sources = remember { ComicSourceManager.externalSources() }
    var sourceId by rememberSaveable {
        mutableStateOf(
            ComicSourceManager.selectedSourceId()
                .takeIf { selected -> sources.any { it.id == selected } }
                ?: sources.firstOrNull()?.id.orEmpty()
        )
    }
    var query by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    var submittedQuery by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    val gridState = rememberLazyGridState()
    var refreshKey by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var rows by remember { mutableStateOf<List<DramaItem>>(emptyList()) }
    var accessStatus by remember { mutableStateOf<ThirdPartySourceAccessStatus?>(null) }
    var accessChecking by remember { mutableStateOf(true) }
    var accessPassword by remember { mutableStateOf("") }
    var accessError by remember { mutableStateOf<String?>(null) }
    var accessMessage by remember { mutableStateOf<String?>(null) }
    var accessVerifying by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val sourceRequiresAccess = sources.firstOrNull { it.id == sourceId }
        ?.requiresAccessAuthorization == true

    LaunchedEffect(sourceId, sourceRequiresAccess) {
        if (!sourceRequiresAccess) {
            // Miaowu 漫画源不使用 Manwa 的第三方密码门禁，切换源时清掉旧门禁状态。
            accessStatus = null
            accessError = null
            accessChecking = false
            return@LaunchedEffect
        }
        accessChecking = true
        ManwaComicSource.accessStatus().fold(
            onSuccess = { status ->
                accessStatus = status
                // 首次权限检查和首次内容请求共享同一个加载生命周期，避免连续弹出两次标准加载卡。
                loading = !status.enabled || status.authorized
            },
            onFailure = { accessError = it.message ?: "无法检查第三方源访问权限" }
        )
        accessChecking = false
    }

    LaunchedEffect(sourceId, submittedQuery, refreshKey, accessStatus?.authorized) {
        if (sourceId.isBlank()) return@LaunchedEffect
        if (sourceRequiresAccess && accessStatus == null) return@LaunchedEffect
        if (sourceRequiresAccess && accessStatus?.enabled == true && accessStatus?.authorized != true) {
            return@LaunchedEffect
        }
        ComicSourceManager.select(sourceId)
        error = null
        val cachedHomeRows = if (sourceId == ManwaComicSource.descriptor.id && submittedQuery.isBlank()) {
            ManwaComicSource.cachedHomeColumnsForFastDisplay()
                ?.flatMap { it.data.orEmpty() }
                ?.distinctBy { it.dramaId }
        } else {
            null
        }
        rows = cachedHomeRows.orEmpty()
        loading = cachedHomeRows == null

        val result = if (submittedQuery.isBlank()) {
            ComicSourceManager.sourceHomeColumns(sourceId)
                ?.map { columns -> columns.flatMap { it.data.orEmpty() }.distinctBy { it.dramaId } }
        } else {
            ComicSourceManager.sourceList(sourceId, 1, submittedQuery)?.map { it.rows }
        }
        val loadedRows = result?.fold(
            onSuccess = { it },
            onFailure = { failure ->
                if (cachedHomeRows == null) error = failure.message ?: "第三方漫画源加载失败"
                cachedHomeRows ?: emptyList()
            }
        ) ?: (cachedHomeRows ?: emptyList())
        rows = loadedRows.let {
            if (submittedQuery.isBlank()) it
            else rankThirdPartySearchRows(it, submittedQuery)
        }
        loading = false
    }

    if (accessChecking) {
        AppScaffold(title = "第三方漫画源", onBack = onBack) { padding ->
            ComicLoadingIndicator(modifier = Modifier.fillMaxSize().padding(padding))
        }
        return
    }

    val gate = accessStatus
    if (sourceRequiresAccess && (gate == null || (gate.enabled && !gate.authorized))) {
        var nowSeconds by remember(gate?.passwordFingerprint, gate?.nextSwitchAt) {
            mutableLongStateOf(System.currentTimeMillis() / 1000L)
        }
        LaunchedEffect(gate?.passwordFingerprint, gate?.nextSwitchAt) {
            while ((gate?.nextSwitchAt ?: 0L) > 0L) {
                nowSeconds = System.currentTimeMillis() / 1000L
                delay(1_000L)
            }
        }
        val remainingSeconds = ((gate?.nextSwitchAt ?: 0L) - nowSeconds).coerceAtLeast(0L)
        val refreshText = if ((gate?.nextSwitchAt ?: 0L) > 0L) {
            val hours = remainingSeconds / 3600L
            val minutes = (remainingSeconds % 3600L) / 60L
            val seconds = remainingSeconds % 60L
            "密码刷新时间：每天 ${gate?.dailyRefreshTime.orEmpty()} · 距离下次刷新 %02d:%02d:%02d"
                .format(hours, minutes, seconds)
        } else {
            gate?.dailyRefreshTime?.takeIf { it.isNotBlank() }?.let { "密码刷新时间：每天 $it" }.orEmpty()
        }
        AppScaffold(title = gate?.title ?: "第三方漫画源访问验证", onBack = onBack) { padding ->
            Box(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                if (gate == null) {
                    AppInlineErrorState(
                        message = accessError ?: "暂时无法检查第三方源访问权限。",
                        modifier = Modifier.widthIn(max = 480.dp),
                        onRetry = {
                            scope.launch {
                                accessChecking = true
                                ManwaComicSource.accessStatus().fold(
                                    onSuccess = { status ->
                                        accessStatus = status
                                        accessError = null
                                        loading = !status.enabled || status.authorized
                                    },
                                    onFailure = { accessError = it.message }
                                )
                                accessChecking = false
                            }
                        }
                    )
                } else {
                    AppCard(
                        modifier = Modifier.widthIn(max = 480.dp).animateContentSize(),
                        tonal = true
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AppNoticeCard(
                                title = gate.title,
                                message = gate.content
                            )
                            if (refreshText.isNotBlank()) {
                                Text(
                                    refreshText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (gate.trialEnabled && gate.trialDescription.isNotBlank()) {
                                Text(
                                    gate.trialDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            AppPasswordTextField(
                                value = accessPassword,
                                onValueChange = {
                                    accessPassword = it
                                    accessError = null
                                    accessMessage = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = gate.hint,
                                isError = !accessError.isNullOrBlank()
                            )
                            AnimatedVisibility(
                                visible = !accessError.isNullOrBlank(),
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Text(
                                    accessError.orEmpty(),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            AnimatedVisibility(
                                visible = !accessMessage.isNullOrBlank(),
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Text(
                                    accessMessage.orEmpty(),
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                if (gate.trialEnabled) {
                                    AppTextButton(
                                        text = gate.trialButtonText,
                                        enabled = !accessVerifying,
                                        onClick = {
                                            scope.launch {
                                                accessVerifying = true
                                                accessError = null
                                                accessMessage = null
                                                ManwaComicSource.requestTrialAccess().fold(
                                                    onSuccess = {
                                                        accessStatus = it.first
                                                        accessMessage = it.second
                                                    },
                                                    onFailure = {
                                                        accessError = it.message ?: gate.trialFailedText
                                                    }
                                                )
                                                accessVerifying = false
                                            }
                                        }
                                    )
                                }
                                if (gate.vipButtonText.isNotBlank() && com.miaowufm.player.data.auth.AppControlStore.isFeatureEnabled("payment")) {
                                    AppTextButton(text = gate.vipButtonText, onClick = onOpenVip)
                                }
                            }
                            if (gate.helpUrl.isNotBlank()) {
                                AppTextButton(
                                    text = gate.helpButtonText,
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !accessVerifying,
                                    onClick = { uriHandler.openUri(gate.helpUrl) }
                                )
                            }
                            AppPrimaryButton(
                                text = if (accessVerifying) "验证中" else gate.buttonText,
                                enabled = !accessVerifying && accessPassword.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    if (accessPassword.isNotBlank()) scope.launch {
                                        accessVerifying = true
                                        accessError = null
                                        accessMessage = null
                                        ManwaComicSource.verifyAccess(accessPassword).fold(
                                            onSuccess = {
                                                accessStatus = it
                                                accessPassword = ""
                                            },
                                            onFailure = { accessError = it.message ?: gate.verifyFailedText }
                                        )
                                        accessVerifying = false
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
        return
    }

    AppScaffold(
        title = sources.firstOrNull { it.id == sourceId }?.displayName ?: "第三方漫画源",
        onBack = onBack
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (sources.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sources.forEach { source ->
                        AppChoiceChip(
                            text = source.displayName,
                            selected = source.id == sourceId,
                            onClick = {
                                sourceId = source.id
                                submittedQuery = ""
                                query = ""
                            }
                        )
                    }
                }
            }
            AppTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.padding(horizontal = 16.dp),
                placeholder = "搜索当前漫画源",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submittedQuery = query.trim() }),
                trailingIcon = {
                    AppTextButton(text = "搜索", onClick = { submittedQuery = query.trim() })
                }
            )
            when {
                loading -> ComicLoadingIndicator(modifier = Modifier.fillMaxSize())
                error != null -> AppInlineErrorState(
                    message = error.orEmpty(),
                    modifier = Modifier.padding(24.dp),
                    onRetry = { refreshKey++ }
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(rows, key = { it.dramaId }) { item ->
                        AppContentPosterCard(
                            title = item.name,
                            coverUrl = item.displayCoverUrl,
                            coverAspectRatio = 0.72f,
                            metadata = item.dramaLabelNameList.orEmpty().take(2).joinToString(" · "),
                            onClick = { onOpenDetail(item.dramaId) }
                        )
                    }
                }
            }
        }
    }
}
