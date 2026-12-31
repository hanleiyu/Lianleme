package com.lianleme.app.domain

import com.lianleme.app.ui.FADE_MILLIS_PREVIEW
import com.lianleme.app.ui.FADE_MILLIS_WORKOUT
import com.lianleme.app.ui.FRAME_MILLIS
import com.lianleme.app.ui.fadeMillis
import com.lianleme.app.ui.figureHalfCycleMillis
import com.lianleme.app.ui.frameHoldMillis
import com.lianleme.app.ui.tempoFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseTempoTest {
    private val short = setOf(
        "calf_raise", "dumbbell_shrug", "band_pull_apart",
        "band_external_rotation", "standing_twist", "band_standing_twist",
    )
    private val lower = setOf(
        "goblet_squat", "dumbbell_squat", "sumo_squat", "reverse_lunge", "split_squat",
        "lateral_lunge", "romanian_deadlift", "dumbbell_thruster", "band_squat", "band_rdl",
        "band_good_morning", "band_split_squat",
    )
    private val balance = setOf("single_leg_deadlift", "dumbbell_halo")

    private fun expected(id: String) = when (id) {
        in short -> ExerciseTempo.SHORT
        in lower -> ExerciseTempo.LOWER
        in balance -> ExerciseTempo.BALANCE
        else -> ExerciseTempo.STANDARD
    }

    @Test
    fun `all 44 exercises use one of the four tempo tiers`() {
        assertEquals(44, ExerciseCatalog.all.size)
        assertEquals(6, short.size)
        assertEquals(12, lower.size)
        assertEquals(2, balance.size)
        val covered = short + lower + balance
        assertEquals(emptySet<String>(), covered - ExerciseCatalog.all.map { it.id }.toSet())

        ExerciseCatalog.all.forEach { exercise ->
            val tempo = expected(exercise.id)
            assertEquals(exercise.id, tempo, exercise.tempo)
            assertEquals(exercise.id, tempo.startMs, exercise.startFrameMs)
            assertEquals(exercise.id, tempo.peakMs, exercise.peakFrameMs)
        }
        assertEquals(24, ExerciseCatalog.all.count { it.tempo == ExerciseTempo.STANDARD })
    }

    @Test
    fun `each tier keeps its cycle length and stays longer than the fade`() {
        assertEquals(2900, ExerciseTempo.SHORT.cycleMs)
        assertEquals(3400, ExerciseTempo.STANDARD.cycleMs)
        assertEquals(4000, ExerciseTempo.LOWER.cycleMs)
        assertEquals(4600, ExerciseTempo.BALANCE.cycleMs)

        ExerciseCatalog.all.forEach { exercise ->
            assertTrue(exercise.id, exercise.startFrameMs > FADE_MILLIS_WORKOUT)
            assertTrue(exercise.id, exercise.peakFrameMs > FADE_MILLIS_WORKOUT)
            assertTrue(exercise.id, exercise.startFrameMs > FADE_MILLIS_PREVIEW)
            assertTrue(exercise.id, exercise.peakFrameMs > FADE_MILLIS_PREVIEW)
        }
    }

    @Test
    fun `unknown exercises fall back to the standard tempo`() {
        assertEquals(ExerciseTempo.STANDARD, tempoFor("not_an_exercise"))
        assertEquals(ExerciseTempo.STANDARD, tempoFor(null))
        assertEquals(ExerciseTempo.SHORT, tempoFor("calf_raise"))
    }

    @Test
    fun `preview holds every frame for 900 ms while workout uses start and peak`() {
        assertEquals(900, FRAME_MILLIS)
        assertEquals(900, frameHoldMillis("lateral_raise", 0, 2, fastPreview = true))
        assertEquals(900, frameHoldMillis("lateral_raise", 1, 2, fastPreview = true))
        assertEquals(1800, frameHoldMillis("lateral_raise", 0, 2, fastPreview = false))
        assertEquals(1600, frameHoldMillis("lateral_raise", 1, 2, fastPreview = false))
        assertEquals(1400, frameHoldMillis("calf_raise", 0, 2, fastPreview = false))
        assertEquals(1500, frameHoldMillis("calf_raise", 1, 2, fastPreview = false))
        assertEquals(1900, frameHoldMillis("goblet_squat", 0, 2, fastPreview = false))
        assertEquals(2100, frameHoldMillis("goblet_squat", 1, 2, fastPreview = false))
        assertEquals(2200, frameHoldMillis("dumbbell_halo", 0, 3, fastPreview = false))
        assertEquals(2400, frameHoldMillis("dumbbell_halo", 1, 3, fastPreview = false))
        assertEquals(2200, frameHoldMillis("dumbbell_halo", 2, 3, fastPreview = false))
        assertEquals(1800, frameHoldMillis("missing", 0, 2, fastPreview = false))
        assertEquals(1600, frameHoldMillis("missing", 1, 2, fastPreview = false))
    }

    @Test
    fun `figure half cycle averages the two holds and fade stays below the hold`() {
        assertEquals(900, figureHalfCycleMillis("lateral_raise", fastPreview = true))
        assertEquals(1700, figureHalfCycleMillis("lateral_raise", fastPreview = false))
        assertEquals(1450, figureHalfCycleMillis("calf_raise", fastPreview = false))
        assertEquals(2000, figureHalfCycleMillis("goblet_squat", fastPreview = false))
        assertEquals(2300, figureHalfCycleMillis("single_leg_deadlift", fastPreview = false))

        assertEquals(260, fadeMillis(900, fastPreview = true))
        assertEquals(420, fadeMillis(1400, fastPreview = false))
        assertEquals(199, fadeMillis(200, fastPreview = false))
        assertTrue(fadeMillis(1400, fastPreview = false) < 1400)
    }
}
