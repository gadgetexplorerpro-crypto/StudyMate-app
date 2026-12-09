package com.example.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.navigation.Routes
import com.example.ui.screens.*
import com.example.ui.viewmodel.StudyMateViewModel
import com.example.ui.viewmodel.StudyTimerViewModel
import com.example.ui.viewmodel.UiNotice
import kotlinx.coroutines.delay

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val MainTabs = listOf(
    BottomTab(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BottomTab(Routes.PLANNER, "Planner", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_planner"),
    BottomTab(Routes.STUDY, "Study", Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_study"),
    BottomTab(Routes.PROGRESS, "Progress", Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_progress"),
    BottomTab(Routes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyMateApp(
    viewModel: StudyMateViewModel,
    timerViewModel: StudyTimerViewModel
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var profileChecked by remember { mutableStateOf(false) }
    var showOnboarding by remember { mutableStateOf(false) }
    var preAuthPage by remember { mutableStateOf("LOGIN") } // LOGIN, PRIVACY, TERMS, DELETE_ACCOUNT, DELETE_DATA
    var showQuickAddSheet by remember { mutableStateOf(false) }
    var proPromptFeature by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        // Wait briefly for initial Room profile emission so returning users skip onboarding immediately
        delay(120L)
        val loaded = viewModel.repo.getProfileOnce()
        showOnboarding = loaded == null || !loaded.onboardingCompleted
        profileChecked = true
    }

    LaunchedEffect(Unit) {
        viewModel.notices.collect { notice ->
            when (notice) {
                is UiNotice.Info -> snackbarHostState.showSnackbar(notice.message, duration = SnackbarDuration.Short)
                is UiNotice.Error -> snackbarHostState.showSnackbar(notice.message, duration = SnackbarDuration.Long)
                is UiNotice.ProRequired -> proPromptFeature = notice.featureName
            }
        }
    }

    if (!profileChecked) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (!prefs.isAuthenticated) {
        when (preAuthPage) {
            "PRIVACY" -> PrivacyPolicyScreen(onBack = { preAuthPage = "LOGIN" })
            "TERMS" -> TermsAndConditionsScreen(onBack = { preAuthPage = "LOGIN" })
            "DELETE_ACCOUNT" -> DeleteAccountPolicyScreen(viewModel = viewModel, onBack = { preAuthPage = "LOGIN" })
            "DELETE_DATA" -> DeleteDataPolicyScreen(viewModel = viewModel, onBack = { preAuthPage = "LOGIN" })
            else -> LoginScreen(
                viewModel = viewModel,
                initialStudentName = profile?.name.orEmpty(),
                initialSchoolName = profile?.schoolName.orEmpty(),
                onLoginSuccess = {
                    val loaded = profile
                    showOnboarding = loaded == null || !loaded.onboardingCompleted
                },
                onOpenPrivacyPolicy = { preAuthPage = "PRIVACY" },
                onOpenTermsAndConditions = { preAuthPage = "TERMS" },
                onOpenDeleteAccountPolicy = { preAuthPage = "DELETE_ACCOUNT" },
                onOpenDeleteDataPolicy = { preAuthPage = "DELETE_DATA" }
            )
        }
        return
    }

    if (showOnboarding) {
        OnboardingScreen(
            viewModel = viewModel,
            existingProfile = profile,
            onFinished = { showOnboarding = false }
        )
        return
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.HOME
    val isMainTab = currentRoute in MainTabs.map { it.route }

    val navigateTo: (String) -> Unit = { route ->
        if (route in MainTabs.map { it.route }) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail && isMainTab) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.statusBarsPadding()
                ) {
                    Spacer(Modifier.height(12.dp))
                    FloatingActionButton(
                        onClick = { showQuickAddSheet = true },
                        modifier = Modifier.testTag("contextual_quick_add_fab")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Quick Add")
                    }
                    Spacer(Modifier.height(16.dp))
                    MainTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTo(tab.route) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag(tab.tag)
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (isMainTab && !useNavRail) {
                        FloatingActionButton(
                            onClick = { showQuickAddSheet = true },
                            modifier = Modifier.testTag("contextual_quick_add_fab")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Quick Add")
                        }
                    }
                },
                bottomBar = {
                    if (isMainTab && !useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            MainTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(tab.route) },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = if (isMainTab && !useNavRail) innerPadding.calculateBottomPadding() else 0.dp)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(viewModel = viewModel, onNavigate = navigateTo)
                        }
                        composable(Routes.PLANNER) {
                            PlannerHubScreen(viewModel = viewModel, onNavigate = navigateTo)
                        }
                        composable(Routes.STUDY) {
                            StudyHubScreen(viewModel = viewModel, onNavigate = navigateTo)
                        }
                        composable(Routes.PROGRESS) {
                            ProgressScreen(viewModel = viewModel, onNavigate = navigateTo)
                        }
                        composable(Routes.PROFILE) {
                            ProfileScreen(viewModel = viewModel, onNavigate = navigateTo)
                        }

                        // Subjects
                        composable(Routes.SUBJECTS) {
                            SubjectsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenSubject = { id -> navigateTo(Routes.subjectDetail(id)) }
                            )
                        }
                        composable(
                            route = Routes.SUBJECT_DETAIL,
                            arguments = listOf(navArgument("subjectId") { type = NavType.LongType })
                        ) { backStack ->
                            val id = backStack.arguments?.getLong("subjectId") ?: 0L
                            SubjectDetailScreen(
                                subjectId = id,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onNavigate = navigateTo
                            )
                        }

                        // Timetable
                        composable(Routes.TIMETABLE) {
                            TimetableScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenSubjects = { navigateTo(Routes.SUBJECTS) }
                            )
                        }

                        // Homework
                        composable(Routes.HOMEWORK) {
                            HomeworkScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // Notes
                        composable(Routes.NOTES) {
                            NotesListScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenEditor = { id -> navigateTo(Routes.noteEditor(id)) }
                            )
                        }
                        composable(
                            route = Routes.NOTE_EDITOR,
                            arguments = listOf(navArgument("noteId") { type = NavType.LongType })
                        ) { backStack ->
                            val id = backStack.arguments?.getLong("noteId") ?: 0L
                            NoteEditorScreen(
                                noteId = id,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // Exams
                        composable(Routes.EXAMS) {
                            ExamsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // Flashcards
                        composable(Routes.FLASHCARDS) {
                            FlashcardsDecksScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenDeck = { id -> navigateTo(Routes.flashcardDeck(id)) },
                                onStartReview = { id -> navigateTo(Routes.flashcardReview(id)) }
                            )
                        }
                        composable(
                            route = Routes.FLASHCARD_DECK,
                            arguments = listOf(navArgument("deckId") { type = NavType.LongType })
                        ) { backStack ->
                            val id = backStack.arguments?.getLong("deckId") ?: 0L
                            FlashcardDeckDetailScreen(
                                deckId = id,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onStartReview = { navigateTo(Routes.flashcardReview(id)) }
                            )
                        }
                        composable(
                            route = Routes.FLASHCARD_REVIEW,
                            arguments = listOf(navArgument("deckId") { type = NavType.LongType })
                        ) { backStack ->
                            val id = backStack.arguments?.getLong("deckId") ?: 0L
                            FlashcardReviewScreen(
                                deckId = id,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // Quizzes
                        composable(Routes.QUIZZES) {
                            QuizzesScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenQuizDetail = { id -> navigateTo(Routes.quizDetail(id)) },
                                onStartQuiz = { id, mode -> navigateTo(Routes.quizPlay(id, mode)) }
                            )
                        }
                        composable(
                            route = Routes.QUIZ_DETAIL,
                            arguments = listOf(navArgument("quizId") { type = NavType.LongType })
                        ) { backStack ->
                            val id = backStack.arguments?.getLong("quizId") ?: 0L
                            QuizDetailScreen(
                                quizId = id,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onStartQuiz = { mode -> navigateTo(Routes.quizPlay(id, mode)) }
                            )
                        }
                        composable(
                            route = Routes.QUIZ_PLAY,
                            arguments = listOf(
                                navArgument("quizId") { type = NavType.LongType },
                                navArgument("mode") { type = NavType.StringType }
                            )
                        ) { backStack ->
                            val id = backStack.arguments?.getLong("quizId") ?: 0L
                            val mode = backStack.arguments?.getString("mode") ?: "PRACTICE"
                            QuizPlayScreen(
                                quizId = id,
                                mode = mode,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // Study Timer
                        composable(Routes.TIMER) {
                            StudyTimerScreen(
                                viewModel = viewModel,
                                timerViewModel = timerViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        // Tasks, Attendance, Grades, Calendar, Documents, Habits, Groups
                        composable(Routes.TASKS) {
                            StudyTasksScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.ATTENDANCE) {
                            AttendanceScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenSubjects = { navigateTo(Routes.SUBJECTS) }
                            )
                        }
                        composable(Routes.GRADES) {
                            GradesScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenSubjects = { navigateTo(Routes.SUBJECTS) }
                            )
                        }
                        composable(Routes.CALENDAR) {
                            AcademicCalendarScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.DOCUMENTS) {
                            DocumentsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenPdfViewer = { id -> navigateTo(Routes.pdfViewer(id)) }
                            )
                        }
                        composable(
                            route = Routes.PDF_VIEWER,
                            arguments = listOf(navArgument("documentId") { type = NavType.LongType })
                        ) { backStack ->
                            val id = backStack.arguments?.getLong("documentId") ?: 0L
                            PdfViewerScreen(documentId = id, viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.HABITS) {
                            HabitsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.STUDY_GROUPS) {
                            StudyGroupsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.BACKUP_EXPORT) {
                            BackupExportScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.PRO) {
                            StudyMateProScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onNavigate = navigateTo
                            )
                        }
                        composable(Routes.PRIVACY_POLICY) {
                            PrivacyPolicyScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Routes.TERMS_AND_CONDITIONS) {
                            TermsAndConditionsScreen(onBack = { navController.popBackStack() })
                        }
                        composable(Routes.DELETE_ACCOUNT_POLICY) {
                            DeleteAccountPolicyScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.DELETE_DATA_POLICY) {
                            DeleteDataPolicyScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                    }
                }
            }
        }
    }

    // Contextual Quick-Add Bottom Sheet
    if (showQuickAddSheet) {
        ModalBottomSheet(onDismissRequest = { showQuickAddSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Quick Create", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                val actions = listOf(
                    Triple("Add Subject", Icons.Outlined.MenuBook, Routes.SUBJECTS),
                    Triple("Create Study Note", Icons.Outlined.EditNote, Routes.noteEditor(0L)),
                    Triple("Add Homework / Assignment", Icons.Outlined.Assignment, Routes.HOMEWORK),
                    Triple("Add Timetable Class", Icons.Outlined.ViewWeek, Routes.TIMETABLE),
                    Triple("Schedule Exam", Icons.Outlined.EventNote, Routes.EXAMS),
                    Triple("Add Daily Study Task", Icons.Outlined.TaskAlt, Routes.TASKS),
                    Triple("Start Study Timer Session", Icons.Outlined.Timer, Routes.TIMER),
                    Triple("Add Calendar Event / Reminder", Icons.Outlined.CalendarMonth, Routes.CALENDAR)
                )
                actions.forEach { (label, icon, route) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showQuickAddSheet = false
                                navigateTo(route)
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(14.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Honest StudyMate Pro Prompt when hitting Free-plan cap
    proPromptFeature?.let { feature ->
        AlertDialog(
            onDismissRequest = { proPromptFeature = null },
            title = { Text("StudyMate Pro Feature") },
            text = { Text("$feature is part of StudyMate Pro. Upgrade via Google Play to unlock unlimited access.") },
            confirmButton = {
                Button(onClick = {
                    proPromptFeature = null
                    navigateTo(Routes.PRO)
                }) { Text("View StudyMate Pro") }
            },
            dismissButton = {
                TextButton(onClick = { proPromptFeature = null }) { Text("Not Now") }
            }
        )
    }
}
