@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cibi.task.data.Connection
import com.cibi.task.data.GraphNode
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
internal fun GraphScreen(
    nodes: List<GraphNode>,
    connections: List<Connection>,
    onBack: () -> Unit,
    onOpen: (GraphNode) -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current.density
    val ordered = remember(nodes) { nodes.sortedBy { it.key } }
    val positions =
        remember(ordered, density) {
            ordered
                .mapIndexed { index, node ->
                    val radius = if (index == 0) 0f else 55f * density * sqrt(index.toFloat())
                    val angle = index * 2.399963f
                    node.key to Offset(radius * cos(angle), radius * sin(angle))
                }.toMap()
        }
    val accent = MaterialTheme.colorScheme.primary
    val secondary = Apple.colors.secondaryLabel
    val background = Apple.colors.cell
    val separator = Apple.colors.separator
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Apple.gutter)) {
        Spacer(Modifier.height(28.dp))
        LargeTitle("Your graph", "See how your ideas connect.")
        SectionFooter("Pinch to zoom, drag to move, and tap a point to open it. The list below is also available.")
        Spacer(Modifier.height(12.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(380.dp)
                .clip(Apple.cellShape)
                .background(background)
                .semantics { contentDescription = "Connections graph. Use the list below to open items." }
                .pointerInput(positions, scale, pan) {
                    detectTapGestures { tap ->
                        val centre = Offset(size.width / 2f, size.height / 2f) + pan
                        val chosen =
                            ordered.minByOrNull { node ->
                                val pos = centre + (positions[node.key] ?: Offset.Zero) * scale
                                (pos - tap).getDistance()
                            }
                        if (chosen != null &&
                            ((centre + (positions[chosen.key] ?: Offset.Zero) * scale) - tap).getDistance() < 30.dp.toPx()
                        ) {
                            onOpen(chosen)
                        }
                    }
                }.pointerInput(Unit) {
                    detectTransformGestures { _, movement, zoom, _ ->
                        pan += movement
                        scale =
                            (scale * zoom).coerceIn(0.4f, 3f)
                    }
                },
        ) {
            val centre = Offset(size.width / 2f, size.height / 2f) + pan

            fun location(key: String): Offset? = positions[key]?.let { centre + it * scale }
            connections.forEach { edge ->
                val from = location("${edge.fromType}:${edge.fromId}")
                val to = location("${edge.toType}:${edge.toId}")
                if (from != null && to != null) drawLine(separator, from, to, strokeWidth = 2.dp.toPx())
            }
            ordered.forEach { node ->
                val pos = location(node.key) ?: return@forEach
                drawCircle(if (node.type == "topic") accent else secondary, radius = 7.dp.toPx(), center = pos)
                drawIntoCanvas { canvas ->
                    val paint =
                        Paint().apply {
                            color = secondary.toArgb()
                            textSize = 12.dp.toPx()
                            isAntiAlias = true
                        }
                    canvas.nativeCanvas.drawText(node.title.take(18), pos.x + 10.dp.toPx(), pos.y + 4.dp.toPx(), paint)
                }
            }
        }
        Row {
            TextButton(onClick = { scale = (scale / 1.25f).coerceAtLeast(0.4f) }) { Text("Zoom out") }
            TextButton(onClick = { scale = (scale * 1.25f).coerceAtMost(3f) }) { Text("Zoom in") }
            TextButton(onClick = {
                scale = 1f
                pan = Offset.Zero
            }) { Text("Reset view") }
        }
        if (nodes.isEmpty()) SectionFooter("Create a note, topic, or book to start your graph.")
        SectionHeader("Open an item")
        if (ordered.isNotEmpty()) {
            InsetGroup {
                ordered.forEachIndexed { index, node ->
                    if (index > 0) CellDivider()
                    CellRow(onClick = { onOpen(node) }) { Text("${node.title} · ${nodeTypeLabel(node.type)}") }
                }
            }
        }
        TextButton(onClick = onBack) { Text("Back") }
        Spacer(Modifier.height(24.dp))
    }
}
