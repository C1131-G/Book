package com.cibi.task.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class GraphStorageTest {
    @Test fun migrationPreservesExistingNotesAndPhotos() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val name = "migration-${UUID.randomUUID()}.db"
            val legacy = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
            legacy.execSQL(
                "CREATE TABLE notes (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL, groupName TEXT NOT NULL, tags TEXT NOT NULL, dailyDate TEXT, updatedAt INTEGER NOT NULL, revision INTEGER NOT NULL, baseUpdatedAt INTEGER, dirty INTEGER NOT NULL, deleted INTEGER NOT NULL)",
            )
            legacy.execSQL("CREATE UNIQUE INDEX index_notes_ownerId_dailyDate ON notes(ownerId,dailyDate)")
            legacy.execSQL(
                "CREATE TABLE photos (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, noteId TEXT NOT NULL, mimeType TEXT NOT NULL, path TEXT NOT NULL, updatedAt INTEGER NOT NULL, dirty INTEGER NOT NULL, deleted INTEGER NOT NULL)",
            )
            legacy.execSQL("CREATE INDEX index_photos_ownerId ON photos(ownerId)")
            legacy.execSQL("CREATE INDEX index_photos_noteId ON photos(noteId)")
            legacy.execSQL("INSERT INTO notes VALUES ('note','owner','Saved','text','','',NULL,1,1,NULL,1,0)")
            legacy.execSQL("INSERT INTO photos VALUES ('photo','owner','note','image/png','owner/note/photo',1,1,0)")
            legacy.version = 1
            legacy.close()
            val db =
                Room
                    .databaseBuilder(
                        context,
                        CnotDatabase::class.java,
                        name,
                    ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
            try {
                assertEquals("Saved", db.notes().note("owner", "note")!!.title)
                assertEquals(1L, db.notes().note("owner", "note")!!.createdAt)
                assertNotNull(db.notes().photo("owner", "photo"))
                assertTrue(
                    db
                        .graph()
                        .observeTopics("owner")
                        .first()
                        .isEmpty(),
                )
            } finally {
                db.close()
                context.deleteDatabase(name)
            }
        }

    @Test fun connectionsAreBidirectionalAndCanBeRemovedOffline() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db = Room.inMemoryDatabaseBuilder(context, CnotDatabase::class.java).build()
            val client = createSupabaseClient("https://example.supabase.co", "test-key") { install(Postgrest) }
            val repo = GraphRepository(db, client)
            try {
                val note = GraphNode("note", UUID.randomUUID().toString(), "Note")
                val topic = GraphNode("topic", UUID.randomUUID().toString(), "Topic")
                repo.setConnection("owner", note, topic, true)
                repo.setConnection("owner", topic, note, true)
                val edge = repo.connections("owner").first().single()
                assertEquals(topic.key, edge.other(note))
                assertEquals(note.key, edge.other(topic))
                assertTrue(edge.dirty)
                assertTrue(repo.connections("other").first().isEmpty())
                db.graph().markConnectionSynced("owner", edge.id, edge.revision, edge.updatedAt)
                assertEquals(0, repo.pending("owner").first())
                repo.setConnection("owner", note, topic, false)
                assertTrue(repo.connections("owner").first().isEmpty())
                assertEquals(1, repo.pending("owner").first())
                repo.setConnection("owner", note, topic, true)
                assertFalse(
                    repo
                        .connections("owner")
                        .first()
                        .single()
                        .deleted,
                )
            } finally {
                db.close()
            }
        }

    @Test fun recoveredNoteKeepsItsConnections() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db = Room.inMemoryDatabaseBuilder(context, CnotDatabase::class.java).build()
            val client = createSupabaseClient("https://example.supabase.co", "test-key") { install(Postgrest) }
            val repo = GraphRepository(db, client)
            try {
                val original = GraphNode("note", UUID.randomUUID().toString(), "Original")
                val topic = GraphNode("topic", UUID.randomUUID().toString(), "Topic")
                val recovered = GraphNode("note", UUID.randomUUID().toString(), "Recovered")
                repo.setConnection("owner", original, topic, true)
                copyConnections(db.graph(), "owner", "note", original.id, recovered.id)
                val edges = repo.connections("owner").first()
                assertEquals(2, edges.size)
                assertTrue(edges.any { it.other(recovered) == topic.key && it.dirty })
                assertTrue(edges.any { it.other(original) == topic.key })
            } finally {
                db.close()
            }
        }
}
