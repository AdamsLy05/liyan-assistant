/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myai.afterimage.system.SensoryEvent
import com.myai.afterimage.system.SensoryOrchestrator
import com.myai.afterimage.ui.components.a11yTarget
import com.myai.afterimage.ui.theme.Borders
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius

internal sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class Bullet(val items: List<String>) : MarkdownBlock
    data class Ordered(val items: List<String>) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class Code(val language: String, val body: String) : MarkdownBlock
    data class Table(val rows: List<List<String>>) : MarkdownBlock
}

/**
 * Focused Markdown renderer for assistant output. It handles the constructs that
 * materially affect reading: headings, paragraphs, lists, quotes, fenced code,
 * horizontal rules and simple pipe tables. Unknown syntax remains readable text.
 */
@Composable
fun MarkdownText(
    text: String,
    color: Color? = null,
    fontSize: TextUnit = 15.sp,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiyanColors.current
    val blocks = remember(text) { parseMarkdown(text) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> LiyanType.display
                        2 -> LiyanType.headline
                        else -> LiyanType.title
                    }
                    Text(
                        inline(block.text, colors.surfaceRaised),
                        color = color ?: colors.textPrimary,
                        style = style,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                is MarkdownBlock.Paragraph -> Text(
                    inline(block.text, colors.surfaceRaised),
                    color = color ?: colors.textPrimary,
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.48f
                )
                is MarkdownBlock.Bullet -> Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    block.items.forEach { item ->
                        Row {
                            Text("•", color = colors.brand, fontSize = fontSize)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                inline(item, colors.surfaceRaised),
                                color = color ?: colors.textPrimary,
                                fontSize = fontSize,
                                lineHeight = fontSize * 1.45f
                            )
                        }
                    }
                }
                is MarkdownBlock.Ordered -> Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    block.items.forEachIndexed { index, item ->
                        Row {
                            Text("${index + 1}.", color = colors.brand, fontSize = fontSize, modifier = Modifier.width(24.dp))
                            Text(
                                inline(item, colors.surfaceRaised),
                                color = color ?: colors.textPrimary,
                                fontSize = fontSize,
                                lineHeight = fontSize * 1.45f
                            )
                        }
                    }
                }
                is MarkdownBlock.Quote -> Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.sm))
                        .background(colors.brand.copy(alpha = 0.055f))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Box(Modifier.width(2.dp).height(44.dp).background(colors.brand))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        inline(block.text, colors.surfaceRaised),
                        color = colors.textSecondary,
                        fontSize = fontSize,
                        lineHeight = fontSize * 1.42f
                    )
                }
                is MarkdownBlock.Code -> CodeBlock(block.language, block.body)
                is MarkdownBlock.Table -> MarkdownTable(block.rows, fontSize)
            }
        }
    }
}

@Composable
private fun CodeBlock(language: String, body: String) {
    val colors = LocalLiyanColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val label = language.ifBlank { "code" }
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(colors.bg.copy(alpha = 0.86f))
            .border(Borders.hairline, colors.brand.copy(alpha = 0.18f), RoundedCornerShape(Radius.md))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label.lowercase(), style = LiyanType.caption, color = colors.textTertiary, modifier = Modifier.weight(1f))
            Box(
                Modifier.a11yTarget().size(34.dp).clip(CircleShape)
                    .clickable(role = Role.Button) {
                        clipboard.setText(AnnotatedString(body))
                        SensoryOrchestrator.emit(context, SensoryEvent.CONFIRM)
                    }
                    .semantics { contentDescription = "复制代码" },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.ContentCopy, null, tint = colors.textTertiary, modifier = Modifier.size(15.dp))
            }
        }
        Box(
            Modifier.fillMaxWidth()
                .background(colors.surfaceSunken.copy(alpha = 0.62f))
                .padding(12.dp)
        ) {
            Text(
                body.trimEnd(),
                color = colors.textSecondary,
                fontSize = LiyanType.label.fontSize,
                fontFamily = FontFamily.Monospace,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun MarkdownTable(rows: List<List<String>>, fontSize: TextUnit) {
    val colors = LocalLiyanColors.current
    if (rows.isEmpty()) return
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(Radius.sm))
            .border(Borders.hairline, colors.outlineSubtle, RoundedCornerShape(Radius.sm))
    ) {
        rows.forEachIndexed { rowIndex, row ->
            Row(Modifier.fillMaxWidth().background(if (rowIndex == 0) colors.brand.copy(alpha = 0.075f) else Color.Transparent)) {
                row.forEachIndexed { cellIndex, cell ->
                    Text(
                        inline(cell, colors.surfaceRaised),
                        color = if (rowIndex == 0) colors.textPrimary else colors.textSecondary,
                        fontSize = if (rowIndex == 0) LiyanType.label.fontSize else fontSize,
                        fontWeight = if (rowIndex == 0) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 7.dp)
                    )
                    if (cellIndex < row.lastIndex) {
                        Box(Modifier.width(0.5.dp).height(32.dp).background(colors.hairline))
                    }
                }
            }
            if (rowIndex < rows.lastIndex) {
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.hairline))
            }
        }
    }
}

