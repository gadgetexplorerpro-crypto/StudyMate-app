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
import com.example.data.local.entity.Exam
import com.example.data.local.entity.Subject
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.StudyMateViewModel
import org.json.JSONArray
import org.json.JSONObject

data class ExamChecklistItem(val text: String, val done: Boolean)

private fun parseChecklist(json: String): List<ExamChecklistItem> = runCatching {
    val arr = JSONArray(json)
    List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        ExamChecklistItem(obj.getString("text"), obj.optBoolean("done", false))
    }
}.getOrDefault(emptyList())

private fun serializeChecklist(items: List<ExamChecklistItem>): String =
    JSONArray().apply {
        items.forEach { item ->
            put(JSONObject().apply { put("text", item.text); put("done", item.done) })
        }
    }.toString()

@Composable
fun ExamsScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit
) {
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }

    var tab by remember { mutableStateOf("UPCOMING") } // UPCOMING, COMPLETED
    var editingExam by remember { mutableStateOf<Exam?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deletingExam by remember { mutableStateOf<Exam?>(null) }

    val filtered = remember(exams, tab) {
        if (tab == "COMPLETED") exams.filter { it.preparationStatus == "COMPLETED" }.sortedByDescending { it.examDateMillis }
        else exams.filter { it.preparationStatus != "COMPLETED" }.sortedBy { it.examDateMillis }
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Exam Planner",
                subtitle = "${exams.count { it.preparationStatus != "COMPLETED" }} upcoming",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingExam = null; showEditor = true },
                modifier = Modifier.testTag("add_exam_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Exam")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == "UPCOMING", onClick = { tab = "UPCOMING" }, label = { Text("Upcoming") })
                    FilterChip(selected = tab == "COMPLETED", onClick = { tab = "COMPLETED" }, label = { Text("Completed / History") })
                }
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.EventNote,
                        title = if (tab == "UPCOMING") "No upcoming exams scheduled" else "No completed exams recorded",
                        description = "Add your exam dates, locations, revision checklists, and reminders.",
                        actionLabel = "Add Exam",
                        onAction = { editingExam = null; showEditor = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { exam ->
                    val daysLeft = DateTimeUtils.daysUntil(exam.examDateMillis)
                    val checklist = remember(exam.checklistJson) { parseChecklist(exam.checklistJson) }
                    val doneCount = checklist.count { it.done }
                    val subj = subjectMap[exam.subjectId]

                    StudyCard(onClick = { editingExam = exam; showEditor = true }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exam.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${subj?.name ?: "General"} • ${DateTimeUtils.formatDate(exam.examDateMillis)} at ${DateTimeUtils.formatMinutesOfDay(exam.startMinutes)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (exam.preparationStatus != "COMPLETED") {
                                StatusPill(
                                    text = when {
                                        daysLeft < 0 -> "${-daysLeft}d ago"
                                        daysLeft == 0L -> "Today"
                                        else -> "${daysLeft}d left"
                                    },
                                    containerColor = when {
                                        daysLeft <= 3L -> DangerRed.copy(alpha = 0.14f)
                                        daysLeft <= 10L -> WarningAmber.copy(alpha = 0.16f)
                                        else -> MaterialTheme.colorScheme.primaryContainer
                                    },
                                    contentColor = when {
                                        daysLeft <= 3L -> DangerRed
                                        daysLeft <= 10L -> WarningAmber
                                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                            } else {
                                StatusPill(
                                    text = exam.obtainedMarks?.let { "${it.toInt()}/${exam.totalMarks.toInt()}" } ?: "Completed",
                                    containerColor = SuccessGreen.copy(alpha = 0.14f),
                                    contentColor = SuccessGreen
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        val details = listOfNotNull(
                            "${exam.durationMinutes} min",
                            "Total ${exam.totalMarks.toInt()} marks",
                            exam.location.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (exam.revisionSchedule.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Revision Plan: ${exam.revisionSchedule}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        if (checklist.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text("Preparation Checklist ($doneCount/${checklist.size})", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { doneCount.toFloat() / checklist.size.toFloat() },
                                modifier = Modifier.fillMaxWidth().height(6.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            checklist.forEachIndexed { idx, item ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = item.done,
                                        onCheckedChange = { checked ->
                                            val updatedList = checklist.toMutableList().apply {
                                                this[idx] = item.copy(done = checked)
                                            }
                                            viewModel.saveExam(exam.copy(checklistJson = serializeChecklist(updatedList)))
                                        }
                                    )
                                    Text(
                                        text = item.text,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { editingExam = exam; showEditor = true }) { Text("Edit") }
                            TextButton(onClick = { deletingExam = exam }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showEditor) {
        ExamEditorDialog(
            initial = editingExam,
            subjects = subjects.filter { !it.isArchived },
            onDismiss = { showEditor = false },
            onSave = { ex -> viewModel.saveExam(ex) { showEditor = false } }
        )
    }

    deletingExam?.let { ex ->
        ConfirmDialog(
            title = "Delete Exam?",
            message = "Delete '${ex.name}' and its checklist?",
            onConfirm = { viewModel.deleteExam(ex); deletingExam = null },
            onDismiss = { deletingExam = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamEditorDialog(
    initial: Exam?,
    subjects: List<Subject>,
    onDismiss: () -> Unit,
    onSave: (Exam) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var subjectId by remember { mutableStateOf(initial?.subjectId) }
    var examDateMillis by remember { mutableLongStateOf(initial?.examDateMillis ?: (System.currentTimeMillis() + 7L * 86_400_000L)) }
    var startHour by remember { mutableStateOf(((initial?.startMinutes ?: 540) / 60).toString()) }
    var startMin by remember { mutableStateOf(((initial?.startMinutes ?: 540) % 60).toString().padStart(2, '0')) }
    var duration by remember { mutableStateOf((initial?.durationMinutes ?: 120).toString()) }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var totalMarks by remember { mutableStateOf((initial?.totalMarks ?: 100.0).toInt().toString()) }
    var obtainedMarks by remember { mutableStateOf(initial?.obtainedMarks?.toString() ?: "") }
    var status by remember { mutableStateOf(initial?.preparationStatus ?: "NOT_STARTED") }
    var revisionPlan by remember { mutableStateOf(initial?.revisionSchedule ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var checklist by remember { mutableStateOf(parseChecklist(initial?.checklistJson ?: "[]")) }
    var newChecklistTopic by remember { mutableStateOf("") }
    var enableReminder by remember { mutableStateOf(initial?.reminderMillis != null) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Exam" else "Edit Exam") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 470.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Exam Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("exam_name_input")
                    )
                }
                if (subjects.isNotEmpty()) {
                    item {
                        SubjectPickerRow(subjects = subjects, selectedSubjectId = subjectId, onSelect = { subjectId = it })
                    }
                }
                item {
                    OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Exam Date: ${DateTimeUtils.formatDate(examDateMillis)}")
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = startHour, onValueChange = { startHour = it.filter(Char::isDigit).take(2) }, label = { Text("Start Hr") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = startMin, onValueChange = { startMin = it.filter(Char::isDigit).take(2) }, label = { Text("Min") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = duration, onValueChange = { duration = it.filter(Char::isDigit) }, label = { Text("Dur (m)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location / Hall") }, singleLine = true, modifier = Modifier.weight(1.3f))
                        OutlinedTextField(value = totalMarks, onValueChange = { totalMarks = it.filter(Char::isDigit) }, label = { Text("Max Marks") }, singleLine = true, modifier = Modifier.weight(0.7f))
                    }
                }
                item {
                    Text("Preparation Status", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("NOT_STARTED", "IN_PROGRESS", "READY", "COMPLETED")) { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.replace('_', ' ')) })
                        }
                    }
                }
                if (status == "COMPLETED") {
                    item {
                        OutlinedTextField(value = obtainedMarks, onValueChange = { obtainedMarks = it }, label = { Text("Obtained Marks (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                item {
                    OutlinedTextField(value = revisionPlan, onValueChange = { revisionPlan = it }, label = { Text("Revision Schedule") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Text("Preparation Checklist", style = MaterialTheme.typography.labelMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newChecklistTopic,
                            onValueChange = { newChecklistTopic = it },
                            label = { Text("Add topic") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = {
                            if (newChecklistTopic.isNotBlank()) {
                                checklist = checklist + ExamChecklistItem(newChecklistTopic.trim(), false)
                                newChecklistTopic = ""
                            }
                        }) { Text("Add") }
                    }
                    checklist.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("• ${item.text}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            IconButton(onClick = { checklist = checklist - item }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Remove checklist item", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Exam Notes") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Remind 24h before exam")
                        Switch(checked = enableReminder, onCheckedChange = { enableReminder = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sMin = (startHour.toIntOrNull() ?: 9).coerceIn(0, 23) * 60 + (startMin.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val reminder = if (enableReminder) (examDateMillis - 86_400_000L).coerceAtLeast(System.currentTimeMillis() + 60_000L) else null
                    onSave(
                        (initial ?: Exam(name = name, examDateMillis = examDateMillis)).copy(
                            name = name.trim(),
                            subjectId = subjectId,
                            examDateMillis = examDateMillis,
                            startMinutes = sMin,
                            durationMinutes = duration.toIntOrNull() ?: 120,
                            location = location.trim(),
                            totalMarks = totalMarks.toDoubleOrNull() ?: 100.0,
                            obtainedMarks = obtainedMarks.toDoubleOrNull(),
                            preparationStatus = status,
                            checklistJson = serializeChecklist(checklist),
                            revisionSchedule = revisionPlan.trim(),
                            notes = notes.trim(),
                            reminderMillis = reminder
                        )
                    )
                },
                modifier = Modifier.testTag("save_exam_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = examDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = { state.selectedDateMillis?.let { examDateMillis = it }; showDatePicker = false }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}
