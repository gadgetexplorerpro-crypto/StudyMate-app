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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.Quiz
import com.example.data.local.entity.QuizAttempt
import com.example.data.local.entity.QuizQuestion
import com.example.data.local.entity.Subject
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.StudyMateViewModel
import kotlinx.coroutines.delay
import org.json.JSONArray
import java.util.Locale

private fun parseOptions(json: String): List<String> = runCatching {
    val arr = JSONArray(json)
    List(arr.length()) { arr.getString(it) }
}.getOrDefault(emptyList())

@Composable
fun QuizzesScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit,
    onOpenQuizDetail: (Long) -> Unit,
    onStartQuiz: (Long, String) -> Unit
) {
    val quizzes by viewModel.quizzes.collectAsStateWithLifecycle()
    val questions by viewModel.quizQuestions.collectAsStateWithLifecycle()
    val attempts by viewModel.quizAttempts.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingQuiz by remember { mutableStateOf<Quiz?>(null) }
    var deletingQuiz by remember { mutableStateOf<Quiz?>(null) }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Quizzes & Practice Tests",
                subtitle = "${quizzes.size} quiz(zes) • ${attempts.size} attempt(s)",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingQuiz = null; showCreateDialog = true },
                modifier = Modifier.testTag("add_quiz_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create Quiz")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (quizzes.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Quiz,
                        title = "No quizzes created yet",
                        description = "Build custom offline quizzes with MCQ, True/False, Fill in the Blank, Short Answer, and Matching questions.",
                        actionLabel = "Create Quiz",
                        onAction = { editingQuiz = null; showCreateDialog = true }
                    )
                }
            } else {
                items(quizzes, key = { it.id }) { quiz ->
                    val qList = questions.filter { it.quizId == quiz.id }
                    val qAttempts = attempts.filter { it.quizId == quiz.id }
                    val bestPct = qAttempts.maxOfOrNull { if (it.maxScore > 0) it.score / it.maxScore * 100.0 else 0.0 }
                    val subj = subjectMap[quiz.subjectId]

                    StudyCard(onClick = { onOpenQuizDetail(quiz.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(quiz.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${subj?.name ?: "General"} • ${qList.size} question(s)" +
                                        if (quiz.timeLimitMinutes > 0) " • ${quiz.timeLimitMinutes}m limit" else " • Untimed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (bestPct != null) {
                                StatusPill(String.format(Locale.getDefault(), "Best %.0f%%", bestPct))
                            }
                            IconButton(onClick = { editingQuiz = quiz; showCreateDialog = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit quiz")
                            }
                            IconButton(onClick = { deletingQuiz = quiz }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete quiz")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { onOpenQuizDetail(quiz.id) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Questions") }
                            Button(
                                onClick = { onStartQuiz(quiz.id, "PRACTICE") },
                                enabled = qList.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) { Text("Practice") }
                            FilledTonalButton(
                                onClick = { onStartQuiz(quiz.id, if (quiz.timeLimitMinutes > 0) "TIMED" else "REVISION") },
                                enabled = qList.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) { Text(if (quiz.timeLimitMinutes > 0) "Timed" else "Revise") }
                        }
                    }
                }
            }

            if (attempts.isNotEmpty()) {
                item {
                    SectionHeader("Recent Quiz History")
                }
                items(attempts.take(6), key = { it.id }) { att ->
                    val quizTitle = quizzes.firstOrNull { it.id == att.quizId }?.title ?: "Quiz"
                    val pct = if (att.maxScore > 0) att.score / att.maxScore * 100.0 else 0.0
                    StudyCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(quizTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${att.mode} • ${att.correctCount}/${att.totalQuestions} correct • ${DateTimeUtils.formatDateTime(att.completedAtMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(String.format(Locale.getDefault(), "%.0f%%", pct))
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showCreateDialog) {
        QuizEditorDialog(
            initial = editingQuiz,
            subjects = subjects.filter { !it.isArchived },
            onDismiss = { showCreateDialog = false },
            onSave = { q -> viewModel.saveQuiz(q) { showCreateDialog = false } }
        )
    }

    deletingQuiz?.let { q ->
        ConfirmDialog(
            title = "Delete Quiz?",
            message = "Delete '${q.title}', all its questions, and its attempt history?",
            onConfirm = { viewModel.deleteQuiz(q); deletingQuiz = null },
            onDismiss = { deletingQuiz = null }
        )
    }
}

@Composable
private fun QuizEditorDialog(
    initial: Quiz?,
    subjects: List<Subject>,
    onDismiss: () -> Unit,
    onSave: (Quiz) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var subjectId by remember { mutableStateOf(initial?.subjectId) }
    var timeLimit by remember { mutableStateOf((initial?.timeLimitMinutes ?: 10).toString()) }
    var shuffleQ by remember { mutableStateOf(initial?.shuffleQuestions ?: false) }
    var shuffleO by remember { mutableStateOf(initial?.shuffleOptions ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Quiz" else "Edit Quiz") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Quiz Title *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("quiz_title_input")
                    )
                }
                if (subjects.isNotEmpty()) {
                    item { SubjectPickerRow(subjects = subjects, selectedSubjectId = subjectId, onSelect = { subjectId = it }) }
                }
                item {
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(
                        value = timeLimit,
                        onValueChange = { timeLimit = it.filter(Char::isDigit) },
                        label = { Text("Time Limit in Minutes (0 = untimed)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Shuffle Questions")
                        Switch(checked = shuffleQ, onCheckedChange = { shuffleQ = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Shuffle Answer Options")
                        Switch(checked = shuffleO, onCheckedChange = { shuffleO = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: Quiz(title = title)).copy(
                            title = title.trim(),
                            subjectId = subjectId,
                            description = description.trim(),
                            timeLimitMinutes = timeLimit.toIntOrNull() ?: 0,
                            shuffleQuestions = shuffleQ,
                            shuffleOptions = shuffleO
                        )
                    )
                },
                modifier = Modifier.testTag("save_quiz_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun QuizDetailScreen(
    quizId: Long,
    viewModel: StudyMateViewModel,
    onBack: () -> Unit,
    onStartQuiz: (String) -> Unit
) {
    val quizzes by viewModel.quizzes.collectAsStateWithLifecycle()
    val allQuestions by viewModel.quizQuestions.collectAsStateWithLifecycle()
    val quiz = quizzes.firstOrNull { it.id == quizId }
    val questions = remember(allQuestions, quizId) { allQuestions.filter { it.quizId == quizId } }

    var showQuestionDialog by remember { mutableStateOf(false) }
    var editingQuestion by remember { mutableStateOf<QuizQuestion?>(null) }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = quiz?.title ?: "Quiz Builder",
                subtitle = "${questions.size} question(s)",
                onBack = onBack,
                actions = {
                    if (questions.isNotEmpty()) {
                        TextButton(onClick = { onStartQuiz("PRACTICE") }) { Text("Start") }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingQuestion = null; showQuestionDialog = true },
                modifier = Modifier.testTag("add_question_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Question")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (questions.isNotEmpty()) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onStartQuiz("PRACTICE") }, modifier = Modifier.weight(1f)) { Text("Practice") }
                        FilledTonalButton(onClick = { onStartQuiz("TIMED") }, modifier = Modifier.weight(1f)) { Text("Timed Test") }
                        OutlinedButton(onClick = { onStartQuiz("REVISION") }, modifier = Modifier.weight(1f)) { Text("Revision") }
                    }
                }
            }
            if (questions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.HelpOutline,
                        title = "No questions yet",
                        description = "Add Multiple Choice, True/False, Fill in the Blank, Short Answer, or Matching questions.",
                        actionLabel = "Add Question",
                        onAction = { editingQuestion = null; showQuestionDialog = true }
                    )
                }
            } else {
                items(questions, key = { it.id }) { q ->
                    StudyCard(onClick = { editingQuestion = q; showQuestionDialog = true }) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(1f)) {
                                StatusPill(q.questionType.replace('_', ' '))
                                Spacer(Modifier.height(6.dp))
                                Text(q.prompt, style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(4.dp))
                                Text("Answer: ${q.correctAnswer}", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
                                if (q.explanation.isNotBlank()) {
                                    Text("Explanation: ${q.explanation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { viewModel.deleteQuizQuestion(q) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete question")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showQuestionDialog) {
        QuestionEditorDialog(
            quizId = quizId,
            initial = editingQuestion,
            onDismiss = { showQuestionDialog = false },
            onSave = { q -> viewModel.saveQuizQuestion(q) { showQuestionDialog = false } }
        )
    }
}

@Composable
private fun QuestionEditorDialog(
    quizId: Long,
    initial: QuizQuestion?,
    onDismiss: () -> Unit,
    onSave: (QuizQuestion) -> Unit
) {
    var qType by remember { mutableStateOf(initial?.questionType ?: "MCQ") }
    var prompt by remember { mutableStateOf(initial?.prompt ?: "") }
    val initOpts = remember(initial) { parseOptions(initial?.optionsJson ?: "[]") }
    var optA by remember { mutableStateOf(initOpts.getOrElse(0) { "" }) }
    var optB by remember { mutableStateOf(initOpts.getOrElse(1) { "" }) }
    var optC by remember { mutableStateOf(initOpts.getOrElse(2) { "" }) }
    var optD by remember { mutableStateOf(initOpts.getOrElse(3) { "" }) }
    var correctAnswer by remember { mutableStateOf(initial?.correctAnswer ?: "") }
    var explanation by remember { mutableStateOf(initial?.explanation ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Question" else "Edit Question") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("MCQ" to "MCQ", "TRUE_FALSE" to "True/False", "FILL_BLANK" to "Fill Blank", "SHORT_ANSWER" to "Short Ans", "MATCHING" to "Matching")) { (k, lbl) ->
                            FilterChip(selected = qType == k, onClick = {
                                qType = k
                                if (k == "TRUE_FALSE" && correctAnswer != "True" && correctAnswer != "False") correctAnswer = "True"
                            }, label = { Text(lbl) })
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text(if (qType == "FILL_BLANK") "Sentence with ___ blank *" else "Question Prompt *") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("question_prompt_input")
                    )
                }
                if (qType == "MCQ") {
                    item {
                        OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Option A") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Option B") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("Option C (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = optD, onValueChange = { optD = it }, label = { Text("Option D (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        val choices = listOf(optA, optB, optC, optD).filter { it.isNotBlank() }
                        if (choices.isNotEmpty()) {
                            Text("Tap the Correct Answer:", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(choices) { ch ->
                                    FilterChip(selected = correctAnswer == ch, onClick = { correctAnswer = ch }, label = { Text(ch) })
                                }
                            }
                        }
                    }
                } else if (qType == "TRUE_FALSE") {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = correctAnswer == "True", onClick = { correctAnswer = "True" }, label = { Text("True") })
                            FilterChip(selected = correctAnswer == "False", onClick = { correctAnswer = "False" }, label = { Text("False") })
                        }
                    }
                } else if (qType == "MATCHING") {
                    item {
                        Text("Enter matching pairs using Term=Match format:", style = MaterialTheme.typography.labelSmall)
                        OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Pair 1 (e.g. H2O=Water)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Pair 2 (e.g. NaCl=Salt)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("Pair 3 (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    item {
                        OutlinedTextField(
                            value = correctAnswer,
                            onValueChange = { correctAnswer = it },
                            label = { Text("Expected Correct Answer *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = explanation,
                        onValueChange = { explanation = it },
                        label = { Text("Explanation (shown after submitting)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val optsList = when (qType) {
                        "MCQ" -> listOf(optA, optB, optC, optD).map { it.trim() }.filter { it.isNotEmpty() }
                        "TRUE_FALSE" -> listOf("True", "False")
                        "MATCHING" -> listOf(optA, optB, optC).map { it.trim() }.filter { it.contains("=") }
                        else -> emptyList()
                    }
                    val finalCorrect = when (qType) {
                        "MATCHING" -> optsList.joinToString("; ")
                        "MCQ" -> correctAnswer.ifBlank { optsList.firstOrNull() ?: "" }
                        else -> correctAnswer.trim()
                    }
                    val json = JSONArray().apply { optsList.forEach { put(it) } }.toString()
                    onSave(
                        (initial ?: QuizQuestion(quizId = quizId, prompt = prompt, correctAnswer = finalCorrect)).copy(
                            questionType = qType,
                            prompt = prompt.trim(),
                            optionsJson = json,
                            correctAnswer = finalCorrect,
                            explanation = explanation.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_question_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun QuizPlayScreen(
    quizId: Long,
    mode: String,
    viewModel: StudyMateViewModel,
    onBack: () -> Unit
) {
    val quizzes by viewModel.quizzes.collectAsStateWithLifecycle()
    val allQuestions by viewModel.quizQuestions.collectAsStateWithLifecycle()
    val quiz = quizzes.firstOrNull { it.id == quizId }

    val sessionQuestions = remember(quiz, allQuestions) {
        val raw = allQuestions.filter { it.quizId == quizId }
        if (quiz?.shuffleQuestions == true) raw.shuffled() else raw
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    val answers = remember { mutableStateMapOf<Long, String>() }
    var submitted by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    val timeLimitSec = (quiz?.timeLimitMinutes ?: 0) * 60
    val isTimed = mode == "TIMED" && timeLimitSec > 0

    fun submitQuiz() {
        if (submitted || sessionQuestions.isEmpty()) return
        submitted = true
        var correct = 0
        var score = 0.0
        var maxScore = 0.0
        sessionQuestions.forEach { q ->
            maxScore += q.points
            val userAns = answers[q.id]?.trim() ?: ""
            val isMatch = userAns.equals(q.correctAnswer.trim(), ignoreCase = true)
            if (isMatch) {
                correct++
                score += q.points
            }
        }
        viewModel.recordQuizAttempt(
            QuizAttempt(
                quizId = quizId,
                subjectId = quiz?.subjectId,
                mode = mode,
                score = score,
                maxScore = maxScore,
                correctCount = correct,
                totalQuestions = sessionQuestions.size,
                durationSeconds = elapsedSeconds
            )
        )
    }

    LaunchedEffect(submitted) {
        while (!submitted) {
            delay(1000L)
            elapsedSeconds++
            if (isTimed && elapsedSeconds >= timeLimitSec) {
                submitQuiz()
                break
            }
        }
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = quiz?.title ?: "Quiz",
                subtitle = if (isTimed) "Remaining: ${DateTimeUtils.formatCountdownTimer(timeLimitSec - elapsedSeconds)}" else "$mode Mode",
                onBack = onBack
            )
        }
    ) { padding ->
        if (sessionQuestions.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Add questions to this quiz before starting.")
            }
            return@Scaffold
        }

        if (submitted) {
            val correctCount = sessionQuestions.count { q ->
                (answers[q.id]?.trim() ?: "").equals(q.correctAnswer.trim(), ignoreCase = true)
            }
            val pct = (correctCount.toDouble() / sessionQuestions.size * 100.0)
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    StudyCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                        Text("Quiz Completed", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            String.format(Locale.getDefault(), "%.0f%% (%d/%d correct)", pct, correctCount, sessionQuestions.size),
                            style = MaterialTheme.typography.displayMedium.copy(fontFamily = MonoFontFamily)
                        )
                        Text("Time taken: ${DateTimeUtils.formatDurationSeconds(elapsedSeconds)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                items(sessionQuestions, key = { it.id }) { q ->
                    val userAns = answers[q.id]?.trim().orEmpty()
                    val isRight = userAns.equals(q.correctAnswer.trim(), ignoreCase = true)
                    StudyCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(q.prompt, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            StatusPill(
                                text = if (isRight) "Correct" else "Incorrect",
                                containerColor = if (isRight) SuccessGreen.copy(alpha = 0.14f) else DangerRed.copy(alpha = 0.14f),
                                contentColor = if (isRight) SuccessGreen else DangerRed
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Your answer: ${userAns.ifBlank { "(Skipped)" }}", style = MaterialTheme.typography.bodySmall)
                        Text("Correct answer: ${q.correctAnswer}", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
                        if (q.explanation.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Explanation: ${q.explanation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Finish Review") }
                }
            }
        } else {
            val q = sessionQuestions[currentIndex]
            val opts = remember(q.id, quiz?.shuffleOptions) {
                val base = parseOptions(q.optionsJson)
                if (quiz?.shuffleOptions == true && q.questionType == "MCQ") base.shuffled() else base
            }
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LinearProgressIndicator(
                        progress = { (currentIndex + 1f) / sessionQuestions.size.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                    Text("Question ${currentIndex + 1} of ${sessionQuestions.size} • ${q.questionType.replace('_', ' ')}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    StudyCard {
                        Text(q.prompt, style = MaterialTheme.typography.headlineSmall)
                    }
                    if (q.questionType == "MCQ" || q.questionType == "TRUE_FALSE") {
                        opts.forEach { option ->
                            val selected = answers[q.id] == option
                            Surface(
                                onClick = { answers[q.id] = option },
                                shape = MaterialTheme.shapes.medium,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = selected, onClick = { answers[q.id] = option })
                                    Spacer(Modifier.width(8.dp))
                                    Text(option, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    } else if (q.questionType == "MATCHING") {
                        Text("Type matched pairs in Term=Match; Term2=Match2 format:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val lefts = opts.map { it.substringBefore("=") }
                        val rights = remember(q.id) { opts.map { it.substringAfter("=") }.shuffled() }
                        StudyCard {
                            Text("Terms: ${lefts.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
                            Text("Choices: ${rights.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
                        }
                        OutlinedTextField(
                            value = answers[q.id] ?: "",
                            onValueChange = { answers[q.id] = it },
                            label = { Text("Your matched pairs") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = answers[q.id] ?: "",
                            onValueChange = { answers[q.id] = it },
                            label = { Text("Type your answer") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (mode == "REVISION" && !answers[q.id].isNullOrBlank()) {
                        StudyCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                            Text("Answer: ${q.correctAnswer}", style = MaterialTheme.typography.labelLarge, color = SuccessGreen)
                            if (q.explanation.isNotBlank()) Text(q.explanation, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (currentIndex > 0) {
                        OutlinedButton(onClick = { currentIndex-- }, modifier = Modifier.weight(1f)) { Text("Previous") }
                    }
                    if (currentIndex < sessionQuestions.lastIndex) {
                        Button(onClick = { currentIndex++ }, modifier = Modifier.weight(1f)) { Text("Next") }
                    } else {
                        Button(
                            onClick = { submitQuiz() },
                            modifier = Modifier.weight(1f).testTag("submit_quiz_button")
                        ) { Text("Submit Quiz") }
                    }
                }
            }
        }
    }
}
