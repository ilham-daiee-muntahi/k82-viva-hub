package com.k82.vivahub.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.k82.vivahub.model.HighlightColor
import com.k82.vivahub.model.HighlightSpan
import com.k82.vivahub.model.Subject
import kotlin.math.max
import kotlin.math.min

@Composable
fun highlightBackgroundColor(color: HighlightColor): Color {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f || isSystemInDarkTheme()
    return when (color) {
        HighlightColor.YELLOW -> if (isDark) Color(0x66FDD663) else Color(0x99FFE066)
        HighlightColor.GREEN -> if (isDark) Color(0x5E81C995) else Color(0x88A5E6BA)
        HighlightColor.PINK -> if (isDark) Color(0x5EF48FB1) else Color(0x88F9B4CD)
        HighlightColor.BLUE -> if (isDark) Color(0x5E8AB4F8) else Color(0x88A8CCF9)
    }
}

fun HighlightColor.swatchColor(): Color = when (this) {
    HighlightColor.YELLOW -> Color(0xFFFDD663)
    HighlightColor.GREEN -> Color(0xFF81C995)
    HighlightColor.PINK -> Color(0xFFF48FB1)
    HighlightColor.BLUE -> Color(0xFF8AB4F8)
}

fun buildBulletGroupRichText(items: List<RichText>): RichText {
    if (items.isEmpty()) return RichText("")
    val sb = StringBuilder()
    val allSpans = mutableListOf<InlineStyleSpan>()
    items.forEachIndexed { idx, rt ->
        if (idx > 0) sb.append('\n')
        val prefix = "•  "
        sb.append(prefix)
        val baseOffset = sb.length
        sb.append(rt.text)
        for (sp in rt.spans) {
            allSpans.add(InlineStyleSpan(baseOffset + sp.start, baseOffset + sp.end, sp.kind))
        }
    }
    return RichText(sb.toString(), allSpans)
}

