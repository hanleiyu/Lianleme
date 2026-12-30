package com.lianleme.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.lianleme.app.domain.WorkoutPreset
import com.lianleme.app.ui.AppRoot
import com.lianleme.app.ui.MainViewModel
import com.lianleme.app.ui.theme.LianlemeTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels {
        viewModelFactory {
            initializer {
                MainViewModel(container.repository, container.settings, container.scope, backup = container.backup)
            }
        }
    }
    private var launchPreset by mutableStateOf<WorkoutPreset?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(transparent, transparent),
            navigationBarStyle = SystemBarStyle.light(transparent, transparent),
        )
        super.onCreate(savedInstanceState)
        // After a recreation the original intent is still attached and must not fire again.
        if (savedInstanceState == null) launchPreset = presetFrom(intent)
        setContent {
            LianlemeTheme {
                AppRoot(viewModel, launchPreset, onLaunchPresetHandled = { launchPreset = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchPreset = presetFrom(intent)
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppResumed()
    }

    companion object {
        fun openIntent(context: Context): Intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        fun workoutIntent(context: Context, preset: WorkoutPreset): Intent = openIntent(context)
            .setAction(Intent.ACTION_VIEW)
            .setData("lianleme://workout/${preset.minutes}".toUri())

        /** Accepts `lianleme://workout/5`. Legacy `lianleme://workout/10` also starts 5 minutes. */
        fun presetFrom(intent: Intent?): WorkoutPreset? {
            val uri = intent?.data ?: return null
            // Reopening from Recents replays the last widget intent.
            if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
            if (uri.scheme != "lianleme" || uri.host != "workout") return null
            return uri.lastPathSegment?.toIntOrNull()?.let(WorkoutPreset::ofMinutes)
        }
    }
}
