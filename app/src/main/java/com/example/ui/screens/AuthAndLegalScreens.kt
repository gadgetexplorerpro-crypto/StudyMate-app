package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import android.webkit.WebView
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.StudyCard
import com.example.ui.components.StudyMateTopBar
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.StudyMateViewModel
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * 1. Silent Auto-Sign-In on Startup using Jetpack Credential Manager (GetGoogleIdOption).
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (displayName: String, email: String, photoUrl: String?) -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val existingFirebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    if (existingFirebaseUser != null) {
        onAuthSuccess(
            existingFirebaseUser.displayName.orEmpty(),
            existingFirebaseUser.email.orEmpty(),
            existingFirebaseUser.photoUrl?.toString()
        )
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    if (clientId.isBlank()) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val token = googleCred.idToken
                val firebaseUser = runCatching {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await().user
                }.getOrNull()
                onAuthSuccess(
                    firebaseUser?.displayName ?: googleCred.displayName.orEmpty(),
                    firebaseUser?.email ?: googleCred.id,
                    firebaseUser?.photoUrl?.toString() ?: googleCred.profilePictureUri?.toString()
                )
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * 2. Interactive Google Sign-In using Jetpack Credential Manager (GetSignInWithGoogleOption).
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (displayName: String, email: String, photoUrl: String?) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
        return
    }
    if (clientId.isBlank()) {
        onAuthError(
            "Google OAuth Web Client ID is not yet provisioned in google-services.json (your Firebase project reached the 30-app quota). Delete an unused app in Firebase Console and re-provision, or sign in below with your Local Student Account."
        )
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val activityContext = (context as? Activity) ?: context
            val cred = credentialManager.getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val token = googleCred.idToken
                val firebaseUser = runCatching {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await().user
                }.getOrNull()
                onAuthSuccess(
                    firebaseUser?.displayName ?: googleCred.displayName.orEmpty(),
                    firebaseUser?.email ?: googleCred.id,
                    firebaseUser?.photoUrl?.toString() ?: googleCred.profilePictureUri?.toString()
                )
            } else {
                onAuthError("Unexpected credential type returned from Credential Manager.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Google Sign-In failed")
        }
    }
}

/**
 * 3. NonCancellable Sign-Out Flow clearing Credential Manager & Firebase Auth.
 */
