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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.k82.vivahub.model.K80Card
import com.k82.vivahub.model.SoeSet
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.UiSettings
import com.k82.vivahub.model.VivaQuestion
import com.k82.vivahub.ui.components.AnswerBlockListRenderer
import com.k82.vivahub.ui.components.AnswerBlockRenderer
import com.k82.vivahub.ui.components.AnswerHtmlParser
import com.k82.vivahub.ui.components.HighlighterController
import kotlinx.coroutines.delay

private data class MockExamPrompt(
    val key: String,
    val slotLabel: String,
    val question: String,
    val marks: String,
    val cognitive: String,
    val tool: String,
    val linkedQuestion: VivaQuestion?,
    val fallbackHtml: String = "",
    val fallbackPoints: List<String> = emptyList(),
    val crossQuestions: List<String> = emptyList(),
    val refs: List<String> = emptyList()
)

private data class ActiveMockPaper(
    val title: String,
    val subtitle: String,
    val durationSeconds: Int,
    val prompts: List<MockExamPrompt>,
    val practicalNote: String = ""
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MockExamView(
    isExpandedTablet: Boolean,
    subject: Subject,
    questions: List<VivaQuestion>,
    k80Cards: List<K80Card>,
    soeSets: List<SoeSet>,
    requestedCardKey: String?,
    onClearRequestedCard: () -> Unit,
    snapshot: StudyStateSnapshot,
    settings: UiSettings,
    highlighter: HighlighterController,
    onOpenQuestionInBank: (VivaQuestion) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val itemById = remember(questions) { questions.associateBy { it.id } }

    var activePaper by remember(subject) { mutableStateOf<ActiveMockPaper?>(null) }
    var selectedDivision by remember(subject) {
        mutableStateOf(if (subject == Subject.ANATOMY) "B1" else "Paper I")
    }
    var remainingSeconds by remember { mutableIntStateOf(900) }
    var timerRunning by remember { mutableStateOf(false) }
    val revealedPrompts = remember { mutableStateMapOf<String, Boolean>() }

    fun loadOfficialK80Card(card: K80Card) {
        val prompts = card.oralItems.mapIndexed { idx, oi ->
            MockExamPrompt(
                key = "${card.key}_$idx",
                slotLabel = oi.slot.ifBlank { "Oral ${idx + 1}" },
                question = oi.question,
                marks = oi.marks,
                cognitive = oi.cognitive,
                tool = oi.tool,
                linkedQuestion = oi.itemId?.let { itemById[it] }
            )
        }
        val pracText = buildString {
            val p = card.practical
            if (p.dissection.isNotBlank()) append("Dissection: ${p.dissection}\n")
            if (p.drawing.isNotBlank()) append("Drawing: ${p.drawing}\n")
            if (p.pointing.isNotBlank()) append("Pointing: ${p.pointing}\n")
            if (p.xray.isNotBlank()) append("X-ray: ${p.xray}\n")
            if (p.ctMri.isNotBlank()) append("CT/MRI: ${p.ctMri}\n")
            if (p.figure.isNotBlank()) append("Figure: ${p.figure}\n")
            if (card.practicalItems.isNotEmpty()) append(card.practicalItems.joinToString("\n• ", prefix = "• "))
        }.trim()
        activePaper = ActiveMockPaper(
            title = "${if (card.board == "B1") "Board I" else "Board II"} · Card ${card.cardNo}",
            subtitle = "Official K-80 Viva Card",
            durationSeconds = 900,
            prompts = prompts,
            practicalNote = pracText
        )
        remainingSeconds = 900
        timerRunning = false
        revealedPrompts.clear()
    }

    fun loadSoeSet(set: SoeSet) {
        val prompts = set.questions.mapIndexed { idx, sq ->
            MockExamPrompt(
                key = "${set.id}_$idx",
                slotLabel = "Q${sq.qNo}",
                question = sq.question,
                marks = if (sq.marks.isNotBlank()) "${sq.marks}m" else "",
                cognitive = sq.cognitive,
                tool = sq.module,
                linkedQuestion = sq.linkedId?.let { itemById[it] },
                fallbackHtml = sq.answerHtml,
                fallbackPoints = sq.answerPoints,
                crossQuestions = sq.crossQuestions,
                refs = sq.refs
            )
        }
        val dur = (set.timeMinutes.takeIf { it > 0 } ?: 15) * 60
        activePaper = ActiveMockPaper(
            title = set.title,
            subtitle = "${set.paper} · ${set.totalMarks} marks · ${set.timeMinutes} min",
            durationSeconds = dur,
            prompts = prompts
        )
        remainingSeconds = dur
        timerRunning = false
        revealedPrompts.clear()
    }

    fun generateRandomMock(division: String) {
        val pool = questions.filter {
            if (subject == Subject.ANATOMY) it.board == division else it.paper == division
        }.ifEmpty { questions }
        val picked = pool.shuffled().take(5)
        val prompts = picked.mapIndexed { idx, q ->
            MockExamPrompt(
                key = "rand_${q.id}_$idx",
                slotLabel = "Q${idx + 1} · ${q.module}",
                question = q.question,
                marks = q.marks.firstOrNull() ?: "",
                cognitive = q.cognitiveLevels.joinToString("/"),
                tool = q.tools.joinToString(", "),
                linkedQuestion = q
            )
        }
        activePaper = ActiveMockPaper(
            title = "$division — Random Mock Viva",
            subtitle = "${prompts.size} questions · 15 min simulation",
            durationSeconds = 900,
            prompts = prompts
        )
        remainingSeconds = 900
        timerRunning = false
        revealedPrompts.clear()
    }

    LaunchedEffect(subject, k80Cards, soeSets, requestedCardKey) {
        if (subject == Subject.ANATOMY && requestedCardKey != null && k80Cards.isNotEmpty()) {
            val match = k80Cards.firstOrNull { it.key == requestedCardKey }
            if (match != null) {
                loadOfficialK80Card(match)
                onClearRequestedCard()
                return@LaunchedEffect
            }
        }
        if (activePaper == null) {
            if (subject == Subject.ANATOMY && k80Cards.isNotEmpty()) {
                loadOfficialK80Card(k80Cards.first())
            } else if (subject.supportsSoeSets && soeSets.isNotEmpty()) {
                loadSoeSet(soeSets.first())
            } else if (questions.isNotEmpty()) {
                generateRandomMock(selectedDivision)
            }
        }
    }

    LaunchedEffect(timerRunning) {
        while (timerRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
        if (remainingSeconds <= 0) timerRunning = false
    }

    val controlsPane: @Composable (Modifier) -> Unit = { m ->
        Surface(
            color = cs.surfaceContainerLow,
            modifier = m
        ) {
            Column(
                modifier = Modifier
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Timer card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Exam Timer", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                            val mins = remainingSeconds / 60
                            val secs = remainingSeconds % 60
                            Text(
                                text = "%02d:%02d".format(mins, secs),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (remainingSeconds <= 60) cs.error else cs.onSurface
                            )
                        }
                        Row {
                            IconButton(onClick = { timerRunning = !timerRunning }) {
                                Icon(
                                    if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (timerRunning) "Pause" else "Start"
                                )
                            }
                            IconButton(onClick = {
                                timerRunning = false
                                remainingSeconds = activePaper?.durationSeconds ?: 900
                            }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reset timer")
                            }
                        }
                    }
                }

                // Random Mock Generator
                val divs = if (subject == Subject.ANATOMY) listOf("B1", "B2") else listOf("Paper I", "Paper II")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    divs.forEach { d ->
                        FilterChip(
                            selected = selectedDivision == d,
                            onClick = { selectedDivision = d },
                            label = { Text(if (d == "B1") "Board I" else if (d == "B2") "Board II" else d) }
                        )
                    }
                }
                Button(
                    onClick = { generateRandomMock(selectedDivision) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Generate Random Mock")
                }

                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))

                // Official Sets List
                Text(
                    text = if (subject == Subject.ANATOMY) "Official K-80 Cards (${k80Cards.size})" else "Official SOE Sets (${soeSets.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.onSurface
                )

                if (isExpandedTablet) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (subject == Subject.ANATOMY) {
                            val list = k80Cards.filter { it.board == selectedDivision }
                            itemsIndexed(list, key = { _, c -> c.key }) { _, card ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = cs.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { loadOfficialK80Card(card) }
                                ) {
                                    Text(
                                        text = "${if (card.board == "B1") "Board I" else "Board II"} · Card ${card.cardNo}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        } else {
                            val list = soeSets.filter { it.paper == selectedDivision }.ifEmpty { soeSets }
                            itemsIndexed(list, key = { _, s -> s.id }) { _, set ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = cs.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { loadSoeSet(set) }
                                ) {
                                    Text(
                                        text = set.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Compact horizontal quick selector
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (subject == Subject.ANATOMY) {
                            val list = k80Cards.filter { it.board == selectedDivision }.take(12)
                            list.forEach { card ->
                                OutlinedButton(
                                    onClick = { loadOfficialK80Card(card) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("C${card.cardNo}")
                                }
                            }
                        } else {
                            val list = soeSets.filter { it.paper == selectedDivision }.ifEmpty { soeSets }.take(10)
                            list.forEach { set ->
                                OutlinedButton(
                                    onClick = { loadSoeSet(set) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("Set ${set.setNo}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val paperPane: @Composable (Modifier) -> Unit = { m ->
        val paper = activePaper
        if (paper == null) {
            Box(m, contentAlignment = Alignment.Center) {
                Text("Select or generate a mock paper", color = cs.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = m,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 820.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(paper.title, style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
                                Text(paper.subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            val allOpen = paper.prompts.isNotEmpty() && paper.prompts.all { revealedPrompts[it.key] == true }
                            FilledTonalButton(onClick = {
                                val next = !allOpen
                                paper.prompts.forEach { revealedPrompts[it.key] = next }
                            }) {
                                Icon(
                                    if (allOpen) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(6.dp))
                                Text(if (allOpen) "Hide All" else "Reveal All")
                            }
                        }
                    }
                }

                itemsIndexed(paper.prompts, key = { _, p -> p.key }) { _, prompt ->
                    val open = revealedPrompts[prompt.key] == true
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cs.surfaceContainerLow,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 820.dp)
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
                                Text(
                                    text = buildString {
                                        append(prompt.slotLabel)
                                        if (prompt.marks.isNotBlank()) append(" · ${prompt.marks}")
                                        if (prompt.cognitive.isNotBlank()) append(" · ${prompt.cognitive}")
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (prompt.linkedQuestion != null) {
                                    IconButton(
                                        onClick = { onOpenQuestionInBank(prompt.linkedQuestion) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = "Open in Bank",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = prompt.question,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.onSurface
                            )

                            if (prompt.tool.isNotBlank()) {
                                Text(
                                    text = prompt.tool,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }

                            FilledTonalButton(
                                onClick = { revealedPrompts[prompt.key] = !open }
                            ) {
                                Text(if (open) "Hide Answer" else "Reveal Answer")
                            }

                            AnimatedVisibility(visible = open) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                                    val linked = prompt.linkedQuestion
                                    when {
                                        linked != null -> {
                                            AnswerBlockRenderer(
                                                question = linked,
                                                highlights = snapshot.highlightsFor(linked.id),
                                                highlighter = highlighter,
                                                fontSizeSp = settings.answerFontSizeSp,
                                                readingFont = settings.readingFont,
                                                onFeedback = onFeedback
                                            )
                                        }
                                        prompt.fallbackHtml.isNotBlank() -> {
                                            val blocks = remember(prompt.key, prompt.fallbackHtml) {
                                                AnswerHtmlParser.parseHtml(prompt.fallbackHtml)
                                            }
                                            AnswerBlockListRenderer(
                                                itemId = prompt.key,
                                                subject = subject,
                                                blocks = blocks,
                                                highlights = snapshot.highlightsFor(prompt.key),
                                                highlighter = highlighter,
                                                fontSizeSp = settings.answerFontSizeSp,
                                                readingFont = settings.readingFont,
                                                onFeedback = onFeedback
                                            )
                                        }
                                        prompt.fallbackPoints.isNotEmpty() -> {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                prompt.fallbackPoints.forEach { pt ->
                                                    Text("• $pt", style = MaterialTheme.typography.bodyMedium)
                                                }
                                            }
                                        }
                                        else -> {
                                            Text(
                                                text = "No linked model answer for this slot.",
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

                if (paper.practicalNote.isNotBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.secondaryContainer.copy(alpha = 0.35f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 820.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Practical Station", style = MaterialTheme.typography.titleSmall, color = cs.primary)
                                Text(paper.practicalNote, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }

    if (isExpandedTablet) {
        Row(modifier = modifier.fillMaxSize()) {
            controlsPane(Modifier.width(340.dp).fillMaxHeight())
            VerticalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))
            paperPane(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            controlsPane(Modifier.fillMaxWidth())
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
            paperPane(Modifier.weight(1f).fillMaxWidth())
        }
    }
}
