package com.lianleme.app.ui

import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExerciseAnimationTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var view: View
    private var playing by mutableStateOf(true)
    private var fastPreview by mutableStateOf(false)

    private fun show(exerciseId: String, preview: Boolean = false) {
        playing = true
        fastPreview = preview
        runBlocking { ExerciseFrames.load(ApplicationProvider.getApplicationContext(), exerciseId, thumbnail = false) }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            // A pure red backdrop makes any see-through moment obvious.
            view = LocalView.current
            Box(Modifier.background(Color.Red)) {
                ExerciseAnimation(exerciseId, Modifier.size(150.dp, 200.dp), playing, fastPreview)
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    private fun pixels(): List<Int> {
        // captureToImage waits for a frame that never comes while the test clock is held.
        val bitmap = createBitmap(view.width, view.height)
        rule.runOnUiThread { view.draw(Canvas(bitmap)) }
        return IntArray(bitmap.width * bitmap.height)
            .also { bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height) }.asList()
    }

    /** Captures the middle of each hold, then steps to the next frame boundary. */
    private fun stills(holds: List<Int>): List<List<Int>> {
        var elapsedInHold = 0
        return holds.map { hold ->
            val mid = hold / 2
            rule.mainClock.advanceTimeBy((mid - elapsedInHold).toLong())
            pixels().also {
                rule.mainClock.advanceTimeBy((hold - mid).toLong())
                elapsedInHold = 0
            }
        }
    }

    @Test
    fun `two frames alternate on the exercise tempo`() {
        show("lateral_raise")
        val (a, b, c, d) = stills(listOf(1800, 1600, 1800, 1600))
        assertTrue(a != b)
        assertEquals(a, c)
        assertEquals(b, d)
    }

    @Test
    fun `fast preview still alternates every 900 ms`() {
        show("lateral_raise", preview = true)
        val (a, b, c, d) = stills(List(4) { FRAME_MILLIS })
        assertTrue(a != b)
        assertEquals(a, c)
        assertEquals(b, d)
    }

    @Test
    fun `three frames play in order and loop`() {
        show("dumbbell_thruster")
        val shown = stills(listOf(1900, 2100, 1900, 1900))
        assertEquals(3, shown.take(3).distinct().size)
        assertEquals(shown[0], shown[3])
    }

    @Test
    fun `the backdrop never shows through while frames change`() {
        show("lateral_raise")
        val wall = stills(listOf(1800, 1600)).minOf { Color(it.first()).green }
        repeat(90) {
            rule.mainClock.advanceTimeByFrame()
            val corner = Color(pixels().first()).green
            assertTrue("$it: $corner, wall $wall", corner > wall - 0.02f)
        }
    }

    @Test
    fun `pausing during a fade settles on one frame`() {
        show("lateral_raise")
        val (a, b) = stills(listOf(1800, 1600))
        while (pixels().let { it == a || it == b }) rule.mainClock.advanceTimeByFrame()
        playing = false
        rule.mainClock.advanceTimeBy(800)
        val paused = pixels()
        assertTrue(paused == a || paused == b)
        rule.mainClock.advanceTimeBy(3_000)
        assertEquals(paused, pixels())
    }
}
