package com.miaowufm.player.ui.profile

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.miaowufm.player.R
import com.miaowufm.player.data.model.BookIndex
import com.miaowufm.player.data.model.BookIndexContent
import com.miaowufm.player.data.model.ComicImage
import com.miaowufm.player.data.model.DramaSeries
import com.miaowufm.player.data.model.DramaSeriesDetail
import com.miaowufm.player.player.AudioPlayerManager
import com.miaowufm.player.player.TrackInfo
import com.miaowufm.player.ui.book.BookReaderScreen
import com.miaowufm.player.ui.comic.ComicReaderScreen
import com.miaowufm.player.ui.common.AppCircularCheckbox
import com.miaowufm.player.ui.common.AppLibraryEmptyState
import com.miaowufm.player.ui.common.AppMediaTitle
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.MiaoWuLoadingIndicator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

internal enum class LocalMediaKind { AUDIO, COMIC, NOVEL }

internal data class LocalMediaItem(
    val id: String,
    val name: String,
    val uri: String,
    val kind: LocalMediaKind,
    val addedAt: Long
)

internal class LocalLibraryActions(
    val importAudio: () -> Unit,
    val importComic: () -> Unit,
    val importNovel: () -> Unit
)

internal object LocalNovelSession {
    var item: LocalMediaItem? = null
    var generation: Long = 0
}

private const val LOCAL_LIBRARY_PREFS = "local_media_library"
private const val LOCAL_LIBRARY_KEY = "items"
private const val LOCAL_NOVEL_PROGRESS_PREFS = "local_novel_progress"

private data class LocalNovelChapter(val title: String, val content: String)
private data class LocalNovelProgress(
    val chapterIndex: Int = 0,
    val chapterPosition: Int? = null,
    val pageIndex: Int = 0,
    val pageTotal: Int = 0,
    val chapterTitle: String? = null,
    val textAnchor: String? = null
)

private val localChapterPattern = Regex(
    """(?m)^[\u3000 \t]*(正文[\u3000 \t]*)?(第[\u4e00-\u9fa5〇零一二三四五六七八九十百千万两\d]{1,12}[章回卷节部篇集幕][^\r\n]{0,40}|序章|序言|楔子|引子|前言|后记|尾声|终章|番外[^\r\n]{0,30})[\u3000 \t]*$"""
)
private val localVolumePagePattern = Regex("""(?m)^[\u3000 \t]*分卷阅读[\u3000 \t]*\d+[\u3000 \t]*$""")

private fun decodeNovel(bytes: ByteArray): String {
    if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
        return bytes.copyOfRange(3, bytes.size).toString(Charsets.UTF_8)
    }
    if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
        return bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16LE)
    }
    if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
        return bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16BE)
    }
    val utf8 = runCatching {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    }.getOrNull()
    return utf8 ?: bytes.toString(Charset.forName("GB18030"))
}

private fun parseLocalNovel(text: String, fallbackTitle: String): List<LocalNovelChapter> {
    val normalized = text.replace("\r\n", "\n").replace('\r', '\n').trim()
    val explicitMatches = localChapterPattern.findAll(normalized).toList()
    val volumeMatches = localVolumePagePattern.findAll(normalized).toList()
    // 部分常见 TXT 导出文件只保留少量原章节标题，却为每个连续内容块保留“分卷阅读 N”。
    // 这时优先使用连续分卷标记，避免目录从第一章直接跳到第八章。
    val useVolumeMarkers = volumeMatches.size >= 3 && volumeMatches.size > explicitMatches.size + 2
    val matches = if (useVolumeMarkers) volumeMatches else explicitMatches
    if (matches.isEmpty()) return listOf(LocalNovelChapter(fallbackTitle, normalized))
    val chapters = mutableListOf<LocalNovelChapter>()
    val preface = normalized.substring(0, matches.first().range.first).trim()
    if (preface.isNotBlank()) chapters += LocalNovelChapter("书籍简介", preface)
    matches.forEachIndexed { index, match ->
        val start = match.range.last + 1
        val end = matches.getOrNull(index + 1)?.range?.first ?: normalized.length
        var body = normalized.substring(start, end).trim()
        val embeddedTitle = if (useVolumeMarkers) localChapterPattern.find(body)?.takeIf { it.range.first == 0 } else null
        val title = embeddedTitle?.value?.trim() ?: match.value.trim()
        if (embeddedTitle != null) body = body.substring(embeddedTitle.range.last + 1).trim()
        chapters += LocalNovelChapter(title, body)
    }
    return chapters.filter { it.content.isNotBlank() }
        .ifEmpty { listOf(LocalNovelChapter(fallbackTitle, normalized)) }
}

