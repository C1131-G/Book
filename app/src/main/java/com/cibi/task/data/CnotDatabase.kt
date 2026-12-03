package com.cibi.task.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Entity(tableName = "notes", indices = [Index(value = ["ownerId", "dailyDate"], unique = true)])
data class Note(
    @PrimaryKey val id: String,
    val ownerId: String,
    val title: String = "",
    val body: String = "",
    val groupName: String = "",
    val tags: String = "",
    val dailyDate: String? = null,
    val updatedAt: Long,
    val revision: Long = 1,
    val baseUpdatedAt: Long? = null,
    val dirty: Boolean = true,
    val deleted: Boolean = false,
    @ColumnInfo(defaultValue = "0") val createdAt: Long = updatedAt,
)

@Entity(tableName = "photos", indices = [Index("ownerId"), Index("noteId")])
data class Photo(
    @PrimaryKey val id: String,
    val ownerId: String,
    val noteId: String,
    val mimeType: String,
    val path: String,
    val updatedAt: Long,
    val dirty: Boolean = true,
    val deleted: Boolean = false,
)

@Dao
interface NotesDao {
    @Query("SELECT * FROM notes WHERE ownerId = :owner AND deleted = 0 ORDER BY updatedAt DESC")
    fun observeNotes(owner: String): Flow<List<Note>>

    @Query("SELECT * FROM photos WHERE ownerId = :owner AND deleted = 0")
    fun observePhotos(owner: String): Flow<List<Photo>>

    @Query("SELECT * FROM notes WHERE ownerId = :owner AND id = :id")
    suspend fun note(
        owner: String,
        id: String,
    ): Note?

    @Query("SELECT * FROM notes WHERE ownerId = :owner AND dailyDate = :date LIMIT 1")
    suspend fun daily(
        owner: String,
        date: String,
    ): Note?

    @Query("SELECT * FROM notes WHERE ownerId = :owner AND dirty = 1")
    suspend fun dirtyNotes(owner: String): List<Note>

    @Query("SELECT * FROM photos WHERE ownerId = :owner AND dirty = 1")
    suspend fun dirtyPhotos(owner: String): List<Photo>

    @Query("SELECT * FROM photos WHERE ownerId = :owner AND id = :id")
    suspend fun photo(
        owner: String,
        id: String,
    ): Photo?

    @Query("SELECT * FROM photos WHERE ownerId = :owner AND noteId = :noteId AND deleted = 0")
    suspend fun photosForNote(
        owner: String,
        noteId: String,
    ): List<Photo>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(note: Note)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePhoto(photo: Photo)

    @Query(
        "UPDATE notes SET dirty = CASE WHEN revision = :revision THEN 0 ELSE dirty END, baseUpdatedAt = :sentUpdatedAt WHERE id = :id AND ownerId = :owner",
    )
    suspend fun markNoteSynced(
        owner: String,
        id: String,
        revision: Long,
        sentUpdatedAt: Long,
    )

    @Query("UPDATE photos SET dirty = 0 WHERE id = :id AND ownerId = :owner AND updatedAt = :updatedAt")
    suspend fun markPhotoSynced(
        owner: String,
        id: String,
        updatedAt: Long,
    )

    @Query(
        "SELECT (SELECT COUNT(*) FROM notes WHERE ownerId = :owner AND dirty = 1) + (SELECT COUNT(*) FROM photos WHERE ownerId = :owner AND dirty = 1)",
    )
    fun observePending(owner: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM notes WHERE ownerId = :owner AND dirty = 1")
    suspend fun pendingNotes(owner: String): Int

    @Query("SELECT COUNT(*) FROM photos WHERE ownerId = :owner AND dirty = 1")
    suspend fun pendingPhotos(owner: String): Int
}

@Database(
    entities = [
        Note::class, Photo::class, Topic::class, Connection::class,
        Book::class, Chapter::class, ReadingSession::class, BookCover::class, PurgeRequest::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class CnotDatabase : RoomDatabase() {
    abstract fun notes(): NotesDao

    abstract fun graph(): GraphDao

    abstract fun trash(): TrashDao

    abstract fun backup(): BackupDao

    abstract fun books(): BookDao
}

@Serializable
data class RemoteNote(
    val id: String,
    @SerialName("owner_id") val ownerId: String,
    val title: String,
    val body: String,
    @SerialName("group_name") val groupName: String,
    val tags: String,
    @SerialName("daily_date") val dailyDate: String?,
    @SerialName("updated_at_ms") val updatedAt: Long,
    val deleted: Boolean,
    @SerialName("created_at_ms") val createdAt: Long,
)

fun Note.remote() = RemoteNote(id, ownerId, title, body, groupName, tags, dailyDate, updatedAt, deleted, createdAt)

fun RemoteNote.local() =
    Note(
        id,
        ownerId,
        title,
        body,
        groupName,
        tags,
        dailyDate,
        updatedAt,
        baseUpdatedAt = updatedAt,
        dirty = false,
        deleted = deleted,
        createdAt = createdAt,
    )

@Serializable
data class RemotePhoto(
    val id: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("note_id") val noteId: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("storage_path") val path: String,
    @SerialName("updated_at_ms") val updatedAt: Long,
    val deleted: Boolean,
)

fun Photo.remote() = RemotePhoto(id, ownerId, noteId, mimeType, path, updatedAt, deleted)

fun RemotePhoto.local() = Photo(id, ownerId, noteId, mimeType, path, updatedAt, dirty = false, deleted = deleted)
