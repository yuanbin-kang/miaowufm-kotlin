package com.miaowufm.player.ui.book

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.miaowufm.player.data.model.BookIndex
import com.miaowufm.player.data.model.BookIndexContent
import com.miaowufm.player.data.model.BookSocialState
import com.miaowufm.player.ui.common.DirectoryBottomSheet
import com.miaowufm.player.ui.common.AppPrimaryButton
import com.miaowufm.player.ui.common.AppTextButton
import com.miaowufm.player.ui.common.AppMediaTitle
import com.miaowufm.player.ui.common.AppPlainIconButton
import com.miaowufm.player.ui.common.AppSwitch
import com.miaowufm.player.ui.common.Icon
import com.miaowufm.player.ui.common.MiaoWuIcons
import com.miaowufm.player.ui.common.MiaoWuMotion
import com.miaowufm.player.ui.common.AppStandardLoading
import com.miaowufm.player.ui.common.MiaoWuTopBarNavigationIconSize
import com.miaowufm.player.ui.common.appSilentClickable
import com.miaowufm.player.ui.reader.ReaderVolumeKeyPageTurnDispatcher
import com.miaowufm.player.ui.reader.WindowCutoutCompatApi28
import com.miaowufm.player.ui.reader.ReaderVolumePageTurnDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * Reader core rebuilt around Legado's chapter -> measured line -> page pipeline.
 * Reference implementation: https://github.com/hectorqin/legado
 * Reference files: TextChapterLayout, TextMeasure, ZhLayout, TextPageFactory (GPL-3.0).
 * This is a Compose-specific reimplementation; no old MiaoWu pagination code remains.
 */

private const val PREFS = "miaowu_book_reader_settings"
private const val LAST_PAGE = Int.MAX_VALUE
private val PAGE_HORIZONTAL = 26.dp
private val PAGE_TOP = 34.dp
private val STATUS_HEIGHT = 22.dp
private val PAGE_BOTTOM = STATUS_HEIGHT + 5.dp

private enum class ReaderMode(val title: String) {
    Slide("平移"), Scroll("上下");
    val isScroll get() = this == Scroll
}

private enum class ReaderPalette(
    val title: String,
    val background: Color,
    val foreground: Color,
    val secondary: Color,
    val panel: Color
) {
    Light("白色", Color.White, Color(0xFF111111), Color(0xFF6F6F6F), Color.White),
    Paper("米色", Color(0xFFF6E9D5), Color(0xFF3B2B25), Color(0xFF806B5E), Color(0xFFEFE0C8)),
    Green("绿底", Color(0xFFE8F2E6), Color(0xFF263128), Color(0xFF667468), Color(0xFFDDEBDD)),
    Night("夜间", Color(0xFF121011), Color(0xFFF0E7E6), Color(0xFFB8ABAD), Color(0xFF1D1A1B))
}

private data class ReaderConfig(
    val fontSize: Int = 18,
    val lineHeight: Int = 31,
    val paragraphSpacing: Int = 8,
    val palette: ReaderPalette = ReaderPalette.Light,
    val mode: ReaderMode = ReaderMode.Slide,
    val volumeKeys: Boolean = true,
    val brightness: Float = 0.6f,
    val textColorIndex: Int = 0,
    val paragraphIndent: Boolean = true
)

private val readerTextColors = listOf(
    Color(0xFF111111), Color(0xFF3B2B25), Color(0xFF50634B), Color(0xFF53677A),
    Color(0xFFF4F2EE)
)

private fun ReaderConfig.textColor(): Color = readerTextColors.getOrElse(textColorIndex) { palette.foreground }

private fun ReaderConfig.fontFamily(): FontFamily = FontFamily.Default

private enum class LineKind { Title, Body }

private data class LayoutLine(
    val text: String,
    val kind: LineKind,
    val gapBeforePx: Int = 0,
    val chapterStart: Int = 0,
    val chapterEnd: Int = 0
)

private data class LayoutPage(
    val chapterIndex: Int,
    val pageIndex: Int,
    val pageCount: Int,
    val lines: List<LayoutLine>,
    val placeholder: Boolean = false
) {
    val chapterPosition: Int
        get() = lines.firstOrNull { it.kind == LineKind.Body }?.chapterStart
            ?: lines.firstOrNull()?.chapterStart
            ?: 0
}

private data class PageAnchor(
    val chapter: Int,
    val page: Int,
    val end: Boolean = false,
    val chapterPosition: Int = -1
)

private data class VolumeTurnRequest(
    val id: Int = 0,
    val direction: ReaderVolumePageTurnDirection = ReaderVolumePageTurnDirection.NEXT
)

private data class LayoutSpec(
    val widthPx: Int,
    val heightPx: Int,
    val fontSizePx: Float,
    val bodyLinePx: Int,
    val titleSizePx: Float,
    val titleLinePx: Int,
    val paragraphGapPx: Int,
    val titleGapPx: Int,
    val letterSpacingPx: Float,
    val paragraphIndent: Boolean
)

private fun findAnchorPage(pages: List<LayoutPage>, anchor: String): Int {
    val needle = anchor.filterNot(Char::isWhitespace)
    if (needle.isBlank()) return -1
    return pages.indexOfFirst { page ->
        page.lines.any { line ->
            if (line.kind != LineKind.Body) return@any false
            val haystack = line.text.filterNot(Char::isWhitespace)
            haystack.contains(needle) ||
                needle.contains(haystack) ||
                (minOf(12, needle.length) downTo 4).any { length ->
                    haystack.contains(needle.take(length))
                }
        }
    }
}

private class LegadoChapterLayouter(private val spec: LayoutSpec) {
    private data class PositionedParagraph(val text: String, val start: Int)
    private data class BrokenLine(val text: String, val start: Int, val end: Int)

