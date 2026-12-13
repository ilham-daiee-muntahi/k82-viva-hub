package com.k82.vivahub.ui

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.k82.vivahub.data.BackupManager
import com.k82.vivahub.data.DataFileSource
import com.k82.vivahub.data.DataSyncManager
import com.k82.vivahub.data.DataSyncPrefs
import com.k82.vivahub.data.DataSyncWorker
import com.k82.vivahub.data.QuestionRepository
import com.k82.vivahub.data.SrsGrade
import com.k82.vivahub.data.StudyDatabase
import com.k82.vivahub.data.SyncInterval
import com.k82.vivahub.model.K80Card
import com.k82.vivahub.model.SoeSet
import com.k82.vivahub.model.StudyProgress
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.SubjectSummaryManifest
import com.k82.vivahub.model.UiSettings
import com.k82.vivahub.model.VivaQuestion
import com.k82.vivahub.ui.components.AnswerHtmlParser
import com.k82.vivahub.ui.components.HighlighterController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class StudyView(val label: String) {
    BANK("Question Bank"),
    MOCK("Mock SOE Card (50m)"),
    FLASH("Flashcards"),
    FINDER("Card Finder");

    fun labelFor(subject: Subject): String = when {
        this == MOCK && subject == Subject.ANATOMY -> "Mock Viva Card"
        this == MOCK -> "Mock SOE Card (50m)"
        else -> label
    }
}

enum class BankSort(val label: String) {
    YIELD("High-Yield First"),
    SYLLABUS("Syllabus Order"),
    SOURCES("Most Sources"),
    MARKS("Marks High→Low")
}

enum class BankStatusFilter(val label: String) {
    ALL("Status: All"),
    UNSEEN("Unseen"),
    REVISION("Needs Revision"),
    MASTERED("Mastered"),
    BOOKMARKED("Bookmarked"),
    HIGHLIGHTED("Has Highlights"),
    ANSWERED("Has Viva Answer")
}

