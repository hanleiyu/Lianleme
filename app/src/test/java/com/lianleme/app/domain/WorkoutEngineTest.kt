package com.lianleme.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutEngineTest {
    private val steps = listOf(
        WorkoutStep("reverse_lunge", 40, switchSides = true),
        WorkoutStep("lateral_raise", 30, switchSides = false),
    )

    private fun run(state: EngineState, millis: Long, tick: Long = 100): Pair<EngineState, List<Cue>> {
        var current = state
        val cues = mutableListOf<Cue>()
        var left = millis
        while (left > 0) {
            val (next, fired) = WorkoutEngine.advance(current, minOf(tick, left))
            current = next
            cues += fired
            left -= tick
        }
        return current to cues
    }

    @Test
    fun `runs lead-in, work, 15s rest, work and finishes without a trailing rest`() {
        var state = WorkoutEngine.start(steps)
        assertEquals(Phase.PREPARE, state.phase)
        state = run(state, 5_000).first
        assertEquals(Phase.WORK to 0, state.phase to state.index)
        state = run(state, 40_000).first
        assertEquals(Phase.REST to 1, state.phase to state.index)
        assertEquals(15, state.remainingSeconds)
        state = run(state, 15_000).first
        assertEquals(Phase.WORK to 1, state.phase to state.index)
        state = run(state, 30_000).first
        assertEquals(Phase.FINISHED, state.phase)
        assertEquals(listOf(0, 1), state.completedSteps)
        assertEquals(90_000L, state.activeMillis)
    }

    @Test
    fun `fires three ticks then start, one side switch, and an end cue`() {
        val (working, leadCues) = run(WorkoutEngine.start(steps), 5_000)
        assertEquals(listOf(Cue.TICK, Cue.TICK, Cue.TICK, Cue.START), leadCues)
        val (_, workCues) = run(working, 40_000)
        assertEquals(listOf(Cue.SWITCH_SIDE, Cue.TICK, Cue.TICK, Cue.TICK, Cue.END), workCues)
    }

    @Test
    fun `finishing fires the complete cue once`() {
        val (_, cues) = run(WorkoutEngine.start(steps), 120_000)
        assertEquals(1, cues.count { it == Cue.COMPLETE })
    }

    @Test
    fun `one oversized frame lands in the same place as many small ones`() {
        val small = run(WorkoutEngine.start(steps), 52_000).first
        val large = WorkoutEngine.advance(WorkoutEngine.start(steps), 52_000).first
        assertEquals(small, large)
    }

    @Test
    fun `paused state does not advance`() {
        val paused = WorkoutEngine.togglePause(WorkoutEngine.start(steps))
        assertEquals(paused, run(paused, 10_000).first)
        assertFalse(WorkoutEngine.togglePause(paused).paused)
    }

    @Test
    fun `skipping work moves to rest without completing the set`() {
        val working = run(WorkoutEngine.start(steps), 6_000).first
        val skipped = WorkoutEngine.skip(working)
        assertEquals(Phase.REST to 1, skipped.phase to skipped.index)
        assertTrue(skipped.completedSteps.isEmpty())
        val next = WorkoutEngine.skip(skipped)
        assertEquals(Phase.WORK to 1, next.phase to next.index)
        assertEquals(Phase.FINISHED, WorkoutEngine.skip(next).phase)
    }

    @Test
    fun `skipping while paused resumes the clock`() {
        val paused = WorkoutEngine.togglePause(run(WorkoutEngine.start(steps), 6_000).first)
        assertFalse(WorkoutEngine.skip(paused).paused)
    }

    @Test
    fun `second side is reported after the midpoint of a unilateral set`() {
        val working = run(WorkoutEngine.start(steps), 5_000).first
        assertFalse(run(working, 19_000).first.isSecondSide)
        assertTrue(run(working, 21_000).first.isSecondSide)
    }

    @Test
    fun `the demonstration mirrors only the second side of a unilateral set`() {
        val plan = listOf(
            WorkoutStep("reverse_lunge", 40, switchSides = true),
            WorkoutStep("split_squat", 40, switchSides = true),
            WorkoutStep("lateral_raise", 40, switchSides = false),
        )
        val prepare = WorkoutEngine.start(plan)
        assertFalse(prepare.mirrorDemonstration)

        val firstSide = run(prepare, 5_000).first
        assertEquals(Phase.WORK, firstSide.phase)
        assertFalse(firstSide.mirrorDemonstration)
        assertFalse(run(firstSide, 19_000).first.mirrorDemonstration)

        val secondSide = run(firstSide, 21_000).first
        assertTrue(secondSide.mirrorDemonstration)
        val paused = WorkoutEngine.togglePause(secondSide)
        assertTrue(paused.mirrorDemonstration)

        val rest = run(firstSide, 40_000).first
        assertEquals(Phase.REST, rest.phase)
        assertFalse(rest.mirrorDemonstration)

        val nextFirstSide = run(rest, 15_000).first
        assertEquals(Phase.WORK to "split_squat", nextFirstSide.phase to nextFirstSide.step.exerciseId)
        assertFalse(nextFirstSide.mirrorDemonstration)

        val bilateral = run(run(nextFirstSide, 40_000).first, 15_000).first
        assertEquals(Phase.WORK to "lateral_raise", bilateral.phase to bilateral.step.exerciseId)
        assertFalse(run(bilateral, 30_000).first.mirrorDemonstration)
    }
}
