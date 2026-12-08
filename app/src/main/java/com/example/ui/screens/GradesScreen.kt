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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.GradeRecord
import com.example.data.local.entity.Subject
import com.example.domain.AcademicCalculators
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.StudyMateViewModel
import java.util.Locale

private val AssessmentTypes = listOf("ASSIGNMENT", "QUIZ", "TEST", "MIDTERM", "FINAL_EXAM", "PROJECT", "PRACTICAL")

@Composable
fun GradesScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit,
    onOpenSubjects: () -> Unit
) {
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val grades by viewModel.grades.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val gradingSystem = profile?.gradingSystem ?: prefs.gradingSystem
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }
    var filterSubjectId by remember { mutableStateOf<Long?>(null) }
    var editingGrade by remember { mutableStateOf<GradeRecord?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val visibleGrades = remember(grades, filterSubjectId) {
        if (filterSubjectId == null) grades else grades.filter { it.subjectId == filterSubjectId }
    }
    val summary = remember(visibleGrades, gradingSystem) {
        AcademicCalculators.calculateGradeSummary(visibleGrades, gradingSystem)
    }

    val chartBars = remember(subjects, grades) {
        subjects.filter { !it.isArchived }.mapNotNull { subj ->
            val s = AcademicCalculators.calculateGradeSummary(grades.filter { it.subjectId == subj.id })
            s.percentage?.let { pct ->
                ChartBarItem(
                    label = subj.name.take(7),
                    value = pct.toFloat(),
                    valueText = "${pct.toInt()}%",
                    color = Color(subj.colorArgb)
                )
            }
        }
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Grades & Results",
                subtitle = "Scale: $gradingSystem",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingGrade = null; showEditor = true },
                modifier = Modifier.testTag("add_grade_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Grade")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudyCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                    Text(if (filterSubjectId == null) "Overall Performance" else "${subjectMap[filterSubjectId]?.name} Performance", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = summary.percentage?.let { String.format(Locale.getDefault(), "%.1f%%", it) } ?: "—",
                            style = MaterialTheme.typography.displayMedium.copy(fontFamily = MonoFontFamily)
                        )
                        if (summary.percentage != null) {
                            StatusPill("${summary.letterGrade} • GPA ${String.format(Locale.getDefault(), "%.2f", summary.gpa4Scale ?: 0.0)}")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = summary.methodDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (subjects.isNotEmpty()) {
                item {
                    SubjectPickerRow(
                        subjects = subjects,
                        selectedSubjectId = filterSubjectId,
                        onSelect = { filterSubjectId = it },
                        noneLabel = "All Subjects"
                    )
                }
            }

            if (chartBars.isNotEmpty()) {
                item {
                    StudyCard {
                        Text("Subject Performance Chart", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(10.dp))
                        SimpleBarChart(items = chartBars.take(6))
                    }
                }
            }

            if (visibleGrades.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.School,
                        title = "No grades recorded yet",
                        description = if (subjects.isEmpty()) "Add a subject first to log assignments, tests, midterms, and exam scores." else "Record marks with optional custom weighting to compute your academic average.",
                        actionLabel = if (subjects.isEmpty()) "Add Subjects" else "Add Grade",
                        onAction = { if (subjects.isEmpty()) onOpenSubjects() else { editingGrade = null; showEditor = true } }
                    )
                }
            } else {
                item { SectionHeader("Grade History (${visibleGrades.size})") }
                items(visibleGrades, key = { it.id }) { g ->
                    val subj = subjectMap[g.subjectId]
                    val pct = if (g.totalMarks > 0) g.obtainedMarks / g.totalMarks * 100.0 else 0.0
                    StudyCard(onClick = { editingGrade = g; showEditor = true }) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(g.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${subj?.name ?: "Subject"} • ${g.assessmentType.replace('_', ' ')} • ${DateTimeUtils.formatShortEpochDay(g.dateEpochDay)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                g.weightPercent?.let {
                                    Text("Weight: ${it.toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "${AcademicCalculators.formatNumber(g.obtainedMarks)}/${AcademicCalculators.formatNumber(g.totalMarks)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily)
                                )
                                Text(
                                    String.format(Locale.getDefault(), "%.1f%%", pct),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { viewModel.deleteGrade(g) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete grade")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showEditor) {
        GradeEditorDialog(
            initial = editingGrade,
            subjects = subjects.filter { !it.isArchived },
            onDismiss = { showEditor = false },
            onNeedSubject = { showEditor = false; onOpenSubjects() },
            onSave = { rec -> viewModel.saveGrade(rec) { showEditor = false } }
        )
    }
}

@Composable
private fun GradeEditorDialog(
    initial: GradeRecord?,
    subjects: List<Subject>,
    onDismiss: () -> Unit,
    onNeedSubject: () -> Unit,
    onSave: (GradeRecord) -> Unit
) {
    if (subjects.isEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Add a Subject First") },
            text = { Text("Create a subject before recording grades.") },
            confirmButton = { Button(onClick = onNeedSubject) { Text("Go to Subjects") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
        )
        return
    }
    var subjectId by remember { mutableLongStateOf(initial?.subjectId ?: subjects.first().id) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var assessmentType by remember { mutableStateOf(initial?.assessmentType ?: "TEST") }
    var obtained by remember { mutableStateOf(initial?.obtainedMarks?.toString() ?: "") }
    var total by remember { mutableStateOf((initial?.totalMarks ?: 100.0).toString()) }
    var weight by remember { mutableStateOf(initial?.weightPercent?.toString() ?: "") }
    var semester by remember { mutableStateOf(initial?.semester ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Record Grade" else "Edit Grade") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    SubjectPickerRow(subjects = subjects, selectedSubjectId = subjectId, onSelect = { if (it != null) subjectId = it }, allowNone = false)
                }
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Assessment Title *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("grade_title_input")
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AssessmentTypes) { t ->
                            FilterChip(selected = assessmentType == t, onClick = { assessmentType = t }, label = { Text(t.replace('_', ' ')) })
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = obtained, onValueChange = { obtained = it }, label = { Text("Obtained *") }, singleLine = true, modifier = Modifier.weight(1f).testTag("grade_obtained_input"))
                        OutlinedTextField(value = total, onValueChange = { total = it }, label = { Text("Total *") }, singleLine = true, modifier = Modifier.weight(1f).testTag("grade_total_input"))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text("Weight % (Opt)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = semester, onValueChange = { semester = it }, label = { Text("Semester") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: GradeRecord(
                            subjectId = subjectId,
                            title = title,
                            obtainedMarks = obtained.toDoubleOrNull() ?: -1.0,
                            totalMarks = total.toDoubleOrNull() ?: 0.0,
                            dateEpochDay = DateTimeUtils.todayEpochDay()
                        )).copy(
                            subjectId = subjectId,
                            title = title.trim(),
                            assessmentType = assessmentType,
                            obtainedMarks = obtained.toDoubleOrNull() ?: -1.0,
                            totalMarks = total.toDoubleOrNull() ?: 0.0,
                            weightPercent = weight.toDoubleOrNull()?.takeIf { it > 0.0 },
                            semester = semester.trim(),
                            notes = notes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_grade_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
