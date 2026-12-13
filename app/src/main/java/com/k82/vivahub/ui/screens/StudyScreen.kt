package com.k82.vivahub.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.k82.vivahub.data.SrsGrade
import com.k82.vivahub.model.K80Card
import com.k82.vivahub.model.SoeSet
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.UiSettings
import com.k82.vivahub.model.VivaQuestion
import com.k82.vivahub.ui.StudySubTab
import com.k82.vivahub.ui.components.HighlighterController

@Composable
fun StudyScreen(
    isExpandedTablet: Boolean,
    subject: Subject,
    subTab: StudySubTab,
    questions: List<VivaQuestion>,
    k80Cards: List<K80Card>,
    soeSets: List<SoeSet>,
    requestedMockCardKey: String?,
    onClearRequestedMockCard: () -> Unit,
    snapshot: StudyStateSnapshot,
    settings: UiSettings,
    highlighter: HighlighterController,
    onSelectSubTab: (StudySubTab) -> Unit,
    onGradeFlashcard: (VivaQuestion, SrsGrade) -> Unit,
    onOpenQuestionInBank: (VivaQuestion) -> Unit,
    onOpenCardInMock: (K80Card) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = if (subject.supportsCardFinder) {
        listOf(StudySubTab.FLASHCARDS, StudySubTab.MOCK, StudySubTab.CARD_FINDER)
    } else {
        listOf(StudySubTab.FLASHCARDS, StudySubTab.MOCK)
    }
    val effectiveTab = if (subTab in tabs) subTab else StudySubTab.FLASHCARDS

    Column(modifier = modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            tabs.forEachIndexed { idx, tab ->
                val label = if (tab == StudySubTab.MOCK && subject.supportsSoeSets) "SOE Mock" else tab.label
                SegmentedButton(
                    selected = effectiveTab == tab,
                    onClick = { onSelectSubTab(tab) },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size)
                ) {
                    Text(label)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        when (effectiveTab) {
            StudySubTab.FLASHCARDS -> FlashcardsView(
                subject = subject,
                questions = questions,
                snapshot = snapshot,
                settings = settings,
                highlighter = highlighter,
                onGrade = onGradeFlashcard,
                onFeedback = onFeedback,
                modifier = Modifier.weight(1f)
            )
            StudySubTab.MOCK -> MockExamView(
                isExpandedTablet = isExpandedTablet,
                subject = subject,
                questions = questions,
                k80Cards = k80Cards,
                soeSets = soeSets,
                requestedCardKey = requestedMockCardKey,
                onClearRequestedCard = onClearRequestedMockCard,
                snapshot = snapshot,
                settings = settings,
                highlighter = highlighter,
                onOpenQuestionInBank = onOpenQuestionInBank,
                onFeedback = onFeedback,
                modifier = Modifier.weight(1f)
            )
            StudySubTab.CARD_FINDER -> CardFinderView(
                isExpandedTablet = isExpandedTablet,
                k80Cards = k80Cards,
                anatomyQuestions = questions,
                snapshot = snapshot,
                settings = settings,
                highlighter = highlighter,
                onOpenInMock = onOpenCardInMock,
                onOpenInBank = onOpenQuestionInBank,
                onFeedback = onFeedback,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
