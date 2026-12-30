package com.lianleme.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lianleme.app.data.BackupCounts
import com.lianleme.app.data.BackupException
import com.lianleme.app.data.BackupStore
import com.lianleme.app.data.Overview
import com.lianleme.app.data.ParsedBackup
import com.lianleme.app.data.Settings
import com.lianleme.app.data.SettingsStore
import com.lianleme.app.data.TrainingRepository
import com.lianleme.app.domain.Category
import com.lianleme.app.domain.Exercise
import com.lianleme.app.domain.ExerciseCatalog
import com.lianleme.app.domain.ExerciseInfo
import com.lianleme.app.domain.ExerciseProgress
import com.lianleme.app.domain.Feel
import com.lianleme.app.domain.Unlock
import com.lianleme.app.domain.WorkoutGenerator
import com.lianleme.app.domain.WorkoutPlan
import com.lianleme.app.domain.WorkoutPreset
import com.lianleme.app.domain.WorkoutStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppState(val overview: Overview, val exercises: List<Exercise>, val settings: Settings) {
    fun exercise(id: String): Exercise = exercises.first { it.id == id }
}

/** A plan waiting on the preview screen. [category] is the active filter. */
data class PreviewState(val plan: WorkoutPlan, val category: Category? = null)

data class ActiveWorkout(val plan: WorkoutPlan, val steps: List<WorkoutStep>, val extendSessionId: Long?)

sealed interface Celebration {
    data class Graduation(val exercise: ExerciseInfo, val weightKg: Double) : Celebration
    data class Achievement(val unlock: Unlock) : Celebration
}

