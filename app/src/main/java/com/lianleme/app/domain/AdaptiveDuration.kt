package com.lianleme.app.domain

enum class Feel(val label: String) { EASY("轻松"), RIGHT("刚好"), TIRED("太累") }

enum class DurationChange { NONE, UP, DOWN, GRADUATED }

data class FeelOutcome(val progress: ExerciseProgress, val change: DurationChange)

object AdaptiveDuration {
    val TIERS = listOf(30, 40, 45, 60)
    const val EASY_STREAK_TO_LEVEL_UP = 3

    /**
     * Applies one rating to the progress as it was *before* the session was rated.
     * Always passing that baseline keeps re-rating idempotent.
     */
    fun apply(base: ExerciseProgress, feel: Feel, levelUpNow: Boolean = false): FeelOutcome = when (feel) {
        Feel.EASY -> {
            val streak = base.consecutiveEasyCount + 1
            if (levelUpNow || streak >= EASY_STREAK_TO_LEVEL_UP) {
                levelUp(base)
            } else {
                FeelOutcome(base.copy(consecutiveEasyCount = streak), DurationChange.NONE)
            }
        }
        Feel.RIGHT -> FeelOutcome(base.copy(consecutiveEasyCount = 0), DurationChange.NONE)
        Feel.TIRED -> {
            val lower = TIERS.lastOrNull { it < base.currentDurationSec }
            FeelOutcome(
                base.copy(
                    currentDurationSec = lower ?: base.currentDurationSec,
                    consecutiveEasyCount = 0,
                ),
                if (lower == null) DurationChange.NONE else DurationChange.DOWN,
            )
        }
    }

    private fun levelUp(base: ExerciseProgress): FeelOutcome {
        val higher = TIERS.firstOrNull { it > base.currentDurationSec }
        return when {
            higher != null -> FeelOutcome(
                base.copy(currentDurationSec = higher, consecutiveEasyCount = 0),
                DurationChange.UP,
            )
            base.isGraduatedAtCurrentWeight -> FeelOutcome(
                base.copy(consecutiveEasyCount = 0),
                DurationChange.NONE,
            )
            else -> FeelOutcome(
                base.copy(isGraduatedAtCurrentWeight = true, consecutiveEasyCount = 0),
                DurationChange.GRADUATED,
            )
        }
    }
}
