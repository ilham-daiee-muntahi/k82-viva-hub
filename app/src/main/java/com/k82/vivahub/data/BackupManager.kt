package com.k82.vivahub.data

import com.k82.vivahub.model.HighlightColor
import com.k82.vivahub.model.HighlightSpan
import com.k82.vivahub.model.QuestionUserState
import com.k82.vivahub.model.StudyProgress
import com.k82.vivahub.model.StudyStateSnapshot
import com.k82.vivahub.model.Subject
import org.json.JSONArray
import org.json.JSONObject

object BackupManager {

    fun exportUnifiedJson(snapshot: StudyStateSnapshot): String {
        val progress = JSONObject()
        val bookmarks = JSONObject()
        val notes = JSONObject()
        val srs = JSONObject()

        for ((id, st) in snapshot.statesById) {
            if (st.progress != StudyProgress.UNSEEN) {
                progress.put(id, st.progress.dbValue)
            }
            if (st.bookmarked) bookmarks.put(id, true)
            if (st.note.isNotBlank()) notes.put(id, st.note)
            if (st.srsReps > 0 || st.srsDueMs > 0L || st.srsLapses > 0) {
                srs.put(
                    id,
                    JSONObject().apply {
                        put("reps", st.srsReps)
                        put("interval", st.srsIntervalDays)
                        put("ease", st.srsEase)
                        put("due", st.srsDueMs)
                        put("lapses", st.srsLapses)
                        if (st.lastGrade.isNotBlank()) put("lastGrade", st.lastGrade)
                    }
                )
            }
        }

        val highlights = JSONObject()
        for ((id, list) in snapshot.highlightsById) {
            if (list.isEmpty()) continue
            val arr = JSONArray()
            for (h in list) {
                arr.put(
                    JSONObject().apply {
                        put("id", h.id)
                        put("scope", h.scope)
                        put("start", h.start)
                        put("end", h.end)
                        put("color", h.color.id)
                        put("text", h.snippet)
                    }
                )
            }
            highlights.put(id, arr)
        }

        return JSONObject().apply {
            put("app", "k82-viva-hub")
            put("formatVersion", 3)
            put("exportedAt", System.currentTimeMillis())
            put("progress", progress)
            put("bookmarks", bookmarks)
            put("notes", notes)
            put("highlights", highlights)
            put("srs", srs)
        }.toString(2)
    }

    data class ImportedBackup(
        val states: Map<String, QuestionUserState>,
        val highlights: Map<String, List<HighlightSpan>>,
        val itemCount: Int,
        val highlightCount: Int
    )

    fun parseBackupJson(rawJson: String): ImportedBackup {
        val obj = JSONObject(rawJson)
        val progressObj = obj.optJSONObject("progress") ?: JSONObject()
        val bookmarksObj = obj.optJSONObject("bookmarks") ?: JSONObject()
        val notesObj = obj.optJSONObject("notes") ?: JSONObject()
        val srsObj = obj.optJSONObject("srs") ?: JSONObject()
        val hlObj = obj.optJSONObject("highlights") ?: JSONObject()

        val allIds = linkedSetOf<String>()
        progressObj.keys().forEach { allIds.add(it) }
        bookmarksObj.keys().forEach { allIds.add(it) }
        notesObj.keys().forEach { allIds.add(it) }
        srsObj.keys().forEach { allIds.add(it) }

        val states = mutableMapOf<String, QuestionUserState>()
        for (id in allIds) {
            val rawProg = progressObj.opt(id)
            val progress = when (rawProg) {
                is Boolean -> if (rawProg) StudyProgress.MASTERED else StudyProgress.UNSEEN
                is String -> StudyProgress.fromDb(rawProg)
                else -> StudyProgress.UNSEEN
            }
            val s = srsObj.optJSONObject(id)
            val state = QuestionUserState(
                itemId = id,
                subject = Subject.inferFromItemId(id),
                progress = progress,
                bookmarked = bookmarksObj.optBoolean(id, false),
                note = notesObj.optString(id, ""),
                srsReps = s?.optInt("reps", 0) ?: 0,
                srsIntervalDays = s?.optDouble("interval", 0.0) ?: 0.0,
                srsEase = s?.optDouble("ease", 2.5) ?: 2.5,
                srsDueMs = s?.optLong("due", 0L) ?: 0L,
                srsLapses = s?.optInt("lapses", 0) ?: 0,
                lastGrade = s?.optString("lastGrade", "") ?: ""
            )
            states[id] = state
        }

        val highlights = mutableMapOf<String, List<HighlightSpan>>()
        var hlCount = 0
        hlObj.keys().forEach { itemId ->
            val arr = hlObj.optJSONArray(itemId) ?: return@forEach
            val subj = Subject.inferFromItemId(itemId)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val h = arr.optJSONObject(i) ?: continue
                    val start = h.optInt("start", 0)
                    val end = h.optInt("end", 0)
                    if (end <= start) continue
                    add(
                        HighlightSpan(
                            id = h.optString("id", "imp_${itemId}_$i"),
                            itemId = itemId,
                            subject = subj,
                            scope = h.optString("scope", "ans"),
                            start = start,
                            end = end,
                            color = HighlightColor.fromId(h.optString("color", "yellow")),
                            snippet = h.optString("text", "")
                        )
                    )
                }
            }
            if (list.isNotEmpty()) {
                highlights[itemId] = list
                hlCount += list.size
            }
        }

        return ImportedBackup(
            states = states,
            highlights = highlights,
            itemCount = states.size,
            highlightCount = hlCount
        )
    }
}
