package com.lianleme.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.lianleme.app.domain.Equipment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * [dumbbellWeightKg] is null until it is set once; [Overview.weightKg] is the weight in effect.
 * [equipment] is what the next generated workout uses.
 */
data class Settings(
    val weeklyDumbbellTarget: Int = 3,
    val weeklySwimTarget: Int = 1,
    val dumbbellWeightKg: Double? = null,
    val equipment: Equipment = Equipment.DUMBBELL,
    val soundOn: Boolean = true,
    val vibrationOn: Boolean = true,
)

class SettingsStore(
    private val store: DataStore<Preferences>,
    private val onChanged: suspend () -> Unit = {},
) {
    val settings: Flow<Settings> = store.data.map { prefs ->
        val defaults = Settings()
        Settings(
            weeklyDumbbellTarget = prefs[DUMBBELL_TARGET] ?: defaults.weeklyDumbbellTarget,
            weeklySwimTarget = prefs[SWIM_TARGET] ?: defaults.weeklySwimTarget,
            dumbbellWeightKg = prefs[DUMBBELL_WEIGHT],
            equipment = Equipment.entries.firstOrNull { it.name == prefs[EQUIPMENT] } ?: defaults.equipment,
            soundOn = prefs[SOUND] ?: defaults.soundOn,
            vibrationOn = prefs[VIBRATION] ?: defaults.vibrationOn,
        )
    }

    suspend fun save(settings: Settings) {
        store.edit {
            it[DUMBBELL_TARGET] = settings.weeklyDumbbellTarget.coerceIn(TARGET_RANGE)
            it[SWIM_TARGET] = settings.weeklySwimTarget.coerceIn(TARGET_RANGE)
            settings.dumbbellWeightKg?.let { kg -> it[DUMBBELL_WEIGHT] = kg.coerceIn(WEIGHT_RANGE_KG) }
            it[EQUIPMENT] = settings.equipment.name
            it[SOUND] = settings.soundOn
            it[VIBRATION] = settings.vibrationOn
        }
        onChanged()
    }

    /** Unlike [save], a null weight clears the stored preference instead of leaving the old one. */
    suspend fun restore(settings: Settings) {
        store.edit {
            it[DUMBBELL_TARGET] = settings.weeklyDumbbellTarget.coerceIn(TARGET_RANGE)
            it[SWIM_TARGET] = settings.weeklySwimTarget.coerceIn(TARGET_RANGE)
            val weight = settings.dumbbellWeightKg
            if (weight == null) it.remove(DUMBBELL_WEIGHT) else it[DUMBBELL_WEIGHT] = weight.coerceIn(WEIGHT_RANGE_KG)
            it[EQUIPMENT] = settings.equipment.name
            it[SOUND] = settings.soundOn
            it[VIBRATION] = settings.vibrationOn
        }
        onChanged()
    }

    companion object {
        val TARGET_RANGE = 1..7
        val WEIGHT_RANGE_KG = 0.5..20.0
        const val WEIGHT_STEP_KG = 0.5
        private val DUMBBELL_TARGET = intPreferencesKey("weekly_dumbbell_target")
        private val SWIM_TARGET = intPreferencesKey("weekly_swim_target")
        private val DUMBBELL_WEIGHT = doublePreferencesKey("dumbbell_weight_kg")
        private val EQUIPMENT = stringPreferencesKey("equipment")
        private val SOUND = booleanPreferencesKey("sound_on")
        private val VIBRATION = booleanPreferencesKey("vibration_on")
    }
}
