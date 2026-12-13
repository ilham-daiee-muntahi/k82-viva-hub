package com.k82.vivahub.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.k82.vivahub.data.DigestExporter
import com.k82.vivahub.model.ReadingFont
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.UiSettings
import com.k82.vivahub.model.VivaQuestion
import com.k82.vivahub.ui.components.AnswerBlockRenderer
import com.k82.vivahub.ui.components.HighlightableText
import com.k82.vivahub.ui.components.HighlighterController
import com.k82.vivahub.ui.components.HighlighterDock
import com.k82.vivahub.ui.components.RichText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestionReaderPane(
    question: VivaQuestion,
    snapshot: StudyStateSnapshot,
    settings: UiSettings,
    highlighter: HighlighterController,
    showBackButton: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onBack: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleMastered: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSaveNote: (String) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val userState = snapshot.stateFor(question.id)
    val highlights = snapshot.highlightsFor(question.id)
    val mastered = userState?.mastered == true
    val bookmarked = userState?.bookmarked == true
    val savedNote = userState?.note ?: ""

    var showNoteEditor by remember(question.id) { mutableStateOf(savedNote.isNotBlank()) }
    var noteDraft by remember(question.id) { mutableStateOf(savedNote) }
    LaunchedEffect(savedNote, question.id) {
        if (noteDraft != savedNote) noteDraft = savedNote
    }

    var expandCrossQs by remember(question.id) { mutableStateOf(true) }
    var expandVariants by remember(question.id) { mutableStateOf(false) }
    var expandRefs by remember(question.id) { mutableStateOf(false) }

    val fontFamily = if (settings.readingFont == ReadingFont.SERIF) FontFamily.Serif else FontFamily.SansSerif

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 96.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "reader_${question.id}") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 820.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Navigation + Action header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (showBackButton) {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to list")
                                }
                            }
                            Text(
                                text = question.id,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.primary
                            )
                            if (question.divisionLabel.isNotBlank()) {
                                Text(
                                    text = "· ${question.divisionLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onPrevious, enabled = hasPrevious) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous question")
                            }
                            IconButton(onClick = onNext, enabled = hasNext) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next question")
                            }
                            IconButton(onClick = { DigestExporter.printSingleQuestionPdf(ctx, question, snapshot) }) {
                                Icon(Icons.Rounded.Print, contentDescription = "Print question")
                            }
                        }
                    }

                    // Context metadata
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = buildString {
                                append(question.module)
                                if (question.subtopic.isNotBlank()) {
                                    append("  /  ")
                                    append(question.subtopic)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (question.marks.isNotEmpty()) {
                                MetaPill("Marks: ${question.marks.first()}")
                            }
                            if (question.cognitiveLevels.isNotEmpty()) {
                                MetaPill("Cog: ${question.cognitiveLevels.joinToString("/")}")
                            }
                            if (question.yieldScore > 0) {
                                MetaPill("Yield ${question.yieldScore}")
                            }
                            question.tags.take(4).forEach { tag ->
                                MetaPill(tag)
                            }
                        }
                    }

                    // Question prompt card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cs.surfaceContainer,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HighlightableText(
                                itemId = question.id,
                                subject = question.subject,
                                scope = "q",
                                richText = RichText(question.question),
                                highlights = highlights,
                                highlighter = highlighter,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = (settings.answerFontSizeSp + 2f).sp,
                                    lineHeight = ((settings.answerFontSizeSp + 2f) * 1.42f).sp,
                                    color = cs.onSurface
                                ),
                                onActionFeedback = onFeedback
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = mastered,
                                    onClick = onToggleMastered,
                                    label = { Text(if (mastered) "Mastered" else "Mark Mastered") },
                                    leadingIcon = {
                                        Icon(
                                            if (mastered) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                )
                                FilterChip(
                                    selected = bookmarked,
                                    onClick = onToggleBookmark,
                                    label = { Text(if (bookmarked) "Bookmarked" else "Bookmark") },
                                    leadingIcon = {
                                        Icon(
                                            if (bookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                )
                                FilterChip(
                                    selected = showNoteEditor || savedNote.isNotBlank(),
                                    onClick = { showNoteEditor = !showNoteEditor },
                                    label = { Text(if (savedNote.isNotBlank()) "Note" else "Add Note") },
                                    leadingIcon = {
                                        Icon(
                                            if (savedNote.isNotBlank()) Icons.Rounded.EditNote else Icons.Outlined.EditNote,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Inline personal note
                    AnimatedVisibility(visible = showNoteEditor) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surfaceContainerLow,
                            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = noteDraft,
                                    onValueChange = {
                                        noteDraft = it
                                        onSaveNote(it)
                                    },
                                    label = { Text("Personal study note") },
                                    placeholder = { Text("Add mnemonics, examiner tips, or follow-up points…") },
                                    minLines = 2,
                                    maxLines = 6,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Model Answer
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cs.surfaceContainerLowest,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Answer",
                                style = MaterialTheme.typography.titleSmall,
                                color = cs.primary
                            )
                            AnswerBlockRenderer(
                                question = question,
                                highlights = highlights,
                                highlighter = highlighter,
                                fontSizeSp = settings.answerFontSizeSp,
                                readingFont = settings.readingFont,
                                onFeedback = onFeedback
                            )
                        }
                    }

                    // Cross-Questions
                    if (question.crossQuestions.isNotEmpty()) {
                        ExpandableSectionCard(
                            title = "Cross-Questions (${question.crossQuestions.size})",
                            expanded = expandCrossQs,
                            onToggle = { expandCrossQs = !expandCrossQs }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                question.crossQuestions.forEachIndexed { idx, cq ->
                                    HighlightableText(
                                        itemId = question.id,
                                        subject = question.subject,
                                        scope = "cq_$idx",
                                        richText = RichText("${idx + 1}. $cq"),
                                        highlights = highlights,
                                        highlighter = highlighter,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = fontFamily,
                                            fontSize = settings.answerFontSizeSp.sp,
                                            lineHeight = (settings.answerFontSizeSp * 1.48f).sp,
                                            color = cs.onSurface
                                        ),
                                        onActionFeedback = onFeedback
                                    )
                                    if (idx < question.crossQuestions.lastIndex) {
                                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                                    }
                                }
                            }
                        }
                    }

                    // Exam Variants
                    if (question.variants.isNotEmpty()) {
                        ExpandableSectionCard(
                            title = "Exam Variants (${question.variants.size})",
                            expanded = expandVariants,
                            onToggle = { expandVariants = !expandVariants }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                question.variants.forEach { v ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        if (v.source.isNotBlank()) {
                                            Text(
                                                text = v.source,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.primary
                                            )
                                        }
                                        Text(
                                            text = v.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = cs.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Sources, References & Tools
                    if (question.sources.isNotEmpty() || question.refs.isNotEmpty() || question.tools.isNotEmpty() || question.cardRefs.isNotEmpty() || question.slideFiles.isNotEmpty()) {
                        ExpandableSectionCard(
                            title = "Sources & References",
                            expanded = expandRefs,
                            onToggle = { expandRefs = !expandRefs }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (question.sources.isNotEmpty()) {
                                    Text(
                                        text = "Sources: ${question.sources.joinToString(" · ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                                if (question.examiners.isNotEmpty()) {
                                    Text(
                                        text = "Examiners: ${question.examiners.joinToString(" · ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                                if (question.tools.isNotEmpty()) {
                                    Text(
                                        text = "Tools / Specimens: ${question.tools.joinToString(" · ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                                if (question.cardRefs.isNotEmpty()) {
                                    Text(
                                        text = "Card Refs: ${question.cardRefs.joinToString(" · ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                                if (question.slideFiles.isNotEmpty()) {
                                    Text(
                                        text = "Slides: ${question.slideFiles.joinToString(" · ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                                if (question.refs.isNotEmpty()) {
                                    Text(
                                        text = "References:\n" + question.refs.joinToString("\n") { "• $it" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Highlighter Dock or Toggle FAB
        if (highlighter.active) {
            HighlighterDock(
                visible = true,
                controller = highlighter,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            )
        } else {
            FloatingActionButton(
                onClick = { highlighter.active = true },
                containerColor = cs.primaryContainer,
                contentColor = cs.onPrimaryContainer,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            ) {
                Icon(Icons.Rounded.Brush, contentDescription = "Toggle highlighter")
            }
        }
    }
}

@Composable
private fun MetaPill(text: String) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = cs.surfaceContainerHigh
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ExpandableSectionCard(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.onSurface
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                    content()
                }
            }
        }
    }
}
