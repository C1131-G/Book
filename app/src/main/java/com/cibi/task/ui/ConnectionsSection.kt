@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cibi.task.CnotApplication
import com.cibi.task.data.Connection
import com.cibi.task.data.GraphNode
import com.cibi.task.data.other
import kotlinx.coroutines.launch

@Composable
internal fun ConnectionsSection(
    app: CnotApplication,
    owner: String,
    current: GraphNode,
    nodes: List<GraphNode>,
    connections: List<Connection>,
    saveCurrent: suspend () -> Boolean,
    onOpen: (GraphNode) -> Unit,
) {
    var choosing by remember(current.key) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val byKey = nodes.associateBy { it.key }
    val connected = connections.mapNotNull { edge -> edge.other(current)?.let { key -> byKey[key]?.let { edge to it } } }
    val connectedKeys = connected.map { it.second.key }.toSet()
    SectionHeader("Connections")
    InsetGroup {
        if (connected.isEmpty()) CellRow { Text("No connections yet.") }
        connected.forEachIndexed { index, (_, target) ->
            if (index > 0) CellDivider()
            CellRow {
                TextButton(onClick = { scope.launch { if (saveCurrent()) onOpen(target) } }, modifier = Modifier.weight(1f)) {
                    Text(target.title)
                }
                TextButton(onClick = {
                    scope.launch {
                        app.graph.setConnection(owner, current, target, false)
                        app.scheduleSync()
                    }
                }) {
                    Text("Remove")
                }
            }
        }
        CellDivider()
        ActionCell("Connect to…", { scope.launch { if (saveCurrent()) choosing = true } })
    }
    SectionFooter("Connect notes, daily pages, and topics. Each connection appears on both items.")
    if (choosing) {
        val choices = nodes.filter { it.key != current.key && it.key !in connectedKeys }.sortedBy { it.title.lowercase() }
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text("Connect to") },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    if (choices.isEmpty()) Text("Create another note or topic first.")
                    choices.forEach { target ->
                        TextButton(onClick = {
                            scope.launch {
                                app.graph.setConnection(owner, current, target, true)
                                app.scheduleSync()
                                choosing = false
                            }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "${target.title} · ${if (target.type == "topic") "Topic" else "Note"}",
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosing = false }) { Text("Done") } },
        )
    }
}
