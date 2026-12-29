package com.lianleme.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.lianleme.app.R
import com.lianleme.app.domain.Category
import com.lianleme.app.domain.Exercise
import com.lianleme.app.domain.WorkoutGenerator
import com.lianleme.app.ui.AppButton
import com.lianleme.app.ui.AppCard
import com.lianleme.app.ui.BackTitle
import com.lianleme.app.ui.ExerciseThumbnail
import com.lianleme.app.ui.FilterPills
import com.lianleme.app.ui.Pill
import com.lianleme.app.ui.PreviewState
import com.lianleme.app.ui.RowAction
import com.lianleme.app.ui.ScreenPadding
import com.lianleme.app.ui.VSpace
import com.lianleme.app.ui.theme.Palette
import kotlin.math.roundToInt

@Composable
fun PreviewScreen(
    preview: PreviewState,
    exercises: List<Exercise>,
    onBack: () -> Unit,
    onFilter: (Category?) -> Unit,
    onRegenerate: () -> Unit,
    onSwap: (Int) -> Unit,
    onStart: () -> Unit,
) {
    val plan = preview.plan
    val minutes = plan.preset?.minutes ?: (plan.totalSeconds(exercises) / 60f).roundToInt().coerceAtLeast(1)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = ScreenPadding).padding(top = 6.dp)) {
            BackTitle("今日跟练 · $minutes 分钟", onBack) {
                if (plan.preset != null) RowAction("换一套", onRegenerate, filled = true, icon = R.drawable.ic_refresh)
            }
        }
        if (plan.preset != null) {
            VSpace(6.dp)
            FilterPills(CategoryFilters, preview.category, onFilter)
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = ScreenPadding, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            itemsIndexed(plan.exerciseIds) { index, id ->
                val exercise = exercises.first { it.id == id }
                AppCard(padding = PaddingValues(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(13.dp),
                    ) {
                        ExerciseThumbnail(id, Modifier.size(63.dp, 84.dp).clip(RoundedCornerShape(14.dp)))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(exercise.info.name, style = MaterialTheme.typography.titleMedium, color = Palette.Ink)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Pill(
                                    "${exercise.progress.currentDurationSec} 秒" + if (plan.rounds > 1) " × ${plan.rounds}" else "",
                                    background = Palette.Neutral,
                                    textColor = Palette.Ink,
                                    line = Palette.Neutral,
                                )
                                if (exercise.info.isUnilateral) {
                                    Pill("左右各半", background = Palette.Neutral, textColor = Palette.Ink, line = Palette.Neutral)
                                }
                            }
                        }
                        if (WorkoutGenerator.swapCandidates(plan, index).isNotEmpty()) {
                            RowAction("换一个", { onSwap(index) })
                        }
                    }
                }
            }
        }
        AppButton(
            "开始跟练",
            onStart,
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = ScreenPadding, vertical = 12.dp),
            icon = R.drawable.ic_play_arrow,
            height = 60.dp,
            style = MaterialTheme.typography.titleLarge,
        )
    }
}
