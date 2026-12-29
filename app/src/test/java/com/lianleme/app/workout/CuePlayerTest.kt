package com.lianleme.app.workout

import android.content.Context
import android.os.VibrationAttributes
import android.os.VibratorManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lianleme.app.domain.Cue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class CuePlayerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val vibrator = shadowOf(context.getSystemService(VibratorManager::class.java).defaultVibrator)
    private val player = CuePlayer(context)

    @Test
    fun `cues vibrate as a timer, not as touch feedback`() {
        player.play(Cue.START, sound = false, vibrate = true)

        assertTrue(vibrator.isVibrating)
        val attributes = vibrator.vibrationAttributesFromLastVibration as VibrationAttributes?
        assertEquals(VibrationAttributes.USAGE_ALARM, attributes?.usage)
    }

    @Test
    fun `countdown ticks and disabled vibration stay still`() {
        player.play(Cue.TICK, sound = false, vibrate = true)
        player.play(Cue.START, sound = false, vibrate = false)

        assertFalse(vibrator.isVibrating)
    }
}
