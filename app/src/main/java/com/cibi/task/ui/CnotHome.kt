@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import java.util.UUID

private const val NOTES = 0
private const val SEARCH = 1
private const val BOOKS = 2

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
    var graphOpen by remember { mutableStateOf(false) }
    var trashOpen by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(NOTES) }
    var notice by remember { mutableStateOf<String?>(null) }
    val stateHolder = rememberSaveableStateHolder()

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
        books.firstOrNull { it.id == session.bookId }?.let { openBook(it, session) }
    }
    val pending = pendingNotes + pendingGraph + pendingBooks + pendingTrash
    val newNote = { openNote(Note(UUID.randomUUID().toString(), owner, updatedAt = System.currentTimeMillis())) }
    val newTopic = { openTopic(Topic(UUID.randomUUID().toString(), owner, "", updatedAt = System.currentTimeMillis())) }
    val newBook = { openBook(Book(UUID.randomUUID().toString(), owner, "", updatedAt = System.currentTimeMillis())) }
    val titles = listOf("Notes", "Search", "Books", "Settings")
    val icons =
        listOf(
            Icons.Rounded.Description,
            Icons.Rounded.Search,
            Icons.AutoMirrored.Rounded.MenuBook,
            Icons.Rounded.Settings,
        )
    // Pushed pages (trash, graph) cover the tabs; Back returns to where they were opened.
    BackHandler(enabled = trashOpen || graphOpen || tab != NOTES) {
        when {
            trashOpen -> trashOpen = false
            graphOpen -> graphOpen = false
            else -> tab = NOTES
        }
    }
    Scaffold { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (trashOpen) {
                TrashScreen(app, owner) { trashOpen = false }
            } else if (graphOpen) {
                GraphScreen(nodes, connections, { graphOpen = false }, ::openNode)
            } else {
                // Content scrolls beneath the floating tab bar.
                CompositionLocalProvider(LocalBottomBarInset provides 84.dp) {
                    stateHolder.SaveableStateProvider(tab) {
                        when (tab) {
                            NOTES ->
                                NotesScreen(
                                    notes,
                                    topics,
                                    notice ?: message,
                                    newNote,
                                    ::openNote,
                                    ::openDaily,
                                    newTopic,
                                    ::openTopic,
                                ) { graphOpen = true }
                            SEARCH -> SearchScreen(notes, topics, ::openNode, books, chapters)
                            BOOKS -> BookshelfScreen(books, chapters, covers, app.books::coverFile, newBook) { openBook(it) }
                            else ->
                                SettingsScreen(
                                    app,
                                    owner,
                                    status = syncStatus(work.lastOrNull()?.state, pending),
                                    message = notice ?: message,
                                    onSync = {
                                        app.scheduleSync()
                                        notice = "Sync queued. Your changes stay on this phone until uploaded."
                                    },
                                    onTrash = { trashOpen = true },
                                    onSignOut = onSignOut,
                                )
                        }
                    }
                }
                GlassTabBar(
                    titles = titles,
                    icons = icons,
                    selected = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp, vertical = 10.dp).fillMaxWidth(),
                )
            }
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

private fun syncStatus(
    state: WorkInfo.State?,
    pending: Int,
): String =
    when {
        state == WorkInfo.State.RUNNING -> "Syncing…"
        pending > 0 -> "$pending change(s) waiting to sync"
        state == WorkInfo.State.ENQUEUED -> "Waiting to sync"
        state == WorkInfo.State.FAILED -> "Sync failed. Tap Sync now to retry."
        state == WorkInfo.State.SUCCEEDED -> "Synced"
        else -> "Sync status unavailable"
    }
