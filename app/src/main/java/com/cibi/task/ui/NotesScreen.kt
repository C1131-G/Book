@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import android.app.DatePickerDialog
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cibi.task.data.Note
import com.cibi.task.data.Topic
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

@Composable
internal fun NotesScreen(
    notes: List<Note>,
    topics: List<Topic>,
    message: String?,
    onNewNote: () -> Unit,
    onOpenNote: (Note) -> Unit,
    onOpenDaily: (String) -> Unit,
    onNewTopic: () -> Unit,
    onOpenTopic: (Topic) -> Unit,
    onOpenGraph: () -> Unit,
) {
    val today = LocalDate.now()
    var selectedText by rememberSaveable { mutableStateOf(today.toString()) }
    val selected = LocalDate.parse(selectedText)
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    var tag by rememberSaveable { mutableStateOf<String?>(null) }
    val dailyDates = notes.mapNotNull { it.dailyDate }.toSet()
    val groups =
        (notes.map { it.groupName } + topics.map { it.groupName })
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    val tags =
        notes
            .flatMap { it.tags.split(',') }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    val filtered =
        notes.filter {
            (group == null || it.groupName == group) &&
                (tag == null || it.tags.split(',').any { value -> value.trim().equals(tag, true) })
        }
    val visibleTopics = topics.filter { group == null || it.groupName == group }

    Screen(
        title = "Cnot",
        subtitle = "${greeting(LocalTime.now())} · ${today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))}",
        onAdd = onNewNote,
        addDescription = "New note",
    ) {
        message?.let { SectionFooter(it) }
        Spacer(Modifier.height(16.dp))
        DayStrip(selected, today, dailyDates) { selectedText = it.toString() }
        Spacer(Modifier.height(16.dp))
        InsetGroup {
            ItemRow(
                if (selected == today) "Today's page" else "Page for ${selected.format(DateTimeFormatter.ofPattern("d MMMM"))}",
                if (selected.toString() in dailyDates) "Continue writing" else "Start this day's page",
            ) { onOpenDaily(selected.toString()) }
        }

        SectionHeader(if (filtered.size == notes.size) "Your notes · ${notes.size}" else "Your notes · ${filtered.size} of ${notes.size}")
        if (groups.isNotEmpty() || tags.isNotEmpty()) {
            InsetGroup {
                if (groups.isNotEmpty()) FilterMenu("Group", "All groups", groups, group) { group = it }
                if (groups.isNotEmpty() && tags.isNotEmpty()) CellDivider()
                if (tags.isNotEmpty()) FilterMenu("Tag", "All tags", tags, tag) { tag = it }
            }
            Spacer(Modifier.height(12.dp))
        }
        InsetGroup {
            if (filtered.isEmpty()) {
                CellRow {
                    Text(
                        if (notes.isEmpty()) "Nothing written yet. Tap + to add a note." else "No notes match these filters.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Apple.colors.secondaryLabel,
                    )
                }
            }
            filtered.sortedByDescending { it.updatedAt }.forEachIndexed { index, note ->
                if (index > 0) CellDivider()
                NoteRow(note) { onOpenNote(note) }
            }
        }

        SectionHeader("Topics")
        InsetGroup {
            visibleTopics.forEach { topic ->
                ItemRow(topic.title, topic.groupName) { onOpenTopic(topic) }
                CellDivider()
            }
            ActionCell("New topic", onNewTopic)
        }

        SectionHeader("Explore")
        InsetGroup { ActionCell("Your graph", onOpenGraph) }
    }
}

/** A dropdown row: label on the left, current choice and chevron on the right. */
@Composable
private fun FilterMenu(
    label: String,
    allLabel: String,
    options: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        CellRow(onClick = { open = true }) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(
                selected ?: allLabel,
                style = MaterialTheme.typography.bodyLarge,
                color = if (selected == null) Apple.colors.secondaryLabel else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = Apple.colors.tertiaryLabel,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (listOf<String?>(null) + options).forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            option ?: allLabel,
                            fontWeight = if (option == selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (option == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    onClick = {
                        onSelect(option)
                        open = false
                    },
                )
            }
        }
    }
}

/** A readable note row: bold title, two lines of the text, then group and last-edited date. */
@Composable
private fun NoteRow(
    note: Note,
    onClick: () -> Unit,
) {
    val preview =
        remember(note.body) {
            decodeNoteText(note.body)
                .toString()
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(240)
        }
    val edited =
        remember(note.updatedAt) {
            Instant
                .ofEpochMilli(note.updatedAt)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("d MMM"))
        }
    CellRow(onClick = onClick, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                note.title.ifBlank { note.dailyDate ?: "Untitled note" },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (preview.isNotEmpty()) {
                Text(
                    preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Apple.colors.secondaryLabel,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                listOf(edited, note.groupName).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = Apple.colors.tertiaryLabel,
            )
        }
    }
}

/**
 * The week around the selected day, as on Crou's Today screen. A dot marks days that already
 * have a page. The arrows change week; the month label opens the date picker.
 */
@Composable
private fun DayStrip(
    selected: LocalDate,
    today: LocalDate,
    pages: Set<String>,
    onSelect: (LocalDate) -> Unit,
) {
    val context = LocalContext.current
    val monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = {
                DatePickerDialog(
                    context,
                    { _, year, month, day -> onSelect(LocalDate.of(year, month + 1, day)) },
                    selected.year,
                    selected.monthValue - 1,
                    selected.dayOfMonth,
                ).show()
            }) { Text(selected.format(DateTimeFormatter.ofPattern("MMMM yyyy"))) }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { onSelect(selected.minusWeeks(1)) }) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous week",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(onClick = { onSelect(selected.plusWeeks(1)) }) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next week",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            (0L..6L).map(monday::plusDays).forEach { day ->
                DayChip(day, day == selected, day == today, day.toString() in pages, { onSelect(day) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DayChip(
    day: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    hasPage: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val fill by animateColorAsState(if (isSelected) primary else Color.Transparent, Apple.settle(), label = "dayFill")
    val description =
        day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) +
            (if (isToday) ", today" else "") +
            (if (hasPage) ", has a page" else "")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            modifier
                .heightIn(min = 64.dp)
                .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
                .semantics { contentDescription = description },
    ) {
        Text(
            day.format(DateTimeFormatter.ofPattern("EEEEE")),
            style = MaterialTheme.typography.labelSmall,
            color = if (isToday) primary else Apple.colors.secondaryLabel,
            modifier = Modifier.clearAndSetSemantics { },
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .padding(top = 4.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(fill),
        ) {
            Text(
                day.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                color =
                    when {
                        isSelected -> Color.White
                        isToday -> primary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
        Box(
            Modifier
                .padding(top = 4.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(if (hasPage) Apple.colors.green else Color.Transparent),
        )
    }
}

private fun greeting(now: LocalTime): String =
    when (now.hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Good night"
    }
