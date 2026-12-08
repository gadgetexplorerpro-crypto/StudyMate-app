package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "study_tasks",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("subjectId"), Index("scheduledEpochDay")]
)
data class StudyTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val subjectId: Long? = null,
    val scheduledEpochDay: Long,
    val dueTimeMinutes: Int? = null,
    val priority: String = "MEDIUM", // LOW, MEDIUM, HIGH
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val estimatedMinutes: Int = 30,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attendance_records",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subjectId"), Index("epochDay")]
)
data class AttendanceRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val epochDay: Long,
    val status: String, // PRESENT, ABSENT, LATE, EXCUSED
    val notes: String = "",
    val recordedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "grade_records",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subjectId"), Index("dateEpochDay")]
)
data class GradeRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val title: String,
    val assessmentType: String = "TEST", // ASSIGNMENT, QUIZ, TEST, MIDTERM, FINAL_EXAM, PROJECT, PRACTICAL
    val obtainedMarks: Double,
    val totalMarks: Double,
    val weightPercent: Double? = null,
    val dateEpochDay: Long,
    val semester: String = "",
    val notes: String = ""
)

@Entity(
    tableName = "calendar_events",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("subjectId"), Index("startMillis")]
)
data class CalendarEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val subjectId: Long? = null,
    val eventType: String = "CUSTOM", // CLASS, HOMEWORK, EXAM, STUDY_SESSION, PERSONAL, REVISION, CUSTOM
    val startMillis: Long,
    val endMillis: Long,
    val isAllDay: Boolean = false,
    val recurrenceRule: String = "NONE", // NONE, DAILY, WEEKLY, MONTHLY
    val isCompleted: Boolean = false,
    val reminderMinutesBefore: Int? = null
)

@Entity(
    tableName = "reminders",
    indices = [Index("triggerAtMillis")]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String = "",
    val triggerAtMillis: Long,
    val relatedType: String = "CUSTOM", // CLASS, ASSIGNMENT, EXAM, EVENT, HABIT, CUSTOM
    val relatedId: Long? = null,
    val isFired: Boolean = false,
    val isEnabled: Boolean = true
)

@Entity(
    tableName = "habits",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("subjectId")]
)
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val subjectId: Long? = null,
    val weeklyGoalDays: Int = 5,
    val reminderMinutesOfDay: Int? = null,
    val colorArgb: Long = 0xFF3651B5L,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "habit_completions",
    foreignKeys = [
        ForeignKey(
            entity = Habit::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["habitId", "epochDay"], unique = true)]
)
data class HabitCompletion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val epochDay: Long,
    val completedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "study_documents",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("subjectId")]
)
data class StudyDocument(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val uriString: String,
    val localFilePath: String? = null,
    val mimeType: String = "application/pdf",
    val fileSizeBytes: Long = 0L,
    val category: String = "STUDY_MATERIAL", // PDF_NOTES, LECTURE_SLIDES, ASSIGNMENT, STUDY_MATERIAL, EXAM_PAPER, CERTIFICATE, IMAGE, OTHER
    val subjectId: Long? = null,
    val isFavorite: Boolean = false,
    val importedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "study_groups",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("subjectId")]
)
data class StudyGroup(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val subjectId: Long? = null,
    val membersCsv: String = "",
    val objectives: String = "",
    val sharedSessionPlan: String = "",
    val groupNotes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)