@Composable
fun HighlightableText(
    itemId: String,
    subject: Subject,
    scope: String,
    richText: RichText,
    highlights: List<HighlightSpan>,
    highlighter: HighlighterController,
    style: TextStyle,
    modifier: Modifier = Modifier,
    isBulletGroup: Boolean = false,
    allowSelectionWhenIdle: Boolean = true,
    onActionFeedback: ((String) -> Unit)? = null
) {
    val text = richText.text
    val scopeSpans = remember(highlights, scope) {
        highlights.filter { it.scope == scope }
    }
    var dragPreviewRange by remember { mutableStateOf<IntRange?>(null) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val colorMap = mapOf(
        HighlightColor.YELLOW to highlightBackgroundColor(HighlightColor.YELLOW),
        HighlightColor.GREEN to highlightBackgroundColor(HighlightColor.GREEN),
        HighlightColor.PINK to highlightBackgroundColor(HighlightColor.PINK),
        HighlightColor.BLUE to highlightBackgroundColor(HighlightColor.BLUE)
    )
    val previewColor = highlightBackgroundColor(highlighter.color).copy(alpha = 0.55f)

    val annotated = remember(richText, scopeSpans, dragPreviewRange, colorMap, previewColor, isBulletGroup) {
        buildAnnotatedString {
            append(text)
            if (isBulletGroup && text.isNotEmpty()) {
                var lineStart = 0
                while (lineStart <= text.length) {
                    val nl = text.indexOf('\n', lineStart)
                    val lineEnd = if (nl < 0) text.length else nl
                    if (lineEnd >= lineStart) {
                        addStyle(
                            ParagraphStyle(
                                textIndent = TextIndent(firstLine = 0.sp, restLine = 14.sp),
                                lineHeight = style.lineHeight
                            ),
                            lineStart,
                            if (nl >= 0) nl + 1 else lineEnd
                        )
                    }
                    if (nl < 0) break
                    lineStart = nl + 1
                }
            }
            for (sp in richText.spans) {
                val s = sp.start.coerceIn(0, text.length)
                val e = sp.end.coerceIn(0, text.length)
                if (e > s) {
                    val spanStyle = when (sp.kind) {
                        InlineStyleKind.BOLD -> SpanStyle(fontWeight = FontWeight.SemiBold)
                        InlineStyleKind.SUP -> SpanStyle(fontSize = 0.72.em, baselineShift = BaselineShift.Superscript)
                        InlineStyleKind.SUB -> SpanStyle(fontSize = 0.72.em, baselineShift = BaselineShift.Subscript)
                    }
                    addStyle(spanStyle, s, e)
                }
            }
            for (hl in scopeSpans) {
                val s = hl.start.coerceIn(0, text.length)
                val e = hl.end.coerceIn(0, text.length)
                if (e > s) {
                    addStyle(SpanStyle(background = colorMap[hl.color] ?: previewColor), s, e)
                }
            }
            dragPreviewRange?.let { r ->
                val s = r.first.coerceIn(0, text.length)
                val e = r.last.coerceIn(0, text.length)
                if (e > s) {
                    addStyle(SpanStyle(background = previewColor), s, e)
                }
            }
        }
    }

    val gestureMod = when {
        !highlighter.active -> modifier
        highlighter.tool == HighlighterTool.PHRASE -> {
            modifier.pointerInput(itemId, scope, highlighter.tool, highlighter.color, highlighter.stylusOnly, text) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.type == PointerType.Stylus && !highlighter.stylusAutoDetected) {
                        highlighter.onStylusDetected()
                        onActionFeedback?.invoke("Stylus detected — finger touch scrolls normally")
                    }
                    if (highlighter.stylusOnly && down.type != PointerType.Stylus) {
                        return@awaitEachGesture
                    }
                    val layout = textLayoutResult ?: return@awaitEachGesture
                    val startRaw = layout.getOffsetForPosition(down.position).coerceIn(0, text.length)
                    down.consume()
                    var currentRaw = startRaw
                    dragPreviewRange = snapWordBounds(text, startRaw, startRaw)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        currentRaw = layout.getOffsetForPosition(change.position).coerceIn(0, text.length)
                        dragPreviewRange = snapWordBounds(text, startRaw, currentRaw)
                    }

                    val finalRange = dragPreviewRange
                    dragPreviewRange = null
                    if (finalRange != null && finalRange.last > finalRange.first) {
                        val snippet = text.substring(finalRange.first, finalRange.last)
                        highlighter.commitRange(
                            itemId = itemId,
                            subject = subject,
                            scope = scope,
                            start = finalRange.first,
                            end = finalRange.last,
                            snippet = snippet,
                            toggleIfExact = false
                        )
                    }
                }
            }
        }
        highlighter.tool == HighlighterTool.LINE -> {
            modifier.pointerInput(itemId, scope, highlighter.tool, highlighter.color, highlighter.stylusOnly, text) {
                detectTapGestures { pos ->
                    val layout = textLayoutResult ?: return@detectTapGestures
                    val offset = layout.getOffsetForPosition(pos).coerceIn(0, (text.length - 1).coerceAtLeast(0))
                    val range = findSentenceOrLineRange(text, offset)
                    if (range.last > range.first) {
                        val msg = highlighter.commitRange(
                            itemId = itemId,
                            subject = subject,
                            scope = scope,
                            start = range.first,
                            end = range.last,
                            snippet = text.substring(range.first, range.last),
                            toggleIfExact = true
                        )
                        if (msg.isNotEmpty()) onActionFeedback?.invoke(msg)
                    }
                }
            }
        }
        else -> {
            modifier.pointerInput(itemId, scope, highlighter.tool, text) {
                detectTapGestures { pos ->
                    val layout = textLayoutResult ?: return@detectTapGestures
                    val offset = layout.getOffsetForPosition(pos).coerceIn(0, (text.length - 1).coerceAtLeast(0))
                    if (highlighter.eraseAt(itemId, scope, offset)) {
                        onActionFeedback?.invoke("Highlight removed")
                    }
                }
            }
        }
    }

    val textComposable: @Composable () -> Unit = {
        BasicText(
            text = annotated,
            style = style,
            modifier = gestureMod,
            onTextLayout = { textLayoutResult = it }
        )
    }

    if (!highlighter.active && allowSelectionWhenIdle) {
        SelectionContainer {
            textComposable()
        }
    } else {
        textComposable()
    }
}

private fun snapWordBounds(text: String, rawA: Int, rawB: Int): IntRange {
    if (text.isEmpty()) return 0..0
    var s = min(rawA, rawB).coerceIn(0, text.length)
    var e = max(rawA, rawB).coerceIn(0, text.length)
    while (s > 0 && isWordChar(text[s - 1])) s--
    while (e < text.length && isWordChar(text[e])) e++
    if (e <= s && text.isNotEmpty()) {
        val anchor = s.coerceIn(0, text.length - 1)
        var ws = anchor
        var we = anchor + 1
        while (ws > 0 && isWordChar(text[ws - 1])) ws--
        while (we < text.length && isWordChar(text[we])) we++
        return ws..we
    }
    return s..e
}

private fun findSentenceOrLineRange(text: String, offset: Int): IntRange {
    if (text.isEmpty()) return 0..0
    var start = offset
    while (start > 0) {
        val ch = text[start - 1]
        if (ch == '\n' || ((ch == '.' || ch == '?' || ch == '!') && (start < text.length && text[start].isWhitespace()))) {
            break
        }
        start--
    }
    while (start < text.length && (text[start].isWhitespace() || text[start] == '•')) start++

    var end = offset
    while (end < text.length) {
        val ch = text[end]
        if (ch == '\n') break
        if ((ch == '.' || ch == '?' || ch == '!') && (end + 1 >= text.length || text[end + 1].isWhitespace())) {
            end++
            break
        }
        end++
    }
    while (end > start && text[end - 1].isWhitespace()) end--
    return if (end > start) start..end else 0..text.length
}

private fun isWordChar(c: Char): Boolean = c.isLetterOrDigit() || c == '-' || c == '’' || c == '\''
