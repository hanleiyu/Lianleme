package com.lianleme.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lianleme.app.R
import com.lianleme.app.data.Settings
import com.lianleme.app.data.SettingsStore
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.WorkoutPreset
import com.lianleme.app.domain.formatKg
import com.lianleme.app.domain.strengthTitle
import com.lianleme.app.ui.AppButton
import com.lianleme.app.ui.AppCard
import com.lianleme.app.ui.AppIcon
import com.lianleme.app.ui.AppState
import com.lianleme.app.ui.ButtonTone
import com.lianleme.app.ui.CircleButton
import com.lianleme.app.ui.IconTile
import com.lianleme.app.ui.Pill
import com.lianleme.app.ui.ProgressBar
import com.lianleme.app.ui.ScreenPadding
import com.lianleme.app.ui.ScreenTitle
import com.lianleme.app.ui.SegmentedControl
import com.lianleme.app.ui.Stepper
import com.lianleme.app.ui.VSpace
import com.lianleme.app.ui.icon
import com.lianleme.app.ui.rowClick
import com.lianleme.app.ui.theme.Palette

@Composable
fun HomeScreen(
    state: AppState,
    onPreset: (WorkoutPreset) -> Unit,
    onFreePick: () -> Unit,
    onSwim: () -> Unit,
    onUndoSwim: () -> Unit,
    onSaveSettings: (Settings) -> Unit,
) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenTitle("练了么", Modifier.padding(top = 6.dp)) {
            Pill("第 ${state.overview.week.isoWeek} 周", style = MaterialTheme.typography.labelLarge)
            CircleButton(R.drawable.ic_settings, "设置", { showSettings = true })
        }
        StrengthCard(
            state,
            onEquipment = { onSaveSettings(state.settings.copy(equipment = it)) },
            onPreset,
            onFreePick,
            onEditTarget = { showSettings = true },
        )
        SwimCard(state, onSwim, onUndoSwim)
        VSpace(8.dp)
    }
    if (showSettings) {
        SettingsDialog(state.settings, state.overview.weightKg, onSaveSettings) { showSettings = false }
    }
}

@Composable
private fun StrengthCard(
    state: AppState,
    onEquipment: (Equipment) -> Unit,
    onPreset: (WorkoutPreset) -> Unit,
    onFreePick: () -> Unit,
    onEditTarget: () -> Unit,
) = AppCard {
    val done = state.overview.week.dumbbellCount
    val target = state.settings.weeklyDumbbellTarget
    val equipment = state.settings.equipment
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconTile(equipment.icon, Palette.GreenTint, Palette.Green)
        Text(
            strengthTitle(equipment, state.overview.weightKg),
            style = MaterialTheme.typography.titleMedium,
            color = Palette.Ink,
        )
    }
    Row(
        Modifier.fillMaxWidth().rowClick("修改每周目标", onEditTarget).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("本周进度", style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, modifier = Modifier.weight(1f))
        WeekCount(done, target, Palette.Green)
    }
    ProgressBar(done.toFloat() / target, height = 11.dp)
    VSpace(18.dp)
    SegmentedControl(Equipment.entries.map { it to it.label }, equipment, onEquipment, icon = Equipment::icon)
    VSpace(12.dp)
    AppButton(
        "10 分钟开练",
        { onPreset(WorkoutPreset.TEN) },
        Modifier.fillMaxWidth(),
        icon = R.drawable.ic_play_arrow,
        height = 60.dp,
        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
    )
    VSpace(10.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AppButton("5 分钟保底", { onPreset(WorkoutPreset.FIVE) }, Modifier.weight(1f), ButtonTone.GREEN_TINT)
        AppButton("自由选动作", onFreePick, Modifier.weight(1f), ButtonTone.GREEN_TINT)
    }
    state.overview.comebackMessage?.let { message ->
        VSpace(14.dp)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Palette.AmberTint,
            border = BorderStroke(1.dp, Palette.AmberLine),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppIcon(R.drawable.ic_schedule, Palette.Amber, size = 20.dp)
                Text(message, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = Palette.AmberDeep)
            }
        }
    }
}

