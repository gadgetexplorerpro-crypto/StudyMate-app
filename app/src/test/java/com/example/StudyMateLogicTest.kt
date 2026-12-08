package com.example

import com.example.data.local.entity.AttendanceRecord
import com.example.data.local.entity.Flashcard
import com.example.data.local.entity.FlashcardDeck
import com.example.data.local.entity.GradeRecord
import com.example.data.local.entity.HabitCompletion
import com.example.data.local.entity.TimetableEntry
import com.example.domain.AcademicCalculators
import com.example.domain.FlashcardRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyMateLogicTest {

    @Test
    fun attendanceCalculation_exactFormulaAndEmptyState() {
        val empty = AcademicCalculators.calculateAttendance(emptyList(), 75.0)
        assertNull(empty.percentage)
        assertFalse(empty.isBelowTarget)

        val records = listOf(
            AttendanceRecord(subjectId = 1, epochDay = 1, status = "PRESENT"),
            AttendanceRecord(subjectId = 1, epochDay = 2, status = "PRESENT"),
            AttendanceRecord(subjectId = 1, epochDay = 3, status = "ABSENT"),
            AttendanceRecord(subjectId = 1, epochDay = 4, status = "LATE")
        )
        val stats = AcademicCalculators.calculateAttendance(records, 75.0)
        assertEquals(4, stats.totalClasses)
        assertEquals(2, stats.presentClasses)
        assertEquals(50.0, stats.percentage!!, 0.01)
        assertTrue(stats.isBelowTarget)
    }

    @Test
    fun gradeCalculation_weightedAndUnweighted() {
        val unweighted = listOf(
            GradeRecord(subjectId = 1, title = "Quiz 1", obtainedMarks = 18.0, totalMarks = 20.0, dateEpochDay = 1),
            GradeRecord(subjectId = 1, title = "Midterm", obtainedMarks = 72.0, totalMarks = 80.0, dateEpochDay = 2)
        )
        val resUnweighted = AcademicCalculators.calculateGradeSummary(unweighted, "Percentage")
        assertEquals(90.0, resUnweighted.percentage!!, 0.01)
        assertEquals("A-", resUnweighted.letterGrade)

        val weighted = listOf(
            GradeRecord(subjectId = 1, title = "Midterm", obtainedMarks = 80.0, totalMarks = 100.0, weightPercent = 40.0, dateEpochDay = 1),
            GradeRecord(subjectId = 1, title = "Final", obtainedMarks = 95.0, totalMarks = 100.0, weightPercent = 60.0, dateEpochDay = 2)
        )
        val resWeighted = AcademicCalculators.calculateGradeSummary(weighted, "UK Honours")
        // 80*0.4 + 95*0.6 = 32 + 57 = 89.0
        assertEquals(89.0, resWeighted.percentage!!, 0.01)
        assertEquals("First (1st)", resWeighted.letterGrade)
    }

    @Test
    fun timetableConflictDetection_detectsOverlapsAccurately() {
        val existing = listOf(
            TimetableEntry(id = 1, subjectId = 1, scheduleName = "Fall", dayOfWeek = 1, startMinutes = 540, endMinutes = 630), // 09:00-10:30
            TimetableEntry(id = 2, subjectId = 2, scheduleName = "Fall", dayOfWeek = 1, startMinutes = 660, endMinutes = 720)  // 11:00-12:00
        )
        val overlapping = TimetableEntry(id = 0, subjectId = 3, scheduleName = "Fall", dayOfWeek = 1, startMinutes = 600, endMinutes = 680)
        val nonOverlapping = TimetableEntry(id = 0, subjectId = 3, scheduleName = "Fall", dayOfWeek = 1, startMinutes = 630, endMinutes = 660)

        assertEquals(2, AcademicCalculators.findTimetableConflicts(overlapping, existing).size)
        assertTrue(AcademicCalculators.findTimetableConflicts(nonOverlapping, existing).isEmpty())
    }

    @Test
    fun spacedRepetition_updatesIntervalAndStatus() {
        val deck = FlashcardDeck(id = 1, name = "Biology", againIntervalMinutes = 10, hardIntervalDays = 1, goodIntervalDays = 3, easyIntervalDays = 7)
        val card = Flashcard(id = 1, deckId = 1, question = "ATP?", answer = "Adenosine triphosphate")
        val now = 1_700_000_000_000L

        val afterGood = AcademicCalculators.scheduleNextFlashcardReview(card, deck, FlashcardRating.GOOD, now)
        assertEquals(3, afterGood.intervalDays)
        assertEquals(1, afterGood.repetitions)
        assertEquals("LEARNING", afterGood.status)

        val afterSecondGood = AcademicCalculators.scheduleNextFlashcardReview(afterGood, deck, FlashcardRating.GOOD, now)
        assertEquals("COMPLETED", afterSecondGood.status)
        assertTrue(afterSecondGood.intervalDays >= 3)

        val afterAgain = AcademicCalculators.scheduleNextFlashcardReview(afterSecondGood, deck, FlashcardRating.AGAIN, now)
        assertEquals(0, afterAgain.repetitions)
        assertEquals(now + 10 * 60_000L, afterAgain.nextReviewMillis)
    }

    @Test
    fun habitStreakCalculation_currentAndLongest() {
        val today = 20_000L
        val completions = listOf(
            HabitCompletion(habitId = 1, epochDay = today - 10),
            HabitCompletion(habitId = 1, epochDay = today - 9),
            HabitCompletion(habitId = 1, epochDay = today - 8),
            HabitCompletion(habitId = 1, epochDay = today - 7),
            HabitCompletion(habitId = 1, epochDay = today - 2),
            HabitCompletion(habitId = 1, epochDay = today - 1),
            HabitCompletion(habitId = 1, epochDay = today)
        )
        val (current, longest) = AcademicCalculators.calculateHabitStreak(completions, today)
        assertEquals(3, current)
        assertEquals(4, longest)
    }
}