private fun loadNovelProgress(context: Context, id: String): LocalNovelProgress {
    val raw = context.getSharedPreferences(LOCAL_NOVEL_PROGRESS_PREFS, Context.MODE_PRIVATE).getString(id, null)
    return runCatching { Gson().fromJson(raw, LocalNovelProgress::class.java) }.getOrNull() ?: LocalNovelProgress()
}

private fun saveNovelProgress(context: Context, id: String, progress: LocalNovelProgress) {
    context.getSharedPreferences(LOCAL_NOVEL_PROGRESS_PREFS, Context.MODE_PRIVATE)
        .edit().putString(id, Gson().toJson(progress)).apply()
}

private fun loadLocalItems(context: Context): List<LocalMediaItem> = runCatching {
    val raw = context.getSharedPreferences(LOCAL_LIBRARY_PREFS, Context.MODE_PRIVATE)
        .getString(LOCAL_LIBRARY_KEY, "[]")
    Gson().fromJson<List<LocalMediaItem>>(
        raw,
        TypeToken.getParameterized(List::class.java, LocalMediaItem::class.java).type
    ).orEmpty()
}.getOrDefault(emptyList())

private fun saveLocalItems(context: Context, items: List<LocalMediaItem>) {
    context.getSharedPreferences(LOCAL_LIBRARY_PREFS, Context.MODE_PRIVATE)
        .edit().putString(LOCAL_LIBRARY_KEY, Gson().toJson(items)).apply()
}

internal fun loadLocalItemsForProfile(context: Context): List<LocalMediaItem> = loadLocalItems(context)

internal fun saveLocalItemsForProfile(context: Context, items: List<LocalMediaItem>) {
    saveLocalItems(context, items)
}

private fun displayName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && cursor.moveToFirst()) return cursor.getString(index)
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "本地资源"
}

private fun persistReadPermission(context: Context, uri: Uri) {
    runCatching {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

@Composable
internal fun rememberLocalLibraryActions(
    onItemsChanged: (List<LocalMediaItem>) -> Unit
): LocalLibraryActions {
    val context = LocalContext.current
    fun addUris(uris: List<Uri>, kind: LocalMediaKind) {
        if (uris.isEmpty()) return
        val current = loadLocalItems(context).toMutableList()
        uris.forEach { uri ->
            persistReadPermission(context, uri)
            current.removeAll { it.uri == uri.toString() }
            current.add(
                0,
                LocalMediaItem(
                    id = "${kind.name}:${uri}",
                    name = displayName(context, uri),
                    uri = uri.toString(),
                    kind = kind,
                    addedAt = System.currentTimeMillis()
                )
            )
        }
        saveLocalItems(context, current)
        onItemsChanged(current)
    }
    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        addUris(it, LocalMediaKind.AUDIO)
    }
    val comicLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        addUris(it, LocalMediaKind.COMIC)
    }
    val novelLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        addUris(it, LocalMediaKind.NOVEL)
    }
    return remember(audioLauncher, comicLauncher, novelLauncher) {
        LocalLibraryActions(
            importAudio = { audioLauncher.launch(arrayOf("audio/*")) },
            importComic = { comicLauncher.launch(arrayOf("image/*")) },
            importNovel = { novelLauncher.launch(arrayOf("text/plain", "application/octet-stream")) }
        )
    }
}

