@file:Suppress("ktlint:standard:function-naming")
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.cibi.task.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.cibi.task.CnotApplication
import com.cibi.task.data.Book
import com.cibi.task.data.BookCover
import com.cibi.task.data.Chapter
import com.cibi.task.data.Connection
import com.cibi.task.data.GraphNode
import com.cibi.task.data.ReadingSession
import com.cibi.task.data.node
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

@Composable
internal fun BookEditor(
    app: CnotApplication,
    book: Book,
    chapters: List<Chapter>,
    sessions: List<ReadingSession>,
    covers: List<BookCover>,
    nodes: List<GraphNode>,
    connections: List<Connection>,
    initialSession: ReadingSession?,
    onClose: () -> Unit,
    onOpen: (GraphNode) -> Unit,
) {
    DisposableEffect(book.id) {
        onDispose {
            app.books.stopEditing(book.id)
            app.scheduleSync()
        }
    }
    var title by remember(book.id) { mutableStateOf(book.title) }
    var author by remember(book.id) { mutableStateOf(book.author) }
    var description by remember(book.id) { mutableStateOf(book.description) }
    var ownership by remember(book.id) { mutableStateOf(book.ownership) }
    var status by remember(book.id) { mutableStateOf(book.status) }
    var rating by remember(book.id) { mutableStateOf(book.rating) }
    var review by remember(book.id) { mutableStateOf(book.review) }
    var error by remember { mutableStateOf<String?>(null) }
    var chapterEditor by remember { mutableStateOf<Chapter?>(null) }
    var sessionEditor by remember(book.id) { mutableStateOf(initialSession) }
    val scope = rememberCoroutineScope()

    suspend fun save(): Boolean {
        if (title.isBlank()) {
            error = "Enter a book title."
            return false
        }
        app.books.saveBook(book, title, author, description, ownership, status, rating, review)
        app.scheduleSync()
        return true
    }
    LaunchedEffect(title, author, description, ownership, status, rating, review) {
        if (title.isNotBlank()) {
            delay(500)
            save()
        }
    }

    fun finish() {
        scope.launch {
            if (title.isBlank() && book.title.isBlank()) {
                onClose()
            } else if (save()) {
                onClose()
            }
        }
    }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        if (save()) {
                            app.books.addCover(book.ownerId, book.id, uri)
                            app.scheduleSync()
                        }
                    } catch (
                        e: Exception,
                    ) {
                        error = e.message ?: "Couldn't add the cover."
                    }
                }
            }
        }
    val ownerships = listOf("owned" to "Owned", "want_to_buy" to "Want to buy", "other" to "Other")
    val statuses = listOf("unread" to "Unread", "reading" to "Reading", "finished" to "Finished", "paused" to "Paused")
    ModalBottomSheet(onDismissRequest = { finish() }, containerColor = Apple.colors.groupedBackground) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Apple.gutter),
        ) {
            SheetTitle("Book") { finish() }
            Spacer(Modifier.height(12.dp))
            FieldGroup {
                AppleTextField(title, { title = it }, label = { Text("Book title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                AppleTextField(author, { author = it }, label = { Text("Author") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                AppleTextField(
                    description,
                    { description = it },
                    label = { Text("Details (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            SectionHeader("Ownership")
            SegmentedControl(
                ownerships.map { it.second },
                ownerships.indexOfFirst { it.first == ownership }.takeIf { it >= 0 },
                { ownership = ownerships[it].first },
            )
            SectionHeader("Reading status")
            SegmentedControl(
                statuses.map { it.second },
                statuses.indexOfFirst { it.first == status }.takeIf { it >= 0 },
                { status = statuses[it].first },
            )
            SectionHeader("Cover")
            InsetGroup {
                covers.firstOrNull()?.let { cover -> BookCoverImage(app, cover) }
                ActionCell(if (covers.isEmpty()) "Add cover" else "Change cover", { picker.launch("image/*") })
            }
            SectionHeader("Review")
            FieldGroup {
                Row {
                    (1..5).forEach { star ->
                        TextButton(onClick = {
                            rating =
                                if (rating ==
                                    star
                                ) {
                                    null
                                } else {
                                    star
                                }
                        }) { Text(if ((rating ?: 0) >= star) "★" else "☆") }
                    }
                }
                AppleTextField(review, { review = it }, label = { Text("Book review (optional)") }, modifier = Modifier.fillMaxWidth())
            }
            SectionHeader("Chapters")
            InsetGroup {
                chapters.sortedBy { it.position }.forEach { chapter ->
                    CellRow(
                        onClick = { chapterEditor = chapter },
                    ) { Text("${chapter.title} · ${if (chapter.isRead) "Read" else "Unread"}") }
                    CellDivider()
                }
                ActionCell("Add chapter", {
                    scope.launch {
                        if (save()) {
                            chapterEditor =
                                Chapter(
                                    UUID.randomUUID().toString(),
                                    book.ownerId,
                                    book.id,
                                    "",
                                    position =
                                        (chapters.maxOfOrNull { it.position } ?: 0) + 1,
                                    updatedAt = System.currentTimeMillis(),
                                )
                        }
                    }
                })
            }
            if (sessions.isNotEmpty()) {
                SectionHeader("Reading history")
                InsetGroup {
                    sessions.forEachIndexed { index, session ->
                        if (index > 0) CellDivider()
                        val chapterTitle = chapters.firstOrNull { it.id == session.chapterId }?.title ?: "Chapter"
                        CellRow(onClick = { sessionEditor = session }) { Text("${session.readDate} · $chapterTitle") }
                    }
                }
            }
            ConnectionsSection(app, book.ownerId, book.copy(title = title).node(), nodes, connections, ::save, onOpen)
            error?.let { Text(it, color = Apple.colors.red) }
            TrashAction("book") {
                if (!save()) return@TrashAction
                app.trash.setDeleted(book.ownerId, "book", book.id, true)
                app.scheduleSync()
                onClose()
            }
            Spacer(Modifier.height(30.dp))
        }
    }
    chapterEditor?.let { chapter ->
        ChapterEditor(app, chapter, onClose = { chapterEditor = null }, onLog = {
            chapterEditor = null
            sessionEditor =
                ReadingSession(
                    UUID.randomUUID().toString(),
                    book.ownerId,
                    book.id,
                    chapter.id,
                    LocalDate.now().toString(),
                    updatedAt = System.currentTimeMillis(),
                )
        })
    }
    sessionEditor?.let { session ->
        ReadingSessionEditor(
            app,
            session,
            chapters.firstOrNull { it.id == session.chapterId }?.title ?: "Chapter",
            onClose = { sessionEditor = null },
        )
    }
}

@Composable
private fun BookCoverImage(
    app: CnotApplication,
    cover: BookCover,
) {
    val file = app.books.coverFile(cover)
    val bitmap =
        remember(cover.id, file.exists()) {
            if (!file.exists()) {
                null
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) sample *= 2
                BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }
    if (bitmap ==
        null
    ) {
        Text("Cover is waiting to download.")
    } else {
        Image(bitmap.asImageBitmap(), contentDescription = "Book cover", modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp))
    }
}
