package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.AcademicCalculators
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.navigation.Routes
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.StudyMateViewModel
import java.util.Locale

private data class QuickActionItem(val label: String, val icon: ImageVector, val route: String, val tag: String)

@Composable
fun HomeScreen(
    viewModel: StudyMateViewModel,
    onNavigate: (String) -> Unit
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val timetable by viewModel.timetable.collectAsStateWithLifecycle()
    val assignments by viewModel.assignments.collectAsStateWithLifecycle()
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()
    val attendance by viewModel.attendance.collectAsStateWithLifecycle()
    val grades by viewModel.grades.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val todayEpoch = remember { DateTimeUtils.todayEpochDay() }
    val todayDow = remember { DateTimeUtils.todayDayOfWeek() }
    val nowMillis = System.currentTimeMillis()
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }

    // Actual calculated metrics (never fabricated)
    val todayClasses = remember(timetable, todayDow) {
        timetable.filter { it.dayOfWeek == todayDow }.sortedBy { it.startMinutes }
    }
    val todayTasks = remember(tasks, todayEpoch) {
        tasks.filter { it.scheduledEpochDay == todayEpoch }
    }
    val pendingHomework = remember(assignments) {
        assignments.filter { it.status != "COMPLETED" && it.status != "SUBMITTED" }
            .sortedBy { it.dueDateMillis }
    }
    val upcomingExams = remember(exams) {
        exams.filter { it.preparationStatus != "COMPLETED" && DateTimeUtils.daysUntil(it.examDateMillis) >= 0 }
            .sortedBy { it.examDateMillis }
    }
    val todayStudySeconds = remember(sessions, todayEpoch) {
        sessions.filter { it.wasCompleted && DateTimeUtils.millisToEpochDay(it.completedAtMillis) == todayEpoch }
            .sumOf { it.actualCompletedSeconds }
    }
    val dailyGoalMinutes = profile?.dailyStudyGoalMinutes ?: prefs.defaultDailyGoalMinutes
    val goalProgress = (todayStudySeconds / 60f / dailyGoalMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    val attendanceStats = remember(attendance, profile, prefs) {
        AcademicCalculators.calculateAttendance(
            attendance,
            profile?.attendanceTargetPercent ?: prefs.attendanceTargetPercent
        )
    }
    val gradeSummary = remember(grades, profile, prefs) {
        AcademicCalculators.calculateGradeSummary(
            grades,
            profile?.gradingSystem ?: prefs.gradingSystem
        )
    }
    val recentNotes = remember(notes) { notes.filter { !it.isArchived }.take(4) }
    val recentlyStudiedSubjects = remember(sessions, subjectMap) {
        sessions.filter { it.wasCompleted && it.subjectId != null }
            .mapNotNull { subjectMap[it.subjectId] }
            .distinctBy { it.id }
            .take(5)
    }

    val quickActions = remember {
        listOf(
            QuickActionItem("Add Subject", Icons.Outlined.MenuBook, Routes.SUBJECTS, "qa_subjects"),
            QuickActionItem("Create Note", Icons.Outlined.EditNote, Routes.noteEditor(0L), "qa_note"),
            QuickActionItem("Add Homework", Icons.Outlined.Assignment, Routes.HOMEWORK, "qa_homework"),
            QuickActionItem("Timetable", Icons.Outlined.ViewWeek, Routes.TIMETABLE, "qa_timetable"),
            QuickActionItem("Add Exam", Icons.Outlined.EventNote, Routes.EXAMS, "qa_exam"),
            QuickActionItem("Study Timer", Icons.Outlined.Timer, Routes.TIMER, "qa_timer"),
            QuickActionItem("Flashcards", Icons.Outlined.Style, Routes.FLASHCARDS, "qa_flashcards"),
            QuickActionItem("Take Quiz", Icons.Outlined.Quiz, Routes.QUIZZES, "qa_quiz")
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting & Student Profile Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = DateTimeUtils.formatDate(nowMillis),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(2.dp))
                    val displayName = profile?.name?.takeIf { it.isNotBlank() } ?: "Student"
                    Text(
                        text = "${DateTimeUtils.greetingForCurrentHour()}, $displayName",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val schoolLine = listOfNotNull(
                        profile?.schoolName?.takeIf { it.isNotBlank() },
                        profile?.classOrSemester?.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (schoolLine.isNotBlank()) {
                        Text(
                            text = schoolLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable { onNavigate(Routes.PROFILE) }
                        .testTag("home_profile_avatar"),
                    contentAlignment = Alignment.Center
                ) {
                    if (!profile?.avatarUri.isNullOrBlank()) {
                        AsyncImage(
                            model = profile?.avatarUri,
                            contentDescription = "Student profile avatar",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            Icons.Outlined.Person,
                            contentDescription = "Student profile",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Daily Study Goal & Productivity Summary Card
        item {
            StudyCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                onClick = { onNavigate(Routes.TIMER) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Daily Study Goal",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${DateTimeUtils.formatDurationSeconds(todayStudySeconds)} of ${DateTimeUtils.formatDurationSeconds(dailyGoalMinutes * 60)}",
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    StatusPill(
                        text = "${(goalProgress * 100).toInt()}%",
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { goalProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
                Spacer(Modifier.height(10.dp))
                val completedTodayTasks = todayTasks.count { it.isCompleted }
                Text(
                    text = "Today: $completedTodayTasks/${todayTasks.size} tasks done • ${todayClasses.size} scheduled class(es) • ${pendingHomework.size} pending assignment(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Quick Actions Strip (all 8 real actions)
        item {
            SectionHeader(title = "Quick Actions")
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(quickActions) { item ->
                    Surface(
                        modifier = Modifier
                            .width(102.dp)
                            .clickable { onNavigate(item.route) }
                            .testTag(item.tag),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    item.icon,
                                    contentDescription = item.label,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Academic Snapshot (Attendance & Overall Grade — strictly real DB data)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    label = "Attendance",
                    value = attendanceStats.percentage?.let { String.format(Locale.getDefault(), "%.0f%%", it) } ?: "—",
                    sublabel = if (attendanceStats.totalClasses == 0) "No classes logged"
                    else if (attendanceStats.isBelowTarget) "Below target!" else "${attendanceStats.presentClasses}/${attendanceStats.totalClasses} present",
                    icon = Icons.Outlined.FactCheck,
                    tint = if (attendanceStats.isBelowTarget) DangerRed else SuccessGreen,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.ATTENDANCE) }
                )
                MetricTile(
                    label = "Academic Avg",
                    value = gradeSummary.percentage?.let { String.format(Locale.getDefault(), "%.1f%%", it) } ?: "—",
                    sublabel = if (gradeSummary.assessmentCount == 0) "No grades yet" else "Grade ${gradeSummary.letterGrade} (${gradeSummary.assessmentCount})",
                    icon = Icons.Outlined.School,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Routes.GRADES) }
                )
            }
        }

        // Today's Timetable & Upcoming Classes
        item {
            SectionHeader(
                title = "Today's Timetable (${DateTimeUtils.dayOfWeekName(todayDow)})",
                actionLabel = "Full Schedule",
                onAction = { onNavigate(Routes.TIMETABLE) }
            )
            Spacer(Modifier.height(8.dp))
            if (todayClasses.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.Schedule,
                    title = "No classes scheduled today",
                    description = "Add your weekly timetable to see upcoming classes and get reminders.",
                    actionLabel = "Create Timetable",
                    onAction = { onNavigate(Routes.TIMETABLE) }
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    todayClasses.forEach { entry ->
                        val subj = subjectMap[entry.subjectId]
                        val completedToday = entry.lastCompletedEpochDay == todayEpoch
                        StudyCard(onClick = { onNavigate(Routes.TIMETABLE) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Color(entry.colorArgb))
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = subj?.name ?: "Class",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${DateTimeUtils.formatMinutesOfDay(entry.startMinutes)} – ${DateTimeUtils.formatMinutesOfDay(entry.endMinutes)}" +
                                            if (entry.classroom.isNotBlank()) " • ${entry.classroom}" else "",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Checkbox(
                                    checked = completedToday,
                                    onCheckedChange = { viewModel.markClassCompletedToday(entry) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Today's Study Tasks
        item {
            SectionHeader(
                title = "Today's Study Tasks",
                actionLabel = "Planner",
                onAction = { onNavigate(Routes.TASKS) }
            )
            Spacer(Modifier.height(8.dp))
            if (todayTasks.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.CheckCircle,
                    title = "No tasks planned for today",
                    description = "Plan focused study tasks to hit your daily study goal.",
                    actionLabel = "Add Task",
                    onAction = { onNavigate(Routes.TASKS) }
                )
            } else {
                StudyCard {
                    todayTasks.take(5).forEachIndexed { idx, task ->
                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = task.isCompleted,
                                onCheckedChange = { viewModel.toggleTaskCompletion(task) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val subjName = subjectMap[task.subjectId]?.name
                                if (subjName != null) {
                                    Text(subjName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            StatusPill(text = task.priority)
                        }
                    }
                }
            }
        }

        // Pending Homework & Deadlines
        item {
            SectionHeader(
                title = "Pending Homework & Deadlines",
                actionLabel = "All Homework",
                onAction = { onNavigate(Routes.HOMEWORK) }
            )
            Spacer(Modifier.height(8.dp))
            if (pendingHomework.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.AssignmentTurnedIn,
                    title = "No pending assignments",
                    description = "Add homework and assignment deadlines so nothing slips through.",
                    actionLabel = "Add Homework",
                    onAction = { onNavigate(Routes.HOMEWORK) }
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pendingHomework.take(4).forEach { hw ->
                        val daysLeft = DateTimeUtils.daysUntil(hw.dueDateMillis)
                        val isOverdue = daysLeft < 0
                        StudyCard(onClick = { onNavigate(Routes.HOMEWORK) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(hw.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${subjectMap[hw.subjectId]?.name ?: "General"} • Due ${DateTimeUtils.formatShortDate(hw.dueDateMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = when {
                                        isOverdue -> "Overdue"
                                        daysLeft == 0L -> "Due Today"
                                        else -> "${daysLeft}d left"
                                    },
                                    containerColor = if (isOverdue) MaterialTheme.colorScheme.errorContainer
                                    else if (daysLeft <= 2L) WarningAmber.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = if (isOverdue) MaterialTheme.colorScheme.error
                                    else if (daysLeft <= 2L) WarningAmber
                                    else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Upcoming Examinations
        item {
            SectionHeader(
                title = "Upcoming Exams",
                actionLabel = "Exam Planner",
                onAction = { onNavigate(Routes.EXAMS) }
            )
            Spacer(Modifier.height(8.dp))
            if (upcomingExams.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.EventAvailable,
                    title = "No upcoming exams added",
                    description = "Schedule exam dates to track countdowns and revision checklists.",
                    actionLabel = "Add Exam",
                    onAction = { onNavigate(Routes.EXAMS) }
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(upcomingExams.take(5), key = { it.id }) { exam ->
                        val daysLeft = DateTimeUtils.daysUntil(exam.examDateMillis).coerceAtLeast(0L)
                        StudyCard(
                            modifier = Modifier.width(210.dp),
                            onClick = { onNavigate(Routes.EXAMS) }
                        ) {
                            StatusPill(text = if (daysLeft == 0L) "Today" else "$daysLeft days left")
                            Spacer(Modifier.height(8.dp))
                            Text(exam.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = subjectMap[exam.subjectId]?.name ?: "General",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = DateTimeUtils.formatDate(exam.examDateMillis),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Recently Studied Subjects
        if (recentlyStudiedSubjects.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recently Studied Subjects",
                    actionLabel = "Subjects",
                    onAction = { onNavigate(Routes.SUBJECTS) }
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(recentlyStudiedSubjects, key = { it.id }) { subj ->
                        AssistChip(
                            onClick = { onNavigate(Routes.subjectDetail(subj.id)) },
                            label = { Text(subj.name) },
                            leadingIcon = { SubjectDot(subj.colorArgb, 8) }
                        )
                    }
                }
            }
        }

        // Recent Notes
        item {
            SectionHeader(
                title = "Recent Notes",
                actionLabel = "All Notes",
                onAction = { onNavigate(Routes.NOTES) }
            )
            Spacer(Modifier.height(8.dp))
            if (recentNotes.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.Description,
                    title = "No study notes yet",
                    description = "Capture lecture notes, formulas, and checklists offline with autosave.",
                    actionLabel = "Create Note",
                    onAction = { onNavigate(Routes.noteEditor(0L)) }
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentNotes.forEach { note ->
                        StudyCard(onClick = { onNavigate(Routes.noteEditor(note.id)) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${note.wordCount} words",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (note.isPrivate) "Protected private note" else note.content.replace("\n", " ").ifBlank { "Empty note" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
