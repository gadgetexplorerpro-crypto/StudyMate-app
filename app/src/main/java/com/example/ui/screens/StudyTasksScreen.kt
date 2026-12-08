package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.StudyTask
import com.example.data.local.entity.Subject
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.viewmodel.StudyMateViewModel

@Composable
fun StudyTasksScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit
) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }

    val today = remember { DateTimeUtils.todayEpochDay() }
    var filterTab by remember { mutableStateOf("TODAY") } // TODAY, TOMORROW, WEEK, UPCOMING, UNFINISHED, COMPLETED
    var editingTask by remember { mutableStateOf<StudyTask?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val todayTasks = remember(tasks, today) { tasks.filter { it.scheduledEpochDay == today } }
    val todayProgress = if (todayTasks.isEmpty()) 0f else todayTasks.count { it.isCompleted }.toFloat() / todayTasks.size.toFloat()

    val filtered = remember(tasks, filterTab, today) {
        when (filterTab) {
            "TODAY" -> tasks.filter { it.scheduledEpochDay == today }
            "TOMORROW" -> tasks.filter { it.scheduledEpochDay == today + 1L }
            "WEEK" -> tasks.filter { it.scheduledEpochDay in today..(today + 6L) }
            "UPCOMING" -> tasks.filter { !it.isCompleted && it.scheduledEpochDay > today }
            "UNFINISHED" -> tasks.filter { !it.isCompleted && it.scheduledEpochDay < today }
            "COMPLETED" -> tasks.filter { it.isCompleted }
            else -> tasks
        }
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Study Planner & Tasks",
                subtitle = "${todayTasks.count { it.isCompleted }}/${todayTasks.size} completed today",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingTask = null; showEditor = true },
                modifier = Modifier.testTag("add_task_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Study Task")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudyCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Daily Plan Progress", style = MaterialTheme.typography.titleSmall)
                        Text("${(todayProgress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { todayProgress }, modifier = Modifier.fillMaxWidth().height(7.dp))
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        listOf(
                            "TODAY" to "Today",
                            "TOMORROW" to "Tomorrow",
                            "WEEK" to "This Week",
                            "UPCOMING" to "Upcoming",
                            "UNFINISHED" to "Unfinished",
                            "COMPLETED" to "Completed"
                        )
                    ) { (key, label) ->
                        FilterChip(selected = filterTab == key, onClick = { filterTab = key }, label = { Text(label) })
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.TaskAlt,
                        title = "No tasks in this bucket",
                        description = "Create study tasks with priorities, time estimates, and easy rescheduling.",
                        actionLabel = "Add Study Task",
                        onAction = { editingTask = null; showEditor = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { task ->
                    val subj = subjectMap[task.subjectId]
                    StudyCard(onClick = { editingTask = task; showEditor = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = task.isCompleted,
                                onCheckedChange = { viewModel.toggleTaskCompletion(task) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                )
                                Text(
                                    "${DateTimeUtils.formatShortEpochDay(task.scheduledEpochDay)} • ${task.estimatedMinutes}m" +
                                        (subj?.let { " • ${it.name}" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(task.priority)
                            if (!task.isCompleted) {
                                IconButton(onClick = { viewModel.rescheduleTask(task, today + 1L) }) {
                                    Icon(Icons.Outlined.EventRepeat, contentDescription = "Reschedule to tomorrow")
                                }
                            }
                            IconButton(onClick = { viewModel.deleteTask(task) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete task")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showEditor) {
        TaskEditorDialog(
            initial = editingTask,
            defaultEpochDay = if (filterTab == "TOMORROW") today + 1L else today,
            subjects = subjects.filter { !it.isArchived },
            onDismiss = { showEditor = false },
            onSave = { task -> viewModel.saveTask(task) { showEditor = false } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskEditorDialog(
    initial: StudyTask?,
    defaultEpochDay: Long,
    subjects: List<Subject>,
    onDismiss: () -> Unit,
    onSave: (StudyTask) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var subjectId by remember { mutableStateOf(initial?.subjectId) }
    var epochDay by remember { mutableLongStateOf(initial?.scheduledEpochDay ?: defaultEpochDay) }
    var priority by remember { mutableStateOf(initial?.priority ?: "MEDIUM") }
    var estMinutes by remember { mutableStateOf((initial?.estimatedMinutes ?: 30).toString()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Study Task" else "Edit Study Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("task_title_input")
                )
                if (subjects.isNotEmpty()) {
                    SubjectPickerRow(subjects = subjects, selectedSubjectId = subjectId, onSelect = { subjectId = it })
                }
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Date: ${DateTimeUtils.formatEpochDay(epochDay)}")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LOW", "MEDIUM", "HIGH").forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) })
                    }
                }
                OutlinedTextField(
                    value = estMinutes,
                    onValueChange = { estMinutes = it.filter(Char::isDigit) },
                    label = { Text("Estimated Minutes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Notes (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: StudyTask(title = title, scheduledEpochDay = epochDay)).copy(
                            title = title.trim(),
                            description = description.trim(),
                            subjectId = subjectId,
                            scheduledEpochDay = epochDay,
                            priority = priority,
                            estimatedMinutes = (estMinutes.toIntOrNull() ?: 30).coerceIn(5, 480)
                        )
                    )
                },
                modifier = Modifier.testTag("save_task_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = DateTimeUtils.epochDayToStartMillis(epochDay))
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { epochDay = DateTimeUtils.millisToEpochDay(it) }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}
