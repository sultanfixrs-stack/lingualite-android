package com.sultanfixrs.lingualite.data.local

import kotlin.math.max
import kotlin.math.roundToInt

object SrsScheduler {
    private const val DAY_MS = 86_400_000L

    /**
     * quality: 0 = lupa/salah, 1 = ragu, 2 = ingat, 3 = sangat mudah
     */
    fun review(card: SrsCardEntity, quality: Int, nowEpochMs: Long = System.currentTimeMillis()): SrsCardEntity {
        val q = quality.coerceIn(0, 3)
        val newEase = max(1.3f, card.easeFactor + (when (q) {
            0 -> -0.25f
            1 -> -0.10f
            2 -> 0.0f
            else -> 0.15f
        }))

        val (newReps, newInterval) = if (q == 0) {
            0 to 0
        } else {
            val reps = card.repetitions + 1
            val interval = when (reps) {
                1 -> 1
                2 -> 3
                else -> (card.intervalDays * newEase).roundToInt().coerceAtLeast(4)
            }
            reps to interval
        }

        val dueOffset = if (newInterval == 0) 10 * 60_000L else newInterval * DAY_MS
        return card.copy(
            repetitions = newReps,
            intervalDays = newInterval,
            easeFactor = newEase,
            dueEpochMs = nowEpochMs + dueOffset,
            lastReviewedEpochMs = nowEpochMs
        )
    }
}