data class BankFilters(
    val division: String = "ALL", // ALL | B1 | B2 | Paper I | Paper II
    val module: String = "ALL",
    val subtopic: String = "ALL",
    val tags: Set<String> = emptySet(),
    val tagAndMode: Boolean = true,
    val examiners: Set<String> = emptySet(),
    val examinerAndMode: Boolean = false,
    val sources: Set<String> = emptySet(),
    val sourceAndMode: Boolean = false,
    val minRepeatFreq: Int = 0, // 0, 2, 4
    val cognitive: String = "ALL", // ALL, R, U, A, E
    val marksFilter: String = "ALL", // ALL, 10, 7, 5, 3, 2, 1
    val status: BankStatusFilter = BankStatusFilter.ALL,
    val sort: BankSort = BankSort.YIELD,
    val query: String = ""
) {
    val activeFilterCount: Int
        get() = listOf(
            division != "ALL",
            module != "ALL",
            subtopic != "ALL",
            tags.isNotEmpty(),
            examiners.isNotEmpty(),
            sources.isNotEmpty(),
            minRepeatFreq > 0,
            cognitive != "ALL",
            marksFilter != "ALL",
            status != BankStatusFilter.ALL,
            query.isNotBlank()
        ).count { it }
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val prefs = DataSyncPrefs(app)
    val db = StudyDatabase(app)
    val syncManager = DataSyncManager(app)
    val repo = QuestionRepository(DataFileSource(app))
    val highlighter = HighlighterController(db)

    val studySnapshot: StateFlow<StudyStateSnapshot> = db.snapshot

    var currentView by mutableStateOf(StudyView.BANK)
    var activeSubject by mutableStateOf(Subject.fromId(prefs.activeSubjectId))
    var uiSettings by mutableStateOf(prefs.loadUiSettings())

    // Modal overlays
    var showDigestModal by mutableStateOf(false)
    var showSettingsModal by mutableStateOf(false)
    var showAboutModal by mutableStateOf(false)

    private val _manifests = MutableStateFlow<Map<Subject, SubjectSummaryManifest>>(emptyMap())
    val manifests: StateFlow<Map<Subject, SubjectSummaryManifest>> = _manifests.asStateFlow()

    private val _questionsBySubject = MutableStateFlow<Map<Subject, List<VivaQuestion>>>(emptyMap())
    val questionsBySubject: StateFlow<Map<Subject, List<VivaQuestion>>> = _questionsBySubject.asStateFlow()

    private val _k80Cards = MutableStateFlow<List<K80Card>>(emptyList())
    val k80Cards: StateFlow<List<K80Card>> = _k80Cards.asStateFlow()

    private val _soeSetsBySubject = MutableStateFlow<Map<Subject, List<SoeSet>>>(emptyMap())
    val soeSetsBySubject: StateFlow<Map<Subject, List<SoeSet>>> = _soeSetsBySubject.asStateFlow()

    var isLoadingSubject by mutableStateOf(false)
    var bankFilters by mutableStateOf(BankFilters())
    var expandedQuestionIds by mutableStateOf<Set<String>>(emptySet())
    var pendingScrollToQuestionId by mutableStateOf<String?>(null)

    // Mock / CardFinder handoff
    var requestedMockCardKey by mutableStateOf<String?>(null)

    // Sync UI state
    var isSyncing by mutableStateOf(false)
    var syncProgressDone by mutableStateOf(0)
    var syncProgressTotal by mutableStateOf(0)
    var syncCurrentFile by mutableStateOf("")
    var syncStatusBanner by mutableStateOf<String?>(null)
    var pendingReloadPromptCount by mutableStateOf(prefs.pendingReloadCount)

    var syncInterval by mutableStateOf(prefs.syncInterval)
    var wifiOnly by mutableStateOf(prefs.wifiOnly)
    var repoOwner by mutableStateOf(prefs.repoOwner)
    var repoName by mutableStateOf(prefs.repoName)
    var repoBranch by mutableStateOf(prefs.repoBranch)
    var usingSyncedData by mutableStateOf(prefs.usingSyncedData)
    var lastCheckedMs by mutableStateOf(prefs.lastCheckedMs)
    var lastUpdatedMs by mutableStateOf(prefs.lastUpdatedMs)

    init {
        loadInitialData()
        checkAutoSyncOnLaunch()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _manifests.value = repo.getAllManifests()
            loadSubjectData(activeSubject)
            launch(Dispatchers.IO) {
                for (s in Subject.entries) {
                    if (s != activeSubject) {
                        val qs = repo.getQuestions(s)
                        _questionsBySubject.value = _questionsBySubject.value + (s to qs)
                        if (s == Subject.ANATOMY && _k80Cards.value.isEmpty()) {
                            _k80Cards.value = repo.getK80Cards()
                        } else if (s.supportsSoeSets && !_soeSetsBySubject.value.containsKey(s)) {
                            _soeSetsBySubject.value = _soeSetsBySubject.value + (s to repo.getSoeSets(s))
                        }
                    }
                }
            }
        }
    }

    fun selectSubject(subject: Subject, resetFilters: Boolean = true) {
        if (subject != activeSubject) {
            activeSubject = subject
            prefs.activeSubjectId = subject.id
            if (!subject.supportsCardFinder && currentView == StudyView.FINDER) {
                currentView = StudyView.BANK
            }
            if (resetFilters) {
                bankFilters = BankFilters()
                expandedQuestionIds = emptySet()
            }
        }
        viewModelScope.launch {
            loadSubjectData(subject)
        }
    }

    private suspend fun loadSubjectData(subject: Subject) {
        if (_questionsBySubject.value.containsKey(subject)) {
            if (subject == Subject.ANATOMY && _k80Cards.value.isEmpty()) {
                _k80Cards.value = repo.getK80Cards()
            }
            if (subject.supportsSoeSets && !_soeSetsBySubject.value.containsKey(subject)) {
                _soeSetsBySubject.value = _soeSetsBySubject.value + (subject to repo.getSoeSets(subject))
            }
            return
        }
        isLoadingSubject = true
        try {
            val qs = repo.getQuestions(subject)
            _questionsBySubject.value = _questionsBySubject.value + (subject to qs)
            if (subject == Subject.ANATOMY) {
                _k80Cards.value = repo.getK80Cards()
            } else if (subject.supportsSoeSets) {
                _soeSetsBySubject.value = _soeSetsBySubject.value + (subject to repo.getSoeSets(subject))
            }
        } finally {
            isLoadingSubject = false
        }
    }

    fun computeFilteredQuestions(
        subject: Subject = activeSubject,
        filters: BankFilters = bankFilters,
        snapshot: StudyStateSnapshot = studySnapshot.value
    ): List<VivaQuestion> {
        val all = _questionsBySubject.value[subject].orEmpty()
        if (all.isEmpty()) return emptyList()
        val tokens = filters.query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }

        val base = all.filter { q ->
            if (filters.division != "ALL") {
                val ok = if (subject == Subject.ANATOMY) q.board == filters.division else q.paper == filters.division
                if (!ok) return@filter false
            }
            if (filters.module != "ALL" && q.module != filters.module) return@filter false
            if (filters.subtopic != "ALL" && q.subtopic != filters.subtopic) return@filter false

            if (filters.tags.isNotEmpty()) {
                val ok = if (filters.tagAndMode) filters.tags.all { it in q.tags } else filters.tags.any { it in q.tags }
                if (!ok) return@filter false
            }
            if (filters.examiners.isNotEmpty()) {
                val ok = if (filters.examinerAndMode) filters.examiners.all { it in q.examiners } else filters.examiners.any { it in q.examiners }
                if (!ok) return@filter false
            }
            if (filters.sources.isNotEmpty()) {
                val ok = if (filters.sourceAndMode) filters.sources.all { it in q.sources } else filters.sources.any { it in q.sources }
                if (!ok) return@filter false
            }
            if (filters.minRepeatFreq == 2 && q.freqCount < 2 && q.distinctSourceCount < 2) return@filter false
            if (filters.minRepeatFreq == 4 && q.freqCount < 4 && q.distinctSourceCount < 3) return@filter false
            if (filters.cognitive != "ALL" && q.cognitiveLevels.none { it.contains(filters.cognitive, ignoreCase = true) }) {
                return@filter false
            }
            if (filters.marksFilter != "ALL") {
                val targetM = filters.marksFilter.toIntOrNull()
                if (targetM != null && q.maxMarkNumeric != targetM) return@filter false
            }

            when (filters.status) {
                BankStatusFilter.ALL -> Unit
                BankStatusFilter.UNSEEN -> if (snapshot.progressFor(q.id) != StudyProgress.UNSEEN) return@filter false
                BankStatusFilter.REVISION -> if (snapshot.progressFor(q.id) != StudyProgress.REVISION) return@filter false
                BankStatusFilter.MASTERED -> if (snapshot.progressFor(q.id) != StudyProgress.MASTERED) return@filter false
                BankStatusFilter.BOOKMARKED -> if (!snapshot.isBookmarked(q.id)) return@filter false
                BankStatusFilter.HIGHLIGHTED -> if (snapshot.highlightsFor(q.id).isEmpty()) return@filter false
                BankStatusFilter.ANSWERED -> if (!q.hasVivaAnswer) return@filter false
            }

            if (tokens.isNotEmpty()) {
                val noteLower = snapshot.noteFor(q.id).lowercase()
                val ok = tokens.all { t -> q.searchBlob.contains(t) || noteLower.contains(t) }
                if (!ok) return@filter false
            }
            true
        }

        return when (filters.sort) {
            BankSort.YIELD -> base.sortedByDescending { it.yieldScore }
            BankSort.SYLLABUS -> base
            BankSort.SOURCES -> base.sortedWith(
                compareByDescending<VivaQuestion> { it.distinctSourceCount }.thenByDescending { it.freqCount }
            )
            BankSort.MARKS -> base.sortedWith(
                compareByDescending<VivaQuestion> { it.maxMarkNumeric }.thenByDescending { it.yieldScore }
            )
        }
    }

    fun toggleTagFilter(tag: String) {
        val next = if (tag in bankFilters.tags) bankFilters.tags - tag else bankFilters.tags + tag
        bankFilters = bankFilters.copy(tags = next)
    }

    fun toggleExaminerFilter(ex: String) {
        val next = if (ex in bankFilters.examiners) bankFilters.examiners - ex else bankFilters.examiners + ex
        bankFilters = bankFilters.copy(examiners = next)
    }

    fun toggleSourceFilter(src: String) {
        val next = if (src in bankFilters.sources) bankFilters.sources - src else bankFilters.sources + src
        bankFilters = bankFilters.copy(sources = next)
    }

    fun toggleExpandQuestion(id: String) {
        expandedQuestionIds = if (id in expandedQuestionIds) expandedQuestionIds - id else expandedQuestionIds + id
    }

    fun jumpToQuestion(item: VivaQuestion) {
        showDigestModal = false
        selectSubject(item.subject, resetFilters = false)
        val currentlyVisible = computeFilteredQuestions(item.subject, bankFilters, studySnapshot.value).any { it.id == item.id }
        if (!currentlyVisible) {
            bankFilters = BankFilters()
        }
        expandedQuestionIds = expandedQuestionIds + item.id
        pendingScrollToQuestionId = item.id
        currentView = StudyView.BANK
        prefs.lastOpenedQuestionId = item.id
    }

    fun openCardInMock(card: K80Card) {
        selectSubject(Subject.ANATOMY, resetFilters = false)
        requestedMockCardKey = card.key
        currentView = StudyView.MOCK
    }

    fun updateSettings(transform: (UiSettings) -> UiSettings) {
        val next = transform(uiSettings)
        uiSettings = next
        prefs.saveUiSettings(next)
    }

    fun toggleMastered(q: VivaQuestion) = db.toggleMastered(q.id, q.subject)
    fun toggleRevision(q: VivaQuestion) = db.toggleRevision(q.id, q.subject)
    fun toggleBookmark(q: VivaQuestion) = db.toggleBookmark(q.id, q.subject)
    fun setNote(q: VivaQuestion, note: String) = db.setNote(q.id, q.subject, note)
    fun gradeFlashcard(q: VivaQuestion, grade: SrsGrade) = db.applySrsReview(q.id, q.subject, grade)

    fun totalDigestCount(): Int {
        val snap = studySnapshot.value
        val ids = linkedSetOf<String>()
        for ((id, st) in snap.statesById) {
            if (st.bookmarked || st.note.isNotBlank()) ids.add(id)
        }
        for ((id, list) in snap.highlightsById) {
            if (list.isNotEmpty()) ids.add(id)
        }
        return ids.size
    }

    fun exportBackupJson(): String = BackupManager.exportUnifiedJson(studySnapshot.value)

    fun importBackupJson(raw: String, merge: Boolean): Result<BackupManager.ImportedBackup> {
        return try {
            val parsed = BackupManager.parseBackupJson(raw)
            db.importBackupSnapshot(parsed.states, parsed.highlights, merge)
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun setSyncSchedule(interval: SyncInterval, wifi: Boolean) {
        syncInterval = interval
        wifiOnly = wifi
        prefs.syncInterval = interval
        prefs.wifiOnly = wifi
        DataSyncWorker.schedule(getApplication(), interval, wifi)
    }

    fun saveRepoConfig(owner: String, name: String, branch: String) {
        prefs.repoOwner = owner
        prefs.repoName = name
        prefs.repoBranch = branch
        repoOwner = prefs.repoOwner
        repoName = prefs.repoName
        repoBranch = prefs.repoBranch
    }

    fun triggerManualSync(onFinished: (String) -> Unit) {
        if (isSyncing) return
        viewModelScope.launch {
            isSyncing = true
            syncProgressDone = 0
            syncProgressTotal = 0
            syncCurrentFile = "Checking repository…"
            try {
                when (
                    val res = syncManager.syncNow(forceAll = false) { done, total, file ->
                        syncProgressDone = done
                        syncProgressTotal = total
                        syncCurrentFile = file
                    }
                ) {
                    is DataSyncManager.SyncResult.Updated -> {
                        refreshSyncPrefMirrors()
                        reloadAllDataFromDisk()
                        prefs.pendingReloadCount = 0
                        pendingReloadPromptCount = 0
                        onFinished("Updated ${res.changedCount} data file(s)")
                    }
                    is DataSyncManager.SyncResult.UpToDate -> {
                        refreshSyncPrefMirrors()
                        onFinished("Already up to date (${res.totalFiles} files)")
                    }
                    is DataSyncManager.SyncResult.Error -> {
                        onFinished("Sync failed: ${res.message}")
                    }
                }
            } finally {
                isSyncing = false
                syncCurrentFile = ""
            }
        }
    }

    fun resetToBundledData(onFinished: () -> Unit) {
        viewModelScope.launch {
            syncManager.resetToBundled()
            refreshSyncPrefMirrors()
            reloadAllDataFromDisk()
            onFinished()
        }
    }

    fun applyPendingBackgroundReload() {
        viewModelScope.launch {
            prefs.pendingReloadCount = 0
            pendingReloadPromptCount = 0
            reloadAllDataFromDisk()
        }
    }

    private suspend fun reloadAllDataFromDisk() {
        AnswerHtmlParser.clearCache()
        repo.invalidateCache()
        _manifests.value = repo.getAllManifests()
        _questionsBySubject.value = emptyMap()
        _k80Cards.value = emptyList()
        _soeSetsBySubject.value = emptyMap()
        loadSubjectData(activeSubject)
        withContext(Dispatchers.IO) {
            for (s in Subject.entries) {
                if (s != activeSubject) {
                    val qs = repo.getQuestions(s)
                    _questionsBySubject.value = _questionsBySubject.value + (s to qs)
                    if (s == Subject.ANATOMY) _k80Cards.value = repo.getK80Cards()
                    else if (s.supportsSoeSets) _soeSetsBySubject.value = _soeSetsBySubject.value + (s to repo.getSoeSets(s))
                }
            }
        }
    }

    private fun checkAutoSyncOnLaunch() {
        if (!syncManager.isAutoSyncDue()) return
        if (!syncManager.isOnline(requireWifi = prefs.wifiOnly)) return
        viewModelScope.launch {
            val res = syncManager.syncNow(forceAll = false)
            refreshSyncPrefMirrors()
            if (res is DataSyncManager.SyncResult.Updated && res.changedCount > 0) {
                reloadAllDataFromDisk()
                syncStatusBanner = "Auto-updated ${res.changedCount} question file(s) from GitHub"
            }
        }
    }

    private fun refreshSyncPrefMirrors() {
        usingSyncedData = prefs.usingSyncedData
        lastCheckedMs = prefs.lastCheckedMs
        lastUpdatedMs = prefs.lastUpdatedMs
    }

    fun openExternalUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(intent)
        } catch (_: Exception) {}
    }
}
