package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "student_profile")
data class StudentProfile(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val avatarUri: String? = null,
    val schoolName: String = "",
    val educationLevel: String = "University",
    val classOrSemester: String = "",
    val academicYear: String = "",
    val studyGoals: String = "",
    val dailyStudyGoalMinutes: Int = 120,
    val preferredStudyHours: String = "18:00 - 21:00",
    val weekStartDay: Int = 1, // 1 = Monday, 7 = Sunday
    val gradingSystem: String = "Percentage",
    val attendanceTargetPercent: Double = 75.0,
    val onboardingCompleted: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "subjects")
data class Subject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val code: String = "",
    val teacherName: String = "",
    val colorArgb: Long = 0xFF3651B5L,
    val iconKey: String = "book",
    val semester: String = "",
    val creditHours: Double = 3.0,
    val description: String = "",
    val examDateMillis: Long? = null,
    val studyTargetMinutesPerWeek: Int = 180,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "timetable_entries",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subjectId"), Index("dayOfWeek")]
)
data class TimetableEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val scheduleName: String = "Current Semester",
    val dayOfWeek: Int, // 1 = Monday .. 7 = Sunday
    val startMinutes: Int, // minutes from midnight (e.g. 540 = 09:00)
    val endMinutes: Int,
    val teacherName: String = "",
    val classroom: String = "",
    val colorArgb: Long = 0xFF3651B5L,
    val repeatSchedule: String = "Weekly",
    val notes: String = "",
    val reminderMinutesBefore: Int = 15,
    val lastCompletedEpochDay: Long? = null
)

@Entity(
    tableName = "assignments",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("subjectId"), Index("dueDateMillis")]
)
data class Assignment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subjectId: Long? = null,
    val description: String = "",
    val assignedDateMillis: Long = System.currentTimeMillis(),
    val dueDateMillis: Long,
    val priority: String = "MEDIUM", // LOW, MEDIUM, HIGH, URGENT
    val status: String = "NOT_STARTED", // NOT_STARTED, IN_PROGRESS, COMPLETED, SUBMITTED
    val attachmentsJson: String = "[]",
    val notes: String = "",
    val reminderMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "study_notes",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("subjectId"), Index("updatedAtMillis")]
)
data class StudyNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String = "",
    val subjectId: Long? = null,
    val folderName: String = "General",
    val tagsCsv: String = "",
    val category: String = "Lecture Notes",
    val attachmentsJson: String = "[]",
    val isFavorite: Boolean = false,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isPrivate: Boolean = false,
    val pinHash: String? = null,
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "exams",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("subjectId"), Index("examDateMillis")]
)
data class Exam(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val subjectId: Long? = null,
    val examDateMillis: Long,
    val startMinutes: Int = 540,
    val durationMinutes: Int = 120,
    val location: String = "",
    val totalMarks: Double = 100.0,
    val obtainedMarks: Double? = null,
    val preparationStatus: String = "NOT_STARTED", // NOT_STARTED, IN_PROGRESS, READY, COMPLETED
    val checklistJson: String = "[]",
    val revisionSchedule: String = "",
    val notes: String = "",
    val reminderMillis: Long? = null
)
