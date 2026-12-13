package com.k82.vivahub.ui.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.k82.vivahub.data.StudyDatabase
import com.k82.vivahub.model.HighlightColor
import com.k82.vivahub.model.HighlightSpan
import com.k82.vivahub.model.Subject
import java.util.UUID

enum class HighlighterTool(val label: String) {
    PHRASE("Phrase"),
    LINE("Line"),
    ERASER("Eraser")
}

@Stable
class HighlighterController(private val db: StudyDatabase) {
    var active by mutableStateOf(false)
    var tool by mutableStateOf(HighlighterTool.PHRASE)
    var color by mutableStateOf(HighlightColor.YELLOW)
    var stylusOnly by mutableStateOf(false)
    var stylusAutoDetected by mutableStateOf(false)

    fun onStylusDetected() {
        if (!stylusAutoDetected) {
            stylusAutoDetected = true
            stylusOnly = true
        }
    }

    private val undoStack = mutableStateListOf<HistorySnapshot>()
    private val redoStack = mutableStateListOf<HistorySnapshot>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    private sealed interface HistorySnapshot {
        data class SingleItem(
            val itemId: String,
            val spans: List<HighlightSpan>,
            val label: String
        ) : HistorySnapshot

        data class AllItems(
            val map: Map<String, List<HighlightSpan>>,
            val label: String
        ) : HistorySnapshot
    }

    private fun pushUndo(entry: HistorySnapshot) {
        undoStack.add(entry)
        if (undoStack.size > MAX_HISTORY) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun commitRange(
        itemId: String,
        subject: Subject,
        scope: String,
        start: Int,
        end: Int,
        snippet: String,
        toggleIfExact: Boolean
    ): String {
        if (end <= start) return ""
        val existing = db.snapshot.value.highlightsFor(itemId)
        pushUndo(HistorySnapshot.SingleItem(itemId, existing.map { it.copy() }, "Highlight"))

        if (toggleIfExact) {
            val exactIdx = existing.indexOfFirst {
                it.scope == scope && it.start <= start && it.end >= end && it.color == color
            }
            if (exactIdx >= 0) {
                val target = existing[exactIdx]
                val next = existing.filterIndexed { idx, _ -> idx != exactIdx }.toMutableList()
                if (target.start < start) {
                    next.add(target.copy(id = "${target.id}a", end = start))
                }
                if (target.end > end) {
                    next.add(target.copy(id = "${target.id}b", start = end))
                }
                db.replaceHighlightsForItem(itemId, next)
                return "Highlight removed"
            }
        }

        val next = mutableListOf<HighlightSpan>()
        for (h in existing) {
            if (h.scope != scope || h.end <= start || h.start >= end) {
                next.add(h)
            } else {
                if (h.start < start) next.add(h.copy(id = "${h.id}a", end = start))
                if (h.end > end) next.add(h.copy(id = "${h.id}b", start = end))
            }
        }
        next.add(
            HighlightSpan(
                id = "h_${UUID.randomUUID().toString().take(8)}",
                itemId = itemId,
                subject = subject,
                scope = scope,
                start = start,
                end = end,
                color = color,
                snippet = snippet.take(160)
            )
        )
        db.replaceHighlightsForItem(itemId, next)
        return "Text highlighted"
    }

    fun eraseAt(itemId: String, scope: String, charOffset: Int): Boolean {
        val existing = db.snapshot.value.highlightsFor(itemId)
        val hit = existing.firstOrNull { it.scope == scope && charOffset in it.start until it.end }
            ?: return false
        pushUndo(HistorySnapshot.SingleItem(itemId, existing.map { it.copy() }, "Erase highlight"))
        db.replaceHighlightsForItem(itemId, existing.filterNot { it.id == hit.id })
        return true
    }

    fun eraseById(itemId: String, spanId: String): Boolean {
        val existing = db.snapshot.value.highlightsFor(itemId)
        if (existing.none { it.id == spanId }) return false
        pushUndo(HistorySnapshot.SingleItem(itemId, existing.map { it.copy() }, "Erase highlight"))
        db.replaceHighlightsForItem(itemId, existing.filterNot { it.id == spanId })
        return true
    }

    fun clearAllHighlights(): Int {
        val all = db.snapshot.value.highlightsById
        val count = all.values.sumOf { it.size }
        if (count == 0) return 0
        val copy = all.mapValues { (_, list) -> list.map { it.copy() } }
        pushUndo(HistorySnapshot.AllItems(copy, "Clear all highlights"))
        db.replaceAllHighlights(emptyMap())
        return count
    }

    fun undo(): Boolean {
        if (undoStack.isEmpty()) return false
        when (val entry = undoStack.removeAt(undoStack.lastIndex)) {
            is HistorySnapshot.SingleItem -> {
                val cur = db.snapshot.value.highlightsFor(entry.itemId).map { it.copy() }
                redoStack.add(HistorySnapshot.SingleItem(entry.itemId, cur, entry.label))
                db.replaceHighlightsForItem(entry.itemId, entry.spans)
            }
            is HistorySnapshot.AllItems -> {
                val cur = db.snapshot.value.highlightsById.mapValues { (_, list) -> list.map { it.copy() } }
                redoStack.add(HistorySnapshot.AllItems(cur, entry.label))
                db.replaceAllHighlights(entry.map)
            }
        }
        return true
    }

    fun redo(): Boolean {
        if (redoStack.isEmpty()) return false
        when (val entry = redoStack.removeAt(redoStack.lastIndex)) {
            is HistorySnapshot.SingleItem -> {
                val cur = db.snapshot.value.highlightsFor(entry.itemId).map { it.copy() }
                undoStack.add(HistorySnapshot.SingleItem(entry.itemId, cur, entry.label))
                db.replaceHighlightsForItem(entry.itemId, entry.spans)
            }
            is HistorySnapshot.AllItems -> {
                val cur = db.snapshot.value.highlightsById.mapValues { (_, list) -> list.map { it.copy() } }
                undoStack.add(HistorySnapshot.AllItems(cur, entry.label))
                db.replaceAllHighlights(entry.map)
            }
        }
        return true
    }

    companion object {
        private const val MAX_HISTORY = 50
    }
}
