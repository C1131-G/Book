@file:Suppress("ktlint:standard:function-naming")
@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.cibi.task.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
    Screen("Bookshelf", "The books you have, want, and read.", onAdd = onNew, addDescription = "Add book") {
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("All", "Owned", "Want to buy", "Reading", "Finished").forEach { option ->
                ChoicePill(option, shelf == option, { shelf = option })
            }
        }
        SectionHeader("Your books", trailing = "${shown.size}")
        InsetGroup {
            shown.forEach { book ->
                ItemRow(
                    book.title,
                    listOf(book.author, book.status.replaceFirstChar { it.uppercase() }).filter { it.isNotBlank() }.joinToString(" · "),
                ) { onOpen(book) }
                CellDivider()
            }
            ActionCell("Add book", onNew)
        }
        if (shown.isEmpty()) SectionFooter("No books on this shelf yet.")
    }
}
