package com.buttonsquared.workoutlog

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buttonsquared.workoutlog.service.RestAlarm
import com.buttonsquared.workoutlog.ui.WorkoutApp
import com.buttonsquared.workoutlog.ui.WorkoutAppViewModel
import com.buttonsquared.workoutlog.ui.theme.WorkoutLogTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra(RestAlarm.EXTRA_STOP_ALARM, false) == true) {
            RestAlarm.stopRinging(this)
        }
        enableEdgeToEdge()
        val repository = (application as WorkoutLogApplication).repository
        setContent {
            WorkoutLogTheme {
                val vm: WorkoutAppViewModel = viewModel(
                    factory = WorkoutAppViewModel.Factory(repository),
                )
                WorkoutApp(viewModel = vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(RestAlarm.EXTRA_STOP_ALARM, false)) {
            RestAlarm.stopRinging(this)
        }
    }
}
