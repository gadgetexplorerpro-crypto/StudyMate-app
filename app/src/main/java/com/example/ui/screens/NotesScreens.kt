package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.entity.StudyNote
import com.example.domain.AcademicCalculators
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.StudyMateViewModel
import kotlinx.coroutines.delay
import org.json.JSONArray
import java.security.MessageDigest

private fun hashPin(pin: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(pin.toByteArray())
    return bytes.joinToString("") { "%02x".format(it) }
}

@Composable
fun NotesListScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit,
    onOpenEditor: (Long) -> Unit
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val draft by viewModel.noteDraft.collectAsStateWithLifecycle()
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }

    var searchQuery by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf("ALL") } // ALL, FAVORITES, PINNED, ARCHIVED
    var selectedSubjectId by remember { mutableStateOf<Long?>(null) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var deletingNote by remember { mutableStateOf<StudyNote?>(null) }
    var lockedNotePrompt by remember { mutableStateOf<StudyNote?>(null) }
    var enteredPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    val folders = remember(notes) {
        notes.map { it.folderName }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filtered = remember(notes, searchQuery, filterTab, selectedSubjectId, selectedFolder) {
        notes.filter { n ->
            val matchTab = when (filterTab) {
                "FAVORITES" -> !n.isArchived && n.isFavorite
                "PINNED" -> !n.isArchived && n.isPinned
                "ARCHIVED" -> n.isArchived
                else -> !n.isArchived
            }
            val matchSubj = selectedSubjectId == null || n.subjectId == selectedSubjectId
            val matchFolder = selectedFolder == null || n.folderName == selectedFolder
            val matchQuery = searchQuery.isBlank() ||
                n.title.contains(searchQuery, ignoreCase = true) ||
                (!n.isPrivate && n.content.contains(searchQuery, ignoreCase = true)) ||
                n.tagsCsv.contains(searchQuery, ignoreCase = true)
            matchTab && matchSubj && matchFolder && matchQuery
        }
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Study Notes",
                subtitle = "${notes.count { !it.isArchived }} note(s)",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onOpenEditor(0L) },
                modifier = Modifier.testTag("add_note_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create Note")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Draft Recovery Banner
            if (draft != null && (draft!!.title.isNotBlank() || draft!!.content.isNotBlank())) {
                item {
                    StudyCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Unsaved Draft Available", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    draft!!.title.ifBlank { "Untitled draft" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { viewModel.clearNoteDraft() }) { Text("Discard") }
                            FilledTonalButton(onClick = { onOpenEditor(draft!!.noteId) }) { Text("Recover") }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search notes, tags, or content") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("ALL" to "All", "PINNED" to "Pinned", "FAVORITES" to "Favorites", "ARCHIVED" to "Archived")) { (k, label) ->
                        FilterChip(selected = filterTab == k, onClick = { filterTab = k }, label = { Text(label) })
                    }
                }
            }
            if (subjects.isNotEmpty()) {
                item {
                    SubjectPickerRow(
                        subjects = subjects,
                        selectedSubjectId = selectedSubjectId,
                        onSelect = { selectedSubjectId = it },
                        noneLabel = "All Subjects"
                    )
                }
            }
            if (folders.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(selected = selectedFolder == null, onClick = { selectedFolder = null }, label = { Text("All Folders") })
                        }
                        items(folders) { f ->
                            FilterChip(selected = selectedFolder == f, onClick = { selectedFolder = f }, label = { Text(f) })
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.EditNote,
                        title = "No notes found",
                        description = "Create rich formatted notes with checklists, headings, images, and PDF attachments.",
                        actionLabel = "Create Note",
                        onAction = { onOpenEditor(0L) }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { note ->
                    val subj = subjectMap[note.subjectId]
                    StudyCard(
                        onClick = {
                            if (note.isPrivate && !note.pinHash.isNullOrBlank()) {
                                enteredPin = ""; pinError = null; lockedNotePrompt = note
                            } else {
                                onOpenEditor(note.id)
                            }
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (note.isPinned) {
                                Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            if (note.isPrivate) {
                                Icon(Icons.Outlined.Lock, contentDescription = "Private note", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(note.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { viewModel.saveNote(note.copy(isFavorite = !note.isFavorite)) }) {
                                Icon(
                                    if (note.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "Favorite note",
                                    tint = if (note.isFavorite) Color(0xFFD49A3A) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (note.isPrivate) "PIN-protected private note. Tap to unlock." else note.content.replace("\n", " ").ifBlank { "No content" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (subj != null) StatusPill(subj.name)
                                StatusPill(note.folderName, containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row {
                                IconButton(onClick = { viewModel.duplicateNote(note) }) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate note", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { viewModel.exportSingleNotePdf(note) }) {
                                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Export note PDF", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { deletingNote = note }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete note", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Text(
                            text = "${note.wordCount} words • ${note.charCount} chars • Edited ${DateTimeUtils.formatDateTime(note.updatedAtMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    deletingNote?.let { n ->
        ConfirmDialog(
            title = "Delete Note?",
            message = "Permanently delete '${n.title}'?",
            onConfirm = { viewModel.deleteNote(n); deletingNote = null },
            onDismiss = { deletingNote = null }
        )
    }

    lockedNotePrompt?.let { note ->
        AlertDialog(
            onDismissRequest = { lockedNotePrompt = null },
            title = { Text("Unlock Private Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter your 4-digit note PIN to open '${note.title}'.")
                    OutlinedTextField(
                        value = enteredPin,
                        onValueChange = { enteredPin = it.filter(Char::isDigit).take(6); pinError = null },
                        label = { Text("PIN") },
                        singleLine = true,
                        isError = pinError != null
                    )
                    pinError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (hashPin(enteredPin) == note.pinHash) {
                        val id = note.id
                        lockedNotePrompt = null
                        onOpenEditor(id)
                    } else {
                        pinError = "Incorrect PIN."
                    }
                }) { Text("Unlock") }
            },
            dismissButton = { TextButton(onClick = { lockedNotePrompt = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun NoteEditorScreen(
    noteId: Long,
    viewModel: StudyMateViewModel,
    onBack: () -> Unit
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val draft by viewModel.noteDraft.collectAsStateWithLifecycle()

    val existing = remember(notes, noteId) { notes.firstOrNull { it.id == noteId } }
    var currentId by remember { mutableLongStateOf(noteId) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var subjectId by remember { mutableStateOf<Long?>(null) }
    var folderName by remember { mutableStateOf("General") }
    var category by remember { mutableStateOf("Lecture Notes") }
    var tagsCsv by remember { mutableStateOf("") }
    var isPinned by remember { mutableStateOf(false) }
    var isFavorite by remember { mutableStateOf(false) }
    var isArchived by remember { mutableStateOf(false) }
    var isPrivate by remember { mutableStateOf(false) }
    var pinHash by remember { mutableStateOf<String?>(null) }
    var attachments by remember { mutableStateOf<List<String>>(emptyList()) }
    var previewMode by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var initialized by remember { mutableStateOf(false) }
    var lastSavedAt by remember { mutableLongStateOf(0L) }

    LaunchedEffect(existing, draft) {
        if (!initialized) {
            if (existing != null) {
                title = existing.title
                content = existing.content
                subjectId = existing.subjectId
                folderName = existing.folderName
                category = existing.category
                tagsCsv = existing.tagsCsv
                isPinned = existing.isPinned
                isFavorite = existing.isFavorite
                isArchived = existing.isArchived
                isPrivate = existing.isPrivate
                pinHash = existing.pinHash
                lastSavedAt = existing.updatedAtMillis
                attachments = runCatching {
                    val arr = JSONArray(existing.attachmentsJson)
                    List(arr.length()) { arr.getString(it) }
                }.getOrDefault(emptyList())
                initialized = true
            } else if (noteId == 0L) {
                if (draft != null && draft!!.noteId == 0L) {
                    title = draft!!.title
                    content = draft!!.content
                    subjectId = draft!!.subjectId
                    folderName = draft!!.folderName
                }
                initialized = true
            }
        }
    }

    // Reliable debounced autosave to DataStore draft AND Room when existing
    LaunchedEffect(title, content, subjectId, folderName) {
        if (!initialized) return@LaunchedEffect
        if (title.isBlank() && content.isBlank()) return@LaunchedEffect
        delay(800L)
        viewModel.autosaveNoteDraft(currentId, title, content, subjectId, folderName)
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) attachments = attachments + "IMG:$uri"
    }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) attachments = attachments + "PDF:$uri"
    }

    fun persistNote(navigateBackAfter: Boolean) {
        val arr = JSONArray().apply { attachments.forEach { put(it) } }
        val note = StudyNote(
            id = currentId,
            title = title.trim(),
            content = content,
            subjectId = subjectId,
            folderName = folderName.ifBlank { "General" },
            tagsCsv = tagsCsv.trim(),
            category = category,
            attachmentsJson = arr.toString(),
            isFavorite = isFavorite,
            isPinned = isPinned,
            isArchived = isArchived,
            isPrivate = isPrivate,
            pinHash = pinHash,
            createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
            updatedAtMillis = System.currentTimeMillis()
        )
        viewModel.saveNote(note) { savedId ->
            currentId = savedId
            lastSavedAt = System.currentTimeMillis()
            if (navigateBackAfter) onBack()
        }
    }

    val (wordCount, charCount) = remember(content) { AcademicCalculators.countWordsAndChars(content) }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = if (currentId == 0L) "New Note" else "Edit Note",
                subtitle = "$wordCount words • $charCount chars",
                onBack = {
                    if (title.isNotBlank() || content.isNotBlank()) {
                        persistNote(navigateBackAfter = true)
                    } else {
                        onBack()
                    }
                },
                actions = {
                    IconButton(onClick = { previewMode = !previewMode }) {
                        Icon(
                            if (previewMode) Icons.Outlined.Edit else Icons.Outlined.Visibility,
                            contentDescription = "Toggle rich preview"
                        )
                    }
                    IconButton(onClick = { isPinned = !isPinned }) {
                        Icon(
                            if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "Pin note",
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showPinDialog = true }) {
                        Icon(
                            if (isPrivate) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            contentDescription = "Protect private note"
                        )
                    }
                    TextButton(
                        onClick = { persistNote(navigateBackAfter = false) },
                        modifier = Modifier.testTag("save_note_button")
                    ) { Text("Save") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Note title...") },
                    textStyle = MaterialTheme.typography.headlineSmall,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("note_title_input")
                )
            }
            if (subjects.isNotEmpty()) {
                item {
                    SubjectPickerRow(subjects = subjects, selectedSubjectId = subjectId, onSelect = { subjectId = it })
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        label = { Text("Folder") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tagsCsv,
                        onValueChange = { tagsCsv = it },
                        label = { Text("Tags (comma)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Rich Formatting Toolbar
            item {
                val appendFormat: (String) -> Unit = { snippet ->
                    content = if (content.isEmpty()) snippet else "$content$snippet"
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val tools = listOf(
                        "Bold" to " **bold**",
                        "Italic" to " _italic_",
                        "Underline" to " __underlined__",
                        "Heading" to "\n# Heading\n",
                        "Bullet" to "\n• ",
                        "Numbered" to "\n1. ",
                        "Highlight" to " ==highlight==",
                        "Checklist" to "\n[ ] ",
                        "Table" to "\n| Column A | Column B |\n| --- | --- |\n| Value 1 | Value 2 |\n"
                    )
                    items(tools) { (label, snippet) ->
                        AssistChip(
                            onClick = { appendFormat(snippet) },
                            label = { Text(label) }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            leadingIcon = { Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Image") }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                            leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("PDF") }
                        )
                    }
                }
            }

            item {
                if (previewMode) {
                    StudyCard {
                        Text(
                            text = renderFormattedPreview(content, MaterialTheme.colorScheme.primaryContainer),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        placeholder = { Text("Write lecture notes, checklists, formulas, or study summaries...") },
                        minLines = 12,
                        modifier = Modifier.fillMaxWidth().testTag("note_content_input")
                    )
                }
            }

            if (attachments.isNotEmpty()) {
                item {
                    Text("Attachments (${attachments.size})", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(attachments) { entry ->
                            val isImg = entry.startsWith("IMG:")
                            val uriStr = entry.substringAfter(":")
                            StudyCard(modifier = Modifier.width(140.dp)) {
                                if (isImg) {
                                    AsyncImage(
                                        model = uriStr,
                                        contentDescription = "Attached note image",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(78.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(6.dp))
                                        Text("PDF File", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                TextButton(onClick = { attachments = attachments - entry }) {
                                    Text("Remove", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            if (lastSavedAt > 0L) {
                item {
                    Text(
                        text = "Last saved ${DateTimeUtils.formatDateTime(lastSavedAt)} • Autosave enabled",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (isPrivate) "Private Note Protection" else "Lock Note with PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Optional PIN protection keeps sensitive notes hidden in the note list until unlocked.")
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it.filter(Char::isDigit).take(6) },
                        label = { Text("Enter 4-6 digit PIN") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newPin.length >= 4) {
                        isPrivate = true
                        pinHash = hashPin(newPin)
                        showPinDialog = false
                    }
                }) { Text("Set PIN") }
            },
            dismissButton = {
                Row {
                    if (isPrivate) {
                        TextButton(onClick = { isPrivate = false; pinHash = null; showPinDialog = false }) {
                            Text("Remove Lock")
                        }
                    }
                    TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
                }
            }
        )
    }
}

private fun renderFormattedPreview(raw: String, highlightColor: Color): AnnotatedString = buildAnnotatedString {
    val lines = raw.split("\n")
    lines.forEachIndexed { idx, line ->
        when {
            line.startsWith("# ") -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append(line.removePrefix("# "))
                pop()
            }
            line.startsWith("[x] ") || line.startsWith("[X] ") -> {
                pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                append("☑ ${line.drop(4)}")
                pop()
            }
            line.startsWith("[ ] ") -> {
                append("☐ ${line.drop(4)}")
            }
            else -> {
                var text = line
                val boldRegex = Regex("\\*\\*(.+?)\\*\\*")
                val underRegex = Regex("__(.+?)__")
                val highRegex = Regex("==(.+?)==")
                val italicRegex = Regex("_(.+?)_")
                // Lightweight inline renderer
                var cursor = 0
                val tokens = (boldRegex.findAll(text).map { it to "B" } +
                    underRegex.findAll(text).map { it to "U" } +
                    highRegex.findAll(text).map { it to "H" } +
                    italicRegex.findAll(text).map { it to "I" })
                    .sortedBy { it.first.range.first }
                    .toList()
                for ((match, kind) in tokens) {
                    if (match.range.first < cursor) continue
                    append(text.substring(cursor, match.range.first))
                    val inner = match.groupValues[1]
                    when (kind) {
                        "B" -> pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                        "U" -> pushStyle(SpanStyle(textDecoration = TextDecoration.Underline))
                        "H" -> pushStyle(SpanStyle(background = highlightColor))
                        "I" -> pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    }
                    append(inner)
                    pop()
                    cursor = match.range.last + 1
                }
                if (cursor < text.length) append(text.substring(cursor))
            }
        }
        if (idx < lines.lastIndex) append("\n")
    }
}
