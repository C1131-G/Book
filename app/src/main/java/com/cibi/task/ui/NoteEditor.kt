@file:Suppress("ktlint:standard:function-naming")
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.cibi.task.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.text.Editable
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.URLSpan
import android.widget.EditText
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cibi.task.CnotApplication
import com.cibi.task.data.Book
import com.cibi.task.data.Chapter
import com.cibi.task.data.Connection
import com.cibi.task.data.GraphNode
import com.cibi.task.data.Note
import com.cibi.task.data.Photo
import com.cibi.task.data.ReadingSession
import com.cibi.task.data.node
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun NoteEditor(
    app: CnotApplication,
    note: Note,
    photos: List<Photo>,
    notes: List<Note>,
    books: List<Book>,
    chapters: List<Chapter>,
    sessions: List<ReadingSession>,
    nodes: List<GraphNode>,
    connections: List<Connection>,
    onClose: () -> Unit,
    onOpen: (GraphNode) -> Unit,
    onOpenSession: (ReadingSession) -> Unit,
) {
    DisposableEffect(note.id) {
        onDispose {
            app.notes.stopEditing(note.id)
            app.scheduleSync()
        }
    }
    var title by remember(note.id) { mutableStateOf(note.title) }
    var body by remember(note.id) { mutableStateOf(note.body) }
    var group by remember(note.id) { mutableStateOf(note.groupName) }
    var tags by remember(note.id) { mutableStateOf(note.tags) }
    var editText by remember { mutableStateOf<EditText?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var linkDialog by remember { mutableStateOf(false) }
    var details by remember(note.id) { mutableStateOf(false) }
    var link by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    suspend fun save() {
        app.notes.save(note, title, body, group, tags)
        app.scheduleSync()
    }
    LaunchedEffect(title, body, group, tags) {
        delay(500)
        save()
    }
    val pickPhoto =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        save()
                        app.notes.addPhoto(note.ownerId, note.id, uri)
                        app.scheduleSync()
                    } catch (
                        e: Exception,
                    ) {
                        error = e.message ?: "Couldn't add photo."
                    }
                }
            }
        }
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val hintColor = Apple.colors.tertiaryLabel.toArgb()

    fun finish() {
        scope.launch {
            save()
            onClose()
        }
    }
    Dialog(
        onDismissRequest = { finish() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = Apple.colors.groupedBackground) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Apple.gutter),
            ) {
                SheetTitle(if (note.dailyDate != null) "Daily page" else "Note") { finish() }
                Spacer(Modifier.height(8.dp))
                InsetGroup {
                    TextField(
                        title,
                        { title = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Title", style = MaterialTheme.typography.headlineSmall) },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        colors = transparentFieldColors(),
                    )
                    CellDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        TextButton(onClick = { editText?.let { applySpan(it, StyleSpan(Typeface.BOLD)) } }) { Text("Bold") }
                        TextButton(onClick = {
                            editText?.let {
                                applySpan(it, RelativeSizeSpan(1.4f))
                                applySpan(it, StyleSpan(Typeface.BOLD))
                            }
                        }) { Text("Heading") }
                        TextButton(
                            onClick = { editText?.text?.insert(editText?.selectionStart?.coerceAtLeast(0) ?: 0, "\n• ") },
                        ) { Text("List") }
                        TextButton(onClick = {
                            val field = editText
                            if (field == null || field.selectionStart == field.selectionEnd) {
                                error = "Select some text before adding a link."
                            } else {
                                error = null
                                linkDialog = true
                            }
                        }) { Text("Link") }
                    }
                    CellDivider()
                    AndroidView(factory = { viewContext ->
                        EditText(viewContext).apply {
                            minLines = 14
                            textSize = 17f
                            setLineSpacing(0f, 1.3f)
                            gravity = android.view.Gravity.TOP
                            hint = "Write anything…"
                            background = null
                            setTextColor(textColor)
                            setHintTextColor(hintColor)
                            setText(decodeNoteText(note.body))
                            addTextChangedListener(
                                object : TextWatcher {
                                    override fun beforeTextChanged(
                                        s: CharSequence?,
                                        start: Int,
                                        count: Int,
                                        after: Int,
                                    ) {}

                                    override fun onTextChanged(
                                        s: CharSequence?,
                                        start: Int,
                                        before: Int,
                                        count: Int,
                                    ) {}

                                    override fun afterTextChanged(s: Editable?) {
                                        if (s != null) body = encodeNoteText(s)
                                    }
                                },
                            )
                            editText = this
                        }
                    }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
                    CellDivider()
                    TextButton(onClick = {
                        val edit = editText
                        val at = edit?.selectionStart?.coerceAtLeast(0) ?: 0
                        val url =
                            edit
                                ?.text
                                ?.getSpans(at, at, URLSpan::class.java)
                                ?.firstOrNull()
                                ?.url
                        if (url == null) {
                            error = "Place the cursor in a link first."
                        } else {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            } catch (
                                _: Exception,
                            ) {
                                error = "Couldn't open that link."
                            }
                        }
                    }) { Text("Open selected link") }
                }
                SectionFooter("Select text to apply formatting.")
                error?.let { Text(it, color = Apple.colors.red) }
                Spacer(Modifier.height(12.dp))
                InsetGroup {
                    CellRow(onClick = { details = !details }) {
                        Text("Details", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(
                            "Group, tags, links, photos",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Apple.colors.secondaryLabel,
                        )
                        Icon(
                            if (details) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (details) "Hide details" else "Show details",
                            tint = Apple.colors.tertiaryLabel,
                        )
                    }
                }
                if (details) {
                    Spacer(Modifier.height(12.dp))
                    FieldGroup {
                        AppleTextField(
                            group,
                            { group = it },
                            label = { Text("Group (optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        AppleTextField(
                            tags,
                            { tags = it },
                            label = { Text("Tags, separated by commas") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                    }
                    note.dailyDate?.let { date ->
                        DailyActivitySection(
                            date,
                            note.id,
                            notes,
                            books,
                            chapters,
                            sessions,
                            onOpen = { node ->
                                scope.launch {
                                    save()
                                    onOpen(node)
                                }
                            },
                            onOpenSession = { session ->
                                scope.launch {
                                    save()
                                    onOpenSession(session)
                                }
                            },
                        )
                    }
                    ConnectionsSection(app, note.ownerId, note.copy(title = title).node(), nodes, connections, {
                        save()
                        true
                    }, onOpen)
                    SectionHeader("Photos")
                    InsetGroup { ActionCell("Add photo", { pickPhoto.launch("image/*") }) }
                    photos.forEach { photo ->
                        val file = app.notes.photoFile(photo)
                        val bitmap = remember(photo.id, file.exists()) { if (file.exists()) decodeThumbnail(file.absolutePath) else null }
                        if (bitmap !=
                            null
                        ) {
                            Image(
                                bitmap.asImageBitmap(),
                                contentDescription = "Photo attached to note",
                                modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp),
                            )
                        } else {
                            Text("Photo is waiting to download.")
                        }
                    }
                    TrashAction("note") {
                        save()
                        app.trash.setDeleted(note.ownerId, "note", note.id, true)
                        app.scheduleSync()
                        onClose()
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
    if (linkDialog) {
        AlertDialog(
            onDismissRequest = { linkDialog = false },
            title = { Text("Add link") },
            text = {
                Column {
                    AppleTextField(link, { link = it }, label = { Text("https://…") }, singleLine = true)
                    error?.let { Text(it, color = Apple.colors.red) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = runCatching { Uri.parse(link.trim()) }.getOrNull()
                    if (parsed?.scheme !in listOf("http", "https") ||
                        parsed?.host.isNullOrBlank()
                    ) {
                        error = "Enter a valid web address starting with https://."
                    } else {
                        editText?.let { applySpan(it, URLSpan(link.trim())) }
                        linkDialog = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { linkDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun transparentFieldColors() =
    TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        unfocusedPlaceholderColor = Apple.colors.tertiaryLabel,
    )

private fun applySpan(
    edit: EditText,
    span: Any,
) {
    val start = edit.selectionStart.coerceAtLeast(0)
    val end = edit.selectionEnd.coerceAtLeast(0)
    if (start != end) {
        edit.text.setSpan(span, minOf(start, end), maxOf(start, end), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        edit.text = edit.text
        edit.setSelection(end)
    }
}

internal fun decodeThumbnail(path: String): android.graphics.Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, options)
    var sample = 1
    while (options.outWidth / sample > 1024 || options.outHeight / sample > 1024) sample *= 2
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
}
