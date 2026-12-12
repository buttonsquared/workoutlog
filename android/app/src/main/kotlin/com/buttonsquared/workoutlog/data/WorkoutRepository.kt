package com.buttonsquared.workoutlog.data

import androidx.room.withTransaction
import com.buttonsquared.workoutlog.core.ExerciseOutcome
import com.buttonsquared.workoutlog.core.PlannedSet
import com.buttonsquared.workoutlog.core.PrescriptionReason
import com.buttonsquared.workoutlog.core.ProgressionEngine
import com.buttonsquared.workoutlog.core.ProgressionMode
import com.buttonsquared.workoutlog.core.ScheduleEngine
import com.buttonsquared.workoutlog.core.SetPlanner
import com.buttonsquared.workoutlog.core.WarmupStep
import com.buttonsquared.workoutlog.core.Weekday
import com.buttonsquared.workoutlog.core.WeightFormatter
import com.buttonsquared.workoutlog.core.WeightPrescription
import com.buttonsquared.workoutlog.core.WeightUnit
import com.buttonsquared.workoutlog.data.db.ExerciseEntity
import com.buttonsquared.workoutlog.data.db.ExerciseLogEntryEntity
import com.buttonsquared.workoutlog.data.db.TemplateExerciseEntity
import com.buttonsquared.workoutlog.data.db.WorkoutDatabase
import com.buttonsquared.workoutlog.data.db.WorkoutProgramEntity
import com.buttonsquared.workoutlog.data.db.WorkoutSessionEntity
import com.buttonsquared.workoutlog.data.db.WorkoutTemplateEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max

data class ProgramSnapshot(
    val program: WorkoutProgramEntity,
    val templates: List<WorkoutTemplateEntity>,
    val exercises: List<ExerciseEntity>,
    val templateExercises: List<TemplateExerciseEntity>,
) {
    val orderedTemplates: List<WorkoutTemplateEntity>
        get() = templates.sortedWith(compareBy<WorkoutTemplateEntity> { it.sortOrder }.thenBy { it.name })

    val orderedExercises: List<ExerciseEntity>
        get() = exercises.sortedWith(compareBy<ExerciseEntity> { it.sortOrder }.thenBy { it.name })

    val nextTemplate: WorkoutTemplateEntity?
        get() {
            val ordered = orderedTemplates
            if (ordered.isEmpty()) return null
            val idx = ScheduleEngine.normalizedIndex(program.nextTemplateIndex, ordered.size)
            return ordered[idx]
        }

    fun entriesForTemplate(templateId: String): List<Pair<TemplateExerciseEntity, ExerciseEntity>> {
        val exerciseMap = exercises.associateBy { it.id }
        return templateExercises
            .filter { it.templateId == templateId }
            .mapNotNull { entry -> exerciseMap[entry.exerciseId]?.let { entry to it } }
            .sortedWith(compareBy<Pair<TemplateExerciseEntity, ExerciseEntity>> { it.first.sortOrder }.thenBy { it.second.name })
    }

    fun exercisesForTemplate(templateId: String): List<ExerciseEntity> =
        entriesForTemplate(templateId).map { it.second }

    fun templateContains(templateId: String, exerciseId: String): Boolean =
        templateExercises.any { it.templateId == templateId && it.exerciseId == exerciseId }

    fun templatesForExercise(exerciseId: String): List<WorkoutTemplateEntity> {
        val templateIds = templateExercises.filter { it.exerciseId == exerciseId }.map { it.templateId }.toSet()
        return orderedTemplates.filter { it.id in templateIds }
    }

    fun assignedTemplateIds(exerciseId: String): Set<String> =
        templateExercises.filter { it.exerciseId == exerciseId }.map { it.templateId }.toSet()

    fun isAssignedToAllDays(exerciseId: String): Boolean {
        val total = orderedTemplates.size
        return total >= 2 && assignedTemplateIds(exerciseId).size == total
    }

    fun prescription(
        exercise: ExerciseEntity,
        on: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): WeightPrescription = ProgressionEngine.prescribe(
        state = exercise.progressionState(program),
        on = on,
        zoneId = zoneId,
    )

    fun setPlan(exercise: ExerciseEntity, workingWeight: Double): List<PlannedSet> =
        SetPlanner.plan(
            warmups = exercise.warmupSteps,
            setsRepsLabel = exercise.setsRepsLabel,
            workingWeight = workingWeight,
            barWeight = program.barWeight,
            roundingIncrement = exercise.effectiveRoundingIncrement(program),
            warmupRestSeconds = exercise.warmupRestSeconds,
            workingRestSeconds = exercise.restSeconds,
        )

    fun ruleSummary(exercise: ExerciseEntity): String {
        val unit = exercise.effectiveUnit(program)
        return when (exercise.progressionMode) {
            ProgressionMode.EVERY_WORKOUT ->
                "+${WeightFormatter.format(exercise.incrementAmount, unit)} / workout"
            ProgressionMode.EVERY_N_WEEKS -> {
                val period = if (exercise.intervalWeeks == 1) "wk" else "${exercise.intervalWeeks} wks"
                "+${WeightFormatter.format(exercise.incrementAmount, unit)} / $period"
            }
            ProgressionMode.MANUAL -> "Manual"
        }
    }
}

