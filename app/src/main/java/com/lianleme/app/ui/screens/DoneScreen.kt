package com.lianleme.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lianleme.app.R
import com.lianleme.app.data.Session
import com.lianleme.app.data.SessionExercise
import com.lianleme.app.domain.Exercise
import com.lianleme.app.domain.Feel
import com.lianleme.app.ui.AppButton
import com.lianleme.app.ui.AppCard
import com.lianleme.app.ui.AppIcon
import com.lianleme.app.ui.ButtonTone
import com.lianleme.app.ui.FeelIcon
import com.lianleme.app.ui.ModalCard
import com.lianleme.app.ui.Pill
import com.lianleme.app.ui.RowAction
import com.lianleme.app.ui.RowDivider
import com.lianleme.app.ui.ScreenPadding
import com.lianleme.app.ui.VSpace
import com.lianleme.app.ui.theme.Palette

@Composable
fun DoneScreen(
    session: Session,
    exercises: List<Exercise>,
    onExtraRound: () -> Unit,
    askingFeel: Boolean,
    onAskFeel: () -> Unit,
    onFeel: (Feel) -> Unit,
    onSkipFeel: () -> Unit,
    onRateExercise: (String, Feel) -> Unit,
    onLevelUp: () -> Unit,
    onClose: () -> Unit,
) {
    if (askingFeel) FeelDialog(session.feel, onFeel, onSkipFeel)
    var adjustEach by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().blur(if (askingFeel) 4.dp else 0.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            VSpace(22.dp)
            Box(Modifier.size(78.dp).clip(CircleShape).background(Palette.Green), contentAlignment = Alignment.Center) {
                AppIcon(R.drawable.ic_check, Color.White, size = 50.dp)
            }
            VSpace(12.dp)
            Text(
                "今日跟练完成 · ${session.minutes} 分钟",
                style = MaterialTheme.typography.titleLarge,
                color = Palette.Ink,
                textAlign = TextAlign.Center,
            )
            VSpace(10.dp)
            RowAction(
                session.feel?.let { "感觉 · ${it.label}" } ?: "记录感觉",
                onAskFeel,
                filled = session.feel != null,
                leading = session.feel?.let { feel -> { FeelIcon(feel, size = 18.dp) } },
            )
            VSpace(16.dp)
            AppButton(
                "再加一轮（+5 分钟）",
                onExtraRound,
                Modifier.fillMaxWidth(),
                icon = R.drawable.ic_bolt,
                height = 60.dp,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize * 1.12f),
            )
            if (session.exercises.any { it.feel == Feel.EASY }) {
                VSpace(10.dp)
                if (session.exercises.any { it.leveledUpNow }) {
                    AppButton("已升档", {}, Modifier.fillMaxWidth(), ButtonTone.GREEN_TINT, R.drawable.ic_check, height = 50.dp)
                } else {
                    AppButton("下次立刻升档", onLevelUp, Modifier.fillMaxWidth(), ButtonTone.GREEN_OUTLINE, R.drawable.ic_bolt, height = 50.dp)
                }
            }
            VSpace(14.dp)
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("练了 ${session.exercises.size} 个动作", style = MaterialTheme.typography.titleMedium, color = Palette.Ink, modifier = Modifier.weight(1f))
                    RowAction(if (adjustEach) "收起" else "逐个调整", { adjustEach = !adjustEach }, filled = adjustEach)
                }
                session.exercises.forEachIndexed { i, item ->
                    if (i > 0) RowDivider() else VSpace(4.dp)
                    val next = exercises.first { it.id == item.info.id }.progress.currentDurationSec
                    ExerciseResult(item, next, adjustEach) { onRateExercise(item.info.id, it) }
                }
            }
            VSpace(16.dp)
        }
        AppButton(
            "完成",
            onClose,
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = ScreenPadding, vertical = 12.dp),
            ButtonTone.OUTLINE,
            height = 56.dp,
        )
    }
}

@Composable
private fun FeelDialog(savedFeel: Feel?, onFeel: (Feel) -> Unit, onSkip: () -> Unit) = ModalCard(onSkip) {
    var picked by rememberSaveable { mutableStateOf(savedFeel) }
    Text(
        "这次练完感觉怎么样？",
        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
        color = Palette.Ink,
        textAlign = TextAlign.Center,
    )
    VSpace(18.dp)
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        Feel.entries.forEach { feel -> FeelOption(feel, feel == picked, { picked = feel }, Modifier.weight(1f)) }
    }
    VSpace(20.dp)
    AppButton(
        "确认",
        { picked?.let(onFeel) },
        Modifier.fillMaxWidth(),
        if (picked == null) ButtonTone.GREEN_TINT else ButtonTone.GREEN,
        height = 50.dp,
        enabled = picked != null,
    )
    VSpace(6.dp)
    TextButton(onSkip) {
        Text("先跳过", style = MaterialTheme.typography.bodyLarge, color = Palette.InkSoft)
    }
}

@Composable
private fun FeelOption(feel: Feel, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(18.dp)
    val glow = if (isSelected) Modifier.shadow(10.dp, shape, ambientColor = Palette.Green, spotColor = Palette.Green) else Modifier
    Surface(
        selected = isSelected,
        onClick = onClick,
        shape = shape,
        color = if (isSelected) Palette.Green else Color(0xFFF3F1EC),
        modifier = modifier.then(glow).semantics { role = Role.RadioButton },
    ) {
        Column(
            Modifier.padding(top = 19.dp, bottom = 15.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(46.dp).background(if (isSelected) Color.White.copy(alpha = 0.18f) else Color.White, RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center,
            ) {
                FeelIcon(feel, size = 32.dp, onGreen = isSelected)
            }
            Text(feel.label, style = MaterialTheme.typography.titleMedium, color = if (isSelected) Color.White else Palette.Ink)
        }
    }
}

@Composable
private fun ExerciseResult(item: SessionExercise, nextSeconds: Int, adjust: Boolean, onRate: (Feel) -> Unit) {
    Column(Modifier.padding(vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(item.info.name, style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, modifier = Modifier.weight(1f))
            if (nextSeconds != item.durationSec) {
                val up = nextSeconds > item.durationSec
                Pill(
                    "${item.durationSec} → $nextSeconds 秒",
                    background = if (up) Palette.GreenTint else Palette.AmberTint,
                    textColor = if (up) Palette.GreenDeep else Palette.AmberDeep,
                    line = if (up) Palette.GreenLine else Palette.AmberLine,
                )
            } else {
                Text("${item.durationSec} 秒 × ${item.sets}", style = MaterialTheme.typography.bodyMedium, color = Palette.Ink)
            }
        }
        if (adjust) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Feel.entries.forEach { feel ->
                    val isSelected = item.feel == feel
                    Surface(
                        onClick = { onRate(feel) },
                        shape = CircleShape,
                        color = if (isSelected) Palette.Green else Palette.Background,
                        border = BorderStroke(1.dp, if (isSelected) Palette.Green else Color(0xFFD9D5CB)),
                        modifier = Modifier.weight(1f).semantics {
                            selected = isSelected
                            contentDescription = "${item.info.name}${feel.label}"
                        },
                    ) {
                        Text(
                            feel.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) Color.White else Palette.Ink,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}
