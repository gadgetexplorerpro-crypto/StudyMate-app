package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileAndSubjectDao {
    @Query("SELECT * FROM student_profile WHERE id = 1")
    fun observeProfile(): Flow<StudentProfile?>

    @Query("SELECT * FROM student_profile WHERE id = 1")
    suspend fun getProfileOnce(): StudentProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: StudentProfile)

    @Query("SELECT * FROM subjects ORDER BY isArchived ASC, isFavorite DESC, name ASC")
    fun observeAllSubjects(): Flow<List<Subject>>

    @Query("SELECT * FROM subjects ORDER BY id ASC")
    suspend fun getAllSubjectsOnce(): List<Subject>

    @Query("SELECT * FROM subjects WHERE id = :id")
    fun observeSubjectById(id: Long): Flow<Subject?>

    @Query("SELECT COUNT(*) FROM subjects WHERE isArchived = 0")
    suspend fun countActiveSubjects(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: Subject): Long

    @Update
    suspend fun updateSubject(subject: Subject)

    @Delete
    suspend fun deleteSubject(subject: Subject)

    @Query("SELECT * FROM timetable_entries ORDER BY dayOfWeek ASC, startMinutes ASC")
    fun observeAllTimetable(): Flow<List<TimetableEntry>>

    @Query("SELECT * FROM timetable_entries ORDER BY id ASC")
    suspend fun getAllTimetableOnce(): List<TimetableEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimetableEntry(entry: TimetableEntry): Long

    @Update
    suspend fun updateTimetableEntry(entry: TimetableEntry)

    @Delete
    suspend fun deleteTimetableEntry(entry: TimetableEntry)
}

@Dao
interface AcademicWorkDao {
    @Query("SELECT * FROM assignments ORDER BY dueDateMillis ASC")
    fun observeAllAssignments(): Flow<List<Assignment>>

    @Query("SELECT * FROM assignments ORDER BY id ASC")
    suspend fun getAllAssignmentsOnce(): List<Assignment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssignment(assignment: Assignment): Long

    @Update
    suspend fun updateAssignment(assignment: Assignment)

    @Delete
    suspend fun deleteAssignment(assignment: Assignment)

    @Query("SELECT * FROM study_notes ORDER BY isArchived ASC, isPinned DESC, updatedAtMillis DESC")
    fun observeAllNotes(): Flow<List<StudyNote>>

    @Query("SELECT * FROM study_notes ORDER BY id ASC")
    suspend fun getAllNotesOnce(): List<StudyNote>

    @Query("SELECT * FROM study_notes WHERE id = :id")
    suspend fun getNoteById(id: Long): StudyNote?

    @Query("SELECT COUNT(*) FROM study_notes WHERE isArchived = 0")
    suspend fun countActiveNotes(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: StudyNote): Long

    @Update
    suspend fun updateNote(note: StudyNote)

    @Delete
    suspend fun deleteNote(note: StudyNote)

    @Query("SELECT * FROM exams ORDER BY examDateMillis ASC")
    fun observeAllExams(): Flow<List<Exam>>

    @Query("SELECT * FROM exams ORDER BY id ASC")
    suspend fun getAllExamsOnce(): List<Exam>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExam(exam: Exam): Long

    @Update
    suspend fun updateExam(exam: Exam)

    @Delete
    suspend fun deleteExam(exam: Exam)
}

@Dao
interface StudyToolsDao {
    @Query("SELECT * FROM flashcard_decks ORDER BY createdAtMillis DESC")
    fun observeAllDecks(): Flow<List<FlashcardDeck>>

    @Query("SELECT * FROM flashcard_decks ORDER BY id ASC")
    suspend fun getAllDecksOnce(): List<FlashcardDeck>

    @Query("SELECT COUNT(*) FROM flashcard_decks")
    suspend fun countDecks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeck(deck: FlashcardDeck): Long

    @Update
    suspend fun updateDeck(deck: FlashcardDeck)

    @Delete
    suspend fun deleteDeck(deck: FlashcardDeck)

    @Query("SELECT * FROM flashcards ORDER BY nextReviewMillis ASC, id ASC")
    fun observeAllFlashcards(): Flow<List<Flashcard>>

    @Query("SELECT * FROM flashcards ORDER BY id ASC")
    suspend fun getAllFlashcardsOnce(): List<Flashcard>

    @Query("SELECT * FROM flashcards WHERE deckId = :deckId ORDER BY nextReviewMillis ASC, id ASC")
    fun observeFlashcardsForDeck(deckId: Long): Flow<List<Flashcard>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFlashcard(card: Flashcard): Long

    @Update
    suspend fun updateFlashcard(card: Flashcard)

    @Delete
    suspend fun deleteFlashcard(card: Flashcard)

    @Query("SELECT * FROM quizzes ORDER BY createdAtMillis DESC")
    fun observeAllQuizzes(): Flow<List<Quiz>>

    @Query("SELECT * FROM quizzes ORDER BY id ASC")
    suspend fun getAllQuizzesOnce(): List<Quiz>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuiz(quiz: Quiz): Long

    @Update
    suspend fun updateQuiz(quiz: Quiz)

    @Delete
    suspend fun deleteQuiz(quiz: Quiz)

    @Query("SELECT * FROM quiz_questions ORDER BY id ASC")
    fun observeAllQuizQuestions(): Flow<List<QuizQuestion>>

    @Query("SELECT * FROM quiz_questions ORDER BY id ASC")
    suspend fun getAllQuizQuestionsOnce(): List<QuizQuestion>