@Composable
internal fun LocalMediaLibraryPage(
    items: List<LocalMediaItem>,
    selectedKind: LocalMediaKind,
    playerManager: AudioPlayerManager,
    bottomContentPadding: Dp,
    editing: Boolean,
    onEditingChanged: (Boolean) -> Unit,
    onDelete: (Set<String>) -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenLocalNovel: () -> Unit
) {
    val context = LocalContext.current
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var openComic by remember { mutableStateOf(false) }
    LaunchedEffect(editing) {
        if (!editing) selectedIds = emptySet()
        onEditingChanged(editing)
    }
    DisposableEffect(Unit) { onDispose { onEditingChanged(false) } }

    val visibleItems = remember(items, selectedKind) { items.filter { it.kind == selectedKind } }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        if (visibleItems.isEmpty()) {
            val typeName = when (selectedKind) {
                LocalMediaKind.AUDIO -> "音频"
                LocalMediaKind.COMIC -> "漫画"
                LocalMediaKind.NOVEL -> "小说"
            }
            AppLibraryEmptyState(
                title = "暂无本地$typeName",
                subtitle = "点击右上角更多菜单导入",
                illustrationRes = R.drawable.xiaomiao_local_empty,
                modifier = Modifier.fillMaxSize().padding(bottom = bottomContentPadding)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = bottomContentPadding + if (editing) 76.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleItems, key = { it.id }) { item ->
                    LocalMediaRow(
                        item = item,
                        editing = editing,
                        selected = item.id in selectedIds,
                        onClick = {
                            if (editing) {
                                selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                            } else when (item.kind) {
                                LocalMediaKind.AUDIO -> {
                                    playerManager.playSingleTrack(
                                        TrackInfo(
                                            seriesId = item.id,
                                            title = item.name.substringBeforeLast('.'),
                                            audioUrl = item.uri,
                                            dramaId = "local",
                                            dramaName = "本地广播剧"
                                        ),
                                        autoPlay = true
                                    )
                                    onOpenPlayer()
                                }
                                LocalMediaKind.COMIC -> openComic = true
                                LocalMediaKind.NOVEL -> {
                                    LocalNovelSession.item = item
                                    LocalNovelSession.generation++
                                    onOpenLocalNovel()
                                }
                            }
                        }
                    )
                }
            }
        }
    }
    if (editing && visibleItems.isNotEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = bottomContentPadding)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("已选择 ${selectedIds.size} 项")
                Text(
                    "删除",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(enabled = selectedIds.isNotEmpty()) {
                        onDelete(selectedIds)
                        selectedIds = emptySet()
                    }
                )
            }
        }
    }
    if (openComic) {
        val comicItems = items.filter { it.kind == LocalMediaKind.COMIC }
        val chapter = remember(comicItems) {
            DramaSeries("local-comic", "本地漫画", 1, isRelease = 1)
        }
        Dialog(
            onDismissRequest = { openComic = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
        ComicReaderScreen(
            title = "本地漫画",
            seriesList = listOf(chapter),
            currentIndex = 0,
            seriesDetail = DramaSeriesDetail(
                dramaSeriesId = chapter.dramaSeriesId,
                name = chapter.name,
                dramaSeriesImgVos = comicItems.mapIndexed { index, item -> ComicImage(item.uri, index) }
            ),
            isLoading = false,
            error = null,
            onBack = { openComic = false },
            onSelectChapter = { _, _ -> },
            onPrevChapter = {},
            onNextChapter = {},
            onOpenDetail = {},
            onRetry = {}
        )
        }
    }
}