fun signOutWithCredentialManager(
    context: Context,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    val credentialManager = CredentialManager.create(context)
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun GoogleSignInButton(
    enabled: Boolean = true,
    onAuthSuccess: (displayName: String, email: String, photoUrl: String?) -> Unit,
    onAuthError: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    Button(
        onClick = {
            isLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { name, email, photo ->
                    isLoading = false
                    onAuthSuccess(name, email, photo)
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
                scope = scope,
                onAuthCancelled = { isLoading = false }
            )
        },
        enabled = enabled && !isLoading,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("google_sign_in_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp
            )
        } else {
            Icon(Icons.Outlined.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Sign in with Google", style = MaterialTheme.typography.titleSmall)
        }
    }
}

/**
 * Complete Login Screen with Google Authentication, Offline Student Profile Login,
 * and direct access to Privacy Policy, Terms & Conditions, Delete Account, and Delete Data pages.
 */
@Composable
fun LoginScreen(
    viewModel: StudyMateViewModel,
    initialStudentName: String = "",
    initialSchoolName: String = "",
    onLoginSuccess: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenTermsAndConditions: () -> Unit,
    onOpenDeleteAccountPolicy: () -> Unit,
    onOpenDeleteDataPolicy: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authError by remember { mutableStateOf<String?>(null) }
    var agreedToPolicies by remember { mutableStateOf(true) }
    var showLocalForm by remember { mutableStateOf(false) }
    var localName by remember(initialStudentName) { mutableStateOf(initialStudentName) }
    var localSchool by remember(initialSchoolName) { mutableStateOf(initialSchoolName) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { displayName, email, photoUrl ->
                viewModel.onGoogleAuthSuccess(displayName, email, photoUrl)
                onLoginSuccess()
            },
            onUnauthenticated = { /* Stay on login screen */ },
            scope = scope
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Image(
                    painter = painterResource(id = R.drawable.img_onboarding_hero_1796458158452),
                    contentDescription = "StudyMate academic planner illustration",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(MaterialTheme.shapes.large),
                    contentScale = ContentScale.Crop
                )
            }

            item {
                Column(horizontalAlignment = Alignment.Start) {
                    StatusPill(
                        text = "StudyMate • Student Planner & Organizer",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Sign in to StudyMate",
                        style = MaterialTheme.typography.displayMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Plan Better. Study Smarter. Achieve More. Sign in with your Google Account or continue with an offline student profile.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!authError.isNullOrBlank()) {
                item {
                    StudyCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = authError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // Primary Google Auth Card
            item {
                StudyCard {
                    Text(
                        text = "Google Account Sign-In",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Use Google Sign-In via Android Credential Manager to link your student identity while keeping your academic database private on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))

                    // Terms & Privacy consent toggle right above Sign-In
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { agreedToPolicies = !agreedToPolicies }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = agreedToPolicies,
                            onCheckedChange = { agreedToPolicies = it },
                            modifier = Modifier.testTag("login_policy_checkbox")
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "I agree to the StudyMate Privacy Policy and Terms & Conditions",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    GoogleSignInButton(
                        enabled = agreedToPolicies,
                        onAuthSuccess = { displayName, email, photoUrl ->
                            authError = null
                            viewModel.onGoogleAuthSuccess(displayName, email, photoUrl)
                            onLoginSuccess()
                        },
                        onAuthError = { msg ->
                            authError = msg
                            showLocalForm = true
                        }
                    )

                    Spacer(Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = { showLocalForm = !showLocalForm },
                        enabled = agreedToPolicies,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("toggle_local_student_login_button")
                    ) {
                        Icon(Icons.Outlined.School, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (showLocalForm) "Hide Offline Student Login" else "Continue with Offline Student Account")
                    }

                    if (showLocalForm) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Offline Student Account",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = localName,
                            onValueChange = { localName = it },
                            label = { Text("Student Name") },
                            placeholder = { Text("e.g., Maya Patel") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_student_name_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = localSchool,
                            onValueChange = { localSchool = it },
                            label = { Text("School / College / University (Optional)") },
                            placeholder = { Text("e.g., Westfield University") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(
                            onClick = {
                                viewModel.onLocalProfileSignIn(localName, localSchool)
                                onLoginSuccess()
                            },
                            enabled = agreedToPolicies,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("continue_local_account_button")
                        ) {
                            Text("Sign In & Open StudyMate")
                        }
                    }
                }
            }

            // Dedicated Privacy Policy & Terms & Conditions Links Card on Login Page
            item {
                StudyCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Privacy, Terms & Data Controls", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Read our full policies directly before signing in",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onOpenPrivacyPolicy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("login_privacy_policy_button")
                        ) {
                            Icon(Icons.Outlined.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Privacy Policy")
                        }
                        FilledTonalButton(
                            onClick = onOpenTermsAndConditions,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("login_terms_button")
                        ) {
                            Icon(Icons.Outlined.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Terms & Conditions")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenDeleteAccountPolicy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("login_delete_account_policy_button")
                        ) {
                            Text("Delete Account", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onOpenDeleteDataPolicy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("login_delete_data_policy_button")
                        ) {
                            Text("Delete Data", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// DEDICATED FULL-SCREEN PRIVACY POLICY PAGE
// =========================================================================

@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var showHtmlView by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Privacy Policy",
                subtitle = "StudyMate (com.studymate.qpxvrm)",
                onBack = onBack,
                actions = {
                    TextButton(onClick = { showHtmlView = !showHtmlView }) {
                        Text(if (showHtmlView) "Reader View" else "HTML Document")
                    }
                }
            )
        }
    ) { padding ->
        if (showHtmlView) {
            OfflineAssetWebView(
                assetPath = "file:///android_asset/legal/privacy-policy.html",
                modifier = Modifier.fillMaxSize().padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    StudyCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                        StatusPill(
                            text = "100% Offline-First & Local Data Protection",
                            containerColor = SuccessGreen,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("StudyMate Privacy Policy", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Application: StudyMate – Student Planner & Study Organizer (com.studymate.qpxvrm)\nEffective Date: December 2026",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    LegalSectionCard(
                        title = "1. Information Stored Locally on Your Device",
                        body = "All core academic and personal records you create in StudyMate are stored strictly locally on your Android device inside the application's private SQLite (Room) database and DataStore preferences. This includes:\n• Student profile details (name, profile photo reference, school/university name, education level, semester, and study goals).\n• Subjects, class timetables, homework assignments, study notes, and exam schedules.\n• Flashcard decks, quizzes, study timer sessions, daily study tasks, and habit check-ins.\n• Attendance records, grade calculations, and locally imported PDFs or study documents.\n\nWe do not operate external cloud servers that collect, harvest, or store your academic content."
                    )
                }

                item {
                    LegalSectionCard(
                        title = "2. Google Sign-In & Authentication",
                        body = "When you choose to sign in using Google Sign-In (via Android Jetpack Credential Manager), StudyMate receives your basic Google profile identity (display name, email address, and profile photo URL) solely to populate and authenticate your local Student Profile on your device. You may sign out or unlink your Google account at any time from Profile -> Settings & Privacy."
                    )
                }

                item {
                    LegalSectionCard(
                        title = "3. Device Permissions Used",
                        body = "• Notifications (POST_NOTIFICATIONS): Used solely to deliver local scheduled reminders for classes, assignments, exams, study habits, and Pomodoro timer completion alerts.\n• Vibration (VIBRATE): Used for study timer completion feedback.\n• Android Photo Picker & Document Picker (SAF): Used to let you select a profile image or import PDFs/study files into local app storage without requiring broad storage permissions."
                    )
                }

                item {
                    LegalSectionCard(
                        title = "4. Subscriptions & Google Play Billing",
                        body = "Optional upgrades to StudyMate Pro are processed directly by Google Play Billing (Library v8.0.0). We do not receive or store your credit card numbers, bank details, or payment instruments."
                    )
                }

                item {
                    LegalSectionCard(
                        title = "5. Account & Personal Data Deletion",
                        body = "You retain full ownership and control over your data at all times. You can delete individual items, delete your Student Account & Profile, selectively clear academic data, or permanently wipe all personal data directly inside the app under Profile -> Settings & Privacy with zero retention period (0 days)."
                    )
                }

                item {
                    LegalSectionCard(
                        title = "6. Contact Us",
                        body = "If you have any questions about this Privacy Policy or StudyMate's privacy practices, please contact the developer at: gadgetexplorerpro@gmail.com"
                    )
                }
            }
        }
    }
}

// =========================================================================
// DEDICATED FULL-SCREEN TERMS & CONDITIONS PAGE
// =========================================================================

@Composable
fun TermsAndConditionsScreen(
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var showHtmlView by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Terms & Conditions",
                subtitle = "StudyMate (com.studymate.qpxvrm)",
                onBack = onBack,
                actions = {
                    TextButton(onClick = { showHtmlView = !showHtmlView }) {
                        Text(if (showHtmlView) "Reader View" else "HTML Document")
                    }
                }
            )
        }
    ) { padding ->
        if (showHtmlView) {
            OfflineAssetWebView(
                assetPath = "file:///android_asset/legal/terms-and-conditions.html",
                modifier = Modifier.fillMaxSize().padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    StudyCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                        Text("Terms & Conditions of Use", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Application: StudyMate – Student Planner & Study Organizer (com.studymate.qpxvrm)\nEffective Date: December 2026",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    LegalSectionCard(
                        title = "1. Purpose & License",
                        body = "StudyMate grants you a personal, non-exclusive, non-transferable, revocable license to use the Application on your Android device for personal academic organization, planning, note-taking, flashcard review, quiz practice, and study tracking."
                    )
                }

                item {
                    LegalSectionCard(
                        title = "2. Offline Storage & Backup Responsibility",
                        body = "StudyMate operates offline and stores all academic data locally on your device. Because we do not maintain external cloud copies of your records, you are responsible for creating periodic backups using the built-in Backup & Export (JSON Backup) feature before uninstalling the Application, resetting your device, or switching phones."
                    )
                }

                item {
                    LegalSectionCard(
                        title = "3. StudyMate Pro Subscriptions & Purchases",
                        body = "• StudyMate offers a free tier as well as optional paid upgrades ('StudyMate Pro') available as Monthly, Yearly, or One-Time Lifetime purchases via Google Play Billing.\n• Subscriptions automatically renew unless auto-renew is turned off at least 24 hours before the end of the current billing period in your Google Play account settings.\n• You can manage or cancel your subscription at any time through the Google Play Store app under Payments & subscriptions -> Subscriptions."
                    )
                }

                item {
                    LegalSectionCard(
                        title = "4. Accuracy of Academic Calculations",
                        body = "Attendance percentages, grade averages, GPA conversions, and exam countdowns are calculated from the figures you enter into the Application. Always verify official academic requirements, exam schedules, and grading rules with your school, college, or university."
                    )
                }

                item {
                    LegalSectionCard(
                        title = "5. Limitation of Liability & Contact",
                        body = "The Application is provided 'AS IS' without warranties of any kind. For support or questions regarding these Terms & Conditions, please contact: gadgetexplorerpro@gmail.com"
                    )
                }
            }
        }
    }
}

// =========================================================================
// DEDICATED DELETE ACCOUNT & DELETE DATA POLICY SCREENS
// =========================================================================

@Composable
fun DeleteAccountPolicyScreen(
    viewModel: StudyMateViewModel? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var showHtmlView by remember { mutableStateOf(false) }
    var showDeleteProfileOnlyConfirm by remember { mutableStateOf(false) }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Delete Account",
                subtitle = "StudyMate (com.studymate.qpxvrm)",
                onBack = onBack,
                actions = {
                    TextButton(onClick = { showHtmlView = !showHtmlView }) {
                        Text(if (showHtmlView) "Reader View" else "HTML Document")
                    }
                }
            )
        }
    ) { padding ->
        if (showHtmlView) {
            OfflineAssetWebView(
                assetPath = "file:///android_asset/legal/delete-account.html",
                modifier = Modifier.fillMaxSize().padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    LegalSectionCard(
                        title = "How to Delete Your Account & Profile Inside the App",
                        body = "1. Open StudyMate and tap the Profile tab in the bottom navigation bar.\n2. Tap Settings & Privacy.\n3. Under Storage, Account & Data Deletion, tap 'Delete Student Account & Profile' (to remove your account profile while keeping academic records) or tap 'Delete All Personal Data & Account'.\n4. Confirm the deletion prompt. Your account profile and selected records are erased immediately with 0 days retention."
                    )
                }
                if (viewModel != null) {
                    item {
                        StudyCard {
                            Text("Immediate In-App Account Deletion", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "You can delete your Student Account & Profile right here without leaving this page:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { showDeleteProfileOnlyConfirm = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Delete Student Account & Profile Only")
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = { showDeleteAllConfirm = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Delete Account & All Personal Data")
                            }
                        }
                    }
                }
                item {
                    LegalSectionCard(
                        title = "Deleting Your Account Without Opening the App",
                        body = "Because StudyMate stores your profile and academic data locally on your device, uninstalling StudyMate or clearing storage in Android Settings -> Apps -> StudyMate -> Storage & cache -> Clear storage permanently deletes 100% of your account and data. For written support, email gadgetexplorerpro@gmail.com."
                    )
                }
            }
        }
    }

    if (showDeleteProfileOnlyConfirm && viewModel != null) {
        ConfirmDialog(
            title = "Delete Student Account & Profile?",
            message = "This permanently removes your Student Account & Profile details from this device while keeping your subjects and notes.",
            confirmLabel = "Delete Account Profile",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteStudentAccountOnly()
                showDeleteProfileOnlyConfirm = false
            },
            onDismiss = { showDeleteProfileOnlyConfirm = false }
        )
    }

    if (showDeleteAllConfirm && viewModel != null) {
        ConfirmDialog(
            title = "Delete Account & All Personal Data?",
            message = "This permanently deletes your Student Account & Profile and all subjects, timetables, notes, flashcards, quizzes, grades, attendance, habits, and imported documents from this device.",
            confirmLabel = "Delete Everything",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteAllPersonalData()
                showDeleteAllConfirm = false
            },
            onDismiss = { showDeleteAllConfirm = false }
        )
    }
}