data class WorkoutSessionWithEntries(
    val session: WorkoutSessionEntity,
    val entries: List<ExerciseLogEntryEntity>,
) {
    val orderedEntries: List<ExerciseLogEntryEntity>
        get() = entries.sortedBy { it.sortOrder }
}

data class ActiveExerciseDraft(
    val exercise: ExerciseEntity,
    val prescribedWeight: Double,
    val prescriptionReason: PrescriptionReason,
    val unit: WeightUnit,
    val roundingIncrement: Double,
    val actualWeight: Double,
    val outcome: ExerciseOutcome? = null,
    val setsCompleted: Boolean = false,
) {
    val id: String get() = exercise.id
    val isOverridden: Boolean get() = abs(actualWeight - prescribedWeight) > 0.001
}

class WorkoutRepository(private val database: WorkoutDatabase) {
    private val dao = database.workoutDao()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observePrimaryProgram(): Flow<ProgramSnapshot?> =
        dao.observePrograms().flatMapLatest { programs ->
            val program = programs.firstOrNull() ?: return@flatMapLatest flowOf(null)
            combine(
                dao.observeTemplates(program.id),
                dao.observeExercises(program.id),
                dao.observeAllTemplateExercises(),
            ) { templates, exercises, allLinks ->
                val templateIds = templates.map { it.id }.toSet()
                ProgramSnapshot(
                    program = program,
                    templates = templates,
                    exercises = exercises,
                    templateExercises = allLinks.filter { it.templateId in templateIds },
                )
            }
        }

    fun observeSessions(): Flow<List<WorkoutSessionWithEntries>> =
        combine(dao.observeSessions(), dao.observeAllLogEntries()) { sessions, entries ->
            val bySession = entries.groupBy { it.sessionId }
            sessions.map { session ->
                WorkoutSessionWithEntries(
                    session = session,
                    entries = bySession[session.id].orEmpty().sortedBy { it.sortOrder },
                )
            }
        }

