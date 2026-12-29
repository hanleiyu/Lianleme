package com.lianleme.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lianleme.app.R
import com.lianleme.app.data.Session
import com.lianleme.app.domain.DayMark
import com.lianleme.app.domain.Feel
import com.lianleme.app.ui.AppCard
import com.lianleme.app.ui.AppIcon
import com.lianleme.app.ui.AppState
import com.lianleme.app.ui.FeelIcon
import com.lianleme.app.ui.Pill
import com.lianleme.app.ui.ScreenPadding
import com.lianleme.app.ui.ScreenTitle
import com.lianleme.app.ui.VSpace
import com.lianleme.app.ui.theme.Palette

private val WeekdayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

@Composable
fun StatsScreen(state: AppState) {
    val overview = state.overview
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, top = 6.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("统计") }
        item { WeekCompletion(state) }
        item { WeekStrip(overview.week.isoWeek, overview.week.days) }
        if (overview.history.isNotEmpty()) {
            item {
                Text("最近训练", style = MaterialTheme.typography.titleMedium, color = Palette.Ink, modifier = Modifier.padding(top = 6.dp))
            }
            items(overview.history, key = { it.id }) { HistoryRow(it) }
        }
    }
}

@Composable
private fun WeekCompletion(state: AppState) = AppCard(color = Palette.Green) {
    Text("本周已完成", style = MaterialTheme.typography.titleMedium, color = Color.White)
    VSpace(12.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CountTile("力量", state.overview.week.dumbbellCount, state.settings.weeklyDumbbellTarget, Palette.Green, Modifier.weight(1f))
        CountTile("游泳", state.overview.week.swimCount, state.settings.weeklySwimTarget, Palette.Blue, Modifier.weight(1f))
    }
    VSpace(12.dp)
    YearTotal(R.drawable.ic_dumbbell, "今年力量累计 ${state.overview.yearlyWorkouts} 次")
    VSpace(8.dp)
    YearTotal(R.drawable.ic_pool, "今年游泳累计 ${state.overview.yearlySwims} 次")
}

@Composable
private fun YearTotal(@DrawableRes icon: Int, text: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Palette.GreenDeep).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        AppIcon(icon, Color.White)
        Text(text, style = MaterialTheme.typography.titleMedium, color = Color.White)
    }
}

@Composable
private fun CountTile(label: String, count: Int, target: Int, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Palette.Card).padding(horizontal = 18.dp, vertical = 13.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Palette.Ink)
        Text("$count/$target", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 32.sp, lineHeight = 42.sp), color = color)
    }
}

@Composable
private fun WeekStrip(isoWeek: Int, days: List<DayMark>) = AppCard {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("本周记录", style = MaterialTheme.typography.titleMedium, color = Palette.Ink, modifier = Modifier.weight(1f))
        Pill("第 $isoWeek 周")
    }
    VSpace(14.dp)
    Row {
        days.forEachIndexed { i, day ->
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = true) {
                    contentDescription = WeekdayNames[i] + (if (day.dumbbell) " 力量" else "") + (if (day.swim) " 游泳" else "")
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    WeekdayNames[i],
                    style = MaterialTheme.typography.labelMedium,
                    color = if (day.isToday) Palette.Green else Palette.Ink,
                )
                DayDot(day)
            }
        }
    }
    VSpace(14.dp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)) {
        Legend(Palette.Green, "力量")
        Legend(Palette.Blue, "游泳")
    }
}

@Composable
private fun DayDot(day: DayMark) {
    val base = Modifier.size(36.dp).clip(CircleShape)
    val ring = if (day.isToday) Modifier.border(2.5.dp, Palette.GreenDeep, CircleShape) else Modifier
    when {
        day.dumbbell && day.swim -> Box(
            base.background(Brush.verticalGradient(0.5f to Palette.Green, 0.5f to Palette.Blue)).then(ring),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AppIcon(R.drawable.ic_dumbbell, Color.White, size = 15.dp)
                AppIcon(R.drawable.ic_pool, Color.White, size = 15.dp)
            }
        }
        day.dumbbell -> Box(base.background(Palette.Green).then(ring), contentAlignment = Alignment.Center) {
            AppIcon(R.drawable.ic_dumbbell, Color.White, size = 20.dp)
        }
        day.swim -> Box(base.background(Palette.Blue).then(ring), contentAlignment = Alignment.Center) {
            AppIcon(R.drawable.ic_pool, Color.White, size = 20.dp)
        }
        day.isToday -> Box(base.background(Palette.Card).then(ring))
        else -> Box(base.background(Color(0xFFEFEBE2)).border(1.dp, Color(0xFFDDD8CC), CircleShape))
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(11.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Palette.Ink)
    }
}

@Composable
private fun HistoryRow(session: Session) = AppCard(padding = PaddingValues(16.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "${session.date.monthValue}月${session.date.dayOfMonth}日 ${WeekdayNames[session.date.dayOfWeek.value - 1]}",
            style = MaterialTheme.typography.titleMedium,
            color = Palette.Ink,
            modifier = Modifier.weight(1f),
        )
        session.feel?.let { feel ->
            val tired = feel == Feel.TIRED
            Pill(
                feel.label,
                background = if (tired) Palette.AmberTint else Palette.GreenTint,
                textColor = if (tired) Palette.AmberDeep else Palette.GreenDeep,
                line = if (tired) Palette.AmberLine else Palette.GreenLine,
                leading = { FeelIcon(feel, size = 18.dp) },
            )
        }
        Pill("${session.minutes} 分钟", background = Palette.Neutral, textColor = Palette.Ink, line = Palette.Neutral)
    }
    VSpace(8.dp)
    Text(
        session.exercises.joinToString("、") { it.info.name },
        style = MaterialTheme.typography.bodyMedium,
        color = Palette.InkSoft,
    )
}
