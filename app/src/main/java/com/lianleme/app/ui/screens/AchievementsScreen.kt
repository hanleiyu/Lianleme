package com.lianleme.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lianleme.app.R
import com.lianleme.app.domain.AchievementGroup
import com.lianleme.app.domain.AchievementTrack
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.Exercise
import com.lianleme.app.domain.Graduation
import com.lianleme.app.domain.TrackStatus
import com.lianleme.app.domain.Unlock
import com.lianleme.app.domain.formatKg
import com.lianleme.app.ui.AppButton
import com.lianleme.app.ui.AppCard
import com.lianleme.app.ui.AppIcon
import com.lianleme.app.ui.AppState
import com.lianleme.app.ui.Celebration
import com.lianleme.app.ui.FilterPills
import com.lianleme.app.ui.IconTile
import com.lianleme.app.ui.ModalCard
import com.lianleme.app.ui.Pill
import com.lianleme.app.ui.ProgressBar
import com.lianleme.app.ui.RowDivider
import com.lianleme.app.ui.ScreenPadding
import com.lianleme.app.ui.ScreenTitle
import com.lianleme.app.ui.VSpace
import com.lianleme.app.ui.icon
import com.lianleme.app.ui.theme.Palette

private val GroupFilters: List<Pair<AchievementGroup?, String>> =
    listOf(null to "全部") + AchievementGroup.entries.map { it to it.label }

private val MedalGold = Color(0xFFF4C361)

private enum class Accent(val solid: Color, val tint: Color, val text: Color, val line: Color) {
    GREEN(Palette.Green, Palette.GreenTint, Palette.GreenDeep, Palette.GreenLine),
    BLUE(Palette.Blue, Palette.BlueTint, Palette.BlueDeep, Palette.BlueLine),
    AMBER(Palette.Amber, Palette.AmberTint, Palette.AmberDeep, Palette.AmberLine),
}

private val AchievementTrack.accent: Accent
    get() = when (group) {
        AchievementGroup.SWIM -> Accent.BLUE
        AchievementGroup.RESILIENCE -> Accent.AMBER
        else -> Accent.GREEN
    }

@get:DrawableRes
internal val AchievementTrack.icon: Int
    get() = when (this) {
        AchievementTrack.SHOULDER_BACK_SETS -> R.drawable.ic_back_wings
        AchievementTrack.ARMS_SETS -> R.drawable.ic_arm
        AchievementTrack.LOWER_SETS -> R.drawable.ic_sneaker
        AchievementTrack.CORE_SETS -> R.drawable.ic_core_shield
        AchievementTrack.GRADUATIONS -> R.drawable.ic_school
        AchievementTrack.ENDURANCE -> R.drawable.ic_timer_up
        AchievementTrack.WEIGHT -> R.drawable.ic_dumbbell
        AchievementTrack.BAND_SESSIONS -> R.drawable.ic_band
        AchievementTrack.SWIMS -> R.drawable.ic_pool
        AchievementTrack.TOTAL_CHECK_INS -> R.drawable.ic_calendar_check
    }

@get:DrawableRes
internal val Celebration.medalIcon: Int
    get() = when (this) {
        is Celebration.Graduation -> R.drawable.ic_star
        is Celebration.Achievement -> unlock.track.icon
    }

private val Celebration.accent: Accent
    get() = when (this) {
        is Celebration.Graduation -> Accent.GREEN
        is Celebration.Achievement -> unlock.track.accent
    }

@Composable
fun AchievementsScreen(state: AppState) {
    var filter by rememberSaveable { mutableStateOf<AchievementGroup?>(null) }
    val tracks = state.overview.tracks
    val visible = tracks.filter { filter == null || it.track.group == filter }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("成就", Modifier.padding(horizontal = ScreenPadding).padding(top = 6.dp)) {
            Pill(
                "已解锁 ${tracks.sumOf { it.level }} / ${tracks.size * AchievementTrack.MAX_LEVEL}",
                style = MaterialTheme.typography.labelLarge,
            )
        }
        VSpace(6.dp)
        AppCard(Modifier.padding(horizontal = ScreenPadding), padding = PaddingValues(horizontal = 18.dp, vertical = 15.dp)) {
            GraduationSummary(Equipment.DUMBBELL, "当前哑铃 ${formatKg(state.overview.weightKg)} kg", state.exercises)
            VSpace(16.dp)
            GraduationSummary(Equipment.BAND, Equipment.BAND.label, state.exercises)
        }
        VSpace(14.dp)
        FilterPills(GroupFilters, filter, { filter = it })
        VSpace(12.dp)
        AppCard(Modifier.padding(horizontal = ScreenPadding), padding = PaddingValues(0.dp)) {
            visible.forEachIndexed { i, status ->
                TrackRow(status)
                if (i != visible.lastIndex) RowDivider(startIndent = 74.dp)
            }
        }
        val graduations = state.overview.graduations
        if (graduations.isNotEmpty() && (filter == null || filter == AchievementGroup.MOVES)) {
            VSpace(14.dp)
            GraduationRecords(graduations)
        }
        VSpace(20.dp)
    }
}

/** How many exercises for [equipment] are mastered with the load in use now. */
@Composable
private fun GraduationSummary(equipment: Equipment, title: String, exercises: List<Exercise>) {
    val progress = exercises.filter { it.info.equipment == equipment }.map { it.progress }
    val graduated = progress.count { it.isGraduatedAtCurrentWeight }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AppIcon(equipment.icon, Palette.Green, size = 24.dp)
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ink, modifier = Modifier.weight(1f))
        Text("毕业 $graduated / ${progress.size}", style = MaterialTheme.typography.bodyLarge, color = Palette.Green)
    }
    VSpace(9.dp)
    ProgressBar(graduated.toFloat() / progress.size)
}

