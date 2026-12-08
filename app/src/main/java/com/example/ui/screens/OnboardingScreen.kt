package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.entity.StudentProfile
import com.example.ui.components.StudyCard
import com.example.ui.viewmodel.StudyMateViewModel

val EducationLevels = listOf(
    "Primary school",
    "Middle school",
    "High school",
    "College",
    "University",
    "Postgraduate",
    "Independent learning"
)

val GradingSystems = listOf("Percentage", "US 4.0 GPA", "Letter Grades", "UK Honours")

val SuggestedSubjectPresets = listOf(
    "Mathematics", "English", "Physics", "Chemistry", "Biology",
    "Computer Science", "History", "Geography", "Economics",
    "Accounting", "Business Studies", "Languages"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    viewModel: StudyMateViewModel,
    existingProfile: StudentProfile?,
    onFinished: () -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(existingProfile?.name ?: "") }
    var avatarUri by remember { mutableStateOf(existingProfile?.avatarUri) }
    var schoolName by remember { mutableStateOf(existingProfile?.schoolName ?: "") }
    var educationLevel by remember { mutableStateOf(existingProfile?.educationLevel ?: "University") }
    var classOrSemester by remember { mutableStateOf(existingProfile?.classOrSemester ?: "") }
    var academicYear by remember { mutableStateOf(existingProfile?.academicYear ?: "2026-2027") }
    var studyGoals by remember { mutableStateOf(existingProfile?.studyGoals ?: "") }
    var dailyGoalMin by remember { mutableIntStateOf(existingProfile?.dailyStudyGoalMinutes ?: 120) }
    var preferredHours by remember { mutableStateOf(existingProfile?.preferredStudyHours ?: "18:00 - 21:00") }
    var weekStartDay by remember { mutableIntStateOf(existingProfile?.weekStartDay ?: 1) }
    var gradingSystem by remember { mutableStateOf(existingProfile?.gradingSystem ?: "Percentage") }
    var selectedSubjects by remember { mutableStateOf(setOf<String>()) }
    var customSubjectInput by remember { mutableStateOf("") }

    // Zero-permission Android Photo Picker
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) avatarUri = uri.toString()
    }

    fun completeSetup(includeSubjects: Boolean) {
        val profile = StudentProfile(
            id = 1,
            name = name.trim(),
            avatarUri = avatarUri,
            schoolName = schoolName.trim(),
            educationLevel = educationLevel,
            classOrSemester = classOrSemester.trim(),
            academicYear = academicYear.trim(),
            studyGoals = studyGoals.trim(),
            dailyStudyGoalMinutes = dailyGoalMin,
            preferredStudyHours = preferredHours.trim(),
            weekStartDay = weekStartDay,
            gradingSystem = gradingSystem,
            attendanceTargetPercent = existingProfile?.attendanceTargetPercent ?: 75.0,
            onboardingCompleted = true
        )
        viewModel.saveProfile(
            profile = profile,
            initialSubjects = if (includeSubjects) selectedSubjects.toList() else emptyList()
        )
        onFinished()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { completeSetup(includeSubjects = false) },
                        modifier = Modifier.testTag("onboarding_skip_button")
                    ) {
                        Text("Skip Setup")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (step > 0) {
                            OutlinedButton(onClick = { step-- }) { Text("Back") }
                        }
                        Button(
                            onClick = {
                                if (step < 2) step++ else completeSetup(includeSubjects = true)
                            },
                            modifier = Modifier.testTag("onboarding_next_button")
                        ) {
                            Text(if (step < 2) "Continue" else "Start Studying")
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                // Step Indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(3) { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (idx <= step) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                    }
                }
            }

            if (step == 0) {
                item {
                    Image(
                        painter = painterResource(id = R.drawable.img_onboarding_hero_1796458158452),
                        contentDescription = "Study desk illustration",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .clip(MaterialTheme.shapes.large),
                        contentScale = ContentScale.Crop
                    )
                }
                item {
                    Text("Welcome to StudyMate", style = MaterialTheme.typography.displayMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Plan Better. Study Smarter. Achieve More. Everything stays organized locally on your device.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    StudyCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (avatarUri != null) {
                                    AsyncImage(
                                        model = avatarUri,
                                        contentDescription = "Student profile photo",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(
                                        Icons.Outlined.AddAPhoto,
                                        contentDescription = "Select profile photo",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Student Profile", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Tap avatar to choose a photo (optional)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Your Name") },
                            placeholder = { Text("e.g., Maya Patel") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_name_input")
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = schoolName,
                            onValueChange = { schoolName = it },
                            label = { Text("School or University (Optional)") },
                            placeholder = { Text("e.g., Westfield University") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                item {
                    StudyCard {
                        Text("Education Level", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EducationLevels.forEach { level ->
                                FilterChip(
                                    selected = educationLevel == level,
                                    onClick = { educationLevel = level },
                                    label = { Text(level) }
                                )
                            }
                        }
                    }
                }
            } else if (step == 1) {
                item {
                    Text("Academic Schedule & Goals", style = MaterialTheme.typography.headlineLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tailor your planner, calendar, and study timer to your routine. You can update these anytime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    StudyCard {
                        OutlinedTextField(
                            value = classOrSemester,
                            onValueChange = { classOrSemester = it },
                            label = { Text("Class or Semester") },
                            placeholder = { Text("e.g., Fall Semester / Grade 11") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = academicYear,
                            onValueChange = { academicYear = it },
                            label = { Text("Academic Year") },
                            placeholder = { Text("e.g., 2026-2027") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = preferredHours,
                            onValueChange = { preferredHours = it },
                            label = { Text("Preferred Study Hours") },
                            placeholder = { Text("e.g., 18:00 - 21:00") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = studyGoals,
                            onValueChange = { studyGoals = it },
                            label = { Text("Personal Study Goal (Optional)") },
                            placeholder = { Text("e.g., Maintain 85%+ and revise daily") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                item {
                    StudyCard {
                        Text(
                            "Daily Study Goal: ${dailyGoalMin / 60}h ${dailyGoalMin % 60}m",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Slider(
                            value = dailyGoalMin.toFloat(),
                            onValueChange = { dailyGoalMin = (it.toInt() / 15) * 15 },
                            valueRange = 30f..480f,
                            steps = 29
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Week Starts On", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = weekStartDay == 1,
                                onClick = { weekStartDay = 1 },
                                label = { Text("Monday") }
                            )
                            FilterChip(
                                selected = weekStartDay == 7,
                                onClick = { weekStartDay = 7 },
                                label = { Text("Sunday") }
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Grading System", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GradingSystems.forEach { sys ->
                                FilterChip(
                                    selected = gradingSystem == sys,
                                    onClick = { gradingSystem = sys },
                                    label = { Text(sys) }
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    Text("Pick Your Subjects", style = MaterialTheme.typography.headlineLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Select subjects you are taking now (up to 6 on the Free plan, unlimited with StudyMate Pro), or add your own.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    StudyCard {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SuggestedSubjectPresets.forEach { subj ->
                                val selected = subj in selectedSubjects
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedSubjects = if (selected) {
                                            selectedSubjects - subj
                                        } else if (selectedSubjects.size < 6 || viewModel.isProActive) {
                                            selectedSubjects + subj
                                        } else {
                                            selectedSubjects
                                        }
                                    },
                                    label = { Text(subj) }
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customSubjectInput,
                                onValueChange = { customSubjectInput = it },
                                label = { Text("Custom Subject") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    val trimmed = customSubjectInput.trim()
                                    if (trimmed.isNotEmpty() && (selectedSubjects.size < 6 || viewModel.isProActive)) {
                                        selectedSubjects = selectedSubjects + trimmed
                                        customSubjectInput = ""
                                    }
                                }
                            ) {
                                Text("Add")
                            }
                        }
                        if (selectedSubjects.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Selected (${selectedSubjects.size}): ${selectedSubjects.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
