package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.StudyMateDatabase
import com.example.data.local.entity.*
import kotlinx.coroutines.flow.Flow

class StudyMateRepository(private val db: StudyMateDatabase) {
    private val profileSubjectDao = db.profileAndSubjectDao()
    private val academicDao = db.academicWorkDao()
    private val studyToolsDao = db.studyToolsDao()
    private val plannerDao = db.plannerAndTrackingDao()

    // Reactive Flows
    val profile: Flow<StudentProfile?> = profileSubjectDao.observeProfile()
    val subjects: Flow<List<Subject>> = profileSubjectDao.observeAllSubjects()
    val timetable: Flow<List<TimetableEntry>> = profileSubjectDao.observeAllTimetable()
    val assignments: Flow<List<Assignment>> = academicDao.observeAllAssignments()
    val notes: Flow<List<StudyNote>> = academicDao.observeAllNotes()
    val exams: Flow<List<Exam>> = academicDao.observeAllExams()
    val decks: Flow<List<FlashcardDeck>> = studyToolsDao.observeAllDecks()
    val flashcards: Flow<List<Flashcard>> = studyToolsDao.observeAllFlashcards()
    val quizzes: Flow<List<Quiz>> = studyToolsDao.observeAllQuizzes()
    val quizQuestions: Flow<List<QuizQuestion>> = studyToolsDao.observeAllQuizQuestions()
    val quizAttempts: Flow<List<QuizAttempt>> = studyToolsDao.observeAllQuizAttempts()
    val studySessions: Flow<List<StudySession>> = studyToolsDao.observeAllStudySessions()
    val tasks: Flow<List<StudyTask>> = plannerDao.observeAllTasks()
    val attendance: Flow<List<AttendanceRecord>> = plannerDao.observeAllAttendance()
    val grades: Flow<List<GradeRecord>> = plannerDao.observeAllGrades()
    val calendarEvents: Flow<List<CalendarEvent>> = plannerDao.observeAllCalendarEvents()
    val reminders: Flow<List<ReminderEntity>> = plannerDao.observeAllReminders()
    val habits: Flow<List<Habit>> = plannerDao.observeAllHabits()
    val habitCompletions: Flow<List<HabitCompletion>> = plannerDao.observeAllHabitCompletions()
    val documents: Flow<List<StudyDocument>> = plannerDao.observeAllDocuments()
    val studyGroups: Flow<List<StudyGroup>> = plannerDao.observeAllStudyGroups()

    fun observeSubject(id: Long): Flow<Subject?> = profileSubjectDao.observeSubjectById(id)
    fun observeDeckCards(deckId: Long): Flow<List<Flashcard>> = studyToolsDao.observeFlashcardsForDeck(deckId)
    fun observeQuizQuestions(quizId: Long): Flow<List<QuizQuestion>> = studyToolsDao.observeQuestionsForQuiz(quizId)

    // Profile
    suspend fun saveProfile(profile: StudentProfile) = profileSubjectDao.upsertProfile(profile)
    suspend fun getProfileOnce(): StudentProfile? = profileSubjectDao.getProfileOnce()

    // Subjects
    suspend fun countActiveSubjects(): Int = profileSubjectDao.countActiveSubjects()
    suspend fun insertSubject(subject: Subject): Long = profileSubjectDao.insertSubject(subject)
    suspend fun updateSubject(subject: Subject) = profileSubjectDao.updateSubject(subject)
    suspend fun deleteSubject(subject: Subject) = profileSubjectDao.deleteSubject(subject)

    // Timetable
    suspend fun insertTimetableEntry(entry: TimetableEntry): Long = profileSubjectDao.insertTimetableEntry(entry)
    suspend fun updateTimetableEntry(entry: TimetableEntry) = profileSubjectDao.updateTimetableEntry(entry)
    suspend fun deleteTimetableEntry(entry: TimetableEntry) = profileSubjectDao.deleteTimetableEntry(entry)

    // Assignments
    suspend fun insertAssignment(assignment: Assignment): Long = academicDao.insertAssignment(assignment)
    suspend fun updateAssignment(assignment: Assignment) = academicDao.updateAssignment(assignment)
    suspend fun deleteAssignment(assignment: Assignment) = academicDao.deleteAssignment(assignment)

    // Notes
    suspend fun countActiveNotes(): Int = academicDao.countActiveNotes()
    suspend fun getNoteById(id: Long): StudyNote? = academicDao.getNoteById(id)
    suspend fun insertNote(note: StudyNote): Long = academicDao.insertNote(note)
    suspend fun updateNote(note: StudyNote) = academicDao.updateNote(note)
    suspend fun deleteNote(note: StudyNote) = academicDao.deleteNote(note)

    // Exams
    suspend fun insertExam(exam: Exam): Long = academicDao.insertExam(exam)
    suspend fun updateExam(exam: Exam) = academicDao.updateExam(exam)
    suspend fun deleteExam(exam: Exam) = academicDao.deleteExam(exam)

