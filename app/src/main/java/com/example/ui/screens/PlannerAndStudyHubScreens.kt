package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.DateTimeUtils
import com.example.ui.components.StatusPill
import com.example.ui.components.StudyCard
import com.example.ui.navigation.Routes
import com.example.ui.viewmodel.StudyMateViewModel

@Composable
private fun HubModuleCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    StudyCard(modifier = Modifier.testTag(tag), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(badge)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PlannerHubScreen(
    viewModel: StudyMateViewModel,
    onNavigate: (String) -> Unit
) {
    val timetable by viewModel.timetable.collectAsStateWithLifecycle()
    val assignments by viewModel.assignments.collectAsStateWithLifecycle()
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val events by viewModel.calendarEvents.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()

    val today = remember { DateTimeUtils.todayEpochDay() }
    val todayDow = remember { DateTimeUtils.todayDayOfWeek() }
    val todayClasses = timetable.count { it.dayOfWeek == todayDow }
    val pendingHw = assignments.count { it.status != "COMPLETED" && it.status != "SUBMITTED" }
    val upcomingExams = exams.count { it.preparationStatus != "COMPLETED" }
    val pendingTasks = tasks.count { !it.isCompleted && it.scheduledEpochDay == today }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.statusBarsPadding()) {
                Text("Academic Planner", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Organize classes, deadlines, exams, tasks, calendar events, and study habits.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            HubModuleCard(
                title = "Timetable & Class Schedule",
                subtitle = "Daily & weekly schedules with overlap detection",
                badge = "$todayClasses today",
                icon = Icons.Outlined.ViewWeek,
                tag = "planner_timetable_card",
                onClick = { onNavigate(Routes.TIMETABLE) }
            )
        }
        item {
            HubModuleCard(
                title = "Academic Calendar",
                subtitle = "Unified Day, Week & Month calendar with reminders",
                badge = "${events.size} events",
                icon = Icons.Outlined.CalendarMonth,
                tag = "planner_calendar_card",
                onClick = { onNavigate(Routes.CALENDAR) }
            )
        }
        item {
            HubModuleCard(
                title = "Homework & Assignments",
                subtitle = "Track deadlines, priorities, status & attachments",
                badge = "$pendingHw pending",
                icon = Icons.Outlined.Assignment,
                tag = "planner_homework_card",
                onClick = { onNavigate(Routes.HOMEWORK) }
            )
        }
        item {
            HubModuleCard(
                title = "Exam & Test Planner",
                subtitle = "Countdowns, locations, checklists & revision plans",
                badge = "$upcomingExams upcoming",
                icon = Icons.Outlined.EventNote,
                tag = "planner_exams_card",
                onClick = { onNavigate(Routes.EXAMS) }
            )
        }
        item {
            HubModuleCard(
                title = "Daily & Weekly Study Tasks",
                subtitle = "Plan daily study blocks, reschedule & finish goals",
                badge = "$pendingTasks due today",
                icon = Icons.Outlined.TaskAlt,
                tag = "planner_tasks_card",
                onClick = { onNavigate(Routes.TASKS) }
            )
        }
        item {
            HubModuleCard(
                title = "Study Habit Tracker",
                subtitle = "Daily check-ins, streaks & weekly habit targets",
                badge = "${habits.size} habits",
                icon = Icons.Outlined.LocalFireDepartment,
                tag = "planner_habits_card",
                onClick = { onNavigate(Routes.HABITS) }
            )
        }
    }
}

@Composable
fun StudyHubScreen(
    viewModel: StudyMateViewModel,
    onNavigate: (String) -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val decks by viewModel.decks.collectAsStateWithLifecycle()
    val flashcards by viewModel.flashcards.collectAsStateWithLifecycle()
    val quizzes by viewModel.quizzes.collectAsStateWithLifecycle()
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()
    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val groups by viewModel.studyGroups.collectAsStateWithLifecycle()

    val now = System.currentTimeMillis()
    val dueCards = flashcards.count { it.nextReviewMillis <= now }
    val completedSessions = sessions.count { it.wasCompleted }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.statusBarsPadding()) {
                Text("Study Workspace", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "All your offline study tools, notes, flashcards, quizzes, focus timer, and files.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            HubModuleCard(
                title = "Subjects & Courses",
                subtitle = "Organize subjects, teachers, credits & weekly goals",
                badge = "${subjects.count { !it.isArchived }} active",
                icon = Icons.Outlined.MenuBook,
                tag = "study_subjects_card",
                onClick = { onNavigate(Routes.SUBJECTS) }
            )
        }
        item {
            HubModuleCard(
                title = "Study Notes & Rich Editor",
                subtitle = "Formatted notes, checklists, attachments & autosave",
                badge = "${notes.count { !it.isArchived }} notes",
                icon = Icons.Outlined.EditNote,
                tag = "study_notes_card",
                onClick = { onNavigate(Routes.NOTES) }
            )
        }
        item {
            HubModuleCard(
                title = "Study Timer & Focus Mode",
                subtitle = "Pomodoro, custom sessions & background-safe tracking",
                badge = "$completedSessions logged",
                icon = Icons.Outlined.Timer,
                tag = "study_timer_card",
                onClick = { onNavigate(Routes.TIMER) }
            )
        }
        item {
            HubModuleCard(
                title = "Flashcards & Spaced Repetition",
                subtitle = "Manual study decks with local review intervals",
                badge = "$dueCards due / ${decks.size} decks",
                icon = Icons.Outlined.Style,
                tag = "study_flashcards_card",
                onClick = { onNavigate(Routes.FLASHCARDS) }
            )
        }
        item {
            HubModuleCard(
                title = "Quizzes & Practice Tests",
                subtitle = "5 question types, Practice, Timed & Revision modes",
                badge = "${quizzes.size} quizzes",
                icon = Icons.Outlined.Quiz,
                tag = "study_quizzes_card",
                onClick = { onNavigate(Routes.QUIZZES) }
            )
        }
        item {
            HubModuleCard(
                title = "PDF & Document Organizer",
                subtitle = "Import PDFs, slides & images with built-in viewer",
                badge = "${documents.size} files",
                icon = Icons.Outlined.FolderOpen,
                tag = "study_documents_card",
                onClick = { onNavigate(Routes.DOCUMENTS) }
            )
        }
        item {
            HubModuleCard(
                title = "Local Study Groups",
                subtitle = "Offline study group rosters, goals & session notes",
                badge = "${groups.size} groups",
                icon = Icons.Outlined.Groups,
                tag = "study_groups_card",
                onClick = { onNavigate(Routes.STUDY_GROUPS) }
            )
        }
    }
}
