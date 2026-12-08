package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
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
import com.example.domain.AcademicCalculators
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.navigation.Routes
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SubjectColorPalette
import com.example.ui.viewmodel.StudyMateViewModel
import java.util.Locale

@Composable
fun SubjectsScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit,
    onOpenSubject: (Long) -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val grades by viewModel.grades.collectAsStateWithLifecycle()
    val attendance by viewModel.attendance.collectAsStateWithLifecycle()
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ACTIVE") } // ACTIVE, FAVORITES, ARCHIVED
    var editingSubject by remember { mutableStateOf<Subject?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deletingSubject by remember { mutableStateOf<Subject?>(null) }

    val filtered = remember(subjects, searchQuery, filterMode) {
        subjects.filter { s ->
            val matchesFilter = when (filterMode) {
                "FAVORITES" -> !s.isArchived && s.isFavorite
                "ARCHIVED" -> s.isArchived
                else -> !s.isArchived
            }
            val matchesQuery = searchQuery.isBlank() ||
                s.name.contains(searchQuery, ignoreCase = true) ||
                s.code.contains(searchQuery, ignoreCase = true) ||
                s.teacherName.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Subjects",
                subtitle = "${subjects.count { !it.isArchived }} active subject(s)",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingSubject = null; showEditor = true },
                modifier = Modifier.testTag("add_subject_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Subject")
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search subject, code, or teacher") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ACTIVE" to "Active", "FAVORITES" to "Favorites", "ARCHIVED" to "Archived").forEach { (key, label) ->
                        FilterChip(
                            selected = filterMode == key,
                            onClick = { filterMode = key },
                            label = { Text(label) }
                        )
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.MenuBook,
                        title = if (searchQuery.isBlank()) "No subjects here yet" else "No matching subjects",
                        description = "Add your courses or custom study topics to track notes, grades, classes, and attendance.",
                        actionLabel = "Add Subject",
                        onAction = { editingSubject = null; showEditor = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { subject ->
                    val subjGrades = remember(grades, subject.id) {
                        AcademicCalculators.calculateGradeSummary(grades.filter { it.subjectId == subject.id })
                    }
                    val subjAtt = remember(attendance, subject.id) {
                        AcademicCalculators.calculateAttendance(attendance.filter { it.subjectId == subject.id }, 75.0)
                    }
                    val studySecs = remember(sessions, subject.id) {
                        sessions.filter { it.wasCompleted && it.subjectId == subject.id }.sumOf { it.actualCompletedSeconds }
                    }
                    StudyCard(onClick = { onOpenSubject(subject.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(subject.colorArgb).copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = subjectIconForKey(subject.iconKey),
                                    contentDescription = null,
                                    tint = Color(subject.colorArgb)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(subject.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val meta = listOfNotNull(
                                    subject.code.takeIf { it.isNotBlank() },
                                    subject.teacherName.takeIf { it.isNotBlank() },
                                    subject.semester.takeIf { it.isNotBlank() }
                                ).joinToString(" • ")
                                if (meta.isNotBlank()) {
                                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            IconButton(onClick = { viewModel.saveSubject(subject.copy(isFavorite = !subject.isFavorite)) }) {
                                Icon(
                                    imageVector = if (subject.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "Favorite subject",
                                    tint = if (subject.isFavorite) Color(0xFFD49A3A) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { editingSubject = subject; showEditor = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit subject")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusPill(text = "Grade: ${subjGrades.percentage?.let { String.format(Locale.getDefault(), "%.0f%%", it) } ?: "—"}")
                            StatusPill(text = "Att: ${subjAtt.percentage?.let { String.format(Locale.getDefault(), "%.0f%%", it) } ?: "—"}")
                            StatusPill(text = "Study: ${DateTimeUtils.formatDurationSeconds(studySecs)}")
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showEditor) {
        SubjectEditorDialog(
            initial = editingSubject,
            onDismiss = { showEditor = false },
            onSave = { subject ->
                viewModel.saveSubject(subject) { showEditor = false }
            },
            onDelete = editingSubject?.let { subj ->
                { showEditor = false; deletingSubject = subj }
            }
        )
    }

    deletingSubject?.let { subj ->
        ConfirmDialog(
            title = "Delete Subject?",
            message = "Deleting '${subj.name}' will remove its timetable classes, attendance records, and grade records.",
            onConfirm = {
                viewModel.deleteSubject(subj)
                deletingSubject = null
            },
            onDismiss = { deletingSubject = null }
        )
    }
}

@Composable
private fun SubjectEditorDialog(
    initial: Subject?,
    onDismiss: () -> Unit,
    onSave: (Subject) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var code by remember { mutableStateOf(initial?.code ?: "") }
    var teacher by remember { mutableStateOf(initial?.teacherName ?: "") }
    var semester by remember { mutableStateOf(initial?.semester ?: "") }
    var creditHours by remember { mutableStateOf((initial?.creditHours ?: 3.0).toString()) }
    var weeklyTarget by remember { mutableStateOf((initial?.studyTargetMinutesPerWeek ?: 180).toString()) }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var colorArgb by remember { mutableLongStateOf(initial?.colorArgb ?: SubjectColorPalette.first()) }
    var iconKey by remember { mutableStateOf(initial?.iconKey ?: "book") }
    var isArchived by remember { mutableStateOf(initial?.isArchived ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Subject" else "Edit Subject") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initial == null) {
                    item {
                        Text("Quick Presets", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(SuggestedSubjectPresets) { preset ->
                                AssistChip(
                                    onClick = { name = preset },
                                    label = { Text(preset) }
                                )
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Subject Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("subject_name_input")
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = it },
                            label = { Text("Code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = creditHours,
                            onValueChange = { creditHours = it },
                            label = { Text("Credits") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = teacher,
                        onValueChange = { teacher = it },
                        label = { Text("Teacher / Instructor") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = semester,
                            onValueChange = { semester = it },
                            label = { Text("Semester") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = weeklyTarget,
                            onValueChange = { weeklyTarget = it.filter { c -> c.isDigit() } },
                            label = { Text("Weekly Goal (m)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description / Notes") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text("Subject Color", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SubjectColorPalette) { swatch ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(swatch))
                                    .border(
                                        width = if (swatch == colorArgb) 3.dp else 0.dp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        shape = CircleShape
                                    )
                                    .clickable { colorArgb = swatch }
                            )
                        }
                    }
                }
                item {
                    Text("Icon", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SubjectIconKeys) { (key, label) ->
                            FilterChip(
                                selected = iconKey == key,
                                onClick = { iconKey = key },
                                leadingIcon = { Icon(subjectIconForKey(key), contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                if (initial != null) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Archive Subject", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = isArchived, onCheckedChange = { isArchived = it })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val model = (initial ?: Subject(name = name)).copy(
                        name = name.trim(),
                        code = code.trim(),
                        teacherName = teacher.trim(),
                        semester = semester.trim(),
                        creditHours = creditHours.toDoubleOrNull() ?: 3.0,
                        studyTargetMinutesPerWeek = weeklyTarget.toIntOrNull() ?: 180,
                        description = description.trim(),
                        colorArgb = colorArgb,
                        iconKey = iconKey,
                        isArchived = isArchived
                    )
                    onSave(model)
                },
                modifier = Modifier.testTag("save_subject_button")
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun SubjectDetailScreen(
    subjectId: Long,
    viewModel: StudyMateViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val assignments by viewModel.assignments.collectAsStateWithLifecycle()
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    val attendance by viewModel.attendance.collectAsStateWithLifecycle()
    val grades by viewModel.grades.collectAsStateWithLifecycle()
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()
    val documents by viewModel.documents.collectAsStateWithLifecycle()

    val subject = subjects.firstOrNull { it.id == subjectId }
    if (subject == null) {
        Scaffold(topBar = { StudyMateTopBar(title = "Subject", onBack = onBack) }) { p ->
            Box(Modifier.fillMaxSize().padding(p), contentAlignment = Alignment.Center) {
                Text("Subject not found.")
            }
        }
        return
    }

    val subjNotes = remember(notes, subjectId) { notes.filter { it.subjectId == subjectId && !it.isArchived } }
    val subjAssignments = remember(assignments, subjectId) { assignments.filter { it.subjectId == subjectId } }
    val subjExams = remember(exams, subjectId) { exams.filter { it.subjectId == subjectId } }
    val subjAtt = remember(attendance, subjectId) {
        AcademicCalculators.calculateAttendance(attendance.filter { it.subjectId == subjectId }, 75.0)
    }
    val subjGrades = remember(grades, subjectId) {
        AcademicCalculators.calculateGradeSummary(grades.filter { it.subjectId == subjectId })
    }
    val subjStudySec = remember(sessions, subjectId) {
        sessions.filter { it.wasCompleted && it.subjectId == subjectId }.sumOf { it.actualCompletedSeconds }
    }
    val subjDocs = remember(documents, subjectId) { documents.filter { it.subjectId == subjectId } }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = subject.name,
                subtitle = listOfNotNull(subject.code.takeIf { it.isNotBlank() }, subject.teacherName.takeIf { it.isNotBlank() }).joinToString(" • "),
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StudyCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(subject.colorArgb).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(subjectIconForKey(subject.iconKey), contentDescription = null, tint = Color(subject.colorArgb))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(subject.semester.ifBlank { "Current Term" }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text("${subject.creditHours} credits • Goal ${subject.studyTargetMinutesPerWeek}m/week", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (subject.description.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(subject.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Grade",
                        value = subjGrades.percentage?.let { String.format(Locale.getDefault(), "%.1f%%", it) } ?: "—",
                        sublabel = subjGrades.letterGrade,
                        icon = Icons.Outlined.School,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.GRADES) }
                    )
                    MetricTile(
                        label = "Attendance",
                        value = subjAtt.percentage?.let { String.format(Locale.getDefault(), "%.0f%%", it) } ?: "—",
                        sublabel = "${subjAtt.presentClasses}/${subjAtt.totalClasses}",
                        icon = Icons.Outlined.FactCheck,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.ATTENDANCE) }
                    )
                    MetricTile(
                        label = "Studied",
                        value = DateTimeUtils.formatDurationSeconds(subjStudySec),
                        sublabel = "Completed",
                        icon = Icons.Outlined.Timer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.TIMER) }
                    )
                }
            }
            item {
                SectionHeader("Notes (${subjNotes.size})", "New Note", { onNavigate(Routes.noteEditor(0L)) })
                Spacer(Modifier.height(6.dp))
                if (subjNotes.isEmpty()) {
                    Text("No notes linked to this subject yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        subjNotes.forEach { n ->
                            StudyCard(onClick = { onNavigate(Routes.noteEditor(n.id)) }) {
                                Text(n.title, style = MaterialTheme.typography.titleSmall)
                                Text("${n.wordCount} words • ${DateTimeUtils.formatShortDate(n.updatedAtMillis)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            item {
                SectionHeader("Assignments (${subjAssignments.size})", "Manage", { onNavigate(Routes.HOMEWORK) })
                Spacer(Modifier.height(6.dp))
                if (subjAssignments.isEmpty()) {
                    Text("No assignments for this subject.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        subjAssignments.forEach { a ->
                            StudyCard(onClick = { onNavigate(Routes.HOMEWORK) }) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(a.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    StatusPill(a.status.replace('_', ' '))
                                }
                                Text("Due ${DateTimeUtils.formatDate(a.dueDateMillis)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            item {
                SectionHeader("Exams (${subjExams.size}) & Documents (${subjDocs.size})", "Exams", { onNavigate(Routes.EXAMS) })
                Spacer(Modifier.height(6.dp))
                if (subjExams.isEmpty() && subjDocs.isEmpty()) {
                    Text("No exams or documents linked yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        subjExams.forEach { ex ->
                            StudyCard(onClick = { onNavigate(Routes.EXAMS) }) {
                                Text(ex.name, style = MaterialTheme.typography.titleSmall)
                                Text("${DateTimeUtils.formatDate(ex.examDateMillis)} • ${ex.location.ifBlank { "TBD" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        subjDocs.forEach { doc ->
                            StudyCard(onClick = { onNavigate(Routes.DOCUMENTS) }) {
                                Text(doc.title, style = MaterialTheme.typography.titleSmall)
                                Text(doc.category.replace('_', ' '), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
