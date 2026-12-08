package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupAndExportManager
import com.example.data.local.StudyMateDatabase
import com.example.data.local.entity.Assignment
import com.example.data.local.entity.GradeRecord
import com.example.data.local.entity.StudentProfile
import com.example.data.local.entity.StudyNote
import com.example.data.local.entity.Subject
import com.example.data.repository.StudyMateRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: StudyMateDatabase
    private lateinit var repository: StudyMateRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, StudyMateDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = StudyMateRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun appNameMatchesStudyMate() {
        assertEquals("StudyMate", context.getString(R.string.app_name))
    }

    @Test
    fun offlineDatabaseCrudAndBackupRestoreRoundTrip() = runTest {
        repository.saveProfile(StudentProfile(name = "Alex", schoolName = "Metro University", onboardingCompleted = true))
        val mathId = repository.insertSubject(Subject(name = "Mathematics", code = "MATH101"))
        repository.insertNote(StudyNote(title = "Calculus Notes", content = "Derivatives and integrals", subjectId = mathId, wordCount = 3, charCount = 25))
        repository.insertAssignment(Assignment(title = "Problem Set 1", subjectId = mathId, dueDateMillis = 1_800_000_000_000L))
        repository.insertGrade(GradeRecord(subjectId = mathId, title = "Midterm", obtainedMarks = 92.0, totalMarks = 100.0, dateEpochDay = 20_000L))

        val backupManager = BackupAndExportManager(context, repository)
        val backupFile = backupManager.exportFullJsonBackup().getOrThrow()
        assertTrue(backupFile.exists())
        val json = backupFile.readText()

        // Clear DB then restore from validated JSON
        repository.clearAllUserData()
        assertEquals(0, repository.subjects.first().size)

        val parsed = backupManager.parseAndValidateBackupJson(json).getOrThrow()
        repository.restoreFullSnapshot(parsed)

        assertEquals("Alex", repository.getProfileOnce()?.name)
        assertEquals(1, repository.subjects.first().size)
        assertEquals(1, repository.notes.first().size)
        assertEquals(1, repository.assignments.first().size)
        assertEquals(1, repository.grades.first().size)
    }
}
