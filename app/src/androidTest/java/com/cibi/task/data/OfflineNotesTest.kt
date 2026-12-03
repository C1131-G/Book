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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineNotesTest {
    private lateinit var db: CnotDatabase
    private lateinit var repository: NotesRepository
    private val owner = "c3f0f191-f16d-41c7-9622-bfe0c6f8d888"

    @Before fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, CnotDatabase::class.java).build()
        val client =
            createSupabaseClient("https://example.supabase.co", "test-key") {
                install(Postgrest)
                install(Storage)
            }
        repository = NotesRepository(context, db, client)
    }

    @After fun close() = db.close()

    @Test fun notesAreStoredOfflineAndScopedToOwner() =
        runBlocking {
            val note = Note("c6002665-972b-40ad-8521-4028f1191211", owner, updatedAt = 1)
            repository.save(note, "My idea", "<b>Remember this</b>", "Personal", "ideas, dreams")
            val saved = repository.notes(owner).first().single()
            assertEquals("My idea", saved.title)
            assertEquals("<b>Remember this</b>", saved.body)
            assertTrue(saved.dirty)
            assertEquals(1, repository.pending(owner))
            assertTrue(repository.notes("another-owner").first().isEmpty())
        }

    @Test fun oneDailyPagePerOwnerAndDate() =
        runBlocking {
            val first = repository.daily(owner, "2026-12-03")
            repository.save(first, "Today", "words", "", "")
            val second = repository.daily(owner, "2026-12-03")
            assertEquals(first.id, second.id)
            assertEquals("words", second.body)
            assertNotEquals(first.id, repository.daily(owner, "2026-12-04").id)
            assertNotEquals(first.id, repository.daily("another-owner", "2026-12-03").id)
        }

    @Test fun syncingOldRevisionCannotClearNewerEdit() =
        runBlocking {
            val original = Note("c6002665-972b-40ad-8521-4028f1191212", owner, updatedAt = 1)
            repository.save(original, "First", "", "", "")
            val first = db.notes().note(owner, original.id)!!
            repository.save(first, "Newer", "", "", "")
            db.notes().markNoteSynced(owner, first.id, first.revision, first.updatedAt)
            assertTrue(db.notes().note(owner, first.id)!!.dirty)
            assertEquals(first.updatedAt, db.notes().note(owner, first.id)!!.baseUpdatedAt)
            assertEquals("Newer", db.notes().note(owner, first.id)!!.title)
        }
}
