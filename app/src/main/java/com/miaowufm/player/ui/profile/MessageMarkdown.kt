package com.miaowufm.player.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import coil.compose.SubcomposeAsyncImage
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val MESSAGE_MARKDOWN_LINK_TAG = "message_markdown_link"

private sealed class MessageMarkdownBlock {
    data class Paragraph(val text: String) : MessageMarkdownBlock()
    data class Heading(val level: Int, val text: String) : MessageMarkdownBlock()
    data class Quote(val text: String) : MessageMarkdownBlock()
    data class ListRun(val ordered: Boolean, val items: List<MarkdownListItem>) : MessageMarkdownBlock()
    data class Code(val text: String, val language: String = "") : MessageMarkdownBlock()
    data class Table(
        val header: List<String>,
        val rows: List<List<String>>,
        val alignments: List<TextAlign>
    ) : MessageMarkdownBlock()
    object Divider : MessageMarkdownBlock()
    /** 独占一行的 `![alt](url)`：整块出图，不再画成一行「[图片：alt]」文字。 */
    data class Image(val url: String, val alt: String) : MessageMarkdownBlock()
}

/**
 * 一条列表项。depth 是缩进层级（0 起）：以前只把 `^\s*[-+*]` 的正文取出来，
 * 二级列表被顶格画成一级，公告里"父项/子项"的层级关系整个丢掉。
 * checked 是 GFM 任务列表（`- [ ] 待办`）：不拆出来就会连方括号一起当正文显示；
 * null 表示这条不是任务项，所以老内容的形状完全不变。
 */
data class MarkdownListItem(
    val number: Int,
    val text: String,
    val depth: Int,
    val checked: Boolean? = null
)

private data class MarkdownInlineColors(
    val link: Color,
    val code: Color,
    val codeBackground: Color
)

private data class MarkdownLink(
    val label: String,
    val url: String,
    val endExclusive: Int
)

// 链接/图片的判定要允许空的方括号文本：`![](https://…)` 是公告里最常见的写法，
// 一旦这里认不出来，整条消息会被当成纯文本，块级图片分支根本没机会跑。
private val markdownSignal = Regex(
    """(?m)^\s{0,3}(?:#{1,6}\s|[-+*]\s+|\d+[.)]\s+|>\s|```)|\*\*|__|~~|!?\[[^]]*]\([^)]+\)"""
)
private val headingPattern = Regex("""^\s{0,3}(#{1,6})\s+(.+?)\s*#*\s*$""")
private val unorderedListPattern = Regex("""^([ \t]*)[-+*][ \t]+(.+)$""")
private val orderedListPattern = Regex("""^([ \t]*)(\d+)[.)][ \t]+(.+)$""")
private val quotePattern = Regex("""^\s{0,3}>\s?(.*)$""")
private val dividerPattern = Regex("""^\s{0,3}([-*_])(?:\s*\1){2,}\s*$""")
private val taskListPattern = Regex("""^\[([ xX])][ \t]+(.+)$""")
private val standaloneImagePattern = Regex("""^\s*!\[([^\]]*)]\(\s*(\S+?)\s*\)\s*$""")

/**
 * 只有"整行就是一张图片"才升成块级图片。
 * 段落中间的图片仍走行内占位 —— 把一行字从中间劈成两截比留个标记更难读。
 * 只放绝对 http(s) 地址：相对路径没有可靠的基址，与其画一个空框不如留文字。
 */
private fun standaloneImageAt(line: String): Pair<String, String>? {
    val match = standaloneImagePattern.matchEntire(line) ?: return null
    val url = match.groupValues[2]
    if (!url.startsWith("http://") && !url.startsWith("https://")) return null
    return url to match.groupValues[1].trim()
}

/**
 * 缩进换成层级：Tab 按两个空格算，最深只认 3 级 ——
 * 再深的列表在手机上已经贴到右边界，子项会被挤成一列一个字，缩进反而害了可读性。
 */
private fun markdownListDepth(indent: String): Int {
    val width = indent.fold(0) { acc, ch -> acc + if (ch == '\t') 2 else 1 }
    return (width / 2).coerceAtMost(3)
}

