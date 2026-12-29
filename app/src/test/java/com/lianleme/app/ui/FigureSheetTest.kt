package com.lianleme.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.ExerciseCatalog
import com.lianleme.app.ui.figure.FigureCanvas
import com.lianleme.app.ui.figure.PoseLibrary
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w1000dp-h1100dp-mdpi")
class FigureSheetTest {
    @Test
    fun `every dumbbell exercise has its own placeholder animation`() {
        assertEquals(ExerciseCatalog.of(Equipment.DUMBBELL).map { it.id }.toSet(), PoseLibrary.ids)
    }

    @Test
    fun `placeholder contact sheet`() {
        captureRoboImage("build/outputs/roborazzi/figure_sheet.png") {
            Column {
                ExerciseCatalog.of(Equipment.DUMBBELL).chunked(5).forEach { row ->
                    Row {
                        row.forEach { exercise ->
                            Column(Modifier.padding(2.dp)) {
                                Row {
                                    listOf(0f, 1f).forEach { t ->
                                        FigureCanvas(PoseLibrary[exercise.id]!!, Modifier.size(96.dp, 128.dp)) { t }
                                    }
                                }
                                Text(exercise.name, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