    // Flashcards
    suspend fun countDecks(): Int = studyToolsDao.countDecks()
    suspend fun insertDeck(deck: FlashcardDeck): Long = studyToolsDao.insertDeck(deck)
    suspend fun updateDeck(deck: FlashcardDeck) = studyToolsDao.updateDeck(deck)
    suspend fun deleteDeck(deck: FlashcardDeck) = studyToolsDao.deleteDeck(deck)
    suspend fun insertFlashcard(card: Flashcard): Long = studyToolsDao.insertFlashcard(card)
    suspend fun updateFlashcard(card: Flashcard) = studyToolsDao.updateFlashcard(card)
    suspend fun deleteFlashcard(card: Flashcard) = studyToolsDao.deleteFlashcard(card)

    // Quizzes
    suspend fun insertQuiz(quiz: Quiz): Long = studyToolsDao.insertQuiz(quiz)
    suspend fun updateQuiz(quiz: Quiz) = studyToolsDao.updateQuiz(quiz)
    suspend fun deleteQuiz(quiz: Quiz) = studyToolsDao.deleteQuiz(quiz)
    suspend fun insertQuizQuestion(question: QuizQuestion): Long = studyToolsDao.insertQuizQuestion(question)
    suspend fun updateQuizQuestion(question: QuizQuestion) = studyToolsDao.updateQuizQuestion(question)
    suspend fun deleteQuizQuestion(question: QuizQuestion) = studyToolsDao.deleteQuizQuestion(question)
    suspend fun insertQuizAttempt(attempt: QuizAttempt): Long = studyToolsDao.insertQuizAttempt(attempt)

    // Study Sessions
    suspend fun insertStudySession(session: StudySession): Long = studyToolsDao.insertStudySession(session)
    suspend fun deleteStudySession(session: StudySession) = studyToolsDao.deleteStudySession(session)

    // Tasks
    suspend fun insertTask(task: StudyTask): Long = plannerDao.insertTask(task)
    suspend fun updateTask(task: StudyTask) = plannerDao.updateTask(task)
    suspend fun deleteTask(task: StudyTask) = plannerDao.deleteTask(task)

    // Attendance
    suspend fun insertAttendance(record: AttendanceRecord): Long = plannerDao.insertAttendance(record)
    suspend fun updateAttendance(record: AttendanceRecord) = plannerDao.updateAttendance(record)
    suspend fun deleteAttendance(record: AttendanceRecord) = plannerDao.deleteAttendance(record)

    // Grades
    suspend fun insertGrade(record: GradeRecord): Long = plannerDao.insertGrade(record)
    suspend fun updateGrade(record: GradeRecord) = plannerDao.updateGrade(record)
    suspend fun deleteGrade(record: GradeRecord) = plannerDao.deleteGrade(record)

    // Calendar Events
    suspend fun insertCalendarEvent(event: CalendarEvent): Long = plannerDao.insertCalendarEvent(event)
    suspend fun updateCalendarEvent(event: CalendarEvent) = plannerDao.updateCalendarEvent(event)
    suspend fun deleteCalendarEvent(event: CalendarEvent) = plannerDao.deleteCalendarEvent(event)

    // Reminders
    suspend fun insertReminder(reminder: ReminderEntity): Long = plannerDao.insertReminder(reminder)
    suspend fun updateReminder(reminder: ReminderEntity) = plannerDao.updateReminder(reminder)
    suspend fun deleteReminder(reminder: ReminderEntity) = plannerDao.deleteReminder(reminder)

    // Habits
    suspend fun insertHabit(habit: Habit): Long = plannerDao.insertHabit(habit)
    suspend fun updateHabit(habit: Habit) = plannerDao.updateHabit(habit)
    suspend fun deleteHabit(habit: Habit) = plannerDao.deleteHabit(habit)
    suspend fun toggleHabitCompletion(habitId: Long, epochDay: Long, completed: Boolean) {
        if (completed) {
            plannerDao.insertHabitCompletion(HabitCompletion(habitId = habitId, epochDay = epochDay))
        } else {
            plannerDao.deleteHabitCompletion(habitId, epochDay)
        }
    }

    // Documents
    suspend fun insertDocument(doc: StudyDocument): Long = plannerDao.insertDocument(doc)
    suspend fun updateDocument(doc: StudyDocument) = plannerDao.updateDocument(doc)
    suspend fun deleteDocument(doc: StudyDocument) = plannerDao.deleteDocument(doc)

    // Local Study Groups (Offline Foundation)
    suspend fun insertStudyGroup(group: StudyGroup): Long = plannerDao.insertStudyGroup(group)
    suspend fun updateStudyGroup(group: StudyGroup) = plannerDao.updateStudyGroup(group)
    suspend fun deleteStudyGroup(group: StudyGroup) = plannerDao.deleteStudyGroup(group)

