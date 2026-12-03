@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cibi.task.data.Book

@Composable
internal fun BookshelfScreen(
    books: List<Book>,
    onBack: () -> Unit,
    onNew: () -> Unit,
    onOpen: (Book) -> Unit,
) {
    var shelf by remember { mutableStateOf("All") }
    val shown =
        books.filter {
            when (shelf) {
                "Owned" -> it.ownership == "owned"
                "Want to buy" -> it.ownership == "want_to_buy"
                "Reading" -> it.status == "reading"
                "Finished" -> it.status == "finished"
                else -> true
            }
        }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Apple.gutter)) {
        Spacer(Modifier.height(28.dp))
        LargeTitle("Bookshelf", "The books you have, want, and read.")
        SectionHeader("Your books")
        InsetGroup { ActionCell("Add book", onNew) }
        Row {
            listOf("All", "Owned", "Want to buy").forEach { option ->
                TextButton(onClick = { shelf = option }) {
                    Text(
                        if (shelf ==
                            option
                        ) {
                            "$option ✓"
                        } else {
                            option
                        },
                    )
                }
            }
        }
        Row {
            listOf("Reading", "Finished").forEach { option ->
                TextButton(onClick = { shelf = option }) {
                    Text(
                        if (shelf ==
                            option
                        ) {
                            "$option ✓"
                        } else {
                            option
                        },
                    )
                }
            }
        }
        if (shown.isEmpty()) {
            SectionFooter("No books on this shelf yet.")
        } else {
            InsetGroup {
                shown.forEachIndexed { index, book ->
                    if (index > 0) CellDivider()
                    CellRow(onClick = { onOpen(book) }) {
                        Column {
                            Text(book.title)
                            Text(
                                listOf(
                                    book.author,
                                    book.status.replaceFirstChar { it.uppercase() },
                                ).filter { it.isNotBlank() }.joinToString(" · "),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onBack) { Text("Back") }
        Spacer(Modifier.height(24.dp))
    }
}
