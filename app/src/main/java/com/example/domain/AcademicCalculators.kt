package com.example.domain

import com.example.data.local.entity.AttendanceRecord
import com.example.data.local.entity.Flashcard
import com.example.data.local.entity.FlashcardDeck
import com.example.data.local.entity.GradeRecord
import com.example.data.local.entity.HabitCompletion
import com.example.data.local.entity.TimetableEntry
import kotlin.math.max
import kotlin.math.roundToInt

object FreePlanLimits {
    const val MAX_FREE_SUBJECTS = 6
    const val MAX_FREE_DECKS = 5
    const val MAX_FREE_NOTES = 20
    const val MAX_FREE_REMINDERS = 10
}

data class AttendanceStats(
    val totalClasses: Int,
    val presentClasses: Int,
    val absentClasses: Int,
    val lateClasses: Int,
    val excusedClasses: Int,
    val percentage: Double?, // null when no classes recorded
    val isBelowTarget: Boolean
)

data class GradeSummary(
    val percentage: Double?,
    val letterGrade: String,
    val gpa4Scale: Double?,
    val methodDescription: String,
    val assessmentCount: Int
)

enum class FlashcardRating { AGAIN, HARD, GOOD, EASY }

object AcademicCalculators {

    /**
     * Attendance percentage = Present classes / Total recorded classes * 100.
     * Returns null percentage when total recorded classes is 0 (never fabricates stats).
     */
    fun calculateAttendance(
        records: List<AttendanceRecord>,
        targetPercent: Double
    ): AttendanceStats {
        val total = records.size
        val present = records.count { it.status == "PRESENT" }
        val absent = records.count { it.status == "ABSENT" }
        val late = records.count { it.status == "LATE" }
        val excused = records.count { it.status == "EXCUSED" }
        val pct = if (total > 0) (present.toDouble() / total.toDouble()) * 100.0 else null
        return AttendanceStats(
            totalClasses = total,
            presentClasses = present,
            absentClasses = absent,
            lateClasses = late,
            excusedClasses = excused,
            percentage = pct,
            isBelowTarget = pct != null && pct < targetPercent
        )
    }

    /**
     * Grade calculation supporting weighted and unweighted assessments.
     * - If any valid assessments have positive weighting, computes weighted average across weighted items
     *   and clearly explains the weighting denominator.
     * - Otherwise computes total obtained marks / total possible marks * 100.
     * Ignores invalid records where totalMarks <= 0.
     */
    fun calculateGradeSummary(
        records: List<GradeRecord>,
        gradingSystem: String = "Percentage"
    ): GradeSummary {
        val valid = records.filter { it.totalMarks > 0.0 && it.obtainedMarks >= 0.0 }
        if (valid.isEmpty()) {
            return GradeSummary(
                percentage = null,
                letterGrade = "—",
                gpa4Scale = null,
                methodDescription = "No graded assessments recorded yet.",
                assessmentCount = 0
            )
        }
        val weightedItems = valid.filter { (it.weightPercent ?: 0.0) > 0.0 }
        val (pct, method) = if (weightedItems.isNotEmpty()) {
            val totalWeight = weightedItems.sumOf { it.weightPercent ?: 0.0 }
            val weightedSum = weightedItems.sumOf { rec ->
                val scoreRatio = (rec.obtainedMarks / rec.totalMarks).coerceIn(0.0, 1.5)
                scoreRatio * (rec.weightPercent ?: 0.0)
            }
            val result = (weightedSum / totalWeight) * 100.0
            val omitted = valid.size - weightedItems.size
            val suffix = if (omitted > 0) " ($omitted unweighted item(s) excluded from weighted sum)" else ""
            result to "Weighted average across ${weightedItems.size} weighted assessment(s) (total weight: ${totalWeight.roundToInt()}%)$suffix."
        } else {
            val totalObtained = valid.sumOf { it.obtainedMarks }
            val totalPossible = valid.sumOf { it.totalMarks }
            val result = if (totalPossible > 0.0) (totalObtained / totalPossible) * 100.0 else 0.0
            result to "Unweighted marks sum: ${formatNumber(totalObtained)} / ${formatNumber(totalPossible)} across ${valid.size} assessment(s)."
        }

        val letter = percentageToLetter(pct, gradingSystem)
        val gpa = percentageToGpa4(pct)
        return GradeSummary(
            percentage = pct,
            letterGrade = letter,
            gpa4Scale = gpa,
            methodDescription = method,
            assessmentCount = valid.size
        )
    }

    fun percentageToLetter(pct: Double, gradingSystem: String): String {
        return when (gradingSystem) {
            "UK Honours" -> when {
                pct >= 70.0 -> "First (1st)"
                pct >= 60.0 -> "Upper Second (2:1)"
                pct >= 50.0 -> "Lower Second (2:2)"
                pct >= 40.0 -> "Third (3rd)"
                else -> "Fail"
            }
            else -> when {
                pct >= 93.0 -> "A"
                pct >= 90.0 -> "A-"
                pct >= 87.0 -> "B+"
                pct >= 83.0 -> "B"
                pct >= 80.0 -> "B-"
                pct >= 77.0 -> "C+"
                pct >= 73.0 -> "C"
                pct >= 70.0 -> "C-"
                pct >= 60.0 -> "D"
                else -> "F"
            }
        }
    }

