package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.StudyMateViewModel
import com.example.ui.viewmodel.StudyTimerViewModel

@Composable
fun StudyTimerScreen(
    viewModel: StudyMateViewModel,
    timerViewModel: StudyTimerViewModel,
    onBack: () -> Unit
) {
    val timerState by timerViewModel.timerState.collectAsStateWithLifecycle()
    val focusMode by timerViewModel.focusModeActive.collectAsStateWithLifecycle()
    val banner by timerViewModel.lastCompletedMessage.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }

    var showCustomDialog by remember { mutableStateOf(false) }

    val todayEpoch = remember { DateTimeUtils.todayEpochDay() }
    val completedSessions = remember(sessions) { sessions.filter { it.wasCompleted } }
    val dailySec = remember(completedSessions, todayEpoch) {
        completedSessions.filter { DateTimeUtils.millisToEpochDay(it.completedAtMillis) == todayEpoch }.sumOf { it.actualCompletedSeconds }
    }
    val weeklySec = remember(completedSessions, todayEpoch) {
        completedSessions.filter { DateTimeUtils.millisToEpochDay(it.completedAtMillis) >= todayEpoch - 6L }.sumOf { it.actualCompletedSeconds }
    }
    val monthlySec = remember(completedSessions, todayEpoch) {
        completedSessions.filter { DateTimeUtils.millisToEpochDay(it.completedAtMillis) >= todayEpoch - 29L }.sumOf { it.actualCompletedSeconds }
    }

    val totalPhaseSec = (timerState.plannedMinutes * 60).coerceAtLeast(1)
    val progress = (1f - (timerState.remainingSeconds.toFloat() / totalPhaseSec.toFloat())).coerceIn(0f, 1f)
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = if (focusMode) "Focus Mode" else "Study Timer",
                subtitle = if (focusMode) "Distraction-free study session" else "Pomodoro & custom focus sessions",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { timerViewModel.toggleFocusMode() }) {
                        Icon(
                            if (focusMode) Icons.Outlined.FullscreenExit else Icons.Outlined.DoNotDisturbOn,
                            contentDescription = "Toggle Focus Mode"
                        )
                    }
                    if (!focusMode) {
                        IconButton(onClick = { showCustomDialog = true }) {
                            Icon(Icons.Outlined.Tune, contentDescription = "Configure durations")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!banner.isNullOrBlank()) {
                item {
                    StudyCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(banner!!, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = { timerViewModel.clearBanner() }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Dismiss")
                            }
                        }
                    }
                }
            }

            if (!focusMode) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = timerState.phase == "STUDY" && timerState.mode == "POMODORO",
                            onClick = { timerViewModel.selectPhaseAndMode("STUDY", "POMODORO", prefs.pomodoroStudyMinutes) },
                            label = { Text("Study ${prefs.pomodoroStudyMinutes}m") }
                        )
                        FilterChip(
                            selected = timerState.phase == "SHORT_BREAK",
                            onClick = { timerViewModel.selectPhaseAndMode("SHORT_BREAK", "POMODORO", prefs.shortBreakMinutes) },
                            label = { Text("Short ${prefs.shortBreakMinutes}m") }
                        )
                        FilterChip(
                            selected = timerState.phase == "LONG_BREAK",
                            onClick = { timerViewModel.selectPhaseAndMode("LONG_BREAK", "POMODORO", prefs.longBreakMinutes) },
                            label = { Text("Long ${prefs.longBreakMinutes}m") }
                        )
                    }
                }
                if (subjects.isNotEmpty()) {
                    item {
                        SubjectPickerRow(
                            subjects = subjects,
                            selectedSubjectId = timerState.subjectId,
                            onSelect = { timerViewModel.selectSubject(it) },
                            noneLabel = "General Study"
                        )
                    }
                }
            }

            // Circular Timer Dial
            item {
                Box(
                    modifier = Modifier.size(240.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = primaryColor,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        StatusPill(
                            text = when (timerState.phase) {
                                "SHORT_BREAK" -> "SHORT BREAK"
                                "LONG_BREAK" -> "LONG BREAK"
                                else -> subjectMap[timerState.subjectId]?.name ?: "FOCUS STUDY"
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = DateTimeUtils.formatCountdownTimer(timerState.remainingSeconds),
                            style = MaterialTheme.typography.displayLarge.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.testTag("timer_countdown_text")
                        )
                        Text(
                            text = when {
                                timerState.isRunning -> "Running (background-safe)"
                                timerState.isPaused -> "Paused (not counting)"
                                else -> "Ready to start"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Controls
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!timerState.isRunning) {
                        Button(
                            onClick = { timerViewModel.startOrResume() },
                            modifier = Modifier.weight(1f).height(52.dp).testTag("timer_start_button")
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (timerState.isPaused) "Resume" else "Start Session")
                        }
                    } else {
                        FilledTonalButton(
                            onClick = { timerViewModel.pause() },
                            modifier = Modifier.weight(1f).height(52.dp).testTag("timer_pause_button")
                        ) {
                            Icon(Icons.Outlined.Pause, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Pause")
                        }
                        Button(
                            onClick = { timerViewModel.completeSessionNow() },
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) {
                            Icon(Icons.Outlined.Check, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Complete")
                        }
                    }
                    if (timerState.isRunning || timerState.isPaused) {
                        OutlinedButton(
                            onClick = { timerViewModel.stopAndCancel() },
                            modifier = Modifier.height(52.dp)
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = "Cancel session")
                        }
                    }
                }
            }

            if (!focusMode) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile("Today", DateTimeUtils.formatDurationSeconds(dailySec), Icons.Outlined.Today, modifier = Modifier.weight(1f))
                        MetricTile("7 Days", DateTimeUtils.formatDurationSeconds(weeklySec), Icons.Outlined.DateRange, modifier = Modifier.weight(1f))
                        MetricTile("30 Days", DateTimeUtils.formatDurationSeconds(monthlySec), Icons.Outlined.CalendarMonth, modifier = Modifier.weight(1f))
                    }
                }

                item {
                    SectionHeader("Completed Session History (${completedSessions.size})")
                }

                if (completedSessions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Timer,
                            title = "No completed sessions yet",
                            description = "Only finished study blocks are recorded here. Paused or cancelled timers are never counted."
                        )
                    }
                } else {
                    items(completedSessions.take(15), key = { it.id }) { s ->
                        StudyCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(subjectMap[s.subjectId]?.name ?: "General Study", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${s.mode} • ${DateTimeUtils.formatDateTime(s.completedAtMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(DateTimeUtils.formatDurationSeconds(s.actualCompletedSeconds))
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }

    if (showCustomDialog) {
        var studyMin by remember { mutableStateOf(prefs.pomodoroStudyMinutes.toString()) }
        var shortMin by remember { mutableStateOf(prefs.shortBreakMinutes.toString()) }
        var longMin by remember { mutableStateOf(prefs.longBreakMinutes.toString()) }
        var customOneOff by remember { mutableStateOf("45") }
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("Timer Durations") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pomodoro Defaults (minutes)", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = studyMin, onValueChange = { studyMin = it.filter(Char::isDigit) }, label = { Text("Study") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = shortMin, onValueChange = { shortMin = it.filter(Char::isDigit) }, label = { Text("Short") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = longMin, onValueChange = { longMin = it.filter(Char::isDigit) }, label = { Text("Long") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider()
                    Text("Or Start a Custom Focus Duration", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = customOneOff, onValueChange = { customOneOff = it.filter(Char::isDigit) }, label = { Text("Custom (min)") }, singleLine = true, modifier = Modifier.weight(1f))
                        FilledTonalButton(onClick = {
                            val m = (customOneOff.toIntOrNull() ?: 45).coerceIn(1, 180)
                            timerViewModel.selectPhaseAndMode("STUDY", "CUSTOM", m)
                            showCustomDialog = false
                        }) { Text("Set Custom") }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val s = (studyMin.toIntOrNull() ?: 25).coerceIn(1, 180)
                    val sb = (shortMin.toIntOrNull() ?: 5).coerceIn(1, 60)
                    val lb = (longMin.toIntOrNull() ?: 15).coerceIn(1, 90)
                    viewModel.updateTimerDurations(s, sb, lb)
                    if (!timerState.isRunning) timerViewModel.selectPhaseAndMode("STUDY", "POMODORO", s)
                    showCustomDialog = false
                }) { Text("Save Defaults") }
            },
            dismissButton = { TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") } }
        )
    }
}
