package com.lianleme.app.domain

enum class BodyZone { UPPER, LOWER, CORE }

enum class Category(val label: String, val zone: BodyZone) {
    SHOULDER_BACK("肩背", BodyZone.UPPER),
    ARMS("手臂", BodyZone.UPPER),
    LOWER("下肢", BodyZone.LOWER),
    CORE("核心", BodyZone.CORE),
}

/** A session uses one kind of equipment throughout. */
enum class Equipment(val label: String) { DUMBBELL("哑铃"), BAND("弹力带") }

/** Hold times for the start and peak frames of a demonstration loop. */
data class ExerciseTempo(val startMs: Int, val peakMs: Int) {
    val cycleMs: Int get() = startMs + peakMs
    val figureHalfCycleMs: Int get() = (startMs + peakMs) / 2

    companion object {
        val SHORT = ExerciseTempo(1400, 1500)
        val STANDARD = ExerciseTempo(1800, 1600)
        val LOWER = ExerciseTempo(1900, 2100)
        val BALANCE = ExerciseTempo(2200, 2400)
    }
}

/** Static catalog data. Everything that changes with training lives in [ExerciseProgress]. */
data class ExerciseInfo(
    val id: String,
    val name: String,
    val category: Category,
    val startCue: String,
    val actionCue: String,
    val isUnilateral: Boolean = false,
    val equipment: Equipment = Equipment.DUMBBELL,
    /** How to make the exercise harder or easier. Bands only: dumbbells have the global weight. */
    val tensionCue: String? = null,
    val tempo: ExerciseTempo = ExerciseTempo.STANDARD,
) {
    val shortName: String get() = name.removePrefix("哑铃")
    val startFrameMs: Int get() = tempo.startMs
    val peakFrameMs: Int get() = tempo.peakMs

    /** The load this exercise is done with, given the [dumbbellKg] in use. */
    fun weightWith(dumbbellKg: Double): Double = if (equipment == Equipment.BAND) BAND_WEIGHT_KG else dumbbellKg

    /** Names a load on badges and progress: "1.5kg", or "弹力带" for bands. */
    fun loadLabel(weightKg: Double): String =
        if (equipment == Equipment.BAND) equipment.label else "${formatKg(weightKg)}kg"

    companion object {
        /** Bands have no weight. Zero keeps their graduations in the same table as the dumbbell ones. */
        const val BAND_WEIGHT_KG = 0.0
    }
}

data class ExerciseProgress(
    val exerciseId: String,
    val currentDurationSec: Int = DEFAULT_DURATION_SEC,
    val weightKg: Double = DEFAULT_WEIGHT_KG,
    val consecutiveEasyCount: Int = 0,
    val isGraduatedAtCurrentWeight: Boolean = false,
    val completedSetsCount: Int = 0,
) {
    companion object {
        const val DEFAULT_DURATION_SEC = 40
        const val DEFAULT_WEIGHT_KG = 1.5
    }
}

/** An exercise mastered with some load. Kept for good, whatever dumbbells are in use now. */
data class Graduation(val info: ExerciseInfo, val weightKg: Double)

data class Exercise(val info: ExerciseInfo, val progress: ExerciseProgress) {
    val id: String get() = info.id
}

/** Formats 1.5 as "1.5" and 2.0 as "2". */
fun formatKg(kg: Double): String =
    if (kg % 1.0 == 0.0) kg.toInt().toString() else kg.toString()

/** Heading of the strength card on the home screen and the widget. */
fun strengthTitle(equipment: Equipment, dumbbellKg: Double): String = when (equipment) {
    Equipment.DUMBBELL -> "居家力量 · ${formatKg(dumbbellKg)}kg"
    Equipment.BAND -> "居家力量 · 弹力带"
}