    suspend fun createSampleABProgram(now: Instant = Instant.now()): WorkoutProgramEntity =
        database.withTransaction {
            val programId = UUID.randomUUID().toString()
            val program = WorkoutProgramEntity(
                id = programId,
                name = "A/B Strength Program",
                createdAtEpochMillis = now.toEpochMilli(),
                scheduledWeekdayRawValuesJson = WorkoutProgramEntity.encodeWeekdays(
                    setOf(Weekday.SUNDAY, Weekday.TUESDAY, Weekday.THURSDAY),
                ),
                nextTemplateIndex = 0,
                defaultWeightUnitRaw = WeightUnit.LBS.rawValue,
                defaultRoundingIncrement = 5.0,
                deloadPercentage = 0.10,
                barWeight = 45.0,
            )

            val dayA = WorkoutTemplateEntity(UUID.randomUUID().toString(), programId, "Day A", 0)
            val dayB = WorkoutTemplateEntity(UUID.randomUUID().toString(), programId, "Day B", 1)

            val squat = ExerciseEntity(
                id = UUID.randomUUID().toString(),
                programId = programId,
                name = "Squat",
                sortOrder = 0,
                setsRepsLabel = "3×5",
                startingWeight = 135.0,
                progressionModeRaw = ProgressionMode.EVERY_WORKOUT.rawValue,
                incrementAmount = 5.0,
            )
            val benchPress = ExerciseEntity(
                id = UUID.randomUUID().toString(),
                programId = programId,
                name = "Bench Press",
                sortOrder = 1,
                setsRepsLabel = "3×5",
                startingWeight = 115.0,
                progressionModeRaw = ProgressionMode.EVERY_N_WEEKS.rawValue,
                incrementAmount = 5.0,
                intervalWeeks = 1,
            )
            val barbellRow = ExerciseEntity(
                id = UUID.randomUUID().toString(),
                programId = programId,
                name = "Barbell Row",
                sortOrder = 2,
                setsRepsLabel = "3×8",
                startingWeight = 95.0,
                progressionModeRaw = ProgressionMode.EVERY_N_WEEKS.rawValue,
                incrementAmount = 5.0,
                intervalWeeks = 2,
            )
            val dumbbellCurl = ExerciseEntity(
                id = UUID.randomUUID().toString(),
                programId = programId,
                name = "Dumbbell Curl",
                sortOrder = 3,
                setsRepsLabel = "3×10",
                startingWeight = 25.0,
                progressionModeRaw = ProgressionMode.MANUAL.rawValue,
                incrementAmount = 5.0,
            )
            val deadlift = ExerciseEntity(
                id = UUID.randomUUID().toString(),
                programId = programId,
                name = "Deadlift",
                sortOrder = 4,
                setsRepsLabel = "1×5",
                startingWeight = 185.0,
                progressionModeRaw = ProgressionMode.EVERY_WORKOUT.rawValue,
                incrementAmount = 5.0,
            )
            val overheadPress = ExerciseEntity(
                id = UUID.randomUUID().toString(),
                programId = programId,
                name = "Overhead Press",
                sortOrder = 5,
                setsRepsLabel = "3×5",
                startingWeight = 75.0,
                progressionModeRaw = ProgressionMode.EVERY_N_WEEKS.rawValue,
                incrementAmount = 5.0,
                intervalWeeks = 2,
            )
            val latPulldown = ExerciseEntity(
                id = UUID.randomUUID().toString(),
                programId = programId,
                name = "Lat Pulldown",
                sortOrder = 6,
                setsRepsLabel = "3×8",
                startingWeight = 100.0,
                progressionModeRaw = ProgressionMode.EVERY_N_WEEKS.rawValue,
                incrementAmount = 5.0,
                intervalWeeks = 1,
            )
            val lateralRaise = ExerciseEntity(
                id = UUID.randomUUID().toString(),
                programId = programId,
                name = "Lateral Raise",
                sortOrder = 7,
                setsRepsLabel = "3×12",
                startingWeight = 15.0,
                progressionModeRaw = ProgressionMode.MANUAL.rawValue,
                incrementAmount = 2.5,
                roundingIncrementOverride = 2.5,
            )

            dao.insertProgram(program)
            dao.insertTemplates(listOf(dayA, dayB))
            dao.insertExercises(
                listOf(
                    squat,
                    benchPress,
                    barbellRow,
                    dumbbellCurl,
                    deadlift,
                    overheadPress,
                    latPulldown,
                    lateralRaise,
                ),
            )

            val dayAExercises = listOf(squat, benchPress, barbellRow, dumbbellCurl)
            val dayBExercises = listOf(squat, deadlift, overheadPress, latPulldown, lateralRaise)
            val links = buildList {
                dayAExercises.forEachIndexed { idx, ex ->
                    add(TemplateExerciseEntity(UUID.randomUUID().toString(), dayA.id, ex.id, idx))
                }
                dayBExercises.forEachIndexed { idx, ex ->
                    add(TemplateExerciseEntity(UUID.randomUUID().toString(), dayB.id, ex.id, idx))
                }
            }
            dao.insertTemplateExercises(links)
            program
        }

    suspend fun createBlankProgram(now: Instant = Instant.now()): WorkoutProgramEntity =
        database.withTransaction {
            val programId = UUID.randomUUID().toString()
            val program = WorkoutProgramEntity(
                id = programId,
                name = "My Workout Program",
                createdAtEpochMillis = now.toEpochMilli(),
                scheduledWeekdayRawValuesJson = WorkoutProgramEntity.encodeWeekdays(
                    setOf(Weekday.SUNDAY, Weekday.TUESDAY, Weekday.THURSDAY),
                ),
                nextTemplateIndex = 0,
                defaultWeightUnitRaw = WeightUnit.LBS.rawValue,
                defaultRoundingIncrement = 5.0,
                deloadPercentage = 0.10,
                barWeight = 45.0,
            )
            val dayA = WorkoutTemplateEntity(UUID.randomUUID().toString(), programId, "Day A", 0)
            val dayB = WorkoutTemplateEntity(UUID.randomUUID().toString(), programId, "Day B", 1)
            dao.insertProgram(program)
            dao.insertTemplates(listOf(dayA, dayB))
            program
        }

