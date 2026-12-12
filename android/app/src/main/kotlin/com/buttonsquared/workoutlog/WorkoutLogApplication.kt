package com.buttonsquared.workoutlog

import android.app.Application
import com.buttonsquared.workoutlog.data.WorkoutRepository
import com.buttonsquared.workoutlog.data.db.WorkoutDatabase
import com.buttonsquared.workoutlog.service.RestAlarm

class WorkoutLogApplication : Application() {
    lateinit var database: WorkoutDatabase
        private set

    lateinit var repository: WorkoutRepository
        private set

    override fun onCreate() {
        super.onCreate()
        RestAlarm.ensureChannel(this)
        database = WorkoutDatabase.getInstance(this)
        repository = WorkoutRepository(database)
    }
}
