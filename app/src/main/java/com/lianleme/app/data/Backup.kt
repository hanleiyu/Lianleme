package com.lianleme.app.data

import androidx.room.withTransaction
import com.lianleme.app.domain.AchievementTrack
import com.lianleme.app.domain.Equipment
import com.lianleme.app.domain.ExerciseCatalog
import com.lianleme.app.domain.Feel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

const val BACKUP_FORMAT = "lianleme-backup"
const val BACKUP_SCHEMA_VERSION = 1
const val BACKUP_MAX_BYTES = 20 * 1024 * 1024

class BackupException(message: String) : Exception(message)

data class BackupCounts(
    val strengthSessions: Int,
    val swimCheckIns: Int,
    val exerciseProgress: Int,
    val achievements: Int,
)

data class ParsedBackup(
    val exportedAt: String,
    val settings: Settings,
    val sessions: List<SessionEntity>,
    val sessionExercises: List<SessionExerciseEntity>,
    val progress: List<ProgressEntity>,
    val graduations: List<GraduationEntity>,
    val swims: List<SwimEntity>,
    val levels: List<AchievementLevelEntity>,
) {
    val counts: BackupCounts
        get() = BackupCounts(
            strengthSessions = sessions.count { it.countsTowardGoal },
            swimCheckIns = swims.size,
            exerciseProgress = progress.size,
            achievements = levels.size,
        )
}

object BackupCodec {
    fun encode(backup: ParsedBackup, zone: ZoneId = ZoneId.systemDefault()): String {
        val root = JSONObject()
            .put("format", BACKUP_FORMAT)
            .put("schemaVersion", BACKUP_SCHEMA_VERSION)
            .put("exportedAt", backup.exportedAt)
            .put("settings", settingsJson(backup.settings))
            .put("workoutSessions", sessionsJson(backup, zone))
            .put("exerciseProgress", progressJson(backup.progress))
            .put("exerciseGraduations", graduationsJson(backup.graduations))
            .put("swimCheckIns", swimsJson(backup.swims, zone))
            .put("achievementLevels", levelsJson(backup.levels))
        return root.toString(2)
    }