    // Full snapshot & atomic wipe/restore
    suspend fun clearAllUserData() {
        db.withTransaction {
            db.clearAllTables()
        }
    }

    suspend fun resetStudentProfileOnly() {
        db.withTransaction {
            profileSubjectDao.upsertProfile(StudentProfile(id = 1, onboardingCompleted = true))
        }
    }

    suspend fun clearAcademicDataKeepProfile() {
        db.withTransaction {
            val savedProfile = profileSubjectDao.getProfileOnce()
            db.clearAllTables()
            if (savedProfile != null) {
                profileSubjectDao.upsertProfile(savedProfile)
            }
        }
    }

    suspend fun getFullDatabaseSnapshot(): DatabaseSnapshot = DatabaseSnapshot(
        profile = profileSubjectDao.getProfileOnce(),
        subjects = profileSubjectDao.getAllSubjectsOnce(),
        timetable = profileSubjectDao.getAllTimetableOnce(),
        assignments = academicDao.getAllAssignmentsOnce(),
        notes = academicDao.getAllNotesOnce(),
        exams = academicDao.getAllExamsOnce(),
        decks = studyToolsDao.getAllDecksOnce(),
        flashcards = studyToolsDao.getAllFlashcardsOnce(),
        quizzes = studyToolsDao.getAllQuizzesOnce(),
        quizQuestions = studyToolsDao.getAllQuizQuestionsOnce(),
        quizAttempts = studyToolsDao.getAllQuizAttemptsOnce(),
        studySessions = studyToolsDao.getAllStudySessionsOnce(),
        tasks = plannerDao.getAllTasksOnce(),
        attendance = plannerDao.getAllAttendanceOnce(),
        grades = plannerDao.getAllGradesOnce(),
        calendarEvents = plannerDao.getAllCalendarEventsOnce(),
        reminders = plannerDao.getAllRemindersOnce(),
        habits = plannerDao.getAllHabitsOnce(),
        habitCompletions = plannerDao.getAllHabitCompletionsOnce(),
        documents = plannerDao.getAllDocumentsOnce(),
        studyGroups = plannerDao.getAllStudyGroupsOnce()
    )

    suspend fun restoreFullSnapshot(snapshot: DatabaseSnapshot) {
        db.withTransaction {
            db.clearAllTables()
            snapshot.profile?.let { profileSubjectDao.upsertProfile(it) }
            snapshot.subjects.forEach { profileSubjectDao.insertSubject(it) }
            snapshot.timetable.forEach { profileSubjectDao.insertTimetableEntry(it) }
            snapshot.assignments.forEach { academicDao.insertAssignment(it) }
            snapshot.notes.forEach { academicDao.insertNote(it) }
            snapshot.exams.forEach { academicDao.insertExam(it) }
            snapshot.decks.forEach { studyToolsDao.insertDeck(it) }
            snapshot.flashcards.forEach { studyToolsDao.insertFlashcard(it) }
            snapshot.quizzes.forEach { studyToolsDao.insertQuiz(it) }
            snapshot.quizQuestions.forEach { studyToolsDao.insertQuizQuestion(it) }
            snapshot.quizAttempts.forEach { studyToolsDao.insertQuizAttempt(it) }
            snapshot.studySessions.forEach { studyToolsDao.insertStudySession(it) }
            snapshot.tasks.forEach { plannerDao.insertTask(it) }
            snapshot.attendance.forEach { plannerDao.insertAttendance(it) }
            snapshot.grades.forEach { plannerDao.insertGrade(it) }
            snapshot.calendarEvents.forEach { plannerDao.insertCalendarEvent(it) }
            snapshot.reminders.forEach { plannerDao.insertReminder(it) }
            snapshot.habits.forEach { plannerDao.insertHabit(it) }
            snapshot.habitCompletions.forEach { plannerDao.insertHabitCompletion(it) }
            snapshot.documents.forEach { plannerDao.insertDocument(it) }
            snapshot.studyGroups.forEach { plannerDao.insertStudyGroup(it) }
        }
    }
}

data class DatabaseSnapshot(
    val profile: StudentProfile?,
    val subjects: List<Subject>,
    val timetable: List<TimetableEntry>,
    val assignments: List<Assignment>,
    val notes: List<StudyNote>,
    val exams: List<Exam>,
    val decks: List<FlashcardDeck>,
    val flashcards: List<Flashcard>,
    val quizzes: List<Quiz>,
    val quizQuestions: List<QuizQuestion>,
    val quizAttempts: List<QuizAttempt>,
    val studySessions: List<StudySession>,
    val tasks: List<StudyTask>,
    val attendance: List<AttendanceRecord>,
    val grades: List<GradeRecord>,
    val calendarEvents: List<CalendarEvent>,
    val reminders: List<ReminderEntity>,
    val habits: List<Habit>,
    val habitCompletions: List<HabitCompletion>,
    val documents: List<StudyDocument>,
    val studyGroups: List<StudyGroup>
)
