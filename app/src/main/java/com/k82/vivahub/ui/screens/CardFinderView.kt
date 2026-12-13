package com.k82.vivahub.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.UiSettings
import com.k82.vivahub.model.VivaQuestion
import com.k82.vivahub.ui.components.AnswerBlockRenderer
import com.k82.vivahub.ui.components.HighlighterController

@Composable
fun CardFinderView(
    isExpandedTablet: Boolean,
    k80Cards: List<K80Card>,
    anatomyQuestions: List<VivaQuestion>,
    snapshot: StudyStateSnapshot,
    settings: UiSettings,
    highlighter: HighlighterController,
    onOpenInMock: (K80Card) -> Unit,
    onOpenInBank: (VivaQuestion) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val itemById = remember(anatomyQuestions) { anatomyQuestions.associateBy { it.id } }

    var boardFilter by remember { mutableStateOf("ALL") }
    var query by remember { mutableStateOf("") }
    var selectedKey by remember { mutableStateOf<String?>(null) }
    var showCompactCard by remember { mutableStateOf(false) }

    val filteredCards = remember(k80Cards, boardFilter, query) {
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        k80Cards.filter { c ->
            if (boardFilter != "ALL" && c.board != boardFilter) return@filter false
            if (tokens.isNotEmpty() && !tokens.all { c.searchBlob.contains(it) }) return@filter false
            true
        }
    }

    LaunchedEffect(isExpandedTablet, filteredCards.firstOrNull()?.key) {
        if (isExpandedTablet && selectedKey == null && filteredCards.isNotEmpty()) {
            selectedKey = filteredCards.first().key
        }
    }

    val selectedIndex = filteredCards.indexOfFirst { it.key == selectedKey }
    val selectedCard = if (selectedIndex >= 0) filteredCards[selectedIndex] else k80Cards.firstOrNull { it.key == selectedKey }

    val listPane: @Composable (Modifier) -> Unit = { m ->
        Column(modifier = m.fillMaxHeight()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search K-80 cards, topics, practicals…") },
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL" to "All (${k80Cards.size})", "B1" to "Board I", "B2" to "Board II").forEach { (k, lbl) ->
                        FilterChip(
                            selected = boardFilter == k,
                            onClick = { boardFilter = k },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredCards, key = { it.key }) { card ->
                    val isSel = isExpandedTablet && selectedCard?.key == card.key
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSel) cs.primaryContainer.copy(alpha = 0.45f) else cs.surfaceContainerLow,
                        border = BorderStroke(
                            if (isSel) 1.5.dp else 1.dp,
                            if (isSel) cs.primary else cs.outlineVariant.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedKey = card.key
                                showCompactCard = true
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${if (card.board == "B1") "Board I" else "Board II"} · Card ${card.cardNo}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.primary
                            )
                            val preview = card.oralItems.firstOrNull()?.question ?: ""
                            if (preview.isNotBlank()) {
                                Text(
                                    text = preview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val detailPane: @Composable (K80Card, Modifier) -> Unit = { card, m ->
        val expandedAnswers = remember(card.key) { mutableStateMapOf<Int, Boolean>() }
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!isExpandedTablet) {
                                IconButton(onClick = { showCompactCard = false }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                                }
                            }
                            Text(
                                text = "${if (card.board == "B1") "Board I" else "Board II"} · Card ${card.cardNo}",
                                style = MaterialTheme.typography.titleLarge,
                                color = cs.onSurface
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (selectedIndex > 0) selectedKey = filteredCards[selectedIndex - 1].key },
                                enabled = selectedIndex > 0
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous card")
                            }
                            IconButton(
                                onClick = { if (selectedIndex in 0 until filteredCards.lastIndex) selectedKey = filteredCards[selectedIndex + 1].key },
                                enabled = selectedIndex in 0 until filteredCards.lastIndex
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next card")
                            }
                            FilledTonalButton(onClick = { onOpenInMock(card) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Mock")
                            }
                        }
                    }
                }
            }

            item {
                val p = card.practical
                val hasPrac = listOf(p.dissection, p.drawing, p.pointing, p.xray, p.ctMri, p.figure).any { it.isNotBlank() } ||
                    card.practicalItems.isNotEmpty()
                if (hasPrac) {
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
                            if (p.dissection.isNotBlank()) Text("Dissection: ${p.dissection}", style = MaterialTheme.typography.bodyMedium)
                            if (p.drawing.isNotBlank()) Text("Drawing: ${p.drawing}", style = MaterialTheme.typography.bodyMedium)
                            if (p.pointing.isNotBlank()) Text("Pointing: ${p.pointing}", style = MaterialTheme.typography.bodyMedium)
                            if (p.xray.isNotBlank()) Text("X-ray: ${p.xray}", style = MaterialTheme.typography.bodyMedium)
                            if (p.ctMri.isNotBlank()) Text("CT/MRI: ${p.ctMri}", style = MaterialTheme.typography.bodyMedium)
                            if (p.figure.isNotBlank()) Text("Figure: ${p.figure}", style = MaterialTheme.typography.bodyMedium)
                            card.practicalItems.forEach { pi ->
                                Text("• $pi", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            items(card.oralItems.indices.toList(), key = { "${card.key}_$it" }) { idx ->
                val oi = card.oralItems[idx]
                val linked = oi.itemId?.let { itemById[it] }
                val open = expandedAnswers[idx] == true

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 820.dp)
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
                                text = buildString {
                                    append(oi.slot.ifBlank { "Oral ${idx + 1}" })
                                    if (oi.marks.isNotBlank()) append(" · ${oi.marks}")
                                    if (oi.cognitive.isNotBlank()) append(" · ${oi.cognitive}")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.primary,
                                modifier = Modifier.weight(1f)
                            )
                            if (linked != null) {
                                IconButton(
                                    onClick = { onOpenInBank(linked) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open in Bank", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Text(
                            text = oi.question,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = cs.onSurface
                        )
                        if (oi.tool.isNotBlank()) {
                            Text("Specimen / Tool: ${oi.tool}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        if (linked != null) {
                            FilledTonalButton(onClick = { expandedAnswers[idx] = !open }) {
                                Text(if (open) "Hide Answer" else "Show Answer (${linked.id})")
                            }
                            AnimatedVisibility(visible = open) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                                    AnswerBlockRenderer(
                                        question = linked,
                                        highlights = snapshot.highlightsFor(linked.id),
                                        highlighter = highlighter,
                                        fontSizeSp = settings.answerFontSizeSp,
                                        readingFont = settings.readingFont,
                                        onFeedback = onFeedback
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (!isExpandedTablet && showCompactCard && selectedCard != null) {
        BackHandler { showCompactCard = false }
        detailPane(selectedCard, modifier.fillMaxSize())
        return
    }

    if (isExpandedTablet) {
        Row(modifier = modifier.fillMaxSize()) {
            listPane(Modifier.width(360.dp))
            VerticalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))
            if (selectedCard != null) {
                detailPane(selectedCard, Modifier.weight(1f).fillMaxHeight())
            } else {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Text("Select a K-80 card", color = cs.onSurfaceVariant)
                }
            }
        }
    } else {
        listPane(modifier.fillMaxSize())
    }
}
