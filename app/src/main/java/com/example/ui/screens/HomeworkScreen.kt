package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.Assignment
import com.example.data.local.entity.Subject
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.StudyMateViewModel
import org.json.JSONArray

@Composable
fun HomeworkScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit
) {
    val assignments by viewModel.assignments.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }

    var statusFilter by remember { mutableStateOf("ACTIVE") } // ACTIVE, ALL, COMPLETED, OVERDUE
    var subjectFilter by remember { mutableStateOf<Long?>(null) }
    var sortByPriority by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Assignment?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Assignment?>(null) }

    val filtered = remember(assignments, statusFilter, subjectFilter, sortByPriority) {
        val priorityRank = mapOf("URGENT" to 0, "HIGH" to 1, "MEDIUM" to 2, "LOW" to 3)
        assignments.filter { a ->
            val isDone = a.status == "COMPLETED" || a.status == "SUBMITTED"
            val isOverdue = !isDone && DateTimeUtils.daysUntil(a.dueDateMillis) < 0
            val matchStatus = when (statusFilter) {
                "ACTIVE" -> !isDone
                "COMPLETED" -> isDone
                "OVERDUE" -> isOverdue
                else -> true
            }
            val matchSubject = subjectFilter == null || a.subjectId == subjectFilter
            matchStatus && matchSubject
        }.let { list ->
            if (sortByPriority) list.sortedWith(compareBy({ priorityRank[it.priority] ?: 2 }, { it.dueDateMillis }))
            else list.sortedBy { it.dueDateMillis }
        }
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Homework & Assignments",
                subtitle = "${assignments.count { it.status != "COMPLETED" && it.status != "SUBMITTED" }} pending",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { sortByPriority = !sortByPriority }) {
                        Icon(
                            if (sortByPriority) Icons.Outlined.PriorityHigh else Icons.Outlined.Sort,
                            contentDescription = "Toggle sort by priority or deadline"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showEditor = true },
                modifier = Modifier.testTag("add_homework_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Assignment")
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
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("ACTIVE" to "Pending", "OVERDUE" to "Overdue", "COMPLETED" to "Completed", "ALL" to "All")) { (k, label) ->
                        FilterChip(selected = statusFilter == k, onClick = { statusFilter = k }, label = { Text(label) })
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
            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Assignment,
                        title = "No assignments in this view",
                        description = "Track homework deadlines, priorities, reminders, and file attachments here.",
                        actionLabel = "Add Homework",
                        onAction = { editing = null; showEditor = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val isDone = item.status == "COMPLETED" || item.status == "SUBMITTED"
                    val daysLeft = DateTimeUtils.daysUntil(item.dueDateMillis)
                    val isOverdue = !isDone && daysLeft < 0
                    val subj = subjectMap[item.subjectId]
                    val attachCount = remember(item.attachmentsJson) {
                        runCatching { JSONArray(item.attachmentsJson).length() }.getOrDefault(0)
                    }

                    StudyCard(onClick = { editing = item; showEditor = true }) {
                        Row(verticalAlignment = Alignment.Top) {
                            Checkbox(
                                checked = isDone,
                                onCheckedChange = { checked ->
                                    viewModel.saveAssignment(
                                        item.copy(status = if (checked) "COMPLETED" else "IN_PROGRESS")
                                    )
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (subj != null) {
                                        SubjectDot(subj.colorArgb, 8)
                                        Text(subj.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        text = "Due ${DateTimeUtils.formatDate(item.dueDateMillis)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        color = if (isOverdue) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (item.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        text = if (isOverdue) "OVERDUE" else item.status.replace('_', ' '),
                                        containerColor = when {
                                            isOverdue -> MaterialTheme.colorScheme.errorContainer
                                            isDone -> SuccessGreen.copy(alpha = 0.14f)
                                            else -> MaterialTheme.colorScheme.primaryContainer
                                        },
                                        contentColor = when {
                                            isOverdue -> DangerRed
                                            isDone -> SuccessGreen
                                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                                        }
                                    )
                                    StatusPill(
                                        text = item.priority,
                                        containerColor = if (item.priority == "URGENT" || item.priority == "HIGH") WarningAmber.copy(alpha = 0.15f)
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = if (item.priority == "URGENT" || item.priority == "HIGH") WarningAmber
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (attachCount > 0) {
                                        StatusPill(text = "$attachCount file(s)")
                                    }
                                }
                            }
                            IconButton(onClick = { deleting = item }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete assignment")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showEditor) {
        AssignmentEditorDialog(
            initial = editing,
            subjects = subjects.filter { !it.isArchived },
            onDismiss = { showEditor = false },
            onSave = { a -> viewModel.saveAssignment(a) { showEditor = false } }
        )
    }

    deleting?.let { a ->
        ConfirmDialog(
            title = "Delete Assignment?",
            message = "Delete '${a.title}' permanently?",
            onConfirm = { viewModel.deleteAssignment(a); deleting = null },
            onDismiss = { deleting = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssignmentEditorDialog(
    initial: Assignment?,
    subjects: List<Subject>,
    onDismiss: () -> Unit,
    onSave: (Assignment) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var subjectId by remember { mutableStateOf(initial?.subjectId) }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var dueMillis by remember { mutableLongStateOf(initial?.dueDateMillis ?: (System.currentTimeMillis() + 3L * 86_400_000L)) }
    var priority by remember { mutableStateOf(initial?.priority ?: "MEDIUM") }
    var status by remember { mutableStateOf(initial?.status ?: "NOT_STARTED") }
    var enableReminder by remember { mutableStateOf(initial?.reminderMillis != null) }
    var attachments by remember {
        mutableStateOf(
            runCatching {
                val arr = JSONArray(initial?.attachmentsJson ?: "[]")
                List(arr.length()) { arr.getString(it) }
            }.getOrDefault(emptyList())
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val attachLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) attachments = attachments + uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Homework" else "Edit Homework") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 470.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Assignment Title *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("homework_title_input")
                    )
                }
                if (subjects.isNotEmpty()) {
                    item {
                        Text("Subject", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(4.dp))
                        SubjectPickerRow(subjects = subjects, selectedSubjectId = subjectId, onSelect = { subjectId = it })
                    }
                }
                item {
                    OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Due Date: ${DateTimeUtils.formatDate(dueMillis)}")
                    }
                }
                item {
                    Text("Priority", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("LOW", "MEDIUM", "HIGH", "URGENT")) { p ->
                            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) })
                        }
                    }
                }
                item {
                    Text("Status", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("NOT_STARTED", "IN_PROGRESS", "COMPLETED", "SUBMITTED")) { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.replace('_', ' ')) })
                        }
                    }
                }
                item {
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Remind 24h before deadline", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = enableReminder, onCheckedChange = { enableReminder = it })
                    }
                }
                item {
                    OutlinedButton(onClick = { attachLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Attach File (${attachments.size} attached)")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val arr = JSONArray().apply { attachments.forEach { put(it) } }
                    val reminder = if (enableReminder) (dueMillis - 86_400_000L).coerceAtLeast(System.currentTimeMillis() + 60_000L) else null
                    onSave(
                        (initial ?: Assignment(title = title, dueDateMillis = dueMillis)).copy(
                            title = title.trim(),
                            subjectId = subjectId,
                            description = description.trim(),
                            dueDateMillis = dueMillis,
                            priority = priority,
                            status = status,
                            attachmentsJson = arr.toString(),
                            notes = notes.trim(),
                            reminderMillis = reminder
                        )
                    )
                },
                modifier = Modifier.testTag("save_homework_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dueMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { dueMillis = it }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = state)
        }
    }
}
