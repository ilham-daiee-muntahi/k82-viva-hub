package com.k82.vivahub.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.k82.vivahub.data.SrsEngine
import com.k82.vivahub.data.SrsGrade
import com.k82.vivahub.model.QuestionUserState
import com.k82.vivahub.model.StudyProgress
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.UiSettings
import com.k82.vivahub.model.VivaQuestion
import com.k82.vivahub.ui.components.AnswerBlockRenderer
import com.k82.vivahub.ui.components.HighlighterController

enum class FlashQueueMode(val label: String) {
    ALL("All"),
    DUE_NEW("Due & New"),
    DUE("Due"),
    UNMASTERED("Unmastered"),
    REVISION("Revision"),
    SAVED("Saved")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlashcardsView(
    subject: Subject,
    filteredQuestions: List<VivaQuestion>,
    snapshot: StudyStateSnapshot,
    settings: UiSettings,
    highlighter: HighlighterController,
    revealSignal: Int,
    navSignal: Pair<Int, Int>,
    gradeSignal: Pair<Int, SrsGrade>?,
    onGrade: (VivaQuestion, SrsGrade) -> Unit,
    onToggleMastered: (VivaQuestion) -> Unit,
    onToggleRevision: (VivaQuestion) -> Unit,
    onToggleBookmark: (VivaQuestion) -> Unit,
    onSaveNote: (VivaQuestion, String) -> Unit,
    onNoteFocusChanged: (Boolean) -> Unit,
    onOpenInBank: (VivaQuestion) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    var queueMode by remember(subject) { mutableStateOf(FlashQueueMode.ALL) }
    var shuffled by remember { mutableStateOf(false) }
    var rebuildNonce by remember { mutableIntStateOf(0) }

    val deck = remember { mutableStateListOf<VivaQuestion>() }
    var deckIdx by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    var sessionDone by remember { mutableStateOf(false) }

    var reviewed by remember { mutableIntStateOf(0) }
    var againCount by remember { mutableIntStateOf(0) }
    var hardCount by remember { mutableIntStateOf(0) }
    var goodCount by remember { mutableIntStateOf(0) }
    var easyCount by remember { mutableIntStateOf(0) }
    val missedIds = remember { mutableStateListOf<String>() }

    fun filterPool(mode: FlashQueueMode): List<VivaQuestion> {
        val now = System.currentTimeMillis()
        return filteredQuestions.filter { q ->
            val st = snapshot.stateFor(q.id)
            when (mode) {
                FlashQueueMode.ALL -> true
                FlashQueueMode.DUE_NEW -> SrsEngine.isDueOrNew(st, now)
                FlashQueueMode.DUE -> SrsEngine.isDue(st, now)
                FlashQueueMode.UNMASTERED -> st?.progress != StudyProgress.MASTERED
                FlashQueueMode.REVISION -> st?.progress == StudyProgress.REVISION
                FlashQueueMode.SAVED -> st?.bookmarked == true
            }
        }
    }

    LaunchedEffect(subject, filteredQuestions, queueMode, shuffled, rebuildNonce) {
        val base = filterPool(queueMode)
        deck.clear()
        deck.addAll(if (shuffled) base.shuffled() else base)
        deckIdx = 0
        revealed = false
        sessionDone = false
        reviewed = 0
        againCount = 0
        hardCount = 0
        goodCount = 0
        easyCount = 0
        missedIds.clear()
    }

    fun applyGrade(card: VivaQuestion, grade: SrsGrade) {
        onGrade(card, grade)
        reviewed++
        when (grade) {
            SrsGrade.AGAIN -> {
                againCount++
                if (card.id !in missedIds) missedIds.add(card.id)
                val insertAt = minOf(deck.size, deckIdx + 4)
                deck.add(insertAt, card)
            }
            SrsGrade.HARD -> hardCount++
            SrsGrade.GOOD -> goodCount++
            SrsGrade.EASY -> easyCount++
        }
        if (deckIdx < deck.lastIndex) {
            deckIdx++
            revealed = false
        } else {
            sessionDone = true
        }
    }

    LaunchedEffect(revealSignal) {
        if (revealSignal > 0 && deck.isNotEmpty() && !sessionDone) {
            revealed = !revealed
        }
    }
    LaunchedEffect(navSignal) {
        if (navSignal.first > 0 && deck.isNotEmpty() && !sessionDone) {
            val next = (deckIdx + navSignal.second).coerceIn(0, deck.lastIndex)
            if (next != deckIdx) {
                deckIdx = next
                revealed = false
            }
        }
    }
    LaunchedEffect(gradeSignal) {
        if (gradeSignal != null && deck.isNotEmpty() && !sessionDone) {
            applyGrade(deck[deckIdx.coerceIn(0, deck.lastIndex)], gradeSignal.second)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Toolbar Panel Card (6 queue pills with live counts + Shuffle + Restart)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FlashQueueMode.entries.forEach { m ->
                            val cnt = remember(filteredQuestions, snapshot, m) { filterPool(m).size }
                            FilterChip(
                                selected = queueMode == m,
                                onClick = { queueMode = m },
                                label = { Text("${m.label} ($cnt)") }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Running over ${filteredQuestions.size} filtered bank question(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = shuffled,
                                onClick = { shuffled = !shuffled },
                                label = { Text(if (shuffled) "Shuffle: On" else "Shuffle: Off") },
                                leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                            OutlinedButton(
                                onClick = { rebuildNonce++ },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Restart")
                            }
                        }
                    }
                }
            }

            if (deck.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("No flashcards in this queue", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Adjust your Question Bank filters, sidebar scope, or queue mode above.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            } else if (sessionDone) {
                val passed = hardCount + goodCount + easyCount
                val retPct = if (reviewed > 0) (passed * 100 / reviewed) else 100
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Flashcard Session Complete", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Graded $reviewed card(s) · Recall Rate $retPct% · Again $againCount · Hard $hardCount · Good $goodCount · Easy $easyCount",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { rebuildNonce++ }) {
                                Text("Restart Deck")
                            }
                            if (missedIds.isNotEmpty()) {
                                val missedSet = missedIds.toSet()
                                FilledTonalButton(onClick = {
                                    val missedCards = filteredQuestions.filter { it.id in missedSet }
                                    deck.clear()
                                    deck.addAll(missedCards)
                                    deckIdx = 0
                                    revealed = false
                                    sessionDone = false
                                    missedIds.clear()
                                }) {
                                    Text("Practice Missed (${missedSet.size})")
                                }
                            }
                        }
                    }
                }
            } else {
                val card = deck[deckIdx.coerceIn(0, deck.lastIndex)]
                val curState = snapshot.stateFor(card.id) ?: QuestionUserState(card.id, subject)
                var noteDraft by remember(card.id, curState.note) { mutableStateOf(curState.note) }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Card ${deckIdx + 1} of ${deck.size} · ${card.id} · ${SrsEngine.statusLabel(curState)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.primary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (deckIdx > 0) { deckIdx--; revealed = false } },
                                enabled = deckIdx > 0
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous (K)")
                            }
                            IconButton(
                                onClick = { if (deckIdx < deck.lastIndex) { deckIdx++; revealed = false } },
                                enabled = deckIdx < deck.lastIndex
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next (J)")
                            }
                            IconButton(onClick = { onOpenInBank(card) }) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open in Bank")
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { (deckIdx + 1).toFloat() / deck.size.toFloat() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cs.surfaceContainer,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = card.module + if (card.subtopic.isNotBlank()) " › ${card.subtopic}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilterChip(
                                    selected = curState.progress == StudyProgress.REVISION,
                                    onClick = { onToggleRevision(card) },
                                    label = { Text("Rev", style = MaterialTheme.typography.labelSmall) }
                                )
                                Spacer(Modifier.size(4.dp))
                                FilterChip(
                                    selected = curState.progress == StudyProgress.MASTERED,
                                    onClick = { onToggleMastered(card) },
                                    label = { Text("Done", style = MaterialTheme.typography.labelSmall) },
                                    leadingIcon = if (curState.progress == StudyProgress.MASTERED) {
                                        { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                    } else null
                                )
                                IconButton(onClick = { onToggleBookmark(card) }, modifier = Modifier.size(32.dp)) {
                                    Icon(
                                        if (curState.bookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = "Bookmark",
                                        tint = if (curState.bookmarked) cs.primary else cs.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = card.question,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = (settings.answerFontSizeSp + 2.5f).sp,
                                lineHeight = ((settings.answerFontSizeSp + 2.5f) * 1.4f).sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = cs.onSurface
                        )

                        if (!revealed) {
                            Button(
                                onClick = { revealed = true },
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(vertical = 14.dp)
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text("Show Answer (Space)")
                            }
                        } else {
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.55f))
                            AnswerBlockRenderer(
                                question = card,
                                highlights = snapshot.highlightsFor(card.id),
                                highlighter = highlighter,
                                fontSizeSp = settings.answerFontSizeSp,
                                readingFont = settings.readingFont,
                                onFeedback = onFeedback
                            )

                            if (card.crossQuestions.isNotEmpty()) {
                                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                                Text("Cross-Questions", style = MaterialTheme.typography.titleSmall, color = cs.primary)
                                card.crossQuestions.forEachIndexed { idx, cq ->
                                    Text("${idx + 1}. $cq", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                                }
                            }

                            if (card.variants.isNotEmpty()) {
                                Text("Alternate Variants", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                                card.variants.forEach { v ->
                                    Text(
                                        if (v.source.isNotBlank()) "[${v.source}] ${v.text}" else "• ${v.text}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }

                            if (card.sources.isNotEmpty()) {
                                Text(
                                    "Sources: ${card.sources.joinToString(" · ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }

                            OutlinedTextField(
                                value = noteDraft,
                                onValueChange = {
                                    noteDraft = it
                                    onSaveNote(card, it)
                                },
                                label = { Text("Personal Note") },
                                minLines = 1,
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { onNoteFocusChanged(it.isFocused) }
                            )
                        }
                    }
                }

                if (revealed) {
                    val grades = listOf(SrsGrade.AGAIN, SrsGrade.HARD, SrsGrade.GOOD, SrsGrade.EASY)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        grades.forEachIndexed { idx, g ->
                            val previewInterval = SrsEngine.formatInterval(
                                SrsEngine.nextState(curState, g).srsIntervalDays
                            )
                            val containerColor = when (g) {
                                SrsGrade.AGAIN -> cs.errorContainer
                                SrsGrade.HARD -> cs.surfaceContainerHigh
                                SrsGrade.GOOD -> cs.secondaryContainer
                                SrsGrade.EASY -> cs.primaryContainer
                            }
                            val contentColor = when (g) {
                                SrsGrade.AGAIN -> cs.onErrorContainer
                                SrsGrade.HARD -> cs.onSurface
                                SrsGrade.GOOD -> cs.onSecondaryContainer
                                SrsGrade.EASY -> cs.onPrimaryContainer
                            }
                            OutlinedButton(
                                onClick = { applyGrade(card, g) },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = containerColor,
                                    contentColor = contentColor
                                ),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${idx + 1} · ${g.label}", style = MaterialTheme.typography.labelMedium)
                                    Text(previewInterval, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}