@Composable
internal fun LocalNovelReaderRoute(onBack: () -> Unit) {
    val context = LocalContext.current
    val item = LocalNovelSession.item
    if (item == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    var novelChapters by remember(item.id) { mutableStateOf(emptyList<LocalNovelChapter>()) }
    var novelChapterIndex by remember(item.id) { mutableIntStateOf(0) }
    var novelInitialPage by remember(item.id) { mutableIntStateOf(0) }
    var novelInitialPageTotal by remember(item.id) { mutableIntStateOf(0) }
    var novelInitialTextAnchor by remember(item.id) { mutableStateOf("") }
    var novelInitialChapterPosition by remember(item.id) { mutableIntStateOf(-1) }
    var novelLoading by remember(item.id) { mutableStateOf(true) }
    LaunchedEffect(item.id) {
        novelLoading = true
        novelChapters = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(Uri.parse(item.uri))
                    ?.use { it.readBytes() } ?: error("无法读取小说文件")
                parseLocalNovel(decodeNovel(bytes), item.name.substringBeforeLast('.'))
            }.getOrElse {
                listOf(LocalNovelChapter(item.name, "无法解析此小说文件：${it.message.orEmpty()}"))
            }
        }
        loadNovelProgress(context, item.id).let { progress ->
            val titleMatchedIndex = progress.chapterTitle
                ?.takeIf { it.isNotBlank() }
                ?.let { savedTitle -> novelChapters.indexOfFirst { it.title == savedTitle } }
                ?.takeIf { it >= 0 }
            novelChapterIndex = (titleMatchedIndex ?: progress.chapterIndex)
                .coerceIn(0, (novelChapters.size - 1).coerceAtLeast(0))
            novelInitialPage = progress.pageIndex.coerceAtLeast(0)
            novelInitialPageTotal = progress.pageTotal.coerceAtLeast(0)
            novelInitialTextAnchor = progress.textAnchor.orEmpty()
            novelInitialChapterPosition = progress.chapterPosition ?: -1
            Log.d(
                "LocalNovelProgress",
                "loaded chapter=${novelChapterIndex} page=${novelInitialPage}/${novelInitialPageTotal} pos=$novelInitialChapterPosition anchor=${novelInitialTextAnchor.take(16)}"
            )
        }
        novelLoading = false
    }
    if (novelLoading || novelChapters.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            MiaoWuLoadingIndicator(size = 52.dp)
        }
        return
    }
    run {
        val indexes = remember(item.id, novelChapters) {
            novelChapters.mapIndexed { chapterIndex, chapter ->
                BookIndex(
                    indexId = "${item.id}:$chapterIndex",
                    indexName = chapter.title,
                    orderNum = chapterIndex + 1
                )
            }
        }
        val contents = remember(item.id, novelChapters) {
            novelChapters.mapIndexed { chapterIndex, chapter ->
                chapterIndex to BookIndexContent(
                    indexId = "${item.id}:$chapterIndex",
                    title = chapter.title,
                    content = chapter.content
                )
            }.toMap()
        }
        val safeIndex = novelChapterIndex.coerceIn(0, (indexes.size - 1).coerceAtLeast(0))
        key(LocalNovelSession.generation) {
        BookReaderScreen(
            bookTitle = item.name.substringBeforeLast('.'),
            currentIndex = indexes.getOrNull(safeIndex),
            content = contents[safeIndex],
            adjacentContents = contents - safeIndex,
            indexes = indexes,
            currentIdx = safeIndex,
            isLoading = novelLoading,
            error = null,
            onBack = onBack,
            onSelectChapter = { _, _ -> },
            onRetry = {},
            initialPageIndex = novelInitialPage,
            initialPageTotal = novelInitialPageTotal,
            initialTextAnchor = novelInitialTextAnchor,
            initialChapterPosition = novelInitialChapterPosition,
            selfManagedChapterNavigation = true,
            onEnsureChapterLoaded = {},
            onSyncProgress = { _, _, _, _ -> },
            onSyncTextAnchor = { chapterIndex, pageIndex, pageTotal, textAnchor ->
                novelChapterIndex = chapterIndex
                novelInitialPage = pageIndex
                novelInitialPageTotal = pageTotal
                novelInitialTextAnchor = textAnchor
                saveNovelProgress(
                    context,
                    item.id,
                    loadNovelProgress(context, item.id).copy(
                        chapterIndex = chapterIndex,
                        pageIndex = pageIndex,
                        pageTotal = pageTotal,
                        chapterTitle = indexes.getOrNull(chapterIndex)?.indexName,
                        textAnchor = textAnchor
                    )
                )
            },
            onSyncChapterPosition = { chapterIndex, chapterPosition ->
                novelInitialChapterPosition = chapterPosition
                saveNovelProgress(
                    context,
                    item.id,
                    loadNovelProgress(context, item.id).copy(
                        chapterIndex = chapterIndex,
                        chapterPosition = chapterPosition,
                        chapterTitle = indexes.getOrNull(chapterIndex)?.indexName
                    )
                )
            },
            bottomContentPadding = 0.dp
        )
        }
    }
}

@Composable
private fun LocalMediaRow(
    item: LocalMediaItem,
    editing: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    val icon = when (item.kind) {
        LocalMediaKind.AUDIO -> R.drawable.ic_webicon_music_note
        LocalMediaKind.COMIC -> R.drawable.ic_webicon_comic
        LocalMediaKind.NOVEL -> R.drawable.ic_webicon_book
    }
    val label = when (item.kind) {
        LocalMediaKind.AUDIO -> "本地音频"
        LocalMediaKind.COMIC -> "本地漫画"
        LocalMediaKind.NOVEL -> "本地小说"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, Modifier.size(24.dp), MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            AppMediaTitle(text = item.name, fontWeight = FontWeight.SemiBold)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (editing) AppCircularCheckbox(checked = selected, onCheckedChange = { onClick() })
    }
}
