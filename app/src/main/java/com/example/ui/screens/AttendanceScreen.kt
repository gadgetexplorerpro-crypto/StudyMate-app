package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.AcademicCalculators
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.StudyMateViewModel
import java.util.Locale

@Composable
fun AttendanceScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit,
    onOpenSubjects: () -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val records by viewModel.attendance.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()

    val targetPercent = profile?.attendanceTargetPercent ?: prefs.attendanceTargetPercent
    val activeSubjects = remember(subjects) { subjects.filter { !it.isArchived } }
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }
    val today = remember { DateTimeUtils.todayEpochDay() }

    val overall = remember(records, targetPercent) {
        AcademicCalculators.calculateAttendance(records, targetPercent)
    }

    var showTargetDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Attendance Tracker",
                subtitle = "Target: ${targetPercent.toInt()}%",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showTargetDialog = true }) {
                        Icon(Icons.Outlined.Tune, contentDescription = "Set attendance target")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StudyCard(
                    containerColor = if (overall.isBelowTarget) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Overall Attendance", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = overall.percentage?.let { String.format(Locale.getDefault(), "%.1f%%", it) } ?: "No records",
                                style = MaterialTheme.typography.displayMedium.copy(fontFamily = MonoFontFamily)
                            )
                        }
                        if (overall.isBelowTarget) {
                            StatusPill("Below ${targetPercent.toInt()}% Target", containerColor = DangerRed, contentColor = MaterialTheme.colorScheme.onError)
                        } else if (overall.percentage != null) {
                            StatusPill("On Track", containerColor = SuccessGreen, contentColor = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Total: ${overall.totalClasses} • Present: ${overall.presentClasses} • Absent: ${overall.absentClasses} • Late: ${overall.lateClasses} • Excused: ${overall.excusedClasses}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Formula: Present classes ÷ Total recorded classes × 100",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (activeSubjects.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.FactCheck,
                        title = "Add subjects to track attendance",
                        description = "Log Present, Absent, Late, or Excused for each class session.",
                        actionLabel = "Add Subjects",
                        onAction = onOpenSubjects
                    )
                }
            } else {
                item { SectionHeader("Quick Daily Mark & Subject Breakdown") }
                items(activeSubjects, key = { it.id }) { subject ->
                    val subjRecs = records.filter { it.subjectId == subject.id }
                    val stats = AcademicCalculators.calculateAttendance(subjRecs, targetPercent)
                    StudyCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                SubjectDot(subject.colorArgb, 10)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(subject.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${stats.presentClasses}/${stats.totalClasses} present • ${stats.absentClasses} absent • ${stats.lateClasses} late",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusPill(
                                text = stats.percentage?.let { String.format(Locale.getDefault(), "%.0f%%", it) } ?: "—",
                                containerColor = if (stats.isBelowTarget) DangerRed.copy(alpha = 0.14f) else MaterialTheme.colorScheme.primaryContainer,
                                contentColor = if (stats.isBelowTarget) DangerRed else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (stats.isBelowTarget) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Warning: Attendance is below your ${targetPercent.toInt()}% target.",
                                style = MaterialTheme.typography.labelSmall,
                                color = DangerRed
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(
                                onClick = { viewModel.recordAttendance(subject.id, today, "PRESENT") },
                                modifier = Modifier.weight(1f).testTag("mark_present_${subject.id}"),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                            ) { Text("Present", style = MaterialTheme.typography.labelSmall) }
                            OutlinedButton(
                                onClick = { viewModel.recordAttendance(subject.id, today, "ABSENT") },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                            ) { Text("Absent", style = MaterialTheme.typography.labelSmall) }
                            OutlinedButton(
                                onClick = { viewModel.recordAttendance(subject.id, today, "LATE") },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                            ) { Text("Late", style = MaterialTheme.typography.labelSmall) }
                            OutlinedButton(
                                onClick = { viewModel.recordAttendance(subject.id, today, "EXCUSED") },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                            ) { Text("Excused", style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
            }

            if (records.isNotEmpty()) {
                item { SectionHeader("Attendance History (${records.size})") }
                items(records.take(25), key = { it.id }) { rec ->
                    val subjName = subjectMap[rec.subjectId]?.name ?: "Subject"
                    StudyCard {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(subjName, style = MaterialTheme.typography.titleSmall)
                                Text(DateTimeUtils.formatEpochDay(rec.epochDay), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(
                                text = rec.status,
                                containerColor = when (rec.status) {
                                    "PRESENT" -> SuccessGreen.copy(alpha = 0.14f)
                                    "ABSENT" -> DangerRed.copy(alpha = 0.14f)
                                    "LATE" -> WarningAmber.copy(alpha = 0.16f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = when (rec.status) {
                                    "PRESENT" -> SuccessGreen
                                    "ABSENT" -> DangerRed
                                    "LATE" -> WarningAmber
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            IconButton(onClick = { viewModel.deleteAttendance(rec) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete record")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }

    if (showTargetDialog) {
        var targetInput by remember { mutableStateOf(targetPercent.toInt().toString()) }
        AlertDialog(
            onDismissRequest = { showTargetDialog = false },
            title = { Text("Attendance Target (%)") },
            text = {
                OutlinedTextField(
                    value = targetInput,
                    onValueChange = { targetInput = it.filter(Char::isDigit).take(3) },
                    label = { Text("Minimum Required Percentage") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val v = (targetInput.toDoubleOrNull() ?: 75.0).coerceIn(10.0, 100.0)
                    viewModel.updateAcademicSettings(
                        dailyGoal = prefs.defaultDailyGoalMinutes,
                        attendanceTarget = v,
                        grading = prefs.gradingSystem,
                        weekStart = prefs.weekStartDay
                    )
                    showTargetDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showTargetDialog = false }) { Text("Cancel") } }
        )
    }
}
