package com.k82.vivahub.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.k82.vivahub.data.DigestExporter
import com.k82.vivahub.data.DigestItemEntry
import com.k82.vivahub.model.HighlightColor
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.UiSettings
import com.k82.vivahub.model.VivaQuestion
import com.k82.vivahub.ui.components.AnswerBlockRenderer
import com.k82.vivahub.ui.components.HighlighterController
import com.k82.vivahub.ui.components.highlightBackgroundColor
import com.k82.vivahub.ui.components.swatchColor

enum class DigestTypeFilter(val label: String) {
    ALL("All"),
    HIGHLIGHTS("Highlights"),
    NOTES("Notes"),
    BOOKMARKS("Bookmarks")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DigestScreen(
    isExpandedTablet: Boolean,
    allQuestionsBySubject: Map<Subject, List<VivaQuestion>>,
    snapshot: StudyStateSnapshot,
    settings: UiSettings,
    highlighter: HighlighterController,
    onOpenQuestion: (VivaQuestion) -> Unit,
    onSaveNote: (VivaQuestion, String) -> Unit,
    onEraseHighlight: (String, String) -> Unit,
    onExportMarkdown: (filename: String, markdown: String) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current

    var subjectFilter by remember { mutableStateOf<Subject?>(null) }
    var typeFilter by remember { mutableStateOf(DigestTypeFilter.ALL) }
    var colorFilter by remember { mutableStateOf<HighlightColor?>(null) }
    var query by remember { mutableStateOf("") }
    var includeFullAnswers by remember { mutableStateOf(false) }
    var selectedItemId by remember { mutableStateOf<String?>(null) }

    val entries = remember(allQuestionsBySubject, snapshot, subjectFilter, typeFilter, colorFilter, query) {
        val targetSubjects = subjectFilter?.let { listOf(it) } ?: Subject.entries
        val qLower = query.trim().lowercase()
        val out = mutableListOf<DigestItemEntry>()

        for (s in targetSubjects) {
            for (q in allQuestionsBySubject[s].orEmpty()) {
                if (!snapshot.hasDigestData(q.id)) continue
                val bm = snapshot.isBookmarked(q.id)
                val note = snapshot.noteFor(q.id)
                val hls = snapshot.highlightsFor(q.id)

                val matchesType = when (typeFilter) {
                    DigestTypeFilter.ALL -> true
                    DigestTypeFilter.HIGHLIGHTS -> hls.isNotEmpty()
                    DigestTypeFilter.NOTES -> note.isNotBlank()
                    DigestTypeFilter.BOOKMARKS -> bm
                }
                if (!matchesType) continue

                val filteredHls = if (colorFilter != null) hls.filter { it.color == colorFilter } else hls
                if (colorFilter != null && filteredHls.isEmpty()) continue

                if (qLower.isNotEmpty()) {
                    val hay = "${q.id} ${q.question} $note ${filteredHls.joinToString(" ") { it.snippet }}".lowercase()
                    if (!hay.contains(qLower)) continue
                }

                out.add(DigestItemEntry(q, bm, note, filteredHls))
            }
        }
        out
    }

    val selectedEntry = remember(entries, selectedItemId, isExpandedTablet) {
        entries.firstOrNull { it.question.id == selectedItemId } ?: if (isExpandedTablet) entries.firstOrNull() else null
    }

    val controlsHeader: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Study Digest (${entries.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = cs.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = {
                            if (entries.isEmpty()) {
                                onFeedback("No digest items to export")
                            } else {
                                val md = DigestExporter.buildDigestMarkdown(
                                    title = "K-82 Viva Hub — Study Digest",
                                    entries = entries,
                                    includeFullAnswers = includeFullAnswers
                                )
                                onExportMarkdown("k82-study-digest.md", md)
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Export Markdown")
                    }
                    IconButton(
                        onClick = {
                            if (entries.isEmpty()) {
                                onFeedback("No digest items to print")
                            } else {
                                DigestExporter.printDigestPdf(
                                    context = ctx,
                                    title = "K-82 Viva Hub — Study Digest",
                                    entries = entries,
                                    includeFullAnswers = includeFullAnswers
                                )
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = "Print cheat sheet")
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search notes, highlights, questions…") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = subjectFilter == null,
                    onClick = { subjectFilter = null },
                    label = { Text("All subjects") }
                )
                Subject.entries.forEach { s ->
                    FilterChip(
                        selected = subjectFilter == s,
                        onClick = { subjectFilter = if (subjectFilter == s) null else s },
                        label = { Text(s.shortTitle) }
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DigestTypeFilter.entries.forEach { tf ->
                    FilterChip(
                        selected = typeFilter == tf,
                        onClick = { typeFilter = tf },
                        label = { Text(tf.label) }
                    )
                }
                HighlightColor.entries.forEach { c ->
                    val sel = colorFilter == c
                    FilterChip(
                        selected = sel,
                        onClick = { colorFilter = if (sel) null else c },
                        label = { Text(c.label) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(c.swatchColor())
                            )
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Include full answers in view & export", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Switch(checked = includeFullAnswers, onCheckedChange = { includeFullAnswers = it })
            }
        }
    }

    val entryCard: @Composable (DigestItemEntry, Boolean) -> Unit = { entry, compactPreviewOnly ->
        val q = entry.question
        val isSel = isExpandedTablet && selectedEntry?.question?.id == q.id
        var noteDraft by remember(q.id, entry.note) { mutableStateOf(entry.note) }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isSel) cs.primaryContainer.copy(alpha = 0.42f) else cs.surfaceContainerLow,
            border = BorderStroke(
                if (isSel) 1.5.dp else 1.dp,
                if (isSel) cs.primary else cs.outlineVariant.copy(alpha = 0.6f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    if (compactPreviewOnly) selectedItemId = q.id else onOpenQuestion(q)
                }
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${q.subject.shortTitle} · ${q.id} · ${q.module}",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (entry.bookmarked) {
                            Icon(
                                Icons.Rounded.Bookmark,
                                contentDescription = null,
                                tint = cs.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { onOpenQuestion(q) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open in Bank",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Text(
                    text = q.question,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                    maxLines = if (compactPreviewOnly) 2 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis
                )

                if (!compactPreviewOnly) {
                    if (entry.highlights.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            entry.highlights.forEach { hl ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = highlightBackgroundColor(hl.color),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = hl.snippet.ifBlank { "(Highlighted span)" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { onEraseHighlight(q.id, hl.id) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Remove highlight",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = {
                            noteDraft = it
                            onSaveNote(q, it)
                        },
                        label = { Text("Note") },
                        minLines = 1,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (includeFullAnswers) {
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                        AnswerBlockRenderer(
                            question = q,
                            highlights = snapshot.highlightsFor(q.id),
                            highlighter = highlighter,
                            fontSizeSp = settings.answerFontSizeSp,
                            readingFont = settings.readingFont,
                            onFeedback = onFeedback
                        )
                    }
                } else {
                    Text(
                        text = buildString {
                            if (entry.highlights.isNotEmpty()) append("${entry.highlights.size} highlight(s) ")
                            if (entry.note.isNotBlank()) append("· Has note")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (isExpandedTablet) {
        Row(modifier = modifier.fillMaxSize()) {
            Column(modifier = Modifier.width(380.dp).fillMaxHeight()) {
                controlsHeader()
                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                if (entries.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Bookmark, highlight, or add notes to questions to build your Study Digest.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(entries, key = { it.question.id }) { en ->
                            entryCard(en, true)
                        }
                    }
                }
            }
            VerticalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                if (selectedEntry != null) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        item(key = selectedEntry.question.id) {
                            Box(modifier = Modifier.widthIn(max = 820.dp)) {
                                entryCard(selectedEntry, false)
                            }
                        }
                    }
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Select a digest entry", color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            controlsHeader()
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
            if (entries.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Bookmark, highlight, or add notes to questions to build your Study Digest.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(entries, key = { it.question.id }) { en ->
                        entryCard(en, false)
                    }
                }
            }
        }
    }
}
