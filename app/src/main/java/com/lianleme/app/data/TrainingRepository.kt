package com.lianleme.app.data

import androidx.room.withTransaction
import com.lianleme.app.domain.AchievementTrack
import com.lianleme.app.domain.Achievements
import com.lianleme.app.domain.AdaptiveDuration
import com.lianleme.app.domain.DurationChange
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.Exercise
import com.lianleme.app.domain.ExerciseCatalog
import com.lianleme.app.domain.ExerciseInfo
import com.lianleme.app.domain.ExerciseProgress
import com.lianleme.app.domain.Feel
import com.lianleme.app.domain.Graduation
import com.lianleme.app.domain.TrackStatus
import com.lianleme.app.domain.TrainingTotals
import com.lianleme.app.domain.Unlock
import com.lianleme.app.domain.WeekSummary
import com.lianleme.app.domain.WorkoutPlan
import com.lianleme.app.domain.WorkoutStep
import com.lianleme.app.domain.comebackMessage
import com.lianleme.app.domain.yearlyCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate
import kotlin.math.roundToInt

data class SessionExercise(
    val info: ExerciseInfo,
    val sets: Int,
    val durationSec: Int,
    val feel: Feel?,
    val leveledUpNow: Boolean,
)

data class Session(
    val id: Long,
    val finishedAtMillis: Long,
    val date: LocalDate,
    val minutes: Int,
    val countsTowardGoal: Boolean,
    val feel: Feel?,
    val equipment: Equipment,
    val exercises: List<SessionExercise>,
)

/** Everything the screens and widgets derive from the stored history as of today. */
data class Overview(
    val week: WeekSummary,
    val yearlyWorkouts: Int,
    val yearlySwims: Int,
    val canUndoSwim: Boolean,
    val comebackMessage: String?,
    val weightKg: Double,
    val graduations: List<Graduation>,
    val history: List<Session>,
    val totals: TrainingTotals,
    val tracks: List<TrackStatus>,
)

