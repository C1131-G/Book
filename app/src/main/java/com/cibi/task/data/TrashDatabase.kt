package com.cibi.task.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "purge_requests")
data class PurgeRequest(
    @PrimaryKey val key: String,
    val ownerId: String,
    val type: String,
    val itemId: String,
)

val MIGRATION_3_4 =
    object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS purge_requests (`key` TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, type TEXT NOT NULL, itemId TEXT NOT NULL)",
            )
        }
    }

@Dao
interface TrashDao {
    @Query(
        "SELECT * FROM notes WHERE ownerId=:owner AND deleted=1 AND id NOT IN (SELECT itemId FROM purge_requests WHERE ownerId=:owner AND type='note') ORDER BY updatedAt DESC",
    )
    fun notes(owner: String): Flow<List<Note>>

    @Query(
        "SELECT * FROM topics WHERE ownerId=:owner AND deleted=1 AND id NOT IN (SELECT itemId FROM purge_requests WHERE ownerId=:owner AND type='topic') ORDER BY updatedAt DESC",
    )
    fun topics(owner: String): Flow<List<Topic>>

    @Query(
        "SELECT * FROM books WHERE ownerId=:owner AND deleted=1 AND id NOT IN (SELECT itemId FROM purge_requests WHERE ownerId=:owner AND type='book') ORDER BY updatedAt DESC",
    )
    fun books(owner: String): Flow<List<Book>>

    @Query("SELECT * FROM notes WHERE ownerId=:owner AND deleted=1 AND updatedAt<=:cutoff")
    suspend fun expiredNotes(
        owner: String,
        cutoff: Long,
    ): List<Note>

    @Query("SELECT * FROM topics WHERE ownerId=:owner AND deleted=1 AND updatedAt<=:cutoff")
    suspend fun expiredTopics(
        owner: String,
        cutoff: Long,
    ): List<Topic>

    @Query("SELECT * FROM books WHERE ownerId=:owner AND deleted=1 AND updatedAt<=:cutoff")
    suspend fun expiredBooks(
        owner: String,
        cutoff: Long,
    ): List<Book>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(request: PurgeRequest)

    @Query("SELECT * FROM purge_requests WHERE ownerId=:owner")
    suspend fun requests(owner: String): List<PurgeRequest>

    @Query("SELECT COUNT(*) FROM purge_requests WHERE ownerId=:owner")
    fun observePending(owner: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM purge_requests WHERE ownerId=:owner")
    suspend fun pending(owner: String): Int

    @Query("DELETE FROM purge_requests WHERE `key`=:key")
    suspend fun complete(key: String)

    @Query("SELECT * FROM photos WHERE ownerId=:owner AND noteId=:id")
    suspend fun allPhotos(
        owner: String,
        id: String,
    ): List<Photo>

    @Query("SELECT * FROM book_covers WHERE ownerId=:owner AND bookId=:id")
    suspend fun allCovers(
        owner: String,
        id: String,
    ): List<BookCover>

    @Query("DELETE FROM connections WHERE ownerId=:owner AND ((fromType=:type AND fromId=:id) OR (toType=:type AND toId=:id))")
    suspend fun deleteConnections(
        owner: String,
        type: String,
        id: String,
    )

    @Query("DELETE FROM notes WHERE ownerId=:owner AND id=:id")
    suspend fun deleteNote(
        owner: String,
        id: String,
    )

    @Query("DELETE FROM photos WHERE ownerId=:owner AND noteId=:id")
    suspend fun deletePhotos(
        owner: String,
        id: String,
    )

    @Query("DELETE FROM topics WHERE ownerId=:owner AND id=:id")
    suspend fun deleteTopic(
        owner: String,
        id: String,
    )

    @Query("DELETE FROM books WHERE ownerId=:owner AND id=:id")
    suspend fun deleteBook(
        owner: String,
        id: String,
    )

    @Query("DELETE FROM chapters WHERE ownerId=:owner AND bookId=:id")
    suspend fun deleteChapters(
        owner: String,
        id: String,
    )

    @Query("DELETE FROM reading_sessions WHERE ownerId=:owner AND bookId=:id")
    suspend fun deleteSessions(
        owner: String,
        id: String,
    )

    @Query("DELETE FROM book_covers WHERE ownerId=:owner AND bookId=:id")
    suspend fun deleteCovers(
        owner: String,
        id: String,
    )
}
