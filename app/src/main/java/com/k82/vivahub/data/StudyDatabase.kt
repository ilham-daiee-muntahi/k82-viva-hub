package com.k82.vivahub.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.k82.vivahub.model.HighlightColor
import com.k82.vivahub.model.HighlightSpan
import com.k82.vivahub.model.QuestionUserState
import com.k82.vivahub.model.StudyProgress
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.Subject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StudyDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _snapshot = MutableStateFlow(StudyStateSnapshot())
    val snapshot: StateFlow<StudyStateSnapshot> = _snapshot.asStateFlow()

    init {
        setWriteAheadLoggingEnabled(true)
        loadInitialIntoMemory()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS question_state (
                item_id TEXT PRIMARY KEY,
                subject TEXT NOT NULL,
                mastered INTEGER NOT NULL DEFAULT 0,
                progress_state TEXT NOT NULL DEFAULT '',
                bookmarked INTEGER NOT NULL DEFAULT 0,
                note TEXT NOT NULL DEFAULT '',
                srs_reps INTEGER NOT NULL DEFAULT 0,
                srs_interval REAL NOT NULL DEFAULT 0,
                srs_ease REAL NOT NULL DEFAULT 2.5,
                srs_due INTEGER NOT NULL DEFAULT 0,
                srs_lapses INTEGER NOT NULL DEFAULT 0,
                last_grade TEXT NOT NULL DEFAULT '',
                updated_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_qs_subject ON question_state(subject)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_qs_due ON question_state(srs_due)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS highlights (
                id TEXT PRIMARY KEY,
                item_id TEXT NOT NULL,
                subject TEXT NOT NULL,
                scope TEXT NOT NULL,
                start_idx INTEGER NOT NULL,
                end_idx INTEGER NOT NULL,
                color TEXT NOT NULL,
                snippet TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_hl_item ON highlights(item_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_hl_subject ON highlights(subject)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS study_activity (
                day_key TEXT PRIMARY KEY,
                reviews INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE question_state ADD COLUMN progress_state TEXT NOT NULL DEFAULT ''")
            } catch (_: Exception) {}
            try {
                db.execSQL("ALTER TABLE question_state ADD COLUMN last_grade TEXT NOT NULL DEFAULT ''")
            } catch (_: Exception) {}
            db.execSQL("UPDATE question_state SET progress_state = 'mastered' WHERE mastered = 1 AND progress_state = ''")
        }
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun loadInitialIntoMemory() {
        val db = readableDatabase
        val states = mutableMapOf<String, QuestionUserState>()
        db.rawQuery(
            "SELECT item_id, subject, mastered, progress_state, bookmarked, note, srs_reps, srs_interval, srs_ease, srs_due, srs_lapses, last_grade FROM question_state",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val subj = Subject.fromId(c.getString(1))
                val rawProg = c.getString(3)
                val progress = if (!rawProg.isNullOrBlank()) {
                    StudyProgress.fromDb(rawProg)
                } else if (c.getInt(2) != 0) {
                    StudyProgress.MASTERED
                } else {
                    StudyProgress.UNSEEN
                }
                states[id] = QuestionUserState(
                    itemId = id,
                    subject = subj,
                    progress = progress,
                    bookmarked = c.getInt(4) != 0,
                    note = c.getString(5) ?: "",
                    srsReps = c.getInt(6),
                    srsIntervalDays = c.getDouble(7),
                    srsEase = c.getDouble(8),
                    srsDueMs = c.getLong(9),
                    srsLapses = c.getInt(10),
                    lastGrade = c.getString(11) ?: ""
                )
            }
        }

        val highlights = mutableMapOf<String, MutableList<HighlightSpan>>()
        db.rawQuery(
            "SELECT id, item_id, subject, scope, start_idx, end_idx, color, snippet FROM highlights ORDER BY created_at ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val itemId = c.getString(1)
                val span = HighlightSpan(
                    id = c.getString(0),
                    itemId = itemId,
                    subject = Subject.fromId(c.getString(2)),
                    scope = c.getString(3),
                    start = c.getInt(4),
                    end = c.getInt(5),
                    color = HighlightColor.fromId(c.getString(6)),
                    snippet = c.getString(7) ?: ""
                )
                highlights.getOrPut(itemId) { mutableListOf() }.add(span)
            }
        }

        var todayReviews = 0
        db.rawQuery("SELECT reviews FROM study_activity WHERE day_key = ?", arrayOf(todayKey())).use { c ->
            if (c.moveToFirst()) todayReviews = c.getInt(0)
        }

        _snapshot.value = StudyStateSnapshot(
            statesById = states,
            highlightsById = highlights,
            todayReviews = todayReviews
        )
    }

    fun setProgress(itemId: String, subject: Subject, target: StudyProgress) {
        updateQuestionState(itemId, subject) { cur ->
            val next = if (cur.progress == target) StudyProgress.UNSEEN else target
            cur.copy(progress = next)
        }
    }

    fun toggleMastered(itemId: String, subject: Subject) {
        setProgress(itemId, subject, StudyProgress.MASTERED)
    }

    fun toggleRevision(itemId: String, subject: Subject) {
        setProgress(itemId, subject, StudyProgress.REVISION)
    }

    fun toggleBookmark(itemId: String, subject: Subject) {
        updateQuestionState(itemId, subject) { cur ->
            cur.copy(bookmarked = !cur.bookmarked)
        }
    }

    fun setNote(itemId: String, subject: Subject, note: String) {
        updateQuestionState(itemId, subject) { cur ->
            cur.copy(note = note)
        }
    }

    fun applySrsReview(itemId: String, subject: Subject, grade: SrsGrade) {
        updateQuestionState(itemId, subject) { cur ->
            SrsEngine.nextState(cur, grade)
        }
        _snapshot.update { it.copy(todayReviews = it.todayReviews + 1) }
        val key = todayKey()
        ioScope.launch {
            val db = writableDatabase
            db.execSQL(
                "INSERT INTO study_activity(day_key, reviews) VALUES(?, 1) ON CONFLICT(day_key) DO UPDATE SET reviews = reviews + 1",
                arrayOf(key)
            )
        }
    }

    private fun updateQuestionState(
        itemId: String,
        subject: Subject,
        transform: (QuestionUserState) -> QuestionUserState
    ) {
        var updatedState: QuestionUserState? = null
        _snapshot.update { snap ->
            val current = snap.statesById[itemId] ?: QuestionUserState(itemId = itemId, subject = subject)
            val next = transform(current)
            updatedState = next
            val nextMap = snap.statesById.toMutableMap()
            if (isDefaultState(next)) nextMap.remove(itemId) else nextMap[itemId] = next
            snap.copy(statesById = nextMap)
        }
        val toWrite = updatedState ?: return
        ioScope.launch {
            persistQuestionState(toWrite)
        }
    }

    private fun isDefaultState(s: QuestionUserState): Boolean =
        s.progress == StudyProgress.UNSEEN &&
            !s.bookmarked &&
            s.note.isBlank() &&
            s.srsReps == 0 &&
            s.srsDueMs == 0L &&
            s.srsLapses == 0

    private fun persistQuestionState(s: QuestionUserState) {
        val db = writableDatabase
        if (isDefaultState(s)) {
            db.delete("question_state", "item_id = ?", arrayOf(s.itemId))
            return
        }
        val cv = ContentValues().apply {
            put("item_id", s.itemId)
            put("subject", s.subject.id)
            put("mastered", if (s.mastered) 1 else 0)
            put("progress_state", s.progress.dbValue)
            put("bookmarked", if (s.bookmarked) 1 else 0)
            put("note", s.note)
            put("srs_reps", s.srsReps)
            put("srs_interval", s.srsIntervalDays)
            put("srs_ease", s.srsEase)
            put("srs_due", s.srsDueMs)
            put("srs_lapses", s.srsLapses)
            put("last_grade", s.lastGrade)
            put("updated_at", System.currentTimeMillis())
        }
        db.insertWithOnConflict("question_state", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun replaceHighlightsForItem(itemId: String, spans: List<HighlightSpan>) {
        _snapshot.update { snap ->
            val nextMap = snap.highlightsById.toMutableMap()
            if (spans.isEmpty()) nextMap.remove(itemId) else nextMap[itemId] = spans
            snap.copy(highlightsById = nextMap)
        }
        ioScope.launch {
            val db = writableDatabase
            db.beginTransaction()
            try {
                db.delete("highlights", "item_id = ?", arrayOf(itemId))
                val now = System.currentTimeMillis()
                for (sp in spans) {
                    val cv = ContentValues().apply {
                        put("id", sp.id)
                        put("item_id", sp.itemId)
                        put("subject", sp.subject.id)
                        put("scope", sp.scope)
                        put("start_idx", sp.start)
                        put("end_idx", sp.end)
                        put("color", sp.color.id)
                        put("snippet", sp.snippet)
                        put("created_at", now)
                    }
                    db.insert("highlights", null, cv)
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    fun replaceAllHighlights(newMap: Map<String, List<HighlightSpan>>) {
        val cleaned = newMap.filterValues { it.isNotEmpty() }
        _snapshot.update { it.copy(highlightsById = cleaned) }
        ioScope.launch {
            val db = writableDatabase
            db.beginTransaction()
            try {
                db.delete("highlights", null, null)
                val now = System.currentTimeMillis()
                for ((_, list) in cleaned) {
                    for (sp in list) {
                        val cv = ContentValues().apply {
                            put("id", sp.id)
                            put("item_id", sp.itemId)
                            put("subject", sp.subject.id)
                            put("scope", sp.scope)
                            put("start_idx", sp.start)
                            put("end_idx", sp.end)
                            put("color", sp.color.id)
                            put("snippet", sp.snippet)
                            put("created_at", now)
                        }
                        db.insert("highlights", null, cv)
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    fun importBackupSnapshot(
        states: Map<String, QuestionUserState>,
        highlights: Map<String, List<HighlightSpan>>,
        merge: Boolean
    ) {
        _snapshot.update { cur ->
            val mergedStates = if (merge) cur.statesById.toMutableMap().apply { putAll(states) } else states
            val mergedHls = if (merge) cur.highlightsById.toMutableMap().apply { putAll(highlights) } else highlights
            cur.copy(statesById = mergedStates, highlightsById = mergedHls)
        }
        ioScope.launch {
            val snap = _snapshot.value
            val db = writableDatabase
            db.beginTransaction()
            try {
                if (!merge) {
                    db.delete("question_state", null, null)
                    db.delete("highlights", null, null)
                }
                for (st in snap.statesById.values) persistQuestionState(st)
                db.delete("highlights", null, null)
                val now = System.currentTimeMillis()
                for ((_, list) in snap.highlightsById) {
                    for (sp in list) {
                        val cv = ContentValues().apply {
                            put("id", sp.id)
                            put("item_id", sp.itemId)
                            put("subject", sp.subject.id)
                            put("scope", sp.scope)
                            put("start_idx", sp.start)
                            put("end_idx", sp.end)
                            put("color", sp.color.id)
                            put("snippet", sp.snippet)
                            put("created_at", now)
                        }
                        db.insert("highlights", null, cv)
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    companion object {
        private const val DB_NAME = "k82_viva_study.db"
        private const val DB_VERSION = 2
    }
}