/** [chosenWeightKg] is the weight of the one pair of dumbbells used for everything, once it has been set. */
class TrainingRepository(
    private val db: AppDatabase,
    private val clock: Clock,
    private val chosenWeightKg: Flow<Double?> = flowOf(null),
    private val writeLock: Mutex = Mutex(),
    private val onChanged: suspend () -> Unit = {},
) {
    private val dao = db.trainingDao()
    private val today = MutableStateFlow(LocalDate.now(clock))
    private val unlockMutex = Mutex()

    private data class Training(val weightKg: Double, val exercises: List<Exercise>, val graduations: List<Graduation>)

    private val training: Flow<Training> =
        combine(chosenWeightKg, dao.observeProgress(), dao.observeGraduations()) { chosen, rows, graduated ->
            val weightKg = chosen ?: inferredWeightKg(rows)
            val saved = rows.associateBy { it.exerciseId }
            Training(
                weightKg,
                ExerciseCatalog.all.map {
                    val load = it.weightWith(weightKg)
                    val isGraduated = GraduationEntity(it.id, load) in graduated
                    Exercise(it, saved[it.id].orNew(it.id).toDomain(load, isGraduated))
                },
                graduated.mapNotNull { row -> ExerciseCatalog.find(row.exerciseId)?.let { Graduation(it, row.weightKg) } }
                    .sortedWith(compareByDescending(Graduation::weightKg).thenBy { ExerciseCatalog.all.indexOf(it.info) }),
            )
        }

    val exercises: Flow<List<Exercise>> = training.map { it.exercises }

    private val savedLevels: Flow<Map<AchievementTrack, Int>> = dao.observeLevels().map { rows ->
        rows.mapNotNull { row ->
            AchievementTrack.entries.firstOrNull { it.name == row.track }?.to(row.level)
        }.toMap()
    }

    val overview: Flow<Overview> = combine(
        today,
        training,
        dao.observeSessions(),
        dao.observeSwims(),
        savedLevels,
    ) { today, training, sessionRows, swims, levels ->
        val sessions = sessionRows.map { it.toDomain() }
        val checkIns = sessions.filter { it.countsTowardGoal }
        val swimDates = swims.map { LocalDate.ofEpochDay(it.epochDay) }
        val yearlySwims = yearlyCount(today, swimDates)
        val totals = TrainingTotals.from(
            exercises = training.exercises,
            graduations = training.graduations,
            // Nothing is earned before the first dumbbell set; after that, a heavier pair counts at once.
            heaviestWeightKg = sessionRows.filter { it.session.equipment == Equipment.DUMBBELL }
                .flatMap { it.exercises }.maxOfOrNull { it.weightKg }
                ?.coerceAtLeast(training.weightKg) ?: 0.0,
            bandSessions = checkIns.count { it.equipment == Equipment.BAND },
            yearlySwims = yearlySwims,
            totalCheckIns = checkIns.size + swims.size,
        )
        Overview(
            week = WeekSummary.of(today, checkIns.map { it.date }, swimDates),
            yearlyWorkouts = yearlyCount(today, checkIns.map { it.date }),
            yearlySwims = yearlySwims,
            canUndoSwim = today in swimDates,
            comebackMessage = comebackMessage(today, (sessions.map { it.date } + swimDates).maxOrNull()),
            weightKg = training.weightKg,
            graduations = training.graduations,
            history = sessions,
            totals = totals,
            tracks = Achievements.statuses(totals, levels),
        )
    }

    /** Call when the app or widget comes back, since the date may have changed meanwhile. */
    fun refreshToday() {
        today.value = LocalDate.now(clock)
    }

    /**
     * Stores the completed steps and returns the session id, or null when every step was skipped.
     * With [extendSessionId] the steps are merged into that session, so an extra round never
     * counts as another check-in.
     */
    suspend fun saveWorkout(
        plan: WorkoutPlan,
        steps: List<WorkoutStep>,
        completedSteps: List<Int>,
        activeMillis: Long,
        extendSessionId: Long? = null,
    ): Long? = writeLock.withLock {
        if (completedSteps.isEmpty()) return@withLock extendSessionId
        refreshToday()
        val completed = completedSteps.map(steps::get)
        val minutes = plan.preset?.minutes?.takeIf { completed.size == steps.size }
            ?: (activeMillis / 60_000.0).roundToInt().coerceAtLeast(1)
        val dumbbellKg = currentWeightKg()

        val sessionId = db.withTransaction {
            val existing = extendSessionId?.let { dao.session(it) }
            val id = if (existing == null) {
                dao.insertSession(
                    SessionEntity(
                        finishedAtMillis = clock.millis(),
                        epochDay = LocalDate.now(clock).toEpochDay(),
                        minutes = minutes,
                        countsTowardGoal = !plan.isSingleSet,
                        equipment = plan.equipment,
                    ),
                )
            } else {
                dao.updateSession(
                    existing.session.copy(
                        finishedAtMillis = clock.millis(),
                        minutes = existing.session.minutes + minutes,
                        countsTowardGoal = existing.session.countsTowardGoal || !plan.isSingleSet,
                    ),
                )
                existing.session.id
            }

            val rows = existing?.exercises.orEmpty().associateBy { it.exerciseId }
            completed.groupBy { it.exerciseId }.entries.forEachIndexed { i, (exerciseId, sets) ->
                val progress = progress(exerciseId, dumbbellKg)
                val row = rows[exerciseId]
                dao.saveSessionExercise(
                    row?.copy(sets = row.sets + sets.size) ?: SessionExerciseEntity(
                        sessionId = id,
                        exerciseId = exerciseId,
                        position = rows.size + i,
                        sets = sets.size,
                        durationSec = sets.first().durationSec,
                        weightKg = progress.weightKg,
                    ),
                )
                dao.saveProgress(
                    progress.copy(completedSetsCount = progress.completedSetsCount + sets.size).toEntity(),
                )
            }

            existing?.session?.feel?.let { feel -> applyFeel(id, feel, dumbbellKg) { it.feel == null } }
            id
        }
        onChanged()
        sessionId
    }

    /** Rates every exercise of the session. Returns exercises that graduated because of it. */
    suspend fun rateSession(sessionId: Long, feel: Feel): List<ExerciseInfo> = writeLock.withLock {
        val dumbbellKg = currentWeightKg()
        db.withTransaction {
            dao.session(sessionId)?.let { dao.updateSession(it.session.copy(feel = feel)) }
            applyFeel(sessionId, feel, dumbbellKg) { true }
        }
    }

    suspend fun rateExercise(sessionId: Long, exerciseId: String, feel: Feel): List<ExerciseInfo> = writeLock.withLock {
        val dumbbellKg = currentWeightKg()
        db.withTransaction { applyFeel(sessionId, feel, dumbbellKg) { it.exerciseId == exerciseId } }
    }

    /** Bumps every exercise rated easy in this session right away. */
    suspend fun levelUpNow(sessionId: Long): List<ExerciseInfo> = writeLock.withLock {
        val dumbbellKg = currentWeightKg()
        db.withTransaction {
            applyFeel(sessionId, Feel.EASY, dumbbellKg, levelUpNow = true) { it.feel == Feel.EASY }
        }
    }

    private suspend fun applyFeel(
        sessionId: Long,
        feel: Feel,
        dumbbellKg: Double,
        levelUpNow: Boolean = false,
        filter: (SessionExerciseEntity) -> Boolean,
    ): List<ExerciseInfo> =
        dao.session(sessionId)?.exercises.orEmpty().filter(filter).mapNotNull { row ->
            val current = progress(row.exerciseId, dumbbellKg)
            // A baseline taken with other dumbbells says nothing about the current ones.
            val baseline = row.baseline?.takeIf { row.weightKg == current.weightKg } ?: Baseline(
                current.currentDurationSec,
                current.consecutiveEasyCount,
                current.isGraduatedAtCurrentWeight,
            )
            val outcome = AdaptiveDuration.apply(
                current.copy(
                    currentDurationSec = baseline.durationSec,
                    consecutiveEasyCount = baseline.easyCount,
                    isGraduatedAtCurrentWeight = baseline.graduated,
                ),
                feel,
                levelUpNow,
            )
            dao.saveProgress(outcome.progress.toEntity())
            val graduation = GraduationEntity(row.exerciseId, current.weightKg)
            if (outcome.progress.isGraduatedAtCurrentWeight) {
                dao.saveGraduation(graduation)
            } else {
                dao.deleteGraduation(graduation)
            }
            dao.saveSessionExercise(row.copy(feel = feel, leveledUpNow = levelUpNow, baseline = baseline))
            ExerciseCatalog[row.exerciseId].takeIf {
                outcome.change == DurationChange.GRADUATED && !current.isGraduatedAtCurrentWeight
            }
        }

    suspend fun setDuration(exerciseId: String, durationSec: Int) = writeLock.withLock {
        val dumbbellKg = currentWeightKg()
        db.withTransaction {
            val progress = progress(exerciseId, dumbbellKg)
            if (progress.currentDurationSec != durationSec) {
                dao.saveProgress(progress.copy(currentDurationSec = durationSec, consecutiveEasyCount = 0).toEntity())
                dao.clearBaselines(exerciseId)
            }
        }
    }

    suspend fun addSwim() = writeLock.withLock {
        refreshToday()
        dao.insertSwim(SwimEntity(atMillis = clock.millis(), epochDay = LocalDate.now(clock).toEpochDay()))
        onChanged()
    }

    /** Widget taps have no visible undo, so a quick double tap is treated as one. */
    suspend fun addSwimFromWidget() {
        val last = dao.latestSwim()
        if (last == null || clock.millis() - last.atMillis !in 0 until WIDGET_DOUBLE_TAP_MILLIS) addSwim()
    }

    suspend fun undoTodaySwim() = writeLock.withLock {
        refreshToday()
        dao.deleteLatestSwimOn(LocalDate.now(clock).toEpochDay())
        onChanged()
    }

    /** Saves the current levels and returns the ones that are new since the last call. */
    suspend fun collectUnlocks(): List<Unlock> = writeLock.withLock {
        unlockMutex.withLock {
            val evaluation = Achievements.evaluate(overview.first().totals, savedLevels.first())
            dao.saveLevels(evaluation.levels.map { (track, level) -> AchievementLevelEntity(track.name, level) })
            evaluation.unlocked
        }
    }

    private suspend fun currentWeightKg(): Double =
        chosenWeightKg.first() ?: inferredWeightKg(dao.observeProgress().first())

    /**
     * Earlier versions kept a weight per exercise. Until the global one is set, the weight most
     * dumbbell exercises had stands in for it; the heavier one wins a tie.
     */
    private fun inferredWeightKg(rows: List<ProgressEntity>): Double {
        val saved = rows.associate { it.exerciseId to it.weightKg }
        return ExerciseCatalog.of(Equipment.DUMBBELL)
            .groupingBy { saved[it.id] ?: ExerciseProgress.DEFAULT_WEIGHT_KG }.eachCount()
            .maxWith(compareBy({ it.value }, { it.key })).key
    }

    private suspend fun progress(id: String, dumbbellKg: Double): ExerciseProgress {
        val load = ExerciseCatalog[id].weightWith(dumbbellKg)
        return dao.progress(id).orNew(id).toDomain(load, dao.isGraduated(id, load))
    }

    private fun ProgressEntity?.orNew(id: String) = this ?: ExerciseProgress(id).toEntity()

    private fun SessionWithExercises.toDomain() = Session(
        id = session.id,
        finishedAtMillis = session.finishedAtMillis,
        date = LocalDate.ofEpochDay(session.epochDay),
        minutes = session.minutes,
        countsTowardGoal = session.countsTowardGoal,
        feel = session.feel,
        equipment = session.equipment,
        exercises = exercises.sortedBy { it.position }.mapNotNull { row ->
            ExerciseCatalog.find(row.exerciseId)?.let {
                SessionExercise(it, row.sets, row.durationSec, row.feel, row.leveledUpNow)
            }
        },
    )

    private companion object {
        const val WIDGET_DOUBLE_TAP_MILLIS = 3_000L
    }
}
