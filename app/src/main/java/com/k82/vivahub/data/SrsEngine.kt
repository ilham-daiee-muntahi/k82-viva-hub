package com.k82.vivahub.data

import com.k82.vivahub.model.QuestionUserState
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

enum class SrsGrade(val id: String, val label: String) {
    AGAIN("again", "Again"),
    HARD("hard", "Hard"),
    GOOD("good", "Good"),
    EASY("easy", "Easy")
}

object SrsEngine {
    const val DAY_MS = 86_400_000L

    fun nextState(
        current: QuestionUserState,
        grade: SrsGrade,
        nowMs: Long = System.currentTimeMillis()
    ): QuestionUserState {
        val ease0 = current.srsEase.takeIf { it > 1.0 } ?: 2.5
        val int0 = current.srsIntervalDays
        val reps0 = current.srsReps
        val lapses0 = current.srsLapses

        var ease = ease0
        var interval = int0
        var reps = reps0
        var lapses = lapses0

        when (grade) {
            SrsGrade.AGAIN -> {
                reps = 0
                interval = 0.0
                lapses = lapses0 + 1
                ease = max(1.3, ((ease0 - 0.2) * 100.0).toInt() / 100.0)
                return current.copy(
                    srsReps = reps,
                    srsIntervalDays = interval,
                    srsEase = ease,
                    srsDueMs = nowMs,
                    srsLapses = lapses,
                    lastGrade = grade.id
                )
            }
            SrsGrade.HARD -> {
                interval = if (reps0 == 0) 0.5 else max(1.0, round(int0 * 1.2))
                reps = reps0 + 1
                ease = max(1.3, ((ease0 - 0.15) * 100.0).toInt() / 100.0)
            }
            SrsGrade.GOOD -> {
                interval = when (reps0) {
                    0 -> 1.0
                    1 -> 6.0
                    else -> max(1.0, round(int0 * ease0))
                }
                reps = reps0 + 1
            }
            SrsGrade.EASY -> {
                interval = when (reps0) {
                    0 -> 4.0
                    1 -> 10.0
                    else -> max(int0 + 1.0, round(int0 * ease0 * 1.3))
                }
                reps = reps0 + 1
                ease = min(3.0, ((ease0 + 0.15) * 100.0).toInt() / 100.0)
            }
        }

        val dueMs = nowMs + round(interval * DAY_MS).toLong()
        return current.copy(
            srsReps = reps,
            srsIntervalDays = interval,
            srsEase = ease,
            srsDueMs = dueMs,
            srsLapses = lapses,
            lastGrade = grade.id
        )
    }

    fun formatInterval(days: Double): String {
        if (days <= 0.0) return "Now"
        if (days < 1.0) return "12h"
        val d = round(days).toInt()
        if (d < 30) return "${d}d"
        if (d < 365) {
            val mo = (d / 30.0)
            val txt = String.format("%.1f", mo).removeSuffix(".0")
            return "${txt}mo"
        }
        val yr = (d / 365.0)
        val txt = String.format("%.1f", yr).removeSuffix(".0")
        return "${txt}y"
    }

    fun isDue(state: QuestionUserState?, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (state == null || (state.srsReps == 0 && state.srsDueMs <= 0L && state.srsLapses == 0)) return false
        return state.srsDueMs <= nowMs
    }

    fun isNew(state: QuestionUserState?): Boolean =
        state == null || (state.srsReps == 0 && state.srsDueMs <= 0L && state.srsLapses == 0)

    fun isDueOrNew(state: QuestionUserState?, nowMs: Long = System.currentTimeMillis()): Boolean =
        isNew(state) || isDue(state, nowMs)

    fun statusLabel(state: QuestionUserState?, nowMs: Long = System.currentTimeMillis()): String {
        if (isNew(state)) return "Anki: New"
        if (state!!.srsDueMs <= nowMs) return "Anki: Due"
        val daysLeft = max(1, kotlin.math.ceil((state.srsDueMs - nowMs).toDouble() / DAY_MS).toInt())
        return "Anki: ${formatInterval(daysLeft.toDouble())}"
    }
}
