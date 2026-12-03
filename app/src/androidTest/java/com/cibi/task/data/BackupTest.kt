package com.cibi.task.data

import android.content.Context
import androidx.core.content.FileProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class BackupTest {
    @Test fun backupRestoresRelationshipsImagesAndReadingWithoutOverwriting() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val source = Room.inMemoryDatabaseBuilder(context, CnotDatabase::class.java).build()
            val target = Room.inMemoryDatabaseBuilder(context, CnotDatabase::class.java).build()
            val owner = UUID.randomUUID().toString()

            fun id() = UUID.randomUUID().toString()
            val note = Note(id(), owner, "Dream", "**formatted**", dailyDate = "2026-12-03", updatedAt = 1)
            val topic = Topic(id(), owner, "Idea", updatedAt = 2)
            val book = Book(id(), owner, "Book", rating = 4, review = "Great", updatedAt = 3)
            val chapter = Chapter(id(), owner, book.id, "Chapter", "thoughts", 0, updatedAt = 4)
            val session = ReadingSession(id(), owner, book.id, chapter.id, "2026-12-03", "read", updatedAt = 5)
            val photo = Photo(id(), owner, note.id, "image/png", "$owner/${note.id}/image", 6)
            val cover = BookCover(id(), owner, book.id, "image/png", "$owner/books/${book.id}/image", 7)
            val first = note.node()
            val second = book.node()
            val (a, b) = listOf(first, second).sortedBy { it.key }
            val edge = Connection(connectionId(owner, a, b), owner, a.type, a.id, b.type, b.id, 8)
            val image = byteArrayOf(1, 2, 3, 4)
            val photoFile =
                File(context.filesDir, "photos/$owner/${photo.id}").apply {
                    parentFile!!.mkdirs()
                    writeBytes(image)
                }
            val coverFile =
                File(context.filesDir, "book-covers/$owner/${cover.id}").apply {
                    parentFile!!.mkdirs()
                    writeBytes(image)
                }
            val output =
                File(context.cacheDir, "updates/backup-test.zip").apply {
                    parentFile!!.mkdirs()
                    createNewFile()
                }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", output)
            try {
                source.notes().save(note)
                source.notes().savePhoto(photo)
                source.graph().saveTopic(topic)
                source.graph().saveConnection(edge)
                source.books().saveBook(book)
                source.books().saveChapter(chapter)
                source.books().saveSession(session)
                source.books().saveCover(cover)
                BackupRepository(context, source).export(owner, uri)
                val existing = note.copy(id = id(), title = "Existing")
                target.notes().save(existing)
                assertEquals(3, BackupRepository(context, target).import(owner, uri))
                val imported =
                    target
                        .notes()
                        .observeNotes(owner)
                        .first()
                        .single { it.title == "Dream" }
                assertEquals("**formatted**", imported.body)
                assertNull(imported.dailyDate)
                assertEquals("Existing", target.notes().daily(owner, "2026-12-03")!!.title)
                val restored =
                    target
                        .books()
                        .observeBooks(owner)
                        .first()
                        .single()
                val restoredChapter =
                    target
                        .books()
                        .observeChapters(owner)
                        .first()
                        .single()
                val restoredSession =
                    target
                        .books()
                        .observeSessions(owner)
                        .first()
                        .single()
                assertEquals(restored.id, restoredChapter.bookId)
                assertEquals(restoredChapter.id, restoredSession.chapterId)
                assertEquals("thoughts", restoredChapter.notes)
                assertEquals("read", restoredSession.notes)
                assertEquals(4, restored.rating)
                val restoredPhoto =
                    target
                        .notes()
                        .observePhotos(owner)
                        .first()
                        .single()
                assertArrayEquals(image, File(context.filesDir, "photos/$owner/${restoredPhoto.id}").readBytes())
                val restoredCover =
                    target
                        .books()
                        .observeCovers(owner)
                        .first()
                        .single()
                assertArrayEquals(image, File(context.filesDir, "book-covers/$owner/${restoredCover.id}").readBytes())
                val restoredEdge =
                    target
                        .graph()
                        .observeConnections(owner)
                        .first()
                        .single()
                assertEquals(restored.node().key, restoredEdge.other(imported.node()))
                assertTrue(
                    target
                        .notes()
                        .observeNotes("another-owner")
                        .first()
                        .isEmpty(),
                )
            } finally {
                source.close()
                target.close()
                photoFile.delete()
                coverFile.delete()
                output.delete()
            }
        }

    @Test fun invalidArchiveDoesNotChangeExistingData() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db = Room.inMemoryDatabaseBuilder(context, CnotDatabase::class.java).build()
            val owner = UUID.randomUUID().toString()
            val note = Note(UUID.randomUUID().toString(), owner, title = "Keep", updatedAt = 1)
            val file = File(context.cacheDir, "updates/invalid-backup.zip").apply { parentFile!!.mkdirs() }
            java.util.zip.ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry("../outside"))
                zip.write(byteArrayOf(1))
                zip.closeEntry()
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
            try {
                db.notes().save(note)
                var rejected = false
                try {
                    BackupRepository(context, db).import(owner, uri)
                } catch (e: Exception) {
                    assertTrue(e is java.util.zip.ZipException || e is IllegalArgumentException)
                    rejected = true
                }
                assertTrue(rejected)
                assertEquals(listOf(note), db.notes().observeNotes(owner).first())
            } finally {
                db.close()
                file.delete()
            }
        }
}
