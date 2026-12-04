@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cibi.task.BuildConfig
import com.cibi.task.CnotApplication

@Composable
internal fun SettingsScreen(
    app: CnotApplication,
    owner: String,
    status: String,
    message: String?,
    onSync: () -> Unit,
    onTrash: () -> Unit,
    onSignOut: () -> Unit,
) {
    var result by remember { mutableStateOf<String?>(null) }
    Screen("Settings", "Your space, your records.") {
        (result ?: message)?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = Apple.colors.secondaryLabel,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        SectionHeader("Your data", trailing = status)
        InsetGroup {
            CellRow {
                Text("Your notes, books, and topics sync to your account automatically.", style = MaterialTheme.typography.bodyMedium)
            }
            CellDivider()
            ActionCell("Sync now", {
                result = null
                onSync()
            })
            CellDivider()
            BackupRows(app, owner) { result = it }
            CellDivider()
            ActionCell("Trash", onTrash)
            CellDivider()
            CellRow {
                Text("Cloud", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(
                    BuildConfig.SUPABASE_URL
                        .substringAfter("://")
                        .substringBefore('.')
                        .ifBlank { "Not set" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Apple.colors.secondaryLabel,
                )
            }
        }
        SectionFooter(
            "Export saves your notes, books, topics, and images as a private ZIP file. Import adds a file's items to this " +
                "account as copies, so nothing already here is replaced.",
        )
        AppUpdateSection()
        SectionHeader("Account")
        InsetGroup {
            ActionCell("Sign out", onSignOut)
            CellDivider()
            DeleteAllRow(app, owner) { result = it }
        }
        SectionFooter("Deletes your records from this phone and Supabase. Your sign-in account stays available.")
    }
}