class MainViewModel(
    private val repository: TrainingRepository,
    private val settingsStore: SettingsStore,
    private val appScope: CoroutineScope,
    private val generator: WorkoutGenerator = WorkoutGenerator(),
    private val backup: BackupStore? = null,
) : ViewModel() {
    val state: StateFlow<AppState?> =
        combine(repository.overview, repository.exercises, settingsStore.settings, ::AppState)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val selection = MutableStateFlow<List<String>>(emptyList())

    /** Tapped while exercises for other equipment were already picked; the user decides which to keep. */
    val equipmentConflict = MutableStateFlow<ExerciseInfo?>(null)
    val preview = MutableStateFlow<PreviewState?>(null)
    val celebrations = MutableStateFlow<List<Celebration>>(emptyList())

    /** The finished session whose feel is being asked for. */
    val feelPrompt = MutableStateFlow<Long?>(null)

    var activeWorkout: ActiveWorkout? = null
        private set

    private val exercises: List<Exercise> get() = state.value?.exercises.orEmpty()

    fun onAppResumed() {
        repository.refreshToday()
        viewModelScope.launch { celebrateAchievements() }
    }

    fun openPreset(preset: WorkoutPreset) {
        val equipment = state.value?.settings?.equipment ?: return
        preview.value = PreviewState(generator.generate(preset, equipment, exercises))
    }

    fun openSelection() {
        preview.value = PreviewState(WorkoutPlan(selection.value))
    }

    fun filterPreview(category: Category?) = preview.update { current ->
        val plan = current?.plan
        plan?.preset?.let { PreviewState(generator.generate(it, plan.equipment, exercises, category), category) } ?: current
    }

    fun regeneratePreview() = preview.update { current ->
        val preset = current?.plan?.preset ?: return@update current
        val avoid = current.plan.exerciseIds.toSet()
        current.copy(plan = generator.generate(preset, current.plan.equipment, exercises, current.category, avoid))
    }

    fun swapPreviewExercise(index: Int) = preview.update { current ->
        current?.let { it.copy(plan = generator.swapOne(it.plan, index) ?: it.plan) }
    }

    fun toggleSelected(id: String) {
        if (id in selection.value) selection.update { it - id } else select(id)
    }

    fun select(id: String) {
        val info = ExerciseCatalog[id]
        if (selection.value.any { ExerciseCatalog[it].equipment != info.equipment }) {
            equipmentConflict.value = info
        } else {
            selection.update { if (id in it) it else it + id }
        }
    }

    /** Starts the selection over with the exercise that was tapped, or drops that tap. */
    fun resolveConflict(switchEquipment: Boolean) {
        val tapped = equipmentConflict.value ?: return
        equipmentConflict.value = null
        if (switchEquipment) selection.value = listOf(tapped.id)
    }

    /** Returns false when there is nothing to play. */
    fun startPreview(): Boolean {
        val plan = preview.value?.plan ?: return false
        if (plan.preset == null) selection.value = emptyList()
        return start(plan, null)
    }

    fun startSingleSet(id: String): Boolean = start(WorkoutPlan(listOf(id), isSingleSet = true), null)

    /** Another 5 minutes on top of a finished session, with fresh exercises where possible. */
    fun startExtraRound(sessionId: Long): Boolean {
        val session = state.value?.overview?.history?.firstOrNull { it.id == sessionId } ?: return false
        val done = session.exercises.map { it.info.id }.toSet()
        return start(generator.generate(WorkoutPreset.FIVE, session.equipment, exercises, avoid = done), sessionId)
    }

    private fun start(plan: WorkoutPlan, extendSessionId: Long?): Boolean {
        val steps = plan.steps(exercises)
        activeWorkout = steps.takeIf { it.isNotEmpty() }?.let { ActiveWorkout(plan, it, extendSessionId) }
        return activeWorkout != null
    }

    fun finishWorkout(completedSteps: List<Int>, activeMillis: Long, onSaved: (Long?) -> Unit) {
        val workout = activeWorkout ?: return
        activeWorkout = null
        appScope.launch {
            val id = repository.saveWorkout(
                workout.plan,
                workout.steps,
                completedSteps,
                activeMillis,
                workout.extendSessionId,
            )
            if (completedSteps.isNotEmpty()) feelPrompt.value = id
            onSaved(id)
            celebrateAchievements()
        }
    }

    fun askFeel(sessionId: Long) {
        feelPrompt.value = sessionId
    }

    fun skipFeel() {
        feelPrompt.value = null
    }

    fun answerFeel(sessionId: Long, feel: Feel) {
        feelPrompt.value = null
        val current = state.value?.overview?.history?.firstOrNull { it.id == sessionId }?.feel
        // Rating again would undo a level-up and per-exercise adjustments.
        if (feel != current) rate { repository.rateSession(sessionId, feel) }
    }

    fun rateExercise(sessionId: Long, exerciseId: String, feel: Feel) =
        rate { repository.rateExercise(sessionId, exerciseId, feel) }

    fun levelUpNow(sessionId: Long) = rate { repository.levelUpNow(sessionId) }

    private fun rate(action: suspend () -> List<ExerciseInfo>) {
        viewModelScope.launch {
            val graduated = action()
            celebrations.update { queue ->
                queue + graduated.map { info ->
                    val weight = state.value?.exercise(info.id)?.progress?.weightKg ?: ExerciseProgress.DEFAULT_WEIGHT_KG
                    Celebration.Graduation(info, weight)
                }
            }
            celebrateAchievements()
        }
    }

    private suspend fun celebrateAchievements() {
        val unlocked = repository.collectUnlocks().map(Celebration::Achievement)
        celebrations.update { it + unlocked }
    }

    fun dismissCelebration() = celebrations.update { it.drop(1) }

    fun setDuration(id: String, seconds: Int) = launchAndCelebrate { repository.setDuration(id, seconds) }

    fun addSwim() = launchAndCelebrate { repository.addSwim() }

    fun undoSwim() = launchAndCelebrate { repository.undoTodaySwim() }

    private fun launchAndCelebrate(action: suspend () -> Unit) {
        viewModelScope.launch {
            action()
            celebrateAchievements()
        }
    }

    fun saveSettings(settings: Settings) = launchAndCelebrate { settingsStore.save(settings) }

    val workoutInProgress: Boolean get() = activeWorkout != null

    suspend fun exportBackup(): String = backup?.exportJson() ?: throw BackupException("备份功能不可用")

    fun parseBackup(bytes: ByteArray): ParsedBackup =
        backup?.parse(bytes) ?: throw BackupException("备份功能不可用")

    suspend fun currentBackupCounts(): BackupCounts =
        backup?.currentCounts() ?: BackupCounts(0, 0, 0, 0)

    suspend fun restoreBackup(parsed: ParsedBackup) {
        if (workoutInProgress) throw BackupException("训练进行中，暂时不能恢复")
        val store = backup ?: throw BackupException("备份功能不可用")
        store.restore(parsed)
        preview.value = null
        selection.value = emptyList()
        equipmentConflict.value = null
        feelPrompt.value = null
        celebrations.value = emptyList()
        repository.refreshToday()
    }
}