internal fun parseMarkdown(source: String): List<MarkdownBlock> {
    if (source.isBlank()) return emptyList()
    val result = mutableListOf<MarkdownBlock>()
    val lines = source.replace("\r\n", "\n").lines()
    var i = 0
    val paragraph = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            result += MarkdownBlock.Paragraph(paragraph.joinToString("\n").trim())
            paragraph.clear()
        }
    }

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            flushParagraph()
            val language = trimmed.removePrefix("```").trim()
            val body = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                body += lines[i]
                i++
            }
            if (i < lines.size) i++
            result += MarkdownBlock.Code(language, body.joinToString("\n"))
            continue
        }
        if (trimmed.isEmpty()) {
            flushParagraph()
            i++
            continue
        }
        if (trimmed.matches(Regex("^#{1,6}\\s+.*"))) {
            flushParagraph()
            val hashes = trimmed.takeWhile { it == '#' }.length
            result += MarkdownBlock.Heading(hashes.coerceAtMost(3), trimmed.drop(hashes).trim())
            i++
            continue
        }
        if (trimmed.matches(Regex("^([-*_])\\1{2,}$"))) {
            flushParagraph()
            i++
            continue
        }
        if (trimmed.startsWith(">")) {
            flushParagraph()
            val quote = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                quote += lines[i].trim().removePrefix(">").trimStart()
                i++
            }
            result += MarkdownBlock.Quote(quote.joinToString("\n"))
            continue
        }
        if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
            flushParagraph()
            val items = mutableListOf<String>()
            while (i < lines.size) {
                val item = lines[i].trim()
                if (!(item.startsWith("- ") || item.startsWith("* "))) break
                items += item.drop(2)
                i++
            }
            result += MarkdownBlock.Bullet(items)
            continue
        }
        if (trimmed.matches(Regex("^\\d+[.)]\\s+.*"))) {
            flushParagraph()
            val items = mutableListOf<String>()
            while (i < lines.size) {
                val item = lines[i].trim()
                val match = Regex("^\\d+[.)]\\s+(.*)$").matchEntire(item) ?: break
                items += match.groupValues[1]
                i++
            }
            result += MarkdownBlock.Ordered(items)
            continue
        }
        if (trimmed.contains("|") && i + 1 < lines.size && lines[i + 1].contains("---")) {
            flushParagraph()
            val rows = mutableListOf<List<String>>()
            fun cells(raw: String): List<String> = raw.trim().trim('|').split('|').map(String::trim)
            rows += cells(line)
            i += 2
            while (i < lines.size && lines[i].contains("|")) {
                rows += cells(lines[i])
                i++
            }
            result += MarkdownBlock.Table(rows)
            continue
        }
        paragraph += line
        i++
    }
    flushParagraph()
    return result
}

private fun inline(src: String, codeBg: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    val buffer = StringBuilder()
    fun flush() {
        if (buffer.isNotEmpty()) {
            append(buffer.toString())
            buffer.clear()
        }
    }
    while (i < src.length) {
        if (src.startsWith("**", i)) {
            val end = src.indexOf("**", i + 2)
            if (end > i + 2) {
                flush()
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                    append(src.substring(i + 2, end))
                }
                i = end + 2
                continue
            }
        }
        if (src[i] == '`') {
            val end = src.indexOf('`', i + 1)
            if (end > i + 1) {
                flush()
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) {
                    append(src.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }
        buffer.append(src[i])
        i++
    }
    flush()
}