    suspend fun updateScheduledWeekdays(programId: String, weekdays: Set<Weekday>) {
        val program = dao.getProgram(programId) ?: return
        dao.updateProgram(
            program.copy(
                scheduledWeekdayRawValuesJson = WorkoutProgramEntity.encodeWeekdays(weekdays),
            ),
        )
    }

    suspend fun updateNextTemplateIndex(programId: String, index: Int) {
        val program = dao.getProgram(programId) ?: return
        dao.updateProgram(program.copy(nextTemplateIndex = index))
    }

    suspend fun updateProgramDefaults(
        programId: String,
        defaultWeightUnit: WeightUnit? = null,
        defaultRoundingIncrement: Double? = null,
        barWeight: Double? = null,
        deloadPercentage: Double? = null,
    ) {
        val program = dao.getProgram(programId) ?: return
        dao.updateProgram(
            program.copy(
                defaultWeightUnitRaw = defaultWeightUnit?.rawValue ?: program.defaultWeightUnitRaw,
                defaultRoundingIncrement = defaultRoundingIncrement ?: program.defaultRoundingIncrement,
                barWeight = barWeight?.let { max(0.0, it) } ?: program.barWeight,
                deloadPercentage = deloadPercentage ?: program.deloadPercentage,
            ),
        )
    }

