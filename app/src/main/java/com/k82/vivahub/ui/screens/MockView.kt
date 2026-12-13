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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.k82.vivahub.ui.components.HighlightableText
import com.k82.vivahub.ui.components.HighlighterController
import com.k82.vivahub.ui.components.RichText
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
fun MockView(
    isTablet: Boolean,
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
    var remainingSeconds by remember { mutableIntStateOf(900) }
    var timerRunning by remember { mutableStateOf(false) }
    var showRealSetPicker by remember { mutableStateOf(false) }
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
                key = sq.linkedId ?: "${set.id}_Q${sq.qNo}",
                slotLabel = "Q${sq.qNo}" + if (sq.module.isNotBlank()) " · ${sq.module}" else "",
                question = sq.question,
                marks = if (sq.marks.isNotBlank()) sq.marks else "5",
                cognitive = sq.cognitive.ifBlank { "R" },
                tool = sq.subtopic,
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
            subtitle = "${set.paper} · Total Marks: ${set.totalMarks} · Time: ${set.timeMinutes} minutes",
            durationSeconds = dur,
            prompts = prompts
        )
        remainingSeconds = dur
        timerRunning = false
        revealedPrompts.clear()
    }

    fun generateRandomBiochemSoe(paper: String) {
        val plan = if (paper == "Paper I") {
            listOf(
                "Card 1: Biophysics & Biomolecules" to 3,
                "Card 3: Digestion, Absorption, Bioenergetics & Metabolism" to 4,
                "Card 6: Fundamentals of Molecular Biology & Genetics" to 3
            )
        } else {
            listOf(
                "Card 2: Food, Nutrition & Vitamins" to 3,
                "Card 4: Renal Biochemistry, Body Fluid, Electrolytes & Acid-Base Balance" to 4,
                "Card 5: Clinical Biochemistry & Clinical Endocrinology" to 3
            )
        }
        val picked = mutableListOf<VivaQuestion>()
        for ((mod, quota) in plan) {
            val allMod = questions.filter { it.module == mod }
            val withAns = allMod.filter { it.answerHtml.isNotBlank() }
            val pool = if (withAns.size >= quota) withAns else allMod
            picked.addAll(pool.shuffled().take(quota))
        }
        val prompts = picked.mapIndexed { idx, it ->
            MockExamPrompt(
                key = it.id,
                slotLabel = "Q${idx + 1} · ${it.module}",
                question = it.question,
                marks = "5",
                cognitive = it.cognitiveLevels.joinToString("/").ifBlank { if (idx >= 8) "A" else "R/U" },
                tool = it.subtopic,
                linkedQuestion = it,
                crossQuestions = it.crossQuestions.take(4),
                refs = it.refs
            )
        }
        activePaper = ActiveMockPaper(
            title = "Randomized $paper Mock SOE Card",
            subtitle = "10 Questions × 5 Marks = 50 Marks · 15 Minutes (balanced across cards)",
            durationSeconds = 900,
            prompts = prompts
        )
        remainingSeconds = 900
        timerRunning = false
        revealedPrompts.clear()
    }

    fun generateRandomPhysioSoe(paper: String) {
        val plan = if (paper == "Paper I") {
            listOf(
                "Card 1: Cellular Physiology & Blood" to 3,
                "Card 2: Cardiovascular Physiology" to 3,
                "Card 3: Respiratory Physiology" to 2,
                "Card 4: Gastrointestinal Physiology & Renal Physiology" to 2
            )
        } else {
            listOf(
                "Card 4: Gastrointestinal Physiology & Renal Physiology" to 2,
                "Card 5: Endocrine Physiology" to 3,
                "Card 6: Physiology of Reproduction" to 2,
                "Card 7: Neurophysiology & Special Senses" to 3
            )
        }
        val picked = mutableListOf<VivaQuestion>()
        for ((mod, quota) in plan) {
            val allMod = questions.filter { it.module == mod && it.paper == paper }
            val withAns = allMod.filter { it.answerHtml.isNotBlank() }
            val pool = if (withAns.size >= quota) withAns else allMod
            picked.addAll(pool.shuffled().take(quota))
        }
        val cogMap = listOf("R", "R", "U", "U", "U", "A", "A", "A", "E", "E")
        val prompts = picked.mapIndexed { idx, it ->
            MockExamPrompt(
                key = it.id,
                slotLabel = "Q${idx + 1} · ${it.module}",
                question = it.question,
                marks = "5",
                cognitive = cogMap[idx % cogMap.size],
                tool = it.subtopic,
                linkedQuestion = it,
                crossQuestions = it.crossQuestions.take(4),
                refs = it.refs
            )
        }
        activePaper = ActiveMockPaper(
            title = "Randomized $paper Mock SOE Card",
            subtitle = "10 Questions × 5 Marks = 50 Marks · 15 Minutes",
            durationSeconds = 900,
            prompts = prompts
        )
        remainingSeconds = 900
        timerRunning = false
        revealedPrompts.clear()
    }

    fun generateRandomAnatomyMock(board: String) {
        val pool = questions.filter { it.board == board }.ifEmpty { questions }
        val picked = pool.shuffled().take(5)
        val prompts = picked.mapIndexed { idx, it ->
            MockExamPrompt(
                key = it.id,
                slotLabel = "Slot ${idx + 1} · ${it.module}",
                question = it.question,
                marks = it.marks.firstOrNull() ?: "",
                cognitive = it.cognitiveLevels.joinToString("/"),
                tool = it.tools.joinToString(", "),
                linkedQuestion = it,
                crossQuestions = it.crossQuestions.take(4),
                refs = it.refs
            )
        }
        activePaper = ActiveMockPaper(
            title = "Randomized ${if (board == "B1") "Board I" else "Board II"} Mock Viva",
            subtitle = "5 Questions · 15 Minutes simulation",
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
            when {
                subject == Subject.ANATOMY && k80Cards.isNotEmpty() -> loadOfficialK80Card(k80Cards.first())
                subject.supportsSoeSets && soeSets.isNotEmpty() -> loadSoeSet(soeSets.first())
                questions.isNotEmpty() -> {
                    when (subject) {
                        Subject.ANATOMY -> generateRandomAnatomyMock("B1")
                        Subject.BIOCHEMISTRY -> generateRandomBiochemSoe("Paper I")
                        Subject.PHYSIOLOGY -> generateRandomPhysioSoe("Paper I")
                    }
                }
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = if (isTablet) 20.dp else 12.dp,
            vertical = 12.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Control Panel Card (matches website sim-controls panel)
        item(key = "mock_controls") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1040.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (subject == Subject.ANATOMY) {
                                Button(onClick = { generateRandomAnatomyMock("B1") }) {
                                    Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Random Board I")
                                }
                                Button(onClick = { generateRandomAnatomyMock("B2") }) {
                                    Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Random Board II")
                                }
                                OutlinedButton(onClick = { showRealSetPicker = true }) {
                                    Text("Official K-80 Cards (${k80Cards.size})")
                                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                                }
                            } else {
                                Button(onClick = {
                                    if (subject == Subject.BIOCHEMISTRY) generateRandomBiochemSoe("Paper I")
                                    else generateRandomPhysioSoe("Paper I")
                                }) {
                                    Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Random Paper I SOE (50m)")
                                }
                                Button(onClick = {
                                    if (subject == Subject.BIOCHEMISTRY) generateRandomBiochemSoe("Paper II")
                                    else generateRandomPhysioSoe("Paper II")
                                }) {
                                    Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Random Paper II SOE (50m)")
                                }
                                OutlinedButton(onClick = { showRealSetPicker = true }) {
                                    Text("Official Sets (${soeSets.size})")
                                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                                }
                            }
                        }

                        // Countdown Timer Box
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = cs.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.padding(start = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val mins = remainingSeconds / 60
                                val secs = remainingSeconds % 60
                                Text(
                                    text = "%02d:%02d".format(mins, secs),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (remainingSeconds <= 60) cs.error else cs.onPrimaryContainer
                                )
                                IconButton(
                                    onClick = { timerRunning = !timerRunning },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (timerRunning) "Pause" else "Start",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        timerRunning = false
                                        remainingSeconds = activePaper?.durationSeconds ?: 900
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    activePaper?.let { p ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                                Text(p.subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            val allOpen = p.prompts.isNotEmpty() && p.prompts.all { revealedPrompts[it.key] == true }
                            FilledTonalButton(onClick = {
                                val next = !allOpen
                                p.prompts.forEach { revealedPrompts[it.key] = next }
                            }) {
                                Icon(
                                    if (allOpen) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.size(6.dp))
                                Text(if (allOpen) "Hide All" else "Reveal All")
                            }
                        }
                    }
                }
            }
        }

        val paper = activePaper
        if (paper != null) {
            itemsIndexed(paper.prompts, key = { _, p -> p.key }) { _, prompt ->
                val open = revealedPrompts[prompt.key] == true
                val highlights = snapshot.highlightsFor(prompt.key)

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 1040.dp)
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
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(shape = RoundedCornerShape(999.dp), color = cs.primaryContainer) {
                                    Text(
                                        text = prompt.slotLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (prompt.cognitive.isNotBlank()) {
                                    Surface(shape = RoundedCornerShape(999.dp), color = cs.surfaceContainerHigh) {
                                        Text(
                                            text = prompt.cognitive,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                if (prompt.marks.isNotBlank()) {
                                    Surface(shape = RoundedCornerShape(999.dp), color = cs.secondaryContainer) {
                                        Text(
                                            text = "${prompt.marks}m",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            if (prompt.linkedQuestion != null) {
                                IconButton(
                                    onClick = { onOpenQuestionInBank(prompt.linkedQuestion) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open in Bank", modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        HighlightableText(
                            itemId = prompt.key,
                            subject = subject,
                            scope = "q",
                            richText = RichText(prompt.question),
                            highlights = highlights,
                            highlighter = highlighter,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, color = cs.onSurface),
                            onActionFeedback = onFeedback
                        )

                        if (prompt.tool.isNotBlank()) {
                            Text(prompt.tool, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }

                        FilledTonalButton(onClick = { revealedPrompts[prompt.key] = !open }) {
                            Text(
                                if (open) "Hide Viva Answer"
                                else "Reveal Viva Answer${prompt.linkedQuestion?.let { " (${it.id})" } ?: ""}"
                            )
                        }

                        AnimatedVisibility(visible = open) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                                val linked = prompt.linkedQuestion
                                when {
                                    prompt.fallbackHtml.isNotBlank() -> {
                                        val blocks = remember(prompt.key, prompt.fallbackHtml) {
                                            AnswerHtmlParser.parseHtml(prompt.fallbackHtml)
                                        }
                                        AnswerBlockListRenderer(
                                            itemId = prompt.key,
                                            subject = subject,
                                            blocks = blocks,
                                            highlights = highlights,
                                            highlighter = highlighter,
                                            fontSizeSp = settings.answerFontSizeSp,
                                            readingFont = settings.readingFont,
                                            onFeedback = onFeedback
                                        )
                                    }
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
                                    prompt.fallbackPoints.isNotEmpty() -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            prompt.fallbackPoints.forEach { pt ->
                                                Text("• $pt", style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                    }
                                }

                                val cqs = prompt.crossQuestions.ifEmpty { linked?.crossQuestions.orEmpty() }
                                if (cqs.isNotEmpty()) {
                                    Text("Follow-up Cross-Questions:", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                                    cqs.forEachIndexed { idx, cq ->
                                        Text("${idx + 1}. $cq", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    }
                                }

                                val refs = prompt.refs.ifEmpty { linked?.refs.orEmpty() }
                                if (refs.isNotEmpty()) {
                                    Text("Ref: ${refs.joinToString(" | ")}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            if (paper.practicalNote.isNotBlank()) {
                item(key = "mock_practical") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cs.secondaryContainer.copy(alpha = 0.35f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 1040.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Practical Station", style = MaterialTheme.typography.titleSmall, color = cs.primary)
                            Text(paper.practicalNote, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }

    if (showRealSetPicker) {
        OfficialSetPickerDialog(
            subject = subject,
            k80Cards = k80Cards,
            soeSets = soeSets,
            onPickK80 = {
                showRealSetPicker = false
                loadOfficialK80Card(it)
            },
            onPickSoe = {
                showRealSetPicker = false
                loadSoeSet(it)
            },
            onDismiss = { showRealSetPicker = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfficialSetPickerDialog(
    subject: Subject,
    k80Cards: List<K80Card>,
    soeSets: List<SoeSet>,
    onPickK80: (K80Card) -> Unit,
    onPickSoe: (SoeSet) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var groupFilter by remember { mutableStateOf("ALL") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (subject == Subject.ANATOMY) "Select Official K-80 Card (${k80Cards.size})"
                else "Select Official SOE / Oral Set (${soeSets.size})"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Filter by number or title…") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth()
                )
                val groups = if (subject == Subject.ANATOMY) {
                    listOf("ALL", "B1", "B2")
                } else if (subject == Subject.BIOCHEMISTRY) {
                    listOf("ALL", "Paper I", "Paper II", "Oral P-01", "Oral P-02")
                } else {
                    listOf("ALL", "Paper I", "Paper II")
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    groups.forEach { g ->
                        FilterChip(
                            selected = groupFilter == g,
                            onClick = { groupFilter = g },
                            label = { Text(g, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                LazyColumn(modifier = Modifier.height(340.dp)) {
                    if (subject == Subject.ANATOMY) {
                        val filtered = k80Cards.filter {
                            (groupFilter == "ALL" || it.board == groupFilter) &&
                                (search.isBlank() || it.key.contains(search, ignoreCase = true) || "card ${it.cardNo}".contains(search, ignoreCase = true))
                        }
                        items(filtered, key = { it.key }) { card ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPickK80(card) }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text(
                                    "${if (card.board == "B1") "Board I" else "Board II"} — Card ${card.cardNo}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    card.oralItems.firstOrNull()?.question ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            HorizontalDivider()
                        }
                    } else {
                        val filtered = soeSets.filter {
                            (groupFilter == "ALL" || it.paper == groupFilter) &&
                                (search.isBlank() || it.title.contains(search, ignoreCase = true) || it.id.contains(search, ignoreCase = true))
                        }
                        items(filtered, key = { it.id }) { set ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPickSoe(set) }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text(set.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${set.paper} · ${set.totalMarks} marks · ${set.timeMinutes} min",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
