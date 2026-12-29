package com.lianleme.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WorkoutGeneratorTest {
    private fun library(durationSec: Int = 40) = ExerciseCatalog.all.map {
        Exercise(it, ExerciseProgress(it.id, currentDurationSec = durationSec))
    }

    private fun forManySeeds(block: (WorkoutGenerator) -> Unit) =
        repeat(200) { block(WorkoutGenerator(Random(it))) }

    private fun forEachKind(block: (WorkoutGenerator, Equipment, WorkoutPreset) -> Unit) = forManySeeds { generator ->
        Equipment.entries.forEach { equipment ->
            WorkoutPreset.entries.forEach { preset -> block(generator, equipment, preset) }
        }
    }

    private fun WorkoutPlan.infos() = exerciseIds.map(ExerciseCatalog::get)

    @Test
    fun `quick start covers all four categories without repeats`() = forEachKind { generator, equipment, preset ->
        val plan = generator.generate(preset, equipment, library())
        assertEquals(Category.entries.toSet(), plan.infos().map { it.category }.toSet())
        assertEquals(plan.exerciseIds.size, plan.exerciseIds.toSet().size)
        assertTrue(plan.exerciseIds.size in 4..5)
    }

    @Test
    fun `a workout never mixes dumbbells and bands`() = forEachKind { generator, equipment, preset ->
        fun check(plan: WorkoutPlan) {
            assertEquals(setOf(equipment), plan.infos().map { it.equipment }.toSet())
            assertEquals(equipment, plan.equipment)
        }
        val plan = generator.generate(preset, equipment, library())
        check(plan)
        check(generator.generate(preset, equipment, library(), avoid = plan.exerciseIds.toSet()))
        // Swapping the same place again and again must not run out into the other kind.
        plan.exerciseIds.indices.forEach { index ->
            var current = plan
            repeat(12) { current = generator.swapOne(current, index)?.also(::check) ?: current }
        }
        Category.entries.forEach { check(generator.generate(preset, equipment, library(), it)) }
    }

    @Test
    fun `quick start never works the same body zone back to back, even across rounds`() =
        forEachKind { generator, equipment, preset ->
            val plan = generator.generate(preset, equipment, library())
            val zones = plan.steps(library()).map { ExerciseCatalog[it.exerciseId].category.zone }
            zones.zipWithNext().forEach { (a, b) -> assertNotEquals("$zones", a, b) }
        }

    @Test
    fun `category filter only picks from that category`() = forEachKind { generator, equipment, preset ->
        Category.entries.forEach { category ->
            val plan = generator.generate(preset, equipment, library(), category)
            assertTrue(plan.infos().all { it.category == category })
            assertTrue(plan.exerciseIds.size in 4..5)
        }
    }

    @Test
    fun `5 minute preset is a single round close to 5 minutes at every usual tier`() =
        forEachKind { generator, equipment, _ ->
            listOf(40, 45, 60).forEach { duration ->
                val lib = library(duration)
                val plan = generator.generate(WorkoutPreset.FIVE, equipment, lib)
                assertEquals(1, plan.rounds)
                assertTrue(plan.totalSeconds(lib) in 255..330)
            }
        }

    @Test
    fun `10 minute preset is two rounds close to 10 minutes at every usual tier`() =
        forEachKind { generator, equipment, _ ->
            listOf(40, 45, 60).forEach { duration ->
                val lib = library(duration)
                val plan = generator.generate(WorkoutPreset.TEN, equipment, lib)
                assertEquals(2, plan.rounds)
                assertTrue(plan.totalSeconds(lib) in 530..640)
            }
        }

    @Test
    fun `longer sets reduce the exercise count`() {
        val generator = WorkoutGenerator(Random(1))
        assertEquals(5, generator.generate(WorkoutPreset.FIVE, Equipment.DUMBBELL, library(40)).exerciseIds.size)
        assertEquals(4, generator.generate(WorkoutPreset.FIVE, Equipment.DUMBBELL, library(60)).exerciseIds.size)
    }

    @Test
    fun `total time counts lead-in, sets and rests between sets only`() {
        val plan = WorkoutPlan(listOf("lateral_raise", "goblet_squat"), rounds = 2)
        assertEquals(5 + 4 * 40 + 3 * 15, plan.totalSeconds(library()))
    }

    @Test
    fun `regenerating avoids the previous set when the pool allows it`() = forManySeeds { generator ->
        val first = generator.generate(WorkoutPreset.FIVE, Equipment.DUMBBELL, library())
        val second = generator.generate(WorkoutPreset.FIVE, Equipment.DUMBBELL, library(), avoid = first.exerciseIds.toSet())
        assertTrue(first.exerciseIds.intersect(second.exerciseIds.toSet()).isEmpty())
    }

    @Test
    fun `swapping one keeps position, category and the other exercises`() = forManySeeds { generator ->
        val plan = generator.generate(WorkoutPreset.FIVE, Equipment.DUMBBELL, library())
        val swapped = generator.swapOne(plan, 2)!!
        assertNotEquals(plan.exerciseIds[2], swapped.exerciseIds[2])
        assertFalse(swapped.exerciseIds[2] in plan.exerciseIds)
        assertEquals(
            ExerciseCatalog[plan.exerciseIds[2]].category,
            ExerciseCatalog[swapped.exerciseIds[2]].category,
        )
        assertEquals(
            plan.exerciseIds.filterIndexed { i, _ -> i != 2 },
            swapped.exerciseIds.filterIndexed { i, _ -> i != 2 },
        )
    }

    @Test
    fun `swapping returns null when the category is exhausted`() {
        val arms = ExerciseCatalog.of(Equipment.DUMBBELL).filter { it.category == Category.ARMS }.map { it.id }
        assertNull(WorkoutGenerator(Random(1)).swapOne(WorkoutPlan(arms), 0))
    }

    @Test
    fun `steps use each exercise's own duration and flag side switches`() {
        val lib = library().map {
            if (it.id == "reverse_lunge") it.copy(progress = it.progress.copy(currentDurationSec = 60)) else it
        }
        val steps = WorkoutPlan(listOf("reverse_lunge", "lateral_raise"), rounds = 2).steps(lib)
        assertEquals(listOf(60, 40, 60, 40), steps.map { it.durationSec })
        assertEquals(listOf(true, false, true, false), steps.map { it.switchSides })
    }
}
