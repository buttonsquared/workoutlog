package com.buttonsquared.workoutlog.ui.program

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.buttonsquared.workoutlog.BuildConfig
import com.buttonsquared.workoutlog.core.ScheduleEngine
import com.buttonsquared.workoutlog.core.SetPlanner
import com.buttonsquared.workoutlog.core.Weekday
import com.buttonsquared.workoutlog.core.WeightFormatter
import com.buttonsquared.workoutlog.core.WeightUnit
import com.buttonsquared.workoutlog.data.ProgramSnapshot
import com.buttonsquared.workoutlog.data.db.ExerciseEntity
import com.buttonsquared.workoutlog.data.db.WorkoutTemplateEntity
import com.buttonsquared.workoutlog.ui.components.PillBadge
import com.buttonsquared.workoutlog.ui.components.SectionHeader
import com.buttonsquared.workoutlog.ui.components.WeekdayPickerRow
import com.buttonsquared.workoutlog.ui.components.WorkoutCard
import com.buttonsquared.workoutlog.ui.theme.LocalWorkoutColors
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProgramScreen(
    snapshot: ProgramSnapshot,
    onToggleWeekday: (Weekday) -> Unit,
    onSetNextTemplate: (Int) -> Unit,
    onOpenTemplate: (WorkoutTemplateEntity) -> Unit,
    onAddTemplate: (String) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onReorderTemplates: (List<String>) -> Unit,
    onAddExercise: () -> Unit,
    onEditExercise: (ExerciseEntity) -> Unit,
    onDeleteExercise: (String) -> Unit,
    onReorderExercises: (List<String>) -> Unit,
    onUpdateDefaults: (WeightUnit?, Double?, Double?, Double?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = LocalWorkoutColors.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var isReordering by remember { mutableStateOf(false) }
    var showAddDayDialog by remember { mutableStateOf(false) }
    var newDayName by remember { mutableStateOf("") }
    var barWeightText by remember(snapshot.program.barWeight) {
        mutableStateOf(WeightFormatter.format(snapshot.program.barWeight))
    }

    val orderedTemplates = snapshot.orderedTemplates
    val orderedExercises = snapshot.orderedExercises
    val nextIndex = ScheduleEngine.normalizedIndex(snapshot.program.nextTemplateIndex, orderedTemplates.size)

    fun nextDefaultDayName(): String {
        val letters = listOf("A", "B", "C", "D", "E", "F")
        val count = orderedTemplates.size
        return if (count < letters.size) "Day ${letters[count]}" else "Day ${count + 1}"
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = colors.groupedBackground,
        topBar = {
            LargeTopAppBar(
                title = { Text("Program", fontWeight = FontWeight.Bold) },
                actions = {
                    TextButton(onClick = { isReordering = !isReordering }) {
                        Text(
                            text = if (isReordering) "Done" else "Reorder",
                            fontWeight = if (isReordering) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.groupedBackground,
                    scrolledContainerColor = colors.groupedBackground,
                ),
                scrollBehavior = scrollBehavior,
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
            // Section 1: Workout Days of Week
            item(key = "weekdays") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Workout Days of Week", modifier = Modifier.padding(start = 6.dp))
                    WorkoutCard {
                        WeekdayPickerRow(
                            selectedDays = snapshot.program.scheduledWeekdays,
                            onToggleDay = onToggleWeekday,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = snapshot.program.formattedScheduleSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "If you miss a scheduled day, your rotation won't skip ahead — it carries over to the next workout day.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }

            // Section 2: Rotation Order
            item(key = "rotation") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Rotation Order", modifier = Modifier.padding(start = 6.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.cardSurface,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            orderedTemplates.forEachIndexed { index, template ->
                                val isNext = index == nextIndex
                                val summary = snapshot.exercisesForTemplate(template.id)
                                    .takeIf { it.isNotEmpty() }
                                    ?.joinToString(" · ") { it.name }
                                    ?: "No exercises yet"

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !isReordering) { onOpenTemplate(template) }
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isNext) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        modifier = Modifier.size(20.dp),
                                    )

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = template.name,
                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                            )
                                            if (isNext) {
                                                PillBadge(
                                                    text = "Next Up",
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                        Text(
                                            text = summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    if (isReordering) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    if (index > 0) {
                                                        val ids = orderedTemplates.map { it.id }.toMutableList()
                                                        val item = ids.removeAt(index)
                                                        ids.add(index - 1, item)
                                                        onReorderTemplates(ids)
                                                    }
                                                },
                                                enabled = index > 0,
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (index < orderedTemplates.lastIndex) {
                                                        val ids = orderedTemplates.map { it.id }.toMutableList()
                                                        val item = ids.removeAt(index)
                                                        ids.add(index + 1, item)
                                                        onReorderTemplates(ids)
                                                    }
                                                },
                                                enabled = index < orderedTemplates.lastIndex,
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = { onDeleteTemplate(template.id) },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(
                                                    Icons.Default.DeleteOutline,
                                                    contentDescription = "Delete day",
                                                    tint = colors.red,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    } else {
                                        if (!isNext) {
                                            TextButton(
                                                onClick = { onSetNextTemplate(index) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            ) {
                                                Text("Set Next", style = MaterialTheme.typography.labelMedium)
                                            }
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

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        newDayName = nextDefaultDayName()
                                        showAddDayDialog = true
                                    }
                                    .padding(vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Add Workout Day",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    Text(
                        text = "Workouts alternate in this order. Tap a day to arrange its exercises, or tap Set Next to jump to it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }

            // Section 3: Exercises
            item(key = "exercises") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionHeader("Exercises", modifier = Modifier.weight(1f))
                        if (orderedExercises.size > 1 || isReordering) {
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
                            if (orderedExercises.isEmpty()) {
                                Text(
                                    text = "No exercises yet. Add an exercise to configure its progression and assign it to workout days.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 14.dp),
                                )
                                HorizontalDivider()
                            } else {
                                orderedExercises.forEachIndexed { index, exercise ->
                                    val prescription = snapshot.prescription(exercise, on = Instant.now())
                                    val unit = exercise.effectiveUnit(snapshot.program)
                                    val assigned = snapshot.templatesForExercise(exercise.id)

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !isReordering) { onEditExercise(exercise) }
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = exercise.name,
                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                            )
                                            Text(
                                                text = exerciseDetail(snapshot, exercise),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                when {
                                                    assigned.isEmpty() -> {
                                                        PillBadge(text = "Not assigned to a day", color = colors.orange)
                                                    }
                                                    snapshot.isAssignedToAllDays(exercise.id) -> {
                                                        PillBadge(text = "Every Day", color = MaterialTheme.colorScheme.primary)
                                                        Text(
                                                            text = assigned.joinToString(" · ") { it.name },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.align(Alignment.CenterVertically),
                                                        )
                                                    }
                                                    else -> {
                                                        assigned.forEach { day ->
                                                            PillBadge(
                                                                text = day.name,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                backgroundColor = colors.tertiaryFill,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        if (isReordering) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = {
                                                        if (index > 0) {
                                                            val ids = orderedExercises.map { it.id }.toMutableList()
                                                            val item = ids.removeAt(index)
                                                            ids.add(index - 1, item)
                                                            onReorderExercises(ids)
                                                        }
                                                    },
                                                    enabled = index > 0,
                                                    modifier = Modifier.size(32.dp),
                                                ) {
                                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(
                                                    onClick = {
                                                        if (index < orderedExercises.lastIndex) {
                                                            val ids = orderedExercises.map { it.id }.toMutableList()
                                                            val item = ids.removeAt(index)
                                                            ids.add(index + 1, item)
                                                            onReorderExercises(ids)
                                                        }
                                                    },
                                                    enabled = index < orderedExercises.lastIndex,
                                                    modifier = Modifier.size(32.dp),
                                                ) {
                                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(
                                                    onClick = { onDeleteExercise(exercise.id) },
                                                    modifier = Modifier.size(32.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Default.DeleteOutline,
                                                        contentDescription = "Delete exercise",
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

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onAddExercise)
                                    .padding(vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddCircle,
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
                    Text(
                        text = "Set up each exercise and its weight progression here, then assign it to one or more workout days. Tap Reorder to sort or delete.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }

            // Section 4: Defaults
            item(key = "defaults") {
                val unit = snapshot.program.defaultWeightUnit
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Defaults", modifier = Modifier.padding(start = 6.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.cardSurface,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            PickerRow(
                                label = "Default Unit",
                                valueText = unit.displayName,
                                options = WeightUnit.entries.map { it to it.displayName },
                                onSelect = { onUpdateDefaults(it, null, null, null) },
                            )
                            HorizontalDivider()
                            PickerRow(
                                label = "Default Rounding",
                                valueText = "Nearest ${WeightFormatter.format(snapshot.program.defaultRoundingIncrement)} ${unit.displayName}",
                                options = listOf(5.0, 2.5, 1.0).map { inc ->
                                    inc to "Nearest ${WeightFormatter.format(inc)} ${unit.displayName}"
                                },
                                onSelect = { onUpdateDefaults(null, it, null, null) },
                            )
                            HorizontalDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Bar Weight", modifier = Modifier.weight(1f))
                                OutlinedTextField(
                                    value = barWeightText,
                                    onValueChange = { newText ->
                                        barWeightText = newText
                                        newText.replace(',', '.').toDoubleOrNull()?.let { parsed ->
                                            if (parsed >= 0.0) onUpdateDefaults(null, null, parsed, null)
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.End),
                                    modifier = Modifier.width(84.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = unit.displayName,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HorizontalDivider()
                            PickerRow(
                                label = "Reduce Deload",
                                valueText = "${WeightFormatter.roundHalfAwayFromZero(snapshot.program.deloadPercentage * 100.0).toInt()}%",
                                options = listOf(0.05, 0.10, 0.15, 0.20).map { pct ->
                                    pct to "${WeightFormatter.roundHalfAwayFromZero(pct * 100.0).toInt()}%"
                                },
                                onSelect = { onUpdateDefaults(null, null, null, it) },
                            )
                        }
                    }
                }
            }

            // Section 5: About
            item(key = "about") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("About", modifier = Modifier.padding(start = 6.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = colors.cardSurface,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val intent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://buttonsquared.github.io/workoutlog/support.html"),
                                        )
                                        context.startActivity(intent)
                                    }
                                    .padding(vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null)
                                Text("Support & FAQ", modifier = Modifier.weight(1f))
                                Icon(
                                    Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            HorizontalDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val intent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://buttonsquared.github.io/workoutlog/privacy.html"),
                                        )
                                        context.startActivity(intent)
                                    }
                                    .padding(vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.Default.PrivacyTip, contentDescription = null)
                                Text("Privacy Policy", modifier = Modifier.weight(1f))
                                Icon(
                                    Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            HorizontalDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Version", modifier = Modifier.weight(1f))
                                Text(
                                    text = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDayDialog) {
        AlertDialog(
            onDismissRequest = { showAddDayDialog = false },
            title = { Text("New Workout Day") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter a name for the new workout day in your rotation.")
                    OutlinedTextField(
                        value = newDayName,
                        onValueChange = { newDayName = it },
                        placeholder = { Text("e.g., Day C or Pull Day") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newDayName.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddTemplate(trimmed)
                        }
                        showAddDayDialog = false
                    },
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDayDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun <T> PickerRow(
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

private fun exerciseDetail(snapshot: ProgramSnapshot, exercise: ExerciseEntity): String {
    val parts = buildList {
        if (exercise.setsRepsLabel.isNotBlank()) add(exercise.setsRepsLabel)
        add(snapshot.ruleSummary(exercise))
        val warmups = exercise.warmupSteps.size
        if (warmups > 0) add("$warmups warm-up${if (warmups == 1) "" else "s"}")
        add("Rest ${SetPlanner.formatDuration(exercise.restSeconds)}")
    }
    return parts.joinToString(" · ")
}
