@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.cibi.task.CnotApplication
import com.cibi.task.data.Book
import com.cibi.task.data.GraphNode
import com.cibi.task.data.Note
import com.cibi.task.data.ReadingSession
import com.cibi.task.data.Topic
import com.cibi.task.data.node
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

@Composable
fun CnotHome(
    app: CnotApplication,
    owner: String,
    onSignOut: () -> Unit,
    message: String?,
) {
    val scope = rememberCoroutineScope()
    val notes by app.notes.notes(owner).collectAsState(initial = emptyList())
    val photos by app.notes.photos(owner).collectAsState(initial = emptyList())
    val topics by app.graph.topics(owner).collectAsState(initial = emptyList())
    val connections by app.graph.connections(owner).collectAsState(initial = emptyList())
    val pendingNotes by app.notes.pendingChanges(owner).collectAsState(initial = 0)
    val pendingGraph by app.graph.pending(owner).collectAsState(initial = 0)
    val books by app.books.books(owner).collectAsState(initial = emptyList())
    val chapters by app.books.chapters(owner).collectAsState(initial = emptyList())
    val sessions by app.books.sessions(owner).collectAsState(initial = emptyList())
    val covers by app.books.covers(owner).collectAsState(initial = emptyList())
    val pendingTrash by app.trash.pending(owner).collectAsState(initial = 0)
    val pendingBooks by app.books.pending(owner).collectAsState(initial = 0)
    val nodes = notes.map { it.node() } + topics.map { it.node() } + books.map { it.node() }
    val work by remember(
        app,
    ) { WorkManager.getInstance(app).getWorkInfosForUniqueWorkFlow("cnot-sync") }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<Note?>(null) }
    var editingTopic by remember { mutableStateOf<Topic?>(null) }
    var editingBook by remember { mutableStateOf<Book?>(null) }
    var requestedSession by remember { mutableStateOf<ReadingSession?>(null) }
    var shelfOpen by remember { mutableStateOf(false) }
    var graphOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var trashOpen by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    fun openNote(note: Note) {
        app.notes.startEditing(note.id)
        editing = note
    }

    fun openDaily(date: String) {
        scope.launch {
            try {
                openNote(app.notes.daily(owner, date))
                app.scheduleSync()
            } catch (e: Exception) {
                notice = e.message ?: "Could not open daily page."
            }
        }
    }

    fun openTopic(topic: Topic) {
        app.graph.startEditing(topic.id)
        editingTopic = topic
    }

    fun openBook(
        book: Book,
        session: ReadingSession? = null,
    ) {
        app.books.startEditing(book.id)
        requestedSession = session
        editingBook = book
    }

    fun openNode(node: GraphNode) {
        editing = null
        editingTopic = null
        editingBook = null
        graphOpen = false
        searchOpen = false
        shelfOpen = false
        when (node.type) {
            "note" -> notes.firstOrNull { it.id == node.id }?.let { openNote(it) }
            "topic" -> topics.firstOrNull { it.id == node.id }?.let { openTopic(it) }
            "book" -> books.firstOrNull { it.id == node.id }?.let { openBook(it) }
        }
    }

    fun openSession(session: ReadingSession) {
        editing = null
        editingTopic = null
        editingBook = null
        shelfOpen = false
        books.firstOrNull { it.id == session.bookId }?.let { openBook(it, session) }
    }
    val filtered =
        notes.filter {
            (selectedGroup == null || it.groupName == selectedGroup) &&
                (selectedTag == null || it.tags.split(',').any { tag -> tag.trim().equals(selectedTag, true) })
        }
    val pending = pendingNotes + pendingGraph + pendingBooks + pendingTrash
    if (trashOpen) {
        TrashScreen(app, owner) { trashOpen = false }
    } else if (graphOpen) {
        GraphScreen(nodes, connections, { graphOpen = false }, ::openNode)
    } else if (searchOpen) {
        SearchScreen(notes, topics, { searchOpen = false }, ::openNode, books, chapters)
    } else if (shelfOpen) {
        BookshelfScreen(
            books,
            { shelfOpen = false },
            { openBook(Book(UUID.randomUUID().toString(), owner, "", updatedAt = System.currentTimeMillis())) },
            { openBook(it) },
        )
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Apple.gutter)) {
            Spacer(Modifier.height(28.dp))
            LargeTitle(
                if (settings) "Settings" else "Cnot",
                if (settings) "Your space, your records." else "A place for everything on your mind.",
            )
            (notice ?: message)?.let { SectionFooter(it) }
            if (settings) {
                SectionHeader("Your data")
                InsetGroup {
                    CellRow {
                        val state = work.lastOrNull()?.state
                        Text(
                            when {
                                state == WorkInfo.State.RUNNING -> "Syncing…"
                                pending > 0 -> "$pending change(s) waiting to sync"
                                state == WorkInfo.State.ENQUEUED -> "Waiting to sync"
                                state == WorkInfo.State.FAILED -> "Sync failed. Tap Sync now to retry."
                                state == WorkInfo.State.SUCCEEDED -> "Synced"
                                else -> "Sync status unavailable"
                            },
                        )
                    }
                    CellDivider()
                    ActionCell("Sync now", {
                        app.scheduleSync()
                        notice = "Sync queued. Your changes stay on this phone until uploaded."
                    })
                    CellDivider()
                    CellRow {
                        Text(
                            "Cloud: " +
                                com.cibi.task.BuildConfig.SUPABASE_URL
                                    .substringAfter("://")
                                    .substringBefore('.'),
                        )
                    }
                }
                SectionHeader("Data management")
                InsetGroup { ActionCell("Trash", { trashOpen = true }) }
                BackupSettings(app, owner)
                DeleteAllCnotSettings(app, owner)
                AppUpdateSection()
                SectionHeader("Account")
                InsetGroup { ActionCell("Sign out", onSignOut) }
                SectionFooter("Cnot uses your existing account and keeps its own notes and photos.")
            } else {
                SectionHeader("Capture")
                InsetGroup {
                    ActionCell("New note", { openNote(Note(UUID.randomUUID().toString(), owner, updatedAt = System.currentTimeMillis())) })
                    CellDivider()
                    ActionCell("Today's page", {
                        openDaily(LocalDate.now().toString())
                    })
                    CellDivider()
                    ActionCell("Choose a day", {
                        val today = LocalDate.now()
                        DatePickerDialog(context, { _, year, month, day ->
                            openDaily(LocalDate.of(year, month + 1, day).toString())
                        }, today.year, today.monthValue - 1, today.dayOfMonth).show()
                    })
                }
                SectionHeader("Explore")
                InsetGroup {
                    ActionCell("Search", { searchOpen = true })
                    CellDivider()
                    ActionCell("Your graph", { graphOpen = true })
                    CellDivider()
                    ActionCell("Bookshelf", { shelfOpen = true })
                    CellDivider()
                    ActionCell(
                        "New topic",
                        { openTopic(Topic(UUID.randomUUID().toString(), owner, "", updatedAt = System.currentTimeMillis())) },
                    )
                }
                val groups =
                    (notes.map { it.groupName } + topics.map { it.groupName })
                        .filter { it.isNotBlank() }
                        .distinct()
                        .sorted()
                if (groups.isNotEmpty()) {
                    SectionHeader("Groups")
                    InsetGroup {
                        ActionCell(if (selectedGroup == null) "All notes ✓" else "All notes", { selectedGroup = null })
                        groups.forEach { group ->
                            CellDivider()
                            ActionCell(
                                if (selectedGroup ==
                                    group
                                ) {
                                    "$group ✓"
                                } else {
                                    group
                                },
                                { selectedGroup = group },
                            )
                        }
                    }
                }
                val allTags =
                    notes
                        .flatMap { it.tags.split(',') }
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .sorted()
                if (allTags.isNotEmpty()) {
                    SectionHeader("Tags")
                    InsetGroup {
                        ActionCell(if (selectedTag == null) "All tags ✓" else "All tags", { selectedTag = null })
                        allTags.forEach { tag ->
                            CellDivider()
                            ActionCell(if (selectedTag == tag) "$tag ✓" else tag, { selectedTag = tag })
                        }
                    }
                }
                val visibleTopics = topics.filter { selectedGroup == null || it.groupName == selectedGroup }
                if (visibleTopics.isNotEmpty()) {
                    SectionHeader("Topics")
                    InsetGroup {
                        visibleTopics.forEachIndexed { index, topic ->
                            if (index > 0) CellDivider()
                            CellRow(onClick = { openTopic(topic) }) { Text(topic.title) }
                        }
                    }
                }
                SectionHeader(selectedGroup ?: "Your notes")
                if (filtered.isEmpty()) {
                    SectionFooter("Your notes will appear here.")
                } else {
                    InsetGroup {
                        filtered.forEachIndexed { index, note ->
                            if (index > 0) CellDivider()
                            CellRow(onClick = { openNote(note) }) {
                                Column {
                                    Text(note.title.ifBlank { note.dailyDate ?: "Untitled note" })
                                    val details =
                                        listOfNotNull(
                                            note.groupName.takeIf { it.isNotBlank() },
                                            note.tags.takeIf { it.isNotBlank() },
                                        ).joinToString(" · ")
                                    if (details.isNotBlank()) {
                                        Text(
                                            details,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Apple.colors.secondaryLabel,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            TextButton(onClick = { settings = !settings }) { Text(if (settings) "Home" else "Settings") }
            Spacer(Modifier.height(30.dp))
        }
    }
    editing?.let { note ->
        key(note.id) {
            NoteEditor(
                app,
                note,
                photos.filter { it.noteId == note.id },
                notes,
                books,
                chapters,
                sessions,
                nodes,
                connections,
                onClose = { editing = null },
                onOpen = ::openNode,
                onOpenSession = ::openSession,
            )
        }
    }
    editingBook?.let { book ->
        key(book.id) {
            BookEditor(
                app,
                book,
                chapters.filter { it.bookId == book.id },
                sessions.filter { it.bookId == book.id },
                covers.filter { it.bookId == book.id },
                nodes,
                connections,
                requestedSession,
                onClose = {
                    editingBook = null
                    requestedSession = null
                },
                onOpen = ::openNode,
            )
        }
    }
    editingTopic?.let { topic ->
        key(topic.id) {
            TopicEditor(app, topic, nodes, connections, onClose = { editingTopic = null }, onOpen = ::openNode)
        }
    }
}