    private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = spec.fontSizePx
        typeface = Typeface.DEFAULT
        letterSpacing = spec.letterSpacingPx / spec.fontSizePx
    }
    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = spec.titleSizePx
        typeface = Typeface.DEFAULT_BOLD
    }
    private val forbiddenEnd = "（〔［｛〈《「『【〖“‘([<{"
    private val forbiddenStart = "，。！？：；、）》」』】〗〕］｝…—”’)]>},.!?:;"

    fun layout(chapterIndex: Int, title: String, raw: String): List<LayoutPage> {
        val paragraphs = normalize(raw, title)
        val all = buildList {
            breakLines(title.ifBlank { "第${chapterIndex + 1}章" }, titlePaint).forEach {
                add(LayoutLine(it.text, LineKind.Title))
            }
            paragraphs.forEachIndexed { paragraphIndex, paragraph ->
                val indent = if (spec.paragraphIndent) "　　" else ""
                breakLines(indent + paragraph.text, bodyPaint).forEachIndexed { lineIndex, line ->
                    add(
                        LayoutLine(
                            text = line.text,
                            kind = LineKind.Body,
                            gapBeforePx = when {
                                lineIndex != 0 -> 0
                                paragraphIndex == 0 -> spec.titleGapPx
                                else -> spec.paragraphGapPx
                            },
                            chapterStart = paragraph.start + (line.start - indent.length).coerceAtLeast(0),
                            chapterEnd = paragraph.start + (line.end - indent.length).coerceAtLeast(0)
                        )
                    )
                }
            }
        }
        if (all.isEmpty()) return listOf(LayoutPage(chapterIndex, 0, 1, emptyList()))

        val rawPages = mutableListOf<MutableList<LayoutLine>>()
        var page = mutableListOf<LayoutLine>()
        var used = 0
        all.forEach { line ->
            val lineHeight = if (line.kind == LineKind.Title) spec.titleLinePx else spec.bodyLinePx
            val requested = line.gapBeforePx + lineHeight
            if (page.isNotEmpty() && used + requested > spec.heightPx) {
                rawPages += page
                page = mutableListOf()
                used = 0
            }
            val safeLine = if (page.isEmpty()) line.copy(gapBeforePx = 0) else line
            page += safeLine
            used += safeLine.gapBeforePx + lineHeight
        }
        if (page.isNotEmpty()) rawPages += page
        val total = rawPages.size.coerceAtLeast(1)
        return rawPages.mapIndexed { index, lines -> LayoutPage(chapterIndex, index, total, lines) }
    }

    private fun breakLines(text: String, paint: TextPaint): List<BrokenLine> {
        if (text.isBlank()) return emptyList()
        val lines = mutableListOf<BrokenLine>()
        var start = 0
        while (start < text.length) {
            var count = paint.breakText(text, start, text.length, true, spec.widthPx.toFloat(), null).coerceAtLeast(1)
            var end = (start + count).coerceAtMost(text.length)
            if (end < text.length && end - start > 1) {
                val badEnd = text[end - 1] in forbiddenEnd
                val badStart = text[end] in forbiddenStart
                if (badEnd || badStart) end = previousCodePoint(text, end)
            }
            if (end <= start) end = (start + count).coerceAtMost(text.length)
            text.substring(start, end).trimEnd().takeIf(String::isNotBlank)?.let {
                lines += BrokenLine(it, start, end)
            }
            start = end
        }
        return lines
    }

    private fun previousCodePoint(text: String, index: Int): Int {
        val candidate = (index - 1).coerceAtLeast(0)
        return if (candidate > 0 && Character.isLowSurrogate(text[candidate]) && Character.isHighSurrogate(text[candidate - 1])) {
            candidate - 1
        } else candidate
    }

    private fun normalize(raw: String, title: String): List<PositionedParagraph> {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        val result = Regex("[^\\n]+").findAll(normalized).mapNotNull { match ->
            val leading = match.value.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
            match.value.trim().takeIf(String::isNotBlank)?.let {
                PositionedParagraph(it, match.range.first + leading)
            }
        }.toList()
        return result.dropWhile { it.text == title.trim() }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookReaderScreen(
    bookTitle: String,
    currentIndex: BookIndex?,
    content: BookIndexContent?,
    adjacentContents: Map<Int, BookIndexContent> = emptyMap(),
    loadingChapterIndexes: Set<Int> = emptySet(),
    chapterLoadErrors: Map<Int, String> = emptyMap(),
    indexes: List<BookIndex>,
    currentIdx: Int,
    isLoading: Boolean,
    error: String?,
    isCloudLoggedIn: Boolean = false,
    isVip: Boolean = false,
    isFavorite: Boolean = false,
    bookSocial: BookSocialState = BookSocialState(),
    coinBalance: Int = 0,
    onBack: () -> Unit,
    onSelectChapter: (chapterIndex: Int, pageIndex: Int) -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    onLikeBook: () -> Unit = {},
    onTipBook: (Int) -> Unit = {},
    initialPageIndex: Int = 0,
    initialPageTotal: Int = 0,
    initialTextAnchor: String = "",
    initialChapterPosition: Int = -1,
    selfManagedChapterNavigation: Boolean = false,
    downloadedChapterIndexes: Set<Int> = emptySet(),
    downloadingChapterIndexes: Set<Int> = emptySet(),
    onEnsureChapterLoaded: (Int) -> Unit = {},
    onRetryChapter: (Int) -> Unit = {},
    onSyncProgress: (chapterIndex: Int, pageIndex: Int, pageTotal: Int, progressPercent: Int) -> Unit = { _, _, _, _ -> },
    onSyncTextAnchor: (chapterIndex: Int, pageIndex: Int, pageTotal: Int, textAnchor: String) -> Unit = { _, _, _, _ -> },
    onSyncChapterPosition: (chapterIndex: Int, chapterPosition: Int) -> Unit = { _, _ -> },
    onOpenBookDetail: () -> Unit = {},
    bottomContentPadding: Dp = 0.dp
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    var config by remember { mutableStateOf(loadConfig(context)) }
    var controls by remember { mutableStateOf(false) }
    var directory by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var visibleChapter by remember { mutableIntStateOf(currentIdx) }
    var anchor by remember { mutableStateOf(PageAnchor(currentIdx, initialPageIndex, initialPageIndex == LAST_PAGE)) }
    var volumeTurnRequest by remember { mutableStateOf(VolumeTurnRequest()) }
    var restoredChapter by remember { mutableStateOf<Int?>(null) }
    val layouts = remember { mutableStateMapOf<String, List<LayoutPage>>() }
    val contents = remember(currentIdx, content?.content, adjacentContents) {
        buildMap {
            putAll(adjacentContents)
            content?.let { put(currentIdx, it) }
        }
    }
    val bodyLine = max(config.lineHeight, ceil(config.fontSize * 1.32f).toInt())
    val titleLine = max(config.lineHeight + 8, ceil((config.fontSize + 4) * 1.32f).toInt())
    val availableHeightPx = with(density) {
        (configuration.screenHeightDp.dp - bottomContentPadding - PAGE_TOP - PAGE_BOTTOM).roundToPx()
    }.coerceAtLeast(240)
    val availableWidthPx = with(density) {
        (configuration.screenWidthDp.dp - PAGE_HORIZONTAL * 2).roundToPx()
    }.coerceAtLeast(200)
    val spec = remember(config, availableWidthPx, availableHeightPx, density) {
        LayoutSpec(
            widthPx = availableWidthPx,
            heightPx = availableHeightPx,
            fontSizePx = with(density) { config.fontSize.sp.toPx() },
            bodyLinePx = with(density) { bodyLine.sp.roundToPx() },
            titleSizePx = with(density) { (config.fontSize + 4).sp.toPx() },
            titleLinePx = with(density) { titleLine.sp.roundToPx() },
            paragraphGapPx = with(density) { config.paragraphSpacing.dp.roundToPx() },
            titleGapPx = with(density) { 12.dp.roundToPx() },
            letterSpacingPx = with(density) { 0.5.sp.toPx() },
            paragraphIndent = config.paragraphIndent
        )
    }

    fun cacheKey(chapter: Int, raw: String): String = listOf(
        indexes.getOrNull(chapter)?.indexId.orEmpty(), chapter, raw.hashCode(), raw.length,
        spec.widthPx, spec.heightPx, config.fontSize, bodyLine, config.paragraphSpacing, config.paragraphIndent
    ).joinToString(":")

    LaunchedEffect(contents, visibleChapter, spec, indexes) {
        if (indexes.isEmpty()) return@LaunchedEffect
        val targets = ((visibleChapter - 2).coerceAtLeast(0)..(visibleChapter + 2).coerceAtMost(indexes.lastIndex))
            .mapNotNull { chapter ->
                val raw = contents[chapter]?.content.orEmpty()
                if (raw.isBlank()) null else Triple(chapter, raw, cacheKey(chapter, raw))
            }
            .filterNot { layouts.containsKey(it.third) }
        if (targets.isEmpty()) return@LaunchedEffect
        val built = withContext(Dispatchers.Default) {
            targets.map { (chapter, raw, key) ->
                val title = indexes[chapter].displayTitle.ifBlank { "第${chapter + 1}章" }
                key to LegadoChapterLayouter(spec).layout(chapter, title, raw)
            }
        }
        built.forEach { (key, pages) -> layouts[key] = pages }
    }

    val windowPages = remember(contents, layouts.toMap(), indexes, spec, config.mode) {
        if (config.mode.isScroll || indexes.isEmpty()) emptyList() else buildList {
            // Keep a permanent catalog-shaped window. Unloaded chapters occupy one stable slot and
            // are expanded in place when their measured pages arrive. Merely changing the current
            // chapter therefore never removes leading items or renumbers the active boundary.
            for (chapter in indexes.indices) {
                val raw = contents[chapter]?.content.orEmpty()
                val ready = if (raw.isBlank()) null else layouts[cacheKey(chapter, raw)]
                if (ready == null) add(LayoutPage(chapter, 0, 1, emptyList(), placeholder = true)) else addAll(ready)
            }
        }
    }

    LaunchedEffect(currentIdx, initialPageIndex, initialPageTotal, windowPages, config.mode) {
        val safeChapter = currentIdx.coerceIn(0, (indexes.size - 1).coerceAtLeast(0))
        val pages = windowPages.filter { it.chapterIndex == safeChapter && !it.placeholder }
        // Restore the saved cursor only once when entering a chapter. Progress synchronization can
        // update initialPageIndex/initialPageTotal while the user is already reading; treating that
        // update as another restore would snap a volume-key turn back to the chapter's last page.
        if (restoredChapter == safeChapter) return@LaunchedEffect
        if (!config.mode.isScroll && pages.isEmpty()) return@LaunchedEffect
        val restored = when {
            initialChapterPosition >= 0 -> pages.indexOfLast { page ->
                page.chapterPosition <= initialChapterPosition
            }.coerceAtLeast(0)
            initialTextAnchor.isNotBlank() -> findAnchorPage(pages, initialTextAnchor)
                .takeIf { it >= 0 } ?: run {
                if (initialPageTotal > 0) {
                    ((initialPageIndex.toFloat() / initialPageTotal) * pages.size).roundToInt()
                        .coerceIn(0, pages.lastIndex)
                } else initialPageIndex.coerceIn(0, pages.lastIndex)
            }
            initialPageIndex == LAST_PAGE -> (pages.size - 1).coerceAtLeast(0)
            initialPageTotal > 0 && pages.isNotEmpty() ->
                ((initialPageIndex.toFloat() / initialPageTotal) * pages.size).roundToInt().coerceIn(0, pages.lastIndex)
            else -> initialPageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        }
        visibleChapter = safeChapter
        anchor = PageAnchor(
            safeChapter,
            restored,
            initialPageIndex == LAST_PAGE,
            initialChapterPosition
        )
        Log.d(
            "LocalNovelProgress",
            "restore chapter=$safeChapter page=$restored/${
                pages.size
            } pos=$initialChapterPosition initialPage=$initialPageIndex/$initialPageTotal anchor=${initialTextAnchor.take(16)}"
        )
        restoredChapter = safeChapter
    }

    LaunchedEffect(visibleChapter, indexes.size) {
        (-2..2).forEach { offset -> onEnsureChapterLoaded(visibleChapter + offset) }
    }

    ReaderSystemBars(config.palette.background)
    ReaderBrightness(config.brightness)
    BackHandler(enabled = controls || directory || settings) {
        when {
            directory -> directory = false
            settings -> settings = false
            else -> controls = false
        }
    }

    val volumePageTurnHandler by rememberUpdatedState(newValue = { direction: ReaderVolumePageTurnDirection ->
        if (config.mode.isScroll) {
            volumeTurnRequest = VolumeTurnRequest(volumeTurnRequest.id + 1, direction)
        } else {
            val chapterPages = windowPages.filter { it.chapterIndex == anchor.chapter && !it.placeholder }
            when (direction) {
                ReaderVolumePageTurnDirection.PREVIOUS -> when {
                    anchor.page > 0 -> anchor = anchor.copy(
                        page = anchor.page - 1,
                        end = false,
                        chapterPosition = -1
                    )
                    anchor.chapter > 0 -> {
                        val target = anchor.chapter - 1
                        visibleChapter = target
                        anchor = PageAnchor(target, 0, end = true)
                        onEnsureChapterLoaded(target)
                        onSelectChapter(target, LAST_PAGE)
                    }
                }
                ReaderVolumePageTurnDirection.NEXT -> when {
                    anchor.page < chapterPages.lastIndex -> anchor = anchor.copy(
                        page = anchor.page + 1,
                        end = false,
                        chapterPosition = -1
                    )
                    anchor.chapter < indexes.lastIndex -> {
                        val target = anchor.chapter + 1
                        visibleChapter = target
                        anchor = PageAnchor(target, 0)
                        onEnsureChapterLoaded(target)
                        onSelectChapter(target, 0)
                    }
                }
            }
        }
        true
    })

    DisposableEffect(config.volumeKeys) {
        val token = Any()
        if (config.volumeKeys) ReaderVolumeKeyPageTurnDispatcher.register(token) { direction ->
            volumePageTurnHandler(direction)
        }
        onDispose { ReaderVolumeKeyPageTurnDispatcher.unregister(token) }
    }


    Box(
        Modifier
            .fillMaxSize()
            .background(config.palette.background)
            .padding(bottom = bottomContentPadding)
            .then(
                if (!controls && !directory && !settings) {
                    Modifier
                        .readerMenuTapObserver { controls = true }
                        .semantics {
                            contentDescription = "显示阅读菜单"
                            onClick {
                                controls = true
                                true
                            }
                        }
                } else Modifier
            )
    ) {
        when {
            indexes.isEmpty() && isLoading -> AppStandardLoading(
                modifier = Modifier.fillMaxSize()
            )
            indexes.isEmpty() && !error.isNullOrBlank() -> ErrorPage(error, onRetry)
            !config.mode.isScroll -> PagedReader(
                pages = windowPages,
                anchor = anchor,
                config = config,
                bodyLine = bodyLine,
                titleLine = titleLine,
                onAnchor = { next ->
                    val changed = next.chapter != anchor.chapter
                    anchor = next
                    visibleChapter = next.chapter
                    onEnsureChapterLoaded(next.chapter)
                    if (changed) onSelectChapter(next.chapter, if (next.end) LAST_PAGE else next.page)
                }
            )
            else -> ScrollReader(
                indexes = indexes,
                pages = buildList {
                    val from = (visibleChapter - 2).coerceAtLeast(0)
                    val to = (visibleChapter + 2).coerceAtMost(indexes.lastIndex)
                    for (chapter in from..to) {
                        val raw = contents[chapter]?.content.orEmpty()
                        if (raw.isNotBlank()) layouts[cacheKey(chapter, raw)]?.let(::addAll)
                    }
                },
                selectedChapter = if (selfManagedChapterNavigation) visibleChapter else currentIdx,
                config = config,
                bodyLine = bodyLine,
                loadingChapters = loadingChapterIndexes,
                errors = chapterLoadErrors,
                volumeTurnRequest = volumeTurnRequest,
                initialPageIndex = initialPageIndex,
                initialPageTotal = initialPageTotal,
                initialTextAnchor = initialTextAnchor,
                initialChapterPosition = initialChapterPosition,
                onRetry = onRetryChapter,
                onChapterVisible = { chapter ->
                    if (chapter != visibleChapter) visibleChapter = chapter
                    (-2..2).forEach { offset -> onEnsureChapterLoaded(chapter + offset) }
                    if (chapter != currentIdx) onSelectChapter(chapter, 0)
                },
                onProgress = { chapter, page, pageTotal, textAnchor ->
                    val progress = (((chapter + (page + 1f) / pageTotal.coerceAtLeast(1)) * 100f) /
                        indexes.size.coerceAtLeast(1)).roundToInt().coerceIn(0, 100)
                    onSyncProgress(chapter, page, pageTotal, progress)
                    onSyncTextAnchor(chapter, page, pageTotal, textAnchor)
                },
                onChapterPosition = onSyncChapterPosition
            )
        }

        ReaderStatus(
            Modifier.align(Alignment.BottomCenter),
            visibleChapter + 1,
            indexes.size,
            config
        )


        AnimatedVisibility(
            visible = controls,
            modifier = Modifier.fillMaxSize().zIndex(10f),
            enter = fadeIn(animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard)),
            exit = fadeOut(animationSpec = tween(160, easing = MiaoWuMotion.EmphasizedAccelerate))
        ) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.16f))
                    .readerMenuTapObserver {
                        controls = false
                        settings = false
                    }
            )
        }
        AnimatedVisibility(
            visible = controls,
            modifier = Modifier.align(Alignment.TopCenter).zIndex(20f),
            enter = slideInVertically(
                animationSpec = tween(MiaoWuMotion.ContentMillis, easing = MiaoWuMotion.EmphasizedDecelerate)
            ) { -it } + fadeIn(animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard)),
            exit = slideOutVertically(
                animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.EmphasizedAccelerate)
            ) { -it } + fadeOut(animationSpec = tween(160, easing = MiaoWuMotion.EmphasizedAccelerate))
        ) {
            ReaderTopBar(bookTitle, config, onBack, { directory = true }, onOpenBookDetail)
        }
        AnimatedVisibility(
            visible = controls,
            modifier = Modifier.align(Alignment.BottomCenter).zIndex(20f),
            enter = slideInVertically(
                animationSpec = tween(MiaoWuMotion.ContentMillis, easing = MiaoWuMotion.EmphasizedDecelerate)
            ) { it } + fadeIn(animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.Standard)),
            exit = slideOutVertically(
                animationSpec = tween(MiaoWuMotion.QuickMillis, easing = MiaoWuMotion.EmphasizedAccelerate)
            ) { it } + fadeOut(animationSpec = tween(160, easing = MiaoWuMotion.EmphasizedAccelerate))
        ) {
            ReaderControlBar(
                config = config,
                chapter = visibleChapter,
                total = indexes.size,
                page = anchor.page,
                pageTotal = windowPages.count { it.chapterIndex == visibleChapter && !it.placeholder }.coerceAtLeast(1),
                showSettings = settings,
                onSettings = { settings = !settings },
                onDirectory = { directory = true },
                onDetail = onOpenBookDetail,
                onConfig = { config = it; saveConfig(context, it) },
                onChapter = { target, end ->
                    if (target in indexes.indices) {
                        visibleChapter = target
                        anchor = PageAnchor(target, 0, end)
                        onSelectChapter(target, if (end) LAST_PAGE else 0)
                    }
                },
                onPage = { anchor = anchor.copy(page = it, end = false, chapterPosition = -1) }
            )
        }
    }

    val active = windowPages.firstOrNull { it.chapterIndex == anchor.chapter && it.pageIndex == anchor.page && !it.placeholder }
    LaunchedEffect(active) {
        active ?: return@LaunchedEffect
        delay(500)
        val progress = (((active.chapterIndex + (active.pageIndex + 1f) / active.pageCount) * 100f) /
            indexes.size.coerceAtLeast(1)).roundToInt().coerceIn(0, 100)
        onSyncProgress(active.chapterIndex, active.pageIndex, active.pageCount, progress)
        val textAnchor = active.lines.firstOrNull { it.kind == LineKind.Body }?.text.orEmpty().trim().take(48)
        onSyncTextAnchor(active.chapterIndex, active.pageIndex, active.pageCount, textAnchor)
        onSyncChapterPosition(active.chapterIndex, active.chapterPosition)
    }

    DirectoryBottomSheet(
        visible = directory,
        title = "目录",
        items = indexes.mapIndexed { index, item -> item.displayTitle.ifBlank { "第${index + 1}章" } },
        currentIndex = visibleChapter,
        itemSuffix = "章",
        currentText = "当前阅读",
        downloadedIndexes = downloadedChapterIndexes,
        downloadingIndexes = downloadingChapterIndexes,
        emptyText = "暂无目录",
        onDismiss = { directory = false },
        onSelect = {
            directory = false
            visibleChapter = it
            anchor = PageAnchor(it, 0)
            onSelectChapter(it, 0)
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PagedReader(
    pages: List<LayoutPage>,
    anchor: PageAnchor,
    config: ReaderConfig,
    bodyLine: Int,
    titleLine: Int,
    onAnchor: (PageAnchor) -> Unit
) {
    val count = pages.size.coerceAtLeast(1)
    val target = remember(pages, anchor) {
        val candidates = pages.withIndex().filter { it.value.chapterIndex == anchor.chapter }
        val real = candidates.filterNot { it.value.placeholder }
        when {
            real.isEmpty() -> candidates.firstOrNull()?.index ?: 0
            anchor.end -> real.last().index
            anchor.chapterPosition >= 0 -> real.indexOfLast {
                it.value.chapterPosition <= anchor.chapterPosition
            }.takeIf { it >= 0 }?.let { real[it].index } ?: real.first().index
            else -> real.getOrNull(anchor.page)?.index ?: real.last().index
        }.coerceIn(0, count - 1)
    }
    val pager = rememberPagerState(initialPage = target) { count }
    var moving by remember { mutableStateOf(false) }
    LaunchedEffect(pager, pages, target, count) {
        // Synchronize the commanded cursor before observing settled pages. Keeping these as two
        // independent effects lets the old placeholder page report itself between re-pagination
        // and scrollToPage(), overwriting a valid saved character position with chapter position 0.
        if (pager.currentPage != target || pager.settledPage != target) {
            moving = true
            pager.scrollToPage(target)
        }
        moving = false
        snapshotFlow { pager.settledPage }.collectLatest { position ->
            if (moving) return@collectLatest
            val page = pages.getOrNull(position) ?: return@collectLatest
            // `end` is only a one-shot command used to locate the previous chapter's last page.
            // Once the pager settles, clear it. Deriving it from the captured `anchor` here can use
            // a stale chapter and repeatedly snap subsequent PREVIOUS turns back to the last page.
            onAnchor(
                PageAnchor(
                    page.chapterIndex,
                    page.pageIndex,
                    end = false,
                    chapterPosition = page.chapterPosition
                )
            )
        }
    }
    HorizontalPager(
        state = pager,
        modifier = Modifier.fillMaxSize(),
        beyondBoundsPageCount = 1,
        key = { pages.getOrNull(it)?.let { p -> "${p.chapterIndex}:${p.pageIndex}:${p.placeholder}" } ?: "empty" }
    ) { position ->
        PageCanvas(pages.getOrNull(position), config, bodyLine, titleLine)
    }
}

private fun Modifier.readerMenuTapObserver(
    onTap: () -> Unit
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val start = down.position
        val startTime = down.uptimeMillis
        val maxMove = 12.dp.toPx()
        var maxDistance = 0f
        var finished = false
        while (!finished) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
            if (change == null) {
                finished = true
            } else if (change.pressed) {
                val dx = change.position.x - start.x
                val dy = change.position.y - start.y
                maxDistance = maxOf(maxDistance, sqrt((dx * dx + dy * dy).toDouble()).toFloat())
                if (maxDistance > maxMove) finished = true
            } else {
                finished = true
                if (maxDistance <= maxMove && (change.uptimeMillis - startTime) in 20L..430L) {
                    change.consume()
                    onTap()
                }
            }
        }
    }
}

