@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// Screen furniture shared with Crou: toolbar, floating tab bar and sheet header.

/** Height of the floating tab bar, so scrolling content can end clear of it. */
val LocalBottomBarInset = compositionLocalOf { 0.dp }

/**
 * A scrolling screen: toolbar actions at the top, as in an iOS navigation bar, then the large
 * title and content, ending clear of the floating tab bar.
 */
@Composable
internal fun Screen(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    onAdd: (() -> Unit)? = null,
    addDescription: String = "Add",
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Apple.gutter)) {
        if (onBack == null && onAdd == null) {
            Spacer(Modifier.height(28.dp))
        } else {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (onAdd != null) {
                    IconButton(onClick = onAdd) {
                        Icon(Icons.Rounded.Add, contentDescription = addDescription, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        LargeTitle(title, subtitle)
        content()
        Spacer(Modifier.height(32.dp + LocalBottomBarInset.current))
    }
}

/** Header of an editor sheet: the title in the middle and Done on the right. */
@Composable
internal fun SheetTitle(
    title: String,
    onDone: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.Center))
        TextButton(onClick = onDone, modifier = Modifier.align(Alignment.CenterEnd)) {
            Text("Done", fontWeight = FontWeight.SemiBold)
        }
    }
}

/** A card holding form fields, so their fill stays visible on the grouped background. */
@Composable
internal fun FieldGroup(content: @Composable ColumnScope.() -> Unit) {
    InsetGroup {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

/** Quiet grouped tab bar with an indigo selection that settles without overshoot. */
@Composable
internal fun GlassTabBar(
    titles: List<String>,
    icons: List<ImageVector>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    Surface(modifier = modifier, shape = Apple.cellShape, color = Apple.colors.cell) {
        BoxWithConstraints(modifier = Modifier.padding(5.dp).height(58.dp)) {
            val itemWidth = maxWidth / titles.size
            val lensOffset by animateDpAsState(itemWidth * selected, Apple.settle(), label = "tabLens")
            Box(
                Modifier
                    .offset(x = lensOffset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            )
            Row(modifier = Modifier.fillMaxSize()) {
                titles.forEachIndexed { index, title ->
                    val isSelected = index == selected
                    val tint by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.primary else Apple.colors.secondaryLabel,
                        Apple.settle(),
                        label = "tabTint",
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .selectable(
                                    selected = isSelected,
                                    role = Role.Tab,
                                    interactionSource = null,
                                    indication = null,
                                    onClick = {
                                        if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        onSelect(index)
                                    },
                                ),
                    ) {
                        Icon(icons[index], contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                        Text(
                            title,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** A two-line list row: title, then an optional quiet detail line. */
@Composable
internal fun ItemRow(
    title: String,
    detail: String,
    onClick: () -> Unit,
) {
    CellRow(onClick = onClick) {
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail.isNotBlank()) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = Apple.colors.secondaryLabel)
            }
        }
    }
}
