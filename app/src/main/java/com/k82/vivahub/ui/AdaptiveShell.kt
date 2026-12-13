package com.k82.vivahub.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.k82.vivahub.model.Subject
import com.k82.vivahub.ui.screens.BankScreen
import com.k82.vivahub.ui.screens.DigestScreen
import com.k82.vivahub.ui.screens.HomeScreen
import com.k82.vivahub.ui.screens.SettingsSyncSheet
import com.k82.vivahub.ui.screens.StudyScreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveShell(
    vm: MainViewModel,
    onExportBackupJson: () -> Unit,
    onImportBackupJson: () -> Unit,
    onExportDigestMarkdown: (filename: String, markdown: String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val manifests by vm.manifests.collectAsState()
    val questionsBySubject by vm.questionsBySubject.collectAsState()
    val k80Cards by vm.k80Cards.collectAsState()
    val soeSetsBySubject by vm.soeSetsBySubject.collectAsState()
    val snapshot by vm.studySnapshot.collectAsState()

    var showSettingsSheet by remember { mutableStateOf(false) }
    var subjectMenuExpanded by remember { mutableStateOf(false) }

    val digestCount = remember(snapshot) { vm.totalDigestCount() }
    val lastOpenedQuestion = remember(vm.lastOpenedQuestionId, questionsBySubject) {
        vm.lastOpenedQuestionId?.let { vm.getItemById(it) }
    }

    LaunchedEffect(vm.pendingReloadPromptCount) {
        val cnt = vm.pendingReloadPromptCount
        if (cnt > 0) {
            val res = snackbarHostState.showSnackbar(
                message = "Updated $cnt question data file(s) in background",
                actionLabel = "Reload",
                duration = SnackbarDuration.Long
            )
            if (res == SnackbarResult.ActionPerformed) {
                vm.applyPendingBackgroundReload()
            }
        }
    }

    LaunchedEffect(vm.syncStatusBanner) {
        val msg = vm.syncStatusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.syncStatusBanner = null
    }

    fun showFeedback(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    fun showUndoFeedback(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val res = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = if (vm.highlighter.canUndo) "Undo" else null,
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                vm.highlighter.undo()
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isMediumOrExpanded = maxWidth >= 600.dp
        val isExpandedTablet = maxWidth >= 840.dp

        val navItems = remember {
            listOf(
                TopDestination.HOME to Pair(Icons.Rounded.Home, Icons.Outlined.Home),
                TopDestination.BANK to Pair(Icons.Rounded.LibraryBooks, Icons.Outlined.LibraryBooks),
                TopDestination.STUDY to Pair(Icons.Rounded.School, Icons.Outlined.School),
                TopDestination.DIGEST to Pair(Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks)
            )
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = cs.surface,
                        scrolledContainerColor = cs.surfaceContainer
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (vm.currentDestination != TopDestination.HOME) {
                                Box {
                                    FilledTonalButton(
                                        onClick = { subjectMenuExpanded = true },
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(vm.activeSubject.title)
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.Rounded.ExpandMore, contentDescription = "Switch subject", modifier = Modifier.size(18.dp))
                                    }
                                    DropdownMenu(
                                        expanded = subjectMenuExpanded,
                                        onDismissRequest = { subjectMenuExpanded = false }
                                    ) {
                                        Subject.entries.forEach { subj ->
                                            val cnt = manifests[subj]?.totalEntries ?: 0
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(subj.title, style = MaterialTheme.typography.titleSmall)
                                                        Text("$cnt questions", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                                    }
                                                },
                                                onClick = {
                                                    subjectMenuExpanded = false
                                                    vm.selectSubject(subj)
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "K-82 Viva Hub",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { showSettingsSheet = true }) {
                            BadgedBox(
                                badge = {
                                    if (vm.pendingReloadPromptCount > 0) {
                                        Badge()
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = "Data sync")
                            }
                        }
                        IconButton(onClick = { showSettingsSheet = true }) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                        }
                    }
                )
            },
            bottomBar = {
                if (!isMediumOrExpanded) {
                    NavigationBar {
                        navItems.forEach { (dest, icons) ->
                            val selected = vm.currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { vm.currentDestination = dest },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (dest == TopDestination.DIGEST && digestCount > 0) {
                                                Badge { Text(if (digestCount > 99) "99+" else "$digestCount") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) icons.first else icons.second,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isMediumOrExpanded) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets(0, 0, 0, 0))
                    ) {
                        navItems.forEach { (dest, icons) ->
                            val selected = vm.currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { vm.currentDestination = dest },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (dest == TopDestination.DIGEST && digestCount > 0) {
                                                Badge { Text(if (digestCount > 99) "99+" else "$digestCount") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) icons.first else icons.second,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label) }
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.padding(bottom = 12.dp)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                        }
                    }
                    VerticalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (vm.currentDestination) {
                        TopDestination.HOME -> HomeScreen(
                            isMediumOrExpanded = isMediumOrExpanded,
                            isExpanded = isExpandedTablet,
                            manifests = manifests,
                            questionsBySubject = questionsBySubject,
                            snapshot = snapshot,
                            lastOpenedQuestion = lastOpenedQuestion,
                            usingSyncedData = vm.usingSyncedData,
                            lastUpdatedMs = vm.lastUpdatedMs,
                            onOpenQuestion = { q -> vm.openQuestionInBank(q) },
                            onSelectSubjectBank = { subj ->
                                vm.selectSubject(subj)
                                vm.currentDestination = TopDestination.BANK
                            },
                            onStartDueReview = { subj ->
                                if (subj != null) vm.selectSubject(subj)
                                vm.studySubTab = StudySubTab.FLASHCARDS
                                vm.currentDestination = TopDestination.STUDY
                            },
                            onOpenSyncSheet = { showSettingsSheet = true }
                        )

                        TopDestination.BANK -> BankScreen(
                            isExpandedTablet = isExpandedTablet,
                            subject = vm.activeSubject,
                            questions = questionsBySubject[vm.activeSubject].orEmpty(),
                            isLoading = vm.isLoadingSubject,
                            filters = vm.bankFilters,
                            selectedQuestionId = vm.selectedBankQuestionId,
                            showCompactReader = vm.showReaderFullscreenOnCompact,
                            snapshot = snapshot,
                            settings = vm.uiSettings,
                            highlighter = vm.highlighter,
                            onFiltersChange = { vm.bankFilters = it },
                            onSelectQuestion = { vm.selectBankQuestion(it) },
                            onCloseCompactReader = { vm.showReaderFullscreenOnCompact = false },
                            onToggleInlineExpandSetting = {
                                vm.updateSettings { it.copy(inlineExpandInBank = !it.inlineExpandInBank) }
                            },
                            onToggleMastered = { vm.toggleMastered(it) },
                            onToggleBookmark = { vm.toggleBookmark(it) },
                            onSaveNote = { q, text -> vm.setNote(q, text) },
                            onFeedback = { showUndoFeedback(it) }
                        )

                        TopDestination.STUDY -> StudyScreen(
                            isExpandedTablet = isExpandedTablet,
                            subject = vm.activeSubject,
                            subTab = vm.studySubTab,
                            questions = questionsBySubject[vm.activeSubject].orEmpty(),
                            k80Cards = k80Cards,
                            soeSets = soeSetsBySubject[vm.activeSubject].orEmpty(),
                            requestedMockCardKey = vm.requestedMockCardKey,
                            onClearRequestedMockCard = { vm.requestedMockCardKey = null },
                            snapshot = snapshot,
                            settings = vm.uiSettings,
                            highlighter = vm.highlighter,
                            onSelectSubTab = { vm.studySubTab = it },
                            onGradeFlashcard = { q, grade -> vm.gradeFlashcard(q, grade) },
                            onOpenQuestionInBank = { q -> vm.openQuestionInBank(q) },
                            onOpenCardInMock = { card -> vm.openCardInMock(card) },
                            onFeedback = { showUndoFeedback(it) }
                        )

                        TopDestination.DIGEST -> DigestScreen(
                            isExpandedTablet = isExpandedTablet,
                            allQuestionsBySubject = questionsBySubject,
                            snapshot = snapshot,
                            settings = vm.uiSettings,
                            highlighter = vm.highlighter,
                            onOpenQuestion = { q -> vm.openQuestionInBank(q) },
                            onSaveNote = { q, text -> vm.setNote(q, text) },
                            onEraseHighlight = { itemId, spanId ->
                                if (vm.highlighter.eraseById(itemId, spanId)) {
                                    showUndoFeedback("Highlight removed")
                                }
                            },
                            onExportMarkdown = onExportDigestMarkdown,
                            onFeedback = { showFeedback(it) }
                        )
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        SettingsSyncSheet(
            vm = vm,
            onExportJsonBackup = onExportBackupJson,
            onImportJsonBackup = onImportBackupJson,
            onFeedback = { showFeedback(it) },
            onDismiss = { showSettingsSheet = false }
        )
    }
}
