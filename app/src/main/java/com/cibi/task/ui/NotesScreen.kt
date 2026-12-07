@file:Suppress("ktlint:standard:function-naming")
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.cibi.task.ui

import android.app.DatePickerDialog
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
    var showNotes by rememberSaveable { mutableStateOf(false) }
    var showTopics by rememberSaveable { mutableStateOf(false) }
    var picker by remember { mutableStateOf<Picker?>(null) }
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

    when (picker) {
        Picker.GROUP ->
            PickerSheet("Group", listOf("All groups") + groups, group ?: "All groups", { picker = null }) {
                group = it.takeIf { value -> value != "All groups" }
                showNotes = true
            }
        Picker.TAG ->
            PickerSheet("Tag", listOf("All tags") + tags, tag ?: "All tags", { picker = null }) {
                tag = it.takeIf { value -> value != "All tags" }
                showNotes = true
            }
        null -> Unit
    }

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
        if (groups.isNotEmpty() || tags.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterButton("Group", group ?: "All", group != null, Modifier.weight(1f)) { picker = Picker.GROUP }
                FilterButton("Tag", tag ?: "All", tag != null, Modifier.weight(1f)) { picker = Picker.TAG }
            }
            Spacer(Modifier.height(12.dp))
        }
        InsetGroup {
            CollapseRow(
                if (filtered.size == notes.size) "All notes" else "Filtered notes",
                filtered.size,
                showNotes,
            ) { showNotes = !showNotes }
            if (showNotes) {
                if (filtered.isEmpty()) {
                    CellDivider()
                    CellRow {
                        Text(
                            if (notes.isEmpty()) "Nothing written yet. Tap + to add a note." else "No notes match these filters.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Apple.colors.secondaryLabel,
                        )
                    }
                }
                filtered.sortedByDescending { it.updatedAt }.forEach { note ->
                    CellDivider()
                    NoteRow(note) { onOpenNote(note) }
                }
            }
        }

        SectionHeader("Topics")
        InsetGroup {
            CollapseRow("All topics", visibleTopics.size, showTopics) { showTopics = !showTopics }
            if (showTopics) {
                visibleTopics.forEach { topic ->
                    CellDivider()
                    ItemRow(topic.title, topic.groupName) { onOpenTopic(topic) }
                }
            }
            CellDivider()
            ActionCell("New topic", onNewTopic)
        }

        SectionHeader("Explore")
        InsetGroup { ActionCell("Your graph", onOpenGraph) }
    }
}

private enum class Picker { GROUP, TAG }

/** A row that shows a count and expands or collapses its list when tapped. */
@Composable
private fun CollapseRow(
    title: String,
    count: Int,
    open: Boolean,
    onToggle: () -> Unit,
) {
    CellRow(onClick = onToggle) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text("$count", style = MaterialTheme.typography.bodyLarge, color = Apple.colors.secondaryLabel)
        Icon(
            if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = if (open) "Hide $title" else "Show $title",
            tint = Apple.colors.tertiaryLabel,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

/** A dropdown-style filter: its name small above the chosen value, tinted once it narrows the list. */
@Composable
private fun FilterButton(
    label: String,
    value: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val source = remember { MutableInteractionSource() }
    val open =
        Modifier.clickable(
            source,
            indication = null,
            role = Role.DropdownList,
            onClickLabel = "Choose ${label.lowercase()}",
            onClick = onClick,
        )
    Row(
        modifier
            .heightIn(min = 48.dp)
            .scale(pressScale(source))
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) primary.copy(alpha = 0.12f) else Apple.colors.fill)
            .then(open)
            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Apple.colors.secondaryLabel)
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (active) primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = if (active) primary else Apple.colors.secondaryLabel,
        )
    }
}

/** A bottom sheet listing the choices in one inset group; tapping one picks it and closes. */
@Composable
private fun PickerSheet(
    title: String,
    options: List<String>,
    selected: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Apple.colors.groupedBackground,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Apple.gutter)
                .padding(bottom = 24.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            InsetGroup {
                options.forEachIndexed { index, name ->
                    if (index > 0) CellDivider()
                    CellRow(onClick = {
                        onPick(name)
                        onDismiss()
                    }) {
                        Text(
                            name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (name == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (name == selected) {
                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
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
