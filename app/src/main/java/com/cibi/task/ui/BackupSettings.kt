@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cibi.task.CnotApplication
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
internal fun BackupRows(
    app: CnotApplication,
    owner: String,
    onStatus: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val export =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) {
                scope.launch {
                    busy = true
                    onStatus(
                        try {
                            app.backup.export(owner, uri)
                            "Backup exported."
                        } catch (e: Exception) {
                            e.message ?: "Backup failed."
                        },
                    )
                    busy = false
                }
            }
        }
    val import =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    busy = true
                    onStatus(
                        try {
                            val count = app.backup.import(owner, uri)
                            app.scheduleSync()
                            "Imported $count notes, topics and books. Sync is queued."
                        } catch (e: Exception) {
                            e.message ?: "Could not import this backup."
                        },
                    )
                    busy = false
                }
            }
        }
    ActionCell("Export all data", { export.launch("Cnot-${LocalDate.now()}.zip") }, enabled = !busy)
    CellDivider()
    ActionCell("Import data", { confirm = true }, enabled = !busy)
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Import backup?") },
            text = {
                Text(
                    "The backup is added as copies alongside your existing Cnot data. Existing records are not replaced. If a daily page already exists, its imported copy becomes a regular note.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    import.launch(arrayOf("application/zip", "application/octet-stream"))
                }) { Text("Choose backup") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
internal fun DeleteAllRow(
    app: CnotApplication,
    owner: String,
    onStatus: (String) -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    ActionCell("Delete all Cnot data", { confirm = true }, enabled = !busy, destructive = true)
    if (confirm) {
        val canDelete = confirmation == "DELETE"
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete all Cnot data?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "This removes your notes, books, topics, connections, and images from this phone and the cloud. " +
                            "Export first if you want a copy. Type DELETE to confirm.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    AppleTextField(
                        value = confirmation,
                        onValueChange = { confirmation = it },
                        label = { Text("Type DELETE") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirm = false
                        confirmation = ""
                        scope.launch {
                            busy = true
                            onStatus(
                                try {
                                    app.deleteAllCnotData(owner)
                                    app.scheduleSync()
                                    "Deletion queued. Keep Cnot signed in until sync completes."
                                } catch (e: Exception) {
                                    e.message ?: "Could not start deletion. Connect and try again."
                                },
                            )
                            busy = false
                        }
                    },
                    enabled = canDelete,
                ) { Text("Delete data", color = if (canDelete) Apple.colors.red else Apple.colors.tertiaryLabel) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel", fontWeight = FontWeight.Normal) } },
        )
    }
}
