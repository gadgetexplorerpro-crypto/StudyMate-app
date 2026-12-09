package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.billing.BillingUiState
import com.example.data.local.entity.*
import com.example.data.preferences.NoteDraft
import com.example.data.preferences.UserPreferences
import com.example.data.repository.DatabaseSnapshot
import com.example.domain.AcademicCalculators
import com.example.domain.DateTimeUtils
import com.example.domain.FlashcardRating
import com.example.domain.FreePlanLimits
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.FontSizePreference
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed class UiNotice {
    data class Info(val message: String) : UiNotice()
    data class Error(val message: String) : UiNotice()
    data class ProRequired(val featureName: String) : UiNotice()
}

class StudyMateViewModel(private val container: AppContainer) : ViewModel() {
    val repo = container.repository
    val prefsRepo = container.preferences
    val billingManager = container.billingManager
    val backupManager = container.backupManager
    val reminderScheduler = container.reminderScheduler

    private val _notices = MutableSharedFlow<UiNotice>(extraBufferCapacity = 8)
    val notices: SharedFlow<UiNotice> = _notices.asSharedFlow()

    private val _pendingRestoreSnapshot = MutableStateFlow<DatabaseSnapshot?>(null)
    val pendingRestoreSnapshot: StateFlow<DatabaseSnapshot?> = _pendingRestoreSnapshot.asStateFlow()

