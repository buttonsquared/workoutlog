package com.buttonsquared.workoutlog.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.buttonsquared.workoutlog.core.ProgressionMode
import com.buttonsquared.workoutlog.core.WarmupStep
import com.buttonsquared.workoutlog.core.Weekday
import com.buttonsquared.workoutlog.core.WeightUnit
import com.buttonsquared.workoutlog.data.ActiveExerciseDraft
import com.buttonsquared.workoutlog.data.ProgramSnapshot
import com.buttonsquared.workoutlog.data.WorkoutRepository
import com.buttonsquared.workoutlog.data.WorkoutSessionWithEntries
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant

data class AppUiState(
    val isLoaded: Boolean = false,
    val programSnapshot: ProgramSnapshot? = null,
    val sessions: List<WorkoutSessionWithEntries> = emptyList(),
)

class WorkoutAppViewModel(
    private val repository: WorkoutRepository,
) : ViewModel() {

    private val loadedFlag = MutableStateFlow(false)

    val uiState: StateFlow<AppUiState> = combine(
        repository.observePrimaryProgram().onEach { loadedFlag.value = true },
        repository.observeSessions(),
        loadedFlag,
    ) { snapshot, sessions, loaded ->
        AppUiState(
            isLoaded = loaded,
            programSnapshot = snapshot,
            sessions = sessions,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUiState(),
    )

    fun startWithSampleProgram(onCreated: () -> Unit = {}) {
        viewModelScope.launch {
            repository.createSampleABProgram()
            onCreated()
        }
    }

    fun startWithBlankProgram(onCreated: () -> Unit = {}) {
        viewModelScope.launch {
            repository.createBlankProgram()
            onCreated()
        }
    }

    fun updateScheduledWeekdays(programId: String, weekdays: Set<Weekday>) {
        viewModelScope.launch {
            repository.updateScheduledWeekdays(programId, weekdays)
        }
    }

    fun updateNextTemplateIndex(programId: String, index: Int) {
        viewModelScope.launch {
            repository.updateNextTemplateIndex(programId, index)
        }
    }

    fun updateProgramDefaults(
        programId: String,
        defaultWeightUnit: WeightUnit? = null,
        defaultRoundingIncrement: Double? = null,
        barWeight: Double? = null,
        deloadPercentage: Double? = null,
    ) {
        viewModelScope.launch {
            repository.updateProgramDefaults(
                programId = programId,
                defaultWeightUnit = defaultWeightUnit,
                defaultRoundingIncrement = defaultRoundingIncrement,
                barWeight = barWeight,
                deloadPercentage = deloadPercentage,
            )
        }
    }

    fun addTemplate(programId: String, name: String) {
        viewModelScope.launch {
            repository.addTemplate(programId, name)
        }
    }

    fun renameTemplate(templateId: String, name: String) {
        viewModelScope.launch {
            repository.renameTemplate(templateId, name)
        }
    }

    fun deleteTemplate(programId: String, templateId: String) {
        viewModelScope.launch {
            repository.deleteTemplate(programId, templateId)
        }
    }

    fun reorderTemplates(programId: String, orderedIds: List<String>) {
        viewModelScope.launch {
            repository.reorderTemplates(programId, orderedIds)
        }
    }

    fun saveExercise(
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
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.saveExercise(
                programId = programId,
                existingExerciseId = existingExerciseId,
                name = name,
                setsRepsLabel = setsRepsLabel,
                weight = weight,
                progressionMode = progressionMode,
                incrementAmount = incrementAmount,
                intervalWeeks = intervalWeeks,
                weightUnitOverride = weightUnitOverride,
                roundingIncrementOverride = roundingIncrementOverride,
                warmupSteps = warmupSteps,
                warmupRestSeconds = warmupRestSeconds,
                restSeconds = restSeconds,
                selectedTemplateIds = selectedTemplateIds,
            )
            onSaved()
        }
    }

    fun deleteExercise(programId: String, exerciseId: String) {
        viewModelScope.launch {
            repository.deleteExercise(programId, exerciseId)
        }
    }

    fun reorderProgramExercises(programId: String, orderedIds: List<String>) {
        viewModelScope.launch {
            repository.reorderProgramExercises(programId, orderedIds)
        }
    }

    fun assignExerciseToTemplate(exerciseId: String, templateId: String) {
        viewModelScope.launch {
            repository.assignExerciseToTemplate(exerciseId, templateId)
        }
    }

    fun removeTemplateExercise(templateId: String, entryId: String) {
        viewModelScope.launch {
            repository.removeTemplateExercise(templateId, entryId)
        }
    }

    fun reorderTemplateExercises(templateId: String, orderedEntryIds: List<String>) {
        viewModelScope.launch {
            repository.reorderTemplateExercises(templateId, orderedEntryIds)
        }
    }

    fun completeWorkout(
        programId: String,
        templateId: String,
        templateName: String,
        drafts: List<ActiveExerciseDraft>,
        startedAt: Instant,
        onCompleted: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.completeWorkout(
                programId = programId,
                templateId = templateId,
                templateName = templateName,
                drafts = drafts,
                startedAt = startedAt,
            )
            onCompleted()
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
        }
    }

    class Factory(private val repository: WorkoutRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WorkoutAppViewModel(repository) as T
        }
    }
}
