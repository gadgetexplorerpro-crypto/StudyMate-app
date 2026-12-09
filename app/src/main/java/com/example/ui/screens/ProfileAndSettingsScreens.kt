package com.example.ui.screens

import android.app.Activity
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.local.entity.StudentProfile
import com.example.ui.components.*
import com.example.ui.navigation.Routes
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.FontSizePreference
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.StudyMateViewModel

@Composable
fun ProfileScreen(
    viewModel: StudyMateViewModel,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val billing by viewModel.billingState.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()

    var showEditProfile by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.statusBarsPadding()) {
                Text("Student Profile", style = MaterialTheme.typography.headlineLarge)
            }
        }

        // Student Identity Card
        item {
            StudyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!profile?.avatarUri.isNullOrBlank()) {
                            AsyncImage(
                                model = profile?.avatarUri,
                                contentDescription = "Student profile photo",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Outlined.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile?.name?.ifBlank { "Student" } ?: "Student", style = MaterialTheme.typography.titleLarge)
                        Text(
                            listOfNotNull(
                                profile?.educationLevel?.takeIf { it.isNotBlank() },
                                profile?.schoolName?.takeIf { it.isNotBlank() }
                            ).joinToString(" • ").ifBlank { "Tap Edit to complete profile" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val termLine = listOfNotNull(
                            profile?.classOrSemester?.takeIf { it.isNotBlank() },
                            profile?.academicYear?.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (termLine.isNotBlank()) {
                            Text(termLine, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    IconButton(onClick = { showEditProfile = true }, modifier = Modifier.testTag("edit_profile_button")) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit profile")
                    }
                }
                if (!profile?.studyGoals.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Goal: ${profile!!.studyGoals}", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        if (prefs.authProvider == "GOOGLE") "Google Auth: ${prefs.authEmail.ifBlank { "Connected" }}"
                        else "Offline Student Account"
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill("${subjects.count { !it.isArchived }} Subjects")
                    StatusPill("${notes.count { !it.isArchived }} Notes")
                    StatusPill("${sessions.count { it.wasCompleted }} Sessions")
                }
            }
        }

        // StudyMate Pro Banner
        item {
            StudyCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                onClick = { onNavigate(Routes.PRO) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (billing.isProActive) "StudyMate Pro Active" else "Upgrade to StudyMate Pro",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            if (billing.isProActive) "All unlimited tools, themes, and PDF reports unlocked."
                            else "Unlimited subjects, notes, decks, PDF reports & premium themes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                }
            }
        }

        // Academic Tools & Management Menu
        item {
            StudyCard {
                ProfileRowItem("Attendance Tracker", "Track class attendance & target alerts", Icons.Outlined.FactCheck) { onNavigate(Routes.ATTENDANCE) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ProfileRowItem("Grades & Results", "Assessments, custom weighting & GPA", Icons.Outlined.School) { onNavigate(Routes.GRADES) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ProfileRowItem("Study Habit Tracker", "Daily check-ins & study streaks", Icons.Outlined.LocalFireDepartment) { onNavigate(Routes.HABITS) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ProfileRowItem("Local Study Groups", "Offline group rosters & session notes", Icons.Outlined.Groups) { onNavigate(Routes.STUDY_GROUPS) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ProfileRowItem("Backup, Restore & Export", "JSON backup, CSV & PDF reports", Icons.Outlined.Backup) { onNavigate(Routes.BACKUP_EXPORT) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ProfileRowItem("Settings & Personalization", "Themes, timer, grading, storage & privacy", Icons.Outlined.Settings) { onNavigate(Routes.SETTINGS) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ProfileRowItem("Privacy Policy", "100% offline local storage & data protection policy", Icons.Outlined.PrivacyTip) { onNavigate(Routes.PRIVACY_POLICY) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ProfileRowItem("Terms & Conditions", "Usage license, local backups & subscription terms", Icons.Outlined.Gavel) { onNavigate(Routes.TERMS_AND_CONDITIONS) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ProfileRowItem("Sign Out / Switch Account", "Return to StudyMate Login Page", Icons.Outlined.Logout) {
                    signOutWithCredentialManager(context, scope) {
                        viewModel.signOutAccount()
                    }
                }
            }
        }
    }

    if (showEditProfile) {
        EditProfileDialog(
            initial = profile ?: StudentProfile(),
            onDismiss = { showEditProfile = false },
            onSave = { updated ->
                viewModel.saveProfile(updated)
                showEditProfile = false
            }
        )
    }
}

@Composable
private fun ProfileRowItem(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EditProfileDialog(
    initial: StudentProfile,
    onDismiss: () -> Unit,
    onSave: (StudentProfile) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var avatarUri by remember { mutableStateOf(initial.avatarUri) }
    var school by remember { mutableStateOf(initial.schoolName) }
    var level by remember { mutableStateOf(initial.educationLevel) }
    var semester by remember { mutableStateOf(initial.classOrSemester) }
    var year by remember { mutableStateOf(initial.academicYear) }
    var goals by remember { mutableStateOf(initial.studyGoals) }
    var hours by remember { mutableStateOf(initial.preferredStudyHours) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) avatarUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Student Profile") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (avatarUri == null) "Select Profile Photo" else "Change Profile Photo")
                    }
                }
                item { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = school, onValueChange = { school = it }, label = { Text("School / University") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(EducationLevels) { lvl ->
                            FilterChip(selected = level == lvl, onClick = { level = lvl }, label = { Text(lvl) })
                        }
                    }
                }
                item { OutlinedTextField(value = semester, onValueChange = { semester = it }, label = { Text("Class / Semester") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Academic Year") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = hours, onValueChange = { hours = it }, label = { Text("Preferred Study Hours") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(value = goals, onValueChange = { goals = it }, label = { Text("Study Goals") }, minLines = 2, modifier = Modifier.fillMaxWidth()) }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    initial.copy(
                        name = name.trim(),
                        avatarUri = avatarUri,
                        schoolName = school.trim(),
                        educationLevel = level,
                        classOrSemester = semester.trim(),
                        academicYear = year.trim(),
                        studyGoals = goals.trim(),
                        preferredStudyHours = hours.trim(),
                        onboardingCompleted = true
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// =====================================================
// STUDYMATE PRO (Google Play Billing)
// =====================================================

@Composable
fun StudyMateProScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val billing by viewModel.billingState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.billingManager.queryCatalogAndEntitlements()
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "StudyMate Pro",
                subtitle = if (billing.isProActive) "Active Subscription" else "Upgrade via Google Play",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StudyCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("StudyMate Pro", style = MaterialTheme.typography.headlineMedium)
                            Text("Plan Better. Study Smarter. Achieve More.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (billing.isProActive) {
                        StatusPill(
                            text = "Active Plan: ${billing.activePlanId ?: "StudyMate Pro"}",
                            containerColor = SuccessGreen,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(
                            "Free plan includes core timetable, up to 6 active subjects, 20 notes, 5 flashcard decks, assignments, exams, timer, attendance & analytics. StudyMate Pro unlocks unlimited capacity, PDF academic reports, and premium accent themes.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            if (!billing.statusMessage.isNullOrBlank()) {
                item {
                    StudyCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(billing.statusMessage!!, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (!billing.errorMessage.isNullOrBlank()) {
                item {
                    StudyCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text(billing.errorMessage!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }

            item {
                StudyCard {
                    Text("Included in StudyMate Pro", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    listOf(
                        "Unlimited active subjects, notes, and flashcard decks",
                        "PDF Academic Progress Reports & advanced exports",
                        "Premium Accent Themes (Forest Sage, Warm Terracotta, Midnight Plum)",
                        "Unlimited custom reminders and full offline backup tools",
                        "100% offline-first — zero ads, zero tracking"
                    ).forEach { perk ->
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(perk, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            items(billing.products, key = { it.productId }) { product ->
                StudyCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(product.title, style = MaterialTheme.typography.titleMedium)
                                StatusPill(product.billingPeriodLabel)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(product.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            product.formattedPrice,
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (activity != null) viewModel.billingManager.launchPurchase(activity, product)
                        },
                        enabled = !billing.isProActive,
                        modifier = Modifier.fillMaxWidth().testTag("buy_${product.productId}")
                    ) {
                        Text(if (billing.activePlanId == product.productId) "Current Plan" else "Continue with Google Play")
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.billingManager.restorePurchases(userInitiated = true) },
                        modifier = Modifier.weight(1f).testTag("restore_purchases_button")
                    ) { Text("Restore Purchases") }
                    OutlinedButton(
                        onClick = { viewModel.billingManager.openPlaySubscriptionManagement(context) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Manage in Play") }
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

// =====================================================
// BACKUP, RESTORE & EXPORT
// =====================================================

@Composable
fun BackupExportScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val pendingSnapshot by viewModel.pendingRestoreSnapshot.collectAsStateWithLifecycle()

    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) viewModel.validateBackupJsonForRestore(text)
            }
        }
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Backup & Export",
                subtitle = "Local JSON backup, CSV & PDF reports",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudyCard {
                    Text("Full Offline Backup (JSON)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Export your entire local StudyMate database to a JSON file, or restore a validated backup. Restoring always asks for confirmation before replacing existing data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { viewModel.exportJsonBackup() },
                            modifier = Modifier.weight(1f).testTag("export_json_button")
                        ) { Text("Export Backup") }
                        OutlinedButton(
                            onClick = { restorePicker.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f).testTag("restore_json_button")
                        ) { Text("Restore Backup") }
                    }
                }
            }

            item {
                StudyCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Academic PDF Report", style = MaterialTheme.typography.titleMedium)
                        if (!viewModel.isProActive) StatusPill("Pro")
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Generate a formatted PDF summary containing your grades, attendance, study hours, subjects, and upcoming exams.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = { viewModel.exportAcademicPdf() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Academic PDF Report")
                    }
                }
            }

            item {
                StudyCard {
                    Text("CSV Data Exports", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    val csvExports = listOf(
                        "notes" to "Export Notes (CSV)",
                        "assignments" to "Export Assignments (CSV)",
                        "timetable" to "Export Timetable (CSV)",
                        "attendance" to "Export Attendance (CSV)",
                        "grades" to "Export Grades (CSV)",
                        "flashcards" to "Export Flashcards (CSV)",
                        "quizzes" to "Export Quiz History (CSV)"
                    )
                    csvExports.forEachIndexed { idx, (key, label) ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.exportCsv(key) }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                            Icon(Icons.Outlined.Share, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }

    pendingSnapshot?.let { snap ->
        ConfirmDialog(
            title = "Confirm Backup Restore",
            message = "Validated StudyMate backup found:\n• ${snap.subjects.size} subject(s)\n• ${snap.notes.size} note(s)\n• ${snap.assignments.size} assignment(s)\n• ${snap.flashcards.size} flashcard(s)\n• ${snap.grades.size} grade(s)\n\nRestoring will replace your current local database. Continue?",
            confirmLabel = "Restore Now",
            isDestructive = true,
            onConfirm = { viewModel.confirmRestoreBackup() },
            onDismiss = { viewModel.dismissPendingRestore() }
        )
    }
}

// =====================================================
// SETTINGS & PERSONALIZATION (Section 23)
// =====================================================

@Composable
fun SettingsScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val billing by viewModel.billingState.collectAsStateWithLifecycle()

    var storageUsage by remember { mutableStateOf(viewModel.backupManager.calculateStorageUsageBytes()) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showClearAcademicOnlyDialog by remember { mutableStateOf(false) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var legalDialogTitle by remember { mutableStateOf<String?>(null) }
    var legalDialogBody by remember { mutableStateOf("") }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setNotificationsEnabled(granted)
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(title = "Settings & Privacy", onBack = onBack)
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Appearance
            item {
                StudyCard {
                    Text("Appearance & Theme", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Display Mode", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Accent Color Palette", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AccentTheme.entries) { accent ->
                            FilterChip(
                                selected = prefs.accentTheme == accent,
                                onClick = { viewModel.setAccentTheme(accent) },
                                label = { Text(if (accent.isPro && !billing.isProActive) "${accent.label} (Pro)" else accent.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Font Size", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FontSizePreference.entries.forEach { sz ->
                            FilterChip(
                                selected = prefs.fontSize == sz,
                                onClick = { viewModel.setFontSize(sz) },
                                label = { Text(sz.label) }
                            )
                        }
                    }
                }
            }

            // Academic Preferences
            item {
                StudyCard {
                    Text("Academic Defaults", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Text("Grading System", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(GradingSystems) { sys ->
                            FilterChip(
                                selected = prefs.gradingSystem == sys,
                                onClick = {
                                    viewModel.updateAcademicSettings(
                                        prefs.defaultDailyGoalMinutes,
                                        prefs.attendanceTargetPercent,
                                        sys,
                                        prefs.weekStartDay
                                    )
                                },
                                label = { Text(sys) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Week Start Day", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.weekStartDay == 1,
                            onClick = { viewModel.updateAcademicSettings(prefs.defaultDailyGoalMinutes, prefs.attendanceTargetPercent, prefs.gradingSystem, 1) },
                            label = { Text("Monday") }
                        )
                        FilterChip(
                            selected = prefs.weekStartDay == 7,
                            onClick = { viewModel.updateAcademicSettings(prefs.defaultDailyGoalMinutes, prefs.attendanceTargetPercent, prefs.gradingSystem, 7) },
                            label = { Text("Sunday") }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Language & Currency Display", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("English", "Spanish", "French", "German", "Hindi")) { lang ->
                            FilterChip(selected = prefs.language == lang, onClick = { viewModel.setLanguage(lang) }, label = { Text(lang) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("USD ($)", "EUR (€)", "GBP (£)", "INR (₹)")) { cur ->
                            FilterChip(selected = prefs.currency == cur, onClick = { viewModel.setCurrency(cur) }, label = { Text(cur) })
                        }
                    }
                }
            }

            // Notifications
            item {
                StudyCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Notifications & Reminders", style = MaterialTheme.typography.titleMedium)
                            Text("Class, assignment, exam, habit & timer alerts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = prefs.notificationsEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.setNotificationsEnabled(enable)
                                }
                            }
                        )
                    }
                }
            }

            // Storage, Account & Data Deletion Controls
            item {
                StudyCard {
                    Text("Storage, Account & Data Deletion", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    val docsKb = storageUsage.first / 1024L
                    val cacheKb = storageUsage.second / 1024L
                    Text("Local Documents: $docsKb KB • Export Cache: $cacheKb KB", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                viewModel.clearAppCache()
                                storageUsage = viewModel.backupManager.calculateStorageUsageBytes()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Clear Cache") }
                        FilledTonalButton(
                            onClick = { onNavigate(Routes.BACKUP_EXPORT) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Backup / Export") }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showDeleteAccountDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("delete_student_account_button")
                    ) { Text("Delete Student Account & Profile") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showClearAcademicOnlyDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("clear_academic_data_button")
                    ) { Text("Clear Academic Data Only (Keep Profile)") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showDeleteAllDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().testTag("delete_all_personal_data_button")
                    ) { Text("Delete All Personal Data & Account") }
                }
            }

            // Subscription & Legal / About
            item {
                StudyCard {
                    ProfileRowItem("StudyMate Pro Subscription", if (billing.isProActive) "Pro Active" else "View plans or restore purchases", Icons.Outlined.WorkspacePremium) { onNavigate(Routes.PRO) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileRowItem("Restore Purchases", "Verify existing Google Play purchases", Icons.Outlined.Restore) { viewModel.billingManager.restorePurchases(userInitiated = true) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileRowItem("Privacy Policy", "100% offline local storage & data protection policy", Icons.Outlined.PrivacyTip) {
                        onNavigate(Routes.PRIVACY_POLICY)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileRowItem("Terms & Conditions", "Usage license, local backups & subscription terms", Icons.Outlined.Gavel) {
                        onNavigate(Routes.TERMS_AND_CONDITIONS)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileRowItem("Delete Account Policy", "How to delete your Student Profile & Account", Icons.Outlined.PersonRemove) {
                        onNavigate(Routes.DELETE_ACCOUNT_POLICY)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileRowItem("Delete Personal Data Policy", "Selective or complete academic data deletion", Icons.Outlined.DeleteSweep) {
                        onNavigate(Routes.DELETE_DATA_POLICY)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProfileRowItem("Help & Support", "Offline usage guide & troubleshooting", Icons.Outlined.HelpOutline) {
                        legalDialogTitle = "Help & Support"
                        legalDialogBody = "StudyMate stores all academic records locally on your device using private Android app storage. Use Backup & Export to save a JSON backup file before switching devices. For subscription billing questions, manage your plan via Google Play or contact gadgetexplorerpro@gmail.com."
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("About StudyMate", style = MaterialTheme.typography.titleSmall)
                        Text("v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }

    if (showDeleteAccountDialog) {
        ConfirmDialog(
            title = "Delete Student Account & Profile?",
            message = "This permanently removes your Student Profile details (name, photo, school/university, semester, and study goals) from this device while keeping your academic subjects and notes. To wipe academic data too, use 'Delete All Personal Data & Account'.",
            confirmLabel = "Delete Account Profile",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteStudentAccountOnly()
                showDeleteAccountDialog = false
            },
            onDismiss = { showDeleteAccountDialog = false }
        )
    }

    if (showClearAcademicOnlyDialog) {
        ConfirmDialog(
            title = "Clear Academic Data Only?",
            message = "This permanently deletes all subjects, timetables, notes, homework, exams, flashcards, quizzes, attendance, grades, habits, and imported documents while keeping your Student Profile.",
            confirmLabel = "Clear Academic Data",
            isDestructive = true,
            onConfirm = {
                viewModel.clearAcademicDataOnly()
                storageUsage = viewModel.backupManager.calculateStorageUsageBytes()
                showClearAcademicOnlyDialog = false
            },
            onDismiss = { showClearAcademicOnlyDialog = false }
        )
    }

    if (showDeleteAllDialog) {
        ConfirmDialog(
            title = "Delete All Personal Data & Account?",
            message = "This permanently deletes your Student Account & Profile, subjects, timetable, notes, flashcards, quizzes, grades, attendance, habits, preferences, and locally imported documents from this device.",
            confirmLabel = "Delete Everything",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteAllPersonalData()
                storageUsage = viewModel.backupManager.calculateStorageUsageBytes()
                showDeleteAllDialog = false
            },
            onDismiss = { showDeleteAllDialog = false }
        )
    }

    legalDialogTitle?.let { title ->
        AlertDialog(
            onDismissRequest = { legalDialogTitle = null },
            title = { Text(title) },
            text = { Text(legalDialogBody) },
            confirmButton = { Button(onClick = { legalDialogTitle = null }) { Text("Close") } }
        )
    }
}
