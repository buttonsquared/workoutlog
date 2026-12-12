package com.buttonsquared.workoutlog.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.buttonsquared.workoutlog.core.ExerciseOutcome
import com.buttonsquared.workoutlog.core.ExerciseProgressionState
import com.buttonsquared.workoutlog.core.ProgressionMode
import com.buttonsquared.workoutlog.core.TemplateSummary
import com.buttonsquared.workoutlog.core.WarmupStep
import com.buttonsquared.workoutlog.core.Weekday
import com.buttonsquared.workoutlog.core.WeightUnit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

@Entity(tableName = "workout_programs")
data class WorkoutProgramEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAtEpochMillis: Long,
    val scheduledWeekdayRawValuesJson: String,
    val nextTemplateIndex: Int,
    val defaultWeightUnitRaw: String,
    val defaultRoundingIncrement: Double,
    val deloadPercentage: Double,
    val barWeight: Double = 45.0,
) {
    val createdAt: Instant get() = Instant.ofEpochMilli(createdAtEpochMillis)

    val scheduledWeekdays: Set<Weekday>
        get() = runCatching {
            Json.decodeFromString<List<Int>>(scheduledWeekdayRawValuesJson)
                .mapNotNull(Weekday::fromRawValue)
                .toSet()
        }.getOrDefault(emptySet())

    val defaultWeightUnit: WeightUnit
        get() = WeightUnit.fromRawValue(defaultWeightUnitRaw) ?: WeightUnit.LBS

    val formattedScheduleSummary: String
        get() {
            val sorted = Weekday.entries.filter { it in scheduledWeekdays }
            if (sorted.isEmpty()) return "No days scheduled"
            val names = sorted.joinToString(", ") { it.shortName }
            val countLabel = if (sorted.size == 1) "1 day/week" else "${sorted.size} days/week"
            return "$countLabel · $names"
        }

    companion object {
        fun encodeWeekdays(weekdays: Set<Weekday>): String =
            Json.encodeToString(weekdays.map { it.rawValue }.sorted())
    }
}

@Entity(
    tableName = "workout_templates",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutProgramEntity::class,
            parentColumns = ["id"],
            childColumns = ["programId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("programId")],
)
data class WorkoutTemplateEntity(
    @PrimaryKey val id: String,
    val programId: String,
    val name: String,
    val sortOrder: Int,
) {
    val summary: TemplateSummary get() = TemplateSummary(id = id, name = name, sortOrder = sortOrder)
}

@Entity(
    tableName = "exercises",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutProgramEntity::class,
            parentColumns = ["id"],
            childColumns = ["programId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("programId")],
)
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val programId: String,
    val name: String,
    val sortOrder: Int,
    val setsRepsLabel: String,
    val startingWeight: Double,
    val lastPerformedWeight: Double? = null,
    val lastOutcomeRaw: String? = null,
    val lastSessionDateEpochMillis: Long? = null,
    val lastProgressionAnchorDateEpochMillis: Long? = null,
    val progressionModeRaw: String = ProgressionMode.EVERY_WORKOUT.rawValue,
    val incrementAmount: Double = 5.0,
    val intervalWeeks: Int = 1,
    val weightUnitOverrideRaw: String? = null,
    val roundingIncrementOverride: Double? = null,
    val warmupStepsJson: String? = null,
    val warmupRestSeconds: Int = 180,
    val restSeconds: Int = 180,
) {
    val progressionMode: ProgressionMode
        get() = ProgressionMode.fromRawValue(progressionModeRaw) ?: ProgressionMode.EVERY_WORKOUT

    val lastOutcome: ExerciseOutcome?
        get() = ExerciseOutcome.fromRawValue(lastOutcomeRaw)

    val lastSessionDate: Instant?
        get() = lastSessionDateEpochMillis?.let(Instant::ofEpochMilli)

    val lastProgressionAnchorDate: Instant?
        get() = lastProgressionAnchorDateEpochMillis?.let(Instant::ofEpochMilli)

    val weightUnitOverride: WeightUnit?
        get() = WeightUnit.fromRawValue(weightUnitOverrideRaw)

    val warmupSteps: List<WarmupStep>
        get() = warmupStepsJson?.let { raw ->
            runCatching { Json.decodeFromString<List<WarmupStep>>(raw) }.getOrDefault(emptyList())
        } ?: emptyList()

    fun effectiveUnit(program: WorkoutProgramEntity): WeightUnit =
        weightUnitOverride ?: program.defaultWeightUnit

    fun effectiveRoundingIncrement(program: WorkoutProgramEntity): Double =
        roundingIncrementOverride ?: program.defaultRoundingIncrement

    fun progressionState(program: WorkoutProgramEntity): ExerciseProgressionState =
        ExerciseProgressionState(
            startingWeight = startingWeight,
            lastPerformedWeight = lastPerformedWeight,
            lastOutcome = lastOutcome,
            lastSessionDate = lastSessionDate,
            lastProgressionAnchorDate = lastProgressionAnchorDate,
            progressionMode = progressionMode,
            incrementAmount = incrementAmount,
            intervalWeeks = intervalWeeks,
            roundingIncrement = effectiveRoundingIncrement(program),
            deloadPercentage = program.deloadPercentage,
        )

    companion object {
        fun encodeWarmupSteps(steps: List<WarmupStep>): String? =
            if (steps.isEmpty()) null else Json.encodeToString(steps)
    }
}

@Entity(
    tableName = "template_exercises",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["templateId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("templateId"), Index("exerciseId")],
)
data class TemplateExerciseEntity(
    @PrimaryKey val id: String,
    val templateId: String,
    val exerciseId: String,
    val sortOrder: Int,
)

@Entity(tableName = "workout_sessions")
data class WorkoutSessionEntity(
    @PrimaryKey val id: String,
    val templateId: String?,
    val templateName: String,
    val completedAtEpochMillis: Long,
    val durationSeconds: Int,
    val notes: String = "",
) {
    val completedAt: Instant get() = Instant.ofEpochMilli(completedAtEpochMillis)
}

@Entity(
    tableName = "exercise_log_entries",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class ExerciseLogEntryEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val exerciseId: String?,
    val exerciseName: String,
    val setsRepsLabel: String,
    val sortOrder: Int,
    val prescribedWeight: Double,
    val actualWeight: Double,
    val weightUnitRaw: String,
    val outcomeRaw: String,
) {
    val weightUnit: WeightUnit
        get() = WeightUnit.fromRawValue(weightUnitRaw) ?: WeightUnit.LBS

    val outcome: ExerciseOutcome
        get() = ExerciseOutcome.fromRawValue(outcomeRaw) ?: ExerciseOutcome.WENT_WELL

    val wasOverridden: Boolean
        get() = kotlin.math.abs(actualWeight - prescribedWeight) > 0.001
}