    suspend fun addTemplate(programId: String, name: String): WorkoutTemplateEntity? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return database.withTransaction {
            val existing = dao.getTemplates(programId)
            val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val template = WorkoutTemplateEntity(
                id = UUID.randomUUID().toString(),
                programId = programId,
                name = trimmed,
                sortOrder = nextOrder,
            )
            dao.insertTemplate(template)
            template
        }
    }

    suspend fun renameTemplate(templateId: String, name: String) {
        val template = dao.getTemplate(templateId) ?: return
        dao.updateTemplate(template.copy(name = name))
    }

    suspend fun deleteTemplate(programId: String, templateId: String) {
        database.withTransaction {
            dao.deleteTemplate(templateId)
            val remaining = dao.getTemplates(programId)
            dao.updateTemplates(remaining.mapIndexed { idx, t -> t.copy(sortOrder = idx) })
            val program = dao.getProgram(programId) ?: return@withTransaction
            val normalized = ScheduleEngine.normalizedIndex(program.nextTemplateIndex, remaining.size)
            dao.updateProgram(program.copy(nextTemplateIndex = normalized))
        }
    }

    suspend fun reorderTemplates(programId: String, orderedTemplateIds: List<String>) {
        database.withTransaction {
            val program = dao.getProgram(programId) ?: return@withTransaction
            val templates = dao.getTemplates(programId)
            val currentNextId = templates.getOrNull(
                ScheduleEngine.normalizedIndex(program.nextTemplateIndex, templates.size),
            )?.id

            val byId = templates.associateBy { it.id }
            val reordered = orderedTemplateIds.mapNotNull { byId[it] }
                .mapIndexed { idx, t -> t.copy(sortOrder = idx) }
            dao.updateTemplates(reordered)

            val newNextIdx = currentNextId?.let { id -> reordered.indexOfFirst { it.id == id } }
            if (newNextIdx != null && newNextIdx >= 0) {
                dao.updateProgram(program.copy(nextTemplateIndex = newNextIdx))
            }
        }
    }

    suspend fun saveExercise(
        programId: String,
        existingExerciseId: String?,
        name: String,
        setsRepsLabel: String,
        weight: Double,
        progressionMode: ProgressionMode,
        incrementAmount: Double,
        intervalWeeks: Int,
        weightUnitOverride: WeightUnit?,
        roundingIncrementOverride: Double?,
        warmupSteps: List<WarmupStep>,
        warmupRestSeconds: Int,
        restSeconds: Int,
        selectedTemplateIds: Set<String>,
        now: Instant = Instant.now(),
    ): ExerciseEntity = database.withTransaction {
        val trimmedName = name.trim()
        val trimmedSets = setsRepsLabel.trim()
        val sanitizedWeight = max(0.0, weight)
        val sanitizedIncrement = max(0.0, incrementAmount)
        val sanitizedInterval = max(1, intervalWeeks)
        val warmupsJson = ExerciseEntity.encodeWarmupSteps(warmupSteps)

        val saved: ExerciseEntity = if (existingExerciseId != null) {
            val current = dao.getExercise(existingExerciseId)
                ?: throw IllegalArgumentException("Exercise not found: $existingExerciseId")

            val base = if (current.lastPerformedWeight == null) {
                current.copy(startingWeight = sanitizedWeight)
            } else if (abs(current.lastPerformedWeight - sanitizedWeight) > 0.001) {
                current.copy(
                    lastPerformedWeight = sanitizedWeight,
                    lastOutcomeRaw = ExerciseOutcome.HOLD.rawValue,
                    lastProgressionAnchorDateEpochMillis = now.toEpochMilli(),
                )
            } else {
                current
            }
            val updated = base.copy(
                name = trimmedName,
                setsRepsLabel = trimmedSets,
                progressionModeRaw = progressionMode.rawValue,
                incrementAmount = sanitizedIncrement,
                intervalWeeks = sanitizedInterval,
                weightUnitOverrideRaw = weightUnitOverride?.rawValue,
                roundingIncrementOverride = roundingIncrementOverride,
                warmupStepsJson = warmupsJson,
                warmupRestSeconds = max(0, warmupRestSeconds),
                restSeconds = max(0, restSeconds),
            )
            dao.updateExercise(updated)
            updated
        } else {
            val existing = dao.getExercises(programId)
            val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val created = ExerciseEntity(
                id = UUID.randomUUID().toString(),
                programId = programId,
                name = trimmedName,
                sortOrder = nextOrder,
                setsRepsLabel = trimmedSets,
                startingWeight = sanitizedWeight,
                progressionModeRaw = progressionMode.rawValue,
                incrementAmount = sanitizedIncrement,
                intervalWeeks = sanitizedInterval,
                weightUnitOverrideRaw = weightUnitOverride?.rawValue,
                roundingIncrementOverride = roundingIncrementOverride,
                warmupStepsJson = warmupsJson,
                warmupRestSeconds = max(0, warmupRestSeconds),
                restSeconds = max(0, restSeconds),
            )
            dao.insertExercise(created)
            created
        }

        syncAssignmentsInternal(programId = programId, exerciseId = saved.id, templateIds = selectedTemplateIds)
        saved
    }

    suspend fun syncAssignments(programId: String, exerciseId: String, templateIds: Set<String>) {
        database.withTransaction {
            syncAssignmentsInternal(programId, exerciseId, templateIds)
        }
    }

    private suspend fun syncAssignmentsInternal(
        programId: String,
        exerciseId: String,
        templateIds: Set<String>,
    ) {
        val templates = dao.getTemplates(programId)
        for (template in templates) {
            val links = dao.getTemplateExercisesForTemplate(template.id)
            val matching = links.filter { it.exerciseId == exerciseId }
            val shouldInclude = template.id in templateIds

            if (shouldInclude && matching.isEmpty()) {
                val nextOrder = (links.maxOfOrNull { it.sortOrder } ?: -1) + 1
                dao.insertTemplateExercise(
                    TemplateExerciseEntity(
                        id = UUID.randomUUID().toString(),
                        templateId = template.id,
                        exerciseId = exerciseId,
                        sortOrder = nextOrder,
                    ),
                )
            } else if (!shouldInclude && matching.isNotEmpty()) {
                for (link in matching) {
                    dao.deleteTemplateExercise(link.id)
                }
                val remaining = dao.getTemplateExercisesForTemplate(template.id)
                dao.updateTemplateExercises(remaining.mapIndexed { idx, l -> l.copy(sortOrder = idx) })
            }
        }
    }

    suspend fun assignExerciseToTemplate(exerciseId: String, templateId: String) {
        database.withTransaction {
            val links = dao.getTemplateExercisesForTemplate(templateId)
            if (links.any { it.exerciseId == exerciseId }) return@withTransaction
            val nextOrder = (links.maxOfOrNull { it.sortOrder } ?: -1) + 1
            dao.insertTemplateExercise(
                TemplateExerciseEntity(
                    id = UUID.randomUUID().toString(),
                    templateId = templateId,
                    exerciseId = exerciseId,
                    sortOrder = nextOrder,
                ),
            )
        }
    }

    suspend fun removeTemplateExercise(templateId: String, entryId: String) {
        database.withTransaction {
            dao.deleteTemplateExercise(entryId)
            val remaining = dao.getTemplateExercisesForTemplate(templateId)
            dao.updateTemplateExercises(remaining.mapIndexed { idx, l -> l.copy(sortOrder = idx) })
        }
    }

    suspend fun reorderTemplateExercises(templateId: String, orderedEntryIds: List<String>) {
        database.withTransaction {
            val links = dao.getTemplateExercisesForTemplate(templateId).associateBy { it.id }
            val updated = orderedEntryIds.mapNotNull { links[it] }
                .mapIndexed { idx, l -> l.copy(sortOrder = idx) }
            dao.updateTemplateExercises(updated)
        }
    }

    suspend fun deleteExercise(programId: String, exerciseId: String) {
        database.withTransaction {
            dao.deleteExercise(exerciseId)
            val remaining = dao.getExercises(programId)
            dao.updateExercises(remaining.mapIndexed { idx, ex -> ex.copy(sortOrder = idx) })
        }
    }

    suspend fun reorderProgramExercises(programId: String, orderedExerciseIds: List<String>) {
        database.withTransaction {
            val exercises = dao.getExercises(programId).associateBy { it.id }
            val updated = orderedExerciseIds.mapNotNull { exercises[it] }
                .mapIndexed { idx, ex -> ex.copy(sortOrder = idx) }
            dao.updateExercises(updated)
        }
    }

    suspend fun completeWorkout(
        programId: String,
        templateId: String,
        templateName: String,
        drafts: List<ActiveExerciseDraft>,
        startedAt: Instant,
        completedAt: Instant = Instant.now(),
        notes: String = "",
    ): WorkoutSessionEntity = database.withTransaction {
        val program = dao.getProgram(programId)
            ?: throw IllegalArgumentException("Program not found: $programId")

        val durationSeconds = max(0, ((completedAt.toEpochMilli() - startedAt.toEpochMilli()) / 1000L).toInt())
        val sessionId = UUID.randomUUID().toString()
        val session = WorkoutSessionEntity(
            id = sessionId,
            templateId = templateId,
            templateName = templateName,
            completedAtEpochMillis = completedAt.toEpochMilli(),
            durationSeconds = durationSeconds,
            notes = notes,
        )

        val logEntries = mutableListOf<ExerciseLogEntryEntity>()
        drafts.forEachIndexed { index, draft ->
            val outcome = draft.outcome ?: return@forEachIndexed
            logEntries.add(
                ExerciseLogEntryEntity(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    exerciseId = draft.exercise.id,
                    exerciseName = draft.exercise.name,
                    setsRepsLabel = draft.exercise.setsRepsLabel,
                    sortOrder = index,
                    prescribedWeight = draft.prescribedWeight,
                    actualWeight = draft.actualWeight,
                    weightUnitRaw = draft.unit.rawValue,
                    outcomeRaw = outcome.rawValue,
                ),
            )

            val freshExercise = dao.getExercise(draft.exercise.id) ?: draft.exercise
            val updatedState = ProgressionEngine.applyCompletedLog(
                state = freshExercise.progressionState(program),
                actualWeight = draft.actualWeight,
                outcome = outcome,
                sessionDate = completedAt,
            )
            dao.updateExercise(
                freshExercise.copy(
                    lastPerformedWeight = updatedState.lastPerformedWeight,
                    lastOutcomeRaw = updatedState.lastOutcome?.rawValue,
                    lastSessionDateEpochMillis = updatedState.lastSessionDate?.toEpochMilli(),
                    lastProgressionAnchorDateEpochMillis = updatedState.lastProgressionAnchorDate?.toEpochMilli(),
                ),
            )
        }

        dao.insertSession(session)
        dao.insertLogEntries(logEntries)

        val orderedTemplates = dao.getTemplates(programId)
        val completedIndex = orderedTemplates.indexOfFirst { it.id == templateId }
        val nextIndex = if (completedIndex >= 0) {
            ScheduleEngine.nextIndexAfterCompleting(completedIndex, orderedTemplates.size)
        } else if (orderedTemplates.isNotEmpty()) {
            ScheduleEngine.nextIndexAfterCompleting(program.nextTemplateIndex, orderedTemplates.size)
        } else {
            0
        }
        dao.updateProgram(program.copy(nextTemplateIndex = nextIndex))

        session
    }

    suspend fun deleteSession(sessionId: String) {
        dao.deleteSession(sessionId)
    }
}
