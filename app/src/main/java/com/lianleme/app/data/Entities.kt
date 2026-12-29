package com.lianleme.app.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.ExerciseProgress
import com.lianleme.app.domain.Feel

/** [weightKg] is what the easy run was earned with. The weight in use is a setting, not stored here. */
@Entity(tableName = "exercise_progress")
data class ProgressEntity(
    @PrimaryKey val exerciseId: String,
    val currentDurationSec: Int,
    val weightKg: Double,
    val consecutiveEasyCount: Int,
    val completedSetsCount: Int,
) {
    /**
     * Progress as seen with [weightKg] in hand. An easy run at another weight does not count, but it
     * stays stored until the exercise is trained again, so changing the setting back restores it.
     */
    fun toDomain(weightKg: Double, isGraduated: Boolean) = ExerciseProgress(
        exerciseId,
        currentDurationSec,
        weightKg,
        if (weightKg == this.weightKg) consecutiveEasyCount else 0,
        isGraduated,
        completedSetsCount,
    )
}

fun ExerciseProgress.toEntity() = ProgressEntity(
    exerciseId,
    currentDurationSec,
    weightKg,
    consecutiveEasyCount,
    completedSetsCount,
)

@Entity(tableName = "exercise_graduation", primaryKeys = ["exerciseId", "weightKg"])
data class GraduationEntity(val exerciseId: String, val weightKg: Double)

/** [epochDay] is the local date at check-in time, so travelling does not move past workouts. */
@Entity(tableName = "workout_session")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val finishedAtMillis: Long,
    val epochDay: Long,
    val minutes: Int,
    val countsTowardGoal: Boolean,
    val feel: Feel? = null,
    @ColumnInfo(defaultValue = "DUMBBELL") val equipment: Equipment = Equipment.DUMBBELL,
)

/** Progress as it was before the first rating, kept so that a rating can be changed. */
data class Baseline(val durationSec: Int, val easyCount: Int, val graduated: Boolean)

@Entity(
    tableName = "session_exercise",
    primaryKeys = ["sessionId", "exerciseId"],
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SessionExerciseEntity(
    val sessionId: Long,
    val exerciseId: String,
    val position: Int,
    val sets: Int,
    val durationSec: Int,
    val weightKg: Double,
    val feel: Feel? = null,
    val leveledUpNow: Boolean = false,
    @Embedded(prefix = "baseline_") val baseline: Baseline? = null,
)

data class SessionWithExercises(
    @Embedded val session: SessionEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val exercises: List<SessionExerciseEntity>,
)

@Entity(tableName = "swim_check_in")
data class SwimEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val atMillis: Long,
    val epochDay: Long,
)

@Entity(tableName = "achievement_level")
data class AchievementLevelEntity(@PrimaryKey val track: String, val level: Int)
