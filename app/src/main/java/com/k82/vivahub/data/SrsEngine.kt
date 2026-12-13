package com.k82.vivahub.data

import com.k82.vivahub.model.QuestionUserState
import kotlin.math.max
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
        var reps = current.srsReps
        var intervalDays = current.srsIntervalDays
        var ease = current.srsEase.takeIf { it > 1.0 } ?: 2.5
        var lapses = current.srsLapses

        when (grade) {
            SrsGrade.AGAIN -> {
                reps = 0
                intervalDays = 10.0 / 1440.0 // 10 minutes
                ease = max(1.3, ease - 0.2)
                lapses += 1
            }
            SrsGrade.HARD -> {
                if (reps == 0) {
                    intervalDays = 0.5
                } else {
                    intervalDays = max(1.0, intervalDays * 1.2)
                }
                ease = max(1.3, ease - 0.15)
                reps += 1
            }
            SrsGrade.GOOD -> {
                intervalDays = when (reps) {
                    0 -> 1.0
                    1 -> 3.0
                    else -> max(1.0, round(intervalDays * ease))
                }
                reps += 1
            }
            SrsGrade.EASY -> {
                intervalDays = when (reps) {
                    0 -> 4.0
                    1 -> 6.0
                    else -> max(2.0, round(intervalDays * ease * 1.3))
                }
                ease += 0.15
                reps += 1
            }
        }

        val dueMs = nowMs + (intervalDays * DAY_MS).toLong()
        return current.copy(
            srsReps = reps,
            srsIntervalDays = intervalDays,
            srsEase = ease,
            srsDueMs = dueMs,
            srsLapses = lapses,
            mastered = if (grade == SrsGrade.EASY || (grade == SrsGrade.GOOD && reps >= 2)) true else current.mastered
        )
    }

    fun formatInterval(days: Double): String {
        if (days < 1.0) {
            val mins = max(1, round(days * 1440.0).toInt())
            return if (mins < 60) "${mins}m" else "${max(1, mins / 60)}h"
        }
        val d = round(days).toInt()
        return when {
            d < 14 -> "${d}d"
            d < 60 -> "${max(2, round(d / 7.0).toInt())}w"
            else -> "${max(2, round(d / 30.0).toInt())}mo"
        }
    }

    fun isDue(state: QuestionUserState?, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (state == null || state.srsDueMs <= 0L) return false
        return state.srsDueMs <= nowMs
    }

    fun isNew(state: QuestionUserState?): Boolean = state == null || (state.srsReps == 0 && state.srsDueMs <= 0L)
}
