package com.cibi.task.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class NotesRepository(
    private val context: Context,
    private val database: CnotDatabase,
    private val client: SupabaseClient,
) {
    private val dao get() = database.notes()
    private val mutex = Mutex()
    private val editing =
        java.util.concurrent.ConcurrentHashMap
            .newKeySet<String>()

    fun startEditing(id: String) {
        editing.add(id)
    }

    fun stopEditing(id: String) {
        editing.remove(id)
    }

    private val bucket get() = client.storage.from("cnot-photos")

    fun notes(owner: String) = dao.observeNotes(owner)

    fun photos(owner: String) = dao.observePhotos(owner)

    fun pendingChanges(owner: String) = dao.observePending(owner)

    suspend fun pending(owner: String) =
        dao.pendingNotes(owner) + dao.pendingPhotos(owner) + database.graph().pendingTopics(owner) +
            database.graph().pendingConnections(owner) + database.books().pending(owner) + database.trash().pending(owner)

    suspend fun daily(
        owner: String,
        date: String,
    ): Note =
        database.withTransaction {
            val existing = dao.daily(owner, date)
            if (existing != null) {
                if (existing.deleted) {
                    check(
                        database.trash().requests(owner).none {
                            it.type == "note" && it.itemId == existing.id
                        },
                    ) { "This daily page is being permanently deleted. Sync before creating it again." }
                    val restored =
                        existing.copy(
                            deleted = false,
                            dirty = true,
                            revision = existing.revision + 1,
                            updatedAt =
                                maxOf(
                                    System.currentTimeMillis(),
                                    existing.updatedAt + 1,
                                ),
                        )
                    dao.save(restored)
                    restored
                } else {
                    existing
                }
            } else {
                Note(
                    id = UUID.nameUUIDFromBytes("cnot:$owner:$date".toByteArray()).toString(),
                    ownerId = owner,
                    title = date,
                    dailyDate = date,
                    updatedAt = System.currentTimeMillis(),
                ).also { dao.save(it) }
            }
        }

    suspend fun save(
        note: Note,
        title: String,
        body: String,
        group: String,
        tags: String,
    ) {
        database.withTransaction {
            val current = dao.note(note.ownerId, note.id) ?: note
            dao.save(
                current.copy(
                    title = title.trim(),
                    body = body,
                    groupName = group.trim(),
                    tags = tags.trim(),
                    updatedAt = maxOf(System.currentTimeMillis(), current.updatedAt + 1),
                    revision = current.revision + 1,
                    dirty = true,
                ),
            )
        }
    }

    suspend fun addPhoto(
        owner: String,
        noteId: String,
        uri: Uri,
    ) {
        val mime = context.contentResolver.getType(uri) ?: error("Choose an image.")
        require(mime in setOf("image/jpeg", "image/png", "image/webp", "image/heic", "image/heif", "image/gif")) {
            "Choose a JPG, PNG, WebP, HEIC, HEIF, or GIF image."
        }
        val id = UUID.randomUUID().toString()
        val photo = Photo(id, owner, noteId, mime, "$owner/$noteId/$id", System.currentTimeMillis())
        val file = photoFile(photo)
        withContext(Dispatchers.IO) {
            file.parentFile?.mkdirs()
            try {
                val input = context.contentResolver.openInputStream(uri) ?: error("Could not open photo.")
                input.use { source ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val count = source.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= 10_485_760) { "Photo must be 10 MB or less." }
                            output.write(buffer, 0, count)
                        }
                        require(total > 0) { "Photo is empty." }
                    }
                }
            } catch (error: Exception) {
                file.delete()
                throw error
            }
        }
        dao.savePhoto(photo)
    }

    fun photoFile(photo: Photo) = File(context.filesDir, "photos/${photo.ownerId}/${photo.id}")

    suspend fun sync(owner: String) =
        mutex.withLock {
            // Pull first: a replacement phone may have created today's page while offline.
            // Preserve both versions when the server changed since the local edit began.
            val existing = client.cnotRows<RemoteNote>("cnot_notes", owner)
            database.withTransaction {
                val remoteDates = existing.mapNotNull { note -> note.dailyDate?.let { it to note.id } }.toMap()
                for (local in dao.dirtyNotes(owner)) {
                    val date = local.dailyDate ?: continue
                    val remoteId = remoteDates[date] ?: continue
                    if (remoteId != local.id) {
                        dao.save(local.copy(dailyDate = null, revision = local.revision + 1))
                    }
                }
                for (remote in existing) {
                    if (remote.id in editing) continue
                    val local = dao.note(owner, remote.id) ?: continue
                    if (local.dirty && local.baseUpdatedAt != remote.updatedAt) {
                        if (needsRecovery(local, remote)) {
                            val recovered =
                                local.copy(
                                    id = UUID.randomUUID().toString(),
                                    dailyDate = null,
                                    title = "Recovered: " + local.title.ifBlank { "Untitled note" },
                                    updatedAt = System.currentTimeMillis(),
                                    revision = 1,
                                    baseUpdatedAt = null,
                                    dirty = true,
                                )
                            dao.save(recovered)
                            copyConnections(database.graph(), owner, "note", local.id, recovered.id)
                            for (photo in dao.photosForNote(owner, local.id).filter { it.dirty }) {
                                dao.savePhoto(photo.copy(noteId = recovered.id, path = "$owner/${recovered.id}/${photo.id}"))
                            }
                        }
                        dao.save(remote.local())
                    }
                }
            }
            for (note in dao.dirtyNotes(owner)) {
                if (note.id in editing) continue
                client.from("cnot_notes").upsert(note.remote())
                dao.markNoteSynced(owner, note.id, note.revision, note.updatedAt)
            }
            for (photo in dao.dirtyPhotos(owner)) {
                if (photo.noteId in editing) continue
                if (!photo.deleted) {
                    val bytes = withContext(Dispatchers.IO) { photoFile(photo).readBytes() }
                    bucket.upload(photo.path, bytes) {
                        contentType = ContentType.parse(photo.mimeType)
                        upsert = true
                    }
                }
                client.from("cnot_photos").upsert(photo.remote())
                if (photo.deleted) bucket.delete(photo.path)
                dao.markPhotoSynced(owner, photo.id, photo.updatedAt)
            }
            val remoteNotes = client.cnotRows<RemoteNote>("cnot_notes", owner)
            val remotePhotos = client.cnotRows<RemotePhoto>("cnot_photos", owner)
            database.withTransaction {
                for (remote in remoteNotes) {
                    if (remote.id in editing) continue
                    val local = dao.note(owner, remote.id)
                    if (local == null || (!local.dirty && remote.updatedAt >= local.updatedAt)) dao.save(remote.local())
                }
                for (remote in remotePhotos) {
                    val local = dao.photo(owner, remote.id)
                    if (local == null || (!local.dirty && remote.updatedAt >= local.updatedAt)) dao.savePhoto(remote.local())
                }
            }
            for (remote in remotePhotos.filter { !it.deleted }) {
                val file = photoFile(remote.local())
                if (!file.exists()) {
                    val bytes = bucket.downloadAuthenticated(remote.path)
                    withContext(Dispatchers.IO) {
                        file.parentFile?.mkdirs()
                        val temp = File(file.parentFile, "${file.name}.part")
                        temp.writeBytes(bytes)
                        check(temp.renameTo(file))
                    }
                    dao.savePhoto(remote.local())
                }
            }
        }
}

internal suspend inline fun <reified T> SupabaseClient.cnotRows(
    table: String,
    owner: String,
): List<T> {
    val result = mutableListOf<T>()
    var offset = 0L
    while (true) {
        val page =
            from(table)
                .select {
                    filter { eq("owner_id", owner) }
                    order("id", Order.ASCENDING)
                    range(offset..offset + 499)
                }.decodeList<T>()
        result += page
        if (page.size < 500) return result
        offset += page.size
    }
}

internal fun needsRecovery(
    local: Note,
    remote: RemoteNote,
): Boolean =
    local.dirty &&
        local.baseUpdatedAt != remote.updatedAt &&
        (
            local.title != remote.title ||
                local.body != remote.body ||
                local.groupName != remote.groupName ||
                local.tags != remote.tags ||
                local.deleted != remote.deleted
        )
