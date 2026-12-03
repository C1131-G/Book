@file:Suppress("ktlint:standard:function-naming")
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.cibi.task.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.cibi.task.data.Topic
import com.cibi.task.data.node
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun TopicEditor(
    app: CnotApplication,
    topic: Topic,
    nodes: List<GraphNode>,
    connections: List<Connection>,
    onClose: () -> Unit,
    onOpen: (GraphNode) -> Unit,
) {
    DisposableEffect(topic.id) {
        onDispose {
            app.graph.stopEditing(topic.id)
            app.scheduleSync()
        }
    }
    val scope = rememberCoroutineScope()
    var title by remember(topic.id) { mutableStateOf(topic.title) }
    var description by remember(topic.id) { mutableStateOf(topic.description) }
    var group by remember(topic.id) { mutableStateOf(topic.groupName) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun save(): Boolean {
        if (title.isBlank()) {
            error = "Enter a topic name."
            return false
        }
        app.graph.saveTopic(topic, title, description, group)
        app.scheduleSync()
        return true
    }
    LaunchedEffect(title, description, group) {
        if (title.isNotBlank()) {
            delay(500)
            save()
        }
    }

    fun finish() {
        scope.launch {
            if (title.isBlank() && topic.title.isBlank()) {
                onClose()
            } else if (save()) {
                onClose()
            }
        }
    }
    ModalBottomSheet(onDismissRequest = { finish() }) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Apple.gutter),
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text("Topic", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = { finish() }) { Text("Done") }
            }
            AppleTextField(title, { title = it }, label = { Text("Topic name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            AppleTextField(
                group,
                { group = it },
                label = { Text("Group (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            AppleTextField(description, { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
            error?.let { Text(it, color = Apple.colors.red) }
            ConnectionsSection(app, topic.ownerId, topic.copy(title = title).node(), nodes, connections, ::save, onOpen)
            TrashAction("topic") {
                if (!save()) return@TrashAction
                app.trash.setDeleted(topic.ownerId, "topic", topic.id, true)
                app.scheduleSync()
                onClose()
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}
