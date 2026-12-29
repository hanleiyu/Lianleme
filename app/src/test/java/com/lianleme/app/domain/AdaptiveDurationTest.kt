package com.lianleme.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveDurationTest {
    private fun progress(duration: Int = 40, easy: Int = 0, graduated: Boolean = false) =
        ExerciseProgress("lateral_raise", duration, 1.5, easy, graduated, 7)

    @Test
    fun `easy increments the streak below three`() {
        val outcome = AdaptiveDuration.apply(progress(easy = 1), Feel.EASY)
        assertEquals(progress(easy = 2), outcome.progress)
        assertEquals(DurationChange.NONE, outcome.change)
    }

    @Test
    fun `third easy bumps exactly one tier and restarts the streak`() {
        listOf(30 to 40, 40 to 45, 45 to 60).forEach { (from, to) ->
            val outcome = AdaptiveDuration.apply(progress(from, easy = 2), Feel.EASY)
            assertEquals(progress(to, easy = 0), outcome.progress)
            assertEquals(DurationChange.UP, outcome.change)
        }
    }

    @Test
    fun `third easy at 60 seconds graduates`() {
        val outcome = AdaptiveDuration.apply(progress(60, easy = 2), Feel.EASY)
        assertTrue(outcome.progress.isGraduatedAtCurrentWeight)
        assertEquals(60, outcome.progress.currentDurationSec)
        assertEquals(DurationChange.GRADUATED, outcome.change)
    }

    @Test
    fun `an already graduated exercise does not graduate again`() {
        val outcome = AdaptiveDuration.apply(progress(60, easy = 2, graduated = true), Feel.EASY)
        assertEquals(DurationChange.NONE, outcome.change)
        assertTrue(outcome.progress.isGraduatedAtCurrentWeight)
    }

    @Test
    fun `level up now bumps on the first easy`() {
        val outcome = AdaptiveDuration.apply(progress(40), Feel.EASY, levelUpNow = true)
        assertEquals(progress(45), outcome.progress)
    }

    @Test
    fun `level up now never stacks with the automatic bump`() {
        val outcome = AdaptiveDuration.apply(progress(40, easy = 2), Feel.EASY, levelUpNow = true)
        assertEquals(45, outcome.progress.currentDurationSec)
    }

    @Test
    fun `level up now at 60 seconds graduates`() {
        val outcome = AdaptiveDuration.apply(progress(60), Feel.EASY, levelUpNow = true)
        assertEquals(DurationChange.GRADUATED, outcome.change)
    }

    @Test
    fun `level up now is ignored unless the feel was easy`() {
        val outcome = AdaptiveDuration.apply(progress(40), Feel.RIGHT, levelUpNow = true)
        assertEquals(40, outcome.progress.currentDurationSec)
    }

    @Test
    fun `just right breaks the consecutive easy streak but keeps the tier`() {
        val outcome = AdaptiveDuration.apply(progress(45, easy = 2), Feel.RIGHT)
        assertEquals(progress(45, easy = 0), outcome.progress)
    }

    @Test
    fun `too tired steps down one tier and resets the streak`() {
        listOf(60 to 45, 45 to 40, 40 to 30).forEach { (from, to) ->
            val outcome = AdaptiveDuration.apply(progress(from, easy = 2), Feel.TIRED)
            assertEquals(progress(to, easy = 0), outcome.progress)
            assertEquals(DurationChange.DOWN, outcome.change)
        }
    }

    @Test
    fun `too tired never goes below 30 seconds`() {
        val outcome = AdaptiveDuration.apply(progress(30, easy = 1), Feel.TIRED)
        assertEquals(progress(30), outcome.progress)
        assertEquals(DurationChange.NONE, outcome.change)
    }
}
