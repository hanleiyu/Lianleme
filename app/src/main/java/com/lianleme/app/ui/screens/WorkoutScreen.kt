package com.lianleme.app.ui.screens

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lianleme.app.R
import com.lianleme.app.data.Settings
import com.lianleme.app.domain.Cue
import com.lianleme.app.domain.EngineState
import com.lianleme.app.domain.ExerciseCatalog
import com.lianleme.app.domain.Phase
import com.lianleme.app.ui.AppButton
import com.lianleme.app.ui.ButtonTone
import com.lianleme.app.ui.CircleButton
import com.lianleme.app.ui.ExerciseAnimation
import com.lianleme.app.ui.ExerciseFrames
import com.lianleme.app.ui.MainViewModel
import com.lianleme.app.ui.Pill
import com.lianleme.app.ui.ProgressBar
import com.lianleme.app.ui.ScreenPadding
import com.lianleme.app.ui.theme.Palette
import com.lianleme.app.workout.CuePlayer
import com.lianleme.app.workout.WorkoutViewModel

@Composable
fun WorkoutRoute(viewModel: MainViewModel, settings: Settings, onDone: (Long?) -> Unit) {
    val workout = remember { viewModel.activeWorkout }
    if (workout == null) {
        // The process was recreated mid-workout; there is no plan left to resume.
        LaunchedEffect(Unit) { onDone(null) }
        return
    }

    val context = LocalContext.current.applicationContext
    val currentSettings by rememberUpdatedState(settings)
    val timer = viewModel {
        val player = CuePlayer(context)
        val play: (Cue) -> Unit = { cue -> player.play(cue, currentSettings.soundOn, currentSettings.vibrationOn) }
        WorkoutViewModel(workout.steps, play, player::release)
    }
    val state by timer.state.collectAsStateWithLifecycle()
    var confirmExit by remember { mutableStateOf(false) }

    KeepScreenOn()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { timer.pause() }
    BackHandler {
        timer.pause()
        confirmExit = true
    }
    LaunchedEffect(state.next?.exerciseId) {
        state.next?.let { ExerciseFrames.load(context, it.exerciseId, thumbnail = false) }
    }
    LaunchedEffect(state.phase == Phase.FINISHED) {
        if (state.phase == Phase.FINISHED) {
            viewModel.finishWorkout(state.completedSteps, state.activeMillis, onDone)
        }
    }

    WorkoutScreen(
        state = state,
        soundOn = settings.soundOn,
        onToggleSound = { viewModel.saveSettings(settings.copy(soundOn = !settings.soundOn)) },
        onTogglePause = timer::togglePause,
        onSkip = timer::skip,
        onExit = {
            timer.pause()
            confirmExit = true
        },
    )

    if (confirmExit) {
        ExitDialog(
            onContinue = {
                confirmExit = false
                timer.togglePause()
            },
            onEnd = {
                confirmExit = false
                viewModel.finishWorkout(state.completedSteps, state.activeMillis, onDone)
            },
        )
    }
}

@Composable
private fun KeepScreenOn() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

@Composable
fun WorkoutScreen(
    state: EngineState,
    soundOn: Boolean,
    onToggleSound: () -> Unit,
    onTogglePause: () -> Unit,
    onSkip: () -> Unit,
    onExit: () -> Unit,
) {
    val exercise = ExerciseCatalog[state.step.exerciseId]
    val working = state.phase == Phase.WORK
    Column(
        Modifier.fillMaxSize().background(Palette.Background).navigationBarsPadding().padding(horizontal = ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = Palette.Green)) { append("${state.index + 1}") }
                    append(" / ${state.steps.size}")
                },
                style = MaterialTheme.typography.titleLarge,
                color = Palette.Ink,
            )
            ProgressBar((state.index + if (state.phase == Phase.FINISHED) 1 else 0).toFloat() / state.steps.size, Modifier.weight(1f))
            CircleButton(
                if (soundOn) R.drawable.ic_volume_up else R.drawable.ic_volume_off,
                if (soundOn) "关闭提示音" else "打开提示音",
                onToggleSound,
                background = Palette.GreenTint,
                tint = Palette.GreenDeep,
                line = Palette.GreenLine,
            )
            CircleButton(R.drawable.ic_close, "结束跟练", onExit)
        }

        Box(Modifier.weight(1f).padding(vertical = 4.dp), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.fillMaxHeight().aspectRatio(3f / 4f, matchHeightConstraintsFirst = true).clip(RoundedCornerShape(24.dp))) {
                ExerciseAnimation(
                    exercise.id,
                    Modifier.fillMaxSize(),
                    playing = !state.paused,
                    // Rest already points at the upcoming step, so this is the next-exercise preview.
                    fastPreview = state.phase == Phase.REST,
                    mirrored = state.mirrorDemonstration,
                )
                phaseLabel(state)?.let {
                    Pill(
                        it,
                        Modifier.align(Alignment.TopCenter).padding(12.dp),
                        background = if (working) Palette.Green else Palette.Amber,
                        textColor = Color.White,
                        line = if (working) Palette.Green else Palette.Amber,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }

        Text(
            exercise.name,
            style = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 44.sp),
            color = Palette.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            if (working) exercise.actionCue else listOfNotNull(exercise.startCue, exercise.tensionCue).joinToString("\n"),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 26.sp),
            color = Palette.Ink,
            textAlign = TextAlign.Center,
            // Reserving the second line keeps the picture from resizing between rest and work.
            minLines = if (exercise.tensionCue == null) 1 else 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val seconds = state.remainingSeconds
        Text(
            "%02d:%02d".format(seconds / 60, seconds % 60),
            style = TextStyle(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 92.sp,
                lineHeight = 100.sp,
                fontFeatureSettings = "tnum",
            ),
            color = if (working) Palette.GreenDeep else Palette.Amber,
        )
        Text(
            state.next?.let { "下一个：${ExerciseCatalog[it.exerciseId].name}" } ?: "最后一个动作",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
            color = Palette.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppButton(
                if (state.paused) "继续" else "暂停",
                onTogglePause,
                Modifier.weight(1f),
                if (state.paused) ButtonTone.GREEN else ButtonTone.DARK,
                icon = if (state.paused) R.drawable.ic_play_arrow else R.drawable.ic_pause,
                height = 72.dp,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
            )
            AppButton(
                "跳过",
                onSkip,
                Modifier.weight(1f),
                ButtonTone.OUTLINE,
                icon = R.drawable.ic_fast_forward,
                iconAtEnd = true,
                height = 72.dp,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
            )
        }
    }
}

private fun phaseLabel(state: EngineState): String? = when {
    state.paused -> "已暂停"
    state.phase == Phase.PREPARE -> "准备开始"
    state.phase == Phase.REST -> "休息一下"
    state.phase == Phase.WORK && state.step.switchSides -> if (state.isSecondSide) "换另一侧" else "先练一侧"
    else -> null
}

@Composable
private fun ExitDialog(onContinue: () -> Unit, onEnd: () -> Unit) {
    AlertDialog(
        onDismissRequest = onContinue,
        containerColor = Palette.Card,
        title = { Text("要结束这次跟练吗？", style = MaterialTheme.typography.titleLarge, color = Palette.Ink) },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppButton("继续练", onContinue, Modifier.fillMaxWidth())
                AppButton("结束并保存", onEnd, Modifier.fillMaxWidth(), ButtonTone.OUTLINE)
            }
        },
    )
}
