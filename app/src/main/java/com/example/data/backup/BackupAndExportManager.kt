package com.example.data.backup

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.local.entity.*
import com.example.data.repository.DatabaseSnapshot
import com.example.data.repository.StudyMateRepository
import com.example.domain.AcademicCalculators
import com.example.domain.DateTimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class BackupAndExportManager(
    private val context: Context,
    private val repository: StudyMateRepository
) {
    private val exportsDir: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    private val documentsDir: File
        get() = File(context.filesDir, "documents").apply { mkdirs() }

    /**
     * Copies a user-picked SAF document into private app storage for reliable offline access.
     */
    suspend fun importDocumentLocally(uri: Uri): Result<Triple<String, String, Long>> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = "document_${System.currentTimeMillis()}"
            var sizeBytes = 0L
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
            val safeFileName = "${System.currentTimeMillis()}_${displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")}"
            val destFile = File(documentsDir, safeFileName)
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open selected document.")
            if (sizeBytes <= 0L) sizeBytes = destFile.length()
            Triple(displayName, destFile.absolutePath, sizeBytes)
        }
    }

    fun calculateStorageUsageBytes(): Pair<Long, Long> {
        val docsBytes = documentsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val cacheBytes = context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return docsBytes to cacheBytes
    }

    fun clearCache(): Long {
        val before = context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        return before
    }

    fun deleteAllLocalDocumentFiles() {
        documentsDir.listFiles()?.forEach { it.deleteRecursively() }
    }

    // =====================================================
    // FULL JSON BACKUP & VALIDATED RESTORE
    // =====================================================

    suspend fun exportFullJsonBackup(): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val snap = repository.getFullDatabaseSnapshot()
            val root = JSONObject().apply {
                put("app", "StudyMate")
                put("schemaVersion", 1)
                put("exportedAtMillis", System.currentTimeMillis())
                put("profile", snap.profile?.let { p ->
                    JSONObject().apply {
                        put("name", p.name)
                        put("avatarUri", p.avatarUri ?: JSONObject.NULL)
                        put("schoolName", p.schoolName)
                        put("educationLevel", p.educationLevel)
                        put("classOrSemester", p.classOrSemester)
                        put("academicYear", p.academicYear)
                        put("studyGoals", p.studyGoals)
                        put("dailyStudyGoalMinutes", p.dailyStudyGoalMinutes)
                        put("preferredStudyHours", p.preferredStudyHours)
                        put("weekStartDay", p.weekStartDay)
                        put("gradingSystem", p.gradingSystem)
                        put("attendanceTargetPercent", p.attendanceTargetPercent)
                        put("onboardingCompleted", p.onboardingCompleted)
                    }
                } ?: JSONObject.NULL)
                put("subjects", JSONArray().apply {
                    snap.subjects.forEach { s ->
                        put(JSONObject().apply {
                            put("id", s.id); put("name", s.name); put("code", s.code)
                            put("teacherName", s.teacherName); put("colorArgb", s.colorArgb)
                            put("iconKey", s.iconKey); put("semester", s.semester)
                            put("creditHours", s.creditHours); put("description", s.description)
                            put("examDateMillis", s.examDateMillis ?: JSONObject.NULL)
                            put("studyTargetMinutesPerWeek", s.studyTargetMinutesPerWeek)
                            put("isFavorite", s.isFavorite); put("isArchived", s.isArchived)
                            put("createdAtMillis", s.createdAtMillis)
                        })
                    }
                })
                put("timetable", JSONArray().apply {
                    snap.timetable.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id); put("subjectId", t.subjectId); put("scheduleName", t.scheduleName)
                            put("dayOfWeek", t.dayOfWeek); put("startMinutes", t.startMinutes)
                            put("endMinutes", t.endMinutes); put("teacherName", t.teacherName)
                            put("classroom", t.classroom); put("colorArgb", t.colorArgb)
                            put("repeatSchedule", t.repeatSchedule); put("notes", t.notes)
                            put("reminderMinutesBefore", t.reminderMinutesBefore)
                            put("lastCompletedEpochDay", t.lastCompletedEpochDay ?: JSONObject.NULL)
                        })
                    }
                })
                put("assignments", JSONArray().apply {
                    snap.assignments.forEach { a ->
                        put(JSONObject().apply {
                            put("id", a.id); put("title", a.title)
                            put("subjectId", a.subjectId ?: JSONObject.NULL)
                            put("description", a.description); put("assignedDateMillis", a.assignedDateMillis)
                            put("dueDateMillis", a.dueDateMillis); put("priority", a.priority)
                            put("status", a.status); put("attachmentsJson", a.attachmentsJson)
                            put("notes", a.notes); put("reminderMillis", a.reminderMillis ?: JSONObject.NULL)
                            put("createdAtMillis", a.createdAtMillis)
                        })
                    }
                })
                put("notes", JSONArray().apply {
                    snap.notes.forEach { n ->
                        put(JSONObject().apply {
                            put("id", n.id); put("title", n.title); put("content", n.content)
                            put("subjectId", n.subjectId ?: JSONObject.NULL); put("folderName", n.folderName)
                            put("tagsCsv", n.tagsCsv); put("category", n.category)
                            put("attachmentsJson", n.attachmentsJson); put("isFavorite", n.isFavorite)
                            put("isPinned", n.isPinned); put("isArchived", n.isArchived)
                            put("isPrivate", n.isPrivate); put("pinHash", n.pinHash ?: JSONObject.NULL)
                            put("wordCount", n.wordCount); put("charCount", n.charCount)
                            put("createdAtMillis", n.createdAtMillis); put("updatedAtMillis", n.updatedAtMillis)
                        })
                    }
                })
                put("exams", JSONArray().apply {
                    snap.exams.forEach { e ->
                        put(JSONObject().apply {
                            put("id", e.id); put("name", e.name)
                            put("subjectId", e.subjectId ?: JSONObject.NULL); put("examDateMillis", e.examDateMillis)
                            put("startMinutes", e.startMinutes); put("durationMinutes", e.durationMinutes)
                            put("location", e.location); put("totalMarks", e.totalMarks)
                            put("obtainedMarks", e.obtainedMarks ?: JSONObject.NULL)
                            put("preparationStatus", e.preparationStatus); put("checklistJson", e.checklistJson)
                            put("revisionSchedule", e.revisionSchedule); put("notes", e.notes)
                            put("reminderMillis", e.reminderMillis ?: JSONObject.NULL)
                        })
                    }
                })
                put("decks", JSONArray().apply {
                    snap.decks.forEach { d ->
                        put(JSONObject().apply {
                            put("id", d.id); put("name", d.name)
                            put("subjectId", d.subjectId ?: JSONObject.NULL); put("description", d.description)
                            put("againIntervalMinutes", d.againIntervalMinutes)
                            put("hardIntervalDays", d.hardIntervalDays)
                            put("goodIntervalDays", d.goodIntervalDays)
                            put("easyIntervalDays", d.easyIntervalDays)
                            put("createdAtMillis", d.createdAtMillis)
                        })
                    }
                })
                put("flashcards", JSONArray().apply {
                    snap.flashcards.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id); put("deckId", c.deckId)
                            put("subjectId", c.subjectId ?: JSONObject.NULL); put("question", c.question)
                            put("answer", c.answer); put("topic", c.topic)
                            put("imageUri", c.imageUri ?: JSONObject.NULL); put("tagsCsv", c.tagsCsv)
                            put("difficulty", c.difficulty); put("repetitions", c.repetitions)
                            put("intervalDays", c.intervalDays); put("easeFactor", c.easeFactor)
                            put("nextReviewMillis", c.nextReviewMillis)
                            put("lastReviewedMillis", c.lastReviewedMillis ?: JSONObject.NULL)
                            put("status", c.status)
                        })
                    }
                })
                put("quizzes", JSONArray().apply {
                    snap.quizzes.forEach { q ->
                        put(JSONObject().apply {
                            put("id", q.id); put("title", q.title)
                            put("subjectId", q.subjectId ?: JSONObject.NULL); put("description", q.description)
                            put("timeLimitMinutes", q.timeLimitMinutes)
                            put("shuffleQuestions", q.shuffleQuestions)
                            put("shuffleOptions", q.shuffleOptions)
                            put("createdAtMillis", q.createdAtMillis)
                        })
                    }
                })
                put("quizQuestions", JSONArray().apply {
                    snap.quizQuestions.forEach { q ->
                        put(JSONObject().apply {
                            put("id", q.id); put("quizId", q.quizId); put("questionType", q.questionType)
                            put("prompt", q.prompt); put("optionsJson", q.optionsJson)
                            put("correctAnswer", q.correctAnswer); put("explanation", q.explanation)
                            put("points", q.points)
                        })
                    }
                })
                put("quizAttempts", JSONArray().apply {
                    snap.quizAttempts.forEach { a ->
                        put(JSONObject().apply {
                            put("id", a.id); put("quizId", a.quizId)
                            put("subjectId", a.subjectId ?: JSONObject.NULL); put("mode", a.mode)
                            put("score", a.score); put("maxScore", a.maxScore)
                            put("correctCount", a.correctCount); put("totalQuestions", a.totalQuestions)
                            put("durationSeconds", a.durationSeconds); put("completedAtMillis", a.completedAtMillis)
                        })
                    }
                })
                put("studySessions", JSONArray().apply {
                    snap.studySessions.forEach { s ->
                        put(JSONObject().apply {
                            put("id", s.id); put("subjectId", s.subjectId ?: JSONObject.NULL)
                            put("mode", s.mode); put("plannedMinutes", s.plannedMinutes)
                            put("actualCompletedSeconds", s.actualCompletedSeconds)
                            put("startedAtMillis", s.startedAtMillis); put("completedAtMillis", s.completedAtMillis)
                            put("notes", s.notes); put("wasCompleted", s.wasCompleted)
                        })
                    }
                })
                put("tasks", JSONArray().apply {
                    snap.tasks.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id); put("title", t.title); put("description", t.description)
                            put("subjectId", t.subjectId ?: JSONObject.NULL)
                            put("scheduledEpochDay", t.scheduledEpochDay)
                            put("dueTimeMinutes", t.dueTimeMinutes ?: JSONObject.NULL)
                            put("priority", t.priority); put("isCompleted", t.isCompleted)
                            put("completedAtMillis", t.completedAtMillis ?: JSONObject.NULL)
                            put("estimatedMinutes", t.estimatedMinutes); put("createdAtMillis", t.createdAtMillis)
                        })
                    }
                })
                put("attendance", JSONArray().apply {
                    snap.attendance.forEach { r ->
                        put(JSONObject().apply {
                            put("id", r.id); put("subjectId", r.subjectId); put("epochDay", r.epochDay)
                            put("status", r.status); put("notes", r.notes); put("recordedAtMillis", r.recordedAtMillis)
                        })
                    }
                })
                put("grades", JSONArray().apply {
                    snap.grades.forEach { g ->
                        put(JSONObject().apply {
                            put("id", g.id); put("subjectId", g.subjectId); put("title", g.title)
                            put("assessmentType", g.assessmentType); put("obtainedMarks", g.obtainedMarks)
                            put("totalMarks", g.totalMarks)
                            put("weightPercent", g.weightPercent ?: JSONObject.NULL)
                            put("dateEpochDay", g.dateEpochDay); put("semester", g.semester); put("notes", g.notes)
                        })
                    }
                })
                put("calendarEvents", JSONArray().apply {
                    snap.calendarEvents.forEach { ev ->
                        put(JSONObject().apply {
                            put("id", ev.id); put("title", ev.title); put("description", ev.description)
                            put("subjectId", ev.subjectId ?: JSONObject.NULL); put("eventType", ev.eventType)
                            put("startMillis", ev.startMillis); put("endMillis", ev.endMillis)
                            put("isAllDay", ev.isAllDay); put("recurrenceRule", ev.recurrenceRule)
                            put("isCompleted", ev.isCompleted)
                            put("reminderMinutesBefore", ev.reminderMinutesBefore ?: JSONObject.NULL)
                        })
                    }
                })
                put("habits", JSONArray().apply {
                    snap.habits.forEach { h ->
                        put(JSONObject().apply {
                            put("id", h.id); put("name", h.name); put("description", h.description)
                            put("subjectId", h.subjectId ?: JSONObject.NULL)
                            put("weeklyGoalDays", h.weeklyGoalDays)
                            put("reminderMinutesOfDay", h.reminderMinutesOfDay ?: JSONObject.NULL)
                            put("colorArgb", h.colorArgb); put("createdAtMillis", h.createdAtMillis)
                        })
                    }
                })
                put("habitCompletions", JSONArray().apply {
                    snap.habitCompletions.forEach { hc ->
                        put(JSONObject().apply {
                            put("id", hc.id); put("habitId", hc.habitId)
                            put("epochDay", hc.epochDay); put("completedAtMillis", hc.completedAtMillis)
                        })
                    }
                })
                put("studyGroups", JSONArray().apply {
                    snap.studyGroups.forEach { sg ->
                        put(JSONObject().apply {
                            put("id", sg.id); put("name", sg.name)
                            put("subjectId", sg.subjectId ?: JSONObject.NULL)
                            put("membersCsv", sg.membersCsv); put("objectives", sg.objectives)
                            put("sharedSessionPlan", sg.sharedSessionPlan); put("groupNotes", sg.groupNotes)
                            put("createdAtMillis", sg.createdAtMillis)
                        })
                    }
                })
            }
            val file = File(exportsDir, "studymate_backup_${System.currentTimeMillis()}.json")
            file.writeText(root.toString(2))
            file
        }
    }

    suspend fun parseAndValidateBackupJson(jsonString: String): Result<DatabaseSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(jsonString)
            require(root.optString("app") == "StudyMate") { "Invalid backup file: not a StudyMate backup." }
            require(root.optInt("schemaVersion", 0) >= 1) { "Unsupported StudyMate backup schema version." }

            val profileObj = root.optJSONObject("profile")
            val profile = profileObj?.let { p ->
                StudentProfile(
                    id = 1,
                    name = p.optString("name"),
                    avatarUri = p.optStringOrNull("avatarUri"),
                    schoolName = p.optString("schoolName"),
                    educationLevel = p.optString("educationLevel", "University"),
                    classOrSemester = p.optString("classOrSemester"),
                    academicYear = p.optString("academicYear"),
                    studyGoals = p.optString("studyGoals"),
                    dailyStudyGoalMinutes = p.optInt("dailyStudyGoalMinutes", 120),
                    preferredStudyHours = p.optString("preferredStudyHours", "18:00 - 21:00"),
                    weekStartDay = p.optInt("weekStartDay", 1),
                    gradingSystem = p.optString("gradingSystem", "Percentage"),
                    attendanceTargetPercent = p.optDouble("attendanceTargetPercent", 75.0),
                    onboardingCompleted = p.optBoolean("onboardingCompleted", true)
                )
            }

            val subjects = root.optJSONArray("subjects").mapObjects { s ->
                Subject(
                    id = s.getLong("id"), name = s.getString("name"), code = s.optString("code"),
                    teacherName = s.optString("teacherName"), colorArgb = s.optLong("colorArgb", 0xFF3651B5L),
                    iconKey = s.optString("iconKey", "book"), semester = s.optString("semester"),
                    creditHours = s.optDouble("creditHours", 3.0), description = s.optString("description"),
                    examDateMillis = s.optLongOrNull("examDateMillis"),
                    studyTargetMinutesPerWeek = s.optInt("studyTargetMinutesPerWeek", 180),
                    isFavorite = s.optBoolean("isFavorite"), isArchived = s.optBoolean("isArchived"),
                    createdAtMillis = s.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }
            val subjectIds = subjects.map { it.id }.toSet()

            val timetable = root.optJSONArray("timetable").mapObjects { t ->
                TimetableEntry(
                    id = t.getLong("id"), subjectId = t.getLong("subjectId"),
                    scheduleName = t.optString("scheduleName", "Current Semester"),
                    dayOfWeek = t.getInt("dayOfWeek"), startMinutes = t.getInt("startMinutes"),
                    endMinutes = t.getInt("endMinutes"), teacherName = t.optString("teacherName"),
                    classroom = t.optString("classroom"), colorArgb = t.optLong("colorArgb", 0xFF3651B5L),
                    repeatSchedule = t.optString("repeatSchedule", "Weekly"), notes = t.optString("notes"),
                    reminderMinutesBefore = t.optInt("reminderMinutesBefore", 15),
                    lastCompletedEpochDay = t.optLongOrNull("lastCompletedEpochDay")
                )
            }.filter { it.subjectId in subjectIds }

            val assignments = root.optJSONArray("assignments").mapObjects { a ->
                Assignment(
                    id = a.getLong("id"), title = a.getString("title"),
                    subjectId = a.optLongOrNull("subjectId")?.takeIf { it in subjectIds },
                    description = a.optString("description"),
                    assignedDateMillis = a.optLong("assignedDateMillis", System.currentTimeMillis()),
                    dueDateMillis = a.getLong("dueDateMillis"),
                    priority = a.optString("priority", "MEDIUM"),
                    status = a.optString("status", "NOT_STARTED"),
                    attachmentsJson = a.optString("attachmentsJson", "[]"),
                    notes = a.optString("notes"), reminderMillis = a.optLongOrNull("reminderMillis"),
                    createdAtMillis = a.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }

            val notes = root.optJSONArray("notes").mapObjects { n ->
                StudyNote(
                    id = n.getLong("id"), title = n.getString("title"), content = n.optString("content"),
                    subjectId = n.optLongOrNull("subjectId")?.takeIf { it in subjectIds },
                    folderName = n.optString("folderName", "General"), tagsCsv = n.optString("tagsCsv"),
                    category = n.optString("category", "Lecture Notes"),
                    attachmentsJson = n.optString("attachmentsJson", "[]"),
                    isFavorite = n.optBoolean("isFavorite"), isPinned = n.optBoolean("isPinned"),
                    isArchived = n.optBoolean("isArchived"), isPrivate = n.optBoolean("isPrivate"),
                    pinHash = n.optStringOrNull("pinHash"),
                    wordCount = n.optInt("wordCount"), charCount = n.optInt("charCount"),
                    createdAtMillis = n.optLong("createdAtMillis", System.currentTimeMillis()),
                    updatedAtMillis = n.optLong("updatedAtMillis", System.currentTimeMillis())
                )
            }

            val exams = root.optJSONArray("exams").mapObjects { e ->
                Exam(
                    id = e.getLong("id"), name = e.getString("name"),
                    subjectId = e.optLongOrNull("subjectId")?.takeIf { it in subjectIds },
                    examDateMillis = e.getLong("examDateMillis"),
                    startMinutes = e.optInt("startMinutes", 540), durationMinutes = e.optInt("durationMinutes", 120),
                    location = e.optString("location"), totalMarks = e.optDouble("totalMarks", 100.0),
                    obtainedMarks = e.optDoubleOrNull("obtainedMarks"),
                    preparationStatus = e.optString("preparationStatus", "NOT_STARTED"),
                    checklistJson = e.optString("checklistJson", "[]"),
                    revisionSchedule = e.optString("revisionSchedule"), notes = e.optString("notes"),
                    reminderMillis = e.optLongOrNull("reminderMillis")
                )
            }

            val decks = root.optJSONArray("decks").mapObjects { d ->
                FlashcardDeck(
                    id = d.getLong("id"), name = d.getString("name"),
                    subjectId = d.optLongOrNull("subjectId")?.takeIf { it in subjectIds },
                    description = d.optString("description"),
                    againIntervalMinutes = d.optInt("againIntervalMinutes", 10),
                    hardIntervalDays = d.optInt("hardIntervalDays", 1),
                    goodIntervalDays = d.optInt("goodIntervalDays", 3),
                    easyIntervalDays = d.optInt("easyIntervalDays", 7),
                    createdAtMillis = d.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }
            val deckIds = decks.map { it.id }.toSet()

            val flashcards = root.optJSONArray("flashcards").mapObjects { c ->
                Flashcard(
                    id = c.getLong("id"), deckId = c.getLong("deckId"),
                    subjectId = c.optLongOrNull("subjectId")?.takeIf { it in subjectIds },
                    question = c.getString("question"), answer = c.getString("answer"),
                    topic = c.optString("topic"), imageUri = c.optStringOrNull("imageUri"),
                    tagsCsv = c.optString("tagsCsv"), difficulty = c.optString("difficulty", "MEDIUM"),
                    repetitions = c.optInt("repetitions"), intervalDays = c.optInt("intervalDays"),
                    easeFactor = c.optDouble("easeFactor", 2.5),
                    nextReviewMillis = c.optLong("nextReviewMillis"),
                    lastReviewedMillis = c.optLongOrNull("lastReviewedMillis"),
                    status = c.optString("status", "NEW")
                )
            }.filter { it.deckId in deckIds }

            val quizzes = root.optJSONArray("quizzes").mapObjects { q ->
                Quiz(
                    id = q.getLong("id"), title = q.getString("title"),
                    subjectId = q.optLongOrNull("subjectId")?.takeIf { it in subjectIds },
                    description = q.optString("description"),
                    timeLimitMinutes = q.optInt("timeLimitMinutes"),
                    shuffleQuestions = q.optBoolean("shuffleQuestions"),
                    shuffleOptions = q.optBoolean("shuffleOptions"),
                    createdAtMillis = q.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }
            val quizIds = quizzes.map { it.id }.toSet()

            val quizQuestions = root.optJSONArray("quizQuestions").mapObjects { q ->
                QuizQuestion(
                    id = q.getLong("id"), quizId = q.getLong("quizId"),
                    questionType = q.optString("questionType", "MCQ"),
                    prompt = q.getString("prompt"), optionsJson = q.optString("optionsJson", "[]"),
                    correctAnswer = q.getString("correctAnswer"), explanation = q.optString("explanation"),
                    points = q.optDouble("points", 1.0)
                )
            }.filter { it.quizId in quizIds }

            val quizAttempts = root.optJSONArray("quizAttempts").mapObjects { a ->
                QuizAttempt(
                    id = a.getLong("id"), quizId = a.getLong("quizId"),
                    subjectId = a.optLongOrNull("subjectId")?.takeIf { it in subjectIds },
                    mode = a.optString("mode", "PRACTICE"), score = a.getDouble("score"),
                    maxScore = a.getDouble("maxScore"), correctCount = a.getInt("correctCount"),
                    totalQuestions = a.getInt("totalQuestions"), durationSeconds = a.getInt("durationSeconds"),
                    completedAtMillis = a.getLong("completedAtMillis")
                )
            }.filter { it.quizId in quizIds }

            val studySessions = root.optJSONArray("studySessions").mapObjects { s ->
                StudySession(
                    id = s.getLong("id"), subjectId = s.optLongOrNull("subjectId")?.takeIf { it in subjectIds },
                    mode = s.optString("mode", "POMODORO"), plannedMinutes = s.getInt("plannedMinutes"),
                    actualCompletedSeconds = s.getInt("actualCompletedSeconds"),
                    startedAtMillis = s.getLong("startedAtMillis"), completedAtMillis = s.getLong("completedAtMillis"),
                    notes = s.optString("notes"), wasCompleted = s.optBoolean("wasCompleted", true)
                )
            }

            val tasks = root.optJSONArray("tasks").mapObjects { t ->
                StudyTask(
                    id = t.getLong("id"), title = t.getString("title"), description = t.optString("description"),
                    subjectId = t.optLongOrNull("subjectId")?.takeIf { it in subjectIds },
                    scheduledEpochDay = t.getLong("scheduledEpochDay"),
                    dueTimeMinutes = t.optIntOrNull("dueTimeMinutes"),
                    priority = t.optString("priority", "MEDIUM"), isCompleted = t.optBoolean("isCompleted"),
                    completedAtMillis = t.optLongOrNull("completedAtMillis"),
                    estimatedMinutes = t.optInt("estimatedMinutes", 30),
                    createdAtMillis = t.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }

            val attendance = root.optJSONArray("attendance").mapObjects { r ->
                AttendanceRecord(
                    id = r.getLong("id"), subjectId = r.getLong("subjectId"),
                    epochDay = r.getLong("epochDay"), status = r.getString("status"),
                    notes = r.optString("notes"), recordedAtMillis = r.optLong("recordedAtMillis")
                )
            }.filter { it.subjectId in subjectIds }

            val grades = root.optJSONArray("grades").mapObjects { g ->
                GradeRecord(
                    id = g.getLong("id"), subjectId = g.getLong("subjectId"),
                    title = g.getString("title"), assessmentType = g.optString("assessmentType", "TEST"),
                    obtainedMarks = g.getDouble("obtainedMarks"), totalMarks = g.getDouble("totalMarks"),
                    weightPercent = g.optDoubleOrNull("weightPercent"),
                    dateEpochDay = g.getLong("dateEpochDay"), semester = g.optString("semester"),
                    notes = g.optString("notes")
                )
            }.filter { it.subjectId in subjectIds }

            val events = root.optJSONArray("calendarEvents").mapObjects { ev ->
                CalendarEvent(
                    id = ev.getLong("id"), title = ev.getString("title"), description = ev.optString("description"),
                    subjectId = ev.optLongOrNull("subjectId")?.takeIf { it in subjectIds },
                    eventType = ev.optString("eventType", "CUSTOM"),
                    startMillis = ev.getLong("startMillis"), endMillis = ev.getLong("endMillis"),
                    isAllDay = ev.optBoolean("isAllDay"), recurrenceRule = ev.optString("recurrenceRule", "NONE"),
                    isCompleted = ev.optBoolean("isCompleted"),
                    reminderMinutesBefore = ev.optIntOrNull("reminderMinutesBefore")
                )
            }

            val habits = root.optJSONArray("habits").mapObjects { h ->
                Habit(
                    id = h.getLong("id"), name = h.getString("name"), description = h.optString("description"),
                    subjectId = h.optLongOrNull("subjectId")?.takeIf { it in subjectIds },
                    weeklyGoalDays = h.optInt("weeklyGoalDays", 5),
                    reminderMinutesOfDay = h.optIntOrNull("reminderMinutesOfDay"),
                    colorArgb = h.optLong("colorArgb", 0xFF3651B5L),
                    createdAtMillis = h.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }
            val habitIds = habits.map { it.id }.toSet()

            val completions = root.optJSONArray("habitCompletions").mapObjects { hc ->
                HabitCompletion(
                    id = hc.getLong("id"), habitId = hc.getLong("habitId"),
                    epochDay = hc.getLong("epochDay"), completedAtMillis = hc.optLong("completedAtMillis")
                )
            }.filter { it.habitId in habitIds }

            val groups = root.optJSONArray("studyGroups").mapObjects { sg ->
                StudyGroup(
                    id = sg.getLong("id"), name = sg.getString("name"),
                    subjectId = sg.optLongOrNull("subjectId")?.takeIf { it in subjectIds },
                    membersCsv = sg.optString("membersCsv"), objectives = sg.optString("objectives"),
                    sharedSessionPlan = sg.optString("sharedSessionPlan"), groupNotes = sg.optString("groupNotes"),
                    createdAtMillis = sg.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }

            DatabaseSnapshot(
                profile = profile, subjects = subjects, timetable = timetable,
                assignments = assignments, notes = notes, exams = exams,
                decks = decks, flashcards = flashcards, quizzes = quizzes,
                quizQuestions = quizQuestions, quizAttempts = quizAttempts,
                studySessions = studySessions, tasks = tasks, attendance = attendance,
                grades = grades, calendarEvents = events, reminders = emptyList(),
                habits = habits, habitCompletions = completions, documents = emptyList(),
                studyGroups = groups
            )
        }
    }

    // =====================================================
    // CSV EXPORTS
    // =====================================================

    suspend fun exportCsv(category: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val snap = repository.getFullDatabaseSnapshot()
            val subjectMap = snap.subjects.associateBy { it.id }
            val sb = StringBuilder()
            when (category) {
                "assignments" -> {
                    sb.appendLine("Title,Subject,DueDate,Priority,Status,Notes")
                    snap.assignments.forEach { a ->
                        sb.appendLine(csvRow(a.title, subjectMap[a.subjectId]?.name ?: "", DateTimeUtils.formatDate(a.dueDateMillis), a.priority, a.status, a.notes))
                    }
                }
                "timetable" -> {
                    sb.appendLine("Schedule,Day,Start,End,Subject,Teacher,Classroom")
                    snap.timetable.forEach { t ->
                        sb.appendLine(csvRow(t.scheduleName, DateTimeUtils.dayOfWeekName(t.dayOfWeek), DateTimeUtils.formatMinutesOfDay(t.startMinutes), DateTimeUtils.formatMinutesOfDay(t.endMinutes), subjectMap[t.subjectId]?.name ?: "", t.teacherName, t.classroom))
                    }
                }
                "attendance" -> {
                    sb.appendLine("Date,Subject,Status,Notes")
                    snap.attendance.forEach { r ->
                        sb.appendLine(csvRow(DateTimeUtils.formatEpochDay(r.epochDay), subjectMap[r.subjectId]?.name ?: "", r.status, r.notes))
                    }
                }
                "grades" -> {
                    sb.appendLine("Date,Subject,Assessment,Type,Obtained,Total,WeightPercent,Semester")
                    snap.grades.forEach { g ->
                        sb.appendLine(csvRow(DateTimeUtils.formatEpochDay(g.dateEpochDay), subjectMap[g.subjectId]?.name ?: "", g.title, g.assessmentType, g.obtainedMarks.toString(), g.totalMarks.toString(), g.weightPercent?.toString() ?: "", g.semester))
                    }
                }
                "flashcards" -> {
                    val deckMap = snap.decks.associateBy { it.id }
                    sb.appendLine("Deck,Subject,Topic,Question,Answer,Difficulty,Status")
                    snap.flashcards.forEach { c ->
                        sb.appendLine(csvRow(deckMap[c.deckId]?.name ?: "", subjectMap[c.subjectId]?.name ?: "", c.topic, c.question, c.answer, c.difficulty, c.status))
                    }
                }
                "quizzes" -> {
                    val quizMap = snap.quizzes.associateBy { it.id }
                    sb.appendLine("Date,Quiz,Mode,Score,MaxScore,Correct,Total,DurationSeconds")
                    snap.quizAttempts.forEach { a ->
                        sb.appendLine(csvRow(DateTimeUtils.formatDateTime(a.completedAtMillis), quizMap[a.quizId]?.title ?: "", a.mode, a.score.toString(), a.maxScore.toString(), a.correctCount.toString(), a.totalQuestions.toString(), a.durationSeconds.toString()))
                    }
                }
                "notes" -> {
                    sb.appendLine("Title,Subject,Folder,Category,Tags,WordCount,LastEdited,Content")
                    snap.notes.filter { !it.isPrivate }.forEach { n ->
                        sb.appendLine(csvRow(n.title, subjectMap[n.subjectId]?.name ?: "", n.folderName, n.category, n.tagsCsv, n.wordCount.toString(), DateTimeUtils.formatDateTime(n.updatedAtMillis), n.content))
                    }
                }
                else -> error("Unknown CSV export category: $category")
            }
            val file = File(exportsDir, "studymate_${category}_${System.currentTimeMillis()}.csv")
            file.writeText(sb.toString())
            file
        }
    }

    // =====================================================
    // PDF REPORTS (Android native PdfDocument)
    // =====================================================

    suspend fun exportAcademicPdfReport(): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val snap = repository.getFullDatabaseSnapshot()
            val subjectMap = snap.subjects.associateBy { it.id }
            val pdf = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas: Canvas = page.canvas
            var y = 56f

            val titlePaint = Paint().apply { color = Color.parseColor("#2B3A67"); textSize = 20f; isFakeBoldText = true; isAntiAlias = true }
            val sectionPaint = Paint().apply { color = Color.parseColor("#3651B5"); textSize = 14f; isFakeBoldText = true; isAntiAlias = true }
            val bodyPaint = Paint().apply { color = Color.parseColor("#151B2E"); textSize = 11f; isAntiAlias = true }
            val mutedPaint = Paint().apply { color = Color.parseColor("#525C76"); textSize = 10f; isAntiAlias = true }

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - 48f) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = 56f
                }
            }

            fun drawLine(text: String, paint: Paint, spacing: Float = 18f) {
                ensureSpace(spacing)
                canvas.drawText(text.take(92), 40f, y, paint)
                y += spacing
            }

            drawLine("StudyMate — Academic Progress Report", titlePaint, 24f)
            val studentName = snap.profile?.name?.ifBlank { "Student" } ?: "Student"
            val school = snap.profile?.schoolName?.ifBlank { "Independent Learner" } ?: "Independent Learner"
            drawLine("$studentName • $school • Generated ${DateTimeUtils.formatDate(System.currentTimeMillis())}", mutedPaint, 24f)

            val completedSessions = snap.studySessions.filter { it.wasCompleted }
            val totalStudySec = completedSessions.sumOf { it.actualCompletedSeconds }
            val attStats = AcademicCalculators.calculateAttendance(snap.attendance, snap.profile?.attendanceTargetPercent ?: 75.0)
            val gradeSummary = AcademicCalculators.calculateGradeSummary(snap.grades, snap.profile?.gradingSystem ?: "Percentage")

            drawLine("1. Overview Summary", sectionPaint, 22f)
            drawLine("Active Subjects: ${snap.subjects.count { !it.isArchived }} | Total Study Time: ${DateTimeUtils.formatDurationSeconds(totalStudySec)}", bodyPaint)
            drawLine("Completed Assignments: ${snap.assignments.count { it.status == "COMPLETED" || it.status == "SUBMITTED" }} / ${snap.assignments.size}", bodyPaint)
            drawLine("Attendance: ${attStats.percentage?.let { String.format("%.1f%%", it) } ?: "No records"} (${attStats.presentClasses}/${attStats.totalClasses} present)", bodyPaint)
            drawLine("Overall Grade: ${gradeSummary.percentage?.let { String.format("%.1f%% (%s)", it, gradeSummary.letterGrade) } ?: "No grades recorded"}", bodyPaint)
            drawLine("Quiz Attempts: ${snap.quizAttempts.size} | Flashcards: ${snap.flashcards.size} | Notes: ${snap.notes.size}", bodyPaint, 26f)

            drawLine("2. Subject Breakdown", sectionPaint, 22f)
            if (snap.subjects.isEmpty()) {
                drawLine("No subjects recorded.", mutedPaint)
            } else {
                snap.subjects.forEach { subj ->
                    val sGrades = AcademicCalculators.calculateGradeSummary(snap.grades.filter { it.subjectId == subj.id })
                    val sAtt = AcademicCalculators.calculateAttendance(snap.attendance.filter { it.subjectId == subj.id }, 75.0)
                    val gradeStr = sGrades.percentage?.let { String.format("%.1f%%", it) } ?: "—"
                    val attStr = sAtt.percentage?.let { String.format("%.1f%%", it) } ?: "—"
                    drawLine("${subj.name} (${subj.code.ifBlank { "No code" }}) — Grade: $gradeStr | Attendance: $attStr", bodyPaint)
                }
            }
            y += 12f

            drawLine("3. Upcoming Exams", sectionPaint, 22f)
            val upcomingExams = snap.exams.filter { it.preparationStatus != "COMPLETED" }
            if (upcomingExams.isEmpty()) {
                drawLine("No upcoming exams scheduled.", mutedPaint)
            } else {
                upcomingExams.forEach { ex ->
                    val subjName = subjectMap[ex.subjectId]?.name ?: "General"
                    drawLine("${ex.name} ($subjName) — ${DateTimeUtils.formatDate(ex.examDateMillis)} • ${ex.location.ifBlank { "TBD" }}", bodyPaint)
                }
            }

            pdf.finishPage(page)
            val file = File(exportsDir, "studymate_report_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { pdf.writeTo(it) }
            pdf.close()
            file
        }
    }

    suspend fun exportNoteToPdf(note: StudyNote, subjectName: String?): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val pdf = PdfDocument()
            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
            var canvas = page.canvas
            var y = 56f
            val titlePaint = Paint().apply { color = Color.parseColor("#2B3A67"); textSize = 18f; isFakeBoldText = true; isAntiAlias = true }
            val metaPaint = Paint().apply { color = Color.parseColor("#525C76"); textSize = 10f; isAntiAlias = true }
            val bodyPaint = Paint().apply { color = Color.parseColor("#151B2E"); textSize = 12f; isAntiAlias = true }

            canvas.drawText(note.title.take(70), 40f, y, titlePaint); y += 22f
            canvas.drawText("${subjectName ?: "General"} • ${note.folderName} • ${DateTimeUtils.formatDate(note.updatedAtMillis)}", 40f, y, metaPaint); y += 28f

            val lines = note.content.split("\n").flatMap { raw ->
                if (raw.length <= 80) listOf(raw) else raw.chunked(80)
            }
            for (line in lines) {
                if (y > 790f) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                    canvas = page.canvas
                    y = 56f
                }
                canvas.drawText(line, 40f, y, bodyPaint)
                y += 17f
            }
            pdf.finishPage(page)
            val safeTitle = note.title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "note" }
            val file = File(exportsDir, "studymate_${safeTitle}_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { pdf.writeTo(it) }
            pdf.close()
            file
        }
    }

    fun shareFile(file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun openFileExternal(file: File, mimeType: String): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun csvRow(vararg cols: String): String = cols.joinToString(",") { col ->
        val escaped = col.replace("\"", "\"\"").replace("\n", " ")
        "\"$escaped\""
    }

    private fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val list = mutableListOf<T>()
        for (i in 0 until length()) {
            list.add(transform(getJSONObject(i)))
        }
        return list
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (isNull(key) || !has(key)) null else optLong(key)

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (isNull(key) || !has(key)) null else optInt(key)

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (isNull(key) || !has(key)) null else optDouble(key)
}
