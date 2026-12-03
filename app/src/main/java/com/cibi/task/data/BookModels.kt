@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.cibi.task.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
@Entity(tableName = "books", indices = [Index("ownerId")])
data class Book(
    @PrimaryKey val id: String,
    @SerialName("owner_id") val ownerId: String,
    val title: String,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val author: String = "",
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val description: String = "",
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val ownership: String = "owned",
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val status: String = "unread",
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val rating: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val review: String = "",
    @SerialName("updated_at_ms") val updatedAt: Long,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val deleted: Boolean = false,
    @Transient val revision: Long = 1,
    @Transient val baseUpdatedAt: Long? = null,
    @Transient val dirty: Boolean = true,
)

@Serializable
@Entity(tableName = "chapters", indices = [Index("ownerId"), Index("bookId")])
data class Chapter(
    @PrimaryKey val id: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("book_id") val bookId: String,
    val title: String,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val notes: String = "",
    val position: Int,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    @SerialName("is_read") val isRead: Boolean = false,
    @SerialName("updated_at_ms") val updatedAt: Long,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val deleted: Boolean = false,
    @Transient val revision: Long = 1,
    @Transient val baseUpdatedAt: Long? = null,
    @Transient val dirty: Boolean = true,
)

@Serializable
@Entity(tableName = "reading_sessions", indices = [Index("ownerId"), Index("bookId"), Index("chapterId")])
data class ReadingSession(
    @PrimaryKey val id: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("book_id") val bookId: String,
    @SerialName("chapter_id") val chapterId: String,
    @SerialName("read_date") val readDate: String,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val notes: String = "",
    @SerialName("updated_at_ms") val updatedAt: Long,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val deleted: Boolean = false,
    @Transient val revision: Long = 1,
    @Transient val baseUpdatedAt: Long? = null,
    @Transient val dirty: Boolean = true,
)

@Serializable
@Entity(tableName = "book_covers", indices = [Index("ownerId"), Index("bookId")])
data class BookCover(
    @PrimaryKey val id: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("book_id") val bookId: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("storage_path") val path: String,
    @SerialName("updated_at_ms") val updatedAt: Long,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val deleted: Boolean = false,
    @Transient val revision: Long = 1,
    @Transient val baseUpdatedAt: Long? = null,
    @Transient val dirty: Boolean = true,
)

fun Book.node() = GraphNode("book", id, title)
