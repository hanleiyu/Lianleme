package com.lianleme.app.domain

enum class Phase { PREPARE, WORK, REST, FINISHED }

enum class Cue { TICK, START, SWITCH_SIDE, END, COMPLETE }

/** During [Phase.REST], [index] already points at the upcoming step. */
data class EngineState(
    val steps: List<WorkoutStep>,
    val index: Int = 0,
    val phase: Phase = Phase.PREPARE,
    val remainingMillis: Long = LEAD_IN_SECONDS * 1000L,
    val paused: Boolean = false,
    val completedSteps: List<Int> = emptyList(),
    val activeMillis: Long = 0,
) {
    val step: WorkoutStep get() = steps[index]
    val next: WorkoutStep? get() = steps.getOrNull(index + 1)
    val remainingSeconds: Int get() = ((remainingMillis + 999) / 1000).toInt()
    val isSecondSide: Boolean
        get() = phase == Phase.WORK && step.switchSides && remainingMillis <= step.halfMillis

    /** Flip the demo only while the second half of a unilateral set is underway. */
    val mirrorDemonstration: Boolean get() = isSecondSide
}

private val WorkoutStep.halfMillis: Long get() = durationSec * 500L

/** Pure reducer for the guided workout, so timing can be tested without a clock. */
object WorkoutEngine {
    private val TICK_MARKS = listOf(3000L, 2000L, 1000L)

    fun start(steps: List<WorkoutStep>): EngineState {
        require(steps.isNotEmpty()) { "A workout needs at least one step" }
        return EngineState(steps)
    }

    fun advance(state: EngineState, deltaMillis: Long): Pair<EngineState, List<Cue>> {
        var current = state
        var left = deltaMillis
        val cues = mutableListOf<Cue>()
        while (left > 0 && !current.paused && current.phase != Phase.FINISHED) {
            val spent = minOf(left, current.remainingMillis)
            left -= spent
            val before = current.remainingMillis
            val after = before - spent
            fun crossed(mark: Long) = mark in after..<before

            if (current.phase == Phase.WORK && current.step.switchSides && crossed(current.step.halfMillis)) {
                cues += Cue.SWITCH_SIDE
            }
            TICK_MARKS.filter(::crossed).forEach { _ -> cues += Cue.TICK }

            current = current.copy(remainingMillis = after, activeMillis = current.activeMillis + spent)
            if (after == 0L) {
                val (next, cue) = finishPhase(current)
                current = next
                cues += cue
            }
        }
        return current to cues
    }

    fun togglePause(state: EngineState): EngineState = state.copy(paused = !state.paused)

    fun skip(state: EngineState): EngineState = when (state.phase) {
        Phase.PREPARE, Phase.REST -> beginWork(state)
        Phase.WORK -> leaveWork(state)
        Phase.FINISHED -> state
    }.copy(paused = false)

    private fun finishPhase(state: EngineState): Pair<EngineState, Cue> = when (state.phase) {
        Phase.PREPARE, Phase.REST -> beginWork(state) to Cue.START
        Phase.WORK -> {
            val next = leaveWork(state.copy(completedSteps = state.completedSteps + state.index))
            next to if (next.phase == Phase.FINISHED) Cue.COMPLETE else Cue.END
        }
        Phase.FINISHED -> error("Finished workouts do not advance")
    }

    private fun beginWork(state: EngineState) =
        state.copy(phase = Phase.WORK, remainingMillis = state.step.durationSec * 1000L)

    private fun leaveWork(state: EngineState) =
        if (state.next == null) {
            state.copy(phase = Phase.FINISHED, remainingMillis = 0)
        } else {
            state.copy(phase = Phase.REST, index = state.index + 1, remainingMillis = REST_SECONDS * 1000L)
        }
}
