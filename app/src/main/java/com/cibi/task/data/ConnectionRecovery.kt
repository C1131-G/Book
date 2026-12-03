package com.cibi.task.data

import java.util.UUID

internal fun connectionId(
    owner: String,
    first: GraphNode,
    second: GraphNode,
): String {
    val (a, b) = listOf(first, second).sortedBy { it.key }
    return UUID.nameUUIDFromBytes("cnot-link:$owner:${a.key}:${b.key}".toByteArray()).toString()
}

/** Preserve active local links when an edited item must be saved as a recovered copy. */
internal suspend fun copyConnections(
    dao: GraphDao,
    owner: String,
    type: String,
    originalId: String,
    recoveredId: String,
) {
    val original = GraphNode(type, originalId, "")
    val recovered = GraphNode(type, recoveredId, "")
    for (edge in dao.connectionsForNode(owner, type, originalId)) {
        val otherKey = edge.other(original) ?: continue
        val other =
            if (otherKey == "${edge.fromType}:${edge.fromId}") {
                GraphNode(edge.fromType, edge.fromId, "")
            } else {
                GraphNode(edge.toType, edge.toId, "")
            }
        val (a, b) = listOf(recovered, other).sortedBy { it.key }
        val id = connectionId(owner, a, b)
        if (dao.connection(owner, id) == null) {
            dao.saveConnection(Connection(id, owner, a.type, a.id, b.type, b.id, System.currentTimeMillis()))
        }
    }
}
