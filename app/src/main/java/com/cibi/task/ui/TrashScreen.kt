@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cibi.task.CnotApplication
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

private data class TrashItem(
    val type: String,
    val id: String,
    val title: String,
    val deletedAt: Long,
)

@Composable
internal fun TrashScreen(
    app: CnotApplication,
    owner: String,
    onBack: () -> Unit,
) {
    val notes by app.trash.notes(owner).collectAsState(emptyList())
    val topics by app.trash.topics(owner).collectAsState(emptyList())
    val books by app.trash.books(owner).collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<TrashItem?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val items =
        (
            notes.map { TrashItem("note", it.id, it.title.ifBlank { it.dailyDate ?: "Untitled note" }, it.updatedAt) } +
                topics.map { TrashItem("topic", it.id, it.title, it.updatedAt) } +
                books.map { TrashItem("book", it.id, it.title, it.updatedAt) }
        ).sortedByDescending { it.deletedAt }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Apple.gutter)) {
        Spacer(Modifier.height(28.dp))
        LargeTitle("Trash", "Items are kept for 30 days.")
        TextButton(onClick = onBack) { Text("Back") }
        error?.let { SectionFooter(it) }
        if (items.isEmpty()) {
            SectionFooter("Trash is empty.")
        } else {
            InsetGroup {
                items.forEachIndexed { index, item ->
                    if (index > 0) CellDivider()
                    val date = Instant.ofEpochMilli(item.deletedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                    CellRow(onClick = { selected = item }) {
                        Column {
                            Text(item.title)
                            Text("${item.type} - moved $date")
                        }
                    }
                }
            }
        }
    }
    selected?.let { item ->
        AlertDialog(
            onDismissRequest = {
                selected = null
                deleting = false
            },
            title = { Text(if (deleting) "Delete permanently?" else item.title) },
            text = {
                Text(
                    if (deleting) {
                        "This removes this item and its associated Cnot data. It cannot be undone."
                    } else {
                        "Restore this item, or delete it permanently."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (!deleting) {
                        scope.launch {
                            try {
                                app.trash.setDeleted(owner, item.type, item.id, false)
                                app.scheduleSync()
                                selected = null
                            } catch (
                                e: Exception,
                            ) {
                                error = e.message ?: "Could not restore item."
                            }
                        }
                    } else {
                        scope.launch {
                            try {
                                app.trash.permanentlyDelete(owner, item.type, item.id)
                                app.scheduleSync()
                                selected = null
                                deleting = false
                            } catch (
                                e: Exception,
                            ) {
                                error = e.message ?: "Could not delete item."
                            }
                        }
                    }
                }) { Text(if (deleting) "Delete permanently" else "Restore") }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (deleting) {
                        selected = null
                        deleting = false
                    } else {
                        deleting = true
                    }
                }) { Text(if (deleting) "Cancel" else "Delete permanently") }
            },
        )
    }
}

@Composable
internal fun TrashAction(
    type: String,
    action: suspend () -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    TextButton(onClick = { confirm = true }) { Text("Move to trash") }
    error?.let { SectionFooter(it) }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Move $type to trash?") },
            text = { Text("You can restore it for 30 days in Settings > Trash.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            action()
                            confirm = false
                        } catch (e: Exception) {
                            error =
                                e.message ?: "Could not move item to trash."
                            confirm = false
                        }
                    }
                }) { Text("Move to trash") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}