/** Every graduation ever earned, including those at weights no longer in use. */
@Composable
private fun GraduationRecords(graduations: List<Graduation>) = AppCard(Modifier.padding(horizontal = ScreenPadding)) {
    Text("毕业记录", style = MaterialTheme.typography.titleMedium, color = Palette.Ink)
    VSpace(12.dp)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        graduations.forEach {
            Pill(
                "${it.info.shortName} · ${it.info.loadLabel(it.weightKg)}",
                style = MaterialTheme.typography.labelLarge,
                leading = { AppIcon(R.drawable.ic_star_medal, Palette.Green, size = 18.dp) },
            )
        }
    }
}

@Composable
private fun TrackRow(status: TrackStatus) {
    val track = status.track
    val accent = track.accent
    val earned = status.level > 0
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(track.icon, if (earned) accent.solid else Color(0xFFE5E8ED), if (earned) Color.White else Palette.InkSoft, 44.dp)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(track.title, style = MaterialTheme.typography.titleMedium, color = Palette.Ink, modifier = Modifier.weight(1f))
                Text(progressText(status), style = MaterialTheme.typography.bodyMedium, color = Palette.Ink)
            }
            VSpace(7.dp)
            ProgressBar(status.fraction, color = accent.solid, height = 7.dp)
        }
        Pill(
            "Lv.${status.level}",
            background = if (earned) accent.tint else Palette.Neutral,
            textColor = if (earned) accent.text else Palette.InkSoft,
            line = if (earned) accent.line else Palette.Neutral,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

private fun progressText(status: TrackStatus): String {
    val value = formatKg(status.value)
    val next = status.nextThreshold ?: return "$value ${status.track.unit} · 满级"
    return "$value / ${formatKg(next)} ${status.track.unit}"
}

@Composable
fun CelebrationDialog(celebration: Celebration, onDismiss: () -> Unit) {
    val title: String
    val body: String
    when (celebration) {
        is Celebration.Graduation -> {
            val exercise = celebration.exercise
            title = "${exercise.shortName} · ${exercise.loadLabel(celebration.weightKg)} 毕业"
            body = "${exercise.name} 60 秒已经很轻松\n" + when (exercise.equipment) {
                Equipment.DUMBBELL -> "可以换稍重的哑铃了"
                Equipment.BAND -> "可以把带子收紧一点了"
            }
        }
        is Celebration.Achievement -> {
            title = "${celebration.unlock.track.title} · Lv.${celebration.unlock.level}"
            body = unlockText(celebration.unlock)
        }
    }
    ModalCard(onDismiss) {
        Medal(celebration.medalIcon, celebration.accent)
        VSpace(16.dp)
        Pill("解锁新成就", style = MaterialTheme.typography.titleMedium)
        VSpace(14.dp)
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 34.sp),
            color = Palette.Ink,
            textAlign = TextAlign.Center,
            // The longest band names would otherwise break in the middle of a word.
            autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 25.sp, stepSize = 0.5.sp),
            maxLines = 1,
        )
        VSpace(8.dp)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, textAlign = TextAlign.Center)
        VSpace(22.dp)
        AppButton("收下徽章", onDismiss, Modifier.fillMaxWidth(), height = 58.dp, style = MaterialTheme.typography.titleLarge)
    }
}

private fun unlockText(unlock: Unlock): String {
    val amount = formatKg(unlock.track.thresholds[unlock.level - 1])
    return when (unlock.track) {
        AchievementTrack.SHOULDER_BACK_SETS -> "肩背动作练满 $amount 组"
        AchievementTrack.ARMS_SETS -> "手臂动作练满 $amount 组"
        AchievementTrack.LOWER_SETS -> "下肢动作练满 $amount 组"
        AchievementTrack.CORE_SETS -> "核心动作练满 $amount 组"
        AchievementTrack.GRADUATIONS -> "$amount 个动作已经毕业"
        AchievementTrack.ENDURANCE -> "$amount 个动作练到 45 秒以上"
        AchievementTrack.WEIGHT -> "用上了 $amount kg 哑铃"
        AchievementTrack.BAND_SESSIONS -> "用弹力带练完 $amount 次"
        AchievementTrack.SWIMS -> "今年游泳 $amount 次"
        AchievementTrack.TOTAL_CHECK_INS -> "累计开练 $amount 次"
    }
}

@Composable
private fun Medal(@DrawableRes icon: Int, accent: Accent) = Box(contentAlignment = Alignment.TopCenter) {
    MedalBody(accent, Modifier.size(112.dp, 132.dp))
    Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) { AppIcon(icon, MedalGold, size = 58.dp) }
}

@Composable
private fun MedalBody(accent: Accent, modifier: Modifier) = Canvas(modifier) {
    val radius = size.width / 2
    val center = Offset(radius, radius)
    fun ribbon(direction: Int, color: Color) = drawPath(
        Path().apply {
            val x = center.x + direction * radius * 0.42f
            moveTo(x - radius * 0.3f, radius * 1.6f)
            lineTo(x + radius * 0.3f, radius * 1.6f)
            lineTo(x + direction * radius * 0.2f + radius * 0.3f, size.height)
            lineTo(x + direction * radius * 0.2f, size.height - radius * 0.2f)
            lineTo(x + direction * radius * 0.2f - radius * 0.3f, size.height)
            close()
        },
        color,
    )
    val ribbonAccent = if (accent == Accent.AMBER) Accent.GREEN else Accent.AMBER
    ribbon(-1, ribbonAccent.solid)
    ribbon(1, ribbonAccent.text)
    drawCircle(accent.solid, radius, center)
    drawCircle(MedalGold, radius * 0.82f, center, style = Stroke(radius * 0.07f))
}
