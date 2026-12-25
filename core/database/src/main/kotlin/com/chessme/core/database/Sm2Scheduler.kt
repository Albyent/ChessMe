package com.chessme.core.database

import kotlin.math.roundToInt

/**
 * Pure-Kotlin SM-2 spaced-repetition scheduler.
 * Used for both opening repertoire line drills and lesson mastery reviews.
 */
object Sm2Scheduler {

    data class ScheduleResult(
        val easeFactor: Double,
        val intervalDays: Int,
        val repetitions: Int,
        val nextDueEpochDay: Long
    )

    /**
     * @param quality 0..5 (0-2 = failed/reset, 3 = hard, 4 = good, 5 = effortless)
     */
    fun review(
        currentEase: Double,
        currentInterval: Int,
        currentRepetitions: Int,
        quality: Int,
        todayEpochDay: Long
    ): ScheduleResult {
        val q = quality.coerceIn(0, 5)
        var ef = currentEase + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))
        if (ef < 1.3) ef = 1.3

        val (nextReps, nextInterval) = if (q < 3) {
            0 to 1
        } else {
            val reps = currentRepetitions + 1
            val interval = when (reps) {
                1 -> 1
                2 -> 6
                else -> (currentInterval * ef).roundToInt().coerceAtLeast(1)
            }
            reps to interval
        }

        return ScheduleResult(
            easeFactor = ef,
            intervalDays = nextInterval,
            repetitions = nextReps,
            nextDueEpochDay = todayEpochDay + nextInterval
        )
    }
}
