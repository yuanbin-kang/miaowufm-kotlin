package com.miaowufm.player.ui.profile

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val MESSAGE_MARKDOWN_LINK_TAG = "message_markdown_link"

private sealed class MessageMarkdownBlock {
    data class Paragraph(val text: String) : MessageMarkdownBlock()
    data class Heading(val level: Int, val text: String) : MessageMarkdownBlock()
    data class Quote(val text: String) : MessageMarkdownBlock()
    data class ListItem(val ordered: Boolean, val number: Int, val text: String) : MessageMarkdownBlock()
    data class Code(val text: String) : MessageMarkdownBlock()
    object Divider : MessageMarkdownBlock()
}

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

private val markdownSignal = Regex(
    """(?m)^\s{0,3}(?:#{1,6}\s|[-+*]\s+|\d+[.)]\s+|>\s|```)|\*\*|__|~~|\[[^]]+\]\([^)]*\)"""
)
private val headingPattern = Regex("""^\s{0,3}(#{1,6})\s+(.+?)\s*#*\s*$""")
private val unorderedListPattern = Regex("""^\s*[-+*]\s+(.+)$""")
private val orderedListPattern = Regex("""^\s*(\d+)[.)]\s+(.+)$""")
private val quotePattern = Regex("""^\s{0,3}>\s?(.*)$""")
private val dividerPattern = Regex("""^\s{0,3}([-*_])(?:\s*\1){2,}\s*$""")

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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        blocks.forEach { block ->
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
                    MarkdownInlineText(
                        text = block.text,
                        style = when (block.level) {
                            1 -> MaterialTheme.typography.headlineSmall
                            2 -> MaterialTheme.typography.titleLarge
                            else -> MaterialTheme.typography.titleMedium
                        }.copy(
                            color = scheme.onSurface,
                            fontWeight = FontWeight.Bold
                        ),
                        colors = inlineColors,
                        onLinkClick = { uriHandler.openUri(it) }
                    )
                }

                is MessageMarkdownBlock.Quote -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .heightIn(min = 24.dp)
                                .background(scheme.primary, RoundedCornerShape(2.dp))
                        )
                        MarkdownInlineText(
                            text = block.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = scheme.onSurfaceVariant,
                                fontStyle = FontStyle.Italic,
                                lineHeight = 24.sp
                            ),
                            colors = inlineColors,
                            onLinkClick = { uriHandler.openUri(it) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MessageMarkdownBlock.ListItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        MarkdownInlineText(
                            text = if (block.ordered) "${block.number}." else "•",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = scheme.primary,
                                fontWeight = FontWeight.Bold
                            ),
                            colors = inlineColors,
                            onLinkClick = { uriHandler.openUri(it) },
                            modifier = Modifier.width(24.dp)
                        )
                        MarkdownInlineText(
                            text = block.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = scheme.onSurface,
                                lineHeight = 24.sp
                            ),
                            colors = inlineColors,
                            onLinkClick = { uriHandler.openUri(it) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MessageMarkdownBlock.Code -> {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        shape = RoundedCornerShape(12.dp),
                        color = scheme.surfaceContainerHighest,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        androidx.compose.material3.Text(
                            text = block.text,
                            modifier = Modifier.padding(12.dp),
                            color = scheme.onSurface,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            lineHeight = 20.sp
                        )
                    }
                }

                MessageMarkdownBlock.Divider -> {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(scheme.outlineVariant)
                    )
                }
            }
        }
    }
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

    fun flushParagraph() {
        val text = paragraphLines.joinToString("\n").trim()
        if (text.isNotBlank()) blocks += MessageMarkdownBlock.Paragraph(text)
        paragraphLines.clear()
    }

    var index = 0
    while (index < lines.size) {
        val line = lines[index]
        val trimmed = line.trim()

        if (trimmed.isBlank()) {
            flushParagraph()
            index++
            continue
        }

        if (trimmed.startsWith("```")) {
            flushParagraph()
            index++
            val codeLines = mutableListOf<String>()
            while (index < lines.size && !lines[index].trim().startsWith("```")) {
                codeLines += lines[index]
                index++
            }
            if (index < lines.size) index++
            blocks += MessageMarkdownBlock.Code(codeLines.joinToString("\n"))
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

        if (dividerPattern.matches(line)) {
            flushParagraph()
            blocks += MessageMarkdownBlock.Divider
            index++
            continue
        }

        val quoteMatch = quotePattern.matchEntire(line)
        if (quoteMatch != null) {
            flushParagraph()
            blocks += MessageMarkdownBlock.Quote(quoteMatch.groupValues[1].trim())
            index++
            continue
        }

        val unorderedListMatch = unorderedListPattern.matchEntire(line)
        if (unorderedListMatch != null) {
            flushParagraph()
            blocks += MessageMarkdownBlock.ListItem(
                ordered = false,
                number = 0,
                text = unorderedListMatch.groupValues[1].trim()
            )
            index++
            continue
        }

        val orderedListMatch = orderedListPattern.matchEntire(line)
        if (orderedListMatch != null) {
            flushParagraph()
            blocks += MessageMarkdownBlock.ListItem(
                ordered = true,
                number = orderedListMatch.groupValues[1].toIntOrNull() ?: 1,
                text = orderedListMatch.groupValues[2].trim()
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
        else -> markdownSignal.containsMatchIn(content)
    }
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
                withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = colors.link)) {
                    append("[图片：")
                    appendInlineMarkdown(image.label, colors, depth + 1)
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
