package com.buttonsquared.workoutlog.ui.today

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowCircleDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buttonsquared.workoutlog.core.ExerciseOutcome
import com.buttonsquared.workoutlog.core.PlannedSet
import com.buttonsquared.workoutlog.core.ProgressionEngine
import com.buttonsquared.workoutlog.core.ProgressionMode
import com.buttonsquared.workoutlog.core.SetPlanner
import com.buttonsquared.workoutlog.core.WeightFormatter
import com.buttonsquared.workoutlog.core.WeightPrescription
import com.buttonsquared.workoutlog.core.WeightUnit
import com.buttonsquared.workoutlog.data.ActiveExerciseDraft
import com.buttonsquared.workoutlog.data.ProgramSnapshot
import com.buttonsquared.workoutlog.data.db.ExerciseEntity
import com.buttonsquared.workoutlog.data.db.WorkoutTemplateEntity
import com.buttonsquared.workoutlog.ui.components.WeightOverrideSheet
import com.buttonsquared.workoutlog.ui.components.outcomeTint
import com.buttonsquared.workoutlog.ui.components.reasonColor
import com.buttonsquared.workoutlog.ui.theme.LocalWorkoutColors
import kotlinx.coroutines.delay
import java.time.Instant
import kotlin.math.max

private data class RunnerTarget(
    val index: Int,
    val exerciseName: String,
    val unit: WeightUnit,
    val sets: List<PlannedSet>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(
    snapshot: ProgramSnapshot,
    template: WorkoutTemplateEntity,
    onEditExercise: (ExerciseEntity) -> Unit,
    onComplete: (List<ActiveExerciseDraft>, Instant) -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalWorkoutColors.current
    val startedAt = remember { Instant.now() }
    var elapsedMinutes by remember { mutableLongStateOf(0L) }

    val drafts = remember(template.id) {
        mutableStateListOf<ActiveExerciseDraft>().apply {
            val now = Instant.now()
            snapshot.exercisesForTemplate(template.id).forEach { exercise ->
                val prescription = snapshot.prescription(exercise, on = now)
                add(
                    ActiveExerciseDraft(
                        exercise = exercise,
                        prescribedWeight = prescription.weight,
                        prescriptionReason = prescription.reason,
                        unit = exercise.effectiveUnit(snapshot.program),
                        roundingIncrement = exercise.effectiveRoundingIncrement(snapshot.program),
                        actualWeight = prescription.weight,
                    ),
                )
            }
        }
    }

    // Refresh drafts when an exercise is edited mid-workout
    LaunchedEffect(snapshot.exercises) {
        val exerciseMap = snapshot.exercises.associateBy { it.id }
        val now = Instant.now()
        for (idx in drafts.indices) {
            val current = drafts[idx]
            val updated = exerciseMap[current.exercise.id] ?: continue
            if (updated != current.exercise) {
                val prescription = snapshot.prescription(updated, on = now)
                drafts[idx] = ActiveExerciseDraft(
                    exercise = updated,
                    prescribedWeight = prescription.weight,
                    prescriptionReason = prescription.reason,
                    unit = updated.effectiveUnit(snapshot.program),
                    roundingIncrement = updated.effectiveRoundingIncrement(snapshot.program),
                    actualWeight = if (current.isOverridden) current.actualWeight else prescription.weight,
                    outcome = current.outcome,
                    setsCompleted = current.setsCompleted,
                )
            }
        }
    }

    LaunchedEffect(startedAt) {
        while (true) {
            elapsedMinutes = max(0L, (Instant.now().epochSecond - startedAt.epochSecond) / 60L)
            delay(30_000L)
        }
    }

    var weightOverrideIndex by remember { mutableStateOf<Int?>(null) }
    var runnerTarget by remember { mutableStateOf<RunnerTarget?>(null) }
    var showDiscardAlert by remember { mutableStateOf(false) }
    var showIncompleteAlert by remember { mutableStateOf(false) }

    val ratedCount = drafts.count { it.outcome != null }
    val allRated = drafts.isNotEmpty() && ratedCount == drafts.size

    runnerTarget?.let { target ->
        ExerciseRunnerScreen(
            exerciseName = target.exerciseName,
            unit = target.unit,
            sets = target.sets,
            onFinish = {
                if (target.index in drafts.indices) {
                    drafts[target.index] = drafts[target.index].copy(setsCompleted = true)
                }
                runnerTarget = null
            },
            onCancel = { runnerTarget = null },
        )
        return
    }

    BackHandler {
        showDiscardAlert = true
    }

    Scaffold(
        containerColor = colors.groupedBackground,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(template.name, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    TextButton(
                        onClick = { showDiscardAlert = true },
                    ) {
                        Text("Cancel")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.groupedBackground,
                ),
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.groupedBackground)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .navigationBarsPadding(),
            ) {
                Button(
                    onClick = {
                        if (ratedCount < drafts.size) {
                            showIncompleteAlert = true
                        } else {
                            onComplete(drafts.toList(), startedAt)
                        }
                    },
                    enabled = ratedCount > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (allRated) colors.green else MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        disabledContainerColor = colors.tertiaryFill,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Icon(
                        imageVector = if (allRated) Icons.Default.Flag else Icons.Default.Check,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (allRated) "Finish Workout" else "Finish Workout ($ratedCount/${drafts.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "progress_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$ratedCount of ${drafts.size} rated",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "$elapsedMinutes min",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { ratedCount.toFloat() / max(drafts.size, 1).toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = if (allRated) colors.green else MaterialTheme.colorScheme.primary,
                        trackColor = colors.tertiaryFill,
                    )
                }
            }

            itemsIndexed(drafts, key = { _, d -> d.id }) { index, draft ->
                ActiveExerciseCard(
                    snapshot = snapshot,
                    draft = draft,
                    onAdjustWeight = { delta ->
                        drafts[index] = draft.copy(actualWeight = max(0.0, draft.actualWeight + delta))
                    },
                    onOpenWeightOverride = { weightOverrideIndex = index },
                    onEditExercise = { onEditExercise(draft.exercise) },
                    onGo = {
                        runnerTarget = RunnerTarget(
                            index = index,
                            exerciseName = draft.exercise.name,
                            unit = draft.unit,
                            sets = snapshot.setPlan(draft.exercise, draft.actualWeight),
                        )
                    },
                    onSelectOutcome = { outcome ->
                        val next = if (draft.outcome == outcome) null else outcome
                        drafts[index] = draft.copy(outcome = next)
                    },
                )
            }
        }
    }

    weightOverrideIndex?.let { idx ->
        if (idx in drafts.indices) {
            val draft = drafts[idx]
            WeightOverrideSheet(
                exerciseName = draft.exercise.name,
                prescribedWeight = draft.prescribedWeight,
                unit = draft.unit,
                stepIncrement = draft.roundingIncrement,
                actualWeight = draft.actualWeight,
                onWeightChange = { newWeight ->
                    drafts[idx] = drafts[idx].copy(actualWeight = newWeight)
                },
                onDismiss = { weightOverrideIndex = null },
            )
        }
    }

    if (showDiscardAlert) {
        AlertDialog(
            onDismissRequest = { showDiscardAlert = false },
            title = { Text("Discard Workout?") },
            text = { Text("Your ratings for this session won't be saved and your rotation won't advance.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardAlert = false
                        onCancel()
                    },
                ) {
                    Text("Discard", color = colors.red)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardAlert = false }) {
                    Text("Keep Going")
                }
            },
        )
    }

    if (showIncompleteAlert) {
        AlertDialog(
            onDismissRequest = { showIncompleteAlert = false },
            title = { Text("Unrated Exercises") },
            text = {
                Text("${drafts.size - ratedCount} exercise(s) don't have a rating yet. Unrated exercises will be skipped and keep their current weight.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showIncompleteAlert = false
                        onComplete(drafts.toList(), startedAt)
                    },
                ) {
                    Text("Finish & Log Rated ($ratedCount)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showIncompleteAlert = false }) {
                    Text("Go Back")
                }
            },
        )
    }
}

