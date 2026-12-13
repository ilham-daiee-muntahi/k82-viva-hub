package com.k82.vivahub.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.k82.vivahub.model.HighlightSpan
import com.k82.vivahub.model.ReadingFont
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.VivaQuestion
import kotlin.math.max

@Composable
fun AnswerBlockRenderer(
    question: VivaQuestion,
    highlights: List<HighlightSpan>,
    highlighter: HighlighterController,
    fontSizeSp: Float,
    readingFont: ReadingFont,
    modifier: Modifier = Modifier,
    onFeedback: ((String) -> Unit)? = null
) {
    val blocks = remember(question.id, question.answerHtml, question.answerPoints) {
        AnswerHtmlParser.parse(question)
    }
    AnswerBlockListRenderer(
        itemId = question.id,
        subject = question.subject,
        blocks = blocks,
        highlights = highlights,
        highlighter = highlighter,
        fontSizeSp = fontSizeSp,
        readingFont = readingFont,
        modifier = modifier,
        onFeedback = onFeedback
    )
}

@Composable
fun AnswerBlockListRenderer(
    itemId: String,
    subject: Subject,
    blocks: List<AnswerBlock>,
    highlights: List<HighlightSpan>,
    highlighter: HighlighterController,
    fontSizeSp: Float,
    readingFont: ReadingFont,
    modifier: Modifier = Modifier,
    onFeedback: ((String) -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val fontFamily = if (readingFont == ReadingFont.SERIF) FontFamily.Serif else FontFamily.SansSerif
    val bodyStyle = MaterialTheme.typography.bodyLarge.copy(
        fontFamily = fontFamily,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp * 1.52f).sp,
        color = cs.onSurface
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        for (block in blocks) {
            when (block) {
                is AnswerBlock.Subheader -> {
                    Text(
                        text = block.text,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = cs.primary
                        ),
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                }

                is AnswerBlock.Paragraph -> {
                    HighlightableText(
                        itemId = itemId,
                        subject = subject,
                        scope = block.scopeId,
                        richText = block.richText,
                        highlights = highlights,
                        highlighter = highlighter,
                        style = bodyStyle,
                        onActionFeedback = onFeedback
                    )
                }

                is AnswerBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = (fontSizeSp * 0.56f).dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(cs.primary.copy(alpha = 0.78f))
                        )
                        HighlightableText(
                            itemId = itemId,
                            subject = subject,
                            scope = block.scopeId,
                            richText = block.richText,
                            highlights = highlights,
                            highlighter = highlighter,
                            style = bodyStyle,
                            modifier = Modifier.weight(1f),
                            onActionFeedback = onFeedback
                        )
                    }
                }

                is AnswerBlock.Equation -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cs.surfaceContainerHigh,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HighlightableText(
                            itemId = itemId,
                            subject = subject,
                            scope = block.scopeId,
                            richText = block.richText,
                            highlights = highlights,
                            highlighter = highlighter,
                            style = bodyStyle.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = (fontSizeSp * 0.94f).sp
                            ),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            onActionFeedback = onFeedback
                        )
                    }
                }

                is AnswerBlock.DiagramSpec -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cs.secondaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HighlightableText(
                            itemId = itemId,
                            subject = subject,
                            scope = block.scopeId,
                            richText = block.richText,
                            highlights = highlights,
                            highlighter = highlighter,
                            style = bodyStyle.copy(fontSize = (fontSizeSp * 0.92f).sp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            onActionFeedback = onFeedback
                        )
                    }
                }

                is AnswerBlock.Table -> {
                    NativeAnswerTable(
                        itemId = itemId,
                        subject = subject,
                        table = block,
                        highlights = highlights,
                        highlighter = highlighter,
                        fontSizeSp = fontSizeSp,
                        fontFamily = fontFamily,
                        onFeedback = onFeedback
                    )
                }

                is AnswerBlock.SvgDiagram -> {
                    SvgDiagramCard(
                        title = block.title,
                        svgMarkup = block.svgMarkup,
                        caption = block.caption
                    )
                }
            }
        }
    }
}

@Composable
fun NativeAnswerTable(
    itemId: String,
    subject: Subject,
    table: AnswerBlock.Table,
    highlights: List<HighlightSpan>,
    highlighter: HighlighterController,
    fontSizeSp: Float,
    fontFamily: FontFamily,
    onFeedback: ((String) -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val colCount = max(
        table.headers.size,
        table.rows.maxOfOrNull { it.size } ?: 0
    ).coerceAtLeast(1)

    val cellWidth = when {
        colCount <= 2 -> 210.dp
        colCount == 3 -> 168.dp
        else -> 148.dp
    }

    val cellStyle = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = fontFamily,
        fontSize = (fontSizeSp * 0.9f).sp,
        lineHeight = (fontSizeSp * 1.35f).sp,
        color = cs.onSurface
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .width(IntrinsicSize.Max)
        ) {
            if (table.headers.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cs.surfaceContainerHigh)
                        .padding(vertical = 10.dp, horizontal = 8.dp)
                ) {
                    for (c in 0 until colCount) {
                        val rt = table.headers.getOrNull(c) ?: RichText("")
                        HighlightableText(
                            itemId = itemId,
                            subject = subject,
                            scope = "tbl_${table.tableIndex}_h_$c",
                            richText = rt,
                            highlights = highlights,
                            highlighter = highlighter,
                            style = cellStyle.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface
                            ),
                            modifier = Modifier
                                .width(cellWidth)
                                .padding(horizontal = 8.dp),
                            onActionFeedback = onFeedback
                        )
                    }
                }
                HorizontalDivider(color = cs.outlineVariant)
            }

            table.rows.forEachIndexed { rIdx, row ->
                val bg = if (rIdx % 2 == 1) cs.surfaceContainer.copy(alpha = 0.55f) else cs.surfaceContainerLow
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bg)
                        .padding(vertical = 9.dp, horizontal = 8.dp)
                ) {
                    for (c in 0 until colCount) {
                        val rt = row.getOrNull(c) ?: RichText("")
                        HighlightableText(
                            itemId = itemId,
                            subject = subject,
                            scope = "tbl_${table.tableIndex}_r${rIdx}_c$c",
                            richText = rt,
                            highlights = highlights,
                            highlighter = highlighter,
                            style = cellStyle,
                            modifier = Modifier
                                .width(cellWidth)
                                .padding(horizontal = 8.dp),
                            onActionFeedback = onFeedback
                        )
                    }
                }
                if (rIdx < table.rows.lastIndex) {
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))
                }
            }
        }
    }
}
