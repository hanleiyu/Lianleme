package com.lianleme.app.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lianleme.app.FakeClock
import com.lianleme.app.domain.AchievementTrack
import com.lianleme.app.domain.Category
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.ExerciseCatalog
import com.lianleme.app.domain.Feel
import com.lianleme.app.domain.WorkoutPlan
import com.lianleme.app.domain.WorkoutPreset
import com.lianleme.app.inMemoryDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class TrainingRepositoryTest {
    private val clock = FakeClock(LocalDate.of(2026, 12, 28))
    private val weight = MutableStateFlow<Double?>(null)
    private var changes = 0
    private lateinit var db: AppDatabase
    private lateinit var repository: TrainingRepository

    private val plan = WorkoutPlan(
        listOf("lateral_raise", "goblet_squat", "dumbbell_curl", "wood_chopper"),
        preset = WorkoutPreset.FIVE,
    )

    private val bandPlan = WorkoutPlan(
        listOf("band_bent_over_row", "band_squat", "band_bicep_curl", "band_side_bend"),
        preset = WorkoutPreset.FIVE,
    )

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        repository = TrainingRepository(db, clock, weight) { changes++ }
    }

    @After
    fun tearDown() = db.close()

    private suspend fun complete(
        plan: WorkoutPlan = this.plan,
        completed: List<Int>? = null,
        extend: Long? = null,
        activeMillis: Long = 260_000,
    ): Long? {
        val steps = plan.steps(repository.exercises.first())
        return repository.saveWorkout(plan, steps, completed ?: steps.indices.toList(), activeMillis, extend)
    }

    private suspend fun progress(id: String) = repository.exercises.first().single { it.id == id }.progress
    private suspend fun graduate(id: String) {
        repository.setDuration(id, 60)
        val session = complete(WorkoutPlan(listOf(id), isSingleSet = true))!!
        repository.rateSession(session, Feel.EASY)
        repository.levelUpNow(session)
    }

    private suspend fun graduations() = overview().graduations.map { it.info.id to it.weightKg }
    private suspend fun overview() = repository.overview.first()

    @Test
    fun `fresh install exposes the whole catalog with defaults`() = runTest {
        assertEquals(ExerciseCatalog.all.size, repository.exercises.first().size)
        val overview = overview()
        assertEquals(0, overview.week.dumbbellCount)
        assertNull(overview.comebackMessage)
        assertTrue(overview.history.isEmpty())
    }

    @Test
    fun `saving a workout updates sets, weekly count, history and notifies observers`() = runTest {
        complete()
        assertEquals(1, progress("lateral_raise").completedSetsCount)
        val overview = overview()
        assertEquals(1, overview.week.dumbbellCount)
        assertEquals(5, overview.history.single().minutes)
        assertEquals(plan.exerciseIds, overview.history.single().exercises.map { it.info.id })
        assertEquals(1, changes)
    }

    @Test
    fun `two rounds are stored as two sets of each exercise`() = runTest {
        complete(plan.copy(rounds = 2, preset = null), activeMillis = 600_000)
        assertEquals(2, progress("goblet_squat").completedSetsCount)
        assertEquals(listOf(2, 2, 2, 2), overview().history.single().exercises.map { it.sets })
        assertEquals(10, overview().history.single().minutes)
    }

    @Test
    fun `skipped exercises are not recorded and the real length is used`() = runTest {
        complete(completed = listOf(0, 1), activeMillis = 125_000)
        val session = overview().history.single()
        assertEquals(listOf("lateral_raise", "goblet_squat"), session.exercises.map { it.info.id })
        assertEquals(2, session.minutes)
        assertEquals(0, progress("wood_chopper").completedSetsCount)
    }

    @Test
    fun `nothing is saved when every exercise was skipped`() = runTest {
        assertNull(complete(completed = emptyList()))
        assertTrue(overview().history.isEmpty())
    }

    @Test
    fun `a single set counts toward sets but not the weekly goal`() = runTest {
        complete(WorkoutPlan(listOf("lateral_raise"), isSingleSet = true), activeMillis = 45_000)
        assertEquals(1, progress("lateral_raise").completedSetsCount)
        assertEquals(0, overview().week.dumbbellCount)
        assertEquals(1, overview().history.size)
        assertEquals(0, overview().totals.totalCheckIns)
    }

    @Test
    fun `an extra round extends the same session instead of adding a check-in`() = runTest {
        val id = complete()!!
        val extra = WorkoutPlan(listOf("lateral_raise", "dumbbell_shrug"), preset = WorkoutPreset.FIVE)
        assertEquals(id, complete(extra, extend = id))
        val session = overview().history.single()
        assertEquals(10, session.minutes)
        assertEquals(1, overview().week.dumbbellCount)
        assertEquals(2, session.exercises.single { it.info.id == "lateral_raise" }.sets)
        assertEquals(5, session.exercises.size)
    }

    @Test
    fun `yearly strength counts this year's check-ins only`() = runTest {
        clock.date = LocalDate.of(2025, 12, 31)
        complete()
        clock.date = LocalDate.of(2026, 1, 1)
        val id = complete()!!
        complete(extend = id)
        complete(WorkoutPlan(listOf("lateral_raise"), isSingleSet = true))
        complete(completed = emptyList())
        repository.addSwim()
        assertEquals(1, overview().yearlyWorkouts)
        clock.date = LocalDate.of(2026, 12, 31)
        complete()
        complete()
        assertEquals(3, overview().yearlyWorkouts)
        assertEquals(1, overview().yearlySwims)
        clock.date = LocalDate.of(2027, 1, 1)
        repository.refreshToday()
        assertEquals(0, overview().yearlyWorkouts)
        assertEquals(5, overview().totals.totalCheckIns)
    }

    @Test
    fun `an extra round after rating applies the same feel to the new exercises only once`() = runTest {
        val id = complete()!!
        repository.rateSession(id, Feel.EASY)
        complete(WorkoutPlan(listOf("lateral_raise", "dumbbell_shrug"), preset = WorkoutPreset.FIVE), extend = id)
        assertEquals(1, progress("lateral_raise").consecutiveEasyCount)
        assertEquals(1, progress("dumbbell_shrug").consecutiveEasyCount)
    }

    @Test
    fun `changing the rating replaces the previous one`() = runTest {
        val id = complete()!!
        repository.rateSession(id, Feel.EASY)
        repository.rateSession(id, Feel.EASY)
        assertEquals(1, progress("lateral_raise").consecutiveEasyCount)
        repository.rateSession(id, Feel.TIRED)
        assertEquals(30, progress("lateral_raise").currentDurationSec)
        repository.rateSession(id, Feel.RIGHT)
        assertEquals(40, progress("lateral_raise").currentDurationSec)
        assertEquals(Feel.RIGHT, overview().history.single().feel)
    }

    @Test
    fun `three easy sessions bump the duration`() = runTest {
        repeat(3) { repository.rateSession(complete()!!, Feel.EASY) }
        assertEquals(45, progress("lateral_raise").currentDurationSec)
        assertEquals(40, progress("dumbbell_shrug").currentDurationSec)
    }

    @Test
    fun `level up now touches only exercises rated easy`() = runTest {
        val id = complete()!!
        repository.rateSession(id, Feel.EASY)
        repository.rateExercise(id, "goblet_squat", Feel.TIRED)
        repository.levelUpNow(id)
        repository.levelUpNow(id)
        assertEquals(45, progress("lateral_raise").currentDurationSec)
        assertEquals(30, progress("goblet_squat").currentDurationSec)
    }

    @Test
    fun `graduation is reported once with the exercise`() = runTest {
        repository.setDuration("lateral_raise", 60)
        val id = complete()!!
        repository.rateSession(id, Feel.EASY)
        assertEquals(listOf(ExerciseCatalog["lateral_raise"]), repository.levelUpNow(id))
        assertTrue(repository.levelUpNow(id).isEmpty())
        assertTrue(progress("lateral_raise").isGraduatedAtCurrentWeight)
    }

    @Test
    fun `a manual duration change survives a later re-rating`() = runTest {
        val id = complete()!!
        repository.rateSession(id, Feel.EASY)
        repository.setDuration("lateral_raise", 60)
        repository.rateSession(id, Feel.RIGHT)
        assertEquals(60, progress("lateral_raise").currentDurationSec)
    }

    @Test
    fun `one weight applies to every dumbbell exercise and to new sessions`() = runTest {
        repository.setDuration("lateral_raise", 50)
        weight.value = 3.0
        val dumbbells = repository.exercises.first().filter { it.info.equipment == Equipment.DUMBBELL }
        assertTrue(dumbbells.all { it.progress.weightKg == 3.0 })
        assertEquals(3.0, overview().weightKg, 0.0)
        assertEquals("durations carry over", 50, progress("lateral_raise").currentDurationSec)
        val id = complete()!!
        assertTrue(db.trainingDao().session(id)!!.exercises.all { it.weightKg == 3.0 })
    }

    @Test
    fun `graduations survive a weight change and come back with the weight`() = runTest {
        graduate("lateral_raise")
        weight.value = 2.0
        assertFalse(progress("lateral_raise").isGraduatedAtCurrentWeight)
        assertEquals(listOf("lateral_raise" to 1.5), graduations())
        assertEquals(1, overview().totals.graduatedCount)

        graduate("lateral_raise")
        assertEquals(listOf("lateral_raise" to 2.0, "lateral_raise" to 1.5), graduations())
        assertEquals("one exercise, however many weights", 1, overview().totals.graduatedCount)

        weight.value = 1.5
        assertTrue(progress("lateral_raise").isGraduatedAtCurrentWeight)
    }

    @Test
    fun `correcting a rating takes back only the graduation it earned`() = runTest {
        graduate("lateral_raise")
        weight.value = 2.0
        val id = complete()!!
        repository.rateSession(id, Feel.EASY)
        repository.levelUpNow(id)
        assertEquals(2, graduations().size)
        repository.rateSession(id, Feel.RIGHT)
        assertEquals(listOf("lateral_raise" to 1.5), graduations())
    }

    @Test
    fun `an easy run belongs to its weight and is kept until the exercise is trained at another`() = runTest {
        repeat(2) { repository.rateSession(complete()!!, Feel.EASY) }
        weight.value = 2.0
        assertEquals(0, progress("lateral_raise").consecutiveEasyCount)
        weight.value = 1.5
        assertEquals(2, progress("lateral_raise").consecutiveEasyCount)

        weight.value = 2.0
        repository.rateSession(complete()!!, Feel.EASY)
        assertEquals(1, progress("lateral_raise").consecutiveEasyCount)
        assertEquals(40, progress("lateral_raise").currentDurationSec)
        weight.value = 1.5
        assertEquals(0, progress("lateral_raise").consecutiveEasyCount)
    }

    @Test
    fun `until a weight is chosen the one most exercises had is used`() = runTest {
        ExerciseCatalog.all.take(14).forEach {
            db.trainingDao().saveProgress(ProgressEntity(it.id, 40, 2.5, 0, 0))
        }
        assertEquals(2.5, overview().weightKg, 0.0)
        val id = complete()!!
        assertEquals(2.5, db.trainingDao().session(id)!!.exercises.first().weightKg, 0.0)
        weight.value = 1.0
        assertEquals(1.0, overview().weightKg, 0.0)
    }

    @Test
    fun `the weight track follows the setting once training has started and never drops`() = runTest {
        weight.value = 5.0
        assertEquals(0.0, overview().totals.heaviestWeightKg, 0.0)
        complete()
        assertEquals(5.0, overview().totals.heaviestWeightKg, 0.0)
        weight.value = 8.0
        assertEquals(8.0, overview().totals.heaviestWeightKg, 0.0)
        weight.value = 1.5
        assertEquals(5.0, overview().totals.heaviestWeightKg, 0.0)
    }

    @Test
    fun `a band workout counts everywhere a dumbbell one does and is stored as such`() = runTest {
        complete()
        complete(bandPlan)
        val overview = overview()
        assertEquals(listOf(Equipment.BAND, Equipment.DUMBBELL), overview.history.map { it.equipment })
        assertEquals(2, overview.week.dumbbellCount)
        assertEquals(2, overview.yearlyWorkouts)
        assertEquals(2, overview.totals.totalCheckIns)
        assertEquals(1, overview.totals.bandSessions)
        assertEquals("row and lateral raise", 2, overview.totals.setsByCategory[Category.SHOULDER_BACK])
    }

    @Test
    fun `an extra round stays one band workout and a single set is none`() = runTest {
        val id = complete(bandPlan)!!
        complete(bandPlan, extend = id)
        complete(WorkoutPlan(listOf("band_squat"), isSingleSet = true))
        assertEquals(1, overview().totals.bandSessions)
        assertTrue(overview().history.all { it.equipment == Equipment.BAND })
    }

    @Test
    fun `bands never touch the dumbbell weight`() = runTest {
        weight.value = 5.0
        complete(bandPlan)
        assertEquals("no dumbbell has been lifted yet", 0.0, overview().totals.heaviestWeightKg, 0.0)
        assertEquals(5.0, overview().weightKg, 0.0)

        weight.value = null
        db.trainingDao().saveProgress(ProgressEntity("lateral_raise", 40, 2.5, 0, 1))
        val inferred = overview().weightKg
        ExerciseCatalog.of(Equipment.BAND).forEach { repository.setDuration(it.id, 45) }
        assertEquals(inferred, overview().weightKg, 0.0)
    }

    @Test
    fun `a band graduation holds whatever the dumbbells weigh`() = runTest {
        graduate("band_pull_apart")
        assertTrue(progress("band_pull_apart").isGraduatedAtCurrentWeight)
        weight.value = 3.0
        assertTrue(progress("band_pull_apart").isGraduatedAtCurrentWeight)
        graduate("lateral_raise")
        assertEquals(2, overview().totals.graduatedCount)
        assertEquals(
            listOf("侧平举 · 3kg", "弹力带扩胸拉背 · 弹力带"),
            overview().graduations.map { "${it.info.shortName} · ${it.info.loadLabel(it.weightKg)}" },
        )
    }

    @Test
    fun `swim check-in can be undone only on the same day`() = runTest {
        repository.addSwim()
        assertEquals(1, overview().week.swimCount)
        assertTrue(overview().canUndoSwim)
        repository.undoTodaySwim()
        assertEquals(0, overview().week.swimCount)

        repository.addSwim()
        clock.date = clock.date.plusDays(1)
        repository.refreshToday()
        repository.undoTodaySwim()
        assertEquals(1, overview().week.swimCount)
        assertEquals(1, overview().yearlySwims)
    }

    @Test
    fun `a quick double tap on the widget records one swim`() = runTest {
        repository.addSwimFromWidget()
        repository.addSwimFromWidget()
        assertEquals(1, overview().week.swimCount)
        clock.date = clock.date.plusDays(1)
        repository.addSwimFromWidget()
        assertEquals(2, overview().yearlySwims)
    }

    @Test
    fun `week rolls over and the comeback banner follows the last activity`() = runTest {
        complete()
        clock.date = clock.date.plusDays(7)
        repository.refreshToday()
        val overview = overview()
        assertEquals(0, overview.week.dumbbellCount)
        assertEquals("隔几天再练也算数，动起来就赢了", overview.comebackMessage)
        assertEquals(1, overview.totals.totalCheckIns)
    }

    @Test
    fun `levels earned under lower targets stay and the next one uses the new target`() = runTest {
        // One graduation and one longer duration used to be enough for level 1, and 26 for level 5.
        db.trainingDao().saveLevels(
            listOf(AchievementLevelEntity("GRADUATIONS", 1), AchievementLevelEntity("ENDURANCE", 5)),
        )
        graduate("lateral_raise")
        val unlocked = repository.collectUnlocks().map { it.track }
        assertFalse(AchievementTrack.GRADUATIONS in unlocked || AchievementTrack.ENDURANCE in unlocked)

        val tracks = overview().tracks.associateBy { it.track }
        val graduations = tracks.getValue(AchievementTrack.GRADUATIONS)
        assertEquals(1, graduations.level)
        assertEquals(10.0, graduations.nextThreshold!!, 0.0)
        assertEquals(5, tracks.getValue(AchievementTrack.ENDURANCE).level)
    }

    @Test
    fun `achievements are collected once and persist`() = runTest {
        repository.addSwim()
        complete()
        val unlocked = repository.collectUnlocks().map { it.track to it.level }
        assertEquals(setOf(AchievementTrack.SWIMS to 1, AchievementTrack.WEIGHT to 1), unlocked.toSet())
        assertTrue(repository.collectUnlocks().isEmpty())
    }
}
