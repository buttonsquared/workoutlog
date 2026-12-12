package com.buttonsquared.workoutlog.ui.program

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.buttonsquared.workoutlog.core.ProgressionMode
import com.buttonsquared.workoutlog.core.SetPlanner
import com.buttonsquared.workoutlog.core.WarmupStep
import com.buttonsquared.workoutlog.core.WeightFormatter
import com.buttonsquared.workoutlog.core.WeightUnit
import com.buttonsquared.workoutlog.data.ProgramSnapshot
import com.buttonsquared.workoutlog.data.db.ExerciseEntity
import com.buttonsquared.workoutlog.data.db.WorkoutTemplateEntity
import com.buttonsquared.workoutlog.ui.components.SectionHeader
import com.buttonsquared.workoutlog.ui.theme.LocalWorkoutColors
import kotlin.math.max
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseEditorScreen(
    snapshot: ProgramSnapshot,
    defaultTemplate: WorkoutTemplateEntity? = null,
    exercise: ExerciseEntity? = null,
    onSave: (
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
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalWorkoutColors.current
    val isEditing = exercise != null

    var name by remember(exercise?.id) { mutableStateOf(exercise?.name ?: "") }
    var setsRepsLabel by remember(exercise?.id) { mutableStateOf(exercise?.setsRepsLabel ?: "3×5") }
    var weightText by remember(exercise?.id) {
        val displayWeight = exercise?.lastPerformedWeight ?: exercise?.startingWeight ?: 45.0
        mutableStateOf(WeightFormatter.format(displayWeight))
    }
    var progressionMode by remember(exercise?.id) {
        mutableStateOf(exercise?.progressionMode ?: ProgressionMode.EVERY_WORKOUT)
    }
    var incrementText by remember(exercise?.id) {
        val inc = exercise?.incrementAmount ?: snapshot.program.defaultWeightUnit.defaultIncrement
        mutableStateOf(WeightFormatter.format(inc))
    }
    var intervalWeeks by remember(exercise?.id) {
        mutableIntStateOf(max(1, exercise?.intervalWeeks ?: 1))
    }
    var selectedTemplateIds by remember(exercise?.id, defaultTemplate?.id) {
        val initial = when {
            exercise != null -> snapshot.assignedTemplateIds(exercise.id)
            defaultTemplate != null -> setOf(defaultTemplate.id)
            else -> emptySet()
        }
        mutableStateOf(initial)
    }
    var useCustomUnit by remember(exercise?.id) { mutableStateOf(exercise?.weightUnitOverride != null) }
    var customUnit by remember(exercise?.id) {
        mutableStateOf(exercise?.weightUnitOverride ?: snapshot.program.defaultWeightUnit)
    }
    var useCustomRounding by remember(exercise?.id) { mutableStateOf(exercise?.roundingIncrementOverride != null) }
    var customRounding by remember(exercise?.id) {
        mutableStateOf(exercise?.roundingIncrementOverride ?: snapshot.program.defaultRoundingIncrement)
    }
    val warmups = remember(exercise?.id) {
        mutableStateListOf<WarmupStep>().apply {
            addAll(exercise?.warmupSteps.orEmpty())
        }
    }
    var warmupRestSeconds by remember(exercise?.id) {
        mutableIntStateOf(exercise?.warmupRestSeconds ?: SetPlanner.DEFAULT_REST_SECONDS)
    }
    var restSeconds by remember(exercise?.id) {
        mutableIntStateOf(exercise?.restSeconds ?: SetPlanner.DEFAULT_REST_SECONDS)
    }

    val effectiveUnit = if (useCustomUnit) customUnit else snapshot.program.defaultWeightUnit
    val effectiveRounding = if (useCustomRounding) customRounding else snapshot.program.defaultRoundingIncrement
    val parsedWeight = max(0.0, weightText.replace(',', '.').toDoubleOrNull() ?: 0.0)
    val canSave = name.trim().isNotEmpty()

    val orderedTemplates = snapshot.orderedTemplates
    val allTemplateIds = orderedTemplates.map { it.id }.toSet()
    val allTemplatesSelected = allTemplateIds.isNotEmpty() && selectedTemplateIds.containsAll(allTemplateIds)

    Scaffold(
        containerColor = colors.groupedBackground,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (isEditing) "Edit Exercise" else "Add Exercise", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                },
                actions = {
                    TextButton(
                        enabled = canSave,
                        onClick = {
                            val parsedInc = max(0.0, incrementText.replace(',', '.').toDoubleOrNull() ?: 5.0)
                            onSave(
                                exercise?.id,
                                name.trim(),
                                setsRepsLabel.trim(),
                                parsedWeight,
                                progressionMode,
                                parsedInc,
                                max(1, intervalWeeks),
                                if (useCustomUnit) customUnit else null,
                                if (useCustomRounding) customRounding else null,
                                warmups.toList(),
                                warmupRestSeconds,
                                restSeconds,
                                selectedTemplateIds,
                            )
                            onDismiss()
                        },
                    ) {
                        Text("Save", fontWeight = FontWeight.SemiBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.groupedBackground),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Section 1: Exercise Details
            item(key = "details") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Exercise Details", modifier = Modifier.padding(start = 6.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.cardSurface,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Exercise Name (e.g., Squat)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = setsRepsLabel,
                                onValueChange = { setsRepsLabel = it },
                                label = { Text("Sets × Reps (e.g., 3×5)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (exercise?.lastPerformedWeight == null) "Starting Weight" else "Current Weight",
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = weightText,
                                    onValueChange = { weightText = it },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.End),
                                    modifier = Modifier.width(100.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(effectiveUnit.displayName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Section 2: Weight Progression Rule
            item(key = "progression") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Weight Progression Rule", modifier = Modifier.padding(start = 6.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.cardSurface,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            EditorPickerRow(
                                label = "Progression",
                                valueText = progressionMode.displayName,
                                options = ProgressionMode.entries.map { it to it.displayName },
                                onSelect = { progressionMode = it },
                            )

                            if (progressionMode != ProgressionMode.MANUAL) {
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Increase By", modifier = Modifier.weight(1f))
                                    OutlinedTextField(
                                        value = incrementText,
                                        onValueChange = { incrementText = it },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.End),
                                        modifier = Modifier.width(88.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(effectiveUnit.displayName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            if (progressionMode == ProgressionMode.EVERY_N_WEEKS) {
                                HorizontalDivider()
                                StepperRow(
                                    label = "Every",
                                    valueText = if (intervalWeeks == 1) "1 week" else "$intervalWeeks weeks",
                                    canDecrement = intervalWeeks > 1,
                                    canIncrement = intervalWeeks < 12,
                                    onDecrement = { intervalWeeks = max(1, intervalWeeks - 1) },
                                    onIncrement = { intervalWeeks = min(12, intervalWeeks + 1) },
                                )
                            }
                        }
                    }
                    Text(
                        text = when (progressionMode) {
                            ProgressionMode.EVERY_WORKOUT ->
                                "Weight increases automatically after each workout rated 'Went Well'. Rating 'Hold' keeps the weight; 'Reduce' drops 10% and climbs again."
                            ProgressionMode.EVERY_N_WEEKS -> {
                                val label = if (intervalWeeks == 1) "1 week" else "$intervalWeeks weeks"
                                "Weight increases once at least $label have passed since the last weight change and the latest session went well. 'Hold' or 'Reduce' resets the timer."
                            }
                            ProgressionMode.MANUAL ->
                                "Weight carries over from your previous session. Override it in the gym whenever you're ready to move up."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }

            // Section 3: Warm-up
            item(key = "warmups") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Warm-up", modifier = Modifier.padding(start = 6.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.cardSurface,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            if (warmups.isEmpty()) {
                                Text(
                                    text = "No warm-up. You'll go straight to your working sets.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                )
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            warmups.addAll(
                                                listOf(
                                                    WarmupStep(load = WarmupStep.Load.Bar, reps = 10),
                                                    WarmupStep(load = WarmupStep.Load.Percent(0.5), reps = 5),
                                                    WarmupStep(load = WarmupStep.Load.Percent(0.75), reps = 3),
                                                ),
                                            )
                                        }
                                        .padding(vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        Icons.Default.AutoFixHigh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "Use Bar ×10, 50% ×5, 75% ×3",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                HorizontalDivider()
                            } else {
                                warmups.forEachIndexed { idx, step ->
                                    WarmupEditorRow(
                                        index = idx,
                                        step = step,
                                        workingWeight = parsedWeight,
                                        barWeight = snapshot.program.barWeight,
                                        roundingIncrement = effectiveRounding,
                                        onChange = { warmups[idx] = it },
                                        onDelete = { warmups.removeAt(idx) },
                                    )
                                    HorizontalDivider()
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val lastPct = (warmups.lastOrNull()?.load as? WarmupStep.Load.Percent)?.fraction ?: 0.25
                                        val next = if (warmups.isEmpty()) {
                                            WarmupStep(load = WarmupStep.Load.Bar, reps = 10)
                                        } else {
                                            WarmupStep(
                                                load = WarmupStep.Load.Percent(min(0.95, lastPct + 0.25)),
                                                reps = 3,
                                            )
                                        }
                                        warmups.add(next)
                                    }
                                    .padding(vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.Default.AddCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Add Warm-up Set",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            if (warmups.isNotEmpty()) {
                                HorizontalDivider()
                                val plan = SetPlanner.plan(
                                    warmups = warmups,
                                    setsRepsLabel = setsRepsLabel,
                                    workingWeight = parsedWeight,
                                    barWeight = snapshot.program.barWeight,
                                    roundingIncrement = effectiveRounding,
                                    warmupRestSeconds = warmupRestSeconds,
                                    workingRestSeconds = restSeconds,
                                )
                                Column(modifier = Modifier.padding(vertical = 12.dp)) {
                                    SectionHeader(
                                        title = "At ${WeightFormatter.format(parsedWeight, effectiveUnit)}",
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                    plan.forEachIndexed { idx, set ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = if (set.isWarmup) colors.orange else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = if (set.isWarmup) "Warm-up · ${set.loadLabel}" else "Working set",
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = "${WeightFormatter.format(set.weight)} × ${set.reps?.toString() ?: set.repsText.orEmpty()}",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (idx < plan.lastIndex) {
                                            HorizontalDivider(modifier = Modifier.padding(start = 26.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (warmups.isNotEmpty()) {
                        Text(
                            text = "Bar weight is ${WeightFormatter.format(snapshot.program.barWeight, snapshot.program.defaultWeightUnit)} (change in Program › Defaults).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }
            }

            // Section 4: Rest Timer
            item(key = "rest") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Rest Timer", modifier = Modifier.padding(start = 6.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.cardSurface,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            if (warmups.isNotEmpty()) {
                                RestStepperRow(
                                    title = "Between Warm-up Sets",
                                    tint = colors.orange,
                                    seconds = warmupRestSeconds,
                                    onChange = { warmupRestSeconds = it },
                                )
                                HorizontalDivider()
                            }
                            RestStepperRow(
                                title = "Between Working Sets",
                                tint = MaterialTheme.colorScheme.primary,
                                seconds = restSeconds,
                                onChange = { restSeconds = it },
                            )
                        }
                    }
                    Text(
                        text = "After you tap Done on a set, a timer starts and an alarm sounds when it's done, even if you're in another app. Default is 3:00.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }

            // Section 5: Workout Days
            item(key = "days") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Workout Days", modifier = Modifier.padding(start = 6.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.cardSurface,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            if (orderedTemplates.isEmpty()) {
                                Text(
                                    text = "Add workout days (e.g., Day A, Day B) in the Program tab to assign this exercise.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                )
                            } else {
                                if (orderedTemplates.size >= 2) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Every Workout Day", modifier = Modifier.weight(1f))
                                        Switch(
                                            checked = allTemplatesSelected,
                                            onCheckedChange = { checked ->
                                                selectedTemplateIds = if (checked) allTemplateIds else emptySet()
                                            },
                                        )
                                    }
                                    HorizontalDivider()
                                }
                                orderedTemplates.forEachIndexed { idx, day ->
                                    val isSelected = day.id in selectedTemplateIds
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedTemplateIds = if (isSelected) {
                                                    selectedTemplateIds - day.id
                                                } else {
                                                    selectedTemplateIds + day.id
                                                }
                                            }
                                            .padding(vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(day.name, modifier = Modifier.weight(1f))
                                        Icon(
                                            imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (idx < orderedTemplates.lastIndex) {
                                        HorizontalDivider()
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = "Weight and progression are shared across every day you select. Completing this exercise on one day updates its weight for the next day you do it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }

            // Section 6: Optional Overrides
            item(key = "overrides") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Optional Overrides", modifier = Modifier.padding(start = 6.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.cardSurface,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Custom Unit", modifier = Modifier.weight(1f))
                                Switch(checked = useCustomUnit, onCheckedChange = { useCustomUnit = it })
                            }
                            if (useCustomUnit) {
                                HorizontalDivider()
                                EditorPickerRow(
                                    label = "Unit",
                                    valueText = customUnit.displayName,
                                    options = WeightUnit.entries.map { it to it.displayName },
                                    onSelect = { customUnit = it },
                                )
                            }
                            HorizontalDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Custom Rounding", modifier = Modifier.weight(1f))
                                Switch(checked = useCustomRounding, onCheckedChange = { useCustomRounding = it })
                            }
                            if (useCustomRounding) {
                                HorizontalDivider()
                                EditorPickerRow(
                                    label = "Rounding",
                                    valueText = "Nearest ${WeightFormatter.format(customRounding)} ${effectiveUnit.displayName}",
                                    options = listOf(5.0, 2.5, 1.0).map { inc ->
                                        inc to "Nearest ${WeightFormatter.format(inc)} ${effectiveUnit.displayName}"
                                    },
                                    onSelect = { customRounding = it },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WarmupEditorRow(
    index: Int,
    step: WarmupStep,
    workingWeight: Double,
    barWeight: Double,
    roundingIncrement: Double,
    onChange: (WarmupStep) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalWorkoutColors.current
    val isBar = step.load is WarmupStep.Load.Bar
    val pctInt = (step.load as? WarmupStep.Load.Percent)?.let {
        WeightFormatter.roundHalfAwayFromZero(it.fraction * 100.0).toInt()
    } ?: 50
    val computedWeight = SetPlanner.warmupWeight(
        load = step.load,
        workingWeight = workingWeight,
        barWeight = barWeight,
        roundingIncrement = roundingIncrement,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(colors.orange.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.orange,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                SectionHeader("Warm-up ${index + 1}", color = colors.orange)
                Text(
                    text = if (isBar) "Empty bar" else "$pctInt% of working",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = "${WeightFormatter.format(computedWeight)} × ${step.reps}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Delete warm-up",
                    tint = colors.red,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = isBar,
                onClick = { onChange(step.copy(load = WarmupStep.Load.Bar)) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            ) {
                Text("Empty Bar")
            }
            SegmentedButton(
                selected = !isBar,
                onClick = { onChange(step.copy(load = WarmupStep.Load.Percent(0.5))) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            ) {
                Text("% of Working")
            }
        }

        if (!isBar) {
            StepperRow(
                label = "$pctInt% of working weight",
                valueText = "$pctInt%",
                canDecrement = pctInt > 5,
                canIncrement = pctInt < 100,
                onDecrement = {
                    val next = max(5, pctInt - 5)
                    onChange(step.copy(load = WarmupStep.Load.Percent(next / 100.0)))
                },
                onIncrement = {
                    val next = min(100, pctInt + 5)
                    onChange(step.copy(load = WarmupStep.Load.Percent(next / 100.0)))
                },
            )
        }

        StepperRow(
            label = "${step.reps} reps",
            valueText = "${step.reps}",
            canDecrement = step.reps > 1,
            canIncrement = step.reps < 30,
            onDecrement = { onChange(step.copy(reps = max(1, step.reps - 1))) },
            onIncrement = { onChange(step.copy(reps = min(30, step.reps + 1))) },
        )
    }
}

@Composable
private fun RestStepperRow(
    title: String,
    tint: Color,
    seconds: Int,
    onChange: (Int) -> Unit,
) {
    val colors = LocalWorkoutColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.Timer,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = SetPlanner.formatDuration(seconds),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.tertiaryFill)
                    .clickable(enabled = seconds > 0) { onChange(max(0, seconds - 15)) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease rest", modifier = Modifier.size(18.dp))
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.tertiaryFill)
                    .clickable(enabled = seconds < 900) { onChange(min(900, seconds + 15)) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase rest", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    valueText: String,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val colors = LocalWorkoutColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            text = valueText,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.tertiaryFill)
                .clickable(enabled = canDecrement, onClick = onDecrement),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Remove, contentDescription = "Decrease", modifier = Modifier.size(16.dp))
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.tertiaryFill)
                .clickable(enabled = canIncrement, onClick = onIncrement),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Add, contentDescription = "Increase", modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun <T> EditorPickerRow(
    label: String,
    valueText: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true }
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, modifier = Modifier.weight(1f))
            Text(
                text = valueText,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { (value, title) ->
                DropdownMenuItem(
                    text = { Text(title) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}