@Composable
private fun ActiveExerciseCard(
    snapshot: ProgramSnapshot,
    draft: ActiveExerciseDraft,
    onAdjustWeight: (Double) -> Unit,
    onOpenWeightOverride: () -> Unit,
    onEditExercise: () -> Unit,
    onGo: () -> Unit,
    onSelectOutcome: (ExerciseOutcome) -> Unit,
) {
    val colors = LocalWorkoutColors.current
    val borderColor = draft.outcome?.let { outcomeTint(it).copy(alpha = 0.5f) } ?: Color.Transparent

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.cardSurface,
        border = if (draft.outcome != null) BorderStroke(1.5.dp, borderColor) else null,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val (icon, tint) = when {
                    draft.outcome != null -> Icons.Default.CheckCircle to outcomeTint(draft.outcome)
                    draft.setsCompleted -> Icons.Default.RadioButtonChecked to MaterialTheme.colorScheme.primary
                    else -> Icons.Default.RadioButtonUnchecked to MaterialTheme.colorScheme.outlineVariant
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(24.dp),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = draft.exercise.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = exerciseSubtitle(draft),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = draft.prescriptionReason.description(draft.unit),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = reasonColor(draft.prescriptionReason),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.tertiaryFill)
                        .clickable(onClick = onEditExercise),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Edit ${draft.exercise.name} settings",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Inline weight adjuster
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.tertiaryFill)
                        .clickable { onAdjustWeight(-draft.roundingIncrement) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Decrease weight",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenWeightOverride)
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = WeightFormatter.format(draft.actualWeight, draft.unit),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    if (draft.isOverridden) {
                        Text(
                            text = "Target ${WeightFormatter.format(draft.prescribedWeight, draft.unit)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Text(
                            text = "Tap to edit",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.tertiaryFill)
                        .clickable { onAdjustWeight(draft.roundingIncrement) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Increase weight",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            // Go button
            val done = draft.setsCompleted
            Surface(
                onClick = onGo,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (done) colors.tertiaryFill else MaterialTheme.colorScheme.primary,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (done) Icons.Default.Check else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = if (done) colors.green else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (done) "Sets Done · Go Again" else "Go",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (done) colors.green else Color.White,
                    )
                }
            }

            // Rating buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutcomeButton(
                    title = "Went Well",
                    icon = Icons.Default.CheckCircle,
                    tint = colors.green,
                    isSelected = draft.outcome == ExerciseOutcome.WENT_WELL,
                    onClick = { onSelectOutcome(ExerciseOutcome.WENT_WELL) },
                    modifier = Modifier.weight(1f),
                )
                OutcomeButton(
                    title = "Hold",
                    icon = Icons.Default.PauseCircle,
                    tint = colors.orange,
                    isSelected = draft.outcome == ExerciseOutcome.HOLD,
                    onClick = { onSelectOutcome(ExerciseOutcome.HOLD) },
                    modifier = Modifier.weight(1f),
                )
                OutcomeButton(
                    title = "Reduce",
                    icon = Icons.Default.ArrowCircleDown,
                    tint = colors.red,
                    isSelected = draft.outcome == ExerciseOutcome.REDUCE,
                    onClick = { onSelectOutcome(ExerciseOutcome.REDUCE) },
                    modifier = Modifier.weight(1f),
                )
            }

            draft.outcome?.let { outcome ->
                val preview = ProgressionEngine.previewNextSession(
                    state = draft.exercise.progressionState(snapshot.program),
                    actualWeight = draft.actualWeight,
                    outcome = outcome,
                    sessionDate = Instant.now(),
                )
                val tintColor = outcomeTint(outcome)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = tintColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = nextSessionPreviewText(snapshot, draft, outcome, preview),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = tintColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun OutcomeButton(
    title: String,
    icon: ImageVector,
    tint: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWorkoutColors.current
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) tint.copy(alpha = 0.15f) else colors.tertiaryFill,
        border = if (isSelected) BorderStroke(1.5.dp, tint) else null,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (isSelected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun exerciseSubtitle(draft: ActiveExerciseDraft): String {
    val warmups = draft.exercise.warmupSteps.size
    val parts = buildList {
        if (draft.exercise.setsRepsLabel.isNotBlank()) add(draft.exercise.setsRepsLabel)
        add(if (warmups == 0) "No warm-up" else "$warmups warm-up set${if (warmups == 1) "" else "s"}")
        add("Rest ${SetPlanner.formatDuration(draft.exercise.restSeconds)}")
    }
    return parts.joinToString(" · ")
}

private fun nextSessionPreviewText(
    snapshot: ProgramSnapshot,
    draft: ActiveExerciseDraft,
    outcome: ExerciseOutcome,
    preview: WeightPrescription,
): String {
    val formattedNext = WeightFormatter.format(preview.weight, draft.unit)
    return when (outcome) {
        ExerciseOutcome.REDUCE -> {
            val pct = WeightFormatter.roundHalfAwayFromZero(snapshot.program.deloadPercentage * 100.0).toInt()
            "Next workout: $formattedNext (-$pct%, then climbs again)"
        }
        ExerciseOutcome.HOLD -> "Next workout: Hold at $formattedNext"
        ExerciseOutcome.WENT_WELL -> when (draft.exercise.progressionMode) {
            ProgressionMode.EVERY_WORKOUT -> "Next workout: $formattedNext"
            ProgressionMode.EVERY_N_WEEKS -> {
                val weeks = max(1, draft.exercise.intervalWeeks)
                val label = if (weeks == 1) "1 week" else "$weeks weeks"
                val bump = WeightFormatter.format(draft.actualWeight + draft.exercise.incrementAmount, draft.unit)
                "Next: $formattedNext (increases to $bump every $label)"
            }
            ProgressionMode.MANUAL -> "Next workout: $formattedNext (manual carry-over)"
        }
    }
}
