package com.lianleme.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseCatalogTest {
    @Test
    fun `catalog holds 26 dumbbell and 18 band exercises`() {
        fun split(equipment: Equipment) = ExerciseCatalog.of(equipment).groupingBy { it.category }.eachCount()
        assertEquals(
            mapOf(Category.LOWER to 9, Category.SHOULDER_BACK to 7, Category.ARMS to 5, Category.CORE to 5),
            split(Equipment.DUMBBELL),
        )
        assertEquals(
            mapOf(Category.LOWER to 4, Category.SHOULDER_BACK to 6, Category.ARMS to 4, Category.CORE to 4),
            split(Equipment.BAND),
        )
        assertEquals(44, ExerciseCatalog.all.size)
    }

    @Test
    fun `band exercises are the agreed ones`() {
        val expected = mapOf(
            "band_pull_apart" to "弹力带扩胸拉背",
            "band_external_rotation" to "弹力带站姿肩外旋",
            "band_overhead_pulldown" to "弹力带过头下拉",
            "band_bent_over_row" to "踩带俯身划船",
            "band_lateral_raise" to "踩带侧平举",
            "band_upright_row" to "踩带直立划船",
            "band_bicep_curl" to "踩带二头弯举",
            "band_hammer_curl" to "踩带锤式弯举",
            "band_overhead_triceps" to "踩带颈后臂屈伸",
            "band_tricep_kickback" to "踩带俯身臂屈伸",
            "band_squat" to "踩带深蹲",
            "band_rdl" to "踩带罗马尼亚硬拉",
            "band_good_morning" to "踩带早安式",
            "band_split_squat" to "踩带分腿蹲",
            "band_wood_chopper" to "踩带斜上伐木",
            "band_side_bend" to "踩带站姿侧屈",
            "band_standing_twist" to "弹力带站姿转体",
            "band_overhead_side_bend" to "过头拉带侧屈",
        )
        val bands = ExerciseCatalog.of(Equipment.BAND)
        assertEquals(expected, bands.associate { it.id to it.name })
        assertEquals("badges keep the full name", expected.values.toList(), bands.map { it.shortName })
    }

    @Test
    fun `only bands have a tension cue, and they carry no weight`() {
        ExerciseCatalog.all.forEach {
            val isBand = it.equipment == Equipment.BAND
            assertEquals(it.name, isBand, it.tensionCue != null)
            assertEquals(it.name, if (isBand) "弹力带" else "2.5kg", it.loadLabel(it.weightWith(2.5)))
        }
    }

    @Test
    fun `ids are unique and safe to use as asset folder names`() {
        val ids = ExerciseCatalog.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { it.matches(Regex("[a-z]+(_[a-z]+)*")) })
    }

    @Test
    fun `lower body unilateral moves are flagged`() {
        val unilateral = ExerciseCatalog.all
            .filter { it.category == Category.LOWER && it.isUnilateral }
            .map { it.name }
            .toSet()
        assertEquals(setOf("哑铃后撤弓步", "哑铃分腿蹲", "高脚杯侧弓步", "单腿硬拉", "踩带分腿蹲"), unilateral)
    }

    @Test
    fun `every exercise has both cues and the action cue fits one line`() {
        ExerciseCatalog.all.forEach {
            assertTrue(it.name, it.startCue.isNotBlank())
            assertTrue(it.name, it.actionCue.length in 6..18)
        }
    }

    @Test
    fun `new progress starts at 40 seconds with 1_5 kg`() {
        val progress = ExerciseProgress("lateral_raise")
        assertEquals(40, progress.currentDurationSec)
        assertEquals(1.5, progress.weightKg, 0.0)
        assertEquals(0, progress.consecutiveEasyCount)
        assertEquals(0, progress.completedSetsCount)
    }
}
