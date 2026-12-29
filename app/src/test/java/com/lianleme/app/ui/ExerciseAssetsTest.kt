package com.lianleme.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lianleme.app.domain.ExerciseCatalog
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExerciseAssetsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    // Robolectric lists nested files as well, unlike a device.
    private val folders = context.assets.list("exercises").orEmpty().map { it.substringBefore('/') }.toSet() - "manifest.json"

    private fun frames(id: String) = context.assets.list("exercises/$id").orEmpty().sorted()

    @Test
    fun `every exercise has photos and no folder is left over`() {
        val required = ExerciseCatalog.all.map { it.id }.toSet()
        assertEquals(44, required.size)
        assertEquals(emptySet<String>(), required - folders)
        assertEquals(emptySet<String>(), folders - required)
    }

    @Test
    fun `folders and manifest name the same exercises and frames`() {
        val manifest = JSONObject(context.assets.open("exercises/manifest.json").bufferedReader().readText())
        assertEquals(folders, manifest.keys().asSequence().toSet())

        val threeFrames = setOf("wood_chopper", "dumbbell_thruster", "dumbbell_halo", "standing_twist")
        folders.forEach { id ->
            val expected = List(if (id in threeFrames) 3 else 2) { "frame_$it.jpg" }
            val listed = manifest.getJSONArray(id)
            assertEquals(id, expected, List(listed.length(), listed::getString))
            assertEquals(id, expected, frames(id))
        }
    }

    @Test
    fun `every frame is a 600 by 800 portrait that the app can load`() = runBlocking {
        folders.forEach { id ->
            frames(id).forEach { name ->
                val size = context.assets.open("exercises/$id/$name").use(BitmapFactory::decodeStream)
                assertEquals("$id/$name", 600 to 800, size.width to size.height)
            }
            assertEquals(id, frames(id).size, ExerciseFrames.load(context, id, thumbnail = false).size)
            assertEquals(id, 1, ExerciseFrames.load(context, id, thumbnail = true).size)
        }
    }
}
