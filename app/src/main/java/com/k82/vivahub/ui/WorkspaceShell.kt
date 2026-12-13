package com.k82.vivahub.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.k82.vivahub.data.DigestExporter
import com.k82.vivahub.data.SrsGrade
import com.k82.vivahub.model.Subject
import com.k82.vivahub.ui.components.SyllabusSidebar
import com.k82.vivahub.ui.screens.AboutModal
import com.k82.vivahub.ui.screens.BankView
import com.k82.vivahub.ui.screens.CardFinderView
import com.k82.vivahub.ui.screens.DigestModal
import com.k82.vivahub.ui.screens.FlashcardsView
import com.k82.vivahub.ui.screens.MockView
import com.k82.vivahub.ui.screens.SettingsModal
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceShell(
    vm: MainViewModel,
    onExportBackupJson: () -> Unit,
    onImportBackupJson: () -> Unit,
    onExportDigestMarkdown: (filename: String, markdown: String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val searchFocusRequester = remember { FocusRequester() }

    val manifests by vm.manifests.collectAsState()
    val questionsBySubject by vm.questionsBySubject.collectAsState()
    val k80Cards by vm.k80Cards.collectAsState()
    val soeSetsBySubject by vm.soeSetsBySubject.collectAsState()
    val snapshot by vm.studySnapshot.collectAsState()

    var subjectMenuExpanded by remember { mutableStateOf(false) }
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var isTextFieldFocused by remember { mutableStateOf(false) }
    var flashRevealSignal by remember { mutableStateOf(0) }
    var flashNavSignal by remember { mutableStateOf<Pair<Int, Int>>(0 to 0) } // (nonce, delta)
    var flashGradeSignal by remember { mutableStateOf<Pair<Int, SrsGrade>?>(null) }

    val subjectQuestions = questionsBySubject[vm.activeSubject].orEmpty()
    val filteredQuestions = remember(vm.activeSubject, vm.bankFilters, snapshot, subjectQuestions) {
        vm.computeFilteredQuestions(vm.activeSubject, vm.bankFilters, snapshot)
    }
    val digestCount = remember(snapshot) { vm.totalDigestCount() }

    LaunchedEffect(vm.pendingReloadPromptCount) {
        val cnt = vm.pendingReloadPromptCount
        if (cnt > 0) {
            val res = snackbarHostState.showSnackbar(
                message = "Updated $cnt question file(s) in background",
                actionLabel = "Reload",
                duration = SnackbarDuration.Long
            )
            if (res == SnackbarResult.ActionPerformed) vm.applyPendingBackgroundReload()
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
            if (res == SnackbarResult.ActionPerformed) vm.highlighter.undo()
        }
    }

    fun triggerPrintCurrentView() {
        DigestExporter.printBankSnapshotPdf(
            context = ctx,
            title = "K-82 ${vm.activeSubject.title} Viva Hub",
            questions = filteredQuestions,
            snapshot = snapshot
        )
    }

    val availableViews = remember(vm.activeSubject) {
        if (vm.activeSubject.supportsCardFinder) {
            listOf(StudyView.BANK, StudyView.MOCK, StudyView.FLASH, StudyView.FINDER)
        } else {
            listOf(StudyView.BANK, StudyView.MOCK, StudyView.FLASH)
        }
    }

    BackHandler(
        enabled = vm.showDigestModal || vm.showSettingsModal || vm.showAboutModal ||
            drawerState.isOpen || vm.highlighter.active
    ) {
        when {
            vm.showDigestModal -> vm.showDigestModal = false
            vm.showSettingsModal -> vm.showSettingsModal = false
            vm.showAboutModal -> vm.showAboutModal = false
            drawerState.isOpen -> scope.launch { drawerState.close() }
            vm.highlighter.active -> vm.highlighter.active = false
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (ev.key == Key.Escape) {
                    when {
                        vm.showDigestModal -> { vm.showDigestModal = false; return@onPreviewKeyEvent true }
                        vm.showSettingsModal -> { vm.showSettingsModal = false; return@onPreviewKeyEvent true }
                        vm.showAboutModal -> { vm.showAboutModal = false; return@onPreviewKeyEvent true }
                        drawerState.isOpen -> { scope.launch { drawerState.close() }; return@onPreviewKeyEvent true }
                        vm.highlighter.active -> { vm.highlighter.active = false; return@onPreviewKeyEvent true }
                    }
                }
                val ctrlOrMeta = ev.isCtrlPressed || ev.isMetaPressed
                if (ctrlOrMeta && ev.key == Key.Z && !ev.isShiftPressed) {
                    if (vm.highlighter.undo()) return@onPreviewKeyEvent true
                }
                if (ctrlOrMeta && ((ev.key == Key.Z && ev.isShiftPressed) || ev.key == Key.Y)) {
                    if (vm.highlighter.redo()) return@onPreviewKeyEvent true
                }
                if (isTextFieldFocused) return@onPreviewKeyEvent false

                when (ev.key) {
                    Key.Slash -> {
                        searchFocusRequester.requestFocus()
                        true
                    }
                    Key.H -> {
                        vm.highlighter.active = !vm.highlighter.active
                        true
                    }
                    Key.D -> {
                        vm.showDigestModal = !vm.showDigestModal
                        true
                    }
                    Key.Spacebar -> if (vm.currentView == StudyView.FLASH) {
                        flashRevealSignal++
                        true
                    } else false
                    Key.J, Key.DirectionRight -> if (vm.currentView == StudyView.FLASH) {
                        flashNavSignal = (flashNavSignal.first + 1) to 1
                        true
                    } else false
                    Key.K, Key.DirectionLeft -> if (vm.currentView == StudyView.FLASH) {
                        flashNavSignal = (flashNavSignal.first + 1) to -1
                        true
                    } else false
                    Key.One -> if (vm.currentView == StudyView.FLASH) {
                        flashGradeSignal = ((flashGradeSignal?.first ?: 0) + 1) to SrsGrade.AGAIN
                        true
                    } else false
                    Key.Two -> if (vm.currentView == StudyView.FLASH) {
                        flashGradeSignal = ((flashGradeSignal?.first ?: 0) + 1) to SrsGrade.HARD
                        true
                    } else false
                    Key.Three -> if (vm.currentView == StudyView.FLASH) {
                        flashGradeSignal = ((flashGradeSignal?.first ?: 0) + 1) to SrsGrade.GOOD
                        true
                    } else false
                    Key.Four -> if (vm.currentView == StudyView.FLASH) {
                        flashGradeSignal = ((flashGradeSignal?.first ?: 0) + 1) to SrsGrade.EASY
                        true
                    } else false
                    else -> false
                }
            }
    ) {
        val isTablet = maxWidth >= 840.dp

        val sidebarContent: @Composable (Boolean) -> Unit = { mobileMode ->
            SyllabusSidebar(
                subject = vm.activeSubject,
                manifest = manifests[vm.activeSubject],
                questions = subjectQuestions,
                filters = vm.bankFilters,
                snapshot = snapshot,
                showMobileClose = mobileMode,
                onCloseMobile = { scope.launch { drawerState.close() } },
                onSelectDivision = { div ->
                    vm.bankFilters = vm.bankFilters.copy(division = div, module = "ALL", subtopic = "ALL")
                },
                onSelectModule = { mod ->
                    vm.bankFilters = vm.bankFilters.copy(module = mod, subtopic = "ALL")
                    if (vm.currentView == StudyView.MOCK || vm.currentView == StudyView.FINDER) {
                        vm.currentView = StudyView.BANK
                    }
                },
                onSelectSubtopic = { mod, sub ->
                    vm.bankFilters = vm.bankFilters.copy(module = mod, subtopic = sub)
                    if (vm.currentView == StudyView.MOCK || vm.currentView == StudyView.FINDER) {
                        vm.currentView = StudyView.BANK
                    }
                }
            )
        }

        val mainScaffold: @Composable () -> Unit = {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    Column {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = cs.surfaceContainerLow
                            ),
                            navigationIcon = {
                                if (!isTablet) {
                                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                        Icon(Icons.Rounded.Menu, contentDescription = "Syllabus Cards")
                                    }
                                }
                            },
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    // Subject Switcher Pill
                                    Box {
                                        FilledTonalButton(
                                            onClick = { subjectMenuExpanded = true },
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = cs.primary
                                            ) {
                                                Text(
                                                    text = "K-82",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = cs.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (isTablet) "${vm.activeSubject.title} Viva Hub" else vm.activeSubject.shortTitle,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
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
                                                            Text("${subj.title} Viva Hub", style = MaterialTheme.typography.titleSmall)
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

                                    // Tablet inline search bar inside headerbar
                                    if (isTablet) {
                                        OutlinedTextField(
                                            value = vm.bankFilters.query,
                                            onValueChange = { vm.bankFilters = vm.bankFilters.copy(query = it) },
                                            placeholder = {
                                                Text(
                                                    when (vm.activeSubject) {
                                                        Subject.ANATOMY -> "Search anatomy, relations, clinical, K-80 cards... (/)"
                                                        Subject.BIOCHEMISTRY -> "Search buffer, Henderson, β-oxidation, vitamin D, PCR, SOE... (/)"
                                                        Subject.PHYSIOLOGY -> "Search homeostasis, cardiac cycle, ECG, GFR, synapse, SOE... (/)"
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            singleLine = true,
                                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                            trailingIcon = {
                                                if (vm.bankFilters.query.isNotEmpty()) {
                                                    IconButton(onClick = { vm.bankFilters = vm.bankFilters.copy(query = "") }) {
                                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .focusRequester(searchFocusRequester)
                                                .onFocusChanged { isTextFieldFocused = it.isFocused }
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(onClick = { vm.showDigestModal = true }) {
                                    BadgedBox(
                                        badge = {
                                            if (digestCount > 0) {
                                                Badge { Text(if (digestCount > 99) "99+" else "$digestCount") }
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Bookmarks, contentDescription = "Study Digest (D)")
                                    }
                                }

                                if (vm.highlighter.active) {
                                    FilledTonalIconButton(onClick = { vm.highlighter.active = false }) {
                                        Icon(Icons.Rounded.Brush, contentDescription = "Exit Pen Mode (H)")
                                    }
                                } else {
                                    IconButton(onClick = { vm.highlighter.active = true }) {
                                        Icon(Icons.Rounded.Brush, contentDescription = "Highlighter Pen Mode (H)")
                                    }
                                }

                                IconButton(onClick = { vm.showSettingsModal = true }) {
                                    BadgedBox(
                                        badge = { if (vm.pendingReloadPromptCount > 0) Badge() }
                                    ) {
                                        Icon(Icons.Rounded.Settings, contentDescription = "Settings, Sync & Backup")
                                    }
                                }

                                if (isTablet) {
                                    IconButton(onClick = { vm.showAboutModal = true }) {
                                        Icon(Icons.Rounded.Info, contentDescription = "About")
                                    }
                                    IconButton(onClick = { triggerPrintCurrentView() }) {
                                        Icon(Icons.Rounded.Print, contentDescription = "Print View")
                                    }
                                } else {
                                    Box {
                                        IconButton(onClick = { overflowMenuExpanded = true }) {
                                            Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                                        }
                                        DropdownMenu(
                                            expanded = overflowMenuExpanded,
                                            onDismissRequest = { overflowMenuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Data Sync") },
                                                leadingIcon = { Icon(Icons.Rounded.Sync, contentDescription = null) },
                                                onClick = {
                                                    overflowMenuExpanded = false
                                                    vm.showSettingsModal = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("About ${vm.activeSubject.shortTitle} Hub") },
                                                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                                onClick = {
                                                    overflowMenuExpanded = false
                                                    vm.showAboutModal = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Print View") },
                                                leadingIcon = { Icon(Icons.Rounded.Print, contentDescription = null) },
                                                onClick = {
                                                    overflowMenuExpanded = false
                                                    triggerPrintCurrentView()
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        )

                        // Phone search bar directly beneath top bar
                        if (!isTablet) {
                            Surface(color = cs.surfaceContainerLow) {
                                OutlinedTextField(
                                    value = vm.bankFilters.query,
                                    onValueChange = { vm.bankFilters = vm.bankFilters.copy(query = it) },
                                    placeholder = { Text("Search questions, answers, slides, notes…", maxLines = 1) },
                                    singleLine = true,
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (vm.bankFilters.query.isNotEmpty()) {
                                            IconButton(onClick = { vm.bankFilters = vm.bankFilters.copy(query = "") }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                                        .focusRequester(searchFocusRequester)
                                        .onFocusChanged { isTextFieldFocused = it.isFocused }
                                )
                            }
                        }
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                    }
                },
                bottomBar = {
                    if (!isTablet) {
                        NavigationBar {
                            availableViews.forEach { view ->
                                val selected = vm.currentView == view
                                val iconPair = when (view) {
                                    StudyView.BANK -> Icons.Rounded.LibraryBooks to Icons.Outlined.LibraryBooks
                                    StudyView.MOCK -> Icons.Rounded.Description to Icons.Outlined.Description
                                    StudyView.FLASH -> Icons.Rounded.Style to Icons.Outlined.Style
                                    StudyView.FINDER -> Icons.Rounded.Search to Icons.Outlined.Search
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { vm.currentView = view },
                                    icon = {
                                        Icon(
                                            if (selected) iconPair.first else iconPair.second,
                                            contentDescription = view.labelFor(vm.activeSubject)
                                        )
                                    },
                                    label = {
                                        Text(
                                            when (view) {
                                                StudyView.BANK -> "Bank"
                                                StudyView.MOCK -> if (vm.activeSubject == Subject.ANATOMY) "Mock" else "Mock SOE"
                                                StudyView.FLASH -> "Flashcards"
                                                StudyView.FINDER -> "Finder"
                                            }
                                        )
                                    }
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
                    if (isTablet) {
                        Box(modifier = Modifier.width(288.dp).fillMaxHeight()) {
                            sidebarContent(false)
                        }
                        VerticalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (isTablet) {
                            val selectedIdx = availableViews.indexOf(vm.currentView).coerceAtLeast(0)
                            PrimaryTabRow(
                                selectedTabIndex = selectedIdx,
                                containerColor = cs.surfaceContainerLow
                            ) {
                                availableViews.forEach { view ->
                                    Tab(
                                        selected = vm.currentView == view,
                                        onClick = { vm.currentView = view },
                                        text = { Text(view.labelFor(vm.activeSubject)) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (vm.currentView) {
                                StudyView.BANK -> BankView(
                                    isTablet = isTablet,
                                    subject = vm.activeSubject,
                                    allQuestions = subjectQuestions,
                                    filteredQuestions = filteredQuestions,
                                    isLoading = vm.isLoadingSubject,
                                    filters = vm.bankFilters,
                                    expandedIds = vm.expandedQuestionIds,
                                    pendingScrollId = vm.pendingScrollToQuestionId,
                                    onClearPendingScroll = { vm.pendingScrollToQuestionId = null },
                                    snapshot = snapshot,
                                    settings = vm.uiSettings,
                                    highlighter = vm.highlighter,
                                    onFiltersChange = { vm.bankFilters = it },
                                    onToggleTag = { vm.toggleTagFilter(it) },
                                    onToggleExaminer = { vm.toggleExaminerFilter(it) },
                                    onToggleSource = { vm.toggleSourceFilter(it) },
                                    onToggleExpand = { vm.toggleExpandQuestion(it) },
                                    onSetExpandAll = { expand ->
                                        vm.expandedQuestionIds = if (expand) {
                                            filteredQuestions.take(250).map { it.id }.toSet()
                                        } else {
                                            emptySet()
                                        }
                                    },
                                    onToggleMastered = { vm.toggleMastered(it) },
                                    onToggleRevision = { vm.toggleRevision(it) },
                                    onToggleBookmark = { vm.toggleBookmark(it) },
                                    onSaveNote = { q, txt -> vm.setNote(q, txt) },
                                    onNoteFocusChanged = { isTextFieldFocused = it },
                                    onFeedback = { showUndoFeedback(it) }
                                )

                                StudyView.MOCK -> MockView(
                                    isTablet = isTablet,
                                    subject = vm.activeSubject,
                                    questions = subjectQuestions,
                                    k80Cards = k80Cards,
                                    soeSets = soeSetsBySubject[vm.activeSubject].orEmpty(),
                                    requestedCardKey = vm.requestedMockCardKey,
                                    onClearRequestedCard = { vm.requestedMockCardKey = null },
                                    snapshot = snapshot,
                                    settings = vm.uiSettings,
                                    highlighter = vm.highlighter,
                                    onOpenQuestionInBank = { vm.jumpToQuestion(it) },
                                    onFeedback = { showUndoFeedback(it) }
                                )

                                StudyView.FLASH -> FlashcardsView(
                                    subject = vm.activeSubject,
                                    filteredQuestions = filteredQuestions,
                                    snapshot = snapshot,
                                    settings = vm.uiSettings,
                                    highlighter = vm.highlighter,
                                    revealSignal = flashRevealSignal,
                                    navSignal = flashNavSignal,
                                    gradeSignal = flashGradeSignal,
                                    onGrade = { q, g -> vm.gradeFlashcard(q, g) },
                                    onToggleMastered = { vm.toggleMastered(it) },
                                    onToggleRevision = { vm.toggleRevision(it) },
                                    onToggleBookmark = { vm.toggleBookmark(it) },
                                    onSaveNote = { q, txt -> vm.setNote(q, txt) },
                                    onNoteFocusChanged = { isTextFieldFocused = it },
                                    onOpenInBank = { vm.jumpToQuestion(it) },
                                    onFeedback = { showUndoFeedback(it) }
                                )

                                StudyView.FINDER -> CardFinderView(
                                    isTablet = isTablet,
                                    k80Cards = k80Cards,
                                    anatomyQuestions = subjectQuestions,
                                    snapshot = snapshot,
                                    settings = vm.uiSettings,
                                    highlighter = vm.highlighter,
                                    onOpenInMock = { vm.openCardInMock(it) },
                                    onOpenInBank = { vm.jumpToQuestion(it) },
                                    onFeedback = { showUndoFeedback(it) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isTablet) {
            mainScaffold()
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(modifier = Modifier.width(304.dp)) {
                        sidebarContent(true)
                    }
                }
            ) {
                mainScaffold()
            }
        }
    }

    if (vm.showDigestModal) {
        DigestModal(
            activeSubject = vm.activeSubject,
            allQuestionsBySubject = questionsBySubject,
            snapshot = snapshot,
            settings = vm.uiSettings,
            highlighter = vm.highlighter,
            onJumpToQuestion = { vm.jumpToQuestion(it) },
            onSaveNote = { q, txt -> vm.setNote(q, txt) },
            onEraseHighlight = { itemId, spanId ->
                if (vm.highlighter.eraseById(itemId, spanId)) {
                    showUndoFeedback("Highlight removed")
                }
            },
            onExportMarkdown = onExportDigestMarkdown,
            onFeedback = { showFeedback(it) },
            onDismiss = { vm.showDigestModal = false }
        )
    }

    if (vm.showSettingsModal) {
        SettingsModal(
            vm = vm,
            onExportJsonBackup = onExportBackupJson,
            onImportJsonBackup = onImportBackupJson,
            onPrintView = { triggerPrintCurrentView() },
            onFeedback = { showFeedback(it) },
            onDismiss = { vm.showSettingsModal = false }
        )
    }

    if (vm.showAboutModal) {
        AboutModal(
            subject = vm.activeSubject,
            manifest = manifests[vm.activeSubject],
            questions = subjectQuestions,
            k80Cards = k80Cards,
            soeSets = soeSetsBySubject[vm.activeSubject].orEmpty(),
            onOpenEmail = { vm.openExternalUrl("mailto:ilhamdaiee846@gmail.com") },
            onOpenFacebook = { vm.openExternalUrl("https://www.facebook.com/share/1E3mBwbQmK/") },
            onDismiss = { vm.showAboutModal = false }
        )
    }
}