@Composable
private fun PageCanvas(page: LayoutPage?, config: ReaderConfig, bodyLine: Int, titleLine: Int) {
    if (page == null || page.placeholder) {
        AppStandardLoading(modifier = Modifier.fillMaxSize())
        return
    }
    Column(
        Modifier.fillMaxSize().padding(
            start = PAGE_HORIZONTAL,
            end = PAGE_HORIZONTAL,
            top = PAGE_TOP,
            bottom = PAGE_BOTTOM
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            // A chapter tail must keep Legado-style natural line placement: render only the
            // measured rows and leave the remaining viewport empty. SpaceBetween would expand
            // sparse final-page rows across the whole screen and make short endings look full.
            verticalArrangement = if (page.pageIndex < page.pageCount - 1 && page.lines.size >= 6) {
                Arrangement.SpaceBetween
            } else {
                Arrangement.Top
            }
        ) {
            page.lines.forEach { line ->
                if (line.gapBeforePx > 0) Spacer(Modifier.height(with(LocalDensity.current) { line.gapBeforePx.toDp() }))
                Text(
                    text = line.text,
                    modifier = Modifier.fillMaxWidth(),
                    color = config.textColor(),
                    fontFamily = config.fontFamily(),
                    fontSize = if (line.kind == LineKind.Title) (config.fontSize + 4).sp else config.fontSize.sp,
                    lineHeight = if (line.kind == LineKind.Title) titleLine.sp else bodyLine.sp,
                    fontWeight = if (line.kind == LineKind.Title) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ScrollReader(
    indexes: List<BookIndex>,
    pages: List<LayoutPage>,
    selectedChapter: Int,
    config: ReaderConfig,
    bodyLine: Int,
    loadingChapters: Set<Int>,
    errors: Map<Int, String>,
    volumeTurnRequest: VolumeTurnRequest,
    initialPageIndex: Int,
    initialPageTotal: Int,
    initialTextAnchor: String,
    initialChapterPosition: Int,
    onRetry: (Int) -> Unit,
    onChapterVisible: (Int) -> Unit,
    onProgress: (chapterIndex: Int, pageIndex: Int, pageTotal: Int, textAnchor: String) -> Unit,
    onChapterPosition: (chapterIndex: Int, chapterPosition: Int) -> Unit
) {
    val initialPosition = pages.indexOfFirst { it.chapterIndex == selectedChapter }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialPosition)
    var restored by remember { mutableStateOf(false) }
    var naturallyReportedChapter by remember { mutableIntStateOf(selectedChapter) }
    LaunchedEffect(volumeTurnRequest.id) {
        if (volumeTurnRequest.id == 0) return@LaunchedEffect
        val viewportHeight = listState.layoutInfo.viewportSize.height
        if (viewportHeight <= 0) return@LaunchedEffect
        val distance = (viewportHeight * 0.9f).coerceAtLeast(1f)
        listState.animateScrollBy(
            if (volumeTurnRequest.direction == ReaderVolumePageTurnDirection.NEXT) distance else -distance
        )
    }
    LaunchedEffect(selectedChapter, pages) {
        val target = selectedChapter.coerceIn(0, (indexes.size - 1).coerceAtLeast(0))
        if (!restored && pages.isNotEmpty()) {
            val chapterPages = pages.filter { it.chapterIndex == target }
            val restoredPage = when {
                initialChapterPosition >= 0 -> chapterPages.indexOfLast { page ->
                    page.chapterPosition <= initialChapterPosition
                }.coerceAtLeast(0)
                initialTextAnchor.isNotBlank() -> findAnchorPage(chapterPages, initialTextAnchor)
                    .takeIf { it >= 0 } ?: 0
                initialPageTotal > 0 && chapterPages.isNotEmpty() ->
                    ((initialPageIndex.toFloat() / initialPageTotal) * chapterPages.size)
                        .roundToInt().coerceIn(0, chapterPages.lastIndex)
                else -> initialPageIndex.coerceIn(0, (chapterPages.size - 1).coerceAtLeast(0))
            }
            val position = pages.indexOfFirst {
                it.chapterIndex == target && it.pageIndex == chapterPages.getOrNull(restoredPage)?.pageIndex
            }
            if (position >= 0) listState.scrollToItem(position)
            restored = true
            return@LaunchedEffect
        }
        // Natural scrolling reports its newly visible chapter back to the owner. That owner update
        // must not be treated as a directory/button jump, otherwise crossing a chapter boundary
        // immediately scrolls back to the chapter's first page and produces a visible snap.
        if (target == naturallyReportedChapter) return@LaunchedEffect
        val visibleChapter = pages.getOrNull(listState.firstVisibleItemIndex)?.chapterIndex
        // External chapter jumps reposition the cursor. Natural scrolling keeps the current
        // stable page key and pixel offset while the finite page cache changes around it.
        if (visibleChapter != target) {
            val position = pages.indexOfFirst { it.chapterIndex == target }
            if (position >= 0) listState.scrollToItem(position)
        }
    }
    LaunchedEffect(listState, pages) {
        snapshotFlow {
            val position = listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.offset + it.size > 0 }?.index
            position to listState.firstVisibleItemScrollOffset
        }.collectLatest { (position, _) ->
            pages.getOrNull(position ?: return@collectLatest)?.let { page ->
                val chapter = page.chapterIndex
                if (chapter in indexes.indices) {
                    naturallyReportedChapter = chapter
                    onChapterVisible(chapter)
                }
                delay(500)
                if (restored) {
                    val pageTotal = pages.count { it.chapterIndex == chapter }.coerceAtLeast(1)
                    val textAnchor = page.lines.firstOrNull { it.kind == LineKind.Body }?.text.orEmpty().trim().take(48)
                    onProgress(chapter, page.pageIndex, pageTotal, textAnchor)
                    onChapterPosition(chapter, page.chapterPosition)
                }
            }
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = PAGE_TOP, bottom = PAGE_BOTTOM)
    ) {
        if (pages.isEmpty()) {
            item(key = "loading:$selectedChapter") {
                Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                    when {
                        errors[selectedChapter] != null -> Text(
                            errors.getValue(selectedChapter),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.clickable { onRetry(selectedChapter) }
                        )
                        selectedChapter in loadingChapters -> AppStandardLoading(
                            modifier = Modifier.fillMaxSize()
                        )
                        else -> AppStandardLoading(
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        } else {
            itemsIndexed(pages, key = { _, page -> "${page.chapterIndex}:${page.pageIndex}" }) { _, page ->
                ScrollPageCanvas(page, config, bodyLine)
            }
        }
    }
}

@Composable
private fun ScrollPageCanvas(page: LayoutPage, config: ReaderConfig, bodyLine: Int) {
    // Same model as Legado ContentTextView: logical pages are placed back-to-back, without a
    // forced viewport-height gap; crossing a page boundary changes the cursor, not the pixels.
    Column(Modifier.fillMaxWidth().padding(horizontal = PAGE_HORIZONTAL)) {
        page.lines.forEach { line ->
            if (line.gapBeforePx > 0) {
                Spacer(Modifier.height(with(LocalDensity.current) { line.gapBeforePx.toDp() }))
            }
            Text(
                text = line.text,
                modifier = Modifier.fillMaxWidth(),
                color = config.textColor(),
                fontFamily = config.fontFamily(),
                fontSize = if (line.kind == LineKind.Title) (config.fontSize + 4).sp else config.fontSize.sp,
                lineHeight = if (line.kind == LineKind.Title) max(config.lineHeight + 8, ceil((config.fontSize + 4) * 1.32f).toInt()).sp else bodyLine.sp,
                fontWeight = if (line.kind == LineKind.Title) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

@Suppress("unused")
@Composable
private fun LegacyScrollReader(
    indexes: List<BookIndex>,
    contents: Map<Int, BookIndexContent>,
    selectedChapter: Int,
    config: ReaderConfig,
    bodyLine: Int,
    loadingChapters: Set<Int>,
    errors: Map<Int, String>,
    onRetry: (Int) -> Unit,
    onChapterVisible: (Int) -> Unit
) {
    val initialChapter = selectedChapter.coerceIn(0, (indexes.size - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialChapter)
    LaunchedEffect(selectedChapter, indexes.size) {
        val target = selectedChapter.coerceIn(0, (indexes.size - 1).coerceAtLeast(0))
        // Directory/button jumps need explicit positioning. A chapter change reported by natural
        // scrolling already has the same item visible and must not be snapped back to its top.
        if (listState.firstVisibleItemIndex != target) listState.scrollToItem(target)
    }
    LaunchedEffect(listState, indexes.size) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .collectLatest { chapter ->
                if (chapter in indexes.indices) onChapterVisible(chapter)
            }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = PAGE_HORIZONTAL, end = PAGE_HORIZONTAL, top = PAGE_TOP, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(36.dp)
    ) {
        itemsIndexed(indexes, key = { chapter, index -> index.indexId.ifBlank { "chapter:$chapter" } }) { chapter, index ->
            val title = index.displayTitle.ifBlank { "第${chapter + 1}章" }
            val raw = contents[chapter]?.content.orEmpty()
            val paragraphs = remember(raw, title) {
                raw.replace("\r\n", "\n").replace('\r', '\n').split(Regex("\\n+"))
                    .map(String::trim).filter(String::isNotBlank).dropWhile { it == title.trim() }
            }
            Column(verticalArrangement = Arrangement.spacedBy(config.paragraphSpacing.dp)) {
                Text(
                    title,
                    color = config.palette.foreground,
                    fontSize = (config.fontSize + 4).sp,
                    lineHeight = max(config.lineHeight + 8, ceil((config.fontSize + 4) * 1.32f).toInt()).sp,
                    fontWeight = FontWeight.Bold
                )
                when {
                    paragraphs.isNotEmpty() -> paragraphs.forEach { paragraph ->
                        Text(
                            "　　$paragraph",
                            color = config.palette.foreground,
                            fontSize = config.fontSize.sp,
                            lineHeight = bodyLine.sp,
                            letterSpacing = 0.5.sp
                        )
                    }
                    chapter in loadingChapters -> Box(
                        modifier = Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AppStandardLoading(modifier = Modifier.fillMaxSize())
                    }
                    errors[chapter] != null -> Text(
                        errors.getValue(chapter),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.clickable { onRetry(chapter) }
                    )
                    else -> Text("继续滚动以加载本章…", color = config.palette.secondary)
                }
            }
        }
    }
}

@Composable
private fun ErrorPage(message: String, retry: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(message, textAlign = TextAlign.Center)
        AppPrimaryButton(text = "重新加载", onClick = retry)
    }
}

@Composable
private fun ReaderStatus(modifier: Modifier, current: Int, total: Int, config: ReaderConfig) {
    val time = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    Row(
        modifier.fillMaxWidth().height(STATUS_HEIGHT).background(config.palette.background)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$current/${total.coerceAtLeast(1)}", color = config.palette.secondary, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        Text(time, color = config.palette.secondary, fontSize = 13.sp)
    }
}

@Composable
private fun ReaderTopBar(title: String, config: ReaderConfig, back: () -> Unit, directory: () -> Unit, detail: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppPlainIconButton(
                icon = MiaoWuIcons.Back,
                contentDescription = "返回",
                onClick = back,
                iconSize = MiaoWuTopBarNavigationIconSize,
                tint = MaterialTheme.colorScheme.onSurface
            )
            Text(
                title,
                Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            AppPlainIconButton(
                icon = MiaoWuIcons.MenuBook,
                contentDescription = "目录",
                onClick = directory,
                tint = MaterialTheme.colorScheme.onSurface
            )
            AppPlainIconButton(
                icon = MiaoWuIcons.Detail,
                contentDescription = "作品详情",
                onClick = detail,
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun LegacyReaderTopBar(title: String, config: ReaderConfig, back: () -> Unit, directory: () -> Unit, detail: () -> Unit) {
    Surface(color = config.palette.panel, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.statusBarsPadding().height(64.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppTextButton(text = "返回", onClick = back, color = config.palette.foreground)
            AppMediaTitle(text = title, modifier = Modifier.weight(1f), color = config.palette.foreground, textAlign = TextAlign.Center)
            AppTextButton(text = "目录", onClick = directory, color = config.palette.foreground)
            AppTextButton(text = "详情", onClick = detail, color = config.palette.foreground)
        }
    }
}

@Composable
private fun ReaderControlBar(
    config: ReaderConfig,
    chapter: Int,
    total: Int,
    page: Int,
    pageTotal: Int,
    showSettings: Boolean,
    onSettings: () -> Unit,
    onDirectory: () -> Unit,
    onDetail: () -> Unit,
    onConfig: (ReaderConfig) -> Unit,
    onChapter: (Int, Boolean) -> Unit,
    onPage: (Int) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (showSettings) {
                ReaderSettingsPanel(config, onConfig)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    AppTextButton(text = "上一章", onClick = { onChapter(chapter - 1, true) }, enabled = chapter > 0, leadingIcon = MiaoWuIcons.NavigateBefore)
                    Text("${chapter + 1}/${total.coerceAtLeast(1)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    AppTextButton(text = "下一章", onClick = { onChapter(chapter + 1, false) }, enabled = chapter < total - 1, trailingIcon = MiaoWuIcons.NavigateNext)
                }
                if (!config.mode.isScroll) {
                    Slider(
                        value = page.toFloat().coerceIn(0f, (pageTotal - 1).coerceAtLeast(0).toFloat()),
                        onValueChange = { onPage(it.roundToInt()) },
                        valueRange = 0f..(pageTotal - 1).coerceAtLeast(1).toFloat(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
                ReaderMenuItem(MiaoWuIcons.MenuBook, "目录", onDirectory)
                ReaderMenuItem(MiaoWuIcons.ThemeMode, if (config.palette == ReaderPalette.Night) "日间" else "夜间") {
                    onConfig(config.copy(palette = if (config.palette == ReaderPalette.Night) ReaderPalette.Paper else ReaderPalette.Night))
                }
                ReaderMenuItem(MiaoWuIcons.Settings, if (showSettings) "收起" else "设置", onSettings)
                ReaderMenuItem(MiaoWuIcons.Detail, "详情", onDetail)
            }
        }
    }
}

@Composable
private fun ReaderSettingsPanel(
    config: ReaderConfig,
    onConfig: (ReaderConfig) -> Unit
) {
    val maxPanelHeight = if (LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp) 260.dp else 520.dp
    Column(
        Modifier.heightIn(max = maxPanelHeight).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("亮度", Modifier.width(52.dp), fontSize = 14.sp)
            Slider(
                value = config.brightness,
                onValueChange = { onConfig(config.copy(brightness = it)) },
                valueRange = 0.05f..1f,
                modifier = Modifier.weight(1f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("字号", Modifier.width(52.dp), fontSize = 14.sp)
            AppTextButton("A⁻", { onConfig(config.copy(fontSize = (config.fontSize - 1).coerceAtLeast(14))) })
            Text("${config.fontSize}", Modifier.width(38.dp), textAlign = TextAlign.Center)
            AppTextButton("A⁺", { onConfig(config.copy(fontSize = (config.fontSize + 1).coerceAtMost(30))) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("颜色", Modifier.width(52.dp), fontSize = 14.sp)
            readerTextColors.forEachIndexed { index, color ->
                Surface(
                    modifier = Modifier.padding(horizontal = 4.dp).size(30.dp).appSilentClickable { onConfig(config.copy(textColorIndex = index)) },
                    shape = CircleShape,
                    color = color,
                    border = if (config.textColorIndex == index) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                ) {}
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("背景", Modifier.width(52.dp), fontSize = 14.sp)
            ReaderPalette.entries.forEach { palette ->
                Surface(
                    Modifier.padding(horizontal = 5.dp).width(58.dp).height(34.dp).appSilentClickable { onConfig(config.copy(palette = palette)) },
                    shape = RoundedCornerShape(10.dp),
                    color = palette.background,
                    border = if (config.palette == palette) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                ) {}
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("翻页", Modifier.width(52.dp), fontSize = 14.sp)
            ReaderMode.entries.forEach { mode ->
                Text(
                    mode.title,
                    Modifier.weight(1f).appSilentClickable { onConfig(config.copy(mode = mode)) }.padding(vertical = 7.dp),
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    fontWeight = if (mode == config.mode) FontWeight.Bold else FontWeight.Normal,
                    color = if (mode == config.mode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("其他", Modifier.width(52.dp), fontSize = 14.sp)
            AppTextButton("行距 ${config.lineHeight}", { onConfig(config.copy(lineHeight = (config.lineHeight + 2).let { if (it > 54) 26 else it })) })
            AppTextButton("段距 ${config.paragraphSpacing}", { onConfig(config.copy(paragraphSpacing = (config.paragraphSpacing + 2).let { if (it > 24) 2 else it })) })
            AppTextButton(if (config.paragraphIndent) "缩进开" else "缩进关", { onConfig(config.copy(paragraphIndent = !config.paragraphIndent)) })
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("音量键翻页", Modifier.weight(1f), fontSize = 14.sp)
            AppSwitch(checked = config.volumeKeys, onCheckedChange = { onConfig(config.copy(volumeKeys = it)) })
        }
    }
}

@Composable
private fun ReaderMenuItem(icon: Int, label: String, onClick: () -> Unit) {
    Column(
        Modifier.appSilentClickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.width(23.dp).height(23.dp))
        Text(label, fontSize = 12.sp)
    }
}

@Composable
private fun LegacyReaderControlBar(
    config: ReaderConfig,
    chapter: Int,
    total: Int,
    page: Int,
    pageTotal: Int,
    showSettings: Boolean,
    onSettings: () -> Unit,
    onConfig: (ReaderConfig) -> Unit,
    onChapter: (Int, Boolean) -> Unit,
    onPage: (Int) -> Unit
) {
    Surface(color = config.palette.panel, modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppTextButton(text = "上一章", onClick = { onChapter(chapter - 1, true) }, enabled = chapter > 0)
                Slider(
                    value = page.toFloat().coerceIn(0f, (pageTotal - 1).coerceAtLeast(0).toFloat()),
                    onValueChange = { onPage(it.roundToInt()) },
                    valueRange = 0f..(pageTotal - 1).coerceAtLeast(1).toFloat(),
                    modifier = Modifier.weight(1f)
                )
                AppTextButton(text = "下一章", onClick = { onChapter(chapter + 1, false) }, enabled = chapter < total - 1)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                AppTextButton(text = config.mode.title, onClick = { onConfig(config.copy(mode = if (config.mode.isScroll) ReaderMode.Slide else ReaderMode.Scroll)) })
                AppTextButton(text = if (config.palette == ReaderPalette.Night) "日间" else "夜间", onClick = { onConfig(config.copy(palette = if (config.palette == ReaderPalette.Night) ReaderPalette.Paper else ReaderPalette.Night)) })
                AppTextButton(text = "设置", onClick = onSettings)
            }
            if (showSettings) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    AppTextButton(text = "A-", onClick = { onConfig(config.copy(fontSize = (config.fontSize - 1).coerceAtLeast(14))) })
                    Text("字号 ${config.fontSize}", color = config.palette.foreground)
                    AppTextButton(text = "A+", onClick = { onConfig(config.copy(fontSize = (config.fontSize + 1).coerceAtMost(30))) })
                    AppTextButton(text = "段距", onClick = { onConfig(config.copy(paragraphSpacing = (config.paragraphSpacing + 2).let { if (it > 24) 4 else it })) })
                    AppTextButton(text = if (config.volumeKeys) "音量键✓" else "音量键", onClick = { onConfig(config.copy(volumeKeys = !config.volumeKeys)) })
                }
            }
        }
    }
}

@Composable
private fun ReaderBrightness(value: Float) {
    val activity = LocalContext.current.findActivity()
    DisposableEffect(activity, value) {
        val window = activity?.window
        val old = window?.attributes?.screenBrightness
        if (window != null) {
            window.attributes = window.attributes.apply { screenBrightness = value.coerceIn(0.05f, 1f) }
        }
        onDispose {
            if (window != null && old != null) {
                window.attributes = window.attributes.apply { screenBrightness = old }
            }
        }
    }
}

@Composable
private fun ReaderSystemBars(background: Color) {
    val context = LocalContext.current
    DisposableEffect(context, background) {
        val activity = context.findActivity()
        val window = activity?.window
        val oldStatus = window?.statusBarColor
        val oldNavigation = window?.navigationBarColor
        val oldCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowCutoutCompatApi28.read(window)
        } else {
            null
        }
        if (window != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                WindowCutoutCompatApi28.useShortEdges(window)
            }
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.setDecorFitsSystemWindows(false)
                window.insetsController?.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                window.insetsController?.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
        onDispose {
            if (window != null) {
                oldStatus?.let { window.statusBarColor = it }
                oldNavigation?.let { window.navigationBarColor = it }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && oldCutoutMode != null) {
                    WindowCutoutCompatApi28.restore(window, oldCutoutMode)
                }
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun loadConfig(context: Context): ReaderConfig {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val savedPalette = runCatching { ReaderPalette.valueOf(prefs.getString("theme", ReaderPalette.Light.name)!!) }.getOrDefault(ReaderPalette.Light)
    val palette = if (!prefs.getBoolean("whiteDefaultMigrated", false) && savedPalette == ReaderPalette.Paper) {
        prefs.edit().putBoolean("whiteDefaultMigrated", true).putString("theme", ReaderPalette.Light.name).apply()
        ReaderPalette.Light
    } else {
        if (!prefs.getBoolean("whiteDefaultMigrated", false)) prefs.edit().putBoolean("whiteDefaultMigrated", true).apply()
        savedPalette
    }
    val oldEffect = prefs.getString("pageEffect", ReaderMode.Slide.name)
    val mode = if (oldEffect == ReaderMode.Scroll.name || oldEffect == "Scroll") ReaderMode.Scroll else ReaderMode.Slide
    val colorsMigrated = prefs.getBoolean("readerColorsV2Migrated", false)
    val textColorIndex = if (colorsMigrated) {
        prefs.getInt("textColorIndex", 0).coerceIn(readerTextColors.indices)
    } else {
        prefs.edit()
            .putBoolean("readerColorsV2Migrated", true)
            .putString("theme", ReaderPalette.Light.name)
            .putInt("textColorIndex", 0)
            .apply()
        0
    }
    val oldFontSize = prefs.getInt("fontSize", 22).coerceIn(14, 30)
    val oldLineHeight = prefs.getInt("lineHeight", 42).coerceIn(24, 54)
    val oldParagraphSpacing = prefs.getInt("paragraphSpacing", 14).coerceIn(2, 24)
    val typographyMigrated = prefs.getBoolean("readerTypographyV2Migrated", false)
    val useBalancedDefaults = !typographyMigrated && oldFontSize == 22 && oldLineHeight == 42 && oldParagraphSpacing == 14
    if (!typographyMigrated) {
        prefs.edit()
            .putBoolean("readerTypographyV2Migrated", true)
            .apply {
                if (useBalancedDefaults) {
                    putInt("fontSize", 18)
                    putInt("lineHeight", 31)
                    putInt("paragraphSpacing", 8)
                }
            }
            .apply()
    }
    return ReaderConfig(
        fontSize = if (useBalancedDefaults) 18 else oldFontSize,
        lineHeight = if (useBalancedDefaults) 31 else oldLineHeight,
        paragraphSpacing = if (useBalancedDefaults) 8 else oldParagraphSpacing,
        palette = if (colorsMigrated) palette else ReaderPalette.Light,
        mode = mode,
        volumeKeys = prefs.getBoolean("volumeKeyPageTurn", true),
        brightness = prefs.getFloat("brightness", 0.6f).coerceIn(0.05f, 1f),
        textColorIndex = textColorIndex,
        paragraphIndent = prefs.getBoolean("paragraphIndent", true)
    )
}

private fun saveConfig(context: Context, config: ReaderConfig) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        .putInt("fontSize", config.fontSize)
        .putInt("lineHeight", config.lineHeight)
        .putInt("paragraphSpacing", config.paragraphSpacing)
        .putString("theme", config.palette.name)
        .putString("pageEffect", config.mode.name)
        .putBoolean("volumeKeyPageTurn", config.volumeKeys)
        .putFloat("brightness", config.brightness)
        .putInt("textColorIndex", config.textColorIndex)
        .putBoolean("paragraphIndent", config.paragraphIndent)
        .apply()
}
