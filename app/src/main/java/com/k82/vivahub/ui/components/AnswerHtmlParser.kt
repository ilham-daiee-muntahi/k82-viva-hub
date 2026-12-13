package com.k82.vivahub.ui.components

import android.util.LruCache
import com.k82.vivahub.model.VivaQuestion

enum class InlineStyleKind {
    BOLD,
    SUP,
    SUB
}

data class InlineStyleSpan(
    val start: Int,
    val end: Int,
    val kind: InlineStyleKind
)

data class RichText(
    val text: String,
    val spans: List<InlineStyleSpan> = emptyList()
)

sealed interface AnswerBlock {
    data class Subheader(val scopeId: String, val text: String) : AnswerBlock
    data class Paragraph(val scopeId: String, val richText: RichText) : AnswerBlock
    data class BulletGroup(val scopeId: String, val items: List<RichText>) : AnswerBlock
    data class Equation(val scopeId: String, val richText: RichText) : AnswerBlock
    data class DiagramSpec(val scopeId: String, val richText: RichText) : AnswerBlock
    data class Table(
        val tableIndex: Int,
        val headers: List<RichText>,
        val rows: List<List<RichText>>
    ) : AnswerBlock
    data class SvgDiagram(
        val index: Int,
        val title: String,
        val svgMarkup: String,
        val caption: String
    ) : AnswerBlock
}

object AnswerHtmlParser {
    private val cache = LruCache<String, List<AnswerBlock>>(300)

    fun parse(question: VivaQuestion): List<AnswerBlock> {
        cache.get(question.id)?.let { return it }
        val blocks = if (question.answerHtml.isNotBlank()) {
            parseHtml(question.answerHtml)
        } else {
            parsePlainPoints(question.answerPoints)
        }
        cache.put(question.id, blocks)
        return blocks
    }

    fun clearCache() {
        cache.evictAll()
    }