    fun decode(text: String): ParsedBackup {
        val root = try {
            JSONObject(text)
        } catch (_: Exception) {
            throw BackupException("备份文件无法读取")
        }
        if (root.optString("format") != BACKUP_FORMAT) throw BackupException("不是练了么的备份文件")
        if (root.optInt("schemaVersion", -1) != BACKUP_SCHEMA_VERSION) throw BackupException("备份版本不受支持")
        val exportedAt = root.optString("exportedAt")
        if (exportedAt.isBlank() || runCatching { OffsetDateTime.parse(exportedAt) }.isFailure) {
            throw BackupException("备份内容不完整或已损坏")
        }
        return try {
            val settings = readSettings(root.getJSONObject("settings"))
            val sessions = mutableListOf<SessionEntity>()
            val exercises = mutableListOf<SessionExerciseEntity>()
            val sessionIds = mutableSetOf<Long>()
            root.getJSONArray("workoutSessions").objects().forEach { row ->
                val id = row.getLong("id")
                if (id <= 0 || !sessionIds.add(id)) throw BackupException("备份内容不完整或已损坏")
                val date = LocalDate.parse(row.getString("date"))
                val finished = OffsetDateTime.parse(row.getString("finishedAt")).toInstant().toEpochMilli()
                val minutes = row.getInt("minutes")
                if (minutes < 1) throw BackupException("备份内容不完整或已损坏")
                sessions += SessionEntity(
                    id = id,
                    finishedAtMillis = finished,
                    epochDay = date.toEpochDay(),
                    minutes = minutes,
                    countsTowardGoal = row.getBoolean("countsTowardGoal"),
                    feel = row.optionalFeel("feel"),
                    equipment = Equipment.valueOf(row.getString("equipment")),
                )
                val positions = mutableSetOf<Int>()
                val exerciseIds = mutableSetOf<String>()
                row.getJSONArray("exercises").objects().forEach { exercise ->
                    val exerciseId = exercise.getString("exerciseId")
                    if (ExerciseCatalog.find(exerciseId) == null || !exerciseIds.add(exerciseId)) {
                        throw BackupException("备份内容不完整或已损坏")
                    }
                    val position = exercise.getInt("position")
                    if (position < 0 || !positions.add(position)) throw BackupException("备份内容不完整或已损坏")
                    val sets = exercise.getInt("sets")
                    val duration = exercise.getInt("durationSec")
                    val weight = exercise.getDouble("weightKg")
                    if (sets < 1 || duration < 1 || weight < 0) throw BackupException("备份内容不完整或已损坏")
                    exercises += SessionExerciseEntity(
                        sessionId = id,
                        exerciseId = exerciseId,
                        position = position,
                        sets = sets,
                        durationSec = duration,
                        weightKg = weight,
                        feel = exercise.optionalFeel("feel"),
                        leveledUpNow = exercise.optBoolean("leveledUpNow", false),
                        baseline = exercise.optJSONObject("baseline")?.let {
                            Baseline(it.getInt("durationSec"), it.getInt("easyCount"), it.getBoolean("graduated"))
                        },
                    )
                }
            }
            val progressIds = mutableSetOf<String>()
            val progress = root.getJSONArray("exerciseProgress").objects().map { row ->
                val id = row.getString("exerciseId")
                if (ExerciseCatalog.find(id) == null || !progressIds.add(id)) throw BackupException("备份内容不完整或已损坏")
                val duration = row.getInt("currentDurationSec")
                val weight = row.getDouble("weightKg")
                val easy = row.getInt("consecutiveEasyCount")
                val sets = row.getInt("completedSetsCount")
                if (duration < 1 || weight < 0 || easy < 0 || sets < 0) {
                    throw BackupException("备份内容不完整或已损坏")
                }
                ProgressEntity(id, duration, weight, easy, sets)
            }
            val graduationKeys = mutableSetOf<Pair<String, Double>>()
            val graduations = root.getJSONArray("exerciseGraduations").objects().map { row ->
                val id = row.getString("exerciseId")
                val weight = row.getDouble("weightKg")
                if (ExerciseCatalog.find(id) == null || !graduationKeys.add(id to weight)) {
                    throw BackupException("备份内容不完整或已损坏")
                }
                GraduationEntity(id, weight)
            }
            val swimIds = mutableSetOf<Long>()
            val swims = root.getJSONArray("swimCheckIns").objects().map { row ->
                val id = row.getLong("id")
                if (id <= 0 || !swimIds.add(id)) throw BackupException("备份内容不完整或已损坏")
                SwimEntity(
                    id = id,
                    atMillis = OffsetDateTime.parse(row.getString("at")).toInstant().toEpochMilli(),
                    epochDay = LocalDate.parse(row.getString("date")).toEpochDay(),
                )
            }
            val tracks = mutableSetOf<String>()
            val levels = root.getJSONArray("achievementLevels").objects().map { row ->
                val track = row.getString("track")
                val level = row.getInt("level")
                if (AchievementTrack.entries.none { it.name == track } || !tracks.add(track) || level !in 0..5) {
                    throw BackupException("备份内容不完整或已损坏")
                }
                AchievementLevelEntity(track, level)
            }
            ParsedBackup(exportedAt, settings, sessions, exercises, progress, graduations, swims, levels)
        } catch (error: BackupException) {
            throw error
        } catch (_: Exception) {
            throw BackupException("备份内容不完整或已损坏")
        }
    }

