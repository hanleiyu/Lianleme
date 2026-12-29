package com.lianleme.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementsTest {
    private fun totals(
        sets: Map<Category, Int> = emptyMap(),
        graduated: Int = 0,
        endurance: Int = 0,
        weight: Double = 0.0,
        bands: Int = 0,
        swims: Int = 0,
        checkIns: Int = 0,
    ) = TrainingTotals(sets, graduated, endurance, weight, bands, swims, checkIns)

    @Test
    fun `ten tracks each have five ascending thresholds`() {
        assertEquals(10, AchievementTrack.entries.size)
        AchievementTrack.entries.forEach {
            assertEquals(5, it.thresholds.size)
            assertEquals(it.thresholds.sorted(), it.thresholds)
        }
    }

    @Test
    fun `level flips exactly at each threshold for every track`() {
        AchievementTrack.entries.forEach { track ->
            track.thresholds.forEachIndexed { i, threshold ->
                assertEquals("$track", i, track.levelFor(threshold - 0.1))
                assertEquals("$track", i + 1, track.levelFor(threshold))
            }
        }
    }

    @Test
    fun `thresholds match the product spec`() {
        val sets = listOf(10.0, 30.0, 60.0, 120.0, 200.0)
        assertEquals(sets, AchievementTrack.SHOULDER_BACK_SETS.thresholds)
        assertEquals(sets, AchievementTrack.TOTAL_CHECK_INS.thresholds)
        val exercises = listOf(3.0, 10.0, 20.0, 32.0, 44.0)
        assertEquals(exercises, AchievementTrack.GRADUATIONS.thresholds)
        assertEquals(exercises, AchievementTrack.ENDURANCE.thresholds)
        assertEquals("the top level is the whole catalog", ExerciseCatalog.all.size.toDouble(), exercises.last(), 0.0)
        assertEquals(listOf(1.5, 2.0, 3.0, 5.0, 8.0), AchievementTrack.WEIGHT.thresholds)
        assertEquals(listOf(1.0, 5.0, 15.0, 30.0, 60.0), AchievementTrack.BAND_SESSIONS.thresholds)
        assertEquals(listOf(1.0, 5.0, 15.0, 30.0, 50.0), AchievementTrack.SWIMS.thresholds)
    }

    @Test
    fun `totals aggregate sets per category plus graduation and endurance counts`() {
        val exercises = ExerciseCatalog.all.map {
            Exercise(
                it,
                ExerciseProgress(
                    it.id,
                    currentDurationSec = if (it.category == Category.ARMS) 45 else 40,
                    completedSetsCount = 2,
                ),
            )
        }
        val graduations = ExerciseCatalog.all.filter { it.category == Category.CORE }
            .flatMap { listOf(Graduation(it, 1.5), Graduation(it, 2.0)) }
        val totals = TrainingTotals.from(
            exercises, graduations, heaviestWeightKg = 2.0, bandSessions = 4, yearlySwims = 3, totalCheckIns = 9,
        )
        assertEquals("9 dumbbell and 4 band exercises", 26, totals.setsByCategory[Category.LOWER])
        assertEquals("7 dumbbell and 6 band exercises", 26, totals.setsByCategory[Category.SHOULDER_BACK])
        assertEquals("each exercise counts once", 9, totals.graduatedCount)
        assertEquals(9, totals.enduranceCount)
        assertEquals(4, totals.bandSessions)
        assertEquals(9, totals.totalCheckIns)
    }

    @Test
    fun `status reports progress toward the next level`() {
        val status = Achievements.statuses(totals(sets = mapOf(Category.ARMS to 15)), emptyMap())
            .single { it.track == AchievementTrack.ARMS_SETS }
        assertEquals(1, status.level)
        assertEquals(30.0, status.nextThreshold!!, 0.0)
        assertEquals(0.5f, status.fraction, 0.001f)
    }

    @Test
    fun `maxed track has no next threshold and a full bar`() {
        val status = Achievements.statuses(totals(swims = 80), emptyMap())
            .single { it.track == AchievementTrack.SWIMS }
        assertEquals(5, status.level)
        assertNull(status.nextThreshold)
        assertEquals(1f, status.fraction, 0f)
    }

    @Test
    fun `band workouts move only their own track`() {
        val unlocked = Achievements.evaluate(totals(bands = 5), emptyMap()).unlocked
        assertEquals(setOf(AchievementTrack.BAND_SESSIONS), unlocked.map { it.track }.toSet())
        val status = Achievements.statuses(totals(bands = 5), emptyMap()).single { it.track == AchievementTrack.BAND_SESSIONS }
        assertEquals("弹力带累计", status.track.title)
        assertEquals(2, status.level)
        assertEquals(15.0, status.nextThreshold!!, 0.0)
    }

    @Test
    fun `evaluation announces a level once`() {
        val now = totals(swims = 1)
        val first = Achievements.evaluate(now, emptyMap())
        assertEquals(listOf(AchievementTrack.SWIMS to 1), first.unlocked.map { it.track to it.level })
        assertTrue(Achievements.evaluate(now, first.levels).unlocked.isEmpty())
    }

    @Test
    fun `undoing a swim takes the level back so it can be earned again`() {
        val earned = Achievements.evaluate(totals(swims = 1), emptyMap()).levels
        val undone = Achievements.evaluate(totals(swims = 0), earned)
        assertEquals(0, undone.levels[AchievementTrack.SWIMS])
        assertEquals(1, Achievements.evaluate(totals(swims = 1), undone.levels).unlocked.size)
    }

    @Test
    fun `moving to a heavier dumbbell never takes graduation or endurance levels away`() {
        val earned = Achievements.evaluate(totals(graduated = 10, endurance = 10), emptyMap()).levels
        val later = totals(graduated = 0, endurance = 2)
        val levels = Achievements.statuses(later, earned).associate { it.track to it.level }
        assertEquals(2, levels[AchievementTrack.GRADUATIONS])
        assertEquals(2, levels[AchievementTrack.ENDURANCE])
        assertTrue(Achievements.evaluate(later, earned).unlocked.isEmpty())
    }
}
