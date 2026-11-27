package com.miaowufm.player.ui.download

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import com.miaowufm.player.ui.common.XiaomiaoIllustration
import com.miaowufm.player.ui.common.appSilentClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.miaowufm.player.R
import androidx.compose.ui.unit.dp
import com.miaowufm.player.download.AudioDownloadManager
import com.miaowufm.player.download.DownloadStatus
import com.miaowufm.player.download.DownloadTask
import com.miaowufm.player.download.DownloadDirectoryEntry
import com.miaowufm.player.download.DownloadDramaDirectory
import com.miaowufm.player.download.OfflineContentGroup
import com.miaowufm.player.download.OfflineContentManager
import com.miaowufm.player.download.OfflineContentTask
import com.miaowufm.player.download.OfflineContentType
import com.miaowufm.player.player.AudioPlayerManager
import com.miaowufm.player.data.api.NetworkAvailability
import com.miaowufm.player.data.model.DramaSeries
import com.miaowufm.player.ui.MainViewModel
import coil.compose.AsyncImage
import com.miaowufm.player.ui.LocalGlobalSnackbarHost
import com.miaowufm.player.ui.common.AppPrimaryTextTabs
import com.miaowufm.player.ui.common.AppPrimarySwipeTabPages
import com.miaowufm.player.ui.common.rememberAppPrimaryTabProgressState
import kotlinx.coroutines.launch
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuTopBarNavigationIconSize
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.AppPlainIconButton
import com.miaowufm.player.ui.common.MiaoWuScreenBackground
import com.miaowufm.player.ui.common.AppMediaCover
import com.miaowufm.player.ui.common.AppMediaTitle
import com.miaowufm.player.ui.common.MiaoWuPortraitCoverAspectRatio
import com.miaowufm.player.ui.common.MiaoWuLoadingIndicator
import com.miaowufm.player.ui.common.AppDownloadProgressBar

private data class DramaDownloadGroup(
    val dramaId: String,
    val dramaName: String,
    val tasks: List<DownloadTask>,
    val directoryEntries: List<DownloadDirectoryEntry> = emptyList(),
    val directoryCoverUrl: String? = null
)

private fun DramaDownloadGroup.toSeedSeries(): List<DramaSeries> {
    val taskBySeriesId = tasks.associateBy { it.seriesId }
    return if (directoryEntries.isNotEmpty()) {
        directoryEntries.sortedBy { it.orderNum }.mapIndexed { index, entry ->
            val task = taskBySeriesId[entry.seriesId]
            DramaSeries(
                dramaSeriesId = entry.seriesId,
                name = entry.title.ifBlank { task?.seriesName ?: "第${index + 1}集" },
                orderNum = entry.orderNum,
                isRelease = 1,
                subtitleFileUrl = task?.subtitleUrl ?: entry.subtitleUrl,
                coverImgUrl = task?.coverUrl ?: entry.coverUrl,
                dramaId = dramaId
            )
        }
    } else {
        tasks.mapIndexed { index, task ->
            DramaSeries(
                dramaSeriesId = task.seriesId,
                name = task.seriesName.ifBlank { task.title.ifBlank { "第${index + 1}集" } },
                orderNum = index,
                isRelease = 1,
                subtitleFileUrl = task.subtitleUrl,
                coverImgUrl = task.coverUrl,
                dramaId = dramaId
            )
        }
    }
}

private fun DramaDownloadGroup.toDirectorySnapshot(series: List<DramaSeries>): DownloadDramaDirectory {
    return DownloadDramaDirectory(
        dramaId = dramaId,
        dramaName = dramaName,
        coverUrl = directoryCoverUrl ?: tasks.firstOrNull()?.coverUrl,
        entries = series.mapIndexedNotNull { index, item ->
            item.dramaSeriesId.takeIf { it.isNotBlank() }?.let { seriesId ->
                DownloadDirectoryEntry(
                    seriesId = seriesId,
                    title = item.name.ifBlank { "第${index + 1}集" },
                    orderNum = item.orderNum.takeIf { it != 0 } ?: index,
                    subtitleUrl = item.subtitleFileUrl,
                    coverUrl = item.coverImgUrl ?: item.coverUrl
                )
            }
        }
    )
}

