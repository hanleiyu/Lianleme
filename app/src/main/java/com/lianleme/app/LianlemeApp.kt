package com.lianleme.app

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.lianleme.app.data.AppDatabase
import com.lianleme.app.data.SettingsStore
import com.lianleme.app.data.TrainingRepository
import com.lianleme.app.widget.TrainingWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.map
import java.time.Clock

private val Context.settingsDataStore by preferencesDataStore("settings")

class LianlemeApp : Application() {
    val container by lazy { AppContainer(this) }
}

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Outlives screens, so a finished workout is saved even if the user leaves right away. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val repository by lazy {
        TrainingRepository(
            db = AppDatabase.open(appContext),
            clock = Clock.systemDefaultZone(),
            chosenWeightKg = settings.settings.map { it.dumbbellWeightKg },
            onChanged = { TrainingWidget.refresh(appContext) },
        )
    }

    val settings by lazy {
        SettingsStore(appContext.settingsDataStore) { TrainingWidget.refresh(appContext) }
    }
}

val Context.container: AppContainer get() = (applicationContext as LianlemeApp).container
