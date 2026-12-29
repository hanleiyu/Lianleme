package com.lianleme.app.domain

enum class AchievementGroup(val label: String) {
    STRENGTH("力量"), MOVES("动作"), SWIM("游泳"), RESILIENCE("韧性")
}

/**
 * Each track measures one number against five thresholds.
 *
 * [keepsLevel] marks tracks whose number can legitimately drop (a corrected rating takes back a
 * graduation, a tiring day shortens sets); an earned level survives that. The other numbers only
 * drop when something is undone or a new year starts, and the level follows.
 */
enum class AchievementTrack(
    val title: String,
    val group: AchievementGroup,
    val unit: String,
    val thresholds: List<Double>,
    val keepsLevel: Boolean = false,
) {
    SHOULDER_BACK_SETS("肩背累计", AchievementGroup.STRENGTH, "组", SET_THRESHOLDS),
    ARMS_SETS("手臂累计", AchievementGroup.STRENGTH, "组", SET_THRESHOLDS),
    LOWER_SETS("下肢累计", AchievementGroup.STRENGTH, "组", SET_THRESHOLDS),
    CORE_SETS("核心累计", AchievementGroup.STRENGTH, "组", SET_THRESHOLDS),
    GRADUATIONS("动作毕业数", AchievementGroup.MOVES, "个", EXERCISE_THRESHOLDS, keepsLevel = true),
    ENDURANCE("耐力升档", AchievementGroup.MOVES, "个", EXERCISE_THRESHOLDS, keepsLevel = true),
    WEIGHT("哑铃重量", AchievementGroup.STRENGTH, "kg", listOf(1.5, 2.0, 3.0, 5.0, 8.0)),
    BAND_SESSIONS("弹力带累计", AchievementGroup.STRENGTH, "次", listOf(1.0, 5.0, 15.0, 30.0, 60.0)),
    SWIMS("游泳成长", AchievementGroup.SWIM, "次", listOf(1.0, 5.0, 15.0, 30.0, 50.0)),
    TOTAL_CHECK_INS("累计开练", AchievementGroup.RESILIENCE, "次", SET_THRESHOLDS);

    fun levelFor(value: Double): Int = thresholds.count { value >= it }

    companion object {
        const val MAX_LEVEL = 5
    }
}

private val SET_THRESHOLDS get() = listOf(10.0, 30.0, 60.0, 120.0, 200.0)

/** Ends at the size of the catalog. */
private val EXERCISE_THRESHOLDS get() = listOf(3.0, 10.0, 20.0, 32.0, 44.0)

data class TrainingTotals(
    val setsByCategory: Map<Category, Int>,
    val graduatedCount: Int,
    val enduranceCount: Int,
    val heaviestWeightKg: Double,
    val bandSessions: Int,
    val yearlySwims: Int,
    val totalCheckIns: Int,
) {
    fun valueOf(track: AchievementTrack): Double = when (track) {
        AchievementTrack.SHOULDER_BACK_SETS -> sets(Category.SHOULDER_BACK)
        AchievementTrack.ARMS_SETS -> sets(Category.ARMS)
        AchievementTrack.LOWER_SETS -> sets(Category.LOWER)
        AchievementTrack.CORE_SETS -> sets(Category.CORE)
        AchievementTrack.GRADUATIONS -> graduatedCount.toDouble()
        AchievementTrack.ENDURANCE -> enduranceCount.toDouble()
        AchievementTrack.WEIGHT -> heaviestWeightKg
        AchievementTrack.BAND_SESSIONS -> bandSessions.toDouble()
        AchievementTrack.SWIMS -> yearlySwims.toDouble()
        AchievementTrack.TOTAL_CHECK_INS -> totalCheckIns.toDouble()
    }

    private fun sets(category: Category) = (setsByCategory[category] ?: 0).toDouble()

    companion object {
        const val ENDURANCE_SECONDS = 45

        fun from(
            exercises: List<Exercise>,
            graduations: List<Graduation>,
            heaviestWeightKg: Double,
            bandSessions: Int,
            yearlySwims: Int,
            totalCheckIns: Int,
        ) = TrainingTotals(
            setsByCategory = exercises.groupBy { it.info.category }
                .mapValues { (_, list) -> list.sumOf { it.progress.completedSetsCount } },
            graduatedCount = graduations.distinctBy { it.info.id }.size,
            enduranceCount = exercises.count { it.progress.currentDurationSec >= ENDURANCE_SECONDS },
            heaviestWeightKg = heaviestWeightKg,
            bandSessions = bandSessions,
            yearlySwims = yearlySwims,
            totalCheckIns = totalCheckIns,
        )
    }
}

data class TrackStatus(
    val track: AchievementTrack,
    val value: Double,
    val level: Int,
    val nextThreshold: Double?,
    val fraction: Float,
)

data class Unlock(val track: AchievementTrack, val level: Int)

data class Evaluation(val levels: Map<AchievementTrack, Int>, val unlocked: List<Unlock>)

object Achievements {
    fun statuses(totals: TrainingTotals, savedLevels: Map<AchievementTrack, Int>): List<TrackStatus> =
        AchievementTrack.entries.map { track ->
            val value = totals.valueOf(track)
            val level = level(track, value, savedLevels)
            val next = track.thresholds.getOrNull(level)
            TrackStatus(track, value, level, next, if (next == null) 1f else (value / next).toFloat().coerceIn(0f, 1f))
        }

    /** Compares current totals with the levels saved last time and reports what is new. */
    fun evaluate(totals: TrainingTotals, savedLevels: Map<AchievementTrack, Int>): Evaluation {
        val levels = AchievementTrack.entries.associateWith { level(it, totals.valueOf(it), savedLevels) }
        val unlocked = levels.filter { (track, level) -> level > (savedLevels[track] ?: 0) }
            .map { (track, level) -> Unlock(track, level) }
        return Evaluation(levels, unlocked)
    }

    private fun level(track: AchievementTrack, value: Double, savedLevels: Map<AchievementTrack, Int>): Int {
        val current = track.levelFor(value)
        return if (track.keepsLevel) maxOf(current, savedLevels[track] ?: 0) else current
    }
}
