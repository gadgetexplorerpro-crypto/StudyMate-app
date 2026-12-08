package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "flashcard_decks",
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
data class FlashcardDeck(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val subjectId: Long? = null,
    val description: String = "",
    val againIntervalMinutes: Int = 10,
    val hardIntervalDays: Int = 1,
    val goodIntervalDays: Int = 3,
    val easyIntervalDays: Int = 7,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "flashcards",
    foreignKeys = [
        ForeignKey(
            entity = FlashcardDeck::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("deckId"), Index("subjectId"), Index("nextReviewMillis")]
)
data class Flashcard(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deckId: Long,
    val subjectId: Long? = null,
    val question: String,
    val answer: String,
    val topic: String = "",
    val imageUri: String? = null,
    val tagsCsv: String = "",
    val difficulty: String = "MEDIUM", // EASY, MEDIUM, HARD
    val repetitions: Int = 0,
    val intervalDays: Int = 0,
    val easeFactor: Double = 2.5,
    val nextReviewMillis: Long = 0L,
    val lastReviewedMillis: Long? = null,
    val status: String = "NEW" // NEW, LEARNING, COMPLETED
)

@Entity(
    tableName = "quizzes",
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
data class Quiz(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subjectId: Long? = null,
    val description: String = "",
    val timeLimitMinutes: Int = 0, // 0 = untimed
    val shuffleQuestions: Boolean = false,
    val shuffleOptions: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "quiz_questions",
    foreignKeys = [
        ForeignKey(
            entity = Quiz::class,
            parentColumns = ["id"],
            childColumns = ["quizId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("quizId")]
)
data class QuizQuestion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val quizId: Long,
    val questionType: String = "MCQ", // MCQ, TRUE_FALSE, FILL_BLANK, SHORT_ANSWER, MATCHING
    val prompt: String,
    val optionsJson: String = "[]", // choices or "left::right" pairs
    val correctAnswer: String,
    val explanation: String = "",
    val points: Double = 1.0
)

@Entity(
    tableName = "quiz_attempts",
    foreignKeys = [
        ForeignKey(
            entity = Quiz::class,
            parentColumns = ["id"],
            childColumns = ["quizId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("quizId"), Index("completedAtMillis")]
)
data class QuizAttempt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val quizId: Long,
    val subjectId: Long? = null,
    val mode: String = "PRACTICE", // PRACTICE, TIMED, REVISION
    val score: Double,
    val maxScore: Double,
    val correctCount: Int,
    val totalQuestions: Int,
    val durationSeconds: Int,
    val completedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "study_sessions",
    foreignKeys = [
        ForeignKey(
            entity = Subject::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("subjectId"), Index("completedAtMillis")]
)
data class StudySession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long? = null,
    val mode: String = "POMODORO", // POMODORO, CUSTOM, FOCUS
    val plannedMinutes: Int,
    val actualCompletedSeconds: Int,
    val startedAtMillis: Long,
    val completedAtMillis: Long,
    val notes: String = "",
    val wasCompleted: Boolean = true
)
