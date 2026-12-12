package com.buttonsquared.workoutlog.ui.today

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buttonsquared.workoutlog.core.ScheduleEngine
import com.buttonsquared.workoutlog.core.ScheduledWorkoutSlot
import com.buttonsquared.workoutlog.core.WeightFormatter
import com.buttonsquared.workoutlog.data.ProgramSnapshot
import com.buttonsquared.workoutlog.data.WorkoutSessionWithEntries
import com.buttonsquared.workoutlog.data.db.WorkoutTemplateEntity
import com.buttonsquared.workoutlog.ui.components.SectionHeader
import com.buttonsquared.workoutlog.ui.components.WorkoutCard
import com.buttonsquared.workoutlog.ui.components.reasonColor
import com.buttonsquared.workoutlog.ui.theme.LocalWorkoutColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortDayFormatter = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
private val shortDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
private val wideDateFormatter = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())
private val sessionDateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    snapshot: ProgramSnapshot,
    sessions: List<WorkoutSessionWithEntries>,
    onStartWorkout: (WorkoutTemplateEntity) -> Unit,
    onSwitchNextTemplate: (Int) -> Unit,
    onOpenProgramTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWorkoutColors.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val referenceDate = remember(sessions.size, snapshot.program.nextTemplateIndex) { Instant.now() }
    val zoneId = ZoneId.systemDefault()
    val todayDate = referenceDate.atZone(zoneId).toLocalDate()
    val lastCompletedDate = sessions.firstOrNull()?.session?.completedAt
    val completedToday = lastCompletedDate?.atZone(zoneId)?.toLocalDate() == todayDate

    val missedDate = if (completedToday) {
        null
    } else {
        ScheduleEngine.mostRecentMissedScheduledDate(
            scheduledWeekdays = snapshot.program.scheduledWeekdays,
            lastCompletedSessionDate = lastCompletedDate,
            programStartDate = snapshot.program.createdAt,
            asOf = referenceDate,
            zoneId = zoneId,
        )
    }

    val upcomingSlots = ScheduleEngine.upcomingWorkouts(
        templates = snapshot.orderedTemplates.map { it.summary },
        scheduledWeekdays = snapshot.program.scheduledWeekdays,
        nextTemplateIndex = snapshot.program.nextTemplateIndex,
        lastCompletedSessionDate = lastCompletedDate,
        programStartDate = snapshot.program.createdAt,
        from = referenceDate,
        count = 5,
        zoneId = zoneId,
    )

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = colors.groupedBackground,
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = "Rock Hard!",
                        fontWeight = FontWeight.Bold,
                    )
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
            item(key = "next_workout") {
                val nextTemplate = snapshot.nextTemplate
                if (nextTemplate != null) {
                    NextWorkoutCard(
                        snapshot = snapshot,
                        template = nextTemplate,
                        nextSlot = upcomingSlots.firstOrNull(),
                        completedToday = completedToday,
                        missedDate = missedDate,
                        referenceDate = referenceDate,
                        onStartWorkout = { onStartWorkout(nextTemplate) },
                        onSwitchNextTemplate = onSwitchNextTemplate,
                        onOpenProgramTab = onOpenProgramTab,
                    )
                } else {
                    EmptyTemplatesCard(onOpenProgramTab = onOpenProgramTab)
                }
            }

            item(key = "upcoming_schedule") {
                UpcomingScheduleCard(
                    scheduleSummary = snapshot.program.formattedScheduleSummary,
                    upcomingSlots = upcomingSlots,
                )
            }

            sessions.firstOrNull()?.let { recent ->
                item(key = "last_completed") {
                    LastWorkoutCard(sessionWithEntries = recent, zoneId = zoneId)
                }
            }
        }
    }
}