    @Query("SELECT * FROM quiz_questions WHERE quizId = :quizId ORDER BY id ASC")
    fun observeQuestionsForQuiz(quizId: Long): Flow<List<QuizQuestion>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuizQuestion(question: QuizQuestion): Long

    @Update
    suspend fun updateQuizQuestion(question: QuizQuestion)

    @Delete
    suspend fun deleteQuizQuestion(question: QuizQuestion)

    @Query("SELECT * FROM quiz_attempts ORDER BY completedAtMillis DESC")
    fun observeAllQuizAttempts(): Flow<List<QuizAttempt>>

    @Query("SELECT * FROM quiz_attempts ORDER BY id ASC")
    suspend fun getAllQuizAttemptsOnce(): List<QuizAttempt>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuizAttempt(attempt: QuizAttempt): Long

    @Query("SELECT * FROM study_sessions ORDER BY completedAtMillis DESC")
    fun observeAllStudySessions(): Flow<List<StudySession>>

    @Query("SELECT * FROM study_sessions ORDER BY id ASC")
    suspend fun getAllStudySessionsOnce(): List<StudySession>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudySession(session: StudySession): Long

    @Delete
    suspend fun deleteStudySession(session: StudySession)
}

@Dao
interface PlannerAndTrackingDao {
    @Query("SELECT * FROM study_tasks ORDER BY isCompleted ASC, scheduledEpochDay ASC, id DESC")
    fun observeAllTasks(): Flow<List<StudyTask>>

    @Query("SELECT * FROM study_tasks ORDER BY id ASC")
    suspend fun getAllTasksOnce(): List<StudyTask>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: StudyTask): Long

    @Update
    suspend fun updateTask(task: StudyTask)

    @Delete
    suspend fun deleteTask(task: StudyTask)

    @Query("SELECT * FROM attendance_records ORDER BY epochDay DESC, recordedAtMillis DESC")
    fun observeAllAttendance(): Flow<List<AttendanceRecord>>

    @Query("SELECT * FROM attendance_records ORDER BY id ASC")
    suspend fun getAllAttendanceOnce(): List<AttendanceRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(record: AttendanceRecord): Long

    @Update
    suspend fun updateAttendance(record: AttendanceRecord)

    @Delete
    suspend fun deleteAttendance(record: AttendanceRecord)

    @Query("SELECT * FROM grade_records ORDER BY dateEpochDay DESC, id DESC")
    fun observeAllGrades(): Flow<List<GradeRecord>>

    @Query("SELECT * FROM grade_records ORDER BY id ASC")
    suspend fun getAllGradesOnce(): List<GradeRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrade(record: GradeRecord): Long

    @Update
    suspend fun updateGrade(record: GradeRecord)

    @Delete
    suspend fun deleteGrade(record: GradeRecord)

    @Query("SELECT * FROM calendar_events ORDER BY startMillis ASC")
    fun observeAllCalendarEvents(): Flow<List<CalendarEvent>>

    @Query("SELECT * FROM calendar_events ORDER BY id ASC")
    suspend fun getAllCalendarEventsOnce(): List<CalendarEvent>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCalendarEvent(event: CalendarEvent): Long

    @Update
    suspend fun updateCalendarEvent(event: CalendarEvent)

    @Delete
    suspend fun deleteCalendarEvent(event: CalendarEvent)

    @Query("SELECT * FROM reminders ORDER BY triggerAtMillis ASC")
    fun observeAllReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY id ASC")
    suspend fun getAllRemindersOnce(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Update
    suspend fun updateReminder(reminder: ReminderEntity)

    @Delete
    suspend fun deleteReminder(reminder: ReminderEntity)

    @Query("SELECT * FROM habits ORDER BY createdAtMillis DESC")
    fun observeAllHabits(): Flow<List<Habit>>

    @Query("SELECT * FROM habits ORDER BY id ASC")
    suspend fun getAllHabitsOnce(): List<Habit>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: Habit): Long

    @Update
    suspend fun updateHabit(habit: Habit)

    @Delete
    suspend fun deleteHabit(habit: Habit)

    @Query("SELECT * FROM habit_completions ORDER BY epochDay DESC")
    fun observeAllHabitCompletions(): Flow<List<HabitCompletion>>

    @Query("SELECT * FROM habit_completions ORDER BY id ASC")
    suspend fun getAllHabitCompletionsOnce(): List<HabitCompletion>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHabitCompletion(completion: HabitCompletion): Long

    @Query("DELETE FROM habit_completions WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun deleteHabitCompletion(habitId: Long, epochDay: Long)

    @Query("SELECT * FROM study_documents ORDER BY isFavorite DESC, importedAtMillis DESC")
    fun observeAllDocuments(): Flow<List<StudyDocument>>

    @Query("SELECT * FROM study_documents ORDER BY id ASC")
    suspend fun getAllDocumentsOnce(): List<StudyDocument>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: StudyDocument): Long

    @Update
    suspend fun updateDocument(document: StudyDocument)

    @Delete
    suspend fun deleteDocument(document: StudyDocument)

    @Query("SELECT * FROM study_groups ORDER BY createdAtMillis DESC")
    fun observeAllStudyGroups(): Flow<List<StudyGroup>>

    @Query("SELECT * FROM study_groups ORDER BY id ASC")
    suspend fun getAllStudyGroupsOnce(): List<StudyGroup>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyGroup(group: StudyGroup): Long

    @Update
    suspend fun updateStudyGroup(group: StudyGroup)

    @Delete
    suspend fun deleteStudyGroup(group: StudyGroup)
}
