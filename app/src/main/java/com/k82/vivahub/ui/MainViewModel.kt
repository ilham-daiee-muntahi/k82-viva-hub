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
import com.k82.vivahub.data.DigestExporter
import com.k82.vivahub.data.DigestItemEntry
import com.k82.vivahub.data.QuestionRepository
import com.k82.vivahub.data.SrsEngine
import com.k82.vivahub.data.SrsGrade
import com.k82.vivahub.data.StudyDatabase
import com.k82.vivahub.data.SyncInterval
import com.k82.vivahub.model.K80Card
import com.k82.vivahub.model.SoeSet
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

enum class TopDestination(val label: String) {
    HOME("Home"),
    BANK("Bank"),
    STUDY("Study"),
    DIGEST("Digest")
}

enum class StudySubTab(val label: String) {
    FLASHCARDS("Flashcards"),
    MOCK("Mock / SOE"),
    CARD_FINDER("Card Finder")
}

enum class BankSort(val label: String) {
    YIELD("Highest Yield"),
    DEFAULT("Card Order"),
    MARKS("Highest Marks"),
    UNMASTERED("Unmastered First")
}

enum class BankStatusFilter(val label: String) {
    ALL("All"),
    UNMASTERED("Unmastered"),
    MASTERED("Mastered"),
    BOOKMARKED("Bookmarked"),
    HIGHLIGHTED("Highlighted"),
    NOTED("With Notes")
}

data class BankFilters(
    val division: String = "ALL", // B1 / B2 / Paper I / Paper II / ALL
    val module: String = "ALL",
    val subtopic: String = "ALL",
    val tags: Set<String> = emptySet(),
    val tagAndMode: Boolean = true,
    val sources: Set<String> = emptySet(),
    val examiners: Set<String> = emptySet(),
    val cognitive: String = "ALL",
    val minMarks: Int = 0,
    val minYield: Int = 0,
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
            sources.isNotEmpty(),
            examiners.isNotEmpty(),
            cognitive != "ALL",
            minMarks > 0,
            minYield > 0,
            status != BankStatusFilter.ALL
        ).count { it }
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val prefs = DataSyncPrefs(app)
    val db = StudyDatabase(app)
    val syncManager = DataSyncManager(app)
    val repo = QuestionRepository(DataFileSource(app))
    val highlighter = HighlighterController(db)

    val studySnapshot: StateFlow<StudyStateSnapshot> = db.snapshot

    var currentDestination by mutableStateOf(TopDestination.HOME)
    var activeSubject by mutableStateOf(Subject.fromId(prefs.activeSubjectId))
    var studySubTab by mutableStateOf(StudySubTab.FLASHCARDS)
    var uiSettings by mutableStateOf(prefs.loadUiSettings())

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
    var selectedBankQuestionId by mutableStateOf<String?>(null)
    var showReaderFullscreenOnCompact by mutableStateOf(false)
    var lastOpenedQuestionId by mutableStateOf(prefs.lastOpenedQuestionId)

    // Mock / CardFinder handoff
    var requestedMockCardKey by mutableStateOf<String?>(null)

    // Sync UI state
    var isSyncing by mutableStateOf(false)
    var syncProgressDone by mutableStateOf(0)
    var syncProgressTotal by mutableStateOf(0)
    var syncCurrentFile by mutableStateOf("")
    var syncStatusBanner by mutableStateOf<String?>(null)
    var pendingReloadPromptCount by mutableStateOf(prefs.pendingReloadCount)

    // Sync prefs mirrored for compose reactivity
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
            // Preload remaining subjects quietly in background so Home stats & global search are instant
            launch(Dispatchers.IO) {
                for (s in Subject.entries) {
                    if (s != activeSubject) {
                        val qs = repo.getQuestions(s)
                        _questionsBySubject.value = _questionsBySubject.value + (s to qs)
                    }
                }
            }
        }
    }

    fun selectSubject(subject: Subject, resetFilters: Boolean = true) {
        if (subject != activeSubject) {
            activeSubject = subject
            prefs.activeSubjectId = subject.id
            if (!subject.supportsCardFinder && studySubTab == StudySubTab.CARD_FINDER) {
                studySubTab = StudySubTab.FLASHCARDS
            }
            if (resetFilters) {
                bankFilters = BankFilters()
                selectedBankQuestionId = null
                showReaderFullscreenOnCompact = false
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
                val sets = repo.getSoeSets(subject)
                _soeSetsBySubject.value = _soeSetsBySubject.value + (subject to sets)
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
                val sets = repo.getSoeSets(subject)
                _soeSetsBySubject.value = _soeSetsBySubject.value + (subject to sets)
            }
        } finally {
            isLoadingSubject = false
        }
    }

    fun openQuestionInBank(item: VivaQuestion) {
        selectSubject(item.subject, resetFilters = false)
        bankFilters = BankFilters()
        selectedBankQuestionId = item.id
        lastOpenedQuestionId = item.id
        prefs.lastOpenedQuestionId = item.id
        showReaderFullscreenOnCompact = true
        currentDestination = TopDestination.BANK
    }

    fun selectBankQuestion(id: String?) {
        selectedBankQuestionId = id
        if (id != null) {
            lastOpenedQuestionId = id
            prefs.lastOpenedQuestionId = id
            showReaderFullscreenOnCompact = true
        }
    }

    fun openCardInMock(card: K80Card) {
        selectSubject(Subject.ANATOMY, resetFilters = false)
        requestedMockCardKey = card.key
        studySubTab = StudySubTab.MOCK
        currentDestination = TopDestination.STUDY
    }

    fun updateSettings(transform: (UiSettings) -> UiSettings) {
        val next = transform(uiSettings)
        uiSettings = next
        prefs.saveUiSettings(next)
    }

    fun toggleMastered(q: VivaQuestion) = db.toggleMastered(q.id, q.subject)
    fun toggleBookmark(q: VivaQuestion) = db.toggleBookmark(q.id, q.subject)
    fun setNote(q: VivaQuestion, note: String) = db.setNote(q.id, q.subject, note)
    fun gradeFlashcard(q: VivaQuestion, grade: SrsGrade) = db.applySrsReview(q.id, q.subject, grade)

    fun getItemById(id: String): VivaQuestion? {
        repo.getLoadedItemById(id)?.let { return it }
        for (list in _questionsBySubject.value.values) {
            list.firstOrNull { it.id == id }?.let { return it }
        }
        return null
    }

    fun buildDigestEntries(subjectFilter: Subject?): List<DigestItemEntry> {
        val snap = studySnapshot.value
        val out = mutableListOf<DigestItemEntry>()
        val targetSubjects = if (subjectFilter != null) listOf(subjectFilter) else Subject.entries
        for (s in targetSubjects) {
            val items = _questionsBySubject.value[s].orEmpty()
            for (q in items) {
                if (snap.hasDigestData(q.id)) {
                    out.add(
                        DigestItemEntry(
                            question = q,
                            bookmarked = snap.isBookmarked(q.id),
                            note = snap.noteFor(q.id),
                            highlights = snap.highlightsFor(q.id)
                        )
                    )
                }
            }
        }
        return out
    }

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

    fun totalDueCount(subject: Subject? = null): Int {
        val snap = studySnapshot.value
        val now = System.currentTimeMillis()
        return snap.statesById.values.count { st ->
            (subject == null || st.subject == subject) && SrsEngine.isDue(st, now)
        }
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
