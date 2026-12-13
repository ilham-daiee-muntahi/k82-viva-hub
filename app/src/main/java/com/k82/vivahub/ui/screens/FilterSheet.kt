package com.k82.vivahub.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.VivaQuestion
import com.k82.vivahub.ui.BankFilters
import com.k82.vivahub.ui.BankSort
import com.k82.vivahub.ui.BankStatusFilter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSheet(
    subject: Subject,
    allQuestions: List<VivaQuestion>,
    filters: BankFilters,
    onFiltersChange: (BankFilters) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cs = MaterialTheme.colorScheme

    val divisions = remember(subject) {
        when (subject) {
            Subject.ANATOMY -> listOf("ALL" to "All Boards", "B1" to "Board I", "B2" to "Board II")
            Subject.BIOCHEMISTRY, Subject.PHYSIOLOGY -> listOf("ALL" to "All Papers", "Paper I" to "Paper I", "Paper II" to "Paper II")
        }
    }

    val modules = remember(allQuestions, filters.division) {
        allQuestions
            .asSequence()
            .filter {
                filters.division == "ALL" ||
                    (subject == Subject.ANATOMY && it.board == filters.division) ||
                    (subject != Subject.ANATOMY && it.paper == filters.division)
            }
            .map { it.module }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
    }

    val subtopics = remember(allQuestions, filters.module) {
        if (filters.module == "ALL") emptyList()
        else allQuestions
            .asSequence()
            .filter { it.module == filters.module }
            .map { it.subtopic }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
    }

    val allTags = remember(allQuestions) {
        allQuestions.flatMap { it.tags }.distinct().sorted()
    }
    val allSources = remember(allQuestions) {
        allQuestions.flatMap { it.sources }.distinct().sorted()
    }
    val allExaminers = remember(allQuestions) {
        allQuestions.flatMap { it.examiners }.distinct().sorted()
    }
    val maxYield = remember(allQuestions) {
        allQuestions.maxOfOrNull { it.yieldScore }?.coerceAtLeast(10) ?: 25
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filter & Sort (${subject.title})",
                    style = MaterialTheme.typography.titleLarge,
                    color = cs.onSurface
                )
                TextButton(onClick = { onFiltersChange(BankFilters(query = filters.query)) }) {
                    Text("Reset all")
                }
            }

            // Sort
            SectionLabel("Sort order")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BankSort.entries.forEach { s ->
                    FilterChip(
                        selected = filters.sort == s,
                        onClick = { onFiltersChange(filters.copy(sort = s)) },
                        label = { Text(s.label) }
                    )
                }
            }

            // Status
            SectionLabel("Study status")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BankStatusFilter.entries.forEach { st ->
                    FilterChip(
                        selected = filters.status == st,
                        onClick = { onFiltersChange(filters.copy(status = st)) },
                        label = { Text(st.label) }
                    )
                }
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))

            // Division (Board / Paper)
            SectionLabel(if (subject == Subject.ANATOMY) "Board" else "Paper")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                divisions.forEach { (key, label) ->
                    FilterChip(
                        selected = filters.division == key,
                        onClick = { onFiltersChange(filters.copy(division = key, module = "ALL", subtopic = "ALL")) },
                        label = { Text(label) }
                    )
                }
            }

            // Module
            SectionLabel("Module / Card")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = filters.module == "ALL",
                    onClick = { onFiltersChange(filters.copy(module = "ALL", subtopic = "ALL")) },
                    label = { Text("All modules") }
                )
                modules.forEach { mod ->
                    FilterChip(
                        selected = filters.module == mod,
                        onClick = { onFiltersChange(filters.copy(module = mod, subtopic = "ALL")) },
                        label = { Text(mod) }
                    )
                }
            }

            // Subtopic (shown when module selected)
            if (subtopics.isNotEmpty()) {
                SectionLabel("Subtopic")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = filters.subtopic == "ALL",
                        onClick = { onFiltersChange(filters.copy(subtopic = "ALL")) },
                        label = { Text("All subtopics") }
                    )
                    subtopics.forEach { sub ->
                        FilterChip(
                            selected = filters.subtopic == sub,
                            onClick = { onFiltersChange(filters.copy(subtopic = sub)) },
                            label = { Text(sub) }
                        )
                    }
                }
            }

            // Tags
            if (allTags.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("Tags")
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (filters.tagAndMode) "Match ALL" else "Match ANY",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant
                        )
                        Switch(
                            checked = filters.tagAndMode,
                            onCheckedChange = { onFiltersChange(filters.copy(tagAndMode = it)) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allTags.forEach { tag ->
                        val selected = tag in filters.tags
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = if (selected) filters.tags - tag else filters.tags + tag
                                onFiltersChange(filters.copy(tags = next))
                            },
                            label = { Text(tag) }
                        )
                    }
                }
            }

            // Sources
            if (allSources.isNotEmpty()) {
                SectionLabel("Sources")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allSources.forEach { src ->
                        val selected = src in filters.sources
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = if (selected) filters.sources - src else filters.sources + src
                                onFiltersChange(filters.copy(sources = next))
                            },
                            label = { Text(src) }
                        )
                    }
                }
            }

            // Examiners
            if (allExaminers.isNotEmpty()) {
                SectionLabel("Examiners")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allExaminers.forEach { ex ->
                        val selected = ex in filters.examiners
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = if (selected) filters.examiners - ex else filters.examiners + ex
                                onFiltersChange(filters.copy(examiners = next))
                            },
                            label = { Text(ex) }
                        )
                    }
                }
            }

            // Cognitive Level & Minimum Yield
            SectionLabel("Cognitive level")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "Any", "R" to "Recall (R)", "U" to "Understanding (U)", "P" to "Problem (P)").forEach { (k, lbl) ->
                    FilterChip(
                        selected = filters.cognitive == k,
                        onClick = { onFiltersChange(filters.copy(cognitive = k)) },
                        label = { Text(lbl) }
                    )
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionLabel("Minimum yield score")
                    Text(
                        text = if (filters.minYield == 0) "Any" else "${filters.minYield}+",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.primary
                    )
                }
                Slider(
                    value = filters.minYield.toFloat(),
                    onValueChange = { onFiltersChange(filters.copy(minYield = it.roundToInt())) },
                    valueRange = 0f..maxYield.toFloat()
                )
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface
    )
}
