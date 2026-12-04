@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cibi.task.data.Book
import com.cibi.task.data.BookCover
import com.cibi.task.data.Chapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val shelves = listOf("All", "Reading", "Finished", "Owned", "Want to buy")

/** The shelf as covers: what is being read first, then every book in a grid. */
@Composable
internal fun BookshelfScreen(
    books: List<Book>,
    chapters: List<Chapter>,
    covers: List<BookCover>,
    coverFile: (BookCover) -> File,
    onNew: () -> Unit,
    onOpen: (Book) -> Unit,
) {
    var shelf by rememberSaveable { mutableStateOf(shelves.first()) }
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
    val reading = books.filter { it.status == "reading" }
    val finished = books.count { it.status == "finished" }
    val coverFor: (Book) -> File? = { book -> covers.firstOrNull { it.bookId == book.id }?.let(coverFile) }

    Screen(
        "Bookshelf",
        if (books.isEmpty()) "The books you have, want, and read." else "${reading.size} reading · $finished finished",
        onAdd = onNew,
        addDescription = "Add book",
    ) {
        if (books.isEmpty()) {
            EmptyShelf(onNew)
        } else {
            // "Reading now" belongs to the whole shelf, so a filter hides it.
            if (shelf == "All" && reading.isNotEmpty()) {
                SectionHeader("Reading now")
                InsetGroup {
                    reading.forEachIndexed { index, book ->
                        if (index > 0) CellDivider(start = 88.dp)
                        ReadingRow(book, chapters.filter { it.bookId == book.id }, coverFor(book)) { onOpen(book) }
                    }
                }
            }
            SectionHeader("Your books", trailing = "${shown.size}")
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            ) {
                shelves.forEach { option -> ChoicePill(option, shelf == option, { shelf = option }) }
            }
            Spacer(Modifier.height(12.dp))
            if (shown.isEmpty()) {
                SectionFooter("No books on this shelf yet.")
            } else {
                BoxWithConstraints {
                    val columns = (maxWidth / 112.dp).toInt().coerceIn(3, 6)
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        shown.chunked(columns).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { book -> GridBook(book, coverFor(book), { onOpen(book) }, Modifier.weight(1f)) }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyShelf(onNew: () -> Unit) {
    Spacer(Modifier.height(16.dp))
    InsetGroup {
        CellRow {
            Text(
                "Your shelf is empty. Add a book you own, want, or are reading.",
                style = MaterialTheme.typography.bodyMedium,
                color = Apple.colors.secondaryLabel,
            )
        }
        CellDivider()
        ActionCell("Add book", onNew)
    }
}

@Composable
private fun ReadingRow(
    book: Book,
    chapters: List<Chapter>,
    cover: File?,
    onClick: () -> Unit,
) {
    val read = chapters.count { it.isRead }
    CellRow(onClick = onClick) {
        BookArt(book, cover, Modifier.width(56.dp))
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (book.author.isNotBlank()) {
                Text(book.author, style = MaterialTheme.typography.bodySmall, color = Apple.colors.secondaryLabel, maxLines = 1)
            }
            Spacer(Modifier.height(8.dp))
            if (chapters.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { read.toFloat() / chapters.size },
                    modifier = Modifier.fillMaxWidth(),
                    trackColor = Apple.colors.fill,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Spacer(Modifier.height(4.dp))
            }
            Text(
                if (chapters.isEmpty()) "Add chapters to track progress" else "$read of ${chapters.size} chapters read",
                style = MaterialTheme.typography.bodySmall,
                color = Apple.colors.secondaryLabel,
            )
        }
    }
}

@Composable
private fun GridBook(
    book: Book,
    cover: File?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state =
        when {
            book.status == "finished" -> "Finished"
            book.status == "reading" -> "Reading"
            book.status == "paused" -> "Paused"
            book.ownership == "want_to_buy" -> "Want to buy"
            else -> book.author
        }
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier
            .scale(pressScale(interaction))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
    ) {
        BookArt(book, cover, Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Text(
            book.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (state.isNotBlank()) {
            Text(
                state,
                style = MaterialTheme.typography.labelSmall,
                color = if (book.status == "finished") Apple.colors.green else Apple.colors.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The cover photo, or a plain back with the title when there is none. */
@Composable
private fun BookArt(
    book: Book,
    cover: File?,
    modifier: Modifier = Modifier,
) {
    val bitmap by produceState<android.graphics.Bitmap?>(null, cover?.path, cover?.exists()) {
        value = withContext(Dispatchers.IO) { cover?.takeIf { it.exists() }?.let { decodeThumbnail(it.absolutePath) } }
    }
    Box(
        modifier
            .aspectRatio(2f / 3f)
            .clip(Apple.controlShape)
            .background(Apple.colors.fill),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(image.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            // The title is already read out beside the art, so this copy is decoration.
            Text(
                book.title,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(6.dp).clearAndSetSemantics {},
            )
        }
    }
}
