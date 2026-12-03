@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.cibi.task.CnotApplication
import com.cibi.task.data.Chapter
import com.cibi.task.data.ReadingSession
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
internal fun ChapterEditor(
    app: CnotApplication,
    chapter: Chapter,
    onClose: () -> Unit,
    onLog: (Chapter) -> Unit,
) {
    var title by remember(chapter.id) { mutableStateOf(chapter.title) }
    var notes by remember(chapter.id) { mutableStateOf(chapter.notes) }
    var read by remember(chapter.id) { mutableStateOf(chapter.isRead) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun save(): Boolean {
        if (title.isBlank()) {
            error = "Enter a chapter name."
            return false
        }
        app.books.saveChapter(chapter, title, notes, read)
        app.scheduleSync()
        return true
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Chapter") },
        text = {
            Column {
                AppleTextField(
                    title,
                    { title = it },
                    label = { Text("Chapter name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppleTextField(notes, { notes = it }, label = { Text("Chapter notes") }, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { read = !read }) { Text(if (read) "Read ✓" else "Mark as read") }
                TextButton(onClick = {
                    scope.launch { if (save()) onLog(chapter.copy(title = title, notes = notes, isRead = read)) }
                }) { Text("Log reading") }
                error?.let { Text(it, color = Apple.colors.red) }
            }
        },
        confirmButton = { TextButton(onClick = { scope.launch { if (save()) onClose() } }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}

@Composable
internal fun ReadingSessionEditor(
    app: CnotApplication,
    session: ReadingSession,
    chapterTitle: String,
    onClose: () -> Unit,
) {
    var date by remember(session.id) { mutableStateOf(session.readDate) }
    var notes by remember(session.id) { mutableStateOf(session.notes) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    AlertDialog(onDismissRequest = onClose, title = { Text("Reading: $chapterTitle") }, text = {
        Column {
            Row {
                TextButton(onClick = {
                    val day = runCatching { LocalDate.parse(date) }.getOrDefault(LocalDate.now())
                    DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth -> date = LocalDate.of(year, month + 1, dayOfMonth).toString() },
                        day.year,
                        day.monthValue - 1,
                        day.dayOfMonth,
                    ).show()
                }) { Text("Date: $date") }
            }
            AppleTextField(notes, { notes = it }, label = { Text("Reading thoughts (optional)") }, modifier = Modifier.fillMaxWidth())
            error?.let { Text(it, color = Apple.colors.red) }
        }
    }, confirmButton = {
        TextButton(onClick = {
            scope.launch {
                try {
                    app.books.saveSession(session, date, notes)
                    app.scheduleSync()
                    onClose()
                } catch (
                    _: Exception,
                ) {
                    error = "Couldn't save this reading. Try again."
                }
            }
        }) { Text("Save") }
    }, dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}
