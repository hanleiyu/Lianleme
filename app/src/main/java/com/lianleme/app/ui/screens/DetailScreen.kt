package com.lianleme.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lianleme.app.domain.AdaptiveDuration
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.Exercise
import com.lianleme.app.domain.ExerciseProgress
import com.lianleme.app.domain.formatKg
import com.lianleme.app.ui.AppButton
import com.lianleme.app.ui.AppCard
import com.lianleme.app.ui.BackTitle
import com.lianleme.app.ui.ButtonTone
import com.lianleme.app.ui.ChoicePill
import com.lianleme.app.ui.ExerciseAnimation
import com.lianleme.app.ui.Pill
import com.lianleme.app.ui.ProgressBar
import com.lianleme.app.ui.RowDivider
import com.lianleme.app.ui.ScreenPadding
import com.lianleme.app.ui.hasDemonstration
import com.lianleme.app.ui.theme.Palette

@Composable
fun DetailScreen(
    exercise: Exercise,
    onBack: () -> Unit,
    onDuration: (Int) -> Unit,
    onSingleSet: () -> Unit,
    onAdd: () -> Unit,
) {
    val progress = exercise.progress
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.padding(top = 6.dp)) {
                BackTitle(exercise.info.name, onBack) {
                    Pill(exercise.info.category.label, style = MaterialTheme.typography.labelLarge)
                }
            }
            Box(Modifier.fillMaxWidth(0.66f).aspectRatio(3f / 4f).clip(RoundedCornerShape(22.dp))) {
                ExerciseAnimation(exercise.id, Modifier.fillMaxSize())
                if (hasDemonstration(exercise.id)) {
                    Pill("循环示范", Modifier.padding(12.dp), Color(0xF2FFFFFF), Palette.Ink, Palette.Line)
                }
            }
            AppCard {
                CueRow("起手", exercise.info.startCue.breakAtLastComma())
                Box(Modifier.padding(vertical = 7.dp))
                CueRow("动作", exercise.info.actionCue)
                exercise.info.tensionCue?.let {
                    Box(Modifier.padding(vertical = 7.dp))
                    CueRow("松紧", it)
                }
            }
            AppCard {
                Text("当前时长", style = MaterialTheme.typography.bodyLarge, color = Palette.Ink)
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AdaptiveDuration.TIERS.forEach { seconds ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            ChoicePill("${seconds}秒", seconds == progress.currentDurationSec, { onDuration(seconds) }, Modifier.fillMaxWidth())
                        }
                    }
                }
                RowDivider()
                when (exercise.info.equipment) {
                    Equipment.DUMBBELL -> LoadRow("当前哑铃", "${formatKg(progress.weightKg)} kg")
                    Equipment.BAND -> {
                        LoadRow("器械", exercise.info.equipment.label)
                        RowDivider()
                        LoadRow("阻力", "抓距自调")
                    }
                }
                RowDivider()
                GraduationProgress(progress, exercise.info.loadLabel(progress.weightKg))
            }
            Box(Modifier.padding(bottom = 4.dp))
        }
        Row(
            Modifier.fillMaxWidth().background(Palette.Background).navigationBarsPadding()
                .padding(horizontal = ScreenPadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppButton("单独练 1 组", onSingleSet, Modifier.weight(0.82f), ButtonTone.OUTLINE, height = 58.dp)
            AppButton("加入今日跟练", onAdd, Modifier.weight(1f), height = 58.dp)
        }
    }
}

@Composable
private fun LoadRow(label: String, value: String) = Row(
    Modifier.fillMaxWidth().padding(vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, modifier = Modifier.weight(1f))
    Pill(value, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun CueRow(label: String, cue: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Palette.Green).padding(horizontal = 10.dp, vertical = 3.dp),
        )
        Text(cue, style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, modifier = Modifier.weight(1f))
    }
}

/** Breaking between clauses avoids leaving a single character on the second line. */
private fun String.breakAtLastComma(): String =
    lastIndexOf('，').let { if (it < 0) this else substring(0, it + 1) + "\n" + substring(it + 1) }

/** One segment per duration tier: passed tiers are full, the current one fills with easy ratings. */
@Composable
private fun GraduationProgress(progress: ExerciseProgress, load: String) {
    val needed = AdaptiveDuration.EASY_STREAK_TO_LEVEL_UP
    val currentTier = AdaptiveDuration.TIERS.indexOf(progress.currentDurationSec)
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp)) {
        Text(
            if (progress.isGraduatedAtCurrentWeight) "$load 已毕业" else "$load 毕业进度",
            style = MaterialTheme.typography.bodyLarge,
            color = Palette.Ink,
            modifier = Modifier.weight(1f),
        )
        if (!progress.isGraduatedAtCurrentWeight) {
            Text("${progress.consecutiveEasyCount} / $needed 次轻松", style = MaterialTheme.typography.bodyLarge, color = Palette.Green)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        AdaptiveDuration.TIERS.forEachIndexed { tier, _ ->
            val fraction = when {
                progress.isGraduatedAtCurrentWeight || tier < currentTier -> 1f
                tier == currentTier -> progress.consecutiveEasyCount.toFloat() / needed
                else -> 0f
            }
            ProgressBar(fraction, Modifier.weight(1f))
        }
    }
}