    val billingState: StateFlow<BillingUiState> = billingManager.state
    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences()
    )
    val noteDraft: StateFlow<NoteDraft?> = prefsRepo.noteDraftFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), null
    )

    val profile: StateFlow<StudentProfile?> = repo.profile.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val subjects: StateFlow<List<Subject>> = repo.subjects.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val timetable: StateFlow<List<TimetableEntry>> = repo.timetable.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val assignments: StateFlow<List<Assignment>> = repo.assignments.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val notes: StateFlow<List<StudyNote>> = repo.notes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val exams: StateFlow<List<Exam>> = repo.exams.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val decks: StateFlow<List<FlashcardDeck>> = repo.decks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val flashcards: StateFlow<List<Flashcard>> = repo.flashcards.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val quizzes: StateFlow<List<Quiz>> = repo.quizzes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val quizQuestions: StateFlow<List<QuizQuestion>> = repo.quizQuestions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val quizAttempts: StateFlow<List<QuizAttempt>> = repo.quizAttempts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val studySessions: StateFlow<List<StudySession>> = repo.studySessions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tasks: StateFlow<List<StudyTask>> = repo.tasks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val attendance: StateFlow<List<AttendanceRecord>> = repo.attendance.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val grades: StateFlow<List<GradeRecord>> = repo.grades.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val calendarEvents: StateFlow<List<CalendarEvent>> = repo.calendarEvents.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val reminders: StateFlow<List<ReminderEntity>> = repo.reminders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val habits: StateFlow<List<Habit>> = repo.habits.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val habitCompletions: StateFlow<List<HabitCompletion>> = repo.habitCompletions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val documents: StateFlow<List<StudyDocument>> = repo.documents.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val studyGroups: StateFlow<List<StudyGroup>> = repo.studyGroups.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isProActive: Boolean
        get() = billingState.value.isProActive

    private fun emitInfo(msg: String) { _notices.tryEmit(UiNotice.Info(msg)) }
    private fun emitError(msg: String) { _notices.tryEmit(UiNotice.Error(msg)) }
    private fun emitProRequired(feature: String) { _notices.tryEmit(UiNotice.ProRequired(feature)) }

    // --- Profile & Onboarding ---
    fun saveProfile(profile: StudentProfile, initialSubjects: List<String> = emptyList()) {
        viewModelScope.launch {
            repo.saveProfile(profile.copy(id = 1, updatedAtMillis = System.currentTimeMillis()))
            prefsRepo.updateAcademicDefaults(
                dailyGoalMin = profile.dailyStudyGoalMinutes,
                attendanceTarget = profile.attendanceTargetPercent,
                gradingSystem = profile.gradingSystem,
                weekStartDay = profile.weekStartDay
            )
            if (initialSubjects.isNotEmpty()) {
                val existingNames = subjects.value.map { it.name.lowercase() }.toSet()
                val palette = com.example.ui.theme.SubjectColorPalette
                initialSubjects.distinct().forEachIndexed { idx, name ->
                    if (name.isNotBlank() && name.lowercase() !in existingNames) {
                        repo.insertSubject(
                            Subject(
                                name = name.trim(),
                                colorArgb = palette[idx % palette.size],
                                semester = profile.classOrSemester
                            )
                        )
                    }
                }
            }
            emitInfo("Student profile saved.")
        }
    }

    // --- Subjects ---
    fun saveSubject(subject: Subject, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            if (subject.name.isBlank()) {
                emitError("Subject name is required.")
                return@launch
            }
            if (subject.id == 0L && !isProActive) {
                val activeCount = repo.countActiveSubjects()
                if (activeCount >= FreePlanLimits.MAX_FREE_SUBJECTS) {
                    emitProRequired("Unlimited Subjects (Free plan includes up to ${FreePlanLimits.MAX_FREE_SUBJECTS} active subjects)")
                    return@launch
                }
            }
            val id = if (subject.id == 0L) repo.insertSubject(subject) else {
                repo.updateSubject(subject); subject.id
            }
            onSaved(id)
            emitInfo(if (subject.id == 0L) "Subject '${subject.name}' added." else "Subject updated.")
        }
    }

    fun deleteSubject(subject: Subject) = viewModelScope.launch {
        repo.deleteSubject(subject)
        emitInfo("Subject '${subject.name}' deleted.")
    }

    // --- Timetable ---
    fun saveTimetableEntry(entry: TimetableEntry, allowConflictOverride: Boolean = false, onConflict: (List<TimetableEntry>) -> Unit = {}, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            if (entry.endMinutes <= entry.startMinutes) {
                emitError("End time must be after start time.")
                return@launch
            }
            val conflicts = AcademicCalculators.findTimetableConflicts(entry, timetable.value)
            if (conflicts.isNotEmpty() && !allowConflictOverride) {
                onConflict(conflicts)
                return@launch
            }
            val id = if (entry.id == 0L) repo.insertTimetableEntry(entry) else {
                repo.updateTimetableEntry(entry); entry.id
            }
            if (preferences.value.notificationsEnabled && entry.reminderMinutesBefore > 0) {
                val subjectName = subjects.value.firstOrNull { it.id == entry.subjectId }?.name ?: "Class"
                scheduleNextClassReminder(id, subjectName, entry)
            }
            onSaved()
            emitInfo("Class schedule saved.")
        }
    }

    private fun scheduleNextClassReminder(entryId: Long, subjectName: String, entry: TimetableEntry) {
        val todayDow = DateTimeUtils.todayDayOfWeek()
        val deltaDays = ((entry.dayOfWeek - todayDow) + 7) % 7
        val targetDay = DateTimeUtils.todayEpochDay() + deltaDays
        val classStartMillis = DateTimeUtils.epochDayToStartMillis(targetDay) + entry.startMinutes * 60_000L
        var triggerMillis = classStartMillis - entry.reminderMinutesBefore * 60_000L
        if (triggerMillis <= System.currentTimeMillis()) {
            triggerMillis += 7L * 86_400_000L
        }
        reminderScheduler.scheduleReminder(
            uniqueKey = "class_$entryId",
            notificationId = (2000 + entryId).toInt(),
            title = "Upcoming Class: $subjectName",
            message = "Starts at ${DateTimeUtils.formatMinutesOfDay(entry.startMinutes)} in ${entry.classroom.ifBlank { "scheduled room" }}",
            triggerAtMillis = triggerMillis
        )
    }

    fun markClassCompletedToday(entry: TimetableEntry) = viewModelScope.launch {
        val today = DateTimeUtils.todayEpochDay()
        val updated = entry.copy(lastCompletedEpochDay = if (entry.lastCompletedEpochDay == today) null else today)
        repo.updateTimetableEntry(updated)
    }

    fun deleteTimetableEntry(entry: TimetableEntry) = viewModelScope.launch {
        repo.deleteTimetableEntry(entry)
        reminderScheduler.cancelReminder("class_${entry.id}")
        emitInfo("Class removed from timetable.")
    }

    // --- Assignments / Homework ---
    fun saveAssignment(assignment: Assignment, onSaved: () -> Unit = {}) = viewModelScope.launch {
        if (assignment.title.isBlank()) {
            emitError("Assignment title is required.")
            return@launch
        }
        val id = if (assignment.id == 0L) repo.insertAssignment(assignment) else {
            repo.updateAssignment(assignment); assignment.id
        }
        if (assignment.reminderMillis != null && preferences.value.notificationsEnabled) {
            reminderScheduler.scheduleReminder(
                uniqueKey = "assignment_$id",
                notificationId = (3000 + id).toInt(),
                title = "Assignment Deadline: ${assignment.title}",
                message = "Due ${DateTimeUtils.formatDate(assignment.dueDateMillis)}",
                triggerAtMillis = assignment.reminderMillis
            )
        }
        onSaved()
        emitInfo("Assignment saved.")
    }

    fun deleteAssignment(assignment: Assignment) = viewModelScope.launch {
        repo.deleteAssignment(assignment)
        reminderScheduler.cancelReminder("assignment_${assignment.id}")
        emitInfo("Assignment deleted.")
    }

    // --- Study Notes & Draft Recovery ---
    fun autosaveNoteDraft(noteId: Long, title: String, content: String, subjectId: Long?, folder: String) {
        viewModelScope.launch {
            prefsRepo.saveNoteDraft(
                NoteDraft(noteId, title, content, subjectId, folder, System.currentTimeMillis())
            )
        }
    }

    fun clearNoteDraft() = viewModelScope.launch { prefsRepo.clearNoteDraft() }

    fun saveNote(note: StudyNote, onSaved: (Long) -> Unit = {}) = viewModelScope.launch {
        if (note.title.isBlank() && note.content.isBlank()) {
            emitError("Enter a title or content to save your note.")
            return@launch
        }
        if (note.id == 0L && !isProActive) {
            val count = repo.countActiveNotes()
            if (count >= FreePlanLimits.MAX_FREE_NOTES) {
                emitProRequired("Unlimited Notes (Free plan includes up to ${FreePlanLimits.MAX_FREE_NOTES} active notes)")
                return@launch
            }
        }
        val (words, chars) = AcademicCalculators.countWordsAndChars(note.content)
        val cleanNote = note.copy(
            title = note.title.ifBlank { "Untitled Note" },
            wordCount = words,
            charCount = chars,
            updatedAtMillis = System.currentTimeMillis()
        )
        val id = if (cleanNote.id == 0L) repo.insertNote(cleanNote) else {
            repo.updateNote(cleanNote); cleanNote.id
        }
        prefsRepo.clearNoteDraft()
        onSaved(id)
    }

    fun duplicateNote(note: StudyNote) = viewModelScope.launch {
        val copy = note.copy(
            id = 0L,
            title = "${note.title} (Copy)",
            isPinned = false,
            createdAtMillis = System.currentTimeMillis(),
            updatedAtMillis = System.currentTimeMillis()
        )
        repo.insertNote(copy)
        emitInfo("Note duplicated.")
    }

    fun deleteNote(note: StudyNote) = viewModelScope.launch {
        repo.deleteNote(note)
        emitInfo("Note deleted.")
    }

    fun exportSingleNotePdf(note: StudyNote) = viewModelScope.launch {
        val subj = subjects.value.firstOrNull { it.id == note.subjectId }?.name
        backupManager.exportNoteToPdf(note, subj).onSuccess { file ->
            backupManager.shareFile(file, "application/pdf", "Share Note PDF")
        }.onFailure {
            emitError("Failed to export note PDF: ${it.message}")
        }
    }

    // --- Exams ---
    fun saveExam(exam: Exam, onSaved: () -> Unit = {}) = viewModelScope.launch {
        if (exam.name.isBlank()) {
            emitError("Exam name is required.")
            return@launch
        }
        val id = if (exam.id == 0L) repo.insertExam(exam) else {
            repo.updateExam(exam); exam.id
        }
        if (exam.reminderMillis != null && preferences.value.notificationsEnabled) {
            reminderScheduler.scheduleReminder(
                uniqueKey = "exam_$id",
                notificationId = (4000 + id).toInt(),
                title = "Upcoming Exam: ${exam.name}",
                message = "${DateTimeUtils.formatDate(exam.examDateMillis)} at ${DateTimeUtils.formatMinutesOfDay(exam.startMinutes)}",
                triggerAtMillis = exam.reminderMillis
            )
        }
        onSaved()
        emitInfo("Exam saved.")
    }

    fun deleteExam(exam: Exam) = viewModelScope.launch {
        repo.deleteExam(exam)
        reminderScheduler.cancelReminder("exam_${exam.id}")
        emitInfo("Exam deleted.")
    }

    // --- Flashcards ---
    fun saveDeck(deck: FlashcardDeck, onSaved: (Long) -> Unit = {}) = viewModelScope.launch {
        if (deck.name.isBlank()) {
            emitError("Deck name is required.")
            return@launch
        }
        if (deck.id == 0L && !isProActive) {
            val count = repo.countDecks()
            if (count >= FreePlanLimits.MAX_FREE_DECKS) {
                emitProRequired("Unlimited Flashcard Decks (Free plan includes up to ${FreePlanLimits.MAX_FREE_DECKS} decks)")
                return@launch
            }
        }
        val id = if (deck.id == 0L) repo.insertDeck(deck) else {
            repo.updateDeck(deck); deck.id
        }
        onSaved(id)
        emitInfo("Flashcard deck saved.")
    }

    fun deleteDeck(deck: FlashcardDeck) = viewModelScope.launch {
        repo.deleteDeck(deck)
        emitInfo("Deck '${deck.name}' deleted.")
    }

    fun saveFlashcard(card: Flashcard, onSaved: () -> Unit = {}) = viewModelScope.launch {
        if (card.question.isBlank() || card.answer.isBlank()) {
            emitError("Both question and answer are required.")
            return@launch
        }
        if (card.id == 0L) repo.insertFlashcard(card) else repo.updateFlashcard(card)
        onSaved()
    }

    fun rateFlashcard(card: Flashcard, deck: FlashcardDeck, rating: FlashcardRating) = viewModelScope.launch {
        val updated = AcademicCalculators.scheduleNextFlashcardReview(card, deck, rating, System.currentTimeMillis())
        repo.updateFlashcard(updated)
    }

    fun deleteFlashcard(card: Flashcard) = viewModelScope.launch { repo.deleteFlashcard(card) }

    // --- Quizzes ---
    fun saveQuiz(quiz: Quiz, onSaved: (Long) -> Unit = {}) = viewModelScope.launch {
        if (quiz.title.isBlank()) {
            emitError("Quiz title is required.")
            return@launch
        }
        val id = if (quiz.id == 0L) repo.insertQuiz(quiz) else {
            repo.updateQuiz(quiz); quiz.id
        }
        onSaved(id)
        emitInfo("Quiz saved.")
    }

    fun deleteQuiz(quiz: Quiz) = viewModelScope.launch {
        repo.deleteQuiz(quiz)
        emitInfo("Quiz deleted.")
    }

    fun saveQuizQuestion(q: QuizQuestion, onSaved: () -> Unit = {}) = viewModelScope.launch {
        if (q.prompt.isBlank() || q.correctAnswer.isBlank()) {
            emitError("Question prompt and correct answer are required.")
            return@launch
        }
        if (q.id == 0L) repo.insertQuizQuestion(q) else repo.updateQuizQuestion(q)
        onSaved()
    }

    fun deleteQuizQuestion(q: QuizQuestion) = viewModelScope.launch { repo.deleteQuizQuestion(q) }

    fun recordQuizAttempt(attempt: QuizAttempt) = viewModelScope.launch {
        repo.insertQuizAttempt(attempt)
    }

    // --- Study Tasks ---
    fun saveTask(task: StudyTask, onSaved: () -> Unit = {}) = viewModelScope.launch {
        if (task.title.isBlank()) {
            emitError("Task title is required.")
            return@launch
        }
        if (task.id == 0L) repo.insertTask(task) else repo.updateTask(task)
        onSaved()
    }

    fun toggleTaskCompletion(task: StudyTask) = viewModelScope.launch {
        val completed = !task.isCompleted
        repo.updateTask(
            task.copy(
                isCompleted = completed,
                completedAtMillis = if (completed) System.currentTimeMillis() else null
            )
        )
    }

    fun rescheduleTask(task: StudyTask, newEpochDay: Long) = viewModelScope.launch {
        repo.updateTask(task.copy(scheduledEpochDay = newEpochDay))
        emitInfo("Task rescheduled to ${DateTimeUtils.formatShortEpochDay(newEpochDay)}.")
    }

    fun deleteTask(task: StudyTask) = viewModelScope.launch { repo.deleteTask(task) }

    // --- Attendance ---
    fun recordAttendance(subjectId: Long, epochDay: Long, status: String, notes: String = "") = viewModelScope.launch {
        repo.insertAttendance(AttendanceRecord(subjectId = subjectId, epochDay = epochDay, status = status, notes = notes))
        emitInfo("Attendance recorded ($status).")
    }

    fun deleteAttendance(record: AttendanceRecord) = viewModelScope.launch { repo.deleteAttendance(record) }

    // --- Grades ---
    fun saveGrade(record: GradeRecord, onSaved: () -> Unit = {}) = viewModelScope.launch {
        if (record.title.isBlank() || record.totalMarks <= 0.0 || record.obtainedMarks < 0.0) {
            emitError("Enter a valid assessment title, obtained marks (>= 0), and total marks (> 0).")
            return@launch
        }
        if (record.id == 0L) repo.insertGrade(record) else repo.updateGrade(record)
        onSaved()
        emitInfo("Grade recorded.")
    }

    fun deleteGrade(record: GradeRecord) = viewModelScope.launch { repo.deleteGrade(record) }

    // --- Calendar Events ---
    fun saveCalendarEvent(event: CalendarEvent, onSaved: () -> Unit = {}) = viewModelScope.launch {
        if (event.title.isBlank()) {
            emitError("Event title is required.")
            return@launch
        }
        val id = if (event.id == 0L) repo.insertCalendarEvent(event) else {
            repo.updateCalendarEvent(event); event.id
        }
        if (event.reminderMinutesBefore != null && preferences.value.notificationsEnabled) {
            val trigger = event.startMillis - event.reminderMinutesBefore * 60_000L
            reminderScheduler.scheduleReminder(
                uniqueKey = "event_$id",
                notificationId = (5000 + id).toInt(),
                title = event.title,
                message = "Scheduled for ${DateTimeUtils.formatDateTime(event.startMillis)}",
                triggerAtMillis = trigger
            )
        }
        onSaved()
        emitInfo("Calendar event saved.")
    }

    fun deleteCalendarEvent(event: CalendarEvent) = viewModelScope.launch {
        repo.deleteCalendarEvent(event)
        reminderScheduler.cancelReminder("event_${event.id}")
    }

    // --- Habits ---
    fun saveHabit(habit: Habit, onSaved: () -> Unit = {}) = viewModelScope.launch {
        if (habit.name.isBlank()) {
            emitError("Habit name is required.")
            return@launch
        }
        val id = if (habit.id == 0L) repo.insertHabit(habit) else {
            repo.updateHabit(habit); habit.id
        }
        if (habit.reminderMinutesOfDay != null && preferences.value.notificationsEnabled) {
            val todayStart = DateTimeUtils.epochDayToStartMillis(DateTimeUtils.todayEpochDay())
            var trigger = todayStart + habit.reminderMinutesOfDay * 60_000L
            if (trigger <= System.currentTimeMillis()) trigger += 86_400_000L
            reminderScheduler.scheduleReminder(
                uniqueKey = "habit_$id",
                notificationId = (6000 + id).toInt(),
                title = "Study Habit: ${habit.name}",
                message = "Keep your streak going today!",
                triggerAtMillis = trigger
            )
        }
        onSaved()
        emitInfo("Study habit saved.")
    }

    fun toggleHabitToday(habitId: Long, epochDay: Long = DateTimeUtils.todayEpochDay()) = viewModelScope.launch {
        val already = habitCompletions.value.any { it.habitId == habitId && it.epochDay == epochDay }
        repo.toggleHabitCompletion(habitId, epochDay, !already)
    }

    fun deleteHabit(habit: Habit) = viewModelScope.launch {
        repo.deleteHabit(habit)
        reminderScheduler.cancelReminder("habit_${habit.id}")
    }

    // --- Documents ---
    fun importDocument(uri: Uri, mimeType: String, category: String, subjectId: Long?) = viewModelScope.launch {
        backupManager.importDocumentLocally(uri).onSuccess { (name, path, size) ->
            repo.insertDocument(
                StudyDocument(
                    title = name,
                    uriString = uri.toString(),
                    localFilePath = path,
                    mimeType = mimeType,
                    fileSizeBytes = size,
                    category = category,
                    subjectId = subjectId
                )
            )
            emitInfo("Imported '$name' locally.")
        }.onFailure {
            emitError("Document import failed: ${it.message}")
        }
    }

    fun updateDocument(doc: StudyDocument) = viewModelScope.launch { repo.updateDocument(doc) }

    fun deleteDocument(doc: StudyDocument) = viewModelScope.launch {
        doc.localFilePath?.let { runCatching { File(it).delete() } }
        repo.deleteDocument(doc)
        emitInfo("Document deleted.")
    }

    // --- Local Study Groups ---
    fun saveStudyGroup(group: StudyGroup, onSaved: () -> Unit = {}) = viewModelScope.launch {
        if (group.name.isBlank()) {
            emitError("Group name is required.")
            return@launch
        }
        if (group.id == 0L) repo.insertStudyGroup(group) else repo.updateStudyGroup(group)
        onSaved()
        emitInfo("Study group saved locally.")
    }

    fun deleteStudyGroup(group: StudyGroup) = viewModelScope.launch { repo.deleteStudyGroup(group) }

    // --- Backup, Export, Restore ---
    fun exportJsonBackup() = viewModelScope.launch {
        backupManager.exportFullJsonBackup().onSuccess { file ->
            backupManager.shareFile(file, "application/json", "Export StudyMate Backup")
        }.onFailure { emitError("Backup failed: ${it.message}") }
    }

    fun exportCsv(category: String) = viewModelScope.launch {
        backupManager.exportCsv(category).onSuccess { file ->
            backupManager.shareFile(file, "text/csv", "Export StudyMate CSV")
        }.onFailure { emitError("Export failed: ${it.message}") }
    }

    fun exportAcademicPdf() = viewModelScope.launch {
        if (!isProActive) {
            // Still allow basic text/CSV free, gate advanced full academic PDF report cleanly or inform user
            emitProRequired("PDF Academic Progress Reports")
            return@launch
        }
        backupManager.exportAcademicPdfReport().onSuccess { file ->
            backupManager.shareFile(file, "application/pdf", "Share Academic Report PDF")
        }.onFailure { emitError("PDF report failed: ${it.message}") }
    }

    fun validateBackupJsonForRestore(jsonContent: String) = viewModelScope.launch {
        backupManager.parseAndValidateBackupJson(jsonContent).onSuccess { snapshot ->
            _pendingRestoreSnapshot.value = snapshot
        }.onFailure {
            emitError(it.message ?: "Invalid backup JSON file.")
        }
    }

    fun confirmRestoreBackup() = viewModelScope.launch {
        val snap = _pendingRestoreSnapshot.value ?: return@launch
        repo.restoreFullSnapshot(snap)
        _pendingRestoreSnapshot.value = null
        emitInfo("Backup restored successfully.")
    }

    fun dismissPendingRestore() {
        _pendingRestoreSnapshot.value = null
    }

    // --- Preferences & Settings ---
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefsRepo.updateThemeMode(mode) }
    fun setAccentTheme(accent: AccentTheme) = viewModelScope.launch {
        if (accent.isPro && !isProActive) {
            emitProRequired("Premium Theme: ${accent.label}")
            return@launch
        }
        prefsRepo.updateAccentTheme(accent)
    }
    fun setFontSize(size: FontSizePreference) = viewModelScope.launch { prefsRepo.updateFontSize(size) }
    fun setLanguage(lang: String) = viewModelScope.launch { prefsRepo.updateLanguage(lang) }
    fun setCurrency(currency: String) = viewModelScope.launch { prefsRepo.updateCurrency(currency) }
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.updateNotificationsEnabled(enabled)
        if (!enabled) reminderScheduler.cancelAll()
    }
    fun updateTimerDurations(studyMin: Int, shortMin: Int, longMin: Int) = viewModelScope.launch {
        prefsRepo.updateTimerDurations(studyMin, shortMin, longMin)
        emitInfo("Timer preferences updated.")
    }
    fun updateAcademicSettings(dailyGoal: Int, attendanceTarget: Double, grading: String, weekStart: Int) = viewModelScope.launch {
        prefsRepo.updateAcademicDefaults(dailyGoal, attendanceTarget, grading, weekStart)
        val current = repo.getProfileOnce() ?: StudentProfile()
        repo.saveProfile(
            current.copy(
                dailyStudyGoalMinutes = dailyGoal,
                attendanceTargetPercent = attendanceTarget,
                gradingSystem = grading,
                weekStartDay = weekStart
            )
        )
        emitInfo("Academic settings updated.")
    }

    fun clearAppCache(): Long = backupManager.clearCache()

    fun onGoogleAuthSuccess(displayName: String, email: String, photoUrl: String?) = viewModelScope.launch {
        prefsRepo.setAuthSession(
            provider = "GOOGLE",
            email = email,
            displayName = displayName,
            photoUrl = photoUrl
        )
        val current = repo.getProfileOnce() ?: StudentProfile(id = 1)
        repo.saveProfile(
            current.copy(
                name = displayName.ifBlank { current.name.ifBlank { email.substringBefore("@") } },
                avatarUri = current.avatarUri?.takeIf { it.isNotBlank() } ?: photoUrl
            )
        )
        emitInfo("Signed in with Google as ${displayName.ifBlank { email }}")
    }

    fun onLocalProfileSignIn(name: String, schoolName: String) = viewModelScope.launch {
        val cleanName = name.trim().ifBlank { "Student" }
        prefsRepo.setAuthSession(
            provider = "LOCAL",
            email = "",
            displayName = cleanName,
            photoUrl = null
        )
        val current = repo.getProfileOnce() ?: StudentProfile(id = 1)
        repo.saveProfile(
            current.copy(
                name = cleanName,
                schoolName = schoolName.trim().ifBlank { current.schoolName }
            )
        )
        emitInfo("Signed in to StudyMate as $cleanName")
    }

    fun signOutAccount() = viewModelScope.launch {
        prefsRepo.clearAuthSession()
        emitInfo("Signed out of StudyMate.")
    }

    fun deleteStudentAccountOnly() = viewModelScope.launch {
        repo.resetStudentProfileOnly()
        prefsRepo.clearAuthSession()
        emitInfo("Student Account & Profile details deleted from this device.")
    }

    fun clearAcademicDataOnly() = viewModelScope.launch {
        reminderScheduler.cancelAll()
        backupManager.deleteAllLocalDocumentFiles()
        backupManager.clearCache()
        repo.clearAcademicDataKeepProfile()
        prefsRepo.clearNoteDraft()
        emitInfo("All academic records deleted while keeping your Student Profile.")
    }

    fun deleteAllPersonalData() = viewModelScope.launch {
        reminderScheduler.cancelAll()
        backupManager.deleteAllLocalDocumentFiles()
        backupManager.clearCache()
        repo.clearAllUserData()
        prefsRepo.resetAllPreferences()
        emitInfo("All personal data and account profile deleted from this device.")
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudyMateViewModel(container) as T
        }
    }
}
