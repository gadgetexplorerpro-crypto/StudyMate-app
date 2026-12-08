package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.entity.Flashcard
import com.example.data.local.entity.FlashcardDeck
import com.example.data.local.entity.Subject
import com.example.domain.FlashcardRating
import com.example.ui.components.*
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.StudyMateViewModel

@Composable
fun FlashcardsDecksScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit,
    onOpenDeck: (Long) -> Unit,
    onStartReview: (Long) -> Unit
) {
    val decks by viewModel.decks.collectAsStateWithLifecycle()
    val allCards by viewModel.flashcards.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }

    var showDeckDialog by remember { mutableStateOf(false) }
    var editingDeck by remember { mutableStateOf<FlashcardDeck?>(null) }
    var deletingDeck by remember { mutableStateOf<FlashcardDeck?>(null) }
    val now = System.currentTimeMillis()

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Flashcard Decks",
                subtitle = "${decks.size} deck(s) • ${allCards.size} card(s)",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingDeck = null; showDeckDialog = true },
                modifier = Modifier.testTag("add_deck_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create Deck")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (decks.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Style,
                        title = "No flashcard decks yet",
                        description = "Create study decks manually and master material with local spaced repetition.",
                        actionLabel = "Create Deck",
                        onAction = { editingDeck = null; showDeckDialog = true }
                    )
                }
            } else {
                items(decks, key = { it.id }) { deck ->
                    val cards = allCards.filter { it.deckId == deck.id }
                    val dueCount = cards.count { it.nextReviewMillis <= now }
                    val newCount = cards.count { it.status == "NEW" }
                    val learningCount = cards.count { it.status == "LEARNING" }
                    val completedCount = cards.count { it.status == "COMPLETED" }
                    val subj = subjectMap[deck.subjectId]

                    StudyCard(onClick = { onOpenDeck(deck.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(deck.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${subj?.name ?: "General"} • ${cards.size} cards",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { editingDeck = deck; showDeckDialog = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit deck")
                            }
                            IconButton(onClick = { deletingDeck = deck }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete deck")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("Due: $dueCount")
                            StatusPill("New: $newCount", containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                            StatusPill("Learning: $learningCount", containerColor = WarningAmber.copy(alpha = 0.14f), contentColor = WarningAmber)
                            StatusPill("Done: $completedCount", containerColor = SuccessGreen.copy(alpha = 0.14f), contentColor = SuccessGreen)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onOpenDeck(deck.id) }, modifier = Modifier.weight(1f)) {
                                Text("Manage Cards")
                            }
                            Button(
                                onClick = { onStartReview(deck.id) },
                                enabled = cards.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (dueCount > 0) "Review ($dueCount)" else "Practice All")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showDeckDialog) {
        DeckEditorDialog(
            initial = editingDeck,
            subjects = subjects.filter { !it.isArchived },
            onDismiss = { showDeckDialog = false },
            onSave = { d -> viewModel.saveDeck(d) { showDeckDialog = false } }
        )
    }

    deletingDeck?.let { d ->
        ConfirmDialog(
            title = "Delete Deck?",
            message = "Delete '${d.name}' and all its flashcards?",
            onConfirm = { viewModel.deleteDeck(d); deletingDeck = null },
            onDismiss = { deletingDeck = null }
        )
    }
}

@Composable
private fun DeckEditorDialog(
    initial: FlashcardDeck?,
    subjects: List<Subject>,
    onDismiss: () -> Unit,
    onSave: (FlashcardDeck) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var subjectId by remember { mutableStateOf(initial?.subjectId) }
    var againMin by remember { mutableStateOf((initial?.againIntervalMinutes ?: 10).toString()) }
    var hardDays by remember { mutableStateOf((initial?.hardIntervalDays ?: 1).toString()) }
    var goodDays by remember { mutableStateOf((initial?.goodIntervalDays ?: 3).toString()) }
    var easyDays by remember { mutableStateOf((initial?.easyIntervalDays ?: 7).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Deck" else "Edit Deck") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Deck Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("deck_name_input")
                    )
                }
                if (subjects.isNotEmpty()) {
                    item {
                        SubjectPickerRow(subjects = subjects, selectedSubjectId = subjectId, onSelect = { subjectId = it })
                    }
                }
                item {
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Text("Spaced Repetition Intervals", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = againMin, onValueChange = { againMin = it.filter(Char::isDigit) }, label = { Text("Again(m)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = hardDays, onValueChange = { hardDays = it.filter(Char::isDigit) }, label = { Text("Hard(d)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = goodDays, onValueChange = { goodDays = it.filter(Char::isDigit) }, label = { Text("Good(d)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = easyDays, onValueChange = { easyDays = it.filter(Char::isDigit) }, label = { Text("Easy(d)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: FlashcardDeck(name = name)).copy(
                            name = name.trim(),
                            subjectId = subjectId,
                            description = description.trim(),
                            againIntervalMinutes = (againMin.toIntOrNull() ?: 10).coerceAtLeast(1),
                            hardIntervalDays = (hardDays.toIntOrNull() ?: 1).coerceAtLeast(1),
                            goodIntervalDays = (goodDays.toIntOrNull() ?: 3).coerceAtLeast(1),
                            easyIntervalDays = (easyDays.toIntOrNull() ?: 7).coerceAtLeast(1)
                        )
                    )
                },
                modifier = Modifier.testTag("save_deck_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun FlashcardDeckDetailScreen(
    deckId: Long,
    viewModel: StudyMateViewModel,
    onBack: () -> Unit,
    onStartReview: () -> Unit
) {
    val decks by viewModel.decks.collectAsStateWithLifecycle()
    val allCards by viewModel.flashcards.collectAsStateWithLifecycle()
    val deck = decks.firstOrNull { it.id == deckId }
    val cards = remember(allCards, deckId) { allCards.filter { it.deckId == deckId } }

    var showCardDialog by remember { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<Flashcard?>(null) }
    var deletingCard by remember { mutableStateOf<Flashcard?>(null) }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = deck?.name ?: "Flashcard Deck",
                subtitle = "${cards.size} card(s)",
                onBack = onBack,
                actions = {
                    if (cards.isNotEmpty()) {
                        TextButton(onClick = onStartReview) { Text("Study Now") }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingCard = null; showCardDialog = true },
                modifier = Modifier.testTag("add_flashcard_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Flashcard")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (cards.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Style,
                        title = "No cards in this deck",
                        description = "Add question and answer cards manually, with optional topics, difficulty, and images.",
                        actionLabel = "Add Card",
                        onAction = { editingCard = null; showCardDialog = true }
                    )
                }
            } else {
                items(cards, key = { it.id }) { card ->
                    StudyCard(onClick = { editingCard = card; showCardDialog = true }) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Q: ${card.question}", style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(4.dp))
                                Text("A: ${card.answer}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(card.status)
                                    StatusPill(card.difficulty, containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (card.topic.isNotBlank()) StatusPill(card.topic)
                                }
                            }
                            IconButton(onClick = { deletingCard = card }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete card")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showCardDialog && deck != null) {
        FlashcardEditorDialog(
            deck = deck,
            initial = editingCard,
            onDismiss = { showCardDialog = false },
            onSave = { card -> viewModel.saveFlashcard(card) { showCardDialog = false } }
        )
    }

    deletingCard?.let { c ->
        ConfirmDialog(
            title = "Delete Flashcard?",
            message = "Remove this flashcard from the deck?",
            onConfirm = { viewModel.deleteFlashcard(c); deletingCard = null },
            onDismiss = { deletingCard = null }
        )
    }
}

@Composable
private fun FlashcardEditorDialog(
    deck: FlashcardDeck,
    initial: Flashcard?,
    onDismiss: () -> Unit,
    onSave: (Flashcard) -> Unit
) {
    var question by remember { mutableStateOf(initial?.question ?: "") }
    var answer by remember { mutableStateOf(initial?.answer ?: "") }
    var topic by remember { mutableStateOf(initial?.topic ?: "") }
    var tags by remember { mutableStateOf(initial?.tagsCsv ?: "") }
    var difficulty by remember { mutableStateOf(initial?.difficulty ?: "MEDIUM") }
    var imageUri by remember { mutableStateOf(initial?.imageUri) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) imageUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Flashcard" else "Edit Flashcard") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text("Question / Front *") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("flashcard_question_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = answer,
                        onValueChange = { answer = it },
                        label = { Text("Answer / Back *") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("flashcard_answer_input")
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Topic") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("EASY", "MEDIUM", "HARD").forEach { d ->
                            FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d) })
                        }
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (imageUri == null) "Add Optional Image" else "Change Image")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: Flashcard(deckId = deck.id, subjectId = deck.subjectId, question = question, answer = answer)).copy(
                            question = question.trim(),
                            answer = answer.trim(),
                            topic = topic.trim(),
                            tagsCsv = tags.trim(),
                            difficulty = difficulty,
                            imageUri = imageUri
                        )
                    )
                },
                modifier = Modifier.testTag("save_flashcard_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun FlashcardReviewScreen(
    deckId: Long,
    viewModel: StudyMateViewModel,
    onBack: () -> Unit
) {
    val decks by viewModel.decks.collectAsStateWithLifecycle()
    val allCards by viewModel.flashcards.collectAsStateWithLifecycle()
    val deck = decks.firstOrNull { it.id == deckId }

    var queue by remember { mutableStateOf<List<Flashcard>>(emptyList()) }
    var initialized by remember { mutableStateOf(false) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    var reviewedCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(allCards, deckId) {
        if (!initialized && allCards.any { it.deckId == deckId }) {
            val now = System.currentTimeMillis()
            val deckCards = allCards.filter { it.deckId == deckId }
            val due = deckCards.filter { it.nextReviewMillis <= now }
            queue = if (due.isNotEmpty()) due else deckCards
            initialized = true
        }
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = deck?.name ?: "Flashcard Review",
                subtitle = if (queue.isNotEmpty()) "${(currentIndex + 1).coerceAtMost(queue.size)} of ${queue.size}" else null,
                onBack = onBack,
                actions = {
                    if (queue.size > 1) {
                        IconButton(onClick = {
                            queue = queue.shuffled()
                            currentIndex = 0
                            flipped = false
                        }) {
                            Icon(Icons.Outlined.Shuffle, contentDescription = "Shuffle cards")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (queue.isEmpty() || currentIndex >= queue.size) {
                Spacer(Modifier.height(24.dp))
                EmptyStateCard(
                    icon = Icons.Outlined.CheckCircle,
                    title = if (reviewedCount > 0) "Review Session Complete!" else "No cards to review",
                    description = if (reviewedCount > 0) "You reviewed $reviewedCount flashcard(s). Next review dates were scheduled locally." else "Add cards to this deck first.",
                    actionLabel = "Done",
                    onAction = onBack
                )
                Spacer(Modifier.height(24.dp))
            } else {
                val card = queue[currentIndex]
                LinearProgressIndicator(
                    progress = { (currentIndex.toFloat() / queue.size.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp)
                )

                StudyCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 20.dp)
                        .testTag("flashcard_flip_card"),
                    onClick = { flipped = !flipped }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        StatusPill(if (flipped) "ANSWER" else "QUESTION")
                        Spacer(Modifier.height(16.dp))
                        if (!flipped && !card.imageUri.isNullOrBlank()) {
                            AsyncImage(
                                model = card.imageUri,
                                contentDescription = "Flashcard image",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                        AnimatedContent(targetState = flipped, label = "card_flip") { isBack ->
                            Text(
                                text = if (isBack) card.answer else card.question,
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = if (flipped) "Rate how well you remembered this card" else "Tap card to reveal answer",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!flipped) {
                    Button(
                        onClick = { flipped = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("reveal_answer_button")
                    ) {
                        Text("Show Answer")
                    }
                } else if (deck != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val rate: (FlashcardRating) -> Unit = { rating ->
                            viewModel.rateFlashcard(card, deck, rating)
                            reviewedCount++
                            if (rating == FlashcardRating.AGAIN) {
                                queue = queue + card
                            }
                            currentIndex++
                            flipped = false
                        }
                        OutlinedButton(
                            onClick = { rate(FlashcardRating.AGAIN) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed)
                        ) { Text("Again") }
                        OutlinedButton(
                            onClick = { rate(FlashcardRating.HARD) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = WarningAmber)
                        ) { Text("Hard") }
                        Button(
                            onClick = { rate(FlashcardRating.GOOD) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Good") }
                        Button(
                            onClick = { rate(FlashcardRating.EASY) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                        ) { Text("Easy") }
                    }
                }
            }
        }
    }
}
