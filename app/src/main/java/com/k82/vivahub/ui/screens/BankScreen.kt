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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import com.k82.vivahub.model.CardDensity
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.UiSettings
import com.k82.vivahub.model.VivaQuestion
import com.k82.vivahub.ui.BankFilters
import com.k82.vivahub.ui.BankSort
import com.k82.vivahub.ui.BankStatusFilter
import com.k82.vivahub.ui.components.AnswerBlockRenderer
import com.k82.vivahub.ui.components.HighlighterController

@Composable
fun BankScreen(
    isExpandedTablet: Boolean,
    subject: Subject,
    questions: List<VivaQuestion>,
    isLoading: Boolean,
    filters: BankFilters,
    selectedQuestionId: String?,
    showCompactReader: Boolean,
    snapshot: StudyStateSnapshot,
    settings: UiSettings,
    highlighter: HighlighterController,
    onFiltersChange: (BankFilters) -> Unit,
    onSelectQuestion: (String?) -> Unit,
    onCloseCompactReader: () -> Unit,
    onToggleInlineExpandSetting: () -> Unit,
    onToggleMastered: (VivaQuestion) -> Unit,
    onToggleBookmark: (VivaQuestion) -> Unit,
    onSaveNote: (VivaQuestion, String) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    var showFilterSheet by remember { mutableStateOf(false) }
    val inlineExpandedIds = remember { mutableStateMapOf<String, Boolean>() }

    val filtered = remember(questions, filters, snapshot) {
        val tokens = filters.query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val base = questions.filter { q ->
            if (filters.division != "ALL") {
                val matchesDiv = if (subject == Subject.ANATOMY) q.board == filters.division else q.paper == filters.division
                if (!matchesDiv) return@filter false
            }
            if (filters.module != "ALL" && q.module != filters.module) return@filter false
            if (filters.subtopic != "ALL" && q.subtopic != filters.subtopic) return@filter false
            if (filters.tags.isNotEmpty()) {
                val ok = if (filters.tagAndMode) filters.tags.all { it in q.tags } else filters.tags.any { it in q.tags }
                if (!ok) return@filter false
            }
            if (filters.sources.isNotEmpty() && filters.sources.none { it in q.sources }) return@filter false
            if (filters.examiners.isNotEmpty() && filters.examiners.none { it in q.examiners }) return@filter false
            if (filters.cognitive != "ALL" && q.cognitiveLevels.none { it.contains(filters.cognitive, ignoreCase = true) }) {
                return@filter false
            }
            if (filters.minYield > 0 && q.yieldScore < filters.minYield) return@filter false
            if (filters.minMarks > 0 && q.maxMarkNumeric < filters.minMarks) return@filter false

            when (filters.status) {
                BankStatusFilter.ALL -> Unit
                BankStatusFilter.UNMASTERED -> if (snapshot.isMastered(q.id)) return@filter false
                BankStatusFilter.MASTERED -> if (!snapshot.isMastered(q.id)) return@filter false
                BankStatusFilter.BOOKMARKED -> if (!snapshot.isBookmarked(q.id)) return@filter false
                BankStatusFilter.HIGHLIGHTED -> if (snapshot.highlightsFor(q.id).isEmpty()) return@filter false
                BankStatusFilter.NOTED -> if (snapshot.noteFor(q.id).isBlank()) return@filter false
            }

            if (tokens.isNotEmpty() && !tokens.all { q.searchBlob.contains(it) }) return@filter false
            true
        }

        when (filters.sort) {
            BankSort.YIELD -> base.sortedByDescending { it.yieldScore }
            BankSort.DEFAULT -> base
            BankSort.MARKS -> base.sortedByDescending { it.maxMarkNumeric }
            BankSort.UNMASTERED -> base.sortedWith(
                compareBy<VivaQuestion> { snapshot.isMastered(it.id) }.thenByDescending { it.yieldScore }
            )
        }
    }

    val selectedIndex = remember(filtered, selectedQuestionId) {
        if (selectedQuestionId == null) -1 else filtered.indexOfFirst { it.id == selectedQuestionId }
    }
    val selectedQuestion = remember(filtered, selectedIndex, questions, selectedQuestionId) {
        if (selectedIndex >= 0) filtered[selectedIndex]
        else selectedQuestionId?.let { id -> questions.firstOrNull { it.id == id } }
            ?: if (isExpandedTablet) filtered.firstOrNull() else null
    }

    LaunchedEffect(isExpandedTablet, filtered.firstOrNull()?.id) {
        if (isExpandedTablet && selectedQuestionId == null && filtered.isNotEmpty()) {
            onSelectQuestion(filtered.first().id)
        }
    }

    if (!isExpandedTablet && showCompactReader && selectedQuestion != null) {
        BackHandler { onCloseCompactReader() }
        QuestionReaderPane(
            question = selectedQuestion,
            snapshot = snapshot,
            settings = settings,
            highlighter = highlighter,
            showBackButton = true,
            hasPrevious = selectedIndex > 0,
            hasNext = selectedIndex in 0 until filtered.lastIndex,
            onBack = onCloseCompactReader,
            onPrevious = { if (selectedIndex > 0) onSelectQuestion(filtered[selectedIndex - 1].id) },
            onNext = { if (selectedIndex in 0 until filtered.lastIndex) onSelectQuestion(filtered[selectedIndex + 1].id) },
            onToggleMastered = { onToggleMastered(selectedQuestion) },
            onToggleBookmark = { onToggleBookmark(selectedQuestion) },
            onSaveNote = { onSaveNote(selectedQuestion, it) },
            onFeedback = onFeedback,
            modifier = modifier
        )
        return
    }

    val listPane: @Composable (Modifier) -> Unit = { paneModifier ->
        Column(modifier = paneModifier.fillMaxHeight()) {
            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Search + Filter trigger
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = filters.query,
                    onValueChange = { onFiltersChange(filters.copy(query = it)) },
                    placeholder = { Text("Search ${subject.title}…") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (filters.query.isNotEmpty()) {
                            IconButton(onClick = { onFiltersChange(filters.copy(query = "")) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (filters.activeFilterCount > 0) cs.primaryContainer else cs.surfaceContainerHigh,
                    modifier = Modifier.clickable { showFilterSheet = true }
                ) {
                    Box(modifier = Modifier.padding(12.dp)) {
                        BadgedBox(
                            badge = {
                                if (filters.activeFilterCount > 0) {
                                    Badge { Text("${filters.activeFilterCount}") }
                                }
                            }
                        ) {
                            Icon(
                                Icons.Rounded.Tune,
                                contentDescription = "Filters",
                                tint = if (filters.activeFilterCount > 0) cs.onPrimaryContainer else cs.onSurface
                            )
                        }
                    }
                }
            }

            // Quick status chips + inline expand mode toggle
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilterChip(
                        selected = settings.inlineExpandInBank,
                        onClick = onToggleInlineExpandSetting,
                        label = { Text("Inline preview") },
                        leadingIcon = {
                            Icon(
                                if (settings.inlineExpandInBank) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
                items(BankStatusFilter.entries) { status ->
                    FilterChip(
                        selected = filters.status == status,
                        onClick = { onFiltersChange(filters.copy(status = status)) },
                        label = { Text(status.label) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${filtered.size} of ${questions.size} questions",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant
                )
                if (filters.module != "ALL") {
                    Text(
                        text = filters.module,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))

            if (filtered.isEmpty() && !isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No questions match the current filters.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (settings.cardDensity == CardDensity.COMPACT) 8.dp else 10.dp)
                ) {
                    items(filtered, key = { it.id }) { q ->
                        val isSelected = isExpandedTablet && selectedQuestion?.id == q.id
                        val isMastered = snapshot.isMastered(q.id)
                        val isBookmarked = snapshot.isBookmarked(q.id)
                        val hasNote = snapshot.noteFor(q.id).isNotBlank()
                        val hasHl = snapshot.highlightsFor(q.id).isNotEmpty()
                        val inlineOpen = settings.inlineExpandInBank && (inlineExpandedIds[q.id] == true)

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) cs.primaryContainer.copy(alpha = 0.42f) else cs.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) cs.primary else cs.outlineVariant.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (!isExpandedTablet && settings.inlineExpandInBank) {
                                        inlineExpandedIds[q.id] = !inlineOpen
                                    } else {
                                        onSelectQuestion(q.id)
                                    }
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(
                                    horizontal = 14.dp,
                                    vertical = if (settings.cardDensity == CardDensity.COMPACT) 10.dp else 14.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = buildString {
                                            append(q.id)
                                            if (q.divisionLabel.isNotBlank()) append(" · ${q.divisionLabel}")
                                            if (q.yieldScore > 0) append(" · Y${q.yieldScore}")
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = cs.primary
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (hasNote || hasHl) {
                                            Icon(
                                                Icons.Rounded.EditNote,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .padding(end = 2.dp),
                                                tint = cs.tertiary
                                            )
                                        }
                                        IconButton(
                                            onClick = { onToggleBookmark(q) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                                contentDescription = "Bookmark",
                                                modifier = Modifier.size(18.dp),
                                                tint = if (isBookmarked) cs.primary else cs.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = { onToggleMastered(q) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                if (isMastered) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                                                contentDescription = "Mastered",
                                                modifier = Modifier.size(18.dp),
                                                tint = if (isMastered) cs.primary else cs.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = q.question,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = cs.onSurface,
                                    maxLines = if (inlineOpen) Int.MAX_VALUE else 3,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = q.module,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (settings.inlineExpandInBank) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (inlineOpen) {
                                                Text(
                                                    text = "Open Reader",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = cs.primary,
                                                    modifier = Modifier
                                                        .clickable { onSelectQuestion(q.id) }
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { inlineExpandedIds[q.id] = !inlineOpen },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    if (inlineOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                    contentDescription = "Toggle preview"
                                                )
                                            }
                                        }
                                    }
                                }

                                AnimatedVisibility(visible = inlineOpen) {
                                    Column(
                                        modifier = Modifier.padding(top = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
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
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isExpandedTablet) {
        Row(modifier = modifier.fillMaxSize()) {
            listPane(Modifier.width(400.dp))
            VerticalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                if (selectedQuestion != null) {
                    val idxInFiltered = filtered.indexOfFirst { it.id == selectedQuestion.id }
                    QuestionReaderPane(
                        question = selectedQuestion,
                        snapshot = snapshot,
                        settings = settings,
                        highlighter = highlighter,
                        showBackButton = false,
                        hasPrevious = idxInFiltered > 0,
                        hasNext = idxInFiltered in 0 until filtered.lastIndex,
                        onBack = {},
                        onPrevious = { if (idxInFiltered > 0) onSelectQuestion(filtered[idxInFiltered - 1].id) },
                        onNext = { if (idxInFiltered in 0 until filtered.lastIndex) onSelectQuestion(filtered[idxInFiltered + 1].id) },
                        onToggleMastered = { onToggleMastered(selectedQuestion) },
                        onToggleBookmark = { onToggleBookmark(selectedQuestion) },
                        onSaveNote = { onSaveNote(selectedQuestion, it) },
                        onFeedback = onFeedback
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Select a question to inspect its answer",
                            style = MaterialTheme.typography.bodyLarge,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        }
    } else {
        listPane(modifier.fillMaxSize())
    }

    if (showFilterSheet) {
        FilterSheet(
            subject = subject,
            allQuestions = questions,
            filters = filters,
            onFiltersChange = onFiltersChange,
            onDismiss = { showFilterSheet = false }
        )
    }
}
