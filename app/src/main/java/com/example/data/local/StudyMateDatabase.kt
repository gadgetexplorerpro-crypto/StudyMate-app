package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.local.dao.AcademicWorkDao
import com.example.data.local.dao.PlannerAndTrackingDao
import com.example.data.local.dao.ProfileAndSubjectDao
import com.example.data.local.dao.StudyToolsDao
import com.example.data.local.entity.*

@Database(
    entities = [
        StudentProfile::class,
        Subject::class,
        TimetableEntry::class,
        Assignment::class,
        StudyNote::class,
        Exam::class,
        FlashcardDeck::class,
        Flashcard::class,
        Quiz::class,
        QuizQuestion::class,
        QuizAttempt::class,
        StudySession::class,
        StudyTask::class,
        AttendanceRecord::class,
        GradeRecord::class,
        CalendarEvent::class,
        ReminderEntity::class,
        Habit::class,
        HabitCompletion::class,
        StudyDocument::class,
        StudyGroup::class
    ],
    version = 1,
    exportSchema = false
)
abstract class StudyMateDatabase : RoomDatabase() {
    abstract fun profileAndSubjectDao(): ProfileAndSubjectDao
    abstract fun academicWorkDao(): AcademicWorkDao
    abstract fun studyToolsDao(): StudyToolsDao
    abstract fun plannerAndTrackingDao(): PlannerAndTrackingDao

    companion object {
        @Volatile
        private var INSTANCE: StudyMateDatabase? = null

        fun getInstance(context: Context): StudyMateDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudyMateDatabase::class.java,
                    "studymate_offline.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