@Composable
private fun NextWorkoutCard(
    snapshot: ProgramSnapshot,
    template: WorkoutTemplateEntity,
    nextSlot: ScheduledWorkoutSlot?,
    completedToday: Boolean,
    missedDate: LocalDate?,
    referenceDate: Instant,
    onStartWorkout: () -> Unit,
    onSwitchNextTemplate: (Int) -> Unit,
    onOpenProgramTab: () -> Unit,
) {
    val colors = LocalWorkoutColors.current
    val exercises = snapshot.exercisesForTemplate(template.id)
    var showSwitchMenu by remember { mutableStateOf(false) }

    WorkoutCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SectionHeader(
                    title = if (completedToday) "Up Next" else "Next Workout",
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = template.name,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )

                if (missedDate != null) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.orange.copy(alpha = 0.14f))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = null,
                            tint = colors.orange,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Carried over from ${missedDate.format(shortDayFormatter)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.orange,
                        )
                    }
                }

                when {
                    completedToday -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Workout logged today",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = colors.green,
                            )
                        }
                    }

                    nextSlot != null -> {
                        Text(
                            text = if (nextSlot.isToday) {
                                "Scheduled for Today (${nextSlot.weekday.fullName})"
                            } else {
                                "Next scheduled: ${nextSlot.date.format(wideDateFormatter)}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    snapshot.program.scheduledWeekdays.isEmpty() -> {
                        Text(
                            text = "No weekly schedule set",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (snapshot.orderedTemplates.size > 1) {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.tertiaryFill)
                            .clickable { showSwitchMenu = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Switch",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    DropdownMenu(
                        expanded = showSwitchMenu,
                        onDismissRequest = { showSwitchMenu = false },
                    ) {
                        snapshot.orderedTemplates.forEachIndexed { index, candidate ->
                            val isSelected = candidate.id == template.id
                            DropdownMenuItem(
                                text = {
                                    Text(if (isSelected) candidate.name else "Switch to ${candidate.name}")
                                },
                                trailingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, contentDescription = null) }
                                } else null,
                                onClick = {
                                    showSwitchMenu = false
                                    onSwitchNextTemplate(index)
                                },
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (exercises.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "No exercises in ${template.name} yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = onOpenProgramTab,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text("Add Exercises in Program", fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            HorizontalDivider()

            exercises.forEachIndexed { idx, exercise ->
                val prescription = snapshot.prescription(exercise, on = referenceDate)
                val unit = exercise.effectiveUnit(snapshot.program)
                val warmups = exercise.warmupSteps.size
                val subtitle = listOfNotNull(
                    exercise.setsRepsLabel.takeIf { it.isNotBlank() },
                    if (warmups > 0) "$warmups warm-up${if (warmups == 1) "" else "s"}" else null,
                ).joinToString(" · ")

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = exercise.name,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                        if (subtitle.isNotEmpty()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = prescription.reason.description(unit),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = reasonColor(prescription.reason),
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

                if (idx < exercises.lastIndex) {
                    HorizontalDivider()
                }
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = onStartWorkout,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                ),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Start ${template.name}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
private fun EmptyTemplatesCard(onOpenProgramTab: () -> Unit) {
    WorkoutCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Assignment,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = "No Workout Days Yet",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = "Create Day A and Day B in the Program tab to start tracking your rotation.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onOpenProgramTab) {
                Text("Set Up Program")
            }
        }
    }
}

@Composable
private fun UpcomingScheduleCard(
    scheduleSummary: String,
    upcomingSlots: List<ScheduledWorkoutSlot>,
) {
    val colors = LocalWorkoutColors.current

    WorkoutCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Upcoming Schedule",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = scheduleSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(10.dp))

        if (upcomingSlots.isEmpty()) {
            Text(
                text = "Pick your workout days (e.g., Tue, Thu, Sun) in the Program tab to see your rotation schedule.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            upcomingSlots.forEachIndexed { idx, slot ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = if (slot.isToday) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (slot.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.size(20.dp),
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = if (slot.isToday) "Today" else slot.date.format(shortDateFormatter),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (slot.isToday) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                        )
                        if (slot.isCarriedOver) {
                            Text(
                                text = "Carried over",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.orange,
                            )
                        }
                    }

                    Text(
                        text = slot.template.name,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (slot.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (slot.isToday) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    colors.tertiaryFill
                                },
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                if (idx < upcomingSlots.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(start = 32.dp))
                }
            }
        }
    }
}

@Composable
private fun LastWorkoutCard(
    sessionWithEntries: WorkoutSessionWithEntries,
    zoneId: ZoneId,
) {
    val colors = LocalWorkoutColors.current
    val session = sessionWithEntries.session

    WorkoutCard {
        SectionHeader("Last Completed")
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = colors.green,
                modifier = Modifier.size(22.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = session.templateName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = session.completedAt.atZone(zoneId).format(sessionDateTimeFormatter),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "${sessionWithEntries.entries.size} exercises",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
