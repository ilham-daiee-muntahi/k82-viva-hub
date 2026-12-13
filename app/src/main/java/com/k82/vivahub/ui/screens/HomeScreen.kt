package com.k82.vivahub.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.k82.vivahub.data.SrsEngine
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.SubjectSummaryManifest
import com.k82.vivahub.model.VivaQuestion
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    isMediumOrExpanded: Boolean,
    isExpanded: Boolean,
    manifests: Map<Subject, SubjectSummaryManifest>,
    questionsBySubject: Map<Subject, List<VivaQuestion>>,
    snapshot: StudyStateSnapshot,
    lastOpenedQuestion: VivaQuestion?,
    usingSyncedData: Boolean,
    lastUpdatedMs: Long,
    onOpenQuestion: (VivaQuestion) -> Unit,
    onSelectSubjectBank: (Subject) -> Unit,
    onStartDueReview: (Subject?) -> Unit,
    onOpenSyncSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    var globalQuery by remember { mutableStateOf("") }
    val trimmed = globalQuery.trim().lowercase()

    val globalMatches = remember(trimmed, questionsBySubject) {
        if (trimmed.length < 2) emptyList()
        else {
            val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
            val results = mutableListOf<VivaQuestion>()
            for (s in Subject.entries) {
                for (q in questionsBySubject[s].orEmpty()) {
                    if (tokens.all { q.searchBlob.contains(it) }) {
                        results.add(q)
                        if (results.size >= 40) break
                    }
                }
                if (results.size >= 40) break
            }
            results
        }
    }

    val totalQuestions = remember(manifests) {
        manifests.values.sumOf { it.totalEntries }.takeIf { it > 0 } ?: 9389
    }
    val totalMastered = remember(snapshot) {
        snapshot.statesById.values.count { it.mastered }
    }
    val now = remember { System.currentTimeMillis() }
    val totalDue = remember(snapshot, now) {
        snapshot.statesById.values.count { SrsEngine.isDue(it, now) }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1120.dp),
            contentPadding = PaddingValues(
                horizontal = if (isMediumOrExpanded) 28.dp else 16.dp,
                vertical = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "K-82 Viva Hub",
                        style = MaterialTheme.typography.headlineMedium,
                        color = cs.onSurface
                    )
                    Text(
                        text = "Unified oral & practical exam preparation across Anatomy, Biochemistry, and Physiology.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant
                    )

                    SearchBar(
                        inputField = {
                            SearchBarDefaults.InputField(
                                query = globalQuery,
                                onQueryChange = { globalQuery = it },
                                onSearch = {},
                                expanded = false,
                                onExpandedChange = {},
                                placeholder = { Text("Search across all $totalQuestions questions…") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (globalQuery.isNotEmpty()) {
                                        IconButton(onClick = { globalQuery = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                        }
                                    }
                                }
                            )
                        },
                        expanded = false,
                        onExpandedChange = {},
                        modifier = Modifier.fillMaxWidth()
                    ) {}
                }
            }

            if (trimmed.length >= 2) {
                item {
                    Text(
                        text = if (globalMatches.isEmpty()) "No matching questions" else "Top ${globalMatches.size} matches",
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.onSurfaceVariant
                    )
                }
                items(globalMatches, key = { it.id }) { q ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cs.surfaceContainerLow,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenQuestion(q) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${q.subject.title} · ${q.id} · ${q.module}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = q.question,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = cs.onSurfaceVariant
                            )
                        }
                    }
                }
                return@LazyColumn
            }

            // Quick Resume & SRS Due Strip
            item {
                val quickContent: @Composable (Modifier) -> Unit = { m ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cs.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.25f)),
                        modifier = m
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.School, contentDescription = null, tint = cs.primary)
                                    Text(
                                        text = "Daily Review",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = cs.onSurface
                                    )
                                }
                                Text(
                                    text = "${snapshot.todayReviews} reviewed today",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "$totalDue due flashcards · $totalMastered of $totalQuestions mastered",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(onClick = { onStartDueReview(null) }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text(if (totalDue > 0) "Review $totalDue Due" else "Practice Flashcards")
                                }
                                if (lastOpenedQuestion != null) {
                                    AssistChip(
                                        onClick = { onOpenQuestion(lastOpenedQuestion) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text("Resume ${lastOpenedQuestion.id}") }
                                    )
                                }
                            }
                        }
                    }
                }

                val syncCard: @Composable (Modifier) -> Unit = { m ->
                    OutlinedCard(
                        shape = RoundedCornerShape(18.dp),
                        modifier = m
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Data Sync",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = cs.onSurface
                                )
                                IconButton(onClick = onOpenSyncSheet) {
                                    Icon(Icons.Rounded.Sync, contentDescription = "Open sync settings", tint = cs.primary)
                                }
                            }
                            val syncDesc = if (usingSyncedData && lastUpdatedMs > 0L) {
                                "Synced from GitHub · ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(lastUpdatedMs))}"
                            } else {
                                "Using bundled offline question banks"
                            }
                            Text(
                                text = syncDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant
                            )
                            FilledTonalButton(onClick = onOpenSyncSheet) {
                                Text("Check for Updates")
                            }
                        }
                    }
                }

                if (isMediumOrExpanded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        quickContent(Modifier.weight(1.4f))
                        syncCard(Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        quickContent(Modifier.fillMaxWidth())
                        syncCard(Modifier.fillMaxWidth())
                    }
                }
            }

            item {
                Text(
                    text = "Subjects",
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface
                )
            }

            // Subject Cards Grid (3 columns on Expanded tablet, 2 on Medium, 1 on Compact)
            item {
                val cols = when {
                    isExpanded -> 3
                    isMediumOrExpanded -> 2
                    else -> 1
                }
                val rows = Subject.entries.chunked(cols)
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (rowSubjects in rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            for (subj in rowSubjects) {
                                SubjectDashboardCard(
                                    subject = subj,
                                    manifest = manifests[subj],
                                    questions = questionsBySubject[subj],
                                    snapshot = snapshot,
                                    onOpenBank = { onSelectSubjectBank(subj) },
                                    onPracticeFlash = { onStartDueReview(subj) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(cols - rowSubjects.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SubjectDashboardCard(
    subject: Subject,
    manifest: SubjectSummaryManifest?,
    questions: List<VivaQuestion>?,
    snapshot: StudyStateSnapshot,
    onOpenBank: () -> Unit,
    onPracticeFlash: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val total = manifest?.totalEntries ?: questions?.size ?: 0
    val mastered = remember(snapshot, subject) {
        snapshot.statesById.values.count { it.subject == subject && it.mastered }
    }
    val bookmarked = remember(snapshot, subject) {
        snapshot.statesById.values.count { it.subject == subject && it.bookmarked }
    }
    val highlighted = remember(snapshot, subject) {
        snapshot.highlightsById.values.count { list -> list.any { it.subject == subject } }
    }
    val progress = if (total > 0) (mastered.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier.clickable { onOpenBank() }
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = subject.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = cs.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = cs.secondaryContainer
                ) {
                    Text(
                        text = "$total Qs",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = when (subject) {
                    Subject.ANATOMY -> "Board I & II · 170 K-80 Oral/Practical Cards"
                    Subject.BIOCHEMISTRY -> "Paper I & II · 90 Official SOE Sets"
                    Subject.PHYSIOLOGY -> "Paper I & II · 40 High-Yield SOE Sets & Diagrams"
                },
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Mastery",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant
                    )
                    Text(
                        text = "$mastered / $total (${if (total > 0) (progress * 100).toInt() else 0}%)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurface
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = cs.primary,
                    trackColor = cs.surfaceContainerHighest
                )
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Bookmark,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = cs.onSurfaceVariant
                        )
                        Text("$bookmarked", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = cs.onSurfaceVariant
                        )
                        Text("$highlighted hl", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    }
                }
                FilledTonalButton(onClick = onPracticeFlash) {
                    Text("Flashcards")
                }
            }
        }
    }
}
