package com.buttonsquared.workoutlog.ui.history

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.buttonsquared.workoutlog.core.ExerciseOutcome
import com.buttonsquared.workoutlog.data.WorkoutSessionWithEntries
import com.buttonsquared.workoutlog.ui.components.SectionHeader
import com.buttonsquared.workoutlog.ui.theme.LocalWorkoutColors
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
private val rowDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a", Locale.getDefault())

private data class MonthGroup(
    val title: String,
    val sessions: List<WorkoutSessionWithEntries>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    sessions: List<WorkoutSessionWithEntries>,
    onOpenSession: (WorkoutSessionWithEntries) -> Unit,
    onDeleteSession: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWorkoutColors.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val zoneId = ZoneId.systemDefault()
    var pendingDelete by remember { mutableStateOf<WorkoutSessionWithEntries?>(null) }

    val monthGroups = remember(sessions) {
        val groups = mutableListOf<MonthGroup>()
        for (item in sessions) {
            val title = item.session.completedAt.atZone(zoneId).format(monthYearFormatter)
            val last = groups.lastOrNull()
            if (last != null && last.title == title) {
                groups[groups.lastIndex] = last.copy(sessions = last.sessions + item)
            } else {
                groups.add(MonthGroup(title = title, sessions = listOf(item)))
            }
        }
        groups
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = colors.groupedBackground,
        topBar = {
            LargeTopAppBar(
                title = { Text("History", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.groupedBackground,
                    scrolledContainerColor = colors.groupedBackground,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp),
                    )
                    Text(
                        text = "No Workouts Logged Yet",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = "Complete your first session from the Today tab to see your workout history here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                monthGroups.forEach { group ->
                    item(key = group.title) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(group.title, modifier = Modifier.padding(start = 6.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                                color = colors.cardSurface,
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                    group.sessions.forEachIndexed { idx, item ->
                                        SessionRow(
                                            item = item,
                                            zoneId = zoneId,
                                            onClick = { onOpenSession(item) },
                                            onDelete = { pendingDelete = item },
                                        )
                                        if (idx < group.sessions.lastIndex) {
                                            HorizontalDivider(modifier = Modifier.padding(start = 34.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Workout?") },
            text = { Text("Remove this ${target.session.templateName} session from your history?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSession(target.session.id)
                        pendingDelete = null
                    },
                ) {
                    Text("Delete", color = colors.red)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SessionRow(
    item: WorkoutSessionWithEntries,
    zoneId: ZoneId,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalWorkoutColors.current
    val entries = item.orderedEntries
    val wentWellCount = entries.count { it.outcome == ExerciseOutcome.WENT_WELL }
    val holdCount = entries.count { it.outcome == ExerciseOutcome.HOLD }
    val reduceCount = entries.count { it.outcome == ExerciseOutcome.REDUCE }

    val statusColor = when {
        reduceCount > 0 -> colors.red
        holdCount > 0 -> colors.orange
        else -> colors.green
    }

    val detail = buildString {
        append("${entries.size} exercise${if (entries.size == 1) "" else "s"}")
        if (item.session.durationSeconds >= 60) {
            append(" · ${item.session.durationSeconds / 60} min")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(22.dp),
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.session.templateName,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = item.session.completedAt.atZone(zoneId).format(rowDateFormatter),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (wentWellCount > 0) {
                OutcomeBadge(count = wentWellCount, color = colors.green, icon = Icons.Default.Check)
            }
            if (holdCount > 0) {
                OutcomeBadge(count = holdCount, color = colors.orange, icon = Icons.Default.Pause)
            }
            if (reduceCount > 0) {
                OutcomeBadge(count = reduceCount, color = colors.red, icon = Icons.Default.ArrowDownward)
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete session",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun OutcomeBadge(
    count: Int,
    color: Color,
    icon: ImageVector,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = color,
        )
    }
}
