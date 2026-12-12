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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.buttonsquared.workoutlog.core.SetPlanner
import com.buttonsquared.workoutlog.core.WeightFormatter
import com.buttonsquared.workoutlog.data.ProgramSnapshot
import com.buttonsquared.workoutlog.data.db.ExerciseEntity
import com.buttonsquared.workoutlog.data.db.WorkoutTemplateEntity
import com.buttonsquared.workoutlog.ui.components.PillBadge
import com.buttonsquared.workoutlog.ui.components.SectionHeader
import com.buttonsquared.workoutlog.ui.components.WorkoutCard
import com.buttonsquared.workoutlog.ui.theme.LocalWorkoutColors
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutTemplateEditorScreen(
    snapshot: ProgramSnapshot,
    template: WorkoutTemplateEntity,
    onRenameTemplate: (String) -> Unit,
    onAssignExercise: (String) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onReorderEntries: (List<String>) -> Unit,
    onCreateExercise: () -> Unit,
    onEditExercise: (ExerciseEntity) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalWorkoutColors.current
    var nameText by remember(template.id, template.name) { mutableStateOf(template.name) }
    var isReordering by remember { mutableStateOf(false) }
    var showAddExistingSheet by remember { mutableStateOf(false) }

    val entries = snapshot.entriesForTemplate(template.id)
    val availableExercises = snapshot.orderedExercises.filter { !snapshot.templateContains(template.id, it.id) }

    Scaffold(
        containerColor = colors.groupedBackground,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(nameText.ifBlank { template.name }, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (entries.size > 1 || isReordering) {
                        TextButton(onClick = { isReordering = !isReordering }) {
                            Text(
                                text = if (isReordering) "Done" else "Reorder",
                                fontWeight = if (isReordering) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.groupedBackground,
                ),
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
            item(key = "name") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Workout Day Name", modifier = Modifier.padding(start = 6.dp))
                    WorkoutCard {
                        OutlinedTextField(
                            value = nameText,
                            onValueChange = {
                                nameText = it
                                onRenameTemplate(it)
                            },
                            placeholder = { Text("Workout Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item(key = "exercises") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionHeader("Exercises", modifier = Modifier.weight(1f))
                        if (entries.size > 1 || isReordering) {
                            Text(
                                text = if (isReordering) "Done" else "Reorder",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { isReordering = !isReordering },
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.cardSurface,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            if (entries.isEmpty()) {
                                Text(
                                    text = "No exercises on ${template.name} yet. Add an existing exercise or create a new one below.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 14.dp),
                                )
                                HorizontalDivider()
                            } else {
                                entries.forEachIndexed { idx, (entry, exercise) ->
                                    val prescription = snapshot.prescription(exercise, on = Instant.now())
                                    val unit = exercise.effectiveUnit(snapshot.program)
                                    val assignedCount = snapshot.templatesForExercise(exercise.id).size

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !isReordering) { onEditExercise(exercise) }
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(
                                                text = exercise.name,
                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                            )
                                            Text(
                                                text = templateExerciseDetail(snapshot, exercise),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (assignedCount > 1) {
                                                PillBadge(
                                                    text = if (snapshot.isAssignedToAllDays(exercise.id)) {
                                                        "Every Day"
                                                    } else {
                                                        "Shared · $assignedCount days"
                                                    },
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }

                                        if (isReordering) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = {
                                                        if (idx > 0) {
                                                            val ids = entries.map { it.first.id }.toMutableList()
                                                            val item = ids.removeAt(idx)
                                                            ids.add(idx - 1, item)
                                                            onReorderEntries(ids)
                                                        }
                                                    },
                                                    enabled = idx > 0,
                                                    modifier = Modifier.size(32.dp),
                                                ) {
                                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(
                                                    onClick = {
                                                        if (idx < entries.lastIndex) {
                                                            val ids = entries.map { it.first.id }.toMutableList()
                                                            val item = ids.removeAt(idx)
                                                            ids.add(idx + 1, item)
                                                            onReorderEntries(ids)
                                                        }
                                                    },
                                                    enabled = idx < entries.lastIndex,
                                                    modifier = Modifier.size(32.dp),
                                                ) {
                                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(
                                                    onClick = { onRemoveEntry(entry.id) },
                                                    modifier = Modifier.size(32.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Default.Close,
                                                        contentDescription = "Remove from day",
                                                        tint = colors.red,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        } else {
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = WeightFormatter.format(prescription.weight, unit),
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                )
                                                Text(
                                                    text = "Next target",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.outlineVariant,
                                            )
                                        }
                                    }
                                    HorizontalDivider()
                                }
                            }

                            if (availableExercises.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showAddExistingSheet = true }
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
                                        text = "Add Existing Exercise",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onCreateExercise)
                                        .padding(vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        Icons.Default.EditNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "Create New Exercise",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onCreateExercise)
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
                                        text = "Add Exercise",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Tap Reorder to change the order or remove an exercise from ${template.name}. Removing an exercise here only takes it off ${template.name} — it stays in your program and on any other days.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }

    if (showAddExistingSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddExistingSheet = false },
            containerColor = colors.groupedBackground,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Add to ${template.name}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { showAddExistingSheet = false }) {
                        Text("Done", fontWeight = FontWeight.SemiBold)
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.cardSurface,
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        if (availableExercises.isEmpty()) {
                            Row(
                                modifier = Modifier.padding(vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = colors.green)
                                Text(
                                    text = "Every exercise in your program is already on ${template.name}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            availableExercises.forEachIndexed { idx, exercise ->
                                val prescription = snapshot.prescription(exercise, on = Instant.now())
                                val unit = exercise.effectiveUnit(snapshot.program)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onAssignExercise(exercise.id) }
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        Icons.Default.AddCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = exercise.name,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                exercise.setsRepsLabel.takeIf { it.isNotBlank() },
                                                snapshot.ruleSummary(exercise),
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = WeightFormatter.format(prescription.weight, unit),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                    )
                                }
                                if (idx < availableExercises.lastIndex) {
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private fun templateExerciseDetail(snapshot: ProgramSnapshot, exercise: ExerciseEntity): String {
    val parts = buildList {
        if (exercise.setsRepsLabel.isNotBlank()) add(exercise.setsRepsLabel)
        add(snapshot.ruleSummary(exercise))
        val warmups = exercise.warmupSteps.size
        if (warmups > 0) add("$warmups warm-up${if (warmups == 1) "" else "s"}")
        add("Rest ${SetPlanner.formatDuration(exercise.restSeconds)}")
    }
    return parts.joinToString(" · ")
}
