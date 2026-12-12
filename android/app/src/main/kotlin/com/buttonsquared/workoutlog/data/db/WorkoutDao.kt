package com.buttonsquared.workoutlog.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutDao {
    // Programs
    @Query("SELECT * FROM workout_programs ORDER BY createdAtEpochMillis ASC")
    fun observePrograms(): Flow<List<WorkoutProgramEntity>>

    @Query("SELECT * FROM workout_programs WHERE id = :programId")
    suspend fun getProgram(programId: String): WorkoutProgramEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgram(program: WorkoutProgramEntity)

    @Update
    suspend fun updateProgram(program: WorkoutProgramEntity)

    // Templates
    @Query("SELECT * FROM workout_templates WHERE programId = :programId ORDER BY sortOrder ASC, name ASC")
    fun observeTemplates(programId: String): Flow<List<WorkoutTemplateEntity>>

    @Query("SELECT * FROM workout_templates WHERE programId = :programId ORDER BY sortOrder ASC, name ASC")
    suspend fun getTemplates(programId: String): List<WorkoutTemplateEntity>

    @Query("SELECT * FROM workout_templates WHERE id = :templateId")
    suspend fun getTemplate(templateId: String): WorkoutTemplateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(templates: List<WorkoutTemplateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: WorkoutTemplateEntity)

    @Update
    suspend fun updateTemplate(template: WorkoutTemplateEntity)

    @Update
    suspend fun updateTemplates(templates: List<WorkoutTemplateEntity>)

    @Query("DELETE FROM workout_templates WHERE id = :templateId")
    suspend fun deleteTemplate(templateId: String)

    // Exercises
    @Query("SELECT * FROM exercises WHERE programId = :programId ORDER BY sortOrder ASC, name ASC")
    fun observeExercises(programId: String): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE programId = :programId ORDER BY sortOrder ASC, name ASC")
    suspend fun getExercises(programId: String): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE id = :exerciseId")
    suspend fun getExercise(exerciseId: String): ExerciseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(exercises: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercise(exercise: ExerciseEntity)

    @Update
    suspend fun updateExercise(exercise: ExerciseEntity)

    @Update
    suspend fun updateExercises(exercises: List<ExerciseEntity>)

    @Query("DELETE FROM exercises WHERE id = :exerciseId")
    suspend fun deleteExercise(exerciseId: String)

    // TemplateExercises (join table with per-template sortOrder)
    @Query("SELECT * FROM template_exercises ORDER BY sortOrder ASC")
    fun observeAllTemplateExercises(): Flow<List<TemplateExerciseEntity>>

    @Query("SELECT * FROM template_exercises WHERE templateId = :templateId ORDER BY sortOrder ASC")
    suspend fun getTemplateExercisesForTemplate(templateId: String): List<TemplateExerciseEntity>

    @Query("SELECT * FROM template_exercises WHERE exerciseId = :exerciseId")
    suspend fun getTemplateExercisesForExercise(exerciseId: String): List<TemplateExerciseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplateExercises(entries: List<TemplateExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplateExercise(entry: TemplateExerciseEntity)

    @Update
    suspend fun updateTemplateExercises(entries: List<TemplateExerciseEntity>)

    @Query("DELETE FROM template_exercises WHERE id = :entryId")
    suspend fun deleteTemplateExercise(entryId: String)

    // Sessions & Log Entries
    @Query("SELECT * FROM workout_sessions ORDER BY completedAtEpochMillis DESC")
    fun observeSessions(): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM exercise_log_entries ORDER BY sortOrder ASC")
    fun observeAllLogEntries(): Flow<List<ExerciseLogEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WorkoutSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogEntries(entries: List<ExerciseLogEntryEntity>)

    @Query("DELETE FROM workout_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: String)
}