    private fun readSettings(row: JSONObject): Settings {
        val dumbbell = row.getInt("weeklyDumbbellTarget")
        val swim = row.getInt("weeklySwimTarget")
        if (dumbbell !in SettingsStore.TARGET_RANGE || swim !in SettingsStore.TARGET_RANGE) {
            throw BackupException("备份内容不完整或已损坏")
        }
        val weight = when {
            !row.has("dumbbellWeightKg") || row.isNull("dumbbellWeightKg") -> null
            else -> row.getDouble("dumbbellWeightKg").also {
                if (it !in SettingsStore.WEIGHT_RANGE_KG) throw BackupException("备份内容不完整或已损坏")
            }
        }
        val sound = when {
            row.has("soundOn") -> row.getBoolean("soundOn")
            row.has("soundEnabled") -> row.getBoolean("soundEnabled")
            else -> throw BackupException("备份内容不完整或已损坏")
        }
        val vibration = when {
            row.has("vibrationOn") -> row.getBoolean("vibrationOn")
            row.has("hapticsEnabled") -> row.getBoolean("hapticsEnabled")
            else -> throw BackupException("备份内容不完整或已损坏")
        }
        return Settings(
            weeklyDumbbellTarget = dumbbell,
            weeklySwimTarget = swim,
            dumbbellWeightKg = weight,
            equipment = Equipment.valueOf(row.getString("equipment")),
            soundOn = sound,
            vibrationOn = vibration,
        )
    }

    private fun settingsJson(settings: Settings) = JSONObject()
        .put("weeklyDumbbellTarget", settings.weeklyDumbbellTarget)
        .put("weeklySwimTarget", settings.weeklySwimTarget)
        .put("dumbbellWeightKg", settings.dumbbellWeightKg ?: JSONObject.NULL)
        .put("equipment", settings.equipment.name)
        .put("soundOn", settings.soundOn)
        .put("vibrationOn", settings.vibrationOn)
        .put("soundEnabled", settings.soundOn)
        .put("hapticsEnabled", settings.vibrationOn)

    private fun sessionsJson(backup: ParsedBackup, zone: ZoneId): JSONArray {
        val bySession = backup.sessionExercises.groupBy { it.sessionId }
        return JSONArray().also { array ->
            backup.sessions.sortedBy { it.id }.forEach { session ->
                array.put(
                    JSONObject()
                        .put("id", session.id)
                        .put("finishedAt", iso(session.finishedAtMillis, zone))
                        .put("date", LocalDate.ofEpochDay(session.epochDay).toString())
                        .put("minutes", session.minutes)
                        .put("countsTowardGoal", session.countsTowardGoal)
                        .put("feel", session.feel?.name ?: JSONObject.NULL)
                        .put("equipment", session.equipment.name)
                        .put(
                            "exercises",
                            JSONArray().also { exercises ->
                                bySession[session.id].orEmpty().sortedBy { it.position }.forEach { row ->
                                    exercises.put(
                                        JSONObject()
                                            .put("exerciseId", row.exerciseId)
                                            .put("position", row.position)
                                            .put("sets", row.sets)
                                            .put("durationSec", row.durationSec)
                                            .put("weightKg", row.weightKg)
                                            .put("feel", row.feel?.name ?: JSONObject.NULL)
                                            .put("leveledUpNow", row.leveledUpNow)
                                            .put(
                                                "baseline",
                                                row.baseline?.let {
                                                    JSONObject()
                                                        .put("durationSec", it.durationSec)
                                                        .put("easyCount", it.easyCount)
                                                        .put("graduated", it.graduated)
                                                } ?: JSONObject.NULL,
                                            ),
                                    )
                                }
                            },
                        ),
                )
            }
        }
    }

    private fun progressJson(rows: List<ProgressEntity>) = JSONArray().also { array ->
        rows.sortedBy { it.exerciseId }.forEach {
            array.put(
                JSONObject()
                    .put("exerciseId", it.exerciseId)
                    .put("currentDurationSec", it.currentDurationSec)
                    .put("weightKg", it.weightKg)
                    .put("consecutiveEasyCount", it.consecutiveEasyCount)
                    .put("completedSetsCount", it.completedSetsCount),
            )
        }
    }

