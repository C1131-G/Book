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
                graph.sync(owner)
                assertEquals(0, repo.pending(owner))
                assertFalse(first.notes().note(owner, note.id)!!.dirty)
                assertTrueDelete(repo.photoFile(photo))
                val restored = NotesRepository(context, second, client)
                restored.sync(owner)
                val restoredNote = restored.notes(owner).first().single { it.id == note.id }
                assertEquals("Personal thought", restoredNote.body)
                val restoredPhoto = restored.photos(owner).first().single { it.id == photo.id }
                assertArrayEquals(bytes, restored.photoFile(restoredPhoto).readBytes())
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
                val edge = restoredGraph.connections(owner).first().single { it.other(note.node()) == topic.node().key }
                assertEquals(note.node().key, edge.other(topic.node()))
                restoredGraph.setConnection(owner, note.node(), topic.node(), false)
                restoredGraph.sync(owner)
                graph.sync(owner)
                assertTrue(graph.connections(owner).first().none { it.other(note.node()) == topic.node().key })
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