@Composable
internal fun MessageMarkdownContent(
    content: String,
    contentType: String,
    modifier: Modifier = Modifier
) {
    val blocks = remember(content, contentType) {
        parseMessageMarkdown(content, contentType)
    }
    val uriHandler = LocalUriHandler.current
    val scheme = MaterialTheme.colorScheme
    val inlineColors = MarkdownInlineColors(
        link = scheme.primary,
        code = scheme.onSurface,
        codeBackground = scheme.surfaceContainerHighest
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        blocks.forEachIndexed { blockIndex, block ->
            when (block) {
                is MessageMarkdownBlock.Paragraph -> {
                    MarkdownInlineText(
                        text = block.text,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = scheme.onSurface,
                            lineHeight = 24.sp
                        ),
                        colors = inlineColors,
                        onLinkClick = { uriHandler.openUri(it) }
                    )
                }

                is MessageMarkdownBlock.Heading -> {
                    // 标题三级要一眼分层：h1 大号 + 粗竖条，h2 主题色胶囊 + 细竖条，h3 及以下只降字号。
                    // 之前 h1/h2 只差 4sp，运营写「## 活动规则」和「# 公告」看着是同一级。
                    // 竖条画在 drawBehind 而不是并排一个 Box，这样文字换行时它自动等于整块高度。
                    val isTop = block.level == 1
                    val isSecond = block.level == 2
                    val accentHeading = isTop || isSecond
                    val headingStyle = when {
                        isTop -> MaterialTheme.typography.headlineSmall
                        isSecond -> MaterialTheme.typography.titleLarge
                        else -> MaterialTheme.typography.titleMedium
                    }.copy(
                        color = if (accentHeading) scheme.onSurface else scheme.onSurfaceVariant,
                        fontWeight = if (accentHeading) FontWeight.Bold else FontWeight.SemiBold,
                        lineHeight = if (isTop) 32.sp else 26.sp
                    )
                    val barModifier = Modifier.drawBehind {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(scheme.primary, scheme.primary.copy(alpha = 0.4f))
                            ),
                            topLeft = if (isSecond) Offset(6.dp.toPx(), 0f) else Offset.Zero,
                            size = Size((if (isSecond) 3 else 4).dp.toPx(), size.height),
                            cornerRadius = CornerRadius(2.dp.toPx())
                        )
                    }
                    if (isSecond) {
                        // 底色压在 drawBehind 之前，竖条才会落在胶囊上面而不是被盖住。
                        Box(
                            modifier = Modifier
                                .padding(top = if (blockIndex == 0) 0.dp else 8.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(scheme.primary.copy(alpha = 0.12f))
                                .then(barModifier)
                                .padding(start = 15.dp, end = 11.dp, top = 7.dp, bottom = 7.dp)
                        ) {
                            MarkdownInlineText(
                                text = block.text,
                                style = headingStyle,
                                colors = inlineColors,
                                onLinkClick = { uriHandler.openUri(it) }
                            )
                        }
                    } else {
                        MarkdownInlineText(
                            text = block.text,
                            style = headingStyle,
                            colors = inlineColors,
                            onLinkClick = { uriHandler.openUri(it) },
                            // 标题前面要多一点呼吸，否则紧接上一段会糊成一片；首块不加。
                            modifier = Modifier
                                .padding(top = if (blockIndex == 0) 0.dp else if (isTop) 8.dp else 4.dp)
                                .then(if (isTop) barModifier else Modifier)
                                .padding(start = if (isTop) 12.dp else 0.dp)
                        )
                    }
                }

                is MessageMarkdownBlock.Quote -> {
                    // 引用做成整块 callout：底色 + 左侧竖条。竖条用 drawBehind 画，
                    // 这样它永远等于整段引用的高度（用 Box+fillMaxHeight 在多行引用里会塌成 0 或撑爆）。
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(scheme.surfaceContainerHigh.copy(alpha = 0.5f))
                            .drawBehind {
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        listOf(scheme.primary, scheme.primary.copy(alpha = 0.3f))
                                    ),
                                    size = Size(3.dp.toPx(), size.height),
                                    cornerRadius = CornerRadius(2.dp.toPx())
                                )
                            }
                            .padding(start = 14.dp, end = 14.dp, top = 11.dp, bottom = 11.dp)
                    ) {
                        // 斜体去掉过：汉字没有斜体字面，Android 只会做合成倾斜，中文引用看着歪。
                        MarkdownInlineText(
                            text = block.text,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = scheme.onSurfaceVariant,
                                lineHeight = 22.sp
                            ),
                            colors = inlineColors,
                            onLinkClick = { uriHandler.openUri(it) }
                        )
                    }
                }

                is MessageMarkdownBlock.ListRun -> {
                    // 连续列表项归成一块：条目之间只留 4dp，块与正文之间才用 10dp，
                    // 否则一个四条的列表会被段距拉成四段独立文字，看不出是一组。
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        block.items.forEach { item ->
                            Row(
                                // 子项按层级缩进（一级 14dp）。原来无论几级都顶格画，
                                // "父项/子项"在界面上看不出父子关系。
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = (item.depth * 14).dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                // 标记列定宽、标记一律靠右：正文起始 x 有序/无序一致（都是 28dp），
                                // 而圆点紧贴自己的正文。真机量过：圆点靠左时空白有 72px（≈26dp），
                                // 清单看着像两栏。
                                Box(
                                    modifier = Modifier.width(20.dp),
                                    contentAlignment = Alignment.TopEnd
                                ) {
                                    val checked = item.checked
                                    when {
                                        // 任务列表画成真方框：`- [ ]` 原来连方括号一起当正文显示
                                        checked != null -> Box(
                                            modifier = Modifier
                                                .padding(top = 6.dp)
                                                .size(14.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(if (checked) scheme.primary else Color.Transparent)
                                                .border(1.dp, scheme.primary.copy(alpha = 0.9f), RoundedCornerShape(4.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (checked) {
                                                androidx.compose.material3.Text(
                                                    text = "✓",
                                                    modifier = Modifier.padding(bottom = 1.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = scheme.onPrimary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }

                                        block.ordered -> MarkdownInlineText(
                                            text = "${item.number}.",
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                color = scheme.primary,
                                                fontWeight = FontWeight.Bold,
                                                lineHeight = 23.sp
                                            ),
                                            colors = inlineColors,
                                            onLinkClick = { uriHandler.openUri(it) }
                                        )

                                        else -> Box(
                                            // 圆点改成画出来的：bodyLarge 的「•」偏小且基线靠下，
                                            // 和 23sp 行高的中文正文对不齐。
                                            modifier = Modifier
                                                .padding(top = 9.dp)
                                                .size(5.dp)
                                                .background(scheme.primary.copy(alpha = 0.85f), CircleShape)
                                        )
                                    }
                                }
                                MarkdownInlineText(
                                    text = item.text,
                                    // 勾了的项要一眼看出"这条完了"：只画个勾、正文还跟未办的长得一样，
                                    // 四条清单扫下来分不出状态。弱化颜色 + 删除线（与常见 md 渲染一致）。
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        color = if (item.checked == true) scheme.onSurfaceVariant else scheme.onSurface,
                                        textDecoration = if (item.checked == true) TextDecoration.LineThrough else null,
                                        lineHeight = 23.sp
                                    ),
                                    colors = inlineColors,
                                    onLinkClick = { uriHandler.openUri(it) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                is MessageMarkdownBlock.Code -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = scheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (block.language.isNotBlank()) {
                                // ``` 后面的语言标识以前解析出来就丢了；打在小条头上，
                                // 一眼能分清这是代码段还是普通缩进文本。横向滚动只给代码本体，
                                // 否则长行会把标签一起滚走。
                                androidx.compose.material3.Text(
                                    text = block.language.replaceFirstChar { it.uppercaseChar() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 14.dp, top = 9.dp, bottom = 8.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    letterSpacing = 1.sp
                                )
                                Spacer(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(scheme.outlineVariant.copy(alpha = 0.6f))
                                )
                            }
                            androidx.compose.material3.Text(
                                text = block.text,
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(14.dp),
                                color = scheme.onSurface,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }

                is MessageMarkdownBlock.Image -> {
                    MarkdownBlockImage(url = block.url, alt = block.alt)
                }

                is MessageMarkdownBlock.Table -> {
                    MarkdownTable(
                        table = block,
                        onLinkClick = { uriHandler.openUri(it) }
                    )
                }

                MessageMarkdownBlock.Divider -> {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, scheme.outlineVariant, Color.Transparent)
                                )
                            )
                    )
                }
            }
        }
    }
}

/**
 * 列数 ≤4 时按可用宽度等分：三列定死 140dp 就是 420dp，比弹窗正文还宽，
 * 最后一列会被横向滚动推出可视区（真机截图里表现为"这一列是空的"）。
 * 列数 >4 才定死列宽 + 横向滚动，并在表格外面补一行滑动提示（等分下去中文单元格会被挤成一列一个字）。
 */
@Composable
private fun MarkdownTable(
    table: MessageMarkdownBlock.Table,
    onLinkClick: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val columnCount = table.header.size.coerceAtLeast(1)
    // 列数不多时按可用宽度等分。旧版每列给死宽（三列就是 420dp），比弹窗正文还宽，
    // 最后一列被 horizontalScroll 推出可视区 —— 右对齐时整列文字直接看不见，看着像"这列是空的"。
    // 只有列多（>4）等分会挤到读不了时，才保留固定列宽 + 横向滚动。
    val fitColumnsByWeight = columnCount <= 4
    val cellWidth = when {
        columnCount <= 2 -> 168.dp
        columnCount == 3 -> 140.dp
        else -> 118.dp
    }
    val tableWidth = cellWidth * columnCount
    val tableWidthModifier = if (fitColumnsByWeight) Modifier.fillMaxWidth() else Modifier.width(tableWidth)
    val inlineColors = MarkdownInlineColors(
        link = scheme.primary,
        code = scheme.onSurface,
        codeBackground = scheme.surfaceContainerHighest
    )
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
        color = scheme.onSurface,
        fontSize = 13.sp,
        lineHeight = 19.sp
    )

    // 宽表（>4 列）走固定列宽 + 横向滚动，屏幕上表格会"在中间断掉"，
    // 没有任何线索告诉读者右边还有列 —— 给一行提示（放在 Surface 外面，才不会跟着内容一起滚走）。
    if (!fitColumnsByWeight) {
        Text(
            text = "表格较宽（共 $columnCount 列），可左右滑动查看",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp)
        )
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        // clip 一下：斑马条是矩形填充，不裁就会顶出圆角，在深色主题下尤其明显。
        Column(
            modifier = Modifier
                .then(if (fitColumnsByWeight) Modifier else Modifier.horizontalScroll(rememberScrollState()))
                .clip(RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = tableWidthModifier
                    .background(scheme.surfaceContainerHighest)
            ) {
                table.header.forEachIndexed { column, cell ->
                    MarkdownTableCell(
                        text = cell,
                        style = bodyStyle.copy(
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                            textAlign = table.alignments.getOrElse(column) { TextAlign.Start }
                        ),
                        colors = inlineColors,
                        onLinkClick = onLinkClick,
                        // 表头的列线比正文重：表头底色和第一行只差一档灰，光靠底色分不开。
                        dividerAlpha = if (column < columnCount - 1) 0.9f else 0f,
                        modifier = if (fitColumnsByWeight) Modifier.weight(1f) else Modifier.width(cellWidth)
                    )
                }
            }
            table.rows.forEachIndexed { rowIndex, row ->
                Spacer(
                    modifier = tableWidthModifier
                        .height(1.dp)
                        .background(scheme.outlineVariant)
                )
                Row(
                    modifier = tableWidthModifier
                        .background(
                            // 真机像素量过：0.35 的 alpha 打出来斑马只差 5/255 亮度，肉眼等于没条纹，
                            // 三列表格逐行找对齐时眼睛会串行。0.8 约 11/255 —— 能引导视线，
                            // 又明显轻于表头（表头约 23/255），不会把表头/正文两层糊成一片。
                            if (rowIndex % 2 == 1) scheme.surfaceContainerHigh.copy(alpha = 0.8f)
                            else Color.Transparent
                        )
                ) {
                    row.forEachIndexed { column, cell ->
                        MarkdownTableCell(
                            text = cell,
                            style = bodyStyle.copy(
                                textAlign = table.alignments.getOrElse(column) { TextAlign.Start }
                            ),
                            colors = inlineColors,
                            onLinkClick = onLinkClick,
                            dividerAlpha = if (column < columnCount - 1) 0.45f else 0f,
                            modifier = if (fitColumnsByWeight) Modifier.weight(1f) else Modifier.width(cellWidth)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 消息里的配图：定高上限 + 圆角描边，alt 当图注。
 * 加载失败/还在加载时留下描边框和图注，不是一片空白 —— 官方消息带图时，
 * 原来只会画一行「[图片：xxx]」，看着像内容坏了。
 */
@Composable
private fun MarkdownBlockImage(url: String, alt: String) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    // 圆角框只在"还没图"的时候画：加载中和加载失败都得留一块看得见的地方，
    // 否则消息里就是一行字中间凭空少了一截。图到了就别再画框 ——
    // 小图配满宽框会成一条空 pill，看着比没框更怪。
    val placeholder: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(shape)
                .background(scheme.surfaceContainerHigh, shape)
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.7f), shape),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.Text(
                // 占位里不重复 alt：图注本来就在框下面再来一行，两处一样文字看着像坏了
                text = "图片",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant
            )
        }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = alt.ifBlank { "消息配图" },
            contentScale = ContentScale.Inside,   // 只缩不放：Fit 会把小图标拉满整框，糊得没法看
            alignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp),
            loading = { placeholder() },
            error = { placeholder() }
        )
        if (alt.isNotBlank()) {
            androidx.compose.material3.Text(
                text = alt,
                modifier = Modifier.padding(start = 2.dp, top = 6.dp),
                style = MaterialTheme.typography.labelMedium,
                // 图注是小字，onSurfaceVariant 在浅色主题下真机量到只有 3.12:1（AA 要 4.5）。
                // 用正文色压暗一点再降透明度，既够读又不跟正文抢。
                color = scheme.onSurface.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun MarkdownTableCell(
    text: String,
    style: TextStyle,
    colors: MarkdownInlineColors,
    onLinkClick: (String) -> Unit,
    dividerAlpha: Float,
    modifier: Modifier = Modifier
) {
    MarkdownInlineText(
        text = text,
        style = style,
        colors = colors,
        onLinkClick = onLinkClick,
        modifier = modifier
            // 只有横线没有竖线时，数值列会横向串行（尤其是三列以上的权益表）。
            // drawBehind 排在 padding 之前，线才落在整格右边界而不是文字右边界。
            .then(
                if (dividerAlpha > 0f) {
                    val ruleColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = dividerAlpha)
                    Modifier.drawBehind {
                        drawLine(
                            color = ruleColor,
                            start = Offset(size.width, 0f),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1f
                        )
                    }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
    )
}

@Composable
private fun MarkdownInlineText(
    text: String,
    style: TextStyle,
    colors: MarkdownInlineColors,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val annotated = remember(text, colors) {
        buildAnnotatedString {
            appendInlineMarkdown(text, colors)
        }
    }
    ClickableText(
        text = annotated,
        modifier = modifier,
        style = style,
        onClick = { offset ->
            annotated
                .getStringAnnotations(MESSAGE_MARKDOWN_LINK_TAG, offset, offset)
                .firstOrNull()
                ?.item
                ?.let { url ->
                    runCatching { onLinkClick(url) }
                }
        }
    )
}

private data class MarkdownTableHead(
    val header: List<String>,
    val alignments: List<TextAlign>
)

private val tableCellDelimiter = Regex("""^:?-+:?$""")

/**
 * 识别 GFM 表格头：表头行 + 分隔行（| --- | :-: |）。
 * 分隔行必须整行都是 -/: 单元格，所以正文里的「标题\n---」（setext 标题）和纯 --- 分割线不会被误判。
 */
private fun markdownTableHeadAt(lines: List<String>, index: Int): MarkdownTableHead? {
    if (index + 1 >= lines.size) return null
    val headerLine = lines[index]
    val delimiterLine = lines[index + 1]
    if (!headerLine.contains('|') || !delimiterLine.contains('|')) return null

    val headerCells = splitMarkdownTableRow(headerLine)
    val delimiterCells = splitMarkdownTableRow(delimiterLine)
    if (headerCells.isEmpty() || headerCells.size != delimiterCells.size) return null
    if (!delimiterCells.all { tableCellDelimiter.matches(it) }) return null

    return MarkdownTableHead(
        header = headerCells,
        alignments = delimiterCells.map { cell ->
            val leftAligned = cell.startsWith(":")
            val rightAligned = cell.endsWith(":")
            when {
                leftAligned && rightAligned -> TextAlign.Center
                rightAligned -> TextAlign.End
                else -> TextAlign.Start
            }
        }
    )
}

private fun splitMarkdownTableRow(line: String): List<String> {
    var value = line.trim()
    if (value.startsWith("|")) value = value.substring(1)
    if (value.endsWith("|")) value = value.dropLast(1)

    val cells = mutableListOf<String>()
    val current = StringBuilder()
    var index = 0
    while (index < value.length) {
        val char = value[index]
        if (char == '\\' && index + 1 < value.length && value[index + 1] == '|') {
            current.append('|')
            index += 2
            continue
        }
        if (char == '|') {
            cells += current.toString().trim()
            current.setLength(0)
        } else {
            current.append(char)
        }
        index++
    }
    cells += current.toString().trim()
    return cells
}

private fun normalizeMarkdownRowCells(cells: List<String>, columnCount: Int): List<String> =
    (0 until columnCount).map { cells.getOrElse(it) { "" } }

private fun parseMessageMarkdown(content: String, contentType: String): List<MessageMarkdownBlock> {
    val normalized = content
        .replace(Regex("(?i)<br\\s*/?>"), "\n")
        .replace("\r\n", "\n")
        .replace('\r', '\n')
    if (normalized.isBlank()) return emptyList()
    if (!isMarkdownContent(normalized, contentType)) {
        return listOf(MessageMarkdownBlock.Paragraph(normalized))
    }

    val lines = normalized.split('\n')
    val blocks = mutableListOf<MessageMarkdownBlock>()
    val paragraphLines = mutableListOf<String>()
    var pendingBlank = false

    fun flushParagraph() {
        val text = paragraphLines.joinToString("\n").trim()
        if (text.isNotBlank()) blocks += MessageMarkdownBlock.Paragraph(text)
        paragraphLines.clear()
    }

    // 逐行 `>` 会各生成一块引用，连续三行就是三个独立色块；合并成一块才是一个 callout。
    // 空行隔开的是两条独立引用（CommonMark 语义），不合并。
    fun pushQuote(text: String) {
        val last = blocks.lastOrNull()
        if (last is MessageMarkdownBlock.Quote && !pendingBlank) {
            blocks[blocks.lastIndex] = last.copy(text = last.text + "\n" + text)
        } else {
            blocks += MessageMarkdownBlock.Quote(text)
        }
        pendingBlank = false
    }

    fun pushListItem(ordered: Boolean, number: Int, text: String, depth: Int) {
        val last = blocks.lastOrNull()
        val task = taskListPattern.matchEntire(text)
        val item = MarkdownListItem(
            number = number,
            text = if (task == null) text else task.groupValues[2].trim(),
            depth = depth,
            checked = if (task == null) null else task.groupValues[1].lowercase() == "x"
        )
        if (last is MessageMarkdownBlock.ListRun && last.ordered == ordered) {
            blocks[blocks.lastIndex] = last.copy(items = last.items + item)
        } else {
            blocks += MessageMarkdownBlock.ListRun(ordered, listOf(item))
        }
        pendingBlank = false
    }

    var index = 0
    while (index < lines.size) {
        val line = lines[index]
        val trimmed = line.trim()

        if (trimmed.isBlank()) {
            flushParagraph()
            pendingBlank = true
            index++
            continue
        }

        if (trimmed.startsWith("```")) {
            flushParagraph()
            // ``` 后面那一串是语言标识，只取第一个词（```kotlin title=x → kotlin）
            val fenceLanguage = trimmed.removePrefix("```")
                .trim()
                .split(' ', '\t')
                .firstOrNull()
                .orEmpty()
                .trim('.', ',', ':')
            index++
            val codeLines = mutableListOf<String>()
            while (index < lines.size && !lines[index].trim().startsWith("```")) {
                codeLines += lines[index]
                index++
            }
            if (index < lines.size) index++
            blocks += MessageMarkdownBlock.Code(codeLines.joinToString("\n"), fenceLanguage)
            continue
        }

        val headingMatch = headingPattern.matchEntire(line)
        if (headingMatch != null) {
            flushParagraph()
            blocks += MessageMarkdownBlock.Heading(
                level = headingMatch.groupValues[1].length.coerceIn(1, 6),
                text = headingMatch.groupValues[2].trim()
            )
            index++
            continue
        }

        val standaloneImage = standaloneImageAt(lines[index])
        if (standaloneImage != null) {
            flushParagraph()
            blocks += MessageMarkdownBlock.Image(standaloneImage.first, standaloneImage.second)
            index++
            continue
        }

        val tableHead = markdownTableHeadAt(lines, index)
        if (tableHead != null) {
            flushParagraph()
            val columnCount = tableHead.header.size
            val rows = mutableListOf<List<String>>()
            index += 2
            while (index < lines.size) {
                val rowLine = lines[index]
                if (rowLine.isBlank() || !rowLine.contains('|')) break
                rows += normalizeMarkdownRowCells(splitMarkdownTableRow(rowLine), columnCount)
                index++
            }
            blocks += MessageMarkdownBlock.Table(
                header = tableHead.header,
                rows = rows,
                alignments = tableHead.alignments
            )
            continue
        }

        if (dividerPattern.matches(line)) {
            flushParagraph()
            blocks += MessageMarkdownBlock.Divider
            index++
            continue
        }

        val quoteMatch = quotePattern.matchEntire(line)
        if (quoteMatch != null) {
            flushParagraph()
            pushQuote(quoteMatch.groupValues[1].trim())
            index++
            continue
        }

        val unorderedListMatch = unorderedListPattern.matchEntire(line)
        if (unorderedListMatch != null) {
            flushParagraph()
            pushListItem(
                ordered = false,
                number = 0,
                text = unorderedListMatch.groupValues[2].trim(),
                depth = markdownListDepth(unorderedListMatch.groupValues[1])
            )
            index++
            continue
        }

        val orderedListMatch = orderedListPattern.matchEntire(line)
        if (orderedListMatch != null) {
            flushParagraph()
            pushListItem(
                ordered = true,
                number = orderedListMatch.groupValues[2].toIntOrNull() ?: 1,
                text = orderedListMatch.groupValues[3].trim(),
                depth = markdownListDepth(orderedListMatch.groupValues[1])
            )
            index++
            continue
        }

        paragraphLines += line.trimEnd()
        index++
    }
    flushParagraph()
    return blocks
}

private fun isMarkdownContent(content: String, contentType: String): Boolean {
    return when (contentType.trim().lowercase()) {
        "markdown", "md", "text/markdown", "text/x-markdown" -> true
        // 只含表格的正文里没有任何 markdownSignal（没有 #、* 、> ），要单独认一次表头。
        else -> markdownSignal.containsMatchIn(content) || containsMarkdownTable(content)
    }
}

private fun containsMarkdownTable(content: String): Boolean {
    val lines = content.split('\n')
    return lines.indices.any { markdownTableHeadAt(lines, it) != null }
}

private fun androidx.compose.ui.text.AnnotatedString.Builder.appendInlineMarkdown(
    value: String,
    colors: MarkdownInlineColors,
    depth: Int = 0
) {
    if (depth > 4) {
        append(value)
        return
    }

    var index = 0
    while (index < value.length) {
        if (value[index] == '\\' && index + 1 < value.length && value[index + 1] in "\\`*_{}[]()#+-.!>") {
            append(value[index + 1])
            index += 2
            continue
        }

        if (value.startsWith("![", index)) {
            val image = findMarkdownLink(value, index + 1)
            if (image != null) {
                withStyle(SpanStyle(color = colors.link)) {
                    // 空图注的行内图片别画成「[图片：]」——冒号后面什么都没有
                    append("[图片")
                    if (image.label.isNotBlank()) {
                        append("：")
                        appendInlineMarkdown(image.label, colors, depth + 1)
                    }
                    append("]")
                }
                index = image.endExclusive
                continue
            }
        }

        if (value[index] == '[') {
            val link = findMarkdownLink(value, index)
            if (link != null) {
                pushStringAnnotation(MESSAGE_MARKDOWN_LINK_TAG, link.url)
                withStyle(
                    SpanStyle(
                        color = colors.link,
                        textDecoration = TextDecoration.Underline
                    )
                ) {
                    appendInlineMarkdown(link.label, colors, depth + 1)
                }
                pop()
                index = link.endExclusive
                continue
            }
        }

        if (value[index] == '`') {
            val end = value.indexOf('`', index + 1)
            if (end > index + 1) {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        // 行内码比正文小一号并留一点底色高度，中文行里才不会把整行顶开
                        fontSize = 13.sp,
                        color = colors.code,
                        background = colors.codeBackground
                    )
                ) {
                    append(value.substring(index + 1, end).replace('\n', ' '))
                }
                index = end + 1
                continue
            }
        }

        var formatted = false
        // ***加粗又斜*** 必须排在两字符定界符之前：否则先吃掉 "**"，
        // 剩下的 "*…" 会把首尾各一个星号当正文吐出来，用户看到 *重点* 这种残留标记。
        for (triple in listOf("***", "___")) {
            if (!value.startsWith(triple, index)) continue
            val end = value.indexOf(triple, index + triple.length)
            if (end <= index + triple.length) continue
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                appendInlineMarkdown(value.substring(index + triple.length, end), colors, depth + 1)
            }
            index = end + triple.length
            formatted = true
            break
        }
        if (formatted) continue
        for (delimiter in listOf("**", "__", "~~")) {
            if (!value.startsWith(delimiter, index)) continue
            val end = value.indexOf(delimiter, index + delimiter.length)
            if (end <= index + delimiter.length) continue
            val spanStyle = when (delimiter) {
                "~~" -> SpanStyle(textDecoration = TextDecoration.LineThrough)
                else -> SpanStyle(fontWeight = FontWeight.Bold)
            }
            withStyle(spanStyle) {
                appendInlineMarkdown(
                    value.substring(index + delimiter.length, end),
                    colors,
                    depth + 1
                )
            }
            index = end + delimiter.length
            formatted = true
            break
        }
        if (formatted) continue

        if (value[index] == '*' || value[index] == '_') {
            val delimiter = value[index]
            val canOpen = index + 1 < value.length && !value[index + 1].isWhitespace() &&
                (delimiter != '_' || index == 0 || !isWordCharacter(value[index - 1]))
            if (canOpen) {
                val end = value.indexOf(delimiter, index + 1)
                val canClose = end > index + 1 && !value[end - 1].isWhitespace() &&
                    (delimiter != '_' || end + 1 >= value.length || !isWordCharacter(value[end + 1]))
                if (canClose) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        appendInlineMarkdown(value.substring(index + 1, end), colors, depth + 1)
                    }
                    index = end + 1
                    continue
                }
            }
        }

        if (value.startsWith("http://", index) || value.startsWith("https://", index)) {
            val end = findAutoLinkEnd(value, index)
            if (end > index) {
                val url = value.substring(index, end)
                pushStringAnnotation(MESSAGE_MARKDOWN_LINK_TAG, url)
                withStyle(
                    SpanStyle(
                        color = colors.link,
                        textDecoration = TextDecoration.Underline
                    )
                ) {
                    append(url)
                }
                pop()
                index = end
                continue
            }
        }

        append(value[index])
        index++
    }
}

