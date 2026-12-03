package com.cibi.task.data

import android.content.Context
import androidx.room.withTransaction
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

class TrashRepository(
    private val context: Context,
    private val database: CnotDatabase,
    private val client: SupabaseClient,
) {
    private val dao get() = database.trash()
    private val mutex = Mutex()

    fun notes(owner: String) = dao.notes(owner)

    fun topics(owner: String) = dao.topics(owner)

    fun books(owner: String) = dao.books(owner)

    fun pending(owner: String) = dao.observePending(owner)

    suspend fun setDeleted(
        owner: String,
        type: String,
        id: String,
        deleted: Boolean,
    ) = database.withTransaction {
        check(dao.requests(owner).none { it.type == type && it.itemId == id }) { "Deletion is already in progress." }
        when (type) {
            "note" -> {
                val item = requireNotNull(database.notes().note(owner, id))
                if (item.deleted !=
                    deleted
                ) {
                    database.notes().save(
                        item.copy(
                            deleted = deleted,
                            dirty = true,
                            revision = item.revision + 1,
                            updatedAt =
                                maxOf(
                                    System.currentTimeMillis(),
                                    item.updatedAt + 1,
                                ),
                        ),
                    )
                }
            }
            "topic" -> {
                val item = requireNotNull(database.graph().topic(owner, id))
                if (item.deleted !=
                    deleted
                ) {
                    database.graph().saveTopic(
                        item.copy(
                            deleted = deleted,
                            dirty = true,
                            revision = item.revision + 1,
                            updatedAt =
                                maxOf(
                                    System.currentTimeMillis(),
                                    item.updatedAt + 1,
                                ),
                        ),
                    )
                }
            }
            "book" -> {
                val item = requireNotNull(database.books().book(owner, id))
                if (item.deleted !=
                    deleted
                ) {
                    database.books().saveBook(
                        item.copy(
                            deleted = deleted,
                            dirty = true,
                            revision = item.revision + 1,
                            updatedAt =
                                maxOf(
                                    System.currentTimeMillis(),
                                    item.updatedAt + 1,
                                ),
                        ),
                    )
                }
            }
            else -> error("Unknown item type.")
        }
    }

    suspend fun permanentlyDelete(
        owner: String,
        type: String,
        id: String,
    ) = database.withTransaction {
        val deleted =
            when (type) {
                "note" -> database.notes().note(owner, id)?.deleted
                "topic" -> database.graph().topic(owner, id)?.deleted
                "book" -> database.books().book(owner, id)?.deleted
                else -> false
            }
        check(deleted == true) { "Move the item to trash first." }
        dao.enqueue(PurgeRequest("$owner:$type:$id", owner, type, id))
    }

    suspend fun enqueueExpired(
        owner: String,
        now: Long = System.currentTimeMillis(),
    ) = database.withTransaction {
        val cutoff = now - 30L * 24 * 60 * 60 * 1000
        dao.expiredNotes(owner, cutoff).forEach { dao.enqueue(PurgeRequest("$owner:note:${it.id}", owner, "note", it.id)) }
        dao.expiredTopics(owner, cutoff).forEach { dao.enqueue(PurgeRequest("$owner:topic:${it.id}", owner, "topic", it.id)) }
        dao.expiredBooks(owner, cutoff).forEach { dao.enqueue(PurgeRequest("$owner:book:${it.id}", owner, "book", it.id)) }
    }

    suspend fun enqueueAll(owner: String) =
        database.withTransaction {
            val all = database.backup()
            val now = System.currentTimeMillis()
            for (note in all.notes(owner)) {
                database.notes().save(
                    note.copy(
                        deleted = true,
                        dirty = true,
                        revision = note.revision + 1,
                        updatedAt =
                            maxOf(
                                now,
                                note.updatedAt + 1,
                            ),
                    ),
                )
                dao.enqueue(PurgeRequest("$owner:note:${note.id}", owner, "note", note.id))
            }
            for (topic in all.topics(owner)) {
                database.graph().saveTopic(
                    topic.copy(
                        deleted = true,
                        dirty = true,
                        revision = topic.revision + 1,
                        updatedAt =
                            maxOf(
                                now,
                                topic.updatedAt + 1,
                            ),
                    ),
                )
                dao.enqueue(PurgeRequest("$owner:topic:${topic.id}", owner, "topic", topic.id))
            }
            for (book in all.books(owner)) {
                database.books().saveBook(
                    book.copy(
                        deleted = true,
                        dirty = true,
                        revision = book.revision + 1,
                        updatedAt =
                            maxOf(
                                now,
                                book.updatedAt + 1,
                            ),
                    ),
                )
                dao.enqueue(PurgeRequest("$owner:book:${book.id}", owner, "book", book.id))
            }
        }

    suspend fun sync(owner: String) =
        mutex.withLock {
            enqueueExpired(owner)
            for (request in dao.requests(owner)) purge(request)
        }

    private suspend fun purge(request: PurgeRequest) {
        val owner = request.ownerId
        val id = request.itemId
        val type = request.type
        val localPhotos = if (type == "note") dao.allPhotos(owner, id) else emptyList()
        val localCovers = if (type == "book") dao.allCovers(owner, id) else emptyList()
        val remotePaths =
            when (type) {
                "note" -> client.cnotRows<RemotePhoto>("cnot_photos", owner).filter { it.noteId == id }.map { it.path }
                "book" -> client.cnotRows<BookCover>("cnot_book_covers", owner).filter { it.bookId == id }.map { it.path }
                else -> emptyList()
            }
        val paths = (remotePaths + localPhotos.map { it.path } + localCovers.map { it.path }).distinct()
        if (paths.isNotEmpty()) client.storage.from("cnot-photos").delete(paths)
        client.from("cnot_connections").delete {
            filter {
                eq("owner_id", owner)
                eq("from_type", type)
                eq("from_id", id)
            }
        }
        client.from("cnot_connections").delete {
            filter {
                eq("owner_id", owner)
                eq("to_type", type)
                eq("to_id", id)
            }
        }
        val table =
            when (type) {
                "note" -> "cnot_notes"
                "topic" -> "cnot_topics"
                "book" -> "cnot_books"
                else -> error("Unknown type")
            }
        client.from(table).delete {
            filter {
                eq("owner_id", owner)
                eq("id", id)
            }
        }
        val localFiles =
            localPhotos.map { File(context.filesDir, "photos/$owner/${it.id}") } +
                localCovers.map { File(context.filesDir, "book-covers/$owner/${it.id}") }
        localFiles.forEach { check(!it.exists() || it.delete()) { "Could not remove a local image." } }
        database.withTransaction {
            dao.deleteConnections(owner, type, id)
            when (type) {
                "note" -> {
                    dao.deletePhotos(owner, id)
                    dao.deleteNote(owner, id)
                }
                "topic" -> dao.deleteTopic(owner, id)
                "book" -> {
                    dao.deleteSessions(owner, id)
                    dao.deleteChapters(owner, id)
                    dao.deleteCovers(owner, id)
                    dao.deleteBook(owner, id)
                }
            }
            dao.complete(request.key)
        }
    }
}
