@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.cibi.task.data.Book
import com.cibi.task.data.Chapter
import com.cibi.task.data.GraphNode
import com.cibi.task.data.Note
import com.cibi.task.data.ReadingSession
import com.cibi.task.data.node
import java.time.Instant
import java.time.ZoneId

@Composable
internal fun DailyActivitySection(
    date: String,
    currentId: String,
    notes: List<Note>,
    books: List<Book>,
    chapters: List<Chapter>,
    sessions: List<ReadingSession>,
    onOpen: (GraphNode) -> Unit,
    onOpenSession: (ReadingSession) -> Unit,
) {
    val dayNotes =
        notes.filter {
            it.id != currentId &&
                it.dailyDate == null &&
                Instant
                    .ofEpochMilli(it.createdAt)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                    .toString() == date
        }
    val daySessions = sessions.filter { it.readDate == date }
    SectionHeader("Activity on this day")
    if (dayNotes.isEmpty() && daySessions.isEmpty()) {
        SectionFooter("Notes and reading recorded on this date appear here.")
    } else {
        InsetGroup {
            dayNotes.forEach { note ->
                CellRow(onClick = { onOpen(note.node()) }) { Text("Note · ${note.title.ifBlank { "Untitled note" }}") }
                CellDivider()
            }
            daySessions.forEach { session ->
                val book = books.firstOrNull { it.id == session.bookId }
                val chapter = chapters.firstOrNull { it.id == session.chapterId }
                CellRow(onClick = { onOpenSession(session) }) { Text("Read · ${book?.title ?: "Book"} · ${chapter?.title ?: "Chapter"}") }
                CellDivider()
            }
        }
    }
}
