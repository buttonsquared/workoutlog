package com.buttonsquared.workoutlog.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buttonsquared.workoutlog.data.db.ExerciseEntity
import com.buttonsquared.workoutlog.data.db.WorkoutTemplateEntity
import com.buttonsquared.workoutlog.ui.history.HistoryScreen
import com.buttonsquared.workoutlog.ui.history.SessionDetailScreen
import com.buttonsquared.workoutlog.ui.onboarding.OnboardingScreen
import com.buttonsquared.workoutlog.ui.program.ExerciseEditorScreen
import com.buttonsquared.workoutlog.ui.program.ProgramScreen
import com.buttonsquared.workoutlog.ui.program.WorkoutTemplateEditorScreen
import com.buttonsquared.workoutlog.ui.today.ActiveWorkoutScreen
import com.buttonsquared.workoutlog.ui.today.TodayScreen

private enum class AppTab(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Default.FitnessCenter),
    PROGRAM("Program", Icons.Default.CalendarMonth),
    HISTORY("History", Icons.Default.History),
}

private data class ExerciseEditorRequest(
    val defaultTemplate: WorkoutTemplateEntity? = null,
    val exercise: ExerciseEntity? = null,
)

@Composable
fun WorkoutApp(viewModel: WorkoutAppViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (!uiState.isLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    var selectedTab by remember { mutableStateOf(AppTab.TODAY) }
    var activeTemplateId by remember { mutableStateOf<String?>(null) }
    var openTemplateId by remember { mutableStateOf<String?>(null) }
    var openSessionId by remember { mutableStateOf<String?>(null) }
    var exerciseEditorRequest by remember { mutableStateOf<ExerciseEditorRequest?>(null) }

    val snapshot = uiState.programSnapshot
    if (snapshot == null) {
        OnboardingScreen(
            onStartSample = {
                viewModel.startWithSampleProgram { selectedTab = AppTab.TODAY }
            },
            onStartBlank = {
                viewModel.startWithBlankProgram { selectedTab = AppTab.PROGRAM }
            },
        )
        return
    }

    // Full-screen Exercise Editor overlay (can be opened from Program, Template Editor, or Active Workout)
    exerciseEditorRequest?.let { req ->
        val freshExercise = req.exercise?.let { ex -> snapshot.exercises.firstOrNull { it.id == ex.id } ?: ex }
        ExerciseEditorScreen(
            snapshot = snapshot,
            defaultTemplate = req.defaultTemplate,
            exercise = freshExercise,
            onSave = { existingId, name, setsReps, weight, mode, inc, weeks, unitOverride, roundingOverride, warmups, warmupRest, rest, templateIds ->
                viewModel.saveExercise(
                    programId = snapshot.program.id,
                    existingExerciseId = existingId,
                    name = name,
                    setsRepsLabel = setsReps,
                    weight = weight,
                    progressionMode = mode,
                    incrementAmount = inc,
                    intervalWeeks = weeks,
                    weightUnitOverride = unitOverride,
                    roundingIncrementOverride = roundingOverride,
                    warmupSteps = warmups,
                    warmupRestSeconds = warmupRest,
                    restSeconds = rest,
                    selectedTemplateIds = templateIds,
                )
            },
            onDismiss = { exerciseEditorRequest = null },
        )
        return
    }

    // Full-screen Active Workout overlay
    activeTemplateId?.let { templateId ->
        val template = snapshot.orderedTemplates.firstOrNull { it.id == templateId }
        if (template != null) {
            ActiveWorkoutScreen(
                snapshot = snapshot,
                template = template,
                onEditExercise = { exercise ->
                    exerciseEditorRequest = ExerciseEditorRequest(
                        defaultTemplate = template,
                        exercise = exercise,
                    )
                },
                onComplete = { drafts, startedAt ->
                    viewModel.completeWorkout(
                        programId = snapshot.program.id,
                        templateId = template.id,
                        templateName = template.name,
                        drafts = drafts,
                        startedAt = startedAt,
                    ) {
                        activeTemplateId = null
                    }
                },
                onCancel = { activeTemplateId = null },
            )
            return
        } else {
            activeTemplateId = null
        }
    }

    // Detail screens pushed from tabs
    openTemplateId?.let { templateId ->
        val template = snapshot.orderedTemplates.firstOrNull { it.id == templateId }
        if (template != null) {
            WorkoutTemplateEditorScreen(
                snapshot = snapshot,
                template = template,
                onRenameTemplate = { viewModel.renameTemplate(template.id, it) },
                onAssignExercise = { exId -> viewModel.assignExerciseToTemplate(exId, template.id) },
                onRemoveEntry = { entryId -> viewModel.removeTemplateExercise(template.id, entryId) },
                onReorderEntries = { ids -> viewModel.reorderTemplateExercises(template.id, ids) },
                onCreateExercise = {
                    exerciseEditorRequest = ExerciseEditorRequest(defaultTemplate = template, exercise = null)
                },
                onEditExercise = { exercise ->
                    exerciseEditorRequest = ExerciseEditorRequest(defaultTemplate = template, exercise = exercise)
                },
                onBack = { openTemplateId = null },
            )
            return
        } else {
            openTemplateId = null
        }
    }

    openSessionId?.let { sessionId ->
        val session = uiState.sessions.firstOrNull { it.session.id == sessionId }
        if (session != null) {
            SessionDetailScreen(
                item = session,
                onBack = { openSessionId = null },
            )
            return
        } else {
            openSessionId = null
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())) {
            when (selectedTab) {
                AppTab.TODAY -> TodayScreen(
                    snapshot = snapshot,
                    sessions = uiState.sessions,
                    onStartWorkout = { template -> activeTemplateId = template.id },
                    onSwitchNextTemplate = { idx ->
                        viewModel.updateNextTemplateIndex(snapshot.program.id, idx)
                    },
                    onOpenProgramTab = { selectedTab = AppTab.PROGRAM },
                )

                AppTab.PROGRAM -> ProgramScreen(
                    snapshot = snapshot,
                    onToggleWeekday = { day ->
                        val current = snapshot.program.scheduledWeekdays
                        val next = if (day in current) current - day else current + day
                        viewModel.updateScheduledWeekdays(snapshot.program.id, next)
                    },
                    onSetNextTemplate = { idx ->
                        viewModel.updateNextTemplateIndex(snapshot.program.id, idx)
                    },
                    onOpenTemplate = { template -> openTemplateId = template.id },
                    onAddTemplate = { name -> viewModel.addTemplate(snapshot.program.id, name) },
                    onDeleteTemplate = { id -> viewModel.deleteTemplate(snapshot.program.id, id) },
                    onReorderTemplates = { ids -> viewModel.reorderTemplates(snapshot.program.id, ids) },
                    onAddExercise = {
                        exerciseEditorRequest = ExerciseEditorRequest(defaultTemplate = null, exercise = null)
                    },
                    onEditExercise = { exercise ->
                        exerciseEditorRequest = ExerciseEditorRequest(defaultTemplate = null, exercise = exercise)
                    },
                    onDeleteExercise = { id -> viewModel.deleteExercise(snapshot.program.id, id) },
                    onReorderExercises = { ids -> viewModel.reorderProgramExercises(snapshot.program.id, ids) },
                    onUpdateDefaults = { unit, rounding, barWeight, deload ->
                        viewModel.updateProgramDefaults(
                            programId = snapshot.program.id,
                            defaultWeightUnit = unit,
                            defaultRoundingIncrement = rounding,
                            barWeight = barWeight,
                            deloadPercentage = deload,
                        )
                    },
                )

                AppTab.HISTORY -> HistoryScreen(
                    sessions = uiState.sessions,
                    onOpenSession = { item -> openSessionId = item.session.id },
                    onDeleteSession = { id -> viewModel.deleteSession(id) },
                )
            }
        }
    }
}
