package com.lianleme.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lianleme.app.R
import com.lianleme.app.data.BackupCounts
import com.lianleme.app.data.BackupException
import com.lianleme.app.data.ParsedBackup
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
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
    state: AppState,
    onPreset: (WorkoutPreset) -> Unit,
    onFreePick: () -> Unit,
    onSwim: () -> Unit,
    onUndoSwim: () -> Unit,
    onSaveSettings: (Settings) -> Unit,
    workoutInProgress: Boolean = false,
    onExportBackup: suspend () -> String = { "" },
    onParseBackup: (ByteArray) -> ParsedBackup = { throw BackupException("备份功能不可用") },
    onCurrentBackupCounts: suspend () -> BackupCounts = { BackupCounts(0, 0, 0, 0) },
    onRestoreBackup: suspend (ParsedBackup) -> Unit = {},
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
        SettingsDialog(
            settings = state.settings,
            weightKg = state.overview.weightKg,
            workoutInProgress = workoutInProgress,
            onSave = onSaveSettings,
            onExportBackup = onExportBackup,
            onParseBackup = onParseBackup,
            onCurrentBackupCounts = onCurrentBackupCounts,
            onRestoreBackup = onRestoreBackup,
            onDismiss = { showSettings = false },
        )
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
        "开始训练 · 5 分钟",
        { onPreset(WorkoutPreset.FIVE) },
        Modifier.fillMaxWidth(),
        icon = R.drawable.ic_play_arrow,
        height = 60.dp,
        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
    )
    VSpace(10.dp)
    AppButton("自由选动作", onFreePick, Modifier.fillMaxWidth(), ButtonTone.GREEN_TINT)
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
private fun SettingsDialog(
    settings: Settings,
    weightKg: Double,
    workoutInProgress: Boolean,
    onSave: (Settings) -> Unit,
    onExportBackup: suspend () -> String,
    onParseBackup: (ByteArray) -> ParsedBackup,
    onCurrentBackupCounts: suspend () -> BackupCounts,
    onRestoreBackup: suspend (ParsedBackup) -> Unit,
    onDismiss: () -> Unit,
) {
    val range = SettingsStore.TARGET_RANGE
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Saved on closing, so stepping past a weight does not count as having used it.
    var pickedKg by rememberSaveable { mutableDoubleStateOf(weightKg) }
    var weightDirty by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<ParsedBackup?>(null) }
    var currentCounts by remember { mutableStateOf<BackupCounts?>(null) }
    LaunchedEffect(weightKg) {
        if (!weightDirty) pickedKg = weightKg
    }
    fun stepWeight(by: Double) {
        pickedKg = (pickedKg + by).coerceIn(SettingsStore.WEIGHT_RANGE_KG)
        weightDirty = true
    }
    fun persistWeight() {
        if (weightDirty && pickedKg != weightKg) onSave(settings.copy(dumbbellWeightKg = pickedKg))
        weightDirty = false
    }
    fun close() {
        persistWeight()
        onDismiss()
    }
    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                persistWeight()
                val json = onExportBackup()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                    ?: throw BackupException("备份文件无法写入")
            } catch (failure: Exception) {
                error = failure.message ?: "备份文件无法写入"
            }
        }
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                if (workoutInProgress) throw BackupException("训练进行中，暂时不能恢复")
                persistWeight()
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw BackupException("备份文件无法读取")
                pending = onParseBackup(bytes)
                currentCounts = onCurrentBackupCounts()
            } catch (failure: Exception) {
                error = (failure as? BackupException)?.message ?: "备份文件无法读取"
            }
        }
    }
    AlertDialog(
        onDismissRequest = ::close,
        containerColor = Palette.Card,
        title = { Text("设置", style = MaterialTheme.typography.titleLarge, color = Palette.Ink) },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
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
                Text("数据备份与恢复", style = MaterialTheme.typography.titleMedium, color = Palette.Ink, fontWeight = FontWeight.Bold)
                AppButton("导出 JSON 备份", {
                    persistWeight()
                    exportFile.launch("lianleme-backup-${LocalDate.now()}.json")
                }, Modifier.fillMaxWidth())
                AppButton("从备份恢复", {
                    if (workoutInProgress) error = "训练进行中，暂时不能恢复"
                    else importFile.launch(arrayOf("application/json", "text/plain", "*/*"))
                }, Modifier.fillMaxWidth(), ButtonTone.GREEN_TINT)
                error?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, fontWeight = FontWeight.Bold) }
            }
        },
        confirmButton = { AppButton("好了", ::close, Modifier.widthIn(min = 96.dp), height = 46.dp) },
    )
    pending?.let { backup ->
        val current = currentCounts ?: BackupCounts(0, 0, 0, 0)
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = Palette.Card,
            title = { Text("从备份恢复", style = MaterialTheme.typography.titleLarge, color = Palette.Ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "备份时间 ${formatBackupTime(backup.exportedAt)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.Ink,
                        fontWeight = FontWeight.Bold,
                    )
                    CountHeader()
                    CountCompare("力量训练", current.strengthSessions, backup.counts.strengthSessions)
                    CountCompare("游泳记录", current.swimCheckIns, backup.counts.swimCheckIns)
                    CountCompare("动作进度", current.exerciseProgress, backup.counts.exerciseProgress)
                    CountCompare("成就", current.achievements, backup.counts.achievements)
                    Text(
                        "将覆盖当前的训练记录、成就和设置。",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.Ink,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = { AppButton("取消", { pending = null }, tone = ButtonTone.OUTLINE, height = 46.dp) },
            confirmButton = {
                AppButton("确认覆盖", {
                    scope.launch {
                        try {
                            onRestoreBackup(backup)
                            weightDirty = false
                            pickedKg = backup.settings.dumbbellWeightKg ?: weightKg
                            pending = null
                        } catch (failure: Exception) {
                            pending = null
                            error = failure.message ?: "备份内容不完整或已损坏"
                        }
                    }
                }, height = 46.dp)
            },
        )
    }
}

@Composable
private fun CountHeader() {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("数据", style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text("当前", style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, fontWeight = FontWeight.Bold)
        Text("  备份文件", style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CountCompare(label: String, current: Int, backup: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text("$current", style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, fontWeight = FontWeight.Bold)
        Text("  $backup", style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, fontWeight = FontWeight.Bold)
    }
}

private fun formatBackupTime(exportedAt: String): String =
    runCatching {
        OffsetDateTime.parse(exportedAt).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    }.getOrDefault(exportedAt)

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
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Palette.Ink, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        control()
    }
}
