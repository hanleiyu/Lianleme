package com.lianleme.app.workout

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.lianleme.app.domain.Cue
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** Plays short synthesized cues. They mix with music that is already playing. */
class CuePlayer(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val tracks: Map<Cue, AudioTrack> by lazy {
        Cue.entries.mapNotNull { cue -> createTrack(CueSynth.render(cue))?.let { cue to it } }.toMap()
    }

    fun play(cue: Cue, sound: Boolean, vibrate: Boolean) {
        if (sound) {
            tracks[cue]?.runCatching {
                if (playState == AudioTrack.PLAYSTATE_PLAYING) stop()
                reloadStaticData()
                play()
            }
        }
        if (vibrate && vibrator?.hasVibrator() == true && cue != Cue.TICK) {
            val millis = if (cue == Cue.COMPLETE) 500L else 180L
            val effect = VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE)
            // Without a usage Android files this under touch feedback, which many people turn off.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            }
        }
    }

    fun release() = tracks.values.forEach { it.release() }

    /** A device without a usable audio output should still be able to run a workout. */
    private fun createTrack(samples: ShortArray): AudioTrack? = runCatching {
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(CueSynth.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
            .apply { write(samples, 0, samples.size) }
    }.getOrNull()
}

object CueSynth {
    const val SAMPLE_RATE = 44_100

    private data class Note(val hertz: Double, val millis: Int)

    private fun notes(cue: Cue): List<Note> = when (cue) {
        Cue.TICK -> listOf(Note(880.0, 90))
        Cue.START -> listOf(Note(1318.5, 320))
        Cue.SWITCH_SIDE -> listOf(Note(1046.5, 110), Note(1046.5, 160))
        Cue.END -> listOf(Note(987.8, 120), Note(659.3, 240))
        Cue.COMPLETE -> listOf(Note(784.0, 130), Note(987.8, 130), Note(1318.5, 420))
    }

    fun render(cue: Cue): ShortArray = notes(cue).flatMap { tone(it).asList() }.toShortArray()

    private fun tone(note: Note): ShortArray {
        val count = SAMPLE_RATE * note.millis / 1000
        val ramp = SAMPLE_RATE * 5 / 1000
        return ShortArray(count) { i ->
            val angle = 2 * PI * note.hertz * i / SAMPLE_RATE
            val body = sin(angle) + 0.25 * sin(2 * angle)
            val decay = exp(-3.0 * i / count)
            // Short linear ramps at both ends keep the speaker from clicking.
            val edge = min(1.0, min(i, count - 1 - i) / ramp.toDouble())
            (body / 1.25 * decay * edge * 0.85 * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