private fun findMarkdownLink(value: String, start: Int): MarkdownLink? {
    val labelEnd = value.indexOf(']', start + 1)
    if (labelEnd <= start || value.getOrNull(labelEnd + 1) != '(') return null
    val destinationEnd = value.indexOf(')', labelEnd + 2)
    if (destinationEnd <= labelEnd + 2) return null
    val destination = value
        .substring(labelEnd + 2, destinationEnd)
        .trim()
        .removeSurrounding("<", ">")
        .substringBefore(' ')
        .trim()
    if (destination.isBlank()) return null
    return MarkdownLink(
        label = value.substring(start + 1, labelEnd),
        url = destination,
        endExclusive = destinationEnd + 1
    )
}

private fun findAutoLinkEnd(value: String, start: Int): Int {
    var end = start
    while (end < value.length && !value[end].isWhitespace() && value[end] !in "[](){}<>") end++
    while (end > start && value[end - 1] in ".,，。；;!?！？") end--
    return end
}

private fun isWordCharacter(value: Char): Boolean = value.isLetterOrDigit()

/**
 * 列表卡片的一行式预览：只**去掉** markdown 标记，不做渲染。
 * 详情页才走 [MessageMarkdownContent]；列表里塞渲染器不值（一行卡片要排几十条），
 * 但把 `#`、`>`、`**` 原样画出来就是"后台写了 md，列表看着像坏了"。
 * 表格行与代码块整块丢掉——它们在预览里没有意义。
 */
