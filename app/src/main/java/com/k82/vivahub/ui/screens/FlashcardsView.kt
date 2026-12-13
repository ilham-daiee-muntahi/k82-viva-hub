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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.k82.vivahub.data.SrsEngine
import com.k82.vivahub.data.SrsGrade
import com.k82.vivahub.model.QuestionUserState
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.UiSettings
import com.k82.vivahub.model.VivaQuestion
import com.k82.vivahub.ui.components.AnswerBlockRenderer
import com.k82.vivahub.ui.components.HighlighterController

enum class FlashQueueMode(val label: String) {
    ALL("All"),
    DUE("Due"),
    NEW("New"),
    UNMASTERED("Unmastered"),
    BOOKMARKED("Bookmarked")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlashcardsView(
    subject: Subject,
    questions: List<VivaQuestion>,
    snapshot: StudyStateSnapshot,
    settings: UiSettings,
    highlighter: HighlighterController,
    onGrade: (VivaQuestion, SrsGrade) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    var queueMode by remember(subject) { mutableStateOf(FlashQueueMode.ALL) }
    var selectedModule by remember(subject) { mutableStateOf("ALL") }
    var shuffled by remember { mutableStateOf(false) }
    var rebuildNonce by remember { mutableIntStateOf(0) }
    var deck by remember { mutableStateOf<List<VivaQuestion>>(emptyList()) }
    var deckIdx by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    var sessionDone by remember { mutableStateOf(false) }

    var reviewed by remember { mutableIntStateOf(0) }
    var againCount by remember { mutableIntStateOf(0) }
    var hardCount by remember { mutableIntStateOf(0) }
    var goodCount by remember { mutableIntStateOf(0) }
    var easyCount by remember { mutableIntStateOf(0) }
    val missedIds = remember { mutableStateListOf<String>() }

    val modules = remember(questions) {
        questions.map { it.module }.filter { it.isNotBlank() }.distinct()
    }

    LaunchedEffect(subject, questions, queueMode, selectedModule, shuffled, rebuildNonce) {
        val now = System.currentTimeMillis()
        val pool = questions.filter { q ->
            if (selectedModule != "ALL" && q.module != selectedModule) return@filter false
            val st = snapshot.stateFor(q.id)
            when (queueMode) {
                FlashQueueMode.ALL -> true
                FlashQueueMode.DUE -> SrsEngine.isDue(st, now)
                FlashQueueMode.NEW -> SrsEngine.isNew(st)
                FlashQueueMode.UNMASTERED -> st?.mastered != true
                FlashQueueMode.BOOKMARKED -> st?.bookmarked == true
            }
        }
        deck = if (shuffled) pool.shuffled() else pool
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

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Mode & Shuffle bar
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FlashQueueMode.entries.forEach { m ->
                    FilterChip(
                        selected = queueMode == m,
                        onClick = { queueMode = m },
                        label = { Text(m.label) }
                    )
                }
                FilterChip(
                    selected = shuffled,
                    onClick = { shuffled = !shuffled },
                    label = { Text("Shuffle") },
                    leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }

            // Module quick filter
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedModule == "ALL",
                    onClick = { selectedModule = "ALL" },
                    label = { Text("All modules") }
                )
                modules.forEach { mod ->
                    FilterChip(
                        selected = selectedModule == mod,
                        onClick = { selectedModule = mod },
                        label = { Text(mod) }
                    )
                }
            }

            if (deck.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "No cards in this queue",
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface
                        )
                        Text(
                            text = "Switch queue mode or module filter above to practice more cards.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            } else if (sessionDone) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Session Complete",
                            style = MaterialTheme.typography.headlineSmall,
                            color = cs.onSurface
                        )
                        Text(
                            text = "Reviewed $reviewed card(s) · Again $againCount · Hard $hardCount · Good $goodCount · Easy $easyCount",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { rebuildNonce++ }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Restart Deck")
                            }
                            if (missedIds.isNotEmpty()) {
                                val missedSet = missedIds.toSet()
                                FilledTonalButton(onClick = {
                                    deck = questions.filter { it.id in missedSet }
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

                // Progress bar + counter
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Card ${deckIdx + 1} of ${deck.size} · ${card.id}",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.primary
                        )
                        Row {
                            IconButton(
                                onClick = {
                                    if (deckIdx > 0) {
                                        deckIdx--
                                        revealed = false
                                    }
                                },
                                enabled = deckIdx > 0
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous")
                            }
                            IconButton(
                                onClick = {
                                    if (deckIdx < deck.lastIndex) {
                                        deckIdx++
                                        revealed = false
                                    }
                                },
                                enabled = deckIdx < deck.lastIndex
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next")
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { (deckIdx + 1).toFloat() / deck.size.toFloat() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Flashcard surface
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = cs.surfaceContainer,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = card.module + if (card.subtopic.isNotBlank()) " · ${card.subtopic}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        Text(
                            text = card.question,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = (settings.answerFontSizeSp + 3f).sp,
                                lineHeight = ((settings.answerFontSizeSp + 3f) * 1.4f).sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = cs.onSurface
                        )

                        if (!revealed) {
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = { revealed = true },
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(vertical = 14.dp)
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text("Show Answer")
                            }
                        } else {
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))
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
                                Text(
                                    text = "Cross-Questions",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = cs.primary
                                )
                                card.crossQuestions.forEachIndexed { idx, cq ->
                                    Text(
                                        text = "${idx + 1}. $cq",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (revealed) {
                    val grades = listOf(SrsGrade.AGAIN, SrsGrade.HARD, SrsGrade.GOOD, SrsGrade.EASY)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        grades.forEach { g ->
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
                                onClick = {
                                    onGrade(card, g)
                                    reviewed++
                                    when (g) {
                                        SrsGrade.AGAIN -> {
                                            againCount++
                                            if (card.id !in missedIds) missedIds.add(card.id)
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
                                },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = containerColor,
                                    contentColor = contentColor
                                ),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(g.label, style = MaterialTheme.typography.labelLarge)
                                    Text(previewInterval, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
