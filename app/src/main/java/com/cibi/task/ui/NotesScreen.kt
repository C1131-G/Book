@file:Suppress("ktlint:standard:function-naming")
@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.cibi.task.ui

import android.app.DatePickerDialog
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.unit.dp
import com.cibi.task.data.Note
import com.cibi.task.data.Topic
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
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

        SectionHeader("Your notes")
        if (groups.isNotEmpty()) {
            FilterPills("All groups", groups, group) { group = it }
        }
        if (tags.isNotEmpty()) {
            FilterPills("All tags", tags, tag) { tag = it }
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
            filtered.forEachIndexed { index, note ->
                if (index > 0) CellDivider()
                ItemRow(
                    note.title.ifBlank { note.dailyDate ?: "Untitled note" },
                    listOf(note.groupName, note.tags).filter { it.isNotBlank() }.joinToString(" · "),
                ) { onOpenNote(note) }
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

@Composable
private fun FilterPills(
    allLabel: String,
    options: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        ChoicePill(allLabel, selected == null, { onSelect(null) })
        options.forEach { option -> ChoicePill(option, selected == option, { onSelect(option) }) }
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
