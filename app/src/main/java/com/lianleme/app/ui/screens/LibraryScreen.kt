package com.lianleme.app.ui.screens

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lianleme.app.R
import com.lianleme.app.domain.AdaptiveDuration
import com.lianleme.app.domain.Category
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.Exercise
import com.lianleme.app.ui.AppButton
import com.lianleme.app.ui.AppIcon
import com.lianleme.app.ui.ButtonTone
import com.lianleme.app.ui.ExerciseThumbnail
import com.lianleme.app.ui.FilterPills
import com.lianleme.app.ui.ModalCard
import com.lianleme.app.ui.Pill
import com.lianleme.app.ui.RowAction
import com.lianleme.app.ui.RowDivider
import com.lianleme.app.ui.ScreenPadding
import com.lianleme.app.ui.ScreenTitle
import com.lianleme.app.ui.SegmentedControl
import com.lianleme.app.ui.VSpace
import com.lianleme.app.ui.rowClick
import com.lianleme.app.ui.theme.Palette

private val EquipmentFilters: List<Pair<Equipment?, String>> = listOf(null to "全部") + Equipment.entries.map { it to it.label }

val CategoryFilters: List<Pair<Category?, String>> = listOf(null to "全部") + Category.entries.map { it to it.label }

@Composable
fun LibraryScreen(
    exercises: List<Exercise>,
    equipment: Equipment?,
    onEquipment: (Equipment?) -> Unit,
    selection: List<String>,
    onToggle: (String) -> Unit,
    onOpen: (String) -> Unit,
    onGo: () -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf<Category?>(null) }
    val visible = exercises.filter {
        (filter == null || it.info.category == filter) && (equipment == null || it.info.equipment == equipment)
    }
    // Each filter combination starts at the top, and only the one on screen gets its position back on return.
    // The key is text because the saved position is found by hash, and null and the first enum entry share one.
    val listState = key("$equipment $filter") { rememberLazyListState() }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("动作库", Modifier.padding(horizontal = ScreenPadding).padding(top = 6.dp)) {
            Pill("共 ${visible.size} 个", style = MaterialTheme.typography.labelLarge)
        }
        VSpace(6.dp)
        SegmentedControl(EquipmentFilters, equipment, onEquipment, Modifier.padding(horizontal = ScreenPadding))
        VSpace(10.dp)
        FilterPills(CategoryFilters, filter, { filter = it })
        VSpace(12.dp)
        Box(Modifier.weight(1f)) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = ScreenPadding,
                    end = ScreenPadding,
                    bottom = if (selection.isEmpty()) 16.dp else 92.dp,
                ),
            ) {
                itemsIndexed(visible, key = { _, it -> it.id }) { index, exercise ->
                    val shape = RoundedCornerShape(
                        topStart = if (index == 0) 22.dp else 0.dp,
                        topEnd = if (index == 0) 22.dp else 0.dp,
                        bottomStart = if (index == visible.lastIndex) 22.dp else 0.dp,
                        bottomEnd = if (index == visible.lastIndex) 22.dp else 0.dp,
                    )
                    Column(Modifier.clip(shape).background(Palette.Card)) {
                        LibraryRow(exercise, exercise.id in selection, { onToggle(exercise.id) }, { onOpen(exercise.id) })
                        if (index != visible.lastIndex) RowDivider(startIndent = 82.dp)
                    }
                }
            }
            // Qualified because the enclosing Column would otherwise pick its own overload.
            androidx.compose.animation.AnimatedVisibility(
                visible = selection.isNotEmpty(),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) { SelectionBar(selection.size, onGo) }
        }
    }
}

@Composable
private fun LibraryRow(exercise: Exercise, isAdded: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    val progress = exercise.progress
    Row(
        Modifier.fillMaxWidth().rowClick("查看${exercise.info.name}", onOpen).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        ExerciseThumbnail(exercise.id, Modifier.size(55.dp, 73.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(exercise.info.name, style = MaterialTheme.typography.titleMedium, color = Palette.Ink)
            val detail = when {
                progress.isGraduatedAtCurrentWeight -> null
                progress.consecutiveEasyCount > 0 ->
                    "${progress.consecutiveEasyCount}/${AdaptiveDuration.EASY_STREAK_TO_LEVEL_UP} 轻松"
                progress.completedSetsCount > 0 -> "已练 ${progress.completedSetsCount} 组"
                exercise.info.isUnilateral -> "单侧"
                else -> null
            }
            Text(
                listOfNotNull(exercise.info.category.label, "${progress.currentDurationSec} 秒", detail).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.InkSoft,
            )
            if (progress.isGraduatedAtCurrentWeight) Pill(
                    "${exercise.info.loadLabel(progress.weightKg)} 已毕业",
                    leading = { AppIcon(R.drawable.ic_star_medal, Palette.Green, size = 16.dp) },
                )
        }
        if (isAdded) RowAction("已加入", onToggle, filled = true) else RowAction("加入", onToggle, icon = R.drawable.ic_add)
    }
}

@Composable
private fun SelectionBar(count: Int, onGo: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.padding(horizontal = ScreenPadding, vertical = 12.dp).fillMaxWidth()
            .shadow(10.dp, shape).background(Palette.Green, shape)
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("已选 $count 个动作", style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.weight(1f))
        Row(
            Modifier.clip(RoundedCornerShape(14.dp)).background(Palette.Card).rowClick("去跟练", onGo)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text("去跟练", style = MaterialTheme.typography.titleMedium, color = Palette.Ink)
            AppIcon(R.drawable.ic_arrow_forward, Palette.Ink, size = 18.dp)
        }
    }
}

/** Asked when an exercise for [tapped] is added while [pickedCount] for the other equipment are picked. */
@Composable
fun EquipmentConflictDialog(tapped: Equipment, pickedCount: Int, onResolve: (switchEquipment: Boolean) -> Unit) {
    val picked = Equipment.entries.first { it != tapped }
    ModalCard({ onResolve(false) }) {
        Text("一次只练一种器械", style = MaterialTheme.typography.titleLarge, color = Palette.Ink)
        VSpace(10.dp)
        Text(
            "已选 $pickedCount 个${picked.label}动作\n换成${tapped.label}会重新开始选",
            style = MaterialTheme.typography.bodyLarge,
            color = Palette.Ink,
            textAlign = TextAlign.Center,
        )
        VSpace(20.dp)
        AppButton("换成${tapped.label}", { onResolve(true) }, Modifier.fillMaxWidth())
        VSpace(10.dp)
        AppButton("继续选${picked.label}", { onResolve(false) }, Modifier.fillMaxWidth(), ButtonTone.OUTLINE)
    }
}
