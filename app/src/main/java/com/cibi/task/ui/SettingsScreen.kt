@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    Screen("Settings", "Your space, your records.") {
        message?.let { SectionFooter(it) }
        SectionHeader("Your data")
        InsetGroup {
            CellRow { Text(status, style = MaterialTheme.typography.bodyMedium) }
            CellDivider()
            ActionCell("Sync now", onSync)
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
        Spacer(Modifier.height(12.dp))
        InsetGroup { ActionCell("Trash", onTrash) }
        BackupSettings(app, owner)
        AppUpdateSection()
        DeleteAllCnotSettings(app, owner)
        SectionHeader("Account")
        InsetGroup { ActionCell("Sign out", onSignOut) }
        SectionFooter("Cnot uses your existing account and keeps its own notes and photos.")
    }
}
