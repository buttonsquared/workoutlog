package com.buttonsquared.workoutlog.ui.today

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.buttonsquared.workoutlog.core.PlannedSet
import com.buttonsquared.workoutlog.core.SetPlanner
import com.buttonsquared.workoutlog.core.WeightFormatter
import com.buttonsquared.workoutlog.core.WeightUnit
import com.buttonsquared.workoutlog.service.RestAlarm
import com.buttonsquared.workoutlog.ui.components.SectionHeader
import com.buttonsquared.workoutlog.ui.components.WorkoutCard
import com.buttonsquared.workoutlog.ui.theme.LocalWorkoutColors
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseRunnerScreen(
    exerciseName: String,
    unit: WeightUnit,
    sets: List<PlannedSet>,
    onFinish: () -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val colors = LocalWorkoutColors.current

    var currentIndex by remember { mutableIntStateOf(0) }
    var restEndsAtMillis by remember { mutableStateOf<Long?>(null) }
    var restTotalSeconds by remember { mutableIntStateOf(0) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var restFinishedAlerted by remember { mutableStateOf(false) }
    var showCancelConfirm by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    // Keep screen awake and request notification permission on Android 13+
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            RestAlarm.cancel(context)
        }
    }

    LaunchedEffect(restEndsAtMillis) {
        while (restEndsAtMillis != null) {
            nowMillis = System.currentTimeMillis()
            val endsAt = restEndsAtMillis
            if (endsAt != null && !restFinishedAlerted && nowMillis >= endsAt) {
                restFinishedAlerted = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                val nextSet = sets.getOrNull(currentIndex)
                val body = nextSet?.let { set ->
                    val repsPart = set.reps?.toString() ?: set.repsText.orEmpty()
                    val label = when (val kind = set.kind) {
                        is PlannedSet.Kind.Warmup -> "Warm-up ${kind.index} of ${kind.of}"
                        is PlannedSet.Kind.Working -> "Working set ${kind.index} of ${kind.of}"
                    }
                    "$label: ${WeightFormatter.format(set.weight, unit)} × $repsPart"
                }.orEmpty()
                RestAlarm.startRinging(context, "Rest over — $exerciseName", body)
            }
            delay(250L)
        }
    }

    val currentSet = sets.getOrNull(currentIndex)
    val isLastSet = currentIndex >= sets.lastIndex

    fun kindLabel(kind: PlannedSet.Kind): String = when (kind) {
        is PlannedSet.Kind.Warmup -> "WARM-UP ${kind.index} OF ${kind.of}"
        is PlannedSet.Kind.Working -> "WORKING SET ${kind.index} OF ${kind.of}"
    }

    fun scheduleAlarm(seconds: Int, nextSet: PlannedSet?) {
        val body = nextSet?.let { set ->
            val repsPart = set.reps?.toString() ?: set.repsText.orEmpty()
            "${kindLabel(set.kind).lowercase().replaceFirstChar { it.uppercase() }}: ${WeightFormatter.format(set.weight, unit)} × $repsPart"
        }.orEmpty()
        RestAlarm.schedule(
            context = context,
            seconds = seconds,
            title = "Rest over — $exerciseName",
            body = body,
        )
    }

    fun stopRest() {
        restEndsAtMillis = null
        RestAlarm.cancel(context)
    }

    fun startRest(seconds: Int, nextSet: PlannedSet?) {
        val now = System.currentTimeMillis()
        nowMillis = now
        restTotalSeconds = seconds
        restEndsAtMillis = now + seconds * 1000L
        restFinishedAlerted = false
        scheduleAlarm(seconds, nextSet)
    }

    fun addRest(seconds: Int) {
        val now = System.currentTimeMillis()
        nowMillis = now
        val base = max(restEndsAtMillis ?: now, now)
        val newEnd = base + seconds * 1000L
        restTotalSeconds += seconds
        restEndsAtMillis = newEnd
        restFinishedAlerted = false
        val remainingSec = max(1, ((newEnd - now) / 1000L).toInt())
        scheduleAlarm(remainingSec, currentSet)
    }

    fun advance() {
        val set = currentSet ?: return
        if (isLastSet) {
            stopRest()
            onFinish()
            return
        }
        val nextIdx = currentIndex + 1
        currentIndex = nextIdx
        val rest = set.restAfterSeconds
        if (rest != null && rest > 0) {
            startRest(rest, sets.getOrNull(nextIdx))
        } else {
            stopRest()
        }
    }

    BackHandler {
        showCancelConfirm = true
    }

    Scaffold(
        containerColor = colors.groupedBackground,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(exerciseName, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    TextButton(
                        onClick = { showCancelConfirm = true },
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
                    onClick = { advance() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLastSet) colors.green else MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(
                        imageVector = if (isLastSet) Icons.Default.Flag else Icons.Default.Check,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isLastSet) "Finish $exerciseName" else "Done — Next Set",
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
            item(key = "progress") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Set ${minOf(currentIndex + 1, sets.size)} of ${sets.size}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (currentSet?.isWarmup == true) "Warm-up" else "Working",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { currentIndex.toFloat() / max(sets.size, 1).toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = colors.tertiaryFill,
                    )
                }
            }

            restEndsAtMillis?.let { endsAt ->
                item(key = "rest_timer") {
                    val remaining = max(0, ceil((endsAt - nowMillis) / 1000.0).toInt())
                    val done = remaining == 0
                    val progress = ((restTotalSeconds - remaining).toFloat() / max(restTotalSeconds, 1).toFloat())
                        .coerceIn(0f, 1f)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        colors.cardSurface,
                                        if (done) colors.cardSurface else colors.orange.copy(alpha = 0.08f),
                                    ),
                                ),
                            )
                            .padding(18.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SectionHeader(
                                title = if (done) "Rest Over — Go!" else "Resting",
                                color = if (done) colors.green else MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Text(
                                text = SetPlanner.formatDuration(remaining),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 64.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (done) colors.green else MaterialTheme.colorScheme.onSurface,
                            )

                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = if (done) colors.green else colors.orange,
                                trackColor = colors.tertiaryFill,
                            )

                            Row(
                                modifier = Modifier.padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                RestPillButton("+30s") { addRest(30) }
                                RestPillButton(if (done) "Stop Alarm" else "Skip Rest") { stopRest() }
                            }
                        }
                    }
                }
            }

            currentSet?.let { set ->
                item(key = "current_set") {
                    WorkoutCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SectionHeader(
                                title = kindLabel(set.kind),
                                color = if (set.isWarmup) colors.orange else MaterialTheme.colorScheme.primary,
                            )

                            Text(
                                text = WeightFormatter.format(set.weight, unit),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = set.repsDisplay,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                )
                                if (set.isWarmup) {
                                    Text(
                                        text = set.loadLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.tertiaryFill)
                                            .padding(horizontal = 9.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "checklist") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.cardSurface,
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        sets.forEachIndexed { idx, set ->
                            val isDone = idx < currentIndex
                            val isCurrent = idx == currentIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val (icon, tint) = when {
                                    isDone -> Icons.Default.CheckCircle to colors.green
                                    isCurrent -> Icons.Default.RadioButtonChecked to MaterialTheme.colorScheme.primary
                                    else -> Icons.Default.RadioButtonUnchecked to MaterialTheme.colorScheme.outlineVariant
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = if (set.isWarmup) "Warm-up · ${set.loadLabel}" else "Working set",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${WeightFormatter.format(set.weight)} × ${set.reps?.toString() ?: set.repsText.orEmpty()}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (idx < sets.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(start = 32.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCancelConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text("Stop $exerciseName?") },
            text = { Text("You'll return to the workout list. You can still rate this exercise there.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelConfirm = false
                        stopRest()
                        onCancel()
                    },
                ) {
                    Text("Stop & Go Back", color = colors.red)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) {
                    Text("Keep Going")
                }
            },
        )
    }
}

@Composable
private fun RestPillButton(
    title: String,
    onClick: () -> Unit,
) {
    val colors = LocalWorkoutColors.current
    Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.tertiaryFill)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
    )
}
