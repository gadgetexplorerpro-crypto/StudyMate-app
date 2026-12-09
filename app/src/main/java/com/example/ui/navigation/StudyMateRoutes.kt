package com.example.ui.navigation

object Routes {
    // 5 Main Bottom Navigation Tabs
    const val HOME = "home"
    const val PLANNER = "planner"
    const val STUDY = "study"
    const val PROGRESS = "progress"
    const val PROFILE = "profile"

    // Onboarding & Login
    const val LOGIN = "login"
    const val ONBOARDING = "onboarding"
    const val PRIVACY_POLICY = "privacy_policy"
    const val TERMS_AND_CONDITIONS = "terms_and_conditions"
    const val DELETE_ACCOUNT_POLICY = "delete_account_policy"
    const val DELETE_DATA_POLICY = "delete_data_policy"

    // Dedicated Full Feature Screens
    const val SUBJECTS = "subjects"
    const val SUBJECT_DETAIL = "subject_detail/{subjectId}"
    const val TIMETABLE = "timetable"
    const val HOMEWORK = "homework"
    const val NOTES = "notes"
    const val NOTE_EDITOR = "note_editor/{noteId}"
    const val EXAMS = "exams"
    const val FLASHCARDS = "flashcards"
    const val FLASHCARD_DECK = "flashcard_deck/{deckId}"
    const val FLASHCARD_REVIEW = "flashcard_review/{deckId}"
    const val QUIZZES = "quizzes"
    const val QUIZ_DETAIL = "quiz_detail/{quizId}"
    const val QUIZ_PLAY = "quiz_play/{quizId}/{mode}"
    const val TIMER = "timer"
    const val TASKS = "tasks"
    const val ATTENDANCE = "attendance"
    const val GRADES = "grades"
    const val CALENDAR = "calendar"
    const val DOCUMENTS = "documents"
    const val PDF_VIEWER = "pdf_viewer/{documentId}"
    const val HABITS = "habits"
    const val STUDY_GROUPS = "study_groups"
    const val BACKUP_EXPORT = "backup_export"
    const val PRO = "pro"
    const val SETTINGS = "settings"

    fun subjectDetail(id: Long) = "subject_detail/$id"
    fun noteEditor(id: Long) = "note_editor/$id"
    fun flashcardDeck(id: Long) = "flashcard_deck/$id"
    fun flashcardReview(id: Long) = "flashcard_review/$id"
    fun quizDetail(id: Long) = "quiz_detail/$id"
    fun quizPlay(id: Long, mode: String) = "quiz_play/$id/$mode"
    fun pdfViewer(id: Long) = "pdf_viewer/$id"
}
