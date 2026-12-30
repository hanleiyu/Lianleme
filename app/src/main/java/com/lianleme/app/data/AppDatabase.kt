package com.lianleme.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface TrainingDao {
    @Query("SELECT * FROM exercise_progress")
    fun observeProgress(): Flow<List<ProgressEntity>>

    @Query("SELECT * FROM exercise_progress WHERE exerciseId = :id")
    suspend fun progress(id: String): ProgressEntity?

    @Query("SELECT * FROM exercise_graduation")
    fun observeGraduations(): Flow<List<GraduationEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM exercise_graduation WHERE exerciseId = :id AND weightKg = :weightKg)")
    suspend fun isGraduated(id: String, weightKg: Double): Boolean

    @Upsert
    suspend fun saveGraduation(graduation: GraduationEntity)

    @Delete
    suspend fun deleteGraduation(graduation: GraduationEntity)

    @Upsert
    suspend fun saveProgress(progress: ProgressEntity)

    @Transaction
    @Query("SELECT * FROM workout_session ORDER BY id DESC")
    fun observeSessions(): Flow<List<SessionWithExercises>>

    @Transaction
    @Query("SELECT * FROM workout_session WHERE id = :id")
    suspend fun session(id: Long): SessionWithExercises?

    @Insert
    suspend fun insertSession(session: SessionEntity): Long

    @Update
    suspend fun updateSession(session: SessionEntity)

    @Upsert
    suspend fun saveSessionExercise(row: SessionExerciseEntity)

    @Query(
        "UPDATE session_exercise SET baseline_durationSec = NULL, baseline_easyCount = NULL, " +
            "baseline_graduated = NULL WHERE exerciseId = :exerciseId",
    )
    suspend fun clearBaselines(exerciseId: String)

    @Query("SELECT * FROM swim_check_in ORDER BY id")
    fun observeSwims(): Flow<List<SwimEntity>>

    @Query("SELECT * FROM swim_check_in ORDER BY id DESC LIMIT 1")
    suspend fun latestSwim(): SwimEntity?

    @Insert
    suspend fun insertSwim(swim: SwimEntity)

    @Query("DELETE FROM swim_check_in WHERE id = (SELECT MAX(id) FROM swim_check_in WHERE epochDay = :epochDay)")
    suspend fun deleteLatestSwimOn(epochDay: Long)

    @Query("SELECT * FROM achievement_level")
    fun observeLevels(): Flow<List<AchievementLevelEntity>>

    @Upsert
    suspend fun saveLevels(levels: List<AchievementLevelEntity>)

    @Query("SELECT * FROM workout_session ORDER BY id")
    suspend fun allSessions(): List<SessionEntity>

    @Query("SELECT * FROM session_exercise ORDER BY sessionId, position")
    suspend fun allSessionExercises(): List<SessionExerciseEntity>

    @Query("SELECT * FROM exercise_progress")
    suspend fun allProgress(): List<ProgressEntity>

    @Query("SELECT * FROM exercise_graduation")
    suspend fun allGraduations(): List<GraduationEntity>

    @Query("SELECT * FROM swim_check_in ORDER BY id")
    suspend fun allSwims(): List<SwimEntity>

    @Query("SELECT * FROM achievement_level")
    suspend fun allLevels(): List<AchievementLevelEntity>

    @Insert
    suspend fun insertSessions(sessions: List<SessionEntity>)

    @Insert
    suspend fun insertSessionExercises(rows: List<SessionExerciseEntity>)

    @Insert
    suspend fun insertProgress(rows: List<ProgressEntity>)

    @Insert
    suspend fun insertGraduations(rows: List<GraduationEntity>)

    @Insert
    suspend fun insertSwims(rows: List<SwimEntity>)

    @Insert
    suspend fun insertLevels(rows: List<AchievementLevelEntity>)

    @Query("DELETE FROM session_exercise")
    suspend fun clearSessionExercises()

    @Query("DELETE FROM workout_session")
    suspend fun clearSessions()

    @Query("DELETE FROM exercise_progress")
    suspend fun clearProgress()

    @Query("DELETE FROM exercise_graduation")
    suspend fun clearGraduations()

    @Query("DELETE FROM swim_check_in")
    suspend fun clearSwims()

    @Query("DELETE FROM achievement_level")
    suspend fun clearLevels()
}

@Database(
    entities = [
        ProgressEntity::class,
        GraduationEntity::class,
        SessionEntity::class,
        SessionExerciseEntity::class,
        SwimEntity::class,
        AchievementLevelEntity::class,
    ],
    version = 4,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun trainingDao(): TrainingDao

    companion object {
        fun open(context: Context, name: String = "lianleme.db"): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(RENAME_EXERCISES, KEEP_GRADUATIONS, RECORD_EQUIPMENT)
                .build()
    }
}

/** Version 2 adopts the exercise ids of the photo pack. The tables themselves are unchanged. */
private val RENAME_EXERCISES = object : Migration(1, 2) {
    private val renames = mapOf(
        "shrug" to "dumbbell_shrug",
        "biceps_curl" to "dumbbell_curl",
        "overhead_extension" to "triceps_extension",
        "triceps_kickback" to "tricep_kickback",
        "goblet_side_lunge" to "lateral_lunge",
        "wood_chop" to "wood_chopper",
        "thruster" to "dumbbell_thruster",
        "halo" to "dumbbell_halo",
    )

    override fun migrate(db: SupportSQLiteDatabase) {
        for ((old, new) in renames) {
            for (table in listOf("exercise_progress", "session_exercise")) {
                db.execSQL("UPDATE $table SET exerciseId = ? WHERE exerciseId = ?", arrayOf(new, old))
            }
        }
    }
}

/** Version 3 records graduations per weight, instead of one flag that a weight change had to clear. */
private val KEEP_GRADUATIONS = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        listOf(
            "CREATE TABLE exercise_graduation (exerciseId TEXT NOT NULL, weightKg REAL NOT NULL, " +
                "PRIMARY KEY(exerciseId, weightKg))",
            "INSERT INTO exercise_graduation SELECT exerciseId, weightKg FROM exercise_progress " +
                "WHERE isGraduatedAtCurrentWeight = 1",
            // Older Android versions ship an SQLite without DROP COLUMN, so the table is rebuilt.
            "CREATE TABLE exercise_progress_new (exerciseId TEXT NOT NULL, currentDurationSec INTEGER NOT NULL, " +
                "weightKg REAL NOT NULL, consecutiveEasyCount INTEGER NOT NULL, " +
                "completedSetsCount INTEGER NOT NULL, PRIMARY KEY(exerciseId))",
            "INSERT INTO exercise_progress_new SELECT exerciseId, currentDurationSec, weightKg, " +
                "consecutiveEasyCount, completedSetsCount FROM exercise_progress",
            "DROP TABLE exercise_progress",
            "ALTER TABLE exercise_progress_new RENAME TO exercise_progress",
        ).forEach(db::execSQL)
    }
}

/** Version 4 records the equipment of a session. Everything before it was done with dumbbells. */
private val RECORD_EQUIPMENT = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) =
        db.execSQL("ALTER TABLE workout_session ADD COLUMN equipment TEXT NOT NULL DEFAULT 'DUMBBELL'")
}
