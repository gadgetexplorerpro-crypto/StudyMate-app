package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.Habit
import com.example.data.local.entity.StudyGroup
import com.example.data.local.entity.Subject
import com.example.domain.AcademicCalculators
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SubjectColorPalette
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.StudyMateViewModel

private val HabitPresets = listOf(
    "Study daily", "Read books", "Revise mathematics", "Practice English",
    "Complete assignments", "Review flashcards", "Wake up early", "Prepare for exams"
)

@Composable
fun HabitsScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit
) {
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val completions by viewModel.habitCompletions.collectAsStateWithLifecycle()
    val today = remember { DateTimeUtils.todayEpochDay() }

    var editingHabit by remember { mutableStateOf<Habit?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Study Habit Tracker",
                subtitle = "${habits.size} active habit(s)",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingHabit = null; showEditor = true },
                modifier = Modifier.testTag("add_habit_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Habit")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (habits.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.LocalFireDepartment,
                        title = "Build consistent study habits",
                        description = "Track daily check-ins, streaks, weekly goals, and completion percentages.",
                        actionLabel = "Create Habit",
                        onAction = { editingHabit = null; showEditor = true }
                    )
                }
            } else {
                items(habits, key = { it.id }) { habit ->
                    val hComps = completions.filter { it.habitId == habit.id }
                    val completedDays = hComps.map { it.epochDay }.toSet()
                    val (currentStreak, longestStreak) = AcademicCalculators.calculateHabitStreak(hComps, today)
                    val last7Days = (0..6).map { today - (6 - it) }
                    val weekDone = last7Days.count { it in completedDays }
                    val weekPct = ((weekDone.toFloat() / habit.weeklyGoalDays.coerceAtLeast(1).toFloat()) * 100f).coerceAtMost(100f).toInt()
                    val doneToday = today in completedDays

                    StudyCard(onClick = { editingHabit = habit; showEditor = true }) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(habit.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Streak: ${currentStreak}d (Best ${longestStreak}d) • Weekly: $weekDone/${habit.weeklyGoalDays} ($weekPct%)",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = { viewModel.toggleHabitToday(habit.id, today) },
                                colors = if (doneToday) ButtonDefaults.filledTonalButtonColors(
                                    containerColor = SuccessGreen.copy(alpha = 0.16f),
                                    contentColor = SuccessGreen
                                ) else ButtonDefaults.filledTonalButtonColors()
                            ) {
                                Text(if (doneToday) "Checked In" else "Check In")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        // 7-day calendar check-in strip
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            last7Days.forEach { day ->
                                val checked = day in completedDays
                                val dowLabel = DateTimeUtils.dayOfWeekName(DateTimeUtils.dayOfWeekFromEpochDay(day), short = true).take(1)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable { viewModel.toggleHabitToday(habit.id, day) }
                                ) {
                                    Text(dowLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(if (checked) Color(habit.colorArgb) else MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (checked) {
                                            Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { viewModel.deleteHabit(habit) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showEditor) {
        HabitEditorDialog(
            initial = editingHabit,
            onDismiss = { showEditor = false },
            onSave = { h -> viewModel.saveHabit(h) { showEditor = false } }
        )
    }
}

@Composable
private fun HabitEditorDialog(
    initial: Habit?,
    onDismiss: () -> Unit,
    onSave: (Habit) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var weeklyGoal by remember { mutableIntStateOf(initial?.weeklyGoalDays ?: 5) }
    var remindHour by remember { mutableStateOf(initial?.reminderMinutesOfDay?.div(60)?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Study Habit" else "Edit Habit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (initial == null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(HabitPresets) { p ->
                            AssistChip(onClick = { name = p }, label = { Text(p) })
                        }
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Habit Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                Text("Weekly Goal: $weeklyGoal days / week", style = MaterialTheme.typography.labelMedium)
                Slider(value = weeklyGoal.toFloat(), onValueChange = { weeklyGoal = it.toInt().coerceIn(1, 7) }, valueRange = 1f..7f, steps = 5)
                OutlinedTextField(
                    value = remindHour,
                    onValueChange = { remindHour = it.filter(Char::isDigit).take(2) },
                    label = { Text("Daily Reminder Hour 0-23 (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val rMin = remindHour.toIntOrNull()?.coerceIn(0, 23)?.times(60)
                onSave(
                    (initial ?: Habit(name = name, colorArgb = SubjectColorPalette.random())).copy(
                        name = name.trim(),
                        description = description.trim(),
                        weeklyGoalDays = weeklyGoal,
                        reminderMinutesOfDay = rMin
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * Local Study Group organizer (Section 19).
 * Explicitly offline-only foundation: does not pretend online chat or cloud sync exists.
 */
@Composable
fun StudyGroupsScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit
) {
    val groups by viewModel.studyGroups.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }

    var editingGroup by remember { mutableStateOf<StudyGroup?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Study Groups (Local)",
                subtitle = "Offline group records & session notes",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { editingGroup = null; showEditor = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Create Study Group")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudyCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.OfflinePin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Offline Local Mode: Group rosters, objectives, and session plans are stored locally on this device. No cloud server or real-time messaging is used.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            if (groups.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Groups,
                        title = "No local study groups yet",
                        description = "Organize study partners, shared objectives, session agendas, and meeting notes on your device.",
                        actionLabel = "Create Study Group",
                        onAction = { editingGroup = null; showEditor = true }
                    )
                }
            } else {
                items(groups, key = { it.id }) { g ->
                    val subj = subjectMap[g.subjectId]
                    StudyCard(onClick = { editingGroup = g; showEditor = true }) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(g.name, style = MaterialTheme.typography.titleMedium)
                                if (subj != null) StatusPill(subj.name)
                            }
                            IconButton(onClick = { viewModel.deleteStudyGroup(g) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete study group")
                            }
                        }
                        if (g.membersCsv.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text("Members: ${g.membersCsv}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (g.objectives.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Objectives: ${g.objectives}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (g.sharedSessionPlan.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Session Plan: ${g.sharedSessionPlan}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        if (g.groupNotes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Notes: ${g.groupNotes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showEditor) {
        StudyGroupEditorDialog(
            initial = editingGroup,
            subjects = subjects.filter { !it.isArchived },
            onDismiss = { showEditor = false },
            onSave = { g -> viewModel.saveStudyGroup(g) { showEditor = false } }
        )
    }
}

@Composable
private fun StudyGroupEditorDialog(
    initial: StudyGroup?,
    subjects: List<Subject>,
    onDismiss: () -> Unit,
    onSave: (StudyGroup) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var subjectId by remember { mutableStateOf(initial?.subjectId) }
    var members by remember { mutableStateOf(initial?.membersCsv ?: "") }
    var objectives by remember { mutableStateOf(initial?.objectives ?: "") }
    var sessionPlan by remember { mutableStateOf(initial?.sharedSessionPlan ?: "") }
    var groupNotes by remember { mutableStateOf(initial?.groupNotes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Local Study Group" else "Edit Study Group") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Group Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                if (subjects.isNotEmpty()) {
                    item { SubjectPickerRow(subjects = subjects, selectedSubjectId = subjectId, onSelect = { subjectId = it }) }
                }
                item { OutlinedTextField(value = members, onValueChange = { members = it }, label = { Text("Member Names (comma-separated)") }, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = objectives, onValueChange = { objectives = it }, label = { Text("Study Objectives") }, minLines = 2, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = sessionPlan, onValueChange = { sessionPlan = it }, label = { Text("Shared Session Plan") }, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = groupNotes, onValueChange = { groupNotes = it }, label = { Text("Group Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth()) }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    (initial ?: StudyGroup(name = name)).copy(
                        name = name.trim(),
                        subjectId = subjectId,
                        membersCsv = members.trim(),
                        objectives = objectives.trim(),
                        sharedSessionPlan = sessionPlan.trim(),
                        groupNotes = groupNotes.trim()
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
