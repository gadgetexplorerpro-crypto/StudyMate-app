package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.AcademicCalculators
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.navigation.Routes
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.StudyMateViewModel
import java.util.Locale

@Composable
fun ProgressScreen(
    viewModel: StudyMateViewModel,
    onNavigate: (String) -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()
    val assignments by viewModel.assignments.collectAsStateWithLifecycle()
    val quizAttempts by viewModel.quizAttempts.collectAsStateWithLifecycle()
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    val attendance by viewModel.attendance.collectAsStateWithLifecycle()
    val grades by viewModel.grades.collectAsStateWithLifecycle()
    val flashcards by viewModel.flashcards.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val habitCompletions by viewModel.habitCompletions.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var rangeFilter by remember { mutableStateOf("WEEK") } // WEEK, MONTH, SEMESTER, YEAR
    var subjectFilter by remember { mutableStateOf<Long?>(null) }

    val today = remember { DateTimeUtils.todayEpochDay() }
    val rangeDays = when (rangeFilter) {
        "WEEK" -> 7L
        "MONTH" -> 30L
        "SEMESTER" -> 120L
        else -> 365L
    }
    val cutoffEpoch = today - (rangeDays - 1L)

    val filteredSessions = remember(sessions, cutoffEpoch, subjectFilter) {
        sessions.filter {
            it.wasCompleted &&
                DateTimeUtils.millisToEpochDay(it.completedAtMillis) >= cutoffEpoch &&
                (subjectFilter == null || it.subjectId == subjectFilter)
        }
    }
    val filteredAssignments = remember(assignments, subjectFilter) {
        assignments.filter { subjectFilter == null || it.subjectId == subjectFilter }
    }
    val filteredAttempts = remember(quizAttempts, cutoffEpoch, subjectFilter) {
        quizAttempts.filter {
            DateTimeUtils.millisToEpochDay(it.completedAtMillis) >= cutoffEpoch &&
                (subjectFilter == null || it.subjectId == subjectFilter)
        }
    }
    val filteredGrades = remember(grades, cutoffEpoch, subjectFilter) {
        grades.filter { it.dateEpochDay >= cutoffEpoch && (subjectFilter == null || it.subjectId == subjectFilter) }
    }
    val filteredAttendance = remember(attendance, cutoffEpoch, subjectFilter) {
        attendance.filter { it.epochDay >= cutoffEpoch && (subjectFilter == null || it.subjectId == subjectFilter) }
    }
    val filteredCards = remember(flashcards, subjectFilter) {
        flashcards.filter { subjectFilter == null || it.subjectId == subjectFilter }
    }

    val totalStudySeconds = filteredSessions.sumOf { it.actualCompletedSeconds }
    val todayStudySeconds = filteredSessions.filter { DateTimeUtils.millisToEpochDay(it.completedAtMillis) == today }.sumOf { it.actualCompletedSeconds }
    val activeStudyDays = filteredSessions.map { DateTimeUtils.millisToEpochDay(it.completedAtMillis) }.distinct().size
    val consistencyPct = if (filteredSessions.isEmpty()) null else ((activeStudyDays.toDouble() / rangeDays.coerceAtMost(30L)) * 100.0).coerceAtMost(100.0)

    val completedHw = filteredAssignments.count { it.status == "COMPLETED" || it.status == "SUBMITTED" }
    val pendingHw = filteredAssignments.size - completedHw

    val quizAvg = if (filteredAttempts.isEmpty()) null else {
        filteredAttempts.map { if (it.maxScore > 0) it.score / it.maxScore * 100.0 else 0.0 }.average()
    }
    val gradedExams = exams.filter { it.obtainedMarks != null && it.totalMarks > 0 && (subjectFilter == null || it.subjectId == subjectFilter) }
    val examAvg = if (gradedExams.isEmpty()) null else {
        gradedExams.map { (it.obtainedMarks!! / it.totalMarks) * 100.0 }.average()
    }
    val attStats = AcademicCalculators.calculateAttendance(filteredAttendance, profile?.attendanceTargetPercent ?: prefs.attendanceTargetPercent)
    val gradeSummary = AcademicCalculators.calculateGradeSummary(filteredGrades, profile?.gradingSystem ?: prefs.gradingSystem)
    val masteredCards = filteredCards.count { it.status == "COMPLETED" }
    val cardPct = if (filteredCards.isEmpty()) null else (masteredCards.toDouble() / filteredCards.size * 100.0)
    val bestHabitStreak = habits.maxOfOrNull { h ->
        AcademicCalculators.calculateHabitStreak(habitCompletions.filter { it.habitId == h.id }, today).first
    } ?: 0

    // 7-day study bar chart from real StudySession rows
    val last7Bars = remember(sessions, subjectFilter, today) {
        (0..6).map { offset ->
            val day = today - (6 - offset)
            val mins = sessions.filter {
                it.wasCompleted &&
                    DateTimeUtils.millisToEpochDay(it.completedAtMillis) == day &&
                    (subjectFilter == null || it.subjectId == subjectFilter)
            }.sumOf { it.actualCompletedSeconds } / 60
            ChartBarItem(
                label = DateTimeUtils.dayOfWeekName(DateTimeUtils.dayOfWeekFromEpochDay(day), short = true).take(2),
                value = mins.toFloat(),
                valueText = "${mins}m"
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.statusBarsPadding()) {
                Text("Progress & Analytics", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Calculated strictly from your recorded study sessions, assignments, quizzes, grades, and attendance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Timeframe & Subject Filters
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("WEEK" to "Week", "MONTH" to "Month", "SEMESTER" to "Semester", "YEAR" to "Academic Year")) { (k, lbl) ->
                    FilterChip(selected = rangeFilter == k, onClick = { rangeFilter = k }, label = { Text(lbl) })
                }
            }
        }
        if (subjects.isNotEmpty()) {
            item {
                SubjectPickerRow(
                    subjects = subjects,
                    selectedSubjectId = subjectFilter,
                    onSelect = { subjectFilter = it },
                    noneLabel = "All Subjects"
                )
            }
        }

        // Core Metrics Grid
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Study Time",
                    value = DateTimeUtils.formatDurationSeconds(totalStudySeconds),
                    sublabel = "Today: ${DateTimeUtils.formatDurationSeconds(todayStudySeconds)}",
                    icon = Icons.Outlined.Timer,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.TIMER) }
                )
                MetricTile(
                    label = "Assignments",
                    value = "$completedHw / ${filteredAssignments.size}",
                    sublabel = "$pendingHw pending",
                    icon = Icons.Outlined.AssignmentTurnedIn,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.HOMEWORK) }
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Attendance",
                    value = attStats.percentage?.let { String.format(Locale.getDefault(), "%.1f%%", it) } ?: "—",
                    sublabel = if (attStats.totalClasses == 0) "No logs" else "${attStats.presentClasses}/${attStats.totalClasses} present",
                    icon = Icons.Outlined.FactCheck,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.ATTENDANCE) }
                )
                MetricTile(
                    label = "Grades Avg",
                    value = gradeSummary.percentage?.let { String.format(Locale.getDefault(), "%.1f%%", it) } ?: "—",
                    sublabel = if (gradeSummary.assessmentCount == 0) "No grades" else "Grade ${gradeSummary.letterGrade}",
                    icon = Icons.Outlined.School,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.GRADES) }
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Quiz Avg",
                    value = quizAvg?.let { String.format(Locale.getDefault(), "%.0f%%", it) } ?: "—",
                    sublabel = "${filteredAttempts.size} attempt(s)",
                    icon = Icons.Outlined.Quiz,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.QUIZZES) }
                )
                MetricTile(
                    label = "Flashcards",
                    value = cardPct?.let { String.format(Locale.getDefault(), "%.0f%%", it) } ?: "—",
                    sublabel = "$masteredCards/${filteredCards.size} mastered",
                    icon = Icons.Outlined.Style,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.FLASHCARDS) }
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Exam Avg",
                    value = examAvg?.let { String.format(Locale.getDefault(), "%.0f%%", it) } ?: "—",
                    sublabel = "${gradedExams.size} graded exam(s)",
                    icon = Icons.Outlined.EventNote,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.EXAMS) }
                )
                MetricTile(
                    label = "Consistency",
                    value = consistencyPct?.let { String.format(Locale.getDefault(), "%.0f%%", it) } ?: "—",
                    sublabel = "Best habit streak: ${bestHabitStreak}d",
                    icon = Icons.Outlined.LocalFireDepartment,
                    tint = SuccessGreen,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.HABITS) }
                )
            }
        }

        // 7-Day Study Activity Bar Chart
        item {
            StudyCard {
                Text("Last 7 Days Study Activity (Minutes)", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(10.dp))
                SimpleBarChart(items = last7Bars)
            }
        }

        // Subject-Wise Progress Breakdown
        item {
            SectionHeader("Subject Progress", "Grades", { onNavigate(Routes.GRADES) })
        }
        val activeSubjects = subjects.filter { !it.isArchived }
        if (activeSubjects.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.BarChart,
                    title = "No subject analytics yet",
                    description = "Add subjects and log study sessions, grades, or attendance to populate subject progress.",
                    actionLabel = "Add Subjects",
                    onAction = { onNavigate(Routes.SUBJECTS) }
                )
            }
        } else {
            items(activeSubjects, key = { it.id }) { subj ->
                val sStudyMin = sessions.filter {
                    it.wasCompleted && it.subjectId == subj.id && DateTimeUtils.millisToEpochDay(it.completedAtMillis) >= today - 6L
                }.sumOf { it.actualCompletedSeconds } / 60
                val targetMin = subj.studyTargetMinutesPerWeek.coerceAtLeast(1)
                val targetProgress = (sStudyMin.toFloat() / targetMin.toFloat()).coerceIn(0f, 1f)
                val sGrade = AcademicCalculators.calculateGradeSummary(grades.filter { it.subjectId == subj.id })
                val sAtt = AcademicCalculators.calculateAttendance(attendance.filter { it.subjectId == subj.id }, 75.0)

                StudyCard(onClick = { onNavigate(Routes.subjectDetail(subj.id)) }) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SubjectDot(subj.colorArgb, 10)
                        Spacer(Modifier.width(8.dp))
                        Text(subj.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text(
                            "$sStudyMin / ${targetMin}m wk",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { targetProgress },
                        color = Color(subj.colorArgb),
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Grade: ${sGrade.percentage?.let { String.format(Locale.getDefault(), "%.1f%% (%s)", it, sGrade.letterGrade) } ?: "—"} • Attendance: ${sAtt.percentage?.let { String.format(Locale.getDefault(), "%.0f%%", it) } ?: "—"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Quick Links to Attendance, Grades & Export
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onNavigate(Routes.ATTENDANCE) }, modifier = Modifier.weight(1f)) {
                    Text("Attendance")
                }
                OutlinedButton(onClick = { onNavigate(Routes.GRADES) }, modifier = Modifier.weight(1f)) {
                    Text("Grades")
                }
                FilledTonalButton(onClick = { onNavigate(Routes.BACKUP_EXPORT) }, modifier = Modifier.weight(1f)) {
                    Text("Export")
                }
            }
        }
    }
}
