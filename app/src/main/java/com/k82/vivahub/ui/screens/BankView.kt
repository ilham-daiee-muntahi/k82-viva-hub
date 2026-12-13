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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.k82.vivahub.data.SrsEngine
import com.k82.vivahub.model.CardDensity
import com.k82.vivahub.model.ReadingFont
import com.k82.vivahub.model.StudyProgress
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.UiSettings
import com.k82.vivahub.model.VivaQuestion
import com.k82.vivahub.ui.BankFilters
import com.k82.vivahub.ui.BankSort
import com.k82.vivahub.ui.BankStatusFilter
import com.k82.vivahub.ui.components.AnswerBlockRenderer
import com.k82.vivahub.ui.components.HighlightableText
import com.k82.vivahub.ui.components.HighlighterController
import com.k82.vivahub.ui.components.HighlighterDock
import com.k82.vivahub.ui.components.RichText
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BankView(
    isTablet: Boolean,
    subject: Subject,
    allQuestions: List<VivaQuestion>,
    filteredQuestions: List<VivaQuestion>,
    isLoading: Boolean,
    filters: BankFilters,
    expandedIds: Set<String>,
    pendingScrollId: String?,
    onClearPendingScroll: () -> Unit,
    snapshot: StudyStateSnapshot,
    settings: UiSettings,
    highlighter: HighlighterController,
    onFiltersChange: (BankFilters) -> Unit,
    onToggleTag: (String) -> Unit,
    onToggleExaminer: (String) -> Unit,
    onToggleSource: (String) -> Unit,
    onToggleExpand: (String) -> Unit,
    onSetExpandAll: (Boolean) -> Unit,
    onToggleMastered: (VivaQuestion) -> Unit,
    onToggleRevision: (VivaQuestion) -> Unit,
    onToggleBookmark: (VivaQuestion) -> Unit,
    onSaveNote: (VivaQuestion, String) -> Unit,
    onNoteFocusChanged: (Boolean) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var mobileFiltersOpen by remember { mutableStateOf(false) }
    var showExaminerDialog by remember { mutableStateOf(false) }
    var showSourceDialog by remember { mutableStateOf(false) }

    val availableTags = remember(subject, allQuestions) {
        when (subject) {
            Subject.ANATOMY -> listOf("Gross Anatomy", "Clinical", "Embryology", "Histology", "Cell Biology", "General Anatomy", "Figure", "Practical", "Viva Thread")
            Subject.BIOCHEMISTRY -> listOf("Slide", "Clinical", "Pathway", "Formula/Values", "Practical/OSPE", "Viva Thread", "Examiner Bank")
            Subject.PHYSIOLOGY -> listOf("Slide", "Clinical", "Mechanism/Pathway", "Values/Graph", "Practical", "Viva Thread", "Examiner Bank")
        }
    }
    val allExaminers = remember(allQuestions) {
        allQuestions.flatMap { it.examiners }.distinct().sorted()
    }
    val allSources = remember(allQuestions) {
        allQuestions.flatMap { it.sources }.distinct().sorted()
    }

    LaunchedEffect(pendingScrollId, filteredQuestions) {
        if (pendingScrollId != null) {
            val idx = filteredQuestions.indexOfFirst { it.id == pendingScrollId }
            if (idx >= 0) {
                listState.animateScrollToItem(idx + 2) // +2 for filter bar & results bar
            }
            onClearPendingScroll()
        }
    }

    val showBackToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 3 }
    }
    val allExpanded = filteredQuestions.isNotEmpty() && filteredQuestions.take(30).all { it.id in expandedIds }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = if (isTablet) 20.dp else 12.dp,
                end = if (isTablet) 20.dp else 12.dp,
                top = 12.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (settings.cardDensity == CardDensity.COMPACT) 8.dp else 12.dp)
        ) {
            // 1. INLINE FILTER BAR
            item(key = "filter_bar") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!isTablet) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(onClick = { mobileFiltersOpen = !mobileFiltersOpen }) {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Filters")
                                    if (filters.activeFilterCount > 0) {
                                        Spacer(Modifier.size(6.dp))
                                        Badge { Text("${filters.activeFilterCount}") }
                                    }
                                }
                                if (filters.activeFilterCount > 0) {
                                    TextButton(onClick = { onFiltersChange(BankFilters()) }) {
                                        Text("Reset")
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = isTablet || mobileFiltersOpen) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                // Row 1: Paper/Board Toggle + Tag Chips
                                val divs = when (subject) {
                                    Subject.ANATOMY -> listOf("ALL" to "All Boards", "B1" to "Board I", "B2" to "Board II")
                                    Subject.BIOCHEMISTRY -> listOf("ALL" to "All Papers", "Paper I" to "Paper I (Cards 1, 3, 6)", "Paper II" to "Paper II (Cards 2, 4, 5)")
                                    Subject.PHYSIOLOGY -> listOf("ALL" to "All Papers", "Paper I" to "Paper I (1–3, 4 GIT)", "Paper II" to "Paper II (4 Renal, 5–7)")
                                }
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    items(divs) { (key, lbl) ->
                                        FilterChip(
                                            selected = filters.division == key,
                                            onClick = { onFiltersChange(filters.copy(division = key, module = "ALL", subtopic = "ALL")) },
                                            label = { Text(lbl) }
                                        )
                                    }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = filters.tags.isEmpty(),
                                        onClick = { onFiltersChange(filters.copy(tags = emptySet())) },
                                        label = { Text("All Tags") }
                                    )
                                    availableTags.forEach { tag ->
                                        FilterChip(
                                            selected = tag in filters.tags,
                                            onClick = { onToggleTag(tag) },
                                            label = { Text(tag) }
                                        )
                                    }
                                    if (filters.tags.size > 1) {
                                        FilterChip(
                                            selected = filters.tagAndMode,
                                            onClick = { onFiltersChange(filters.copy(tagAndMode = !filters.tagAndMode)) },
                                            label = { Text(if (filters.tagAndMode) "Tags: ALL" else "Tags: ANY") }
                                        )
                                    }
                                }

                                // Row 2: Examiners, Sources, Frequency, Cognitive, Marks, Status, Sort, Reset
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (allExaminers.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = { showExaminerDialog = true },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                if (filters.examiners.isEmpty()) "All Examiners"
                                                else "${filters.examiners.size} Examiner(s)",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    if (allSources.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = { showSourceDialog = true },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                if (filters.sources.isEmpty()) "All Sources"
                                                else "${filters.sources.size} Source(s)",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    DropdownFilterPill(
                                        currentLabel = when (filters.minRepeatFreq) {
                                            2 -> "Repeated (×2+)"
                                            4 -> "Super High-Yield (×4+)"
                                            else -> "All Frequencies"
                                        },
                                        options = listOf(0 to "All Frequencies", 2 to "Repeated (×2+ or 2+ Sources)", 4 to "Super High-Yield (×4+ or 3+ Sources)"),
                                        onSelect = { onFiltersChange(filters.copy(minRepeatFreq = it)) }
                                    )

                                    DropdownFilterPill(
                                        currentLabel = if (filters.cognitive == "ALL") "Cognitive: All" else "Cog: ${filters.cognitive}",
                                        options = listOf("ALL" to "Cognitive: All", "R" to "Remembering (R)", "U" to "Understanding (U)", "A" to "Analyzing (A)", "E" to "Evaluating (E)"),
                                        onSelect = { onFiltersChange(filters.copy(cognitive = it)) }
                                    )

                                    DropdownFilterPill(
                                        currentLabel = if (filters.marksFilter == "ALL") "Marks: All" else "${filters.marksFilter} Marks",
                                        options = listOf("ALL" to "Marks: All", "10" to "10 Marks", "7" to "7 Marks", "5" to "5 Marks", "3" to "3 Marks", "2" to "2 Marks", "1" to "1 Mark"),
                                        onSelect = { onFiltersChange(filters.copy(marksFilter = it)) }
                                    )

                                    DropdownFilterPill(
                                        currentLabel = filters.status.label,
                                        options = BankStatusFilter.entries.map { it to it.label },
                                        onSelect = { onFiltersChange(filters.copy(status = it)) }
                                    )

                                    DropdownFilterPill(
                                        currentLabel = "Sort: ${filters.sort.label}",
                                        options = BankSort.entries.map { it to it.label },
                                        onSelect = { onFiltersChange(filters.copy(sort = it)) }
                                    )

                                    if (filters.activeFilterCount > 0) {
                                        TextButton(onClick = { onFiltersChange(BankFilters()) }) {
                                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text("Reset")
                                        }
                                    }
                                }
                            }
                        }

                        // Active Filter Pills Row
                        val activePills = buildList<Pair<String, () -> Unit>> {
                            if (filters.module != "ALL") add("Card: ${filters.module}" to { onFiltersChange(filters.copy(module = "ALL", subtopic = "ALL")) })
                            if (filters.subtopic != "ALL") add("Item: ${filters.subtopic}" to { onFiltersChange(filters.copy(subtopic = "ALL")) })
                            filters.tags.forEach { t -> add("Tag: $t" to { onToggleTag(t) }) }
                            filters.examiners.forEach { ex -> add("Examiner: $ex" to { onToggleExaminer(ex) }) }
                            filters.sources.forEach { sr -> add("Source: $sr" to { onToggleSource(sr) }) }
                            if (filters.minRepeatFreq > 0) add("×${filters.minRepeatFreq}+" to { onFiltersChange(filters.copy(minRepeatFreq = 0)) })
                            if (filters.cognitive != "ALL") add("Cog: ${filters.cognitive}" to { onFiltersChange(filters.copy(cognitive = "ALL")) })
                            if (filters.marksFilter != "ALL") add("${filters.marksFilter}m" to { onFiltersChange(filters.copy(marksFilter = "ALL")) })
                            if (filters.status != BankStatusFilter.ALL) add(filters.status.label to { onFiltersChange(filters.copy(status = BankStatusFilter.ALL)) })
                        }
                        if (activePills.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                activePills.forEach { (label, onClear) ->
                                    InputChip(
                                        selected = true,
                                        onClick = onClear,
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(14.dp)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. RESULTS BAR
            item(key = "results_bar") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${filteredQuestions.size} of ${allQuestions.size} questions",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = { onSetExpandAll(!allExpanded) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(if (allExpanded) "Collapse All Answers" else "Expand All Answers", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // 3. QUESTION CARDS
            if (filteredQuestions.isEmpty() && !isLoading) {
                item(key = "empty_bank") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cs.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("No matching questions", style = MaterialTheme.typography.titleMedium)
                            Text("Try clearing one of your active filters or search terms.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            } else {
                items(filteredQuestions, key = { it.id }) { q ->
                    QuestionBankCard(
                        question = q,
                        expanded = q.id in expandedIds,
                        snapshot = snapshot,
                        settings = settings,
                        highlighter = highlighter,
                        onToggleExpand = { onToggleExpand(q.id) },
                        onToggleTag = onToggleTag,
                        onToggleExaminer = onToggleExaminer,
                        onToggleSource = onToggleSource,
                        onToggleMastered = { onToggleMastered(q) },
                        onToggleRevision = { onToggleRevision(q) },
                        onToggleBookmark = { onToggleBookmark(q) },
                        onSaveNote = { onSaveNote(q, it) },
                        onNoteFocusChanged = onNoteFocusChanged,
                        onFeedback = onFeedback
                    )
                }
            }
        }

        // Back to Top + Pen FAB + Highlighter Dock
        if (highlighter.active) {
            HighlighterDock(
                visible = true,
                controller = highlighter,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showBackToTop) {
                    SmallFloatingActionButton(
                        onClick = { scope.launch { listState.animateScrollToItem(0) } },
                        containerColor = cs.surfaceContainerHighest
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Back to top")
                    }
                }
                FloatingActionButton(
                    onClick = { highlighter.active = true },
                    containerColor = cs.primaryContainer,
                    contentColor = cs.onPrimaryContainer
                ) {
                    Icon(Icons.Rounded.Brush, contentDescription = "Highlighter Pen Mode")
                }
            }
        }
    }

    if (showExaminerDialog) {
        MultiSelectFilterDialog(
            title = "Filter Examiners",
            options = allExaminers,
            selected = filters.examiners,
            andMode = filters.examinerAndMode,
            onToggleMode = { onFiltersChange(filters.copy(examinerAndMode = it)) },
            onToggleItem = onToggleExaminer,
            onClear = { onFiltersChange(filters.copy(examiners = emptySet())) },
            onDismiss = { showExaminerDialog = false }
        )
    }

    if (showSourceDialog) {
        MultiSelectFilterDialog(
            title = "Filter Sources",
            options = allSources,
            selected = filters.sources,
            andMode = filters.sourceAndMode,
            onToggleMode = { onFiltersChange(filters.copy(sourceAndMode = it)) },
            onToggleItem = onToggleSource,
            onClear = { onFiltersChange(filters.copy(sources = emptySet())) },
            onDismiss = { showSourceDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionBankCard(
    question: VivaQuestion,
    expanded: Boolean,
    snapshot: StudyStateSnapshot,
    settings: UiSettings,
    highlighter: HighlighterController,
    onToggleExpand: () -> Unit,
    onToggleTag: (String) -> Unit,
    onToggleExaminer: (String) -> Unit,
    onToggleSource: (String) -> Unit,
    onToggleMastered: () -> Unit,
    onToggleRevision: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSaveNote: (String) -> Unit,
    onNoteFocusChanged: (Boolean) -> Unit,
    onFeedback: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val st = snapshot.stateFor(question.id)
    val progress = st?.progress ?: StudyProgress.UNSEEN
    val bookmarked = st?.bookmarked == true
    val highlights = snapshot.highlightsFor(question.id)
    val savedNote = st?.note ?: ""
    var noteDraft by remember(question.id, savedNote) { mutableStateOf(savedNote) }
    val fontFamily = if (settings.readingFont == ReadingFont.SERIF) FontFamily.Serif else FontFamily.SansSerif

    val borderCol = when (progress) {
        StudyProgress.MASTERED -> cs.primary.copy(alpha = 0.5f)
        StudyProgress.REVISION -> cs.tertiary.copy(alpha = 0.55f)
        StudyProgress.UNSEEN -> cs.outlineVariant.copy(alpha = 0.6f)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, borderCol),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = 16.dp,
                vertical = if (settings.cardDensity == CardDensity.COMPACT) 11.dp else 15.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Metadata Badges + 3-state Progress & Bookmark actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    BadgePill(question.id, cs.surfaceContainerHighest, cs.onSurface)
                    if (question.divisionLabel.isNotBlank()) {
                        BadgePill(question.divisionLabel, cs.secondaryContainer, cs.onSecondaryContainer)
                    }
                    if (question.freqCount >= 2 || question.distinctSourceCount >= 2) {
                        val mult = maxOf(question.freqCount, question.distinctSourceCount)
                        BadgePill("×$mult", cs.tertiaryContainer, cs.onTertiaryContainer)
                    }
                    if (question.marks.isNotEmpty()) {
                        BadgePill(question.marks.first(), cs.surfaceContainerHigh, cs.onSurfaceVariant)
                    }
                    if (question.cognitiveLevels.isNotEmpty()) {
                        BadgePill(question.cognitiveLevels.joinToString("/"), cs.surfaceContainerHigh, cs.onSurfaceVariant)
                    }
                    question.tags.forEach { tag ->
                        val isSlide = tag.equals("Slide", ignoreCase = true)
                        BadgePill(
                            text = tag,
                            bg = if (isSlide) cs.primaryContainer else cs.surfaceContainerHigh,
                            fg = if (isSlide) cs.onPrimaryContainer else cs.onSurfaceVariant,
                            onClick = { onToggleTag(tag) }
                        )
                    }
                    question.examiners.forEach { ex ->
                        BadgePill(
                            text = ex,
                            bg = cs.secondaryContainer.copy(alpha = 0.7f),
                            fg = cs.onSecondaryContainer,
                            onClick = { onToggleExaminer(ex) }
                        )
                    }
                    if (st != null && (st.srsReps > 0 || st.srsDueMs > 0L || st.srsLapses > 0)) {
                        val due = SrsEngine.isDue(st)
                        BadgePill(
                            text = SrsEngine.statusLabel(st),
                            bg = if (due) cs.errorContainer else cs.surfaceContainerHigh,
                            fg = if (due) cs.onErrorContainer else cs.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = progress == StudyProgress.REVISION,
                        onClick = onToggleRevision,
                        label = { Text("Rev", style = MaterialTheme.typography.labelSmall) }
                    )
                    Spacer(Modifier.size(4.dp))
                    FilterChip(
                        selected = progress == StudyProgress.MASTERED,
                        onClick = onToggleMastered,
                        label = { Text("Done", style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = if (progress == StudyProgress.MASTERED) {
                            { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null
                    )
                    IconButton(onClick = onToggleBookmark, modifier = Modifier.size(32.dp)) {
                        Icon(
                            if (bookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (bookmarked) cs.primary else cs.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Question Text (Highlightable!)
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
                    fontSize = (settings.answerFontSizeSp + 1.5f).sp,
                    lineHeight = ((settings.answerFontSizeSp + 1.5f) * 1.42f).sp,
                    color = cs.onSurface
                ),
                onActionFeedback = onFeedback
            )

            // Module / Subtopic + Answer & Details Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildString {
                        append(question.module)
                        if (question.subtopic.isNotBlank()) append(" › ${question.subtopic}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                FilledTonalButton(
                    onClick = onToggleExpand,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(if (expanded) "Hide Answer" else "Answer & Details", style = MaterialTheme.typography.labelMedium)
                    Icon(
                        if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Inline Answer & Details Drawer
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.55f))

                    if (question.hasVivaAnswer) {
                        AnswerBlockRenderer(
                            question = question,
                            highlights = highlights,
                            highlighter = highlighter,
                            fontSizeSp = settings.answerFontSizeSp,
                            readingFont = settings.readingFont,
                            onFeedback = onFeedback
                        )
                    } else {
                        Text(
                            text = "No structured viva answer attached to this question.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }

                    if (question.crossQuestions.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = cs.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Follow-up Cross-Questions", style = MaterialTheme.typography.titleSmall, color = cs.primary)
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
                                            lineHeight = (settings.answerFontSizeSp * 1.45f).sp,
                                            color = cs.onSurface
                                        ),
                                        onActionFeedback = onFeedback
                                    )
                                }
                            }
                        }
                    }

                    if (question.variants.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Alternate Phrasings (${question.variants.size})", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                            question.variants.forEach { v ->
                                Text(
                                    text = if (v.source.isNotBlank()) "[${v.source}] ${v.text}" else "• ${v.text}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (question.sources.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            question.sources.forEach { src ->
                                BadgePill(
                                    text = src,
                                    bg = cs.surfaceContainerHigh,
                                    fg = cs.onSurfaceVariant,
                                    onClick = { onToggleSource(src) }
                                )
                            }
                        }
                    }

                    if (question.slideFiles.isNotEmpty() || question.cardRefs.isNotEmpty() || question.tools.isNotEmpty() || question.refs.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (question.slideFiles.isNotEmpty()) {
                                Text("Lecture Slides: ${question.slideFiles.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            if (question.cardRefs.isNotEmpty()) {
                                Text("Card Refs: ${question.cardRefs.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            if (question.tools.isNotEmpty()) {
                                Text("Tools / Specimens: ${question.tools.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            if (question.refs.isNotEmpty()) {
                                Text("Refs: ${question.refs.joinToString(" | ")}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = {
                            noteDraft = it
                            onSaveNote(it)
                        },
                        label = { Text("Personal Note") },
                        placeholder = { Text("Add mnemonics, examiner pearls, or reminders…") },
                        minLines = 1,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { onNoteFocusChanged(it.isFocused) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BadgePill(
    text: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        modifier = if (onClick != null) Modifier.clickable { onClick() } else Modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun <T> DropdownFilterPill(
    currentLabel: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(currentLabel, style = MaterialTheme.typography.labelMedium)
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    }
                )
            }
        }
    }
}

@Composable
private fun MultiSelectFilterDialog(
    title: String,
    options: List<String>,
    selected: Set<String>,
    andMode: Boolean,
    onToggleMode: (Boolean) -> Unit,
    onToggleItem: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (andMode) "All (AND)" else "Any (OR)", style = MaterialTheme.typography.labelMedium)
                    Switch(checked = andMode, onCheckedChange = onToggleMode)
                }
            }
        },
        text = {
            LazyColumn(modifier = Modifier.height(340.dp)) {
                items(options) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleItem(item) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = item in selected, onCheckedChange = { onToggleItem(item) })
                        Text(item, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onClear) { Text("Clear") }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