    private fun graduationsJson(rows: List<GraduationEntity>) = JSONArray().also { array ->
        rows.sortedWith(compareBy({ it.exerciseId }, { it.weightKg })).forEach {
            array.put(JSONObject().put("exerciseId", it.exerciseId).put("weightKg", it.weightKg))
        }
    }

    private fun swimsJson(rows: List<SwimEntity>, zone: ZoneId) = JSONArray().also { array ->
        rows.sortedBy { it.id }.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("at", iso(it.atMillis, zone))
                    .put("date", LocalDate.ofEpochDay(it.epochDay).toString()),
            )
        }
    }

    private fun levelsJson(rows: List<AchievementLevelEntity>) = JSONArray().also { array ->
        rows.sortedBy { it.track }.forEach {
            array.put(JSONObject().put("track", it.track).put("level", it.level))
        }
    }

    private fun iso(millis: Long, zone: ZoneId): String =
        OffsetDateTime.ofInstant(Instant.ofEpochMilli(millis), zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }

    private fun JSONObject.optionalFeel(key: String): Feel? =
        if (!has(key) || isNull(key)) null else Feel.valueOf(getString(key))
}

class BackupStore(
    private val db: AppDatabase,
    private val settingsStore: SettingsStore,
    private val clock: Clock,
    private val journal: File,
    private val onChanged: suspend () -> Unit = {},
    private val writeLock: Mutex = Mutex(),
) {
    private val dao = db.trainingDao()
    private val mutex = Mutex()

    suspend fun snapshot(): ParsedBackup = db.withTransaction {
        ParsedBackup(
            exportedAt = OffsetDateTime.now(clock).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            settings = settingsStore.settings.first(),
            sessions = dao.allSessions(),
            sessionExercises = dao.allSessionExercises(),
            progress = dao.allProgress(),
            graduations = dao.allGraduations(),
            swims = dao.allSwims(),
            levels = dao.allLevels(),
        )
    }

    suspend fun exportJson(): String = mutex.withLock {
        writeLock.withLock { BackupCodec.encode(snapshot(), clock.zone) }
    }

    fun parse(bytes: ByteArray): ParsedBackup {
        if (bytes.size > BACKUP_MAX_BYTES) throw BackupException("备份文件过大")
        return BackupCodec.decode(bytes.toString(Charsets.UTF_8))
    }

    suspend fun currentCounts(): BackupCounts {
        val overview = snapshot()
        return overview.counts
    }

    suspend fun restore(backup: ParsedBackup) = mutex.withLock {
        writeLock.withLock {
            journal.writeText(BackupCodec.encode(backup, clock.zone))
            apply(backup)
            journal.delete()
            onChanged()
        }
    }

    suspend fun recoverIfNeeded() = mutex.withLock {
        if (!journal.exists()) return@withLock
        val backup = try {
            BackupCodec.decode(journal.readText())
        } catch (_: Exception) {
            return@withLock
        }
        writeLock.withLock {
            apply(backup)
            journal.delete()
            onChanged()
        }
    }

    private suspend fun apply(backup: ParsedBackup) {
        db.withTransaction {
            dao.clearSessionExercises()
            dao.clearSessions()
            dao.clearProgress()
            dao.clearGraduations()
            dao.clearSwims()
            dao.clearLevels()
            if (backup.sessions.isNotEmpty()) dao.insertSessions(backup.sessions)
            if (backup.sessionExercises.isNotEmpty()) dao.insertSessionExercises(backup.sessionExercises)
            if (backup.progress.isNotEmpty()) dao.insertProgress(backup.progress)
            if (backup.graduations.isNotEmpty()) dao.insertGraduations(backup.graduations)
            if (backup.swims.isNotEmpty()) dao.insertSwims(backup.swims)
            if (backup.levels.isNotEmpty()) dao.insertLevels(backup.levels)
        }
        settingsStore.restore(backup.settings)
    }
}
