package com.lianleme.app.domain

const val REST_SECONDS = 15
const val LEAD_IN_SECONDS = 5

enum class WorkoutPreset(val minutes: Int, val rounds: Int) {
    FIVE(5, 1);

    companion object {
        /** Old widgets and history still mention 10 minutes; those starts now open the 5 minute plan. */
        fun ofMinutes(minutes: Int): WorkoutPreset? = when (minutes) {
            5, 10 -> FIVE
            else -> null
        }
    }
}

data class WorkoutStep(val exerciseId: String, val durationSec: Int, val switchSides: Boolean)

/**
 * An ordered set of exercises repeated for [rounds].
 * [preset] is null for hand-picked workouts and single sets.
 */
data class WorkoutPlan(
    val exerciseIds: List<String>,
    val rounds: Int = 1,
    val preset: WorkoutPreset? = null,
    val isSingleSet: Boolean = false,
) {
    /** Every exercise of a plan uses the same equipment. */
    val equipment: Equipment get() = ExerciseCatalog[exerciseIds.first()].equipment

    fun steps(library: List<Exercise>): List<WorkoutStep> {
        val byId = library.associateBy { it.id }
        val round = exerciseIds.mapNotNull(byId::get).map {
            WorkoutStep(it.id, it.progress.currentDurationSec, it.info.isUnilateral)
        }
        return List(rounds) { round }.flatten()
    }

    fun totalSeconds(library: List<Exercise>): Int = totalSeconds(steps(library).map { it.durationSec })

    companion object {
        fun totalSeconds(setDurations: List<Int>): Int =
            LEAD_IN_SECONDS + setDurations.sum() + (setDurations.size - 1).coerceAtLeast(0) * REST_SECONDS
    }
}
