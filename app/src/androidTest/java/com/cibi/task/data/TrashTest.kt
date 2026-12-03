package com.cibi.task.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class TrashTest {
    @Test fun restoreAndRetentionWorkOfflineAndStayOwnerScoped() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db = Room.inMemoryDatabaseBuilder(context, CnotDatabase::class.java).build()
            val client =
                createSupabaseClient("https://example.supabase.co", "test-key") {
                    install(Postgrest)
                    install(Storage)
                }
            val trash = TrashRepository(context, db, client)
            val owner = UUID.randomUUID().toString()
            val note = Note(UUID.randomUUID().toString(), owner, title = "Note", updatedAt = 1)
            val book = Book(UUID.randomUUID().toString(), owner, title = "Book", updatedAt = 1)
            val topic = Topic(UUID.randomUUID().toString(), owner, "Topic", updatedAt = 1)
            try {
                db.notes().save(note)
                db.notes().markNoteSynced(owner, note.id, note.revision, note.updatedAt)
                db.books().saveBook(book)
                db.graph().saveTopic(topic)
                trash.setDeleted(owner, "note", note.id, true)
                trash.setDeleted(owner, "book", book.id, true)
                trash.setDeleted(owner, "topic", topic.id, true)
                assertEquals(1, db.notes().observePending(owner).first())
                assertEquals(1, trash.notes(owner).first().size)
                assertEquals(1, trash.books(owner).first().size)
                assertTrue(trash.notes("other").first().isEmpty())
                trash.setDeleted(owner, "note", note.id, false)
                assertFalse(db.notes().note(owner, note.id)!!.deleted)
                val now = System.currentTimeMillis()
                trash.enqueueExpired(owner, now + 29L * 24 * 60 * 60 * 1000)
                assertEquals(0, db.trash().pending(owner))
                trash.enqueueExpired(owner, now + 31L * 24 * 60 * 60 * 1000)
                assertEquals(2, db.trash().pending(owner))
                assertTrue(trash.books(owner).first().isEmpty())
                assertTrue(db.notes().note(owner, note.id) != null)
            } finally {
                db.close()
            }
        }

    @Test fun deletingAllQueuesOnlyTheSelectedOwnersData() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db = Room.inMemoryDatabaseBuilder(context, CnotDatabase::class.java).build()
            val client =
                createSupabaseClient("https://example.supabase.co", "test-key") {
                    install(Postgrest)
                    install(Storage)
                }
            val trash = TrashRepository(context, db, client)
            val first = Note(UUID.randomUUID().toString(), "first", title = "Delete", updatedAt = 1)
            val second = Note(UUID.randomUUID().toString(), "second", title = "Keep", updatedAt = 1)
            try {
                db.notes().save(first)
                db.notes().save(second)
                trash.enqueueAll("first")
                assertEquals(1, db.trash().pending("first"))
                assertTrue(db.notes().note("first", first.id)!!.deleted)
                assertFalse(db.notes().note("second", second.id)!!.deleted)
                assertEquals(0, db.trash().pending("second"))
            } finally {
                db.close()
            }
        }
}
