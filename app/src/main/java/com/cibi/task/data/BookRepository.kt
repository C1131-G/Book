package com.cibi.task.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import io.github.jan.supabase.SupabaseClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class BookRepository(
    private val context: Context,
    private val database: CnotDatabase,
    client: SupabaseClient,
) {
    private val dao get() = database.books()
    private val editing = ConcurrentHashMap.newKeySet<String>()
    private val syncEngine = BookSync(context, database, client, editing)

    fun books(owner: String) = dao.observeBooks(owner)

    fun chapters(owner: String) = dao.observeChapters(owner)

    fun sessions(owner: String) = dao.observeSessions(owner)

    fun covers(owner: String) = dao.observeCovers(owner)

    fun pending(owner: String) = dao.observePending(owner)

    fun startEditing(id: String) {
        editing.add(id)
    }

    fun stopEditing(id: String) {
        editing.remove(id)
    }

    suspend fun sync(owner: String) = syncEngine.sync(owner)

    fun coverFile(cover: BookCover) = File(context.filesDir, "book-covers/${cover.ownerId}/${cover.id}")

    suspend fun saveBook(
        book: Book,
        title: String,
        author: String,
        description: String,
        ownership: String,
        status: String,
        rating: Int?,
        review: String,
    ) {
        require(title.isNotBlank()) { "Enter a book title." }
        require(ownership in setOf("owned", "want_to_buy", "other"))
        require(status in setOf("unread", "reading", "finished", "paused"))
        require(rating == null || rating in 1..5)
        database.withTransaction {
            val current = dao.book(book.ownerId, book.id) ?: book
            dao.saveBook(
                current.copy(
                    title = title.trim(),
                    author = author.trim(),
                    description = description.trim(),
                    ownership = ownership,
                    status = status,
                    rating = rating,
                    review = review.trim(),
                    updatedAt =
                        maxOf(
                            System.currentTimeMillis(),
                            current.updatedAt + 1,
                        ),
                    revision = current.revision + 1,
                    dirty = true,
                ),
            )
        }
    }

    suspend fun saveChapter(
        chapter: Chapter,
        title: String,
        notes: String,
        isRead: Boolean,
    ) {
        require(title.isNotBlank()) { "Enter a chapter name." }
        database.withTransaction {
            val current = dao.chapter(chapter.ownerId, chapter.id) ?: chapter
            dao.saveChapter(
                current.copy(
                    title = title.trim(),
                    notes = notes.trim(),
                    isRead = isRead,
                    updatedAt = maxOf(System.currentTimeMillis(), current.updatedAt + 1),
                    revision = current.revision + 1,
                    dirty = true,
                ),
            )
        }
    }

    suspend fun saveSession(
        session: ReadingSession,
        date: String,
        notes: String,
    ) {
        LocalDate.parse(date)
        database.withTransaction {
            val current = dao.session(session.ownerId, session.id) ?: session
            dao.saveSession(
                current.copy(
                    readDate = date,
                    notes = notes.trim(),
                    updatedAt =
                        maxOf(
                            System.currentTimeMillis(),
                            current.updatedAt + 1,
                        ),
                    revision = current.revision + 1,
                    dirty = true,
                ),
            )
            val chapter = requireNotNull(dao.chapter(session.ownerId, session.chapterId))
            require(chapter.bookId == session.bookId) { "Chapter belongs to another book." }
            if (!chapter.isRead) {
                dao.saveChapter(
                    chapter.copy(
                        isRead = true,
                        updatedAt =
                            maxOf(
                                System.currentTimeMillis(),
                                chapter.updatedAt + 1,
                            ),
                        revision = chapter.revision + 1,
                        dirty = true,
                    ),
                )
            }
        }
    }

    suspend fun addCover(
        owner: String,
        bookId: String,
        uri: Uri,
    ) {
        val mime = context.contentResolver.getType(uri) ?: error("Choose an image.")
        require(mime in setOf("image/jpeg", "image/png", "image/webp", "image/heic", "image/heif", "image/gif")) {
            "Choose a JPG, PNG, WebP, HEIC, HEIF, or GIF image."
        }
        val id = UUID.randomUUID().toString()
        val cover = BookCover(id, owner, bookId, mime, "$owner/books/$bookId/$id", System.currentTimeMillis())
        val file = coverFile(cover)
        withContext(Dispatchers.IO) {
            file.parentFile?.mkdirs()
            try {
                val input = context.contentResolver.openInputStream(uri) ?: error("Could not open the image.")
                input.use { source ->
                    file.outputStream().use { target ->
                        val buffer = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val count = source.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= 10_485_760) { "Cover must be 10 MB or less." }
                            target.write(buffer, 0, count)
                        }
                        require(total > 0) { "Cover is empty." }
                    }
                }
            } catch (error: Exception) {
                file.delete()
                throw error
            }
        }
        try {
            database.withTransaction {
                requireNotNull(dao.book(owner, bookId))
                for (previous in dao.coversForBook(owner, bookId)) {
                    dao.saveCover(
                        previous.copy(
                            deleted = true,
                            dirty = true,
                            updatedAt =
                                maxOf(
                                    System.currentTimeMillis(),
                                    previous.updatedAt + 1,
                                ),
                            revision = previous.revision + 1,
                        ),
                    )
                }
                dao.saveCover(cover)
            }
        } catch (error: Exception) {
            file.delete()
            throw error
        }
    }
}
