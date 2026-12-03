@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.cibi.task.CnotApplication
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
internal fun BackupSettings(
    app: CnotApplication,
    owner: String,
) {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val export =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri != null) {
                scope.launch {
                    busy = true
                    status =
                        try {
                            app.backup.export(owner, uri)
                            "Backup exported."
                        } catch (e: Exception) {
                            e.message ?: "Backup failed."
                        }
                    busy = false
                }
            }
        }
    val import =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    busy = true
                    status =
                        try {
                            val count = app.backup.import(owner, uri)
                            app.scheduleSync()
                            "Imported $count notes, topics and books. Sync is queued."
                        } catch (e: Exception) {
                            e.message ?: "Could not import this backup."
                        }
                    busy = false
                }
            }
        }
    SectionHeader("Backup")
    InsetGroup {
        ActionCell("Export backup", { if (!busy) export.launch("Cnot-${LocalDate.now()}.zip") })
        CellDivider()
        ActionCell("Import backup", { if (!busy) confirm = true })
    }
    SectionFooter(status ?: "Backups include notes, books, connections and images. Keep your backup file private.")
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
internal fun DeleteAllCnotSettings(
    app: CnotApplication,
    owner: String,
) {
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    SectionHeader("Delete Cnot data")
    InsetGroup { ActionCell("Delete all Cnot data", { if (!busy) confirm = true }) }
    status?.let { SectionFooter(it) }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete all Cnot data?") },
            text = {
                Text(
                    "This permanently removes your Cnot notes, books, topics, connections and images from this phone and the cloud. Your account and other apps are unaffected. Export a backup first if you want a copy. Internet is needed to start.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    scope.launch {
                        busy = true
                        status =
                            try {
                                app.deleteAllCnotData(owner)
                                app.scheduleSync()
                                "Deletion queued. Keep Cnot signed in until sync completes."
                            } catch (e: Exception) {
                                e.message ?: "Could not start deletion. Connect and try again."
                            }
                        busy = false
                    }
                }) { Text("Delete all Cnot data") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}