@Composable
fun DeleteDataPolicyScreen(
    viewModel: StudyMateViewModel? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var showHtmlView by remember { mutableStateOf(false) }
    var showClearAcademicConfirm by remember { mutableStateOf(false) }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Delete Personal Data",
                subtitle = "StudyMate (com.studymate.qpxvrm)",
                onBack = onBack,
                actions = {
                    TextButton(onClick = { showHtmlView = !showHtmlView }) {
                        Text(if (showHtmlView) "Reader View" else "HTML Document")
                    }
                }
            )
        }
    ) { padding ->
        if (showHtmlView) {
            OfflineAssetWebView(
                assetPath = "file:///android_asset/legal/delete-data.html",
                modifier = Modifier.fillMaxSize().padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    LegalSectionCard(
                        title = "Option 1: Selective Data Deletion (Keep Your Profile)",
                        body = "• Delete Individual Items: Open any module (Subjects, Timetable, Homework, Notes, Exams, Flashcards, Quizzes, Attendance, Grades, Documents, or Habits) and tap the Delete (Trash) icon on any record.\n• Clear Academic Data Only: Go to Profile -> Settings & Privacy -> 'Clear Academic Data Only (Keep Profile)' to wipe all academic tables and imported files while keeping your Student Account & Profile."
                    )
                }
                item {
                    LegalSectionCard(
                        title = "Option 2: Complete Personal Data Deletion",
                        body = "Go to Profile -> Settings & Privacy -> 'Delete All Personal Data & Account' and confirm the dialog. All SQLite (Room) database tables, DataStore preferences, scheduled reminders, imported PDFs/images, and temporary caches are immediately erased with 0 days retention."
                    )
                }
                if (viewModel != null) {
                    item {
                        StudyCard {
                            Text("Immediate In-App Data Deletion", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Choose between selective academic data deletion or a complete personal data wipe:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { showClearAcademicConfirm = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Clear Academic Data Only (Keep Profile)")
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = { showDeleteAllConfirm = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Delete All Personal Data & Account")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearAcademicConfirm && viewModel != null) {
        ConfirmDialog(
            title = "Clear Academic Data Only?",
            message = "This permanently deletes all subjects, timetables, notes, homework, exams, flashcards, quizzes, attendance, grades, habits, and imported documents while keeping your Student Profile.",
            confirmLabel = "Clear Academic Data",
            isDestructive = true,
            onConfirm = {
                viewModel.clearAcademicDataOnly()
                showClearAcademicConfirm = false
            },
            onDismiss = { showClearAcademicConfirm = false }
        )
    }

    if (showDeleteAllConfirm && viewModel != null) {
        ConfirmDialog(
            title = "Delete All Personal Data & Account?",
            message = "This permanently deletes your Student Account & Profile and all academic data, preferences, and local documents from this device.",
            confirmLabel = "Delete Everything",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteAllPersonalData()
                showDeleteAllConfirm = false
            },
            onDismiss = { showDeleteAllConfirm = false }
        )
    }
}

@Composable
private fun OfflineAssetWebView(
    assetPath: String,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.allowFileAccess = true
                settings.javaScriptEnabled = false
                loadUrl(assetPath)
            }
        },
        update = { webView ->
            if (webView.url != assetPath) {
                webView.loadUrl(assetPath)
            }
        }
    )
}

@Composable
private fun LegalSectionCard(
    title: String,
    body: String
) {
    StudyCard {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
}
