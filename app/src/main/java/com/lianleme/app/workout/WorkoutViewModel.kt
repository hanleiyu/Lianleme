package com.lianleme.app.workout

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lianleme.app.domain.Cue
import com.lianleme.app.domain.EngineState
import com.lianleme.app.domain.Phase
import com.lianleme.app.domain.WorkoutEngine
import com.lianleme.app.domain.WorkoutStep
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Drives [WorkoutEngine] with real time. */
class WorkoutViewModel(
    steps: List<WorkoutStep>,
    private val onCue: (Cue) -> Unit,
    private val onRelease: () -> Unit,
) : ViewModel() {
    private val _state = MutableStateFlow(WorkoutEngine.start(steps))
    val state: StateFlow<EngineState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            var last = SystemClock.elapsedRealtime()
            while (_state.value.phase != Phase.FINISHED) {
                delay(TICK_MILLIS)
                val now = SystemClock.elapsedRealtime()
                val (next, cues) = WorkoutEngine.advance(_state.value, now - last)
                last = now
                _state.value = next
                cues.forEach(onCue)
            }
        }
    }

    fun togglePause() {
        _state.value = WorkoutEngine.togglePause(_state.value)
    }

    fun pause() {
        _state.value = _state.value.copy(paused = true)
    }

    fun skip() {
        _state.value = WorkoutEngine.skip(_state.value)
    }

    override fun onCleared() = onRelease()

    private companion object {
        const val TICK_MILLIS = 50L
    }
}
