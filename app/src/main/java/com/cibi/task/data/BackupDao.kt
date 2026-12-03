package com.cibi.task.data

import androidx.room.Dao
import androidx.room.Query

@Dao
interface BackupDao {
    @Query("SELECT * FROM notes WHERE ownerId = :owner")
    suspend fun notes(owner: String): List<Note>

    @Query("SELECT * FROM photos WHERE ownerId = :owner AND deleted = 0")
    suspend fun photos(owner: String): List<Photo>

    @Query("SELECT * FROM topics WHERE ownerId = :owner")
    suspend fun topics(owner: String): List<Topic>

    @Query("SELECT * FROM connections WHERE ownerId = :owner AND deleted = 0")
    suspend fun connections(owner: String): List<Connection>

    @Query("SELECT * FROM books WHERE ownerId = :owner")
    suspend fun books(owner: String): List<Book>

    @Query("SELECT * FROM chapters WHERE ownerId = :owner AND deleted = 0")
    suspend fun chapters(owner: String): List<Chapter>

    @Query("SELECT * FROM reading_sessions WHERE ownerId = :owner AND deleted = 0")
    suspend fun sessions(owner: String): List<ReadingSession>

    @Query("SELECT * FROM book_covers WHERE ownerId = :owner AND deleted = 0")
    suspend fun covers(owner: String): List<BookCover>
}
