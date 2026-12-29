package com.lianleme.app.domain

import kotlin.math.abs
import kotlin.random.Random

class WorkoutGenerator(private val random: Random = Random.Default) {

    /**
     * Picks 4 or 5 exercises for [equipment], whichever lands closer to the preset length.
     * Exercises in [avoid] are used only when a category has nothing else left.
     */
    fun generate(
        preset: WorkoutPreset,
        equipment: Equipment,
        library: List<Exercise>,
        category: Category? = null,
        avoid: Set<String> = emptySet(),
    ): WorkoutPlan {
        val pools = library.filter { it.info.equipment == equipment }.shuffled(random)
            .sortedBy { it.id in avoid }
            .groupBy { it.info.category }

        val picks = if (category == null) {
            // Legs take the fifth slot: it is the largest group and separates the two upper-body picks.
            Category.entries.mapNotNull { pools[it]?.first() } + listOfNotNull(pools[Category.LOWER]?.getOrNull(1))
        } else {
            pools[category].orEmpty().take(MAX_EXERCISES)
        }

        val targetSeconds = preset.minutes * 60
        val chosen = (MIN_EXERCISES..MAX_EXERCISES)
            .map(picks::take)
            .minBy { candidate ->
                val sets = List(preset.rounds) { candidate.map { it.progress.currentDurationSec } }.flatten()
                abs(WorkoutPlan.totalSeconds(sets) - targetSeconds)
            }

        return WorkoutPlan(
            exerciseIds = arrange(chosen.map { it.info }, wraps = preset.rounds > 1).map { it.id },
            rounds = preset.rounds,
            preset = preset,
        )
    }

    /** Replaces one exercise with an unused one of the same category and equipment, or returns null if none is left. */
    fun swapOne(plan: WorkoutPlan, index: Int): WorkoutPlan? {
        val replacement = swapCandidates(plan, index).randomOrNull(random) ?: return null
        return plan.copy(
            exerciseIds = plan.exerciseIds.toMutableList().also { it[index] = replacement.id },
        )
    }

    private fun arrange(exercises: List<ExerciseInfo>, wraps: Boolean): List<ExerciseInfo> =
        permutations(exercises.shuffled(random)).minBy { order ->
            val neighbours = order.zipWithNext() +
                if (wraps && order.size > 1) listOf(order.last() to order.first()) else emptyList()
            neighbours.sumOf { (a, b) ->
                var cost = 0
                if (a.category.zone == b.category.zone) cost += 10
                if (a.isUnilateral && b.isUnilateral) cost += 1
                cost
            }
        }

    private fun <T> permutations(items: List<T>): List<List<T>> =
        if (items.size <= 1) {
            listOf(items)
        } else {
            items.indices.flatMap { i ->
                permutations(items.filterIndexed { j, _ -> j != i }).map { listOf(items[i]) + it }
            }
        }

    companion object {
        const val MIN_EXERCISES = 4
        const val MAX_EXERCISES = 5

        fun swapCandidates(plan: WorkoutPlan, index: Int): List<ExerciseInfo> {
            val current = ExerciseCatalog[plan.exerciseIds[index]]
            return ExerciseCatalog.of(current.equipment)
                .filter { it.category == current.category && it.id !in plan.exerciseIds }
        }
    }
}
