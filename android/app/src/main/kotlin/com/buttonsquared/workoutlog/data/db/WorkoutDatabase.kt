package com.buttonsquared.workoutlog.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WorkoutProgramEntity::class,
        WorkoutTemplateEntity::class,
        ExerciseEntity::class,
        TemplateExerciseEntity::class,
        WorkoutSessionEntity::class,
        ExerciseLogEntryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class WorkoutDatabase : RoomDatabase() {
    abstract fun workoutDao(): WorkoutDao

    companion object {
        @Volatile
        private var instance: WorkoutDatabase? = null

        fun getInstance(context: Context): WorkoutDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WorkoutDatabase::class.java,
                    "workoutlog.db",
                ).build().also { instance = it }
            }
    }
}
