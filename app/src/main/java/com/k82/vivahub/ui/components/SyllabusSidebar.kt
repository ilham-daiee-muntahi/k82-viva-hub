package com.k82.vivahub.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.k82.vivahub.model.StudyProgress
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.SubjectSummaryManifest
import com.k82.vivahub.model.VivaQuestion
import com.k82.vivahub.ui.BankFilters

private val BIOCHEM_PAPER_CARDS = mapOf(
    "Paper I" to setOf(
        "Card 1: Biophysics & Biomolecules",
        "Card 3: Digestion, Absorption, Bioenergetics & Metabolism",
        "Card 6: Fundamentals of Molecular Biology & Genetics"
    ),
    "Paper II" to setOf(
        "Card 2: Food, Nutrition & Vitamins",
        "Card 4: Renal Biochemistry, Body Fluid, Electrolytes & Acid-Base Balance",
        "Card 5: Clinical Biochemistry & Clinical Endocrinology"
    )
)

@Composable
fun SyllabusSidebar(
    subject: Subject,
    manifest: SubjectSummaryManifest?,
    questions: List<VivaQuestion>,
    filters: BankFilters,
    snapshot: StudyStateSnapshot,
    showMobileClose: Boolean,
    onCloseMobile: () -> Unit,
    onSelectDivision: (String) -> Unit,
    onSelectModule: (String) -> Unit,
    onSelectSubtopic: (module: String, subtopic: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val expandedModules = remember(subject) { mutableStateMapOf<String, Boolean>() }

    // Filter questions by division for sidebar counts when Board/Paper is toggled
    val scopedByDivision = remember(questions, filters.division, subject) {
        if (filters.division == "ALL") questions
        else questions.filter {
            if (subject == Subject.ANATOMY) it.board == filters.division else it.paper == filters.division
        }
    }

    val totalCount = scopedByDivision.size.takeIf { it > 0 } ?: (manifest?.totalEntries ?: 0)
    val masteredCount = remember(scopedByDivision, snapshot) {
        scopedByDivision.count { snapshot.progressFor(it.id) == StudyProgress.MASTERED }
    }
    val revisionCount = remember(scopedByDivision, snapshot) {
        scopedByDivision.count { snapshot.progressFor(it.id) == StudyProgress.REVISION }
    }
    val bookmarkedCount = remember(scopedByDivision, snapshot) {
        scopedByDivision.count { snapshot.isBookmarked(it.id) }
    }
    val pct = if (totalCount > 0) (masteredCount * 100f / totalCount).toInt() else 0

    // Anatomy B1/B2 sub-stats
    val b1Total = remember(questions) { if (subject == Subject.ANATOMY) questions.count { it.board == "B1" } else 0 }
    val b1Mast = remember(questions, snapshot) { if (subject == Subject.ANATOMY) questions.count { it.board == "B1" && snapshot.isMastered(it.id) } else 0 }
    val b2Total = remember(questions) { if (subject == Subject.ANATOMY) questions.count { it.board == "B2" } else 0 }
    val b2Mast = remember(questions, snapshot) { if (subject == Subject.ANATOMY) questions.count { it.board == "B2" && snapshot.isMastered(it.id) } else 0 }

    val visibleModules = remember(manifest, questions, filters.division, subject) {
        val rawMods = when {
            subject == Subject.ANATOMY && filters.division != "ALL" ->
                manifest?.anatomyBoards?.get(filters.division)?.modules
                    ?: questions.filter { it.board == filters.division }.map { it.module }.distinct()
            subject == Subject.BIOCHEMISTRY && filters.division != "ALL" ->
                (manifest?.modules ?: questions.map { it.module }.distinct()).filter { mod ->
                    mod in (BIOCHEM_PAPER_CARDS[filters.division].orEmpty()) || mod.contains("Practical", ignoreCase = true)
                }
            subject == Subject.PHYSIOLOGY && filters.division != "ALL" -> {
                val paperMods = questions.filter { it.paper == filters.division }.map { it.module }.toSet()
                (manifest?.modules ?: questions.map { it.module }.distinct()).filter { it in paperMods }
            }
            else -> manifest?.modules ?: questions.map { it.module }.distinct()
        }
        rawMods
    }

    val subtopicsByModule = remember(scopedByDivision) {
        val map = linkedMapOf<String, LinkedHashMap<String, Int>>()
        for (q in scopedByDivision) {
            if (q.module.isBlank()) continue
            val subMap = map.getOrPut(q.module) { linkedMapOf() }
            if (q.subtopic.isNotBlank()) {
                subMap[q.subtopic] = (subMap[q.subtopic] ?: 0) + 1
            }
        }
        map
    }

    Surface(
        color = cs.surfaceContainerLow,
        modifier = modifier.fillMaxHeight()
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            if (showMobileClose) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Syllabus Cards",
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface
                    )
                    IconButton(onClick = onCloseMobile) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close sidebar")
                    }
                }
                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Board / Paper Switcher inside Sidebar
                item {
                    val divOptions = if (subject == Subject.ANATOMY) {
                        listOf("ALL" to "All Boards", "B1" to "Board I", "B2" to "Board II")
                    } else {
                        listOf("ALL" to "All", "Paper I" to "Paper I", "Paper II" to "Paper II")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        divOptions.forEach { (key, lbl) ->
                            FilterChip(
                                selected = filters.division == key,
                                onClick = { onSelectDivision(key) },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Mastery Progress Box
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cs.surfaceContainer,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${subject.title} Mastery",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = cs.onSurface
                                )
                                Text(
                                    text = "$masteredCount / $totalCount ($pct%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { if (totalCount > 0) masteredCount.toFloat() / totalCount else 0f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp),
                                color = cs.primary,
                                trackColor = cs.surfaceContainerHighest
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "$revisionCount revision",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                                Text(
                                    text = "$bookmarkedCount bookmarked",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            if (subject == Subject.ANATOMY && b1Total > 0 && b2Total > 0) {
                                Text(
                                    text = "B1: $b1Mast/$b1Total (${b1Mast * 100 / b1Total}%) · B2: $b2Mast/$b2Total (${b2Mast * 100 / b2Total}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = if (subject == Subject.ANATOMY) "MODULES & TOPICS" else "SYLLABUS CARDS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                    )
                }

                // All Modules row
                item {
                    val allSelected = filters.module == "ALL" && filters.subtopic == "ALL"
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (allSelected) cs.primaryContainer.copy(alpha = 0.55f) else cs.surfaceContainerLowest,
                        border = BorderStroke(
                            1.dp,
                            if (allSelected) cs.primary else cs.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectModule("ALL")
                                if (showMobileClose) onCloseMobile()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "All Cards / Modules",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = cs.onSurface
                            )
                            Text(
                                text = "$totalCount",
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.primary
                            )
                        }
                    }
                }

                // Module & Subtopic Collapsible Tree
                items(visibleModules, key = { it }) { modName ->
                    val modQs = scopedByDivision.filter { it.module == modName }
                    val modCount = modQs.size.takeIf { it > 0 } ?: (manifest?.moduleCounts?.get(modName) ?: 0)
                    val modMastered = modQs.count { snapshot.isMastered(it.id) }
                    val modSelected = filters.module == modName && filters.subtopic == "ALL"
                    val isModExpanded = expandedModules[modName] ?: (filters.module == modName)
                    val subMap = subtopicsByModule[modName].orEmpty()

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (modSelected) cs.primaryContainer.copy(alpha = 0.45f) else cs.surfaceContainerLowest,
                        border = BorderStroke(
                            1.dp,
                            if (modSelected) cs.primary else cs.outlineVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectModule(modName)
                                        expandedModules[modName] = true
                                        if (showMobileClose) onCloseMobile()
                                    }
                                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = modName,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (filters.module == modName) cs.primary else cs.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$modMastered/$modCount mastered",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                                if (subMap.isNotEmpty()) {
                                    IconButton(
                                        onClick = { expandedModules[modName] = !isModExpanded },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            if (isModExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = "Expand subtopics",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = isModExpanded && subMap.isNotEmpty()) {
                                Column(
                                    modifier = Modifier.padding(start = 10.dp, end = 8.dp, bottom = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    subMap.forEach { (subName, subCount) ->
                                        val subSelected = filters.module == modName && filters.subtopic == subName
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (subSelected) cs.primaryContainer else cs.surfaceContainerLow,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onSelectSubtopic(modName, subName)
                                                    if (showMobileClose) onCloseMobile()
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = subName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (subSelected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "$subCount",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.primary,
                                                    modifier = Modifier.padding(start = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