@Composable
private fun SwimCard(state: AppState, onSwim: () -> Unit, onUndoSwim: () -> Unit) = AppCard {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconTile(R.drawable.ic_pool, Palette.BlueTint, Palette.Blue)
        Text("本周游泳", style = MaterialTheme.typography.titleMedium, color = Palette.Ink, modifier = Modifier.weight(1f))
        if (state.overview.canUndoSwim) {
            Surface(
                onClick = onUndoSwim,
                shape = CircleShape,
                color = Palette.BlueTint,
                border = BorderStroke(1.dp, Palette.BlueLine),
                modifier = Modifier.heightIn(min = 38.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AppIcon(R.drawable.ic_undo, Palette.BlueDeep, size = 17.dp)
                    Text("撤销", style = MaterialTheme.typography.labelLarge, color = Palette.BlueDeep)
                }
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        WeekCount(state.overview.week.swimCount, state.settings.weeklySwimTarget, Palette.Blue, Modifier.weight(1f).padding(start = 52.dp))
        Surface(onClick = onSwim, shape = CircleShape, color = Palette.Blue, modifier = Modifier.semantics { contentDescription = "游了" }) {
            Text(
                "游了",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 34.dp, vertical = 15.dp),
            )
        }
    }
}

@Composable
private fun WeekCount(done: Int, target: Int, color: Color, modifier: Modifier = Modifier) = Text(
    buildAnnotatedString {
        withStyle(SpanStyle(color = color)) { append("$done") }
        append("/$target")
    },
    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 36.sp, lineHeight = 46.sp),
    color = Palette.Ink,
    modifier = modifier,
)

@Composable
private fun SettingsDialog(settings: Settings, weightKg: Double, onSave: (Settings) -> Unit, onDismiss: () -> Unit) {
    val range = SettingsStore.TARGET_RANGE
    // Saved on closing, so stepping past a weight does not count as having used it.
    var pickedKg by rememberSaveable { mutableDoubleStateOf(weightKg) }
    fun stepWeight(by: Double) {
        pickedKg = (pickedKg + by).coerceIn(SettingsStore.WEIGHT_RANGE_KG)
    }
    fun close() {
        if (pickedKg != weightKg) onSave(settings.copy(dumbbellWeightKg = pickedKg))
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = ::close,
        containerColor = Palette.Card,
        title = { Text("设置", style = MaterialTheme.typography.titleLarge, color = Palette.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SettingRow("每周力量") {
                    Stepper(
                        "${settings.weeklyDumbbellTarget} 次",
                        { onSave(settings.copy(weeklyDumbbellTarget = (settings.weeklyDumbbellTarget - 1).coerceIn(range))) },
                        { onSave(settings.copy(weeklyDumbbellTarget = (settings.weeklyDumbbellTarget + 1).coerceIn(range))) },
                        "减少每周力量次数",
                        "增加每周力量次数",
                    )
                }
                SettingRow("每周游泳") {
                    Stepper(
                        "${settings.weeklySwimTarget} 次",
                        { onSave(settings.copy(weeklySwimTarget = (settings.weeklySwimTarget - 1).coerceIn(range))) },
                        { onSave(settings.copy(weeklySwimTarget = (settings.weeklySwimTarget + 1).coerceIn(range))) },
                        "减少每周游泳次数",
                        "增加每周游泳次数",
                    )
                }
                SettingRow("哑铃重量") {
                    Stepper(
                        "${formatKg(pickedKg)} kg",
                        { stepWeight(-SettingsStore.WEIGHT_STEP_KG) },
                        { stepWeight(SettingsStore.WEIGHT_STEP_KG) },
                        "减轻哑铃重量",
                        "增加哑铃重量",
                    )
                }
                SettingRow("跟练提示音") {
                    AppSwitch("跟练提示音", settings.soundOn) { onSave(settings.copy(soundOn = it)) }
                }
                SettingRow("跟练震动") {
                    AppSwitch("跟练震动", settings.vibrationOn) { onSave(settings.copy(vibrationOn = it)) }
                }
            }
        },
        confirmButton = { AppButton("好了", ::close, Modifier.widthIn(min = 96.dp), height = 46.dp) },
    )
}

@Composable
private fun AppSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) = Switch(
    checked,
    onChange,
    Modifier.semantics { contentDescription = label },
    colors = SwitchDefaults.colors(checkedTrackColor = Palette.Green, uncheckedBorderColor = Palette.InkSoft, uncheckedThumbColor = Palette.InkSoft),
)

@Composable
private fun SettingRow(label: String, control: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, modifier = Modifier.weight(1f))
        control()
    }
}
