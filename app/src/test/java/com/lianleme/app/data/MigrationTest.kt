package com.lianleme.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lianleme.app.FakeClock
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.ExerciseCatalog
import com.lianleme.app.domain.Feel
import com.lianleme.app.domain.WorkoutPlan
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val firstReleaseIds = listOf(
        "lateral_raise", "shoulder_press", "front_raise", "reverse_fly", "rear_delt_row", "gorilla_row", "shrug",
        "biceps_curl", "hammer_curl", "reverse_curl", "overhead_extension", "triceps_kickback",
        "goblet_squat", "dumbbell_squat", "sumo_squat", "reverse_lunge", "split_squat", "goblet_side_lunge",
        "romanian_deadlift", "single_leg_deadlift", "calf_raise",
        "side_bend", "wood_chop", "thruster", "halo", "standing_twist",
    )

    /** Builds the file from the exported schema, as an APK with that database version would have left it. */
    private fun createDatabase(name: String, version: Int, insert: (SQLiteDatabase) -> Unit) {
        val schema = JSONObject(File("schemas/com.lianleme.app.data.AppDatabase/$version.json").readText())
            .getJSONObject("database")
        val path = context.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
            val entities = schema.getJSONArray("entities")
            repeat(entities.length()) {
                val entity = entities.getJSONObject(it)
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
            }
            val setup = schema.getJSONArray("setupQueries")
            repeat(setup.length()) { db.execSQL(setup.getString(it)) }
            insert(db)
            db.version = version
        }
    }

    private fun createFirstReleaseDatabase(name: String) = createDatabase(name, version = 1) { db ->
        db.execSQL("INSERT INTO workout_session VALUES (1, 0, 20000, 5, 1, 'EASY')")
        firstReleaseIds.forEachIndexed { i, id ->
            db.execSQL("INSERT INTO exercise_progress VALUES ('$id', 45, ${if (i == 0) 1.5 else 2.0}, 1, ${if (i < 2) 1 else 0}, ${i + 1})")
            db.execSQL(
                "INSERT INTO session_exercise (sessionId, exerciseId, position, sets, durationSec, weightKg, leveledUpNow) " +
                    "VALUES (1, '$id', $i, 1, 45, 2.0, 0)",
            )
        }
    }

    @Test
    fun `history and graduations from the first release are kept`() = runBlocking {
        createFirstReleaseDatabase("migration.db")

        val db = AppDatabase.open(context, "migration.db")
        val progress = db.trainingDao().observeProgress().first().associateBy { it.exerciseId }
        val session = db.trainingDao().observeSessions().first().single()
        val overview = TrainingRepository(db, Clock.systemUTC()).overview.first()
        db.close()

        // The catalog order has not changed, so position identifies each exercise across the rename.
        val ids = ExerciseCatalog.of(Equipment.DUMBBELL).map { it.id }
        assertEquals(ids.toSet(), progress.keys)
        assertEquals(List(ids.size) { it + 1 }, ids.map { progress.getValue(it).completedSetsCount })
        assertEquals(ids, session.exercises.sortedBy { it.position }.map { it.exerciseId })

        assertEquals("the weight most exercises had becomes the global one", 2.0, overview.weightKg, 0.0)
        assertEquals(
            listOf("shoulder_press" to 2.0, "lateral_raise" to 1.5),
            overview.graduations.map { it.info.id to it.weightKg },
        )
        assertEquals(2, overview.totals.graduatedCount)
    }

    @Test
    fun `everything recorded before bands existed is kept and counts as dumbbells`() = runBlocking {
        createDatabase("bands.db", version = 3) { db ->
            db.execSQL("INSERT INTO workout_session VALUES (1, 0, 20000, 5, 1, 'EASY')")
            db.execSQL("INSERT INTO workout_session VALUES (2, 0, 20001, 10, 1, NULL)")
            db.execSQL("INSERT INTO workout_session VALUES (3, 0, 20002, 1, 0, 'TIRED')")
            listOf(1, 2, 3).forEach { session ->
                db.execSQL(
                    "INSERT INTO session_exercise (sessionId, exerciseId, position, sets, durationSec, weightKg, leveledUpNow) " +
                        "VALUES ($session, 'lateral_raise', 0, $session, 45, 2.0, 0)",
                )
            }
            db.execSQL("INSERT INTO exercise_progress VALUES ('lateral_raise', 60, 2.0, 1, 6)")
            db.execSQL("INSERT INTO exercise_graduation VALUES ('lateral_raise', 1.5)")
            db.execSQL("INSERT INTO swim_check_in (epochDay, atMillis) VALUES (20001, 0)")
            db.execSQL("INSERT INTO achievement_level VALUES ('GRADUATIONS', 1)")
        }

        val db = AppDatabase.open(context, "bands.db")
        val clock = FakeClock(LocalDate.ofEpochDay(20003))
        val repository = TrainingRepository(db, clock)
        val before = repository.overview.first()
        assertEquals(listOf(3L, 2L, 1L), before.history.map { it.id })
        assertEquals(listOf(1, 10, 5), before.history.map { it.minutes })
        assertEquals(listOf(Feel.TIRED, null, Feel.EASY), before.history.map { it.feel })
        assertEquals(listOf(3, 2, 1), before.history.map { it.exercises.single().sets })
        assertEquals(setOf(Equipment.DUMBBELL), before.history.map { it.equipment }.toSet())
        assertEquals("two workouts and a swim", 3, before.totals.totalCheckIns)
        assertEquals(0, before.totals.bandSessions)
        assertEquals(1, before.yearlySwims)
        assertEquals(listOf("lateral_raise" to 1.5), before.graduations.map { it.info.id to it.weightKg })
        assertEquals(listOf(AchievementLevelEntity("GRADUATIONS", 1)), db.trainingDao().observeLevels().first())
        val progress = repository.exercises.first().single { it.id == "lateral_raise" }.progress
        assertEquals(60 to 6, progress.currentDurationSec to progress.completedSetsCount)

        val plan = WorkoutPlan(listOf("band_squat", "band_pull_apart"))
        val steps = plan.steps(repository.exercises.first())
        repository.saveWorkout(plan, steps, steps.indices.toList(), 120_000, null)
        val after = repository.overview.first()
        db.close()
        assertEquals(Equipment.BAND, after.history.first().equipment)
        assertEquals(1, after.totals.bandSessions)
        assertEquals(4, after.totals.totalCheckIns)
    }
}
