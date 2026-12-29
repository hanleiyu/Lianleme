package com.lianleme.app

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lianleme.app.data.AppDatabase
import com.lianleme.app.data.SettingsStore
import com.lianleme.app.data.TrainingRepository
import com.lianleme.app.domain.Feel
import com.lianleme.app.domain.WorkoutPlan
import com.lianleme.app.domain.WorkoutPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class FakeClock(var date: LocalDate) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = date.atTime(20, 37).toInstant(ZoneOffset.UTC)
}

fun inMemoryDatabase(): AppDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()

fun temporarySettings(scope: CoroutineScope): SettingsStore {
    val file = File.createTempFile("settings", ".preferences_pb", ApplicationProvider.getApplicationContext<Context>().cacheDir)
    file.delete()
    return SettingsStore(PreferenceDataStoreFactory.create(scope = scope) { file })
}

/** A few weeks of plausible history ending on [end], with levels already collected. */
suspend fun TrainingRepository.seedHistory(clock: FakeClock, end: LocalDate) {
    suspend fun workout(daysAgo: Long, feel: Feel?, minutes: WorkoutPreset, vararg ids: String) {
        clock.date = end.minusDays(daysAgo)
        val plan = WorkoutPlan(ids.toList(), minutes.rounds, minutes)
        val steps = plan.steps(exercises.first())
        val id = saveWorkout(plan, steps, steps.indices.toList(), 1)!!
        feel?.let { rateSession(id, it) }
    }

    suspend fun swim(daysAgo: Long) {
        clock.date = end.minusDays(daysAgo)
        addSwim()
    }

    listOf<Long>(80, 73, 66, 59, 52, 45, 38, 31, 24, 17, 10).forEach { swim(it) }
    setDuration("shoulder_press", 60)
    repeat(3) {
        workout(20L - it, Feel.EASY, WorkoutPreset.TEN, "shoulder_press", "goblet_squat", "reverse_fly", "wood_chopper")
    }
    setDuration("shoulder_press", 45)
    workout(9, Feel.TIRED, WorkoutPreset.TEN, "reverse_lunge", "dumbbell_curl", "calf_raise", "front_raise", "dumbbell_halo")
    workout(4, Feel.EASY, WorkoutPreset.FIVE, "lateral_raise", "sumo_squat", "hammer_curl", "standing_twist")
    swim(2)
    workout(1, Feel.EASY, WorkoutPreset.TEN, "lateral_raise", "romanian_deadlift", "dumbbell_curl", "side_bend")
    clock.date = end
    refreshToday()
    collectUnlocks()
}
