package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.entity.StudyDocument
import com.example.domain.DateTimeUtils
import com.example.ui.components.*
import com.example.ui.viewmodel.StudyMateViewModel
import java.io.File

private val DocCategories = listOf(
    "ALL" to "All",
    "PDF_NOTES" to "PDF Notes",
    "LECTURE_SLIDES" to "Slides",
    "ASSIGNMENT" to "Assignments",
    "STUDY_MATERIAL" to "Materials",
    "EXAM_PAPER" to "Exam Papers",
    "IMAGE" to "Images",
    "OTHER" to "Other"
)

@Composable
fun DocumentsScreen(
    viewModel: StudyMateViewModel,
    onBack: () -> Unit,
    onOpenPdfViewer: (Long) -> Unit
) {
    val context = LocalContext.current
    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var importSubjectId by remember { mutableStateOf<Long?>(null) }
    var importCategory by remember { mutableStateOf("PDF_NOTES") }
    var renamingDoc by remember { mutableStateOf<StudyDocument?>(null) }
    var deletingDoc by remember { mutableStateOf<StudyDocument?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val autoCat = when {
                mime.startsWith("image/") -> "IMAGE"
                mime == "application/pdf" -> importCategory
                else -> "OTHER"
            }
            viewModel.importDocument(uri, mime, autoCat, importSubjectId)
        }
    }

    val filtered = remember(documents, searchQuery, selectedCategory) {
        documents.filter { d ->
            val matchCat = selectedCategory == "ALL" || d.category == selectedCategory
            val matchQ = searchQuery.isBlank() || d.title.contains(searchQuery, ignoreCase = true)
            matchCat && matchQ
        }
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = "Document Organizer",
                subtitle = "${documents.size} local file(s)",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { filePicker.launch(arrayOf("application/pdf", "image/*", "*/*")) },
                modifier = Modifier.testTag("import_document_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Import Document")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search documents") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DocCategories) { (key, label) ->
                        FilterChip(selected = selectedCategory == key, onClick = { selectedCategory = key }, label = { Text(label) })
                    }
                }
            }
            if (subjects.isNotEmpty()) {
                item {
                    Text("Default Subject for New Imports", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    SubjectPickerRow(subjects = subjects, selectedSubjectId = importSubjectId, onSelect = { importSubjectId = it })
                }
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.FolderOpen,
                        title = "No documents imported yet",
                        description = "Import PDF notes, lecture slides, exam papers, or images for offline viewing with Android's built-in PDF renderer.",
                        actionLabel = "Import File",
                        onAction = { filePicker.launch(arrayOf("application/pdf", "image/*", "*/*")) }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { doc ->
                    val subj = subjectMap[doc.subjectId]
                    val sizeKb = (doc.fileSizeBytes / 1024L).coerceAtLeast(1L)
                    StudyCard(
                        onClick = {
                            if (doc.mimeType == "application/pdf" || doc.mimeType.startsWith("image/")) {
                                onOpenPdfViewer(doc.id)
                            } else {
                                doc.localFilePath?.let { path ->
                                    viewModel.backupManager.openFileExternal(File(path), doc.mimeType)
                                }
                            }
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = when {
                                    doc.mimeType == "application/pdf" -> Icons.Outlined.PictureAsPdf
                                    doc.mimeType.startsWith("image/") -> Icons.Outlined.Image
                                    else -> Icons.Outlined.Description
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${subj?.name ?: "General"} • ${doc.category.replace('_', ' ')} • ${sizeKb} KB • ${DateTimeUtils.formatShortDate(doc.importedAtMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.updateDocument(doc.copy(isFavorite = !doc.isFavorite)) }) {
                                Icon(
                                    if (doc.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "Favorite document",
                                    tint = if (doc.isFavorite) Color(0xFFD49A3A) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { renamingDoc = doc }) { Text("Rename") }
                            TextButton(onClick = {
                                doc.localFilePath?.let { path ->
                                    val f = File(path)
                                    if (f.exists()) viewModel.backupManager.shareFile(f, doc.mimeType, "Share ${doc.title}")
                                }
                            }) { Text("Share") }
                            TextButton(onClick = { deletingDoc = doc }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    renamingDoc?.let { doc ->
        var newName by remember { mutableStateOf(doc.title) }
        AlertDialog(
            onDismissRequest = { renamingDoc = null },
            title = { Text("Rename Document") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Document Name") }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    if (newName.isNotBlank()) viewModel.updateDocument(doc.copy(title = newName.trim()))
                    renamingDoc = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renamingDoc = null }) { Text("Cancel") } }
        )
    }

    deletingDoc?.let { doc ->
        ConfirmDialog(
            title = "Delete Document?",
            message = "Delete '${doc.title}' from your local StudyMate library?",
            onConfirm = { viewModel.deleteDocument(doc); deletingDoc = null },
            onDismiss = { deletingDoc = null }
        )
    }
}

@Composable
fun PdfViewerScreen(
    documentId: Long,
    viewModel: StudyMateViewModel,
    onBack: () -> Unit
) {
    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val doc = documents.firstOrNull { it.id == documentId }

    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val isPdf = doc?.mimeType == "application/pdf"

    DisposableEffect(doc?.localFilePath, pageIndex) {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        if (doc != null && isPdf && doc.localFilePath != null) {
            runCatching {
                val file = File(doc.localFilePath)
                if (!file.exists()) error("Local PDF file not found.")
                pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = PdfRenderer(pfd!!)
                pageCount = renderer!!.pageCount
                val safeIdx = pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                if (pageCount > 0) {
                    val page = renderer!!.openPage(safeIdx)
                    val bmp = Bitmap.createBitmap(
                        (page.width * 2).coerceAtMost(2048),
                        (page.height * 2).coerceAtMost(2800),
                        Bitmap.Config.ARGB_8888
                    )
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    currentBitmap = bmp
                    errorMsg = null
                }
            }.onFailure {
                errorMsg = "Could not render PDF: ${it.message}"
            }
        }
        onDispose {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    Scaffold(
        topBar = {
            StudyMateTopBar(
                title = doc?.title ?: "Document Viewer",
                subtitle = if (isPdf && pageCount > 0) "Page ${pageIndex + 1} of $pageCount (Read-only PDF viewer)" else "Offline viewer",
                onBack = onBack
            )
        },
        bottomBar = {
            if (isPdf && pageCount > 1) {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) { Text("Previous") }
                        Text("Page ${pageIndex + 1} / $pageCount", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(onClick = { if (pageIndex < pageCount - 1) pageIndex++ }, enabled = pageIndex < pageCount - 1) { Text("Next") }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                doc == null -> Text("Document not found.")
                errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
                isPdf && currentBitmap != null -> {
                    Image(
                        bitmap = currentBitmap!!.asImageBitmap(),
                        contentDescription = "PDF page ${pageIndex + 1}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
                doc.mimeType.startsWith("image/") -> {
                    AsyncImage(
                        model = doc.localFilePath?.let { File(it) } ?: doc.uriString,
                        contentDescription = doc.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
                else -> Text("Open this file using an external viewer.")
            }
        }
    }
}
