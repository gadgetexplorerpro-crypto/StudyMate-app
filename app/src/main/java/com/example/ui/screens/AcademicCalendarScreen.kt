package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.CalendarEvent
import com.example.data.local.entity.Subject
import com.example.domain.DateTimeUtils
import com.example.notifications.ReminderNotificationHelper
import com.example.ui.components.*
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.StudyMateViewModel
import java.util.Calendar

private data class UnifiedAgendaItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val rawEvent: CalendarEvent? = null
)

@Composable
fun AcademicCalendarScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val timetable by viewModel.timetable.collectAsStateWithLifecycle()
    val assignments by viewModel.assignments.collectAsStateWithLifecycle()
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val events by viewModel.calendarEvents.collectAsStateWithLifecycle()
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }

    var viewMode by remember { mutableStateOf("WEEK") } // DAY, WEEK, MONTH
    var selectedEpochDay by remember { mutableLongStateOf(DateTimeUtils.todayEpochDay()) }
    var editingEvent by remember { mutableStateOf<CalendarEvent?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var hasNotifPerm by remember { mutableStateOf(ReminderNotificationHelper.hasNotificationPermission(context)) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasNotifPerm = granted }

    fun agendaForDay(epochDay: Long): List<UnifiedAgendaItem> {
        val list = mutableListOf<UnifiedAgendaItem>()
        val dow = DateTimeUtils.dayOfWeekFromEpochDay(epochDay)
        timetable.filter { it.dayOfWeek == dow }.sortedBy { it.startMinutes }.forEach { cls ->
            val subjName = subjectMap[cls.subjectId]?.name ?: "Class"
            list.add(
                UnifiedAgendaItem(
                    id = "cls_${cls.id}_$epochDay",
                    title = subjName,
                    subtitle = "${DateTimeUtils.formatMinutesOfDay(cls.startMinutes)}–${DateTimeUtils.formatMinutesOfDay(cls.endMinutes)} ${cls.classroom}",
                    badge = "CLASS"
                )
            )
        }
        assignments.filter { DateTimeUtils.millisToEpochDay(it.dueDateMillis) == epochDay }.forEach { hw ->
            list.add(
                UnifiedAgendaItem(
                    id = "hw_${hw.id}",
                    title = hw.title,
                    subtitle = "${subjectMap[hw.subjectId]?.name ?: "General"} • ${hw.status.replace('_', ' ')}",
                    badge = "HOMEWORK"
                )
            )
        }
        exams.filter { DateTimeUtils.millisToEpochDay(it.examDateMillis) == epochDay }.forEach { ex ->
            list.add(
                UnifiedAgendaItem(
                    id = "ex_${ex.id}",
                    title = ex.name,
                    subtitle = "${DateTimeUtils.formatMinutesOfDay(ex.startMinutes)} • ${ex.location.ifBlank { "Exam" }}",
                    badge = "EXAM"
                )
            )
        }
        tasks.filter { it.scheduledEpochDay == epochDay }.forEach { t ->
            list.add(
                UnifiedAgendaItem(
                    id = "task_${t.id}",
                    title = t.title,
                    subtitle = "${t.estimatedMinutes}m • ${if (t.isCompleted) "Done" else t.priority}",
                    badge = "TASK"
                )
            )
        }
        events.filter { DateTimeUtils.millisToEpochDay(it.startMillis) == epochDay }.forEach { ev ->
            list.add(
                UnifiedAgendaItem(
                    id = "ev_${ev.id}",
                    title = ev.title,
                    subtitle = "${DateTimeUtils.formatDateTime(ev.startMillis)} • ${ev.recurrenceRule}",
                    badge = ev.eventType,
                    rawEvent = ev
                )
            )
        }
        return list
    }

    val selectedAgenda = remember(selectedEpochDay, timetable, assignments, exams, tasks, events) {
        agendaForDay(selectedEpochDay)
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Academic Calendar",
                subtitle = DateTimeUtils.formatEpochDay(selectedEpochDay),
                onBack = onBack,
                actions = {
                    TextButton(onClick = { selectedEpochDay = DateTimeUtils.todayEpochDay() }) { Text("Today") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingEvent = null; showEditor = true },
                modifier = Modifier.testTag("add_event_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Event")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    StudyCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Enable notifications to receive class, exam, and event reminders.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }) { Text("Allow") }
                        }
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DAY" to "Day", "WEEK" to "Week", "MONTH" to "Month").forEach { (k, lbl) ->
                            FilterChip(selected = viewMode == k, onClick = { viewMode = k }, label = { Text(lbl) })
                        }
                    }
                    Row {
                        IconButton(onClick = { selectedEpochDay -= if (viewMode == "MONTH") 28L else if (viewMode == "WEEK") 7L else 1L }) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous date")
                        }
                        IconButton(onClick = { selectedEpochDay += if (viewMode == "MONTH") 28L else if (viewMode == "WEEK") 7L else 1L }) {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = "Next date")
                        }
                    }
                }
            }

            if (viewMode == "WEEK") {
                item {
                    val startOfWeek = selectedEpochDay - (DateTimeUtils.dayOfWeekFromEpochDay(selectedEpochDay) - 1)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        for (i in 0..6) {
                            val d = startOfWeek + i
                            val isSelected = d == selectedEpochDay
                            val cal = Calendar.getInstance().apply { timeInMillis = DateTimeUtils.epochDayToStartMillis(d) }
                            val dayNum = cal.get(Calendar.DAY_OF_MONTH)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                    .clickable { selectedEpochDay = d }
                                    .padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    DateTimeUtils.dayOfWeekName(i + 1, short = true),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    dayNum.toString(),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            } else if (viewMode == "MONTH") {
                item {
                    StudyCard {
                        val cal = Calendar.getInstance().apply {
                            timeInMillis = DateTimeUtils.epochDayToStartMillis(selectedEpochDay)
                            set(Calendar.DAY_OF_MONTH, 1)
                        }
                        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                        val firstEpoch = DateTimeUtils.millisToEpochDay(cal.timeInMillis)
                        val leadingOffset = DateTimeUtils.dayOfWeekFromEpochDay(firstEpoch) - 1
                        val totalCells = leadingOffset + daysInMonth
                        val rows = (totalCells + 6) / 7
                        Row(Modifier.fillMaxWidth()) {
                            (1..7).forEach { dow ->
                                Text(
                                    DateTimeUtils.dayOfWeekName(dow, short = true).take(2),
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        for (r in 0 until rows) {
                            Row(Modifier.fillMaxWidth()) {
                                for (c in 0..6) {
                                    val idx = r * 7 + c - leadingOffset
                                    if (idx in 0 until daysInMonth) {
                                        val cellDay = firstEpoch + idx
                                        val isSel = cellDay == selectedEpochDay
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp)
                                                .clip(CircleShape)
                                                .background(if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                                .clickable { selectedEpochDay = cellDay },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                "${idx + 1}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal),
                                                color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    } else {
                                        Spacer(Modifier.weight(1f).height(38.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { SectionHeader("Schedule for ${DateTimeUtils.formatEpochDay(selectedEpochDay)}") }

            if (selectedAgenda.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Event,
                        title = "Nothing scheduled for this day",
                        description = "Classes, homework deadlines, exams, tasks, and custom events automatically appear here.",
                        actionLabel = "Add Event",
                        onAction = { editingEvent = null; showEditor = true }
                    )
                }
            } else {
                items(selectedAgenda, key = { it.id }) { item ->
                    StudyCard(
                        onClick = item.rawEvent?.let { ev -> { editingEvent = ev; showEditor = true } }
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                StatusPill(item.badge)
                                Spacer(Modifier.height(6.dp))
                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (item.rawEvent != null) {
                                IconButton(onClick = { viewModel.deleteCalendarEvent(item.rawEvent) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete event")
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showEditor) {
        EventEditorDialog(
            initial = editingEvent,
            defaultEpochDay = selectedEpochDay,
            subjects = subjects.filter { !it.isArchived },
            onDismiss = { showEditor = false },
            onSave = { ev -> viewModel.saveCalendarEvent(ev) { showEditor = false } }
        )
    }
}

@Composable
private fun EventEditorDialog(
    initial: CalendarEvent?,
    defaultEpochDay: Long,
    subjects: List<Subject>,
    onDismiss: () -> Unit,
    onSave: (CalendarEvent) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var eventType by remember { mutableStateOf(initial?.eventType ?: "REVISION") }
    var subjectId by remember { mutableStateOf(initial?.subjectId) }
    var recurrence by remember { mutableStateOf(initial?.recurrenceRule ?: "NONE") }
    var hourText by remember { mutableStateOf("10") }
    var remindBefore by remember { mutableStateOf((initial?.reminderMinutesBefore ?: 15).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Calendar Event" else "Edit Event") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("STUDY_SESSION", "REVISION", "PERSONAL", "CUSTOM").forEach { t ->
                        item { FilterChip(selected = eventType == t, onClick = { eventType = t }, label = { Text(t.replace('_', ' ')) }) }
                    }
                }
                if (subjects.isNotEmpty()) {
                    SubjectPickerRow(subjects = subjects, selectedSubjectId = subjectId, onSelect = { subjectId = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = hourText, onValueChange = { hourText = it.filter(Char::isDigit).take(2) }, label = { Text("Hour (0-23)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = remindBefore, onValueChange = { remindBefore = it.filter(Char::isDigit) }, label = { Text("Remind (m)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("NONE", "DAILY", "WEEKLY", "MONTHLY").forEach { r ->
                        item { FilterChip(selected = recurrence == r, onClick = { recurrence = r }, label = { Text(r) }) }
                    }
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                val h = (hourText.toIntOrNull() ?: 10).coerceIn(0, 23)
                val startMillis = DateTimeUtils.epochDayToStartMillis(defaultEpochDay) + h * 3_600_000L
                onSave(
                    (initial ?: CalendarEvent(title = title, startMillis = startMillis, endMillis = startMillis + 3_600_000L)).copy(
                        title = title.trim(),
                        description = description.trim(),
                        subjectId = subjectId,
                        eventType = eventType,
                        startMillis = startMillis,
                        endMillis = startMillis + 3_600_000L,
                        recurrenceRule = recurrence,
                        reminderMinutesBefore = remindBefore.toIntOrNull()?.takeIf { it > 0 }
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
