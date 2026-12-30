package com.lianleme.app.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lianleme.app.FakeClock
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.Feel
import com.lianleme.app.domain.WorkoutPlan
import com.lianleme.app.domain.WorkoutPreset
import com.lianleme.app.inMemoryDatabase
import com.lianleme.app.temporarySettings
import com.lianleme.app.ui.MainViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.robolectric.shadows.ShadowLooper
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class BackupTest {
    private val clock = FakeClock(LocalDate.of(2026, 12, 30))
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private lateinit var repository: TrainingRepository
    private lateinit var backup: BackupStore
    private lateinit var journal: File

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        settings = temporarySettings(CoroutineScope(SupervisorJob()))
        repository = TrainingRepository(db, clock, settings.settings.map { it.dumbbellWeightKg })
        journal = File.createTempFile(
            "restore",
            ".json",
            ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir,
        )
        journal.delete()
        backup = BackupStore(db, settings, clock, journal)
    }

    @After
    fun tearDown() {
        db.close()
        journal.delete()
    }

    private suspend fun seed() {
        settings.save(
            Settings(
                weeklyDumbbellTarget = 4,
                weeklySwimTarget = 2,
                dumbbellWeightKg = 2.5,
                equipment = Equipment.BAND,
                soundOn = false,
                vibrationOn = true,
            ),
        )
        val plan = WorkoutPlan(
            listOf("lateral_raise", "goblet_squat", "dumbbell_curl", "wood_chopper"),
            preset = WorkoutPreset.FIVE,
        )
        val steps = plan.steps(repository.exercises.first())
        val id = repository.saveWorkout(plan, steps, steps.indices.toList(), 260_000)!!
        repository.rateSession(id, Feel.RIGHT)
        repository.addSwim()
        repository.collectUnlocks()
    }

    @Test
    fun `export and import round-trip every table and setting`() = runTest {
        seed()
        val json = backup.exportJson()
        val root = JSONObject(json)
        val parsed = BackupCodec.decode(json)
        assertEquals(BACKUP_FORMAT, root.getString("format"))
        assertEquals(BACKUP_SCHEMA_VERSION, root.getInt("schemaVersion"))
        assertTrue(parsed.exportedAt.isNotBlank())
        assertEquals(5, parsed.sessions.single().minutes)
        assertEquals(4, parsed.sessionExercises.size)
        assertTrue(parsed.progress.isNotEmpty())
        assertEquals(Equipment.BAND, parsed.settings.equipment)
        assertEquals(2.5, parsed.settings.dumbbellWeightKg)
        assertEquals(false, parsed.settings.soundOn)
        assertEquals(false, root.getJSONObject("settings").getBoolean("soundEnabled"))
        assertEquals(true, root.getJSONObject("settings").getBoolean("hapticsEnabled"))

        backup.restore(
            ParsedBackup(
                exportedAt = parsed.exportedAt,
                settings = Settings(),
                sessions = emptyList(),
                sessionExercises = emptyList(),
                progress = emptyList(),
                graduations = emptyList(),
                swims = emptyList(),
                levels = emptyList(),
            ),
        )
        assertTrue(repository.overview.first().history.isEmpty())
        assertEquals(0, repository.overview.first().week.swimCount)

        backup.restore(parsed)
        val overview = repository.overview.first()
        assertEquals(1, overview.history.size)
        assertEquals(5, overview.history.single().minutes)
        assertEquals(1, overview.week.swimCount)
        assertEquals(parsed.progress.size, backup.snapshot().progress.size)
        assertEquals(
            parsed.levels.map { it.track to it.level }.toSet(),
            backup.snapshot().levels.map { it.track to it.level }.toSet(),
        )
        val restored = settings.settings.first()
        assertEquals(4, restored.weeklyDumbbellTarget)
        assertEquals(2, restored.weeklySwimTarget)
        assertEquals(2.5, restored.dumbbellWeightKg)
        assertEquals(Equipment.BAND, restored.equipment)
        assertEquals(false, restored.soundOn)
        assertEquals(true, restored.vibrationOn)
    }

    @Test
    fun `corrupt unknown and incomplete backups are rejected without changing data`() = runTest {
        seed()
        val before = backup.snapshot()
        fun rejected(text: String, message: String) {
            try {
                backup.parse(text.toByteArray())
                fail("should reject")
            } catch (error: BackupException) {
                assertEquals(message, error.message)
            }
        }
        rejected("not json", "备份文件无法读取")
        rejected("""{"format":"other","schemaVersion":1}""", "不是练了么的备份文件")
        rejected(
            """{"format":"lianleme-backup","schemaVersion":9,"exportedAt":"2026-12-30T10:51:00+08:00"}""",
            "备份版本不受支持",
        )
        rejected(
            """{"format":"lianleme-backup","schemaVersion":1,"exportedAt":"2026-12-30T10:51:00+08:00"}""",
            "备份内容不完整或已损坏",
        )
        val unknownExercise = JSONObject(backup.exportJson()).also { root ->
            root.getJSONArray("workoutSessions").getJSONObject(0)
                .getJSONArray("exercises").getJSONObject(0)
                .put("exerciseId", "not_a_real_move")
        }.toString()
        rejected(unknownExercise, "备份内容不完整或已损坏")
        val after = backup.snapshot()
        assertEquals(before.sessions.map { it.id }, after.sessions.map { it.id })
        assertEquals(before.swims.size, after.swims.size)
        assertEquals(4, settings.settings.first().weeklyDumbbellTarget)
    }

    @Test
    fun `restore clears a null dumbbell weight and recover finishes a leftover journal`() = runTest {
        seed()
        val json = backup.exportJson()
        settings.save(Settings(dumbbellWeightKg = 3.0))
        val cleared = BackupCodec.decode(json).let { it.copy(settings = it.settings.copy(dumbbellWeightKg = null)) }
        backup.restore(cleared)
        assertNull(settings.settings.first().dumbbellWeightKg)

        journal.writeText(json)
        repository.addSwim()
        backup.recoverIfNeeded()
        assertEquals(1, repository.overview.first().week.swimCount)
        assertTrue(!journal.exists())
    }

    @Test
    fun `historical 10 minute sessions survive a backup round-trip`() = runTest {
        val plan = WorkoutPlan(listOf("lateral_raise", "goblet_squat"), rounds = 2)
        val steps = plan.steps(repository.exercises.first())
        repository.saveWorkout(plan, steps, steps.indices.toList(), 600_000)
        val parsed = BackupCodec.decode(backup.exportJson())
        assertEquals(10, parsed.sessions.single().minutes)
        backup.restore(
            ParsedBackup(
                exportedAt = parsed.exportedAt,
                settings = Settings(),
                sessions = emptyList(),
                sessionExercises = emptyList(),
                progress = emptyList(),
                graduations = emptyList(),
                swims = emptyList(),
                levels = emptyList(),
            ),
        )
        backup.restore(parsed)
        assertEquals(10, repository.overview.first().history.single().minutes)
    }

    @Test
    fun `restore is blocked while a workout is in progress`() {
        runBlocking { seed() }
        val parsed = BackupCodec.decode(runBlocking { backup.exportJson() })
        val viewModel = MainViewModel(
            repository,
            settings,
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            backup = backup,
        )
        val deadline = System.nanoTime() + 5_000_000_000
        while (viewModel.state.value == null && System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        assertNotNull(viewModel.state.value)
        viewModel.openPreset(WorkoutPreset.FIVE)
        assertTrue(viewModel.startPreview())
        try {
            runBlocking { viewModel.restoreBackup(parsed) }
            fail("should block restore")
        } catch (error: BackupException) {
            assertEquals("训练进行中，暂时不能恢复", error.message)
        }
        assertEquals(1, runBlocking { repository.overview.first() }.history.size)
    }
}
