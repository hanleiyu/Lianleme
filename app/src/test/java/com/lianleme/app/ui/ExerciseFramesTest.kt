package com.lianleme.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseFramesTest {
    @Test
    fun `frames are picked by pattern and ordered numerically`() {
        val files = listOf("frame_10.jpg", "frame_2.jpg", ".gitkeep", "frame_0.jpg", "cover.jpg", "frame_1.webp")
        assertEquals(
            listOf("frame_0.jpg", "frame_1.webp", "frame_2.jpg", "frame_10.jpg"),
            ExerciseFrames.orderedFrameNames(files),
        )
    }

    @Test
    fun `an empty folder yields no frames`() {
        assertEquals(emptyList<String>(), ExerciseFrames.orderedFrameNames(emptyList()))
    }
}
