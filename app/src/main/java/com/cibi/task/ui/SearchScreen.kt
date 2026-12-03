@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.cibi.task.data.Chapter
import com.cibi.task.data.GraphNode
import com.cibi.task.data.Note
import com.cibi.task.data.Topic
import com.cibi.task.data.node

@Composable
internal fun SearchScreen(
    notes: List<Note>,
    topics: List<Topic>,
    onBack: () -> Unit,
    onOpen: (GraphNode) -> Unit,
    books: List<Book> = emptyList(),
    chapters: List<Chapter> = emptyList(),
) {
    var query by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("All") }
    var group by remember { mutableStateOf("") }
    val words = query.trim()
    val noteResults =
        notes
            .filter { note ->
                (type == "All" || type == "Notes") &&
                    (group.isBlank() || note.groupName.contains(group, true)) &&
                    (
                        words.isBlank() ||
                            note.title.contains(words, true) ||
                            note.groupName.contains(words, true) ||
                            note.tags.contains(words, true) ||
                            decodeNoteText(note.body).toString().contains(words, true)
                    )
            }.map { it.node() }
    val topicResults =
        topics
            .filter { topic ->
                (type == "All" || type == "Topics") &&
                    (group.isBlank() || topic.groupName.contains(group, true)) &&
                    (
                        words.isBlank() ||
                            topic.title.contains(words, true) ||
                            topic.description.contains(words, true) ||
                            topic.groupName.contains(words, true)
                    )
            }.map { it.node() }
    val bookResults =
        books
            .filter { book ->
                (type == "All" || type == "Books") &&
                    group.isBlank() &&
                    (
                        words.isBlank() ||
                            book.title.contains(words, true) ||
                            book.author.contains(words, true) ||
                            book.description.contains(words, true) ||
                            book.review.contains(words, true) ||
                            chapters.any { it.bookId == book.id && (it.title.contains(words, true) || it.notes.contains(words, true)) }
                    )
            }.map { it.node() }
    val results = (noteResults + topicResults + bookResults).sortedBy { it.title.lowercase() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Apple.gutter)) {
        Spacer(Modifier.height(28.dp))
        LargeTitle("Search", "Find a note, topic, or book.")
        Spacer(Modifier.height(18.dp))
        AppleTextField(query, { query = it }, label = { Text("Search your notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        AppleTextField(group, { group = it }, label = { Text("Filter by group") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row {
            listOf("All", "Notes", "Topics", "Books").forEach { option ->
                TextButton(onClick = { type = option }) { Text(if (type == option) "$option ✓" else option) }
            }
        }
        SectionHeader("Results")
        if (results.isEmpty()) {
            SectionFooter("No results. Try another search or group.")
        } else {
            InsetGroup {
                results.forEachIndexed { index, node ->
                    if (index > 0) CellDivider()
                    CellRow(onClick = { onOpen(node) }) { Text("${node.title} · ${nodeTypeLabel(node.type)}") }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onBack) { Text("Back") }
        Spacer(Modifier.height(24.dp))
    }
}