fun markdownPreviewText(raw: String, maxLength: Int = 150): String {
    val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
    val withoutCodeFence = FENCED_CODE_BLOCK.replace(normalized, " ")
    val pieces = ArrayList<String>()
    var length = 0
    for (line in withoutCodeFence.lineSequence()) {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) continue
        if (trimmed.startsWith("|")) continue
        if (TABLE_SEPARATOR.matches(trimmed)) continue
        var text = BLOCK_MARKER.replace(trimmed, "")
        text = BOLD_OR_ITALIC.replace(text, "$1")
        text = INLINE_CODE.replace(text, "$1")
        text = LINK_OR_IMAGE.replace(text) { part ->
            val label = part.groupValues[1]
            // 列表预览里没有图可看：`![](url)` 被剥成空串后整行会凭空消失，
            // 留一个「图片」至少说明这条消息带了张图。
            if (label.isEmpty() && part.value.startsWith("!")) "图片" else label
        }
        text = text.trim()
        if (text.isEmpty()) continue
        pieces.add(text)
        length += text.length
        if (length >= maxLength) break
    }
    val joined = pieces.joinToString(" ")
    return if (joined.length > maxLength) joined.take(maxLength).trimEnd() + "…" else joined
}

private val FENCED_CODE_BLOCK = Regex("```[\\s\\S]*?(?:```|$)")
private val TABLE_SEPARATOR = Regex("^[|\\s:-]+$")
// 列表符号后面还能再跟一个任务清单框（`- [x] 项` 是一整行），所以两段一起吃掉。
private val BLOCK_MARKER = Regex("^(?:#{1,6}|>|[-+*]|\\d+\\.)\\s+(?:\\[[ xX]\\]\\s+)?|^\\[[ xX]\\]\\s+")
// 只脱**成对的双标记**。单反斜体在这里不值得脱：
// `1*2*3`、`app_control`、`A*B*C` 都会被"任意单星号/下划线"的规则啃成乱码，
// 而预览里少一层斜体只是少一点样式，多啃掉的却是正文本身。
private val BOLD_OR_ITALIC = Regex("(?:\\*\\*|__)(.+?)(?:\\*\\*|__)")
private val INLINE_CODE = Regex("`([^`]*)`")
private val LINK_OR_IMAGE = Regex("!?\\[([^\\]]*)]\\([^)]*\\)")