    private fun parsePlainPoints(points: List<String>): List<AnswerBlock> {
        val items = mutableListOf<RichText>()
        for (raw in points) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            val colonIdx = trimmed.indexOf(':')
            val spans = if (colonIdx in 1..48) {
                listOf(InlineStyleSpan(0, colonIdx + 1, InlineStyleKind.BOLD))
            } else {
                emptyList()
            }
            items.add(RichText(trimmed, spans))
        }
        return if (items.isEmpty()) emptyList() else listOf(AnswerBlock.BulletGroup("ans_pts", items))
    }

    private val blockRegex = Regex(
        """<div\s+class=['"]ans-subhdr['"][^>]*>(.*?)</div>|""" +
            """<div\s+class=['"]ans-eq['"][^>]*>(.*?)</div>|""" +
            """<div\s+class=['"]diagram-spec['"][^>]*>(.*?)</div>|""" +
            """<table[^>]*>(.*?)</table>|""" +
            """<ul[^>]*>(.*?)</ul>|""" +
            """<p[^>]*>(.*?)</p>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    private val svgRegex = Regex("""<svg\b[^>]*>.*?</svg>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val svgTitleRegex = Regex("""<div\s+class=['"]ans-svg-title['"][^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val svgCapRegex = Regex("""<div\s+class=['"]ans-svg-cap['"][^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val liRegex = Regex("""<li[^>]*>(.*?)</li>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val trRegex = Regex("""<tr[^>]*>(.*?)</tr>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val cellRegex = Regex("""<(th|td)[^>]*>(.*?)</\1>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

    fun parseHtml(html: String): List<AnswerBlock> {
        val rawBlocks = mutableListOf<AnswerBlock>()
        var blockIdx = 0
        var tableIdx = 0
        var svgIdx = 0

        val segments = splitSvgWrappers(html)
        for (seg in segments) {
            if (seg.isSvgWrap) {
                val svgMarkup = svgRegex.find(seg.content)?.value ?: continue
                val title = svgTitleRegex.find(seg.content)?.groupValues?.get(1)?.let { parseInlineHtml(it).text } ?: ""
                val cap = svgCapRegex.find(seg.content)?.groupValues?.get(1)?.let { parseInlineHtml(it).text } ?: ""
                rawBlocks.add(AnswerBlock.SvgDiagram(svgIdx++, title, svgMarkup, cap))
                continue
            }

            val chunk = seg.content
            var lastEnd = 0
            for (m in blockRegex.findAll(chunk)) {
                val gap = chunk.substring(lastEnd, m.range.first)
                val gapPlain = stripTagsAndDecode(gap).trim()
                if (gapPlain.isNotEmpty()) {
                    rawBlocks.add(AnswerBlock.Paragraph("ans_b_${blockIdx++}", RichText(gapPlain)))
                }
                lastEnd = m.range.last + 1

                when {
                    m.groups[1] != null -> {
                        val txt = parseInlineHtml(m.groups[1]!!.value).text.trim()
                        if (txt.isNotEmpty()) rawBlocks.add(AnswerBlock.Subheader("ans_b_${blockIdx++}", txt))
                    }
                    m.groups[2] != null -> {
                        val rt = parseInlineHtml(m.groups[2]!!.value)
                        if (rt.text.isNotEmpty()) rawBlocks.add(AnswerBlock.Equation("ans_b_${blockIdx++}", rt))
                    }
                    m.groups[3] != null -> {
                        val rt = parseInlineHtml(m.groups[3]!!.value)
                        if (rt.text.isNotEmpty()) rawBlocks.add(AnswerBlock.DiagramSpec("ans_b_${blockIdx++}", rt))
                    }
                    m.groups[4] != null -> {
                        val table = parseTable(tableIdx++, m.groups[4]!!.value)
                        if (table != null) rawBlocks.add(table)
                    }
                    m.groups[5] != null -> {
                        val items = mutableListOf<RichText>()
                        for (li in liRegex.findAll(m.groups[5]!!.value)) {
                            val rt = parseInlineHtml(li.groupValues[1])
                            if (rt.text.isNotEmpty()) items.add(rt)
                        }
                        if (items.isNotEmpty()) {
                            rawBlocks.add(AnswerBlock.BulletGroup("ans_ul_${blockIdx++}", items))
                        }
                    }
                    m.groups[6] != null -> {
                        val rt = parseInlineHtml(m.groups[6]!!.value)
                        if (rt.text.isNotEmpty()) rawBlocks.add(AnswerBlock.Paragraph("ans_b_${blockIdx++}", rt))
                    }
                }
            }
            if (lastEnd < chunk.length) {
                val tail = stripTagsAndDecode(chunk.substring(lastEnd)).trim()
                if (tail.isNotEmpty()) {
                    rawBlocks.add(AnswerBlock.Paragraph("ans_b_${blockIdx++}", RichText(tail)))
                }
            }
        }

        // Coalesce adjacent BulletGroups into one unified BulletGroup for cross-bullet drag highlighting
        val merged = mutableListOf<AnswerBlock>()
        for (b in rawBlocks) {
            val prev = merged.lastOrNull()
            if (b is AnswerBlock.BulletGroup && prev is AnswerBlock.BulletGroup) {
                merged[merged.lastIndex] = prev.copy(items = prev.items + b.items)
            } else {
                merged.add(b)
            }
        }
        return merged
    }

    private data class HtmlSeg(val isSvgWrap: Boolean, val content: String)

    private fun splitSvgWrappers(html: String): List<HtmlSeg> {
        val result = mutableListOf<HtmlSeg>()
        val markerRegex = Regex("""<div\s+class=['"]ans-svg-wrap['"][^>]*>""", RegexOption.IGNORE_CASE)
        var cursor = 0
        while (cursor < html.length) {
            val m = markerRegex.find(html, cursor)
            if (m == null) {
                result.add(HtmlSeg(false, html.substring(cursor)))
                break
            }
            if (m.range.first > cursor) {
                result.add(HtmlSeg(false, html.substring(cursor, m.range.first)))
            }
            var depth = 1
            var pos = m.range.last + 1
            val divTag = Regex("""<(/?)div\b[^>]*>""", RegexOption.IGNORE_CASE)
            while (depth > 0 && pos < html.length) {
                val dm = divTag.find(html, pos) ?: break
                if (dm.groupValues[1] == "/") depth-- else depth++
                pos = dm.range.last + 1
            }
            result.add(HtmlSeg(true, html.substring(m.range.first, pos)))
            cursor = pos
        }
        return result
    }

    private fun parseTable(tableIndex: Int, innerHtml: String): AnswerBlock.Table? {
        val headers = mutableListOf<RichText>()
        val rows = mutableListOf<List<RichText>>()
        for (tr in trRegex.findAll(innerHtml)) {
            val rowCells = mutableListOf<RichText>()
            var isHeaderRow = false
            for (cell in cellRegex.findAll(tr.groupValues[1])) {
                if (cell.groupValues[1].equals("th", ignoreCase = true)) {
                    isHeaderRow = true
                }
                rowCells.add(parseInlineHtml(cell.groupValues[2]))
            }
            if (rowCells.isEmpty()) continue
            if (isHeaderRow && headers.isEmpty()) {
                headers.addAll(rowCells)
            } else {
                rows.add(rowCells)
            }
        }
        if (headers.isEmpty() && rows.isEmpty()) return null
        return AnswerBlock.Table(tableIndex, headers, rows)
    }

    private val inlineTagRegex = Regex("""<(/?)(strong|b|sup|sub|br)\b[^>]*>""", RegexOption.IGNORE_CASE)

    fun parseInlineHtml(raw: String): RichText {
        val sb = StringBuilder()
        val spans = mutableListOf<InlineStyleSpan>()
        val openStarts = mutableMapOf<InlineStyleKind, Int>()
        var cursor = 0

        for (m in inlineTagRegex.findAll(raw)) {
            if (m.range.first > cursor) {
                sb.append(stripTagsAndDecode(raw.substring(cursor, m.range.first)))
            }
            val closing = m.groupValues[1] == "/"
            val tag = m.groupValues[2].lowercase()
            if (tag == "br") {
                sb.append('\n')
            } else {
                val kind = when (tag) {
                    "strong", "b" -> InlineStyleKind.BOLD
                    "sup" -> InlineStyleKind.SUP
                    "sub" -> InlineStyleKind.SUB
                    else -> null
                }
                if (kind != null) {
                    if (!closing) {
                        openStarts[kind] = sb.length
                    } else {
                        val st = openStarts.remove(kind)
                        if (st != null && sb.length > st) {
                            spans.add(InlineStyleSpan(st, sb.length, kind))
                        }
                    }
                }
            }
            cursor = m.range.last + 1
        }
        if (cursor < raw.length) {
            sb.append(stripTagsAndDecode(raw.substring(cursor)))
        }

        val rawText = sb.toString()
        val leadingTrim = rawText.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) rawText.length else it }
        val trailingTrim = rawText.indexOfLast { !it.isWhitespace() }.let { if (it < 0) 0 else it + 1 }
        if (trailingTrim <= leadingTrim) return RichText("")
        val trimmedText = rawText.substring(leadingTrim, trailingTrim)
        val adjustedSpans = spans.mapNotNull { sp ->
            val s = (sp.start - leadingTrim).coerceIn(0, trimmedText.length)
            val e = (sp.end - leadingTrim).coerceIn(0, trimmedText.length)
            if (e > s) InlineStyleSpan(s, e, sp.kind) else null
        }
        return RichText(trimmedText, adjustedSpans)
    }

    private fun stripTagsAndDecode(input: String): String {
        val noTags = input.replace(Regex("<[^>]+>"), "")
        return decodeHtmlEntities(noTags).replace(Regex("[ \\t\\r\\n]+"), " ")
    }

    private fun decodeHtmlEntities(s: String): String {
        if (!s.contains('&')) return s
        return s
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&ndash;", "–")
            .replace("&mdash;", "—")
            .replace("&times;", "×")
            .replace("&rarr;", "→")
            .replace("&larr;", "←")
            .replace("&harr;", "↔")
            .replace("&ge;", "≥")
            .replace("&le;", "≤")
            .replace("&plusmn;", "±")
            .replace("&deg;", "°")
            .replace("&alpha;", "α")
            .replace("&beta;", "β")
            .replace("&gamma;", "γ")
            .replace("&delta;", "δ")
            .replace("&mu;", "μ")
    }
}
