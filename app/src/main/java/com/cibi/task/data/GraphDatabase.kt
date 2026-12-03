package com.cibi.task.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Entity(tableName = "topics", indices = [Index("ownerId")])
data class Topic(
    @PrimaryKey val id: String,
    val ownerId: String,
    val title: String,
    val description: String = "",
    val groupName: String = "",
    val updatedAt: Long,
    val revision: Long = 1,
    val baseUpdatedAt: Long? = null,
    val dirty: Boolean = true,
    val deleted: Boolean = false,
)

@Entity(tableName = "connections", indices = [Index("ownerId")])
data class Connection(
    @PrimaryKey val id: String,
    val ownerId: String,
    val fromType: String,
    val fromId: String,
    val toType: String,
    val toId: String,
    val updatedAt: Long,
    val revision: Long = 1,
    val baseUpdatedAt: Long? = null,
    val dirty: Boolean = true,
    val deleted: Boolean = false,
)

@Dao
interface GraphDao {
    @Query("SELECT * FROM topics WHERE ownerId = :owner AND deleted = 0 ORDER BY title COLLATE NOCASE")
    fun observeTopics(owner: String): Flow<List<Topic>>

    @Query("SELECT * FROM connections WHERE ownerId = :owner AND deleted = 0")
    fun observeConnections(owner: String): Flow<List<Connection>>

    @Query("SELECT * FROM topics WHERE ownerId = :owner AND id = :id")
    suspend fun topic(
        owner: String,
        id: String,
    ): Topic?

    @Query(
        "SELECT * FROM connections WHERE ownerId = :owner AND deleted = 0 AND ((fromType = :type AND fromId = :id) OR (toType = :type AND toId = :id))",
    )
    suspend fun connectionsForNode(
        owner: String,
        type: String,
        id: String,
    ): List<Connection>

    @Query("SELECT * FROM connections WHERE ownerId = :owner AND id = :id")
    suspend fun connection(
        owner: String,
        id: String,
    ): Connection?

    @Query("SELECT * FROM topics WHERE ownerId = :owner AND dirty = 1")
    suspend fun dirtyTopics(owner: String): List<Topic>

    @Query("SELECT * FROM connections WHERE ownerId = :owner AND dirty = 1")
    suspend fun dirtyConnections(owner: String): List<Connection>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveTopic(topic: Topic)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveConnection(connection: Connection)

    @Query(
        "UPDATE topics SET dirty = CASE WHEN revision = :revision THEN 0 ELSE dirty END, baseUpdatedAt = :updatedAt WHERE id = :id AND ownerId = :owner",
    )
    suspend fun markTopicSynced(
        owner: String,
        id: String,
        revision: Long,
        updatedAt: Long,
    )

    @Query(
        "UPDATE connections SET dirty = CASE WHEN revision = :revision THEN 0 ELSE dirty END, baseUpdatedAt = :updatedAt WHERE id = :id AND ownerId = :owner",
    )
    suspend fun markConnectionSynced(
        owner: String,
        id: String,
        revision: Long,
        updatedAt: Long,
    )

    @Query(
        "SELECT (SELECT COUNT(*) FROM topics WHERE ownerId = :owner AND dirty = 1) + (SELECT COUNT(*) FROM connections WHERE ownerId = :owner AND dirty = 1)",
    )
    fun observePending(owner: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM topics WHERE ownerId = :owner AND dirty = 1")
    suspend fun pendingTopics(owner: String): Int

    @Query("SELECT COUNT(*) FROM connections WHERE ownerId = :owner AND dirty = 1")
    suspend fun pendingConnections(owner: String): Int
}

@Serializable
data class RemoteTopic(
    val id: String,
    @SerialName("owner_id") val ownerId: String,
    val title: String,
    val description: String,
    @SerialName("group_name") val groupName: String,
    @SerialName("updated_at_ms") val updatedAt: Long,
    val deleted: Boolean,
)

fun Topic.remote() = RemoteTopic(id, ownerId, title, description, groupName, updatedAt, deleted)

fun RemoteTopic.local() =
    Topic(id, ownerId, title, description, groupName, updatedAt, baseUpdatedAt = updatedAt, dirty = false, deleted = deleted)

@Serializable
data class RemoteConnection(
    val id: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("from_type") val fromType: String,
    @SerialName("from_id") val fromId: String,
    @SerialName("to_type") val toType: String,
    @SerialName("to_id") val toId: String,
    @SerialName("updated_at_ms") val updatedAt: Long,
    val deleted: Boolean,
)

fun Connection.remote() = RemoteConnection(id, ownerId, fromType, fromId, toType, toId, updatedAt, deleted)

fun RemoteConnection.local() =
    Connection(id, ownerId, fromType, fromId, toType, toId, updatedAt, baseUpdatedAt = updatedAt, dirty = false, deleted = deleted)
