package com.cibi.task.data

import androidx.room.withTransaction
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class GraphRepository(
    private val database: CnotDatabase,
    private val client: SupabaseClient,
) {
    private val dao get() = database.graph()
    private val mutex = Mutex()
    private val editing = ConcurrentHashMap.newKeySet<String>()

    fun topics(owner: String) = dao.observeTopics(owner)

    fun connections(owner: String) = dao.observeConnections(owner)

    fun pending(owner: String) = dao.observePending(owner)

    fun startEditing(id: String) {
        editing.add(id)
    }

    fun stopEditing(id: String) {
        editing.remove(id)
    }

    suspend fun saveTopic(
        topic: Topic,
        title: String,
        description: String,
        group: String,
    ) {
        require(title.isNotBlank()) { "Enter a topic name." }
        database.withTransaction {
            val current = dao.topic(topic.ownerId, topic.id) ?: topic
            dao.saveTopic(
                current.copy(
                    title = title.trim(),
                    description = description.trim(),
                    groupName = group.trim(),
                    updatedAt = maxOf(System.currentTimeMillis(), current.updatedAt + 1),
                    revision = current.revision + 1,
                    dirty = true,
                ),
            )
        }
    }

    suspend fun setConnection(
        owner: String,
        first: GraphNode,
        second: GraphNode,
        connected: Boolean,
    ) {
        require(first.key != second.key) { "Choose a different item." }
        val (a, b) = listOf(first, second).sortedBy { it.key }
        val id = connectionId(owner, a, b)
        database.withTransaction {
            val existing = dao.connection(owner, id)
            val time = maxOf(System.currentTimeMillis(), (existing?.updatedAt ?: 0) + 1)
            dao.saveConnection(
                existing?.copy(deleted = !connected, updatedAt = time, revision = existing.revision + 1, dirty = true)
                    ?: Connection(id, owner, a.type, a.id, b.type, b.id, time, deleted = !connected),
            )
        }
    }

    suspend fun sync(owner: String) =
        mutex.withLock {
            val remoteTopics = client.cnotRows<RemoteTopic>("cnot_topics", owner)
            database.withTransaction {
                for (remote in remoteTopics) {
                    if (remote.id in editing) continue
                    val local = dao.topic(owner, remote.id) ?: continue
                    if (local.dirty && local.baseUpdatedAt != remote.updatedAt) {
                        if (local.title != remote.title ||
                            local.description != remote.description ||
                            local.groupName != remote.groupName ||
                            local.deleted != remote.deleted
                        ) {
                            val recovered =
                                local.copy(
                                    id = UUID.randomUUID().toString(),
                                    title = "Recovered: ${local.title}",
                                    updatedAt = System.currentTimeMillis(),
                                    revision = 1,
                                    baseUpdatedAt = null,
                                    dirty = true,
                                )
                            dao.saveTopic(recovered)
                            copyConnections(dao, owner, "topic", local.id, recovered.id)
                        }
                        dao.saveTopic(remote.local())
                    }
                }
            }
            for (topic in dao.dirtyTopics(owner)) {
                if (topic.id in editing) continue
                client.from("cnot_topics").upsert(topic.remote())
                dao.markTopicSynced(owner, topic.id, topic.revision, topic.updatedAt)
            }
            for (connection in dao.dirtyConnections(owner)) {
                if (connection.fromId in editing || connection.toId in editing) continue
                client.from("cnot_connections").upsert(connection.remote())
                dao.markConnectionSynced(owner, connection.id, connection.revision, connection.updatedAt)
            }
            val topics = client.cnotRows<RemoteTopic>("cnot_topics", owner)
            val connections = client.cnotRows<RemoteConnection>("cnot_connections", owner)
            database.withTransaction {
                for (remote in topics) {
                    if (remote.id in editing) continue
                    val local = dao.topic(owner, remote.id)
                    if (local == null || (!local.dirty && remote.updatedAt >= local.updatedAt)) dao.saveTopic(remote.local())
                }
                for (remote in connections) {
                    val local = dao.connection(owner, remote.id)
                    if (local == null || (!local.dirty && remote.updatedAt >= local.updatedAt)) dao.saveConnection(remote.local())
                }
            }
        }
}

data class GraphNode(
    val type: String,
    val id: String,
    val title: String,
    val group: String = "",
) {
    val key: String get() = "$type:$id"
}

fun Note.node() = GraphNode("note", id, title.ifBlank { dailyDate ?: "Untitled note" }, groupName)

fun Topic.node() = GraphNode("topic", id, title, groupName)

fun Connection.other(node: GraphNode): String? =
    when (node.key) {
        "$fromType:$fromId" -> "$toType:$toId"
        "$toType:$toId" -> "$fromType:$fromId"
        else -> null
    }
