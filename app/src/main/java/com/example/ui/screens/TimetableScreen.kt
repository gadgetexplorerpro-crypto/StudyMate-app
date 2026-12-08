package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.Subject
import com.example.data.local.entity.TimetableEntry
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.StudyMateViewModel

@Composable
fun TimetableScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit,
    onOpenSubjects: () -> Unit
) {
    val entries by viewModel.timetable.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }

    val scheduleNames = remember(entries) {
        val names = entries.map { it.scheduleName }.distinct()
        if (names.isEmpty()) listOf("Current Semester") else names
    }
    var activeSchedule by remember(scheduleNames) { mutableStateOf(scheduleNames.first()) }
    var viewMode by remember { mutableStateOf("DAILY") } // DAILY, WEEKLY
    var selectedDay by remember { mutableIntStateOf(DateTimeUtils.todayDayOfWeek()) }
    var editingEntry by remember { mutableStateOf<TimetableEntry?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var conflictDialogData by remember { mutableStateOf<Pair<TimetableEntry, List<TimetableEntry>>?>(null) }
    var deletingEntry by remember { mutableStateOf<TimetableEntry?>(null) }

    val scheduleEntries = remember(entries, activeSchedule) {
        entries.filter { it.scheduleName == activeSchedule }
    }
    val todayEpoch = remember { DateTimeUtils.todayEpochDay() }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Timetable",
                subtitle = activeSchedule,
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingEntry = null; showEditor = true },
                modifier = Modifier.testTag("add_class_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Class")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // View Mode & Schedule Selector
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = viewMode == "DAILY", onClick = { viewMode = "DAILY" }, label = { Text("Daily") })
                        FilterChip(selected = viewMode == "WEEKLY", onClick = { viewMode = "WEEKLY" }, label = { Text("Weekly") })
                    }
                    if (scheduleNames.size > 1) {
                        var expanded by remember { mutableStateOf(false) }
                        Box {
                            AssistChip(onClick = { expanded = true }, label = { Text(activeSchedule, maxLines = 1) })
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                scheduleNames.forEach { name ->
                                    DropdownMenuItem(text = { Text(name) }, onClick = { activeSchedule = name; expanded = false })
                                }
                            }
                        }
                    }
                }
            }

            if (viewMode == "DAILY") {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items((1..7).toList()) { dow ->
                            FilterChip(
                                selected = selectedDay == dow,
                                onClick = { selectedDay = dow },
                                label = { Text(DateTimeUtils.dayOfWeekName(dow, short = true)) }
                            )
                        }
                    }
                }
                val dayClasses = scheduleEntries.filter { it.dayOfWeek == selectedDay }.sortedBy { it.startMinutes }
                if (dayClasses.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.ViewWeek,
                            title = "No classes on ${DateTimeUtils.dayOfWeekName(selectedDay)}",
                            description = if (subjects.isEmpty()) "Add a subject first, then schedule your classes." else "Tap + to add classes with automatic overlap detection.",
                            actionLabel = if (subjects.isEmpty()) "Add Subject" else "Add Class",
                            onAction = { if (subjects.isEmpty()) onOpenSubjects() else { editingEntry = null; showEditor = true } }
                        )
                    }
                } else {
                    items(dayClasses, key = { it.id }) { entry ->
                        TimetableEntryCard(
                            entry = entry,
                            subject = subjectMap[entry.subjectId],
                            completedToday = entry.lastCompletedEpochDay == todayEpoch,
                            onToggleCompleted = { viewModel.markClassCompletedToday(entry) },
                            onEdit = { editingEntry = entry; showEditor = true },
                            onDelete = { deletingEntry = entry }
                        )
                    }
                }
            } else {
                // Weekly overview grouped by day
                (1..7).forEach { dow ->
                    val dayList = scheduleEntries.filter { it.dayOfWeek == dow }.sortedBy { it.startMinutes }
                    if (dayList.isNotEmpty()) {
                        item(key = "day_header_$dow") {
                            Text(
                                text = DateTimeUtils.dayOfWeekName(dow),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(dayList, key = { it.id }) { entry ->
                            TimetableEntryCard(
                                entry = entry,
                                subject = subjectMap[entry.subjectId],
                                completedToday = entry.lastCompletedEpochDay == todayEpoch,
                                onToggleCompleted = { viewModel.markClassCompletedToday(entry) },
                                onEdit = { editingEntry = entry; showEditor = true },
                                onDelete = { deletingEntry = entry }
                            )
                        }
                    }
                }
                if (scheduleEntries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.CalendarViewWeek,
                            title = "Weekly timetable is empty",
                            description = "Create classes across the week to see your full schedule at a glance.",
                            actionLabel = if (subjects.isEmpty()) "Add Subject First" else "Add Class",
                            onAction = { if (subjects.isEmpty()) onOpenSubjects() else { editingEntry = null; showEditor = true } }
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showEditor) {
        TimetableEditorDialog(
            initial = editingEntry,
            defaultDay = selectedDay,
            defaultSchedule = activeSchedule,
            subjects = subjects.filter { !it.isArchived },
            onDismiss = { showEditor = false },
            onNeedSubject = { showEditor = false; onOpenSubjects() },
            onSave = { candidate ->
                viewModel.saveTimetableEntry(
                    entry = candidate,
                    allowConflictOverride = false,
                    onConflict = { conflicts ->
                        conflictDialogData = candidate to conflicts
                    },
                    onSaved = {
                        activeSchedule = candidate.scheduleName
                        showEditor = false
                    }
                )
            }
        )
    }

    conflictDialogData?.let { (candidate, conflicts) ->
        val conflictDesc = conflicts.joinToString("\n") { c ->
            val name = subjectMap[c.subjectId]?.name ?: "Class"
            "• $name (${DateTimeUtils.formatMinutesOfDay(c.startMinutes)}–${DateTimeUtils.formatMinutesOfDay(c.endMinutes)})"
        }
        ConfirmDialog(
            title = "Schedule Overlap Detected",
            message = "This class overlaps with:\n$conflictDesc\n\nSave anyway?",
            confirmLabel = "Save Anyway",
            isDestructive = false,
            onConfirm = {
                viewModel.saveTimetableEntry(candidate, allowConflictOverride = true, onSaved = {
                    activeSchedule = candidate.scheduleName
                    showEditor = false
                    conflictDialogData = null
                })
            },
            onDismiss = { conflictDialogData = null }
        )
    }

    deletingEntry?.let { entry ->
        ConfirmDialog(
            title = "Delete Class?",
            message = "Remove this class from your timetable?",
            onConfirm = { viewModel.deleteTimetableEntry(entry); deletingEntry = null },
            onDismiss = { deletingEntry = null }
        )
    }
}

@Composable
private fun TimetableEntryCard(
    entry: TimetableEntry,
    subject: Subject?,
    completedToday: Boolean,
    onToggleCompleted: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    StudyCard(onClick = onEdit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color(entry.colorArgb))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subject?.name ?: "Class",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${DateTimeUtils.formatMinutesOfDay(entry.startMinutes)} – ${DateTimeUtils.formatMinutesOfDay(entry.endMinutes)} • ${entry.repeatSchedule}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
                val info = listOfNotNull(
                    entry.classroom.takeIf { it.isNotBlank() }?.let { "Room $it" },
                    entry.teacherName.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (info.isNotBlank()) {
                    Text(info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Checkbox(checked = completedToday, onCheckedChange = { onToggleCompleted() })
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete class")
            }
        }
    }
}

@Composable
private fun TimetableEditorDialog(
    initial: TimetableEntry?,
    defaultDay: Int,
    defaultSchedule: String,
    subjects: List<Subject>,
    onDismiss: () -> Unit,
    onNeedSubject: () -> Unit,
    onSave: (TimetableEntry) -> Unit
) {
    if (subjects.isEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Add a Subject First") },
            text = { Text("Create at least one subject before adding classes to your timetable.") },
            confirmButton = { Button(onClick = onNeedSubject) { Text("Go to Subjects") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
        )
        return
    }
    var subjectId by remember { mutableLongStateOf(initial?.subjectId ?: subjects.first().id) }
    var scheduleName by remember { mutableStateOf(initial?.scheduleName ?: defaultSchedule) }
    var dayOfWeek by remember { mutableIntStateOf(initial?.dayOfWeek ?: defaultDay) }
    var startHour by remember { mutableStateOf(((initial?.startMinutes ?: 540) / 60).toString()) }
    var startMin by remember { mutableStateOf(((initial?.startMinutes ?: 540) % 60).toString().padStart(2, '0')) }
    var endHour by remember { mutableStateOf(((initial?.endMinutes ?: 600) / 60).toString()) }
    var endMin by remember { mutableStateOf(((initial?.endMinutes ?: 600) % 60).toString().padStart(2, '0')) }
    var teacher by remember { mutableStateOf(initial?.teacherName ?: (subjects.firstOrNull { it.id == subjectId }?.teacherName ?: "")) }
    var classroom by remember { mutableStateOf(initial?.classroom ?: "") }
    var repeatRule by remember { mutableStateOf(initial?.repeatSchedule ?: "Weekly") }
    var reminderMin by remember { mutableStateOf((initial?.reminderMinutesBefore ?: 15).toString()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Class" else "Edit Class") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text("Subject", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    SubjectPickerRow(
                        subjects = subjects,
                        selectedSubjectId = subjectId,
                        onSelect = { id ->
                            if (id != null) {
                                subjectId = id
                                val t = subjects.firstOrNull { it.id == id }?.teacherName
                                if (teacher.isBlank() && !t.isNullOrBlank()) teacher = t
                            }
                        },
                        allowNone = false
                    )
                }
                item {
                    Text("Day of Week", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items((1..7).toList()) { dow ->
                            FilterChip(
                                selected = dayOfWeek == dow,
                                onClick = { dayOfWeek = dow },
                                label = { Text(DateTimeUtils.dayOfWeekName(dow, short = true)) }
                            )
                        }
                    }
                }
                item {
                    Text("Start Time (24h HH:MM)", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = startHour, onValueChange = { startHour = it.filter(Char::isDigit).take(2) }, label = { Text("Hr") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = startMin, onValueChange = { startMin = it.filter(Char::isDigit).take(2) }, label = { Text("Min") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Text("End Time (24h HH:MM)", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = endHour, onValueChange = { endHour = it.filter(Char::isDigit).take(2) }, label = { Text("Hr") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = endMin, onValueChange = { endMin = it.filter(Char::isDigit).take(2) }, label = { Text("Min") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    OutlinedTextField(value = classroom, onValueChange = { classroom = it }, label = { Text("Classroom / Building") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = teacher, onValueChange = { teacher = it }, label = { Text("Teacher") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = scheduleName, onValueChange = { scheduleName = it }, label = { Text("Schedule / Term") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = reminderMin, onValueChange = { reminderMin = it.filter(Char::isDigit) }, label = { Text("Remind (m)") }, singleLine = true, modifier = Modifier.weight(0.7f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Weekly", "Bi-weekly", "Custom").forEach { r ->
                            FilterChip(selected = repeatRule == r, onClick = { repeatRule = r }, label = { Text(r) })
                        }
                    }
                }
                item {
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Class Notes") }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sMin = (startHour.toIntOrNull() ?: 9).coerceIn(0, 23) * 60 + (startMin.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val eMin = (endHour.toIntOrNull() ?: 10).coerceIn(0, 23) * 60 + (endMin.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val subjColor = subjects.firstOrNull { it.id == subjectId }?.colorArgb ?: 0xFF3651B5L
                    onSave(
                        (initial ?: TimetableEntry(subjectId = subjectId, dayOfWeek = dayOfWeek, startMinutes = sMin, endMinutes = eMin)).copy(
                            subjectId = subjectId,
                            scheduleName = scheduleName.ifBlank { "Current Semester" },
                            dayOfWeek = dayOfWeek,
                            startMinutes = sMin,
                            endMinutes = eMin,
                            teacherName = teacher.trim(),
                            classroom = classroom.trim(),
                            colorArgb = subjColor,
                            repeatSchedule = repeatRule,
                            notes = notes.trim(),
                            reminderMinutesBefore = reminderMin.toIntOrNull() ?: 0
                        )
                    )
                },
                modifier = Modifier.testTag("save_class_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