    fun percentageToGpa4(pct: Double): Double = when {
        pct >= 93.0 -> 4.0
        pct >= 90.0 -> 3.7
        pct >= 87.0 -> 3.3
        pct >= 83.0 -> 3.0
        pct >= 80.0 -> 2.7
        pct >= 77.0 -> 2.3
        pct >= 73.0 -> 2.0
        pct >= 70.0 -> 1.7
        pct >= 67.0 -> 1.3
        pct >= 60.0 -> 1.0
        else -> 0.0
    }

    /**
     * Detects overlapping classes on the same day of week and schedule name.
     */
    fun findTimetableConflicts(
        candidate: TimetableEntry,
        existingEntries: List<TimetableEntry>
    ): List<TimetableEntry> {
        return existingEntries.filter { other ->
            other.id != candidate.id &&
                other.scheduleName.equals(candidate.scheduleName, ignoreCase = true) &&
                other.dayOfWeek == candidate.dayOfWeek &&
                candidate.startMinutes < other.endMinutes &&
                candidate.endMinutes > other.startMinutes
        }
    }

    /**
     * Local spaced-repetition review calculator using deck's configurable intervals.
     */
    fun scheduleNextFlashcardReview(
        card: Flashcard,
        deck: FlashcardDeck,
        rating: FlashcardRating,
        nowMillis: Long
    ): Flashcard {
        val dayMillis = 24L * 60L * 60L * 1000L
        val minMillis = 60L * 1000L
        return when (rating) {
            FlashcardRating.AGAIN -> card.copy(
                repetitions = 0,
                intervalDays = 0,
                easeFactor = max(1.3, card.easeFactor - 0.2),
                difficulty = "HARD",
                status = "LEARNING",
                lastReviewedMillis = nowMillis,
                nextReviewMillis = nowMillis + deck.againIntervalMinutes * minMillis
            )
            FlashcardRating.HARD -> {
                val nextDays = max(deck.hardIntervalDays, (card.intervalDays * 1.2).roundToInt())
                card.copy(
                    repetitions = card.repetitions + 1,
                    intervalDays = nextDays,
                    easeFactor = max(1.3, card.easeFactor - 0.15),
                    difficulty = "HARD",
                    status = "LEARNING",
                    lastReviewedMillis = nowMillis,
                    nextReviewMillis = nowMillis + nextDays * dayMillis
                )
            }
            FlashcardRating.GOOD -> {
                val nextDays = when (card.repetitions) {
                    0 -> deck.goodIntervalDays
                    else -> max(deck.goodIntervalDays, (card.intervalDays * card.easeFactor).roundToInt())
                }
                val newReps = card.repetitions + 1
                card.copy(
                    repetitions = newReps,
                    intervalDays = nextDays,
                    difficulty = "MEDIUM",
                    status = if (newReps >= 2) "COMPLETED" else "LEARNING",
                    lastReviewedMillis = nowMillis,
                    nextReviewMillis = nowMillis + nextDays * dayMillis
                )
            }
            FlashcardRating.EASY -> {
                val nextDays = when (card.repetitions) {
                    0 -> deck.easyIntervalDays
                    else -> max(deck.easyIntervalDays, (card.intervalDays * card.easeFactor * 1.3).roundToInt())
                }
                card.copy(
                    repetitions = card.repetitions + 1,
                    intervalDays = nextDays,
                    easeFactor = card.easeFactor + 0.15,
                    difficulty = "EASY",
                    status = "COMPLETED",
                    lastReviewedMillis = nowMillis,
                    nextReviewMillis = nowMillis + nextDays * dayMillis
                )
            }
        }
    }

    /**
     * Calculates current daily streak up to todayEpochDay (or yesterday if not yet checked in today).
     */
    fun calculateHabitStreak(
        completions: List<HabitCompletion>,
        todayEpochDay: Long
    ): Pair<Int, Int> {
        val days = completions.map { it.epochDay }.distinct().sorted()
        if (days.isEmpty()) return 0 to 0

        // Longest streak
        var longest = 1
        var run = 1
        for (i in 1 until days.size) {
            if (days[i] == days[i - 1] + 1L) {
                run++
                if (run > longest) longest = run
            } else {
                run = 1
            }
        }

        // Current streak
        val daySet = days.toSet()
        var cursor = when {
            todayEpochDay in daySet -> todayEpochDay
            (todayEpochDay - 1L) in daySet -> todayEpochDay - 1L
            else -> return 0 to longest
        }
        var current = 0
        while (cursor in daySet) {
            current++
            cursor--
        }
        return current to longest
    }

    fun countWordsAndChars(text: String): Pair<Int, Int> {
        val trimmed = text.trim()
        val words = if (trimmed.isEmpty()) 0 else trimmed.split(Regex("\\s+")).size
        return words to text.length
    }

    fun formatNumber(value: Double): String {
        return if (value == value.toLong().toDouble()) {
            value.toLong().toString()
        } else {
            String.format("%.1f", value)
        }
    }
}
