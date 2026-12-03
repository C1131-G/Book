package com.cibi.task.data

import android.content.Context
import androidx.core.content.FileProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cibi.task.CnotApplication
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CloudSyncTest {
    @Test
    fun restoresNoteAndPhotoOnFreshStorage() =
        runBlocking {
            val args = InstrumentationRegistry.getArguments()
            val email = args.getString("cnot_test_email").orEmpty()
            val password = args.getString("cnot_test_password").orEmpty()
            assumeTrue("Temporary integration account not configured", email.isNotBlank() && password.isNotBlank())
            val context = ApplicationProvider.getApplicationContext<Context>()
            val app = context as CnotApplication
            val client = requireNotNull(app.client)
            client.auth.signInWith(Email) {
                this.email = email
                this.password = password
            }
            val owner = requireNotNull(client.auth.currentUserOrNull()).id
            val first = Room.inMemoryDatabaseBuilder(context, CnotDatabase::class.java).build()
            val second = Room.inMemoryDatabaseBuilder(context, CnotDatabase::class.java).build()
            try {
                val repo = NotesRepository(context, first, client)
                val note = Note(UUID.randomUUID().toString(), owner, updatedAt = System.currentTimeMillis())
                repo.save(note, "Offline note", "Personal thought", "Ideas", "test")
                val bytes =
                    android.util.Base64.decode(
                        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/a8sAAAAASUVORK5CYII=",
                        android.util.Base64.DEFAULT,
                    )
                val input = File(context.cacheDir, "updates/test-image.png")
                input.parentFile?.mkdirs()
                input.writeBytes(bytes)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", input)
                repo.addPhoto(owner, note.id, uri)
                val photo = repo.photos(owner).first().single()
                repo.sync(owner)
                val graph = GraphRepository(first, client)
                val topic = Topic(UUID.randomUUID().toString(), owner, "Cloud topic", updatedAt = System.currentTimeMillis())
                graph.saveTopic(topic, "Cloud topic", "A saved topic", "Ideas")
                graph.setConnection(owner, note.node(), topic.node(), true)
                val books = BookRepository(context, first, client)
                val book = Book(UUID.randomUUID().toString(), owner, "Offline book", updatedAt = System.currentTimeMillis())
                books.saveBook(book, "Offline book", "Author", "Description", "want_to_buy", "reading", 4, "Review")
                val chapter =
                    Chapter(
                        UUID.randomUUID().toString(),
                        owner,
                        book.id,
                        "Chapter one",
                        position = 0,
                        updatedAt = System.currentTimeMillis(),
                    )
                books.saveChapter(chapter, chapter.title, "Chapter thoughts", false)
                val session =
                    ReadingSession(
                        UUID.randomUUID().toString(),
                        owner,
                        book.id,
                        chapter.id,
                        "2026-12-03",
                        updatedAt = System.currentTimeMillis(),
                    )
                books.saveSession(session, session.readDate, "Reading thoughts")
                books.addCover(owner, book.id, uri)
                val cover = books.covers(owner).first().single()
                books.sync(owner)
                graph.setConnection(owner, book.node(), note.node(), true)
                graph.sync(owner)
                books.saveBook(book, "Offline book", "Author", "Description", "want_to_buy", "reading", null, "")
                books.sync(owner)
                assertEquals(0, repo.pending(owner))
                assertFalse(first.notes().note(owner, note.id)!!.dirty)
                assertTrueDelete(repo.photoFile(photo))
                val restored = NotesRepository(context, second, client)
                restored.sync(owner)
                val restoredNote = restored.notes(owner).first().single { it.id == note.id }
                assertEquals("Personal thought", restoredNote.body)
                val restoredPhoto = restored.photos(owner).first().single { it.id == photo.id }
                assertArrayEquals(bytes, restored.photoFile(restoredPhoto).readBytes())
                assertTrueDelete(books.coverFile(cover))
                val restoredBooks = BookRepository(context, second, client)
                restoredBooks.sync(owner)
                val restoredBook = restoredBooks.books(owner).first().single { it.id == book.id }
                assertEquals("want_to_buy", restoredBook.ownership)
                assertEquals("reading", restoredBook.status)
                assertEquals(null, restoredBook.rating)
                assertEquals("", restoredBook.review)
                assertEquals(
                    "Chapter thoughts",
                    restoredBooks
                        .chapters(owner)
                        .first()
                        .single { it.id == chapter.id }
                        .notes,
                )
                assertTrue(
                    restoredBooks
                        .chapters(owner)
                        .first()
                        .single { it.id == chapter.id }
                        .isRead,
                )
                assertEquals(
                    "Reading thoughts",
                    restoredBooks
                        .sessions(owner)
                        .first()
                        .single { it.id == session.id }
                        .notes,
                )
                assertArrayEquals(
                    bytes,
                    restoredBooks.coverFile(restoredBooks.covers(owner).first().single { it.id == cover.id }).readBytes(),
                )
                val restoredGraph = GraphRepository(second, client)
                restoredGraph.sync(owner)
                assertEquals(
                    "A saved topic",
                    restoredGraph
                        .topics(owner)
                        .first()
                        .single { it.id == topic.id }
                        .description,
                )
                assertTrue(restoredGraph.connections(owner).first().any { it.other(book.node()) == note.node().key })
                val edge = restoredGraph.connections(owner).first().single { it.other(note.node()) == topic.node().key }
                assertEquals(note.node().key, edge.other(topic.node()))
                restoredGraph.setConnection(owner, note.node(), topic.node(), false)
                restoredGraph.sync(owner)
                graph.sync(owner)
                assertTrue(graph.connections(owner).first().none { it.other(note.node()) == topic.node().key })
                val archive =
                    File(context.cacheDir, "updates/cloud-backup.zip").apply {
                        parentFile!!.mkdirs()
                        createNewFile()
                    }
                val archiveUri = FileProvider.getUriForFile(context, "${context.packageName}.updates", archive)
                BackupRepository(context, first).export(owner, archiveUri)
                val trash = TrashRepository(context, first, client)
                trash.setDeleted(owner, "note", note.id, true)
                trash.setDeleted(owner, "book", book.id, true)
                repo.sync(owner)
                books.sync(owner)
                graph.sync(owner)
                restored.sync(owner)
                restoredBooks.sync(owner)
                assertTrue(restored.notes(owner).first().none { it.id == note.id })
                assertTrue(restoredBooks.books(owner).first().none { it.id == book.id })
                val restoredTrash = TrashRepository(context, second, client)
                assertTrue(restoredTrash.notes(owner).first().any { it.id == note.id })
                assertTrue(restoredTrash.books(owner).first().any { it.id == book.id })
                restoredTrash.setDeleted(owner, "note", note.id, false)
                restoredTrash.setDeleted(owner, "book", book.id, false)
                restored.sync(owner)
                restoredBooks.sync(owner)
                restoredGraph.sync(owner)
                assertTrue(restoredGraph.connections(owner).first().any { it.other(book.node()) == note.node().key })
                restoredTrash.setDeleted(owner, "book", book.id, true)
                restoredBooks.sync(owner)
                restoredTrash.permanentlyDelete(owner, "book", book.id)
                restoredTrash.sync(owner)
                assertTrue(client.cnotRows<Book>("cnot_books", owner).none { it.id == book.id })
                assertTrue(client.cnotRows<Chapter>("cnot_chapters", owner).none { it.bookId == book.id })
                assertTrue(client.cnotRows<BookCover>("cnot_book_covers", owner).none { it.bookId == book.id })
                assertTrue(!restoredBooks.coverFile(cover).exists())
                val importedDb = Room.inMemoryDatabaseBuilder(context, CnotDatabase::class.java).build()
                try {
                    BackupRepository(context, importedDb).import(owner, archiveUri)
                    val importedNotes = NotesRepository(context, importedDb, client)
                    val importedBooks = BookRepository(context, importedDb, client)
                    val importedGraph = GraphRepository(importedDb, client)
                    importedNotes.sync(owner)
                    importedBooks.sync(owner)
                    importedGraph.sync(owner)
                    val copy = importedBooks.books(owner).first().single { it.id != book.id }
                    assertEquals(
                        "Chapter thoughts",
                        importedBooks
                            .chapters(owner)
                            .first()
                            .single { it.bookId == copy.id }
                            .notes,
                    )
                    assertTrue(importedGraph.connections(owner).first().any { it.fromId == copy.id || it.toId == copy.id })
                    assertTrue(client.cnotRows<Book>("cnot_books", owner).any { it.id == copy.id })
                    val clear = TrashRepository(context, importedDb, client)
                    clear.enqueueAll(owner)
                    clear.sync(owner)
                    assertTrue(client.cnotRows<RemoteNote>("cnot_notes", owner).isEmpty())
                    assertTrue(client.cnotRows<RemoteTopic>("cnot_topics", owner).isEmpty())
                    assertTrue(client.cnotRows<Book>("cnot_books", owner).isEmpty())
                    assertTrue(client.cnotRows<RemotePhoto>("cnot_photos", owner).isEmpty())
                    assertTrue(client.cnotRows<BookCover>("cnot_book_covers", owner).isEmpty())
                    assertTrue(client.cnotRows<RemoteConnection>("cnot_connections", owner).isEmpty())
                } finally {
                    importedDb.close()
                    archive.delete()
                }
            } finally {
                first.close()
                second.close()
                client.auth.signOut()
            }
        }

    private fun assertTrueDelete(file: File) {
        check(file.delete()) { "Could not remove local photo before restore test" }
    }
}