private val DownloadActionButtonSize = 34.dp
private val DownloadActionIconSize = 18.dp
private val DownloadCoverShape = RoundedCornerShape(6.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadListScreen(
    viewModel: MainViewModel,
    downloadManager: AudioDownloadManager,
    playerManager: AudioPlayerManager,
    offlineContentManager: OfflineContentManager = OfflineContentManager,
    requestedTab: Int = 0,
    onBack: () -> Unit = {},
    onOpenPlayer: () -> Unit,
    onOpenDrama: (String) -> Unit = {},
    onOpenBook: (String) -> Unit = {},
    onOpenComic: (String) -> Unit = {},
    bottomContentPadding: Dp = 104.dp
) {
    val audioTasks by downloadManager.tasks.collectAsStateWithLifecycle()
    val audioDirectories by downloadManager.directories.collectAsStateWithLifecycle()
    val offlineTasks by offlineContentManager.tasks.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val globalSnackbarHostState = LocalGlobalSnackbarHost.current
    val localSnackbarHostState = remember { SnackbarHostState() }
    val snackbarHostState = globalSnackbarHostState ?: localSnackbarHostState
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(requestedTab) {
        selectedTab = requestedTab.coerceIn(0, 2)
    }
    val primaryTabProgressState = rememberAppPrimaryTabProgressState(
        initialIndex = selectedTab,
        ownerKey = "download-list-primary"
    )
    var selectedDramaId by rememberSaveable { mutableStateOf<String?>(null) }

    val groups = audioTasks
        .groupBy { it.dramaId }
        .map { (dramaId, groupTasks) ->
            val directory = audioDirectories.firstOrNull { it.dramaId == dramaId }
            DramaDownloadGroup(
                dramaId = dramaId,
                dramaName = directory?.dramaName?.takeIf { it.isNotBlank() }
                    ?: groupTasks.firstOrNull()?.dramaName
                    ?: "未知剧目",
                tasks = groupTasks.sortedWith(compareBy<DownloadTask> { it.seriesName }.thenBy { it.seriesId }),
                directoryEntries = directory?.entries.orEmpty().sortedBy { it.orderNum },
                directoryCoverUrl = directory?.coverUrl
            )
        }
        .sortedBy { it.dramaName }

    val bookGroups = offlineGroups(offlineTasks, OfflineContentType.BOOK)
    val comicGroups = offlineGroups(offlineTasks, OfflineContentType.COMIC)

    LaunchedEffect(audioTasks, selectedDramaId) {
        if (selectedDramaId != null && audioTasks.none { it.dramaId == selectedDramaId }) {
            selectedDramaId = null
        }
    }
    LaunchedEffect(selectedTab) {
        if (selectedTab != 0) selectedDramaId = null
    }

    val selectedGroup = selectedDramaId?.let { id -> groups.firstOrNull { it.dramaId == id } }
    LaunchedEffect(selectedDramaId) {
        selectedGroup?.let { downloadManager.prewarmDrama(it.dramaId) }
    }
    BackHandler(enabled = selectedGroup != null) { selectedDramaId = null }

    val completedCount = audioTasks.count { it.status == DownloadStatus.COMPLETED }
    val downloadingCount = audioTasks.count { it.status == DownloadStatus.DOWNLOADING }

    fun openDownloadedPlayback(task: DownloadTask) {
        scope.launch {
            val result = downloadManager.prepareDramaPlayback(task.dramaId, task.id)
            result.fold(
                onSuccess = { queue ->
                    playerManager.setPlaylist(queue.tracks, queue.startIndex)
                    onOpenPlayer()
                },
                onFailure = { error ->
                    snackbarHostState.showSnackbar(error.message ?: "本地播放失败")
                }
            )
        }
    }

    MiaoWuScreenBackground {
        Scaffold(
        snackbarHost = { },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (selectedGroup != null) {
                        AppPlainIconButton(
                            icon = MiaoWuIcons.Back,
                            contentDescription = "返回下载剧目",
                            onClick = { selectedDramaId = null },
                            iconSize = MiaoWuTopBarNavigationIconSize,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        AppPlainIconButton(
                            icon = MiaoWuIcons.Back,
                            contentDescription = "返回",
                            onClick = onBack,
                            iconSize = MiaoWuTopBarNavigationIconSize,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            selectedGroup?.dramaName ?: "下载列表",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            when {
                                selectedGroup != null -> "${selectedGroup.tasks.size} 集 · ${selectedGroup.tasks.count { it.status == DownloadStatus.COMPLETED }} 集已完成"
                                selectedTab == 1 -> if (comicGroups.isEmpty()) "暂无漫画下载" else "${comicGroups.size} 部漫画 · ${comicGroups.sumOf { it.totalCount }} 页任务"
                                selectedTab == 2 -> if (bookGroups.isEmpty()) "暂无小说下载" else "${bookGroups.size} 本小说 · ${bookGroups.sumOf { it.totalCount }} 章任务"
                                audioTasks.isEmpty() -> "暂无任务"
                                else -> "${groups.size} 部剧 · ${audioTasks.size} 个任务 · ${completedCount} 个已完成"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {},
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        containerColor = androidx.compose.ui.graphics.Color.Transparent
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (selectedGroup == null) {
                AppPrimaryTextTabs(
                    tabs = listOf("广播剧", "漫画", "小说"),
                    selectedIndex = selectedTab,
                    onSelected = { selectedTab = it },
                    progressState = primaryTabProgressState,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
            AppPrimarySwipeTabPages(
                selectedIndex = selectedTab,
                pageCount = 3,
                onSelected = { selectedTab = it },
                progressState = primaryTabProgressState,
                userScrollEnabled = selectedGroup == null,
                modifier = Modifier.weight(1f)
            ) { page ->
                when (page) {
                    0 -> AudioDownloadContent(
                        tasks = audioTasks,
                        groups = groups,
                        selectedGroup = selectedGroup,
                        completedCount = completedCount,
                        downloadingCount = downloadingCount,
                        bottomContentPadding = bottomContentPadding,
                        onSelectGroup = { selectedDramaId = it },
                        onRetry = { downloadManager.retry(it) },
                        onRetryGroup = { group -> group.tasks.filter { it.status == DownloadStatus.FAILED }.forEach { downloadManager.retry(it.id) } },
                        onRemove = { downloadManager.remove(it) },
                        onRemoveGroup = { group -> group.tasks.filter { it.status != DownloadStatus.DOWNLOADING }.forEach { downloadManager.remove(it.id) } },
                        onPlay = { task ->
                            val group = groups.firstOrNull { it.dramaId == task.dramaId }
                            val seedSeries = group?.toSeedSeries().orEmpty()
                            val hasSavedFullDirectory = group != null && group.directoryEntries.size > group.tasks.size
                            if (!NetworkAvailability.hasUsableNetwork() || hasSavedFullDirectory) {
                                // 离线时立即使用下载时保存的完整目录；旧任务没有目录快照时至少保证本地播放不被网络请求阻塞。
                                openDownloadedPlayback(task)
                            } else {
                                // 旧下载任务恢复联网后，先补齐在线目录，再把完整目录交给播放器。
                                viewModel.loadFullDramaSeriesDirectory(
                                    dramaId = task.dramaId,
                                    seedSeries = seedSeries,
                                    declaredTotal = maxOf(seedSeries.size, group?.directoryEntries?.size ?: 0)
                                ) { fullDirectory ->
                                    val resolvedDirectory = fullDirectory.ifEmpty { seedSeries }
                                    if (group != null && resolvedDirectory.isNotEmpty()) {
                                        downloadManager.saveDramaDirectory(group.toDirectorySnapshot(resolvedDirectory))
                                    }
                                    openDownloadedPlayback(task)
                                }
                            }
                        }
                    )
                    1 -> OfflineContentList(
                        groups = comicGroups,
                        type = OfflineContentType.COMIC,
                        emptyTitle = "暂无漫画下载",
                        emptyMessage = "下载的内容会出现在这里",
                        bottomContentPadding = bottomContentPadding,
                        onOpen = onOpenComic,
                        onRetryGroup = { offlineContentManager.retryContent(OfflineContentType.COMIC, it) },
                        onPauseGroup = { offlineContentManager.pauseContent(OfflineContentType.COMIC, it) },
                        onResumeGroup = { offlineContentManager.resumeContent(OfflineContentType.COMIC, it) },
                        onRemoveGroup = { offlineContentManager.removeContent(OfflineContentType.COMIC, it) }
                    )
                    else -> OfflineContentList(
                        groups = bookGroups,
                        type = OfflineContentType.BOOK,
                        emptyTitle = "暂无小说下载",
                        emptyMessage = "下载的内容会出现在这里",
                        bottomContentPadding = bottomContentPadding,
                        onOpen = onOpenBook,
                        onRetryGroup = { offlineContentManager.retryContent(OfflineContentType.BOOK, it) },
                        onRemoveGroup = { offlineContentManager.removeContent(OfflineContentType.BOOK, it) }
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun AudioDownloadContent(
    tasks: List<DownloadTask>,
    groups: List<DramaDownloadGroup>,
    selectedGroup: DramaDownloadGroup?,
    completedCount: Int,
    downloadingCount: Int,
    bottomContentPadding: Dp,
    onSelectGroup: (String) -> Unit,
    onRetry: (String) -> Unit,
    onRetryGroup: (DramaDownloadGroup) -> Unit,
    onRemove: (String) -> Unit,
    onRemoveGroup: (DramaDownloadGroup) -> Unit,
    onPlay: (DownloadTask) -> Unit
) {
    when {
        tasks.isEmpty() -> EmptyDownloadState(
            title = "暂无下载任务",
            message = "下载的内容会出现在这里",
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomContentPadding)
        )
        selectedGroup == null -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(groups, key = { index, group -> group.dramaId.ifBlank { "download_group_$index" } }) { _, group ->
                    DramaDownloadGroupItem(
                        group = group,
                        onClick = { onSelectGroup(group.dramaId) },
                        onRetry = { onRetryGroup(group) },
                        onRemove = { onRemoveGroup(group) }
                    )
                }
            }
        }
        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(
                    selectedGroup.tasks,
                    key = { index, task -> task.id.ifBlank { "download_task_$index" } }
                ) { _, task ->
                    DownloadEpisodeItem(
                        task = task,
                        onRetry = { onRetry(task.id) },
                        onRemove = { onRemove(task.id) },
                        onPlay = { onPlay(task) }
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineContentList(
    groups: List<OfflineContentGroup>,
    type: OfflineContentType,
    emptyTitle: String,
    emptyMessage: String,
    bottomContentPadding: Dp,
    onOpen: (String) -> Unit,
    onRetryGroup: (String) -> Unit,
    onPauseGroup: (String) -> Unit = {},
    onResumeGroup: (String) -> Unit = {},
    onRemoveGroup: (String) -> Unit
) {
    if (groups.isEmpty()) {
        EmptyDownloadState(
            title = emptyTitle,
            message = emptyMessage,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomContentPadding)
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(groups, key = { index, group -> "${group.type}_${group.contentId.ifBlank { index.toString() }}" }) { _, group ->
            OfflineContentGroupItem(
                group = group,
                type = type,
                onOpen = { onOpen(group.contentId) },
                onRetry = { onRetryGroup(group.contentId) },
                onPause = { onPauseGroup(group.contentId) },
                onResume = { onResumeGroup(group.contentId) },
                onRemove = { onRemoveGroup(group.contentId) }
            )
        }
    }
}

@Composable
private fun EmptyDownloadState(
    title: String,
    message: String,
    modifier: Modifier = Modifier
) {
    val illustrationRes = R.drawable.xiaomiao_download_empty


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
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            if (message.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}




@Composable
private fun DramaDownloadGroupItem(
    group: DramaDownloadGroup,
    onClick: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit
) {
    val completedCount = group.tasks.count { it.status == DownloadStatus.COMPLETED }
    val failedCount = group.tasks.count { it.status == DownloadStatus.FAILED }
    val downloadingCount = group.tasks.count { it.status == DownloadStatus.DOWNLOADING }
    val queuedCount = group.tasks.count { it.status == DownloadStatus.QUEUED }
    val pausedCount = group.tasks.count { it.status == DownloadStatus.PAUSED }
    val coverUrl = group.directoryCoverUrl ?: group.tasks.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
    val status = buildString {
        append("${group.tasks.size} 集 · 已完成 $completedCount 集")
        if (downloadingCount > 0) append(" · 下载中 $downloadingCount")
        if (queuedCount > 0) append(" · 等待 $queuedCount")
        if (pausedCount > 0) append(" · 已暂停 $pausedCount")
        if (failedCount > 0) append(" · 失败 $failedCount")
    }
    Card(
        modifier = Modifier.fillMaxWidth().appSilentClickable { onClick() },
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            DownloadCoverBox(
                coverUrl = coverUrl,
                status = when {
                    failedCount > 0 -> DownloadStatus.FAILED
                    group.tasks.isNotEmpty() && completedCount == group.tasks.size -> DownloadStatus.COMPLETED
                    downloadingCount > 0 -> DownloadStatus.DOWNLOADING
                    pausedCount > 0 -> DownloadStatus.PAUSED
                    else -> DownloadStatus.QUEUED
                },
                modifier = Modifier.size(54.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppMediaTitle(text = group.dramaName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("广播剧", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            if (failedCount > 0) {
                CompactDownloadIconButton(icon = MiaoWuIcons.Refresh, contentDescription = "重试", onClick = onRetry)
            }
            if (group.tasks.any { it.status != DownloadStatus.DOWNLOADING }) {
                CompactDownloadIconButton(icon = MiaoWuIcons.Delete, contentDescription = "删除", onClick = onRemove)
            }
            Icon(MiaoWuIcons.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(DownloadActionIconSize))
        }
    }
}

@Composable
private fun OfflineContentGroupItem(
    group: OfflineContentGroup,
    type: OfflineContentType,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit
) {
    val unitName = if (type == OfflineContentType.BOOK) "章" else "页"
    val typeName = if (type == OfflineContentType.BOOK) "小说" else "漫画"
    val status = buildString {
        append("${group.totalCount}${unitName} · 已完成 ${group.completedCount}${unitName}")
        if (group.downloadingCount > 0) append(" · 下载中 ${group.downloadingCount}")
        if (group.queuedCount > 0) append(" · 等待 ${group.queuedCount}")
        if (group.pausedCount > 0) append(" · 已暂停 ${group.pausedCount}")
        if (group.failedCount > 0) append(" · 失败 ${group.failedCount}")
    }
    Card(
        modifier = Modifier.fillMaxWidth().appSilentClickable(enabled = group.completedCount > 0) { onOpen() },
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            DownloadCoverBox(
                coverUrl = group.coverUrl,
                status = when {
                    group.failedCount > 0 -> DownloadStatus.FAILED
                    group.isCompleted -> DownloadStatus.COMPLETED
                    group.downloadingCount > 0 -> DownloadStatus.DOWNLOADING
                    group.pausedCount > 0 -> DownloadStatus.PAUSED
                    else -> DownloadStatus.QUEUED
                },
                modifier = Modifier.width(54.dp).aspectRatio(MiaoWuPortraitCoverAspectRatio)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppMediaTitle(text = group.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(typeName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            if (type == OfflineContentType.COMIC && (group.downloadingCount > 0 || group.queuedCount > 0)) {
                CompactDownloadIconButton(icon = MiaoWuIcons.Pause, contentDescription = "暂停", onClick = onPause)
            }
            if (type == OfflineContentType.COMIC && group.pausedCount > 0) {
                CompactDownloadIconButton(icon = MiaoWuIcons.Play, contentDescription = "继续", onClick = onResume)
            }
            if (group.failedCount > 0 && type == OfflineContentType.COMIC) {
                CompactDownloadIconButton(icon = MiaoWuIcons.Refresh, contentDescription = "重试", onClick = onRetry)
            }
            CompactDownloadIconButton(icon = MiaoWuIcons.Delete, contentDescription = "删除", onClick = onRemove)
            Icon(MiaoWuIcons.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(DownloadActionIconSize))
        }
    }
}


@Composable
private fun DownloadEpisodeItem(
    task: DownloadTask,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    onPlay: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DownloadCoverBox(
                    coverUrl = task.coverUrl,
                    status = task.status,
                    modifier = Modifier.size(width = 54.dp, height = 54.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        task.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        statusText(task),
                        style = MaterialTheme.typography.bodyMedium,
                        color = when (task.status) {
                            DownloadStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                            DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                when (task.status) {
                    DownloadStatus.FAILED -> {
                        CompactDownloadIconButton(icon = MiaoWuIcons.Refresh, contentDescription = "重试", onClick = onRetry)
                        CompactDownloadIconButton(icon = MiaoWuIcons.Delete, contentDescription = "删除", onClick = onRemove)
                    }
                    DownloadStatus.COMPLETED -> {
                        CompactFilledDownloadIconButton(icon = MiaoWuIcons.Play, contentDescription = "播放", onClick = onPlay)
                        CompactDownloadIconButton(icon = MiaoWuIcons.Delete, contentDescription = "删除", onClick = onRemove)
                    }
                    DownloadStatus.QUEUED, DownloadStatus.PAUSED -> CompactDownloadIconButton(icon = MiaoWuIcons.Delete, contentDescription = "删除", onClick = onRemove)
                    DownloadStatus.DOWNLOADING -> Unit
                }
            }

            if (task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.QUEUED) {
                Spacer(Modifier.height(10.dp))
                if (task.totalBytes > 0) {
                    AppDownloadProgressBar(
                        progress = task.progress,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        height = 8.dp
                    )
                } else {
                    MiaoWuLoadingIndicator(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        compact = true,
                        size = 22.dp
                    )
                }
            }
        }
    }
}


@Composable
private fun CompactDownloadIconButton(
    icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    AppPlainIconButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = Modifier.size(DownloadActionButtonSize),
        iconSize = DownloadActionIconSize,
        tint = tint
    )
}

@Composable
private fun CompactFilledDownloadIconButton(
    icon: Int,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(DownloadActionButtonSize)
            .appSilentClickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.primary,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(DownloadActionIconSize))
        }
    }
}


@Composable
private fun DownloadCoverBox(
    coverUrl: String?,
    status: DownloadStatus,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = DownloadCoverShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AppMediaCover(
                model = coverUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                shape = DownloadCoverShape,
                contentScale = ContentScale.Crop,
                iconRes = MiaoWuIcons.Download
            )
            Surface(
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(Modifier.padding(4.dp), contentAlignment = Alignment.Center) {
                    when (status) {
                        DownloadStatus.QUEUED -> Icon(MiaoWuIcons.Download, contentDescription = "等待下载", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(13.dp))
                        DownloadStatus.DOWNLOADING -> MiaoWuLoadingIndicator(compact = true, size = 16.dp)
                        DownloadStatus.PAUSED -> Icon(MiaoWuIcons.Pause, contentDescription = "已暂停", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(13.dp))
                        DownloadStatus.COMPLETED -> Icon(MiaoWuIcons.CheckCircle, contentDescription = "已完成", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                        DownloadStatus.FAILED -> Icon(MiaoWuIcons.Error, contentDescription = "失败", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadStatusIcon(status: DownloadStatus) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface) {
        Box(modifier = Modifier.padding(10.dp).size(24.dp), contentAlignment = Alignment.Center) {
            when (status) {
                DownloadStatus.QUEUED -> Icon(MiaoWuIcons.Download, contentDescription = "等待下载", tint = MaterialTheme.colorScheme.onSurface)
                DownloadStatus.DOWNLOADING -> MiaoWuLoadingIndicator(compact = true, size = 22.dp)
                DownloadStatus.PAUSED -> Icon(MiaoWuIcons.Pause, contentDescription = "已暂停", tint = MaterialTheme.colorScheme.onSurface)
                DownloadStatus.COMPLETED -> Icon(MiaoWuIcons.CheckCircle, contentDescription = "已完成", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                DownloadStatus.FAILED -> Icon(MiaoWuIcons.Error, contentDescription = "失败", tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

private fun statusText(task: DownloadTask): String {
    return when (task.status) {
        DownloadStatus.QUEUED -> "等待下载"
        DownloadStatus.DOWNLOADING -> {
            val percent = (task.progress * 100).toInt().coerceIn(0, 100)
            val sizeText = if (task.totalBytes > 0) {
                " · ${formatBytes(task.downloadedBytes)} / ${formatBytes(task.totalBytes)}"
            } else {
                " · ${formatBytes(task.downloadedBytes)}"
            }
            "下载中 $percent%$sizeText"
        }
        DownloadStatus.PAUSED -> "已暂停"
        DownloadStatus.COMPLETED -> "下载完成 · ${formatBytes(task.downloadedBytes)}"
        DownloadStatus.FAILED -> "下载失败：${task.errorMessage ?: "未知错误"}"
    }
}

private fun offlineGroups(tasks: List<OfflineContentTask>, type: OfflineContentType): List<OfflineContentGroup> {
    return tasks
        .filter { it.type == type }
        .groupBy { it.contentId }
        .map { (contentId, items) ->
            val sorted = items.sortedWith(compareBy<OfflineContentTask> { it.chapterIndex }.thenBy { it.pageIndex })
            OfflineContentGroup(
                type = type,
                contentId = contentId,
                title = sorted.firstOrNull()?.contentTitle?.ifBlank { contentId } ?: contentId,
                coverUrl = sorted.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
                tasks = sorted
            )
        }
        .sortedBy { it.title }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f MB".format(mb)
    return "%.1f GB".format(mb / 1024.0)
}
