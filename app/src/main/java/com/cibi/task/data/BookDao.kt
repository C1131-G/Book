package com.cibi.task.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books WHERE ownerId = :owner AND deleted = 0 ORDER BY title COLLATE NOCASE")
    fun observeBooks(owner: String): Flow<List<Book>>

    @Query("SELECT * FROM chapters WHERE ownerId = :owner AND deleted = 0 ORDER BY position, title COLLATE NOCASE")
    fun observeChapters(owner: String): Flow<List<Chapter>>

    @Query("SELECT * FROM reading_sessions WHERE ownerId = :owner AND deleted = 0 ORDER BY readDate DESC, updatedAt DESC")
    fun observeSessions(owner: String): Flow<List<ReadingSession>>

    @Query("SELECT * FROM book_covers WHERE ownerId = :owner AND deleted = 0 ORDER BY updatedAt DESC")
    fun observeCovers(owner: String): Flow<List<BookCover>>

    @Query("SELECT * FROM books WHERE ownerId = :owner AND id = :id")
    suspend fun book(
        owner: String,
        id: String,
    ): Book?

    @Query("SELECT * FROM chapters WHERE ownerId = :owner AND id = :id")
    suspend fun chapter(
        owner: String,
        id: String,
    ): Chapter?

    @Query("SELECT * FROM reading_sessions WHERE ownerId = :owner AND id = :id")
    suspend fun session(
        owner: String,
        id: String,
    ): ReadingSession?

    @Query("SELECT * FROM book_covers WHERE ownerId = :owner AND id = :id")
    suspend fun cover(
        owner: String,
        id: String,
    ): BookCover?

    @Query("SELECT * FROM book_covers WHERE ownerId = :owner AND bookId = :book AND deleted = 0")
    suspend fun coversForBook(
        owner: String,
        book: String,
    ): List<BookCover>

    @Query("SELECT * FROM books WHERE ownerId = :owner AND dirty = 1")
    suspend fun dirtyBooks(owner: String): List<Book>

    @Query("SELECT * FROM chapters WHERE ownerId = :owner AND dirty = 1")
    suspend fun dirtyChapters(owner: String): List<Chapter>

    @Query("SELECT * FROM reading_sessions WHERE ownerId = :owner AND dirty = 1")
    suspend fun dirtySessions(owner: String): List<ReadingSession>

    @Query("SELECT * FROM book_covers WHERE ownerId = :owner AND dirty = 1")
    suspend fun dirtyCovers(owner: String): List<BookCover>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveBook(book: Book)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveChapter(chapter: Chapter)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSession(session: ReadingSession)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCover(cover: BookCover)

    @Query(
        "UPDATE books SET dirty = CASE WHEN revision = :revision THEN 0 ELSE dirty END, baseUpdatedAt = :updated WHERE ownerId = :owner AND id = :id",
    )
    suspend fun markBookSynced(
        owner: String,
        id: String,
        revision: Long,
        updated: Long,
    )

    @Query(
        "UPDATE chapters SET dirty = CASE WHEN revision = :revision THEN 0 ELSE dirty END, baseUpdatedAt = :updated WHERE ownerId = :owner AND id = :id",
    )
    suspend fun markChapterSynced(
        owner: String,
        id: String,
        revision: Long,
        updated: Long,
    )

    @Query(
        "UPDATE reading_sessions SET dirty = CASE WHEN revision = :revision THEN 0 ELSE dirty END, baseUpdatedAt = :updated WHERE ownerId = :owner AND id = :id",
    )
    suspend fun markSessionSynced(
        owner: String,
        id: String,
        revision: Long,
        updated: Long,
    )

    @Query(
        "UPDATE book_covers SET dirty = CASE WHEN revision = :revision THEN 0 ELSE dirty END, baseUpdatedAt = :updated WHERE ownerId = :owner AND id = :id",
    )
    suspend fun markCoverSynced(
        owner: String,
        id: String,
        revision: Long,
        updated: Long,
    )

    @Query(
        "SELECT (SELECT COUNT(*) FROM books WHERE ownerId=:owner AND dirty=1)+(SELECT COUNT(*) FROM chapters WHERE ownerId=:owner AND dirty=1)+(SELECT COUNT(*) FROM reading_sessions WHERE ownerId=:owner AND dirty=1)+(SELECT COUNT(*) FROM book_covers WHERE ownerId=:owner AND dirty=1)",
    )
    fun observePending(owner: String): Flow<Int>

    @Query(
        "SELECT (SELECT COUNT(*) FROM books WHERE ownerId=:owner AND dirty=1)+(SELECT COUNT(*) FROM chapters WHERE ownerId=:owner AND dirty=1)+(SELECT COUNT(*) FROM reading_sessions WHERE ownerId=:owner AND dirty=1)+(SELECT COUNT(*) FROM book_covers WHERE ownerId=:owner AND dirty=1)",
    )
    suspend fun pending(owner: String): Int
}
