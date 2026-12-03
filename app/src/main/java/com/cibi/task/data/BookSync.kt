package com.cibi.task.data

import android.content.Context
import androidx.room.withTransaction
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class BookSync(
    private val context: Context,
    private val database: CnotDatabase,
    private val client: SupabaseClient,
    private val editing: Set<String>,
) {
    private val mutex = Mutex()
    private val dao get() = database.books()
    private val bucket get() = client.storage.from("cnot-photos")

    private fun file(cover: BookCover) = File(context.filesDir, "book-covers/${cover.ownerId}/${cover.id}")

    suspend fun sync(owner: String) =
        mutex.withLock {
            val remoteBooks = client.cnotRows<Book>("cnot_books", owner)
            val remoteChapters = client.cnotRows<Chapter>("cnot_chapters", owner)
            val remoteSessions = client.cnotRows<ReadingSession>("cnot_reading_sessions", owner)
            database.withTransaction {
                for (remote in remoteBooks) {
                    if (remote.id in editing) continue
                    val local = dao.book(owner, remote.id) ?: continue
                    if (local.dirty && local.baseUpdatedAt != remote.updatedAt) {
                        if (local.copy(updatedAt = remote.updatedAt, revision = 1, baseUpdatedAt = null, dirty = true) != remote) {
                            val recovered =
                                local.copy(
                                    id = UUID.randomUUID().toString(),
                                    title = "Recovered: ${local.title}",
                                    updatedAt = System.currentTimeMillis(),
                                    revision = 1,
                                    baseUpdatedAt = null,
                                    dirty = true,
                                )
                            dao.saveBook(recovered)
                            copyConnections(database.graph(), owner, "book", local.id, recovered.id)
                        }
                        dao.saveBook(remote.copy(dirty = false, baseUpdatedAt = remote.updatedAt))
                    }
                }
                for (remote in remoteChapters) {
                    if (remote.bookId in editing) continue
                    val local = dao.chapter(owner, remote.id) ?: continue
                    if (local.dirty && local.baseUpdatedAt != remote.updatedAt) {
                        if (local.copy(updatedAt = remote.updatedAt, revision = 1, baseUpdatedAt = null, dirty = true) != remote) {
                            dao.saveChapter(
                                local.copy(
                                    id = UUID.randomUUID().toString(),
                                    title = "Recovered: ${local.title}",
                                    updatedAt = System.currentTimeMillis(),
                                    revision = 1,
                                    baseUpdatedAt = null,
                                    dirty = true,
                                ),
                            )
                        }
                        dao.saveChapter(remote.copy(dirty = false, baseUpdatedAt = remote.updatedAt))
                    }
                }
                for (remote in remoteSessions) {
                    if (remote.bookId in editing) continue
                    val local = dao.session(owner, remote.id) ?: continue
                    if (local.dirty && local.baseUpdatedAt != remote.updatedAt) {
                        if (local.copy(updatedAt = remote.updatedAt, revision = 1, baseUpdatedAt = null, dirty = true) != remote) {
                            dao.saveSession(
                                local.copy(
                                    id = UUID.randomUUID().toString(),
                                    notes = "Recovered: ${local.notes}",
                                    updatedAt = System.currentTimeMillis(),
                                    revision = 1,
                                    baseUpdatedAt = null,
                                    dirty = true,
                                ),
                            )
                        }
                        dao.saveSession(remote.copy(dirty = false, baseUpdatedAt = remote.updatedAt))
                    }
                }
            }
            for (book in dao.dirtyBooks(owner)) {
                if (book.id in editing) continue
                client.from("cnot_books").upsert(book)
                dao.markBookSynced(owner, book.id, book.revision, book.updatedAt)
            }
            for (chapter in dao.dirtyChapters(owner)) {
                if (chapter.bookId in editing) continue
                client.from("cnot_chapters").upsert(chapter)
                dao.markChapterSynced(owner, chapter.id, chapter.revision, chapter.updatedAt)
            }
            for (session in dao.dirtySessions(owner)) {
                if (session.bookId in editing) continue
                client.from("cnot_reading_sessions").upsert(session)
                dao.markSessionSynced(owner, session.id, session.revision, session.updatedAt)
            }
            for (cover in dao.dirtyCovers(owner)) {
                if (cover.bookId in editing) continue
                if (!cover.deleted) {
                    val bytes = withContext(Dispatchers.IO) { file(cover).readBytes() }
                    bucket.upload(cover.path, bytes) {
                        contentType = ContentType.parse(cover.mimeType)
                        upsert = true
                    }
                }
                client.from("cnot_book_covers").upsert(cover)
                if (cover.deleted) bucket.delete(cover.path)
                dao.markCoverSynced(owner, cover.id, cover.revision, cover.updatedAt)
            }
            val books = client.cnotRows<Book>("cnot_books", owner)
            val chapters = client.cnotRows<Chapter>("cnot_chapters", owner)
            val sessions = client.cnotRows<ReadingSession>("cnot_reading_sessions", owner)
            val covers = client.cnotRows<BookCover>("cnot_book_covers", owner)
            database.withTransaction {
                for (remote in books) {
                    if (remote.id in editing) continue
                    val local = dao.book(owner, remote.id)
                    if (local == null ||
                        (!local.dirty && remote.updatedAt >= local.updatedAt)
                    ) {
                        dao.saveBook(remote.copy(dirty = false, baseUpdatedAt = remote.updatedAt))
                    }
                }
                for (remote in chapters) {
                    if (remote.bookId in editing) continue
                    val local = dao.chapter(owner, remote.id)
                    if (local == null ||
                        (!local.dirty && remote.updatedAt >= local.updatedAt)
                    ) {
                        dao.saveChapter(remote.copy(dirty = false, baseUpdatedAt = remote.updatedAt))
                    }
                }
                for (remote in sessions) {
                    if (remote.bookId in editing) continue
                    val local = dao.session(owner, remote.id)
                    if (local == null ||
                        (!local.dirty && remote.updatedAt >= local.updatedAt)
                    ) {
                        dao.saveSession(remote.copy(dirty = false, baseUpdatedAt = remote.updatedAt))
                    }
                }
                for (remote in covers) {
                    val local = dao.cover(owner, remote.id)
                    if (local == null ||
                        (!local.dirty && remote.updatedAt >= local.updatedAt)
                    ) {
                        dao.saveCover(remote.copy(dirty = false, baseUpdatedAt = remote.updatedAt))
                    }
                }
            }
            for (remote in covers.filter { !it.deleted }) {
                val localFile = file(remote)
                if (!localFile.exists()) {
                    val bytes = bucket.downloadAuthenticated(remote.path)
                    withContext(Dispatchers.IO) {
                        localFile.parentFile?.mkdirs()
                        val partial = File(localFile.parentFile, "${localFile.name}.part")
                        partial.writeBytes(bytes)
                        check(partial.renameTo(localFile))
                    }
                    database.withTransaction {
                        val current = dao.cover(owner, remote.id)
                        if (current != null && !current.dirty && !current.deleted) dao.saveCover(current)
                    }
                }
            }
        }
}
